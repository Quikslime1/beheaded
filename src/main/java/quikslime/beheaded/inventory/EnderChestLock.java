package quikslime.beheaded.inventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.inventory.Slot;

import quikslime.beheaded.config.BeheadedConfig;
import quikslime.beheaded.drop.ModHeadDetector;

public final class EnderChestLock {
	private EnderChestLock() {
	}

	public static boolean shouldBlockClick(AbstractContainerMenu menu, int slotIndex, int buttonNum,
			ContainerInput input, Player player) {
		if (!BeheadedConfig.isEnderChestLockEnabled()) {
			return false;
		}
		if (!(menu instanceof ChestMenu chestMenu)
				|| !(chestMenu.getContainer() instanceof PlayerEnderChestContainer)) {
			return false;
		}

		return switch (input) {
			case PICKUP -> {
				Slot slot = getSlot(menu, slotIndex);
				yield slot != null && isEnderChestSlot(slot)
						&& ModHeadDetector.containsModHead(menu.getCarried());
			}
			case QUICK_MOVE -> {
				Slot slot = getSlot(menu, slotIndex);
				yield slot != null && !isEnderChestSlot(slot)
						&& ModHeadDetector.containsModHead(slot.getItem());
			}
			case SWAP -> {
				if (!((buttonNum >= 0 && buttonNum < 9) || buttonNum == 40)) {
					yield false;
				}
				Slot slot = getSlot(menu, slotIndex);
				yield slot != null && isEnderChestSlot(slot)
						&& ModHeadDetector.containsModHead(player.getInventory().getItem(buttonNum));
			}
			case QUICK_CRAFT -> {
				if (AbstractContainerMenu.getQuickcraftHeader(buttonNum)
						!= AbstractContainerMenu.QUICKCRAFT_HEADER_CONTINUE) {
					yield false;
				}
				Slot slot = getSlot(menu, slotIndex);
				yield slot != null && isEnderChestSlot(slot)
						&& ModHeadDetector.containsModHead(menu.getCarried());
			}
			case CLONE, THROW, PICKUP_ALL -> false;
		};
	}

	private static Slot getSlot(AbstractContainerMenu menu, int slotIndex) {
		return slotIndex >= 0 && slotIndex < menu.slots.size() ? menu.slots.get(slotIndex) : null;
	}

	private static boolean isEnderChestSlot(Slot slot) {
		return slot.container instanceof PlayerEnderChestContainer;
	}
}
