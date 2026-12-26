package quikslime.beheaded.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import net.fabricmc.loader.api.FabricLoader;

import quikslime.beheaded.Beheaded;

public final class BeheadedConfig {
	private static final String CONFIG_FILE_NAME = Beheaded.MOD_ID + ".json";
	private static final String DROP_MODE_KEY = "drop_mode";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String VALID_DROP_MODES = Arrays.stream(DropMode.values())
			.map(DropMode::configValue)
			.collect(Collectors.joining(", "));

	private static volatile DropMode dropMode = DropMode.EVERY_KILL;

	private BeheadedConfig() {
	}

	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE_NAME);

		if (Files.notExists(path)) {
			writeDefault(path);
			dropMode = DropMode.EVERY_KILL;
			return;
		}

		try {
			JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
			if (!parsed.isJsonObject()) {
				Beheaded.LOGGER.warn("Config {} must contain a JSON object; using drop_mode '{}'",
						path, DropMode.EVERY_KILL.configValue());
				dropMode = DropMode.EVERY_KILL;
				return;
			}

			JsonObject root = parsed.getAsJsonObject();
			JsonElement modeElement = root.get(DROP_MODE_KEY);
			if (modeElement == null) {
				Beheaded.LOGGER.warn("Missing '{}' in {}; using '{}' (valid values: {})",
						DROP_MODE_KEY, path, DropMode.EVERY_KILL.configValue(), VALID_DROP_MODES);
				dropMode = DropMode.EVERY_KILL;
				return;
			}

			if (!modeElement.isJsonPrimitive() || !modeElement.getAsJsonPrimitive().isString()) {
				Beheaded.LOGGER.warn("Invalid '{}' in {}: expected a string (valid values: {}); using '{}'",
						DROP_MODE_KEY, path, VALID_DROP_MODES, DropMode.EVERY_KILL.configValue());
				dropMode = DropMode.EVERY_KILL;
				return;
			}

			String rawMode = modeElement.getAsString();
			Optional<DropMode> parsedMode = DropMode.fromConfigValue(rawMode);
			if (parsedMode.isEmpty()) {
				Beheaded.LOGGER.warn("Invalid '{}' '{}' in {} (valid values: {}); using '{}'",
						DROP_MODE_KEY, rawMode, path, VALID_DROP_MODES, DropMode.EVERY_KILL.configValue());
				dropMode = DropMode.EVERY_KILL;
				return;
			}

			dropMode = parsedMode.get();
			Beheaded.LOGGER.info("Loaded config {} with drop_mode '{}'", path, dropMode.configValue());
		} catch (IOException | JsonParseException e) {
			Beheaded.LOGGER.error("Failed to read config {}; using drop_mode '{}'",
					path, DropMode.EVERY_KILL.configValue(), e);
			dropMode = DropMode.EVERY_KILL;
		}
	}

	public static DropMode dropMode() {
		return dropMode;
	}

	private static void writeDefault(Path path) {
		JsonObject root = new JsonObject();
		root.addProperty(DROP_MODE_KEY, DropMode.EVERY_KILL.configValue());

		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Files.writeString(path, GSON.toJson(root) + System.lineSeparator(), StandardCharsets.UTF_8);
			Beheaded.LOGGER.info("Created default config {} with drop_mode '{}'",
					path, DropMode.EVERY_KILL.configValue());
		} catch (IOException e) {
			Beheaded.LOGGER.error("Failed to write default config {}; using drop_mode '{}'",
					path, DropMode.EVERY_KILL.configValue(), e);
		}
	}
}
