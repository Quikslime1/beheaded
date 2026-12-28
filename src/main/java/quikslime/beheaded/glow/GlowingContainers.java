package quikslime.beheaded.glow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import quikslime.beheaded.config.BeheadedConfig;
import quikslime.beheaded.drop.ModHeadDetector;

public final class GlowingContainers {
	private static final String MARKER_TAG = "beheaded:glow_marker";
	private static final double MARKER_SAFETY_MARGIN = 0.01;
	private static final int FULL_RECONCILE_INTERVAL_TICKS = 20;

	// All hooks run on the server thread; level state is removed again on world unload.
	private static final Map<ServerLevel, LevelState> LEVEL_STATES = new IdentityHashMap<>();

	private GlowingContainers() {
	}

	public static void register() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register(GlowingContainers::onBlockEntityLoad);
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(GlowingContainers::onBlockEntityUnload);
		ServerChunkEvents.CHUNK_LOAD.register(GlowingContainers::onChunkLoad);
		ServerChunkEvents.CHUNK_UNLOAD.register(GlowingContainers::onChunkUnload);
		ServerEntityEvents.ENTITY_LOAD.register(GlowingContainers::onEntityLoad);
		ServerEntityEvents.ENTITY_UNLOAD.register(GlowingContainers::onEntityUnload);
		ServerLevelEvents.LOAD.register(GlowingContainers::onLevelLoad);
		ServerLevelEvents.UNLOAD.register(GlowingContainers::onLevelUnload);
		ServerTickEvents.END_LEVEL_TICK.register(GlowingContainers::onEndLevelTick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LEVEL_STATES.clear());
	}

	public static void onBlockEntityChanged(ServerLevel level, BlockPos pos) {
		if (!BeheadedConfig.isGlowingContainersEnabled()) {
			return;
		}
		queueEvaluation(level, pos);
	}

	// Used by mixins for server-side marker tick freezing.
	public static boolean isMarkerEntity(Entity entity) {
		return entity instanceof Shulker && entity.entityTags().contains(MARKER_TAG);
	}

	private static void onBlockEntityLoad(BlockEntity blockEntity, ServerLevel level) {
		if (BeheadedConfig.isGlowingContainersEnabled() && blockEntity instanceof Container) {
			queueEvaluation(level, blockEntity.getBlockPos());
		}
	}

	private static void onBlockEntityUnload(BlockEntity blockEntity, ServerLevel level) {
		LevelState state = LEVEL_STATES.get(level);
		if (state == null) {
			return;
		}
		BlockPos pos = blockEntity.getBlockPos();
		boolean changed = state.desired.remove(pos);
		changed |= state.pendingEvaluations.remove(pos);
		if (changed) {
			state.dirty = true;
		}
	}

	private static void onChunkLoad(ServerLevel level, LevelChunk chunk, boolean newChunk) {
		if (!BeheadedConfig.isGlowingContainersEnabled()) {
			return;
		}
		LevelState state = null;
		for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
			if (blockEntity instanceof Container) {
				if (state == null) {
					state = getOrCreateState(level);
				}
				state.pendingEvaluations.add(blockEntity.getBlockPos().immutable());
				state.dirty = true;
			}
		}
	}

	private static void onChunkUnload(ServerLevel level, LevelChunk chunk) {
		LevelState state = LEVEL_STATES.get(level);
		if (state == null) {
			return;
		}
		long chunkKey = chunk.getPos().pack();
		boolean changed = state.desired.removeIf(pos -> ChunkPos.pack(pos) == chunkKey);
		changed |= state.pendingEvaluations.removeIf(pos -> ChunkPos.pack(pos) == chunkKey);
		if (changed) {
			state.dirty = true;
		}
	}

	private static void onEntityLoad(Entity entity, ServerLevel level) {
		if (isMarkerEntity(entity)) {
			getOrCreateState(level).dirty = true;
		}
	}

	private static void onEntityUnload(Entity entity, ServerLevel level) {
		if (!isMarkerEntity(entity)) {
			return;
		}
		LevelState state = LEVEL_STATES.get(level);
		if (state != null && state.desired.contains(entity.blockPosition())) {
			state.dirty = true;
		}
	}

	private static void onLevelLoad(net.minecraft.server.MinecraftServer server, ServerLevel level) {
		LevelState state = getOrCreateState(level);
		state.dirty = true;
	}

	private static void onLevelUnload(net.minecraft.server.MinecraftServer server, ServerLevel level) {
		LEVEL_STATES.remove(level);
	}

	private static void onEndLevelTick(ServerLevel level) {
		LevelState state = LEVEL_STATES.get(level);
		if (state == null) {
			return;
		}
		state.ticksUntilFullReconcile--;
		if (state.dirty || state.ticksUntilFullReconcile <= 0) {
			reconcile(level, state);
			if (state.ticksUntilFullReconcile <= 0) {
				state.ticksUntilFullReconcile = FULL_RECONCILE_INTERVAL_TICKS;
			}
		}
	}

	private static void queueEvaluation(ServerLevel level, BlockPos pos) {
		LevelState state = getOrCreateState(level);
		state.pendingEvaluations.add(pos.immutable());
		state.dirty = true;
	}

	private static LevelState getOrCreateState(ServerLevel level) {
		return LEVEL_STATES.computeIfAbsent(level, ignored -> new LevelState());
	}

	private static void reconcile(ServerLevel level, LevelState state) {
		if (!BeheadedConfig.isGlowingContainersEnabled()) {
			state.desired.clear();
			state.pendingEvaluations.clear();
			removeOwnedMarkers(level);
			state.dirty = false;
			return;
		}

		List<BlockPos> pending = new ArrayList<>(state.pendingEvaluations);
		state.pendingEvaluations.clear();
		for (BlockPos pos : pending) {
			if (level.isLoaded(pos)) {
				refreshAt(level, state, pos);
			} else {
				state.desired.remove(pos);
			}
		}

		// Re-check existing targets too, so block removal or loot table changes cannot leave stale glows.
		for (BlockPos pos : new ArrayList<>(state.desired)) {
			if (!level.isLoaded(pos)) {
				state.desired.remove(pos);
				continue;
			}
			refreshAt(level, state, pos);
		}

		List<Shulker> ownedMarkers = new ArrayList<>();
		for (Entity entity : level.getAllEntities()) {
			if (isMarkerEntity(entity)) {
				ownedMarkers.add((Shulker)entity);
			}
		}

		Map<BlockPos, MarkerTarget> targetCache = new HashMap<>();
		Map<BlockPos, Shulker> keptMarkers = new HashMap<>();
		for (Shulker marker : ownedMarkers) {
			BlockPos pos = marker.blockPosition();
			if (!state.desired.contains(pos)) {
				marker.discard();
				continue;
			}
			MarkerTarget target = targetCache.computeIfAbsent(pos, ignored -> computeMarkerTarget(level, pos));
			if (target == null) {
				marker.discard();
				continue;
			}

			Shulker existing = keptMarkers.get(pos);
			if (existing == null) {
				configureMarker(marker, target);
				keptMarkers.put(pos, marker);
			} else if (marker.getId() < existing.getId()) {
				existing.discard();
				configureMarker(marker, target);
				keptMarkers.put(pos, marker);
			} else {
				marker.discard();
			}
		}

		for (BlockPos pos : new ArrayList<>(state.desired)) {
			if (keptMarkers.containsKey(pos)) {
				continue;
			}
			if (!level.isLoaded(pos)) {
				state.desired.remove(pos);
				continue;
			}
			MarkerTarget target = targetCache.computeIfAbsent(pos, ignored -> computeMarkerTarget(level, pos));
			if (target == null) {
				continue;
			}
			Shulker marker = spawnMarker(level, pos, target);
			if (marker != null) {
				keptMarkers.put(pos, marker);
			}
		}

		state.dirty = false;
	}

	private static void refreshAt(ServerLevel level, LevelState state, BlockPos pos) {
		BlockEntity blockEntity = getLoadedBlockEntity(level, pos);
		boolean ownGlowing = blockEntity instanceof Container container
				&& !hasPendingLoot(container)
				&& containsModHead(container);

		BlockPos partnerPos = getConnectedChestPartner(level, pos);
		if (partnerPos != null) {
			BlockEntity partnerBlockEntity = getLoadedBlockEntity(level, partnerPos);
			boolean partnerGlowing = partnerBlockEntity instanceof Container partnerContainer
					&& !hasPendingLoot(partnerContainer)
					&& containsModHead(partnerContainer);
			if (ownGlowing || partnerGlowing) {
				state.desired.add(pos);
				state.desired.add(partnerPos);
			} else {
				state.desired.remove(pos);
				state.desired.remove(partnerPos);
			}
		} else if (ownGlowing) {
			state.desired.add(pos);
		} else {
			state.desired.remove(pos);
		}
	}

	private static @Nullable BlockEntity getLoadedBlockEntity(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return null;
		}
		LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		return chunk != null ? chunk.getBlockEntity(pos) : null;
	}

	private static boolean hasPendingLoot(Container container) {
		// Reading getItem()/isEmpty() unpacks loot tables, so skip them until vanilla generated the loot.
		return container instanceof RandomizableContainer randomizable && randomizable.getLootTable() != null;
	}

	private static boolean containsModHead(Container container) {
		int size = container.getContainerSize();
		for (int slot = 0; slot < size; slot++) {
			ItemStack stack = container.getItem(slot);
			if (ModHeadDetector.containsModHead(stack)) {
				return true;
			}
		}
		return false;
	}

	private static @Nullable BlockPos getConnectedChestPartner(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
			return null;
		}
		BlockPos partnerPos = ChestBlock.getConnectedBlockPos(pos, state);
		if (!level.isLoaded(partnerPos)) {
			return null;
		}
		BlockState partnerState = level.getBlockState(partnerPos);
		if (!(partnerState.getBlock() instanceof ChestBlock)
				|| partnerState.getValue(ChestBlock.TYPE) == ChestType.SINGLE
				|| !ChestBlock.getConnectedBlockPos(partnerPos, partnerState).equals(pos)) {
			return null;
		}
		return partnerPos.immutable();
	}

	private static @Nullable Shulker spawnMarker(ServerLevel level, BlockPos pos, MarkerTarget target) {
		Shulker marker = EntityTypes.SHULKER.create(level, EntitySpawnReason.COMMAND);
		if (marker == null) {
			return null;
		}

		configureMarker(marker, target);
		if (!level.addFreshEntity(marker)) {
			marker.discard();
			return null;
		}
		return marker;
	}

	private static void configureMarker(Shulker marker, MarkerTarget target) {
		marker.setNoAi(true);
		marker.setNoGravity(true);
		marker.setSilent(true);
		marker.setGlowingTag(true);
		marker.setPermanentlyInvulnerable(true);
		marker.setPersistenceRequired();
		if (marker.getCustomName() != null || marker.isCustomNameVisible()) {
			marker.setCustomName(null);
			marker.setCustomNameVisible(false);
		}
		marker.addTag(MARKER_TAG);
		// Without an actual invisibility effect, the client resets the Invisible flag every tick.
		marker.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
		marker.setInvisible(true);
		AttributeInstance scale = marker.getAttribute(Attributes.SCALE);
		if (scale != null) {
			scale.setBaseValue(target.scale());
		}
		marker.refreshDimensions();
		marker.setPos(target.x(), target.y(), target.z());
	}

	// Finds a cube fully inside the block's outline shape so vanilla clients always hit the block first.
	private static @Nullable MarkerTarget computeMarkerTarget(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		VoxelShape shape = state.getShape(level, pos);
		if (shape.isEmpty()) {
			return null;
		}

		AABB bestBox = null;
		double bestSide = 0.0;
		for (AABB box : shape.toAabbs()) {
			double side = Math.min(box.getXsize(), Math.min(box.getYsize(), box.getZsize()));
			if (side > bestSide) {
				bestSide = side;
				bestBox = box;
			}
		}
		if (bestBox == null) {
			return null;
		}

		double side = bestSide - 2.0 * MARKER_SAFETY_MARGIN;
		if (side <= 0.0) {
			side = bestSide * 0.5;
		}
		if (side <= 0.0) {
			return null;
		}

		Vec3 center = bestBox.getCenter();
		float scale = (float)side;
		return new MarkerTarget(
				pos.getX() + center.x,
				pos.getY() + center.y - scale / 2.0,
				pos.getZ() + center.z,
				scale
		);
	}

	private record MarkerTarget(double x, double y, double z, float scale) {
	}

	private static void removeOwnedMarkers(ServerLevel level) {
		List<Shulker> markers = new ArrayList<>();
		for (Entity entity : level.getAllEntities()) {
			if (isMarkerEntity(entity)) {
				markers.add((Shulker)entity);
			}
		}
		for (Shulker marker : markers) {
			marker.discard();
		}
	}

	private static final class LevelState {
		private final Set<BlockPos> desired = new HashSet<>();
		private final Set<BlockPos> pendingEvaluations = new HashSet<>();
		private boolean dirty;
		private int ticksUntilFullReconcile = FULL_RECONCILE_INTERVAL_TICKS;
	}
}
