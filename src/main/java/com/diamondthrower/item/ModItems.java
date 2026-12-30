package com.diamondthrower.item;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.entity.ModEntityTypes;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public final class ModItems {
	public static final ResourceKey<Item> DIAMOND_THROWER_SPAWN_EGG_ID =
			ResourceKey.create(Registries.ITEM, DiamondThrowerMod.id("diamond_thrower_spawn_egg"));

	// Свойства те же, что у ванильных яиц в Items.registerSpawnEgg.
	public static final Item DIAMOND_THROWER_SPAWN_EGG = Registry.register(
			BuiltInRegistries.ITEM,
			DIAMOND_THROWER_SPAWN_EGG_ID,
			new SpawnEggItem(new Item.Properties()
					.spawns(ModEntityTypes.DIAMOND_THROWER)
					.dispensed(DispenseBehaviorIds.SPAWN_EGG)
					.setId(DIAMOND_THROWER_SPAWN_EGG_ID)));

	private ModItems() {
	}

	public static void initialize() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(tab -> tab.accept(DIAMOND_THROWER_SPAWN_EGG));
	}
}
