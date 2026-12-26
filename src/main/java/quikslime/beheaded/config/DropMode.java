package quikslime.beheaded.config;

import java.util.Optional;

public enum DropMode {
	EVERY_KILL("every_kill"),
	ONCE_PER_VICTIM("once_per_victim"),
	ONCE_PER_KILLER_VICTIM("once_per_killer_victim");

	private final String configValue;

	DropMode(String configValue) {
		this.configValue = configValue;
	}

	public String configValue() {
		return this.configValue;
	}

	public static Optional<DropMode> fromConfigValue(String value) {
		for (DropMode mode : values()) {
			if (mode.configValue.equals(value)) {
				return Optional.of(mode);
			}
		}
		return Optional.empty();
	}
}
