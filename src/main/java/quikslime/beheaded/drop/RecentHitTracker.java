package quikslime.beheaded.drop;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import quikslime.beheaded.config.BeheadedConfig;

public final class RecentHitTracker {
	record RecentHit(UUID killerId, String killerName, ItemStack weapon, long gameTime) {
	}

	private static final Map<UUID, RecentHit> RECENT_HITS = new HashMap<>();

	private RecentHitTracker() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register(RecentHitTracker::onAfterDamage);
		// AFTER_DAMAGE is skipped for fatal hits; capture those before a totem can save the victim.
		ServerLivingEntityEvents.ALLOW_DEATH.register(RecentHitTracker::onAllowDeath);
		ServerPlayerEvents.LEAVE.register(player -> RECENT_HITS.remove(player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> RECENT_HITS.clear());
	}

	private static void onAfterDamage(LivingEntity entity, DamageSource source, float baseDamageTaken,
			float damageTaken, boolean blocked) {
		if (damageTaken <= 0.0F) {
			return;
		}
		recordQualifyingHit(entity, source);
	}

	private static boolean onAllowDeath(LivingEntity entity, DamageSource source, float damageAmount) {
		recordQualifyingHit(entity, source);
		return true;
	}

	private static void recordQualifyingHit(LivingEntity entity, DamageSource source) {
		if (BeheadedConfig.killWindowTicks() <= 0L) {
			return;
		}
		if (!(entity instanceof ServerPlayer victim) || victim.isSpectator()) {
			return;
		}

		Entity attacker = source.getEntity();
		if (!(attacker instanceof ServerPlayer killer) || killer.getUUID().equals(victim.getUUID())) {
			return;
		}

		ItemStack sourceWeapon = source.getWeaponItem();
		ItemStack weapon = sourceWeapon == null || sourceWeapon.isEmpty() ? ItemStack.EMPTY : sourceWeapon.copy();
		if (!BeheadedConfig.isItemAllowed(weapon)) {
			return;
		}

		long now = victim.level().getServer().overworld().getGameTime();
		RECENT_HITS.put(victim.getUUID(),
				new RecentHit(killer.getUUID(), killer.getGameProfile().name(), weapon, now));
	}

	static RecentHit consume(UUID victimId, long now) {
		RecentHit hit = RECENT_HITS.remove(victimId);
		if (hit == null || BeheadedConfig.killWindowTicks() <= 0L) {
			return null;
		}

		long elapsed = now - hit.gameTime();
		if (elapsed < 0L || elapsed > BeheadedConfig.killWindowTicks()) {
			return null;
		}
		return hit;
	}
}
