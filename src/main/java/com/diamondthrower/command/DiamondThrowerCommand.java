package com.diamondthrower.command;

import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.spawn.DiamondThrowerSpawner;
import com.diamondthrower.spawn.SpawnerData;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** Отладочная команда /diamond_thrower spawn: попытка появления со 100% шансом. Нужны права оператора. */
public final class DiamondThrowerCommand {
	private DiamondThrowerCommand() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(
				Commands.literal("diamond_thrower")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.then(Commands.literal("spawn").executes(c -> spawn(c.getSource())))));
	}

	private static int spawn(CommandSourceStack source) {
		DiamondThrowerEntity mob = DiamondThrowerSpawner.forceSpawn(source.getServer().overworld());

		if (mob == null) {
			source.sendFailure(Component.translatable("commands.diamond_thrower.spawn.failure"));
			return 0;
		}

		int delay = SpawnerData.get(source.getServer()).spawnDelay();
		source.sendSuccess(() -> Component.translatable("commands.diamond_thrower.spawn.success",
				mob.getBlockX(), mob.getBlockY(), mob.getBlockZ(), delay), true);
		return 1;
	}
}
