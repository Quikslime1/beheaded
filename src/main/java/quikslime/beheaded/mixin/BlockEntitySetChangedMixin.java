package quikslime.beheaded.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import quikslime.beheaded.glow.GlowingContainers;

@Mixin(BlockEntity.class)
public abstract class BlockEntitySetChangedMixin {
	// Fabric API has no event for container content changes, and setChanged is the shared block entity path.
	@Inject(method = "setChanged(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
			at = @At("HEAD"))
	private static void beheaded$refreshGlowOnChange(Level level, BlockPos pos, BlockState state, CallbackInfo ci) {
		if (level instanceof ServerLevel serverLevel) {
			GlowingContainers.onBlockEntityChanged(serverLevel, pos);
		}
	}
}
