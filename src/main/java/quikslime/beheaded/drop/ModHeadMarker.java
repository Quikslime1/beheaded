package quikslime.beheaded.drop;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class ModHeadMarker {
	// Vanilla component so server-only mods stay compatible with unmodded clients.
	public static final String MARKER_KEY = "beheaded:mod_head";

	private ModHeadMarker() {
	}

	public static void mark(ItemStack stack) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(MARKER_KEY, true));
	}

	public static boolean isModHead(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
		return customData != null && customData.copyTag().getBooleanOr(MARKER_KEY, false);
	}
}
