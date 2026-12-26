package quikslime.beheaded.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import quikslime.beheaded.Beheaded;

public final class BeheadedConfig {
	private static final String CONFIG_FILE_NAME = Beheaded.MOD_ID + ".json";
	private static final String DROP_MODE_KEY = "drop_mode";
	private static final String ALLOWED_ITEMS_KEY = "allowed_items";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String VALID_DROP_MODES = Arrays.stream(DropMode.values())
			.map(DropMode::configValue)
			.collect(Collectors.joining(", "));

	private record ItemFilter(boolean allowAll, Set<Item> allowed) {
		private static final ItemFilter ALL = new ItemFilter(true, Set.of());

		private boolean allows(ItemStack stack) {
			return this.allowAll || (!stack.isEmpty() && this.allowed.contains(stack.getItem()));
		}
	}

	private static volatile DropMode dropMode = DropMode.EVERY_KILL;
	private static volatile ItemFilter itemFilter = ItemFilter.ALL;

	private BeheadedConfig() {
	}

	public static void load() {
		dropMode = DropMode.EVERY_KILL;
		itemFilter = ItemFilter.ALL;

		Path path = FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE_NAME);

		if (Files.notExists(path)) {
			writeDefault(path);
			return;
		}

		try {
			JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
			if (!parsed.isJsonObject()) {
				Beheaded.LOGGER.warn("Config {} must contain a JSON object; using drop_mode '{}' and allowed_items=[]",
						path, DropMode.EVERY_KILL.configValue());
				return;
			}

			JsonObject root = parsed.getAsJsonObject();
			parseDropMode(root, path);
			parseAllowedItems(root, path);

			if (itemFilter.allowAll()) {
				Beheaded.LOGGER.info("Loaded config {} with drop_mode '{}' and allowed_items=[] (all items)",
						path, dropMode.configValue());
			} else {
				Beheaded.LOGGER.info("Loaded config {} with drop_mode '{}' and {} allowed item(s)",
						path, dropMode.configValue(), itemFilter.allowed().size());
			}
		} catch (IOException | JsonParseException e) {
			Beheaded.LOGGER.error("Failed to read config {}; using drop_mode '{}' and allowed_items=[]",
					path, DropMode.EVERY_KILL.configValue(), e);
		}
	}

	private static void parseDropMode(JsonObject root, Path path) {
		JsonElement modeElement = root.get(DROP_MODE_KEY);
		if (modeElement == null) {
			Beheaded.LOGGER.warn("Missing '{}' in {}; using '{}' (valid values: {})",
					DROP_MODE_KEY, path, DropMode.EVERY_KILL.configValue(), VALID_DROP_MODES);
			return;
		}

		if (!modeElement.isJsonPrimitive() || !modeElement.getAsJsonPrimitive().isString()) {
			Beheaded.LOGGER.warn("Invalid '{}' in {}: expected a string (valid values: {}); using '{}'",
					DROP_MODE_KEY, path, VALID_DROP_MODES, DropMode.EVERY_KILL.configValue());
			return;
		}

		String rawMode = modeElement.getAsString();
		Optional<DropMode> parsedMode = DropMode.fromConfigValue(rawMode);
		if (parsedMode.isEmpty()) {
			Beheaded.LOGGER.warn("Invalid '{}' '{}' in {} (valid values: {}); using '{}'",
					DROP_MODE_KEY, rawMode, path, VALID_DROP_MODES, DropMode.EVERY_KILL.configValue());
			return;
		}

		dropMode = parsedMode.get();
	}

	private static void parseAllowedItems(JsonObject root, Path path) {
		JsonElement itemsElement = root.get(ALLOWED_ITEMS_KEY);
		if (itemsElement == null) {
			Beheaded.LOGGER.warn("Missing '{}' in {}; using [] (all items)", ALLOWED_ITEMS_KEY, path);
			return;
		}

		if (!itemsElement.isJsonArray()) {
			Beheaded.LOGGER.warn("Invalid '{}' in {}: expected an array of item IDs; using [] (all items)",
					ALLOWED_ITEMS_KEY, path);
			return;
		}

		JsonArray itemArray = itemsElement.getAsJsonArray();
		if (itemArray.isEmpty()) {
			return;
		}

		Set<Item> allowedItems = new LinkedHashSet<>();
		for (int index = 0; index < itemArray.size(); index++) {
			JsonElement entry = itemArray.get(index);
			if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
				Beheaded.LOGGER.warn("Invalid entry at index {} in '{}' in {}: expected an item ID string; ignoring",
						index, ALLOWED_ITEMS_KEY, path);
				continue;
			}

			String rawId = entry.getAsString();
			Identifier itemId = Identifier.tryParse(rawId);
			if (itemId == null) {
				Beheaded.LOGGER.warn("Invalid item ID '{}' at index {} in '{}' in {}; ignoring",
						rawId, index, ALLOWED_ITEMS_KEY, path);
				continue;
			}

			Optional<Item> item = BuiltInRegistries.ITEM.getOptional(itemId);
			if (item.isEmpty()) {
				Beheaded.LOGGER.warn("Unknown item ID '{}' at index {} in '{}' in {}; ignoring",
						rawId, index, ALLOWED_ITEMS_KEY, path);
				continue;
			}

			allowedItems.add(item.get());
		}

		itemFilter = new ItemFilter(false, Set.copyOf(allowedItems));
		if (allowedItems.isEmpty()) {
			Beheaded.LOGGER.warn("'{}' in {} contains no valid item IDs; no heads will drop until fixed",
					ALLOWED_ITEMS_KEY, path);
		}
	}

	public static DropMode dropMode() {
		return dropMode;
	}

	public static boolean isItemAllowed(ItemStack stack) {
		return itemFilter.allows(stack);
	}

	private static void writeDefault(Path path) {
		JsonObject root = new JsonObject();
		root.addProperty(DROP_MODE_KEY, DropMode.EVERY_KILL.configValue());
		root.add(ALLOWED_ITEMS_KEY, new JsonArray());

		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Files.writeString(path, GSON.toJson(root) + System.lineSeparator(), StandardCharsets.UTF_8);
			Beheaded.LOGGER.info("Created default config {} with drop_mode '{}' and allowed_items=[]",
					path, DropMode.EVERY_KILL.configValue());
		} catch (IOException e) {
			Beheaded.LOGGER.error("Failed to write default config {}; using drop_mode '{}' and allowed_items=[]",
					path, DropMode.EVERY_KILL.configValue(), e);
		}
	}
}
