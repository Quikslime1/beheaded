package quikslime.beheaded.drop;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import quikslime.beheaded.Beheaded;
import quikslime.beheaded.config.BeheadedConfig;
import quikslime.beheaded.config.DropMode;

public final class HeadDropService {
	private HeadDropService() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register(HeadDropService::onAfterDeath);
	}

	private static void onAfterDeath(LivingEntity entity, DamageSource source) {
		if (!(entity instanceof ServerPlayer victim)) {
			return;
		}

		long now = victim.level().getServer().overworld().getGameTime();
		RecentHitTracker.RecentHit recentHit = RecentHitTracker.consume(victim.getUUID(), now);
		if (victim.isSpectator()) {
			return;
		}

		KillContext context;
		Entity attacker = source.getEntity();
		if (attacker instanceof ServerPlayer killer && !killer.getUUID().equals(victim.getUUID())) {
			context = KillContext.fromDeath(victim, killer, source);
		} else if (recentHit != null) {
			context = KillContext.fromRecentHit(victim, recentHit, source);
			Beheaded.LOGGER.debug("Attributing death to recent hit: victim={}, killer={}, damageType={}",
					context.victimName(), context.killerName(), context.damageType());
		} else {
			return;
		}

		ServerLevel level = victim.level();
		if (!BeheadedConfig.isItemAllowed(context.weapon())) {
			Beheaded.LOGGER.debug("Skipping mod head: item '{}' is not in allowed_items (victim={}, killer={})",
					context.weapon().isEmpty() ? "none" : context.weapon().getItem(),
					context.victimName(),
					context.killerName());
			return;
		}

		HeadDropData data = level.getServer().getDataStorage().computeIfAbsent(HeadDropData.TYPE);
		DropMode mode = BeheadedConfig.dropMode();

		boolean allowed = switch (mode) {
			case EVERY_KILL -> true;
			case ONCE_PER_VICTIM -> !data.hasDroppedForVictim(context.victimId());
			case ONCE_PER_KILLER_VICTIM -> !data.hasDroppedForPair(context.victimId(), context.killerId());
		};
		if (!allowed) {
			return;
		}

		ItemEntity headDrop = victim.createItemStackToDrop(createHead(context), true, false);
		if (headDrop == null) {
			Beheaded.LOGGER.warn("Could not create head drop for victim {}", context.victimName());
			return;
		}

		level.addFreshEntity(headDrop);
		data.recordDrop(context.victimId(), context.killerId());

		Beheaded.LOGGER.debug("Dropped mod head: victim={}, killer={}, mode={}, damageType={}, weapon={}",
				context.victimName(),
				context.killerName(),
				mode.configValue(),
				context.damageType(),
				context.weapon().isEmpty() ? "none" : context.weapon().getItem());
	}

	private static ItemStack createHead(KillContext context) {
		ItemStack head = new ItemStack(Items.PLAYER_HEAD);
		ResolvableProfile profile = context.victimProfile();
		head.set(DataComponents.PROFILE, profile);
		ModHeadMarker.mark(head);
		return head;
	}
}
