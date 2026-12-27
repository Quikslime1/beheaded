package quikslime.beheaded.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import quikslime.beheaded.glow.GlowingContainers;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMarkerMixin {
	// Markers must not intercept crosshair picking or get pushed by entities/projectiles.
	@Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
	private void beheaded$markerNotPickable(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity entity = (LivingEntity)(Object)this;
		if (GlowingContainers.isMarkerEntity(entity)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private void beheaded$markerNotPushable(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity entity = (LivingEntity)(Object)this;
		if (GlowingContainers.isMarkerEntity(entity)) {
			cir.setReturnValue(false);
		}
	}
}
