package quikslime.beheaded.drop;

import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

public record KillContext(
		UUID victimId,
		String victimName,
		ResolvableProfile victimProfile,
		UUID killerId,
		String killerName,
		ItemStack weapon,
		ResourceKey<Level> dimension,
		long gameTime,
		String damageType,
		@Nullable String directEntityType,
		boolean direct) {

	public static KillContext fromDeath(ServerPlayer victim, ServerPlayer killer, DamageSource source) {
		GameProfile victimGameProfile = victim.getGameProfile();
		ItemStack sourceWeapon = source.getWeaponItem();
		ItemStack weapon = sourceWeapon == null || sourceWeapon.isEmpty() ? ItemStack.EMPTY : sourceWeapon.copy();

		Entity directEntity = source.getDirectEntity();
		String directEntityType = null;
		if (directEntity != null) {
			Identifier entityTypeKey = BuiltInRegistries.ENTITY_TYPE.getKey(directEntity.getType());
			directEntityType = entityTypeKey != null ? entityTypeKey.toString() : directEntity.getType().toShortString();
		}

		String damageType = source.typeHolder().unwrapKey()
				.map(key -> key.identifier().toString())
				.orElse(source.getMsgId());

		return new KillContext(
				victim.getUUID(),
				victimGameProfile.name(),
				ResolvableProfile.createResolved(victimGameProfile),
				killer.getUUID(),
				killer.getGameProfile().name(),
				weapon,
				victim.level().dimension(),
				victim.level().getGameTime(),
				damageType,
				directEntityType,
				source.isDirect());
	}
}
