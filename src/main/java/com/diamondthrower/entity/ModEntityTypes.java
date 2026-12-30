package com.diamondthrower.entity;

import com.diamondthrower.DiamondThrowerMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntityTypes {
	public static final ResourceKey<EntityType<?>> DIAMOND_THROWER_ID =
			ResourceKey.create(Registries.ENTITY_TYPE, DiamondThrowerMod.id("diamond_thrower"));

	// MISC: моб не занимает лимит естественного спавна животных и монстров.
	public static final EntityType<DiamondThrowerEntity> DIAMOND_THROWER = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			DIAMOND_THROWER_ID,
			EntityType.Builder.<DiamondThrowerEntity>of(DiamondThrowerEntity::new, MobCategory.MISC)
					.sized(0.6F, 1.95F)
					.eyeHeight(1.62F)
					.clientTrackingRange(10)
					.build(DIAMOND_THROWER_ID));

	private ModEntityTypes() {
	}

	/** Вызов загружает класс, и выполняются его статические поля (как static-конструктор в C#). */
	public static void initialize() {
		FabricDefaultAttributeRegistry.register(DIAMOND_THROWER, DiamondThrowerEntity.createAttributes());
	}
}
