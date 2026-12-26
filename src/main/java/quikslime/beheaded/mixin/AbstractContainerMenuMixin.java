package quikslime.beheaded.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import quikslime.beheaded.inventory.EnderChestLock;

@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
	// Fabric API has no event covering all container click types; doClick is the shared server-side path.
	@Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
	private void beheaded$lockEnderChest(int slotIndex, int buttonNum, ContainerInput containerInput,
			Player player, CallbackInfo ci) {
		AbstractContainerMenu menu = (AbstractContainerMenu)(Object)this;
		if (EnderChestLock.shouldBlockClick(menu, slotIndex, buttonNum, containerInput, player)) {
			ci.cancel();
		}
	}
}
