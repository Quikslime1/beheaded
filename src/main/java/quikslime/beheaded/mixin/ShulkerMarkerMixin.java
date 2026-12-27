package quikslime.beheaded.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Shulker;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import quikslime.beheaded.glow.GlowingContainers;

@Mixin(Shulker.class)
public abstract class ShulkerMarkerMixin {
	// Shulker.tick() reattaches/teleports even with NoAI; freezing the marker keeps the outline at DOWN.
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void beheaded$freezeMarker(CallbackInfo ci) {
		Shulker shulker = (Shulker)(Object)this;
		if (GlowingContainers.isMarkerEntity(shulker)) {
			ci.cancel();
		}
	}

	@Inject(method = "canBeCollidedWith", at = @At("HEAD"), cancellable = true)
	private void beheaded$markerNotCollidable(Entity other, CallbackInfoReturnable<Boolean> cir) {
		Shulker shulker = (Shulker)(Object)this;
		if (GlowingContainers.isMarkerEntity(shulker)) {
			cir.setReturnValue(false);
		}
	}
}
