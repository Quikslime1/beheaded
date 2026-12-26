package quikslime.beheaded.drop;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

public final class ModHeadDetector {
	private static final int MAX_NESTING_DEPTH = 32;

	private ModHeadDetector() {
	}

	public static boolean containsModHead(ItemStack stack) {
		return containsModHead(stack, 0);
	}

	private static boolean containsModHead(ItemStack stack, int depth) {
		if (stack.isEmpty()) {
			return false;
		}
		if (ModHeadMarker.isModHead(stack)) {
			return true;
		}
		if (depth >= MAX_NESTING_DEPTH) {
			return false;
		}

		ItemContainerContents container = stack.get(DataComponents.CONTAINER);
		if (container != null
				&& container.itemCopies().anyMatch(nested -> containsModHead(nested, depth + 1))) {
			return true;
		}

		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		return bundle != null
				&& bundle.itemCopies().anyMatch(nested -> containsModHead(nested, depth + 1));
	}
}
