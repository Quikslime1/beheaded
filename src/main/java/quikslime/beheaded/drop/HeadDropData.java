package quikslime.beheaded.drop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import quikslime.beheaded.Beheaded;

public final class HeadDropData extends SavedData {
	private record DropRecord(UUID victim, UUID killer) {
		private static final Codec<DropRecord> CODEC = RecordCodecBuilder.create(
				instance -> instance.group(
						UUIDUtil.CODEC.fieldOf("victim").forGetter(DropRecord::victim),
						UUIDUtil.CODEC.fieldOf("killer").forGetter(DropRecord::killer))
						.apply(instance, DropRecord::new));
	}

	private static final Codec<HeadDropData> CODEC = RecordCodecBuilder.create(
			instance -> instance.group(
					DropRecord.CODEC.listOf().optionalFieldOf("drops", List.of()).forGetter(HeadDropData::toRecords))
					.apply(instance, HeadDropData::new));

	// Fabric API skips data fixing when dataFixType is null.
	public static final SavedDataType<HeadDropData> TYPE = new SavedDataType<>(
			Beheaded.id("head_drops"), HeadDropData::new, CODEC, null);

	private final Map<UUID, Set<UUID>> droppedPairs = new LinkedHashMap<>();

	public HeadDropData() {
	}

	private HeadDropData(List<DropRecord> records) {
		for (DropRecord record : records) {
			this.droppedPairs
					.computeIfAbsent(record.victim(), ignored -> new LinkedHashSet<>())
					.add(record.killer());
		}
	}

	private List<DropRecord> toRecords() {
		List<DropRecord> records = new ArrayList<>();
		this.droppedPairs.forEach((victim, killers) -> {
			for (UUID killer : killers) {
				records.add(new DropRecord(victim, killer));
			}
		});
		return records;
	}

	public boolean hasDroppedForVictim(UUID victim) {
		return this.droppedPairs.containsKey(victim);
	}

	public boolean hasDroppedForPair(UUID victim, UUID killer) {
		Set<UUID> killers = this.droppedPairs.get(victim);
		return killers != null && killers.contains(killer);
	}

	public void recordDrop(UUID victim, UUID killer) {
		if (this.droppedPairs.computeIfAbsent(victim, ignored -> new LinkedHashSet<>()).add(killer)) {
			this.setDirty();
		}
	}
}
