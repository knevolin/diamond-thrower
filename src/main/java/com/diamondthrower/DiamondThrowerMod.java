package com.diamondthrower;

import com.diamondthrower.command.DiamondThrowerCommand;
import com.diamondthrower.entity.ModEntityTypes;
import com.diamondthrower.item.ModItems;
import com.diamondthrower.spawn.DiamondThrowerSpawner;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Общая точка входа: выполняется и на клиенте, и на выделенном сервере. */
public class DiamondThrowerMod implements ModInitializer {
	public static final String MOD_ID = "diamond_thrower";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModEntityTypes.initialize();
		ModItems.initialize();
		DiamondThrowerSpawner.initialize();
		DiamondThrowerCommand.initialize();
		LOGGER.info("Diamond Thrower: common init");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
