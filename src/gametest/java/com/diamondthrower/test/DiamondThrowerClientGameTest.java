package com.diamondthrower.test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.ModConstants;
import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.ModEntityTypes;
import com.diamondthrower.item.ModItems;
import com.diamondthrower.spawn.DiamondThrowerSpawner;
import com.diamondthrower.spawn.SpawnerData;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("UnstableApiUsage")
public class DiamondThrowerClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if ("command".equals(System.getenv("DT_ONLY"))) {
			commandFromChat(context);
			return;
		}

		spawningAndPersistence(context);
		commandFromChat(context);

		// DT_ONLY=spawn: только появление, без долгих проверок движения.
		if ("spawn".equals(System.getenv("DT_ONLY"))) {
			return;
		}

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			server.runCommand("gamemode creative @a");
			server.runCommand("time set noon");
			server.runCommand("item replace entity @a weapon.mainhand with diamond_thrower:diamond_thrower_spawn_egg");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 40");
			context.waitTicks(10);
			// Настоящий правый клик яйцом по земле.
			context.getInput().pressKey(options -> options.keyUse);
			server.waitFor(s -> s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER, e -> true).size() == 1, 100);

			// Для снимка ставим моба лицом к игроку.
			server.runCommand("kill @e[type=diamond_thrower:diamond_thrower]");
			context.waitTicks(30);
			server.runCommand("execute as @a at @s run summon diamond_thrower:diamond_thrower ~ ~ ~3 {Rotation:[160f,0f]}");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 15");
			context.waitTicks(20);
			context.takeScreenshot("stage3-mob");

			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(10);
			boolean inTab = context.computeOnClient(client -> BuiltInRegistries.CREATIVE_MODE_TAB
					.getValueOrThrow(CreativeModeTabs.SPAWN_EGGS).contains(new ItemStack(ModItems.DIAMOND_THROWER_SPAWN_EGG)));

			if (!inTab) {
				throw new AssertionError("spawn egg is missing from the Spawn Eggs tab");
			}

			context.setScreen(() -> null);
			throwingRange(context, server);
			movementCourse(context, server);
		}

		naturalTerrain(context);
	}

	/** Появление рядом с игроком, сохранение счётчиков при перезаходе и уход моба в срок. */
	private static void spawningAndPersistence(ClientGameTestContext context) {
		TestWorldSave save;
		int delayBefore;
		Map<UUID, Integer> livesBefore;

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			save = world.getWorldSave();
			world.getConnection().waitForChunksRender();

			for (int i = 0; i < 20; i++) {
				server.runCommand("diamond_thrower spawn");
			}

			server.runOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
				List<? extends DiamondThrowerEntity> mobs = mobs(s);
				double farthest = mobs.stream().mapToDouble(m -> Math.hypot(m.getX() - player.getX(), m.getZ() - player.getZ())).max().orElse(0);
				DiamondThrowerMod.LOGGER.info("Forced spawns: {}, farthest {}", mobs.size(), farthest);
				check(mobs.size() == 20 && farthest <= 50.0, "20 forced spawns within 48 blocks");
				check(mobs.stream().allMatch(m -> m.getDespawnDelay() > ModConstants.LIFETIME_TICKS - 100), "natural mobs must have a lifetime");

			});

			// Обычный путь, без команды: проматываем попытки. При выключенном правиле появления мобов быть не должно.
			server.runCommand("gamerule spawn_mobs false");
			server.runOnServer(s -> {
				for (int i = 0; i < 500; i++) {
					SpawnerData.get(s).setSpawnDelay(1);
					DiamondThrowerSpawner.tick(s.overworld());
				}

				check(mobs(s).size() == 20, "spawn_mobs=false must disable spawning");
				SpawnerData.get(s).setSpawnDelay(ModConstants.SPAWN_INTERVAL_TICKS);
			});
			server.runCommand("gamerule spawn_mobs true");
			server.runOnServer(s -> {
				int attempts = 0;

				while (mobs(s).size() == 20 && attempts < 500) {
					attempts++;
					SpawnerData.get(s).setSpawnDelay(1);
					DiamondThrowerSpawner.tick(s.overworld());
				}

				DiamondThrowerMod.LOGGER.info("Regular spawn after {} attempts", attempts);
				check(mobs(s).size() == 21 && SpawnerData.get(s).spawnChance() == ModConstants.SPAWN_CHANCE_MIN, "regular spawn must work and reset the chance");
			});
			server.runCommand("execute as @a at @s run summon diamond_thrower:diamond_thrower ~ ~ ~3");
			context.waitTicks(200);
			delayBefore = server.computeOnServer(s -> SpawnerData.get(s).spawnDelay());
			livesBefore = lives(server);
		}

		try (TestSingleplayerContext world = save.open()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			int delayAfter = server.computeOnServer(s -> SpawnerData.get(s).spawnDelay());
			Map<UUID, Integer> livesAfter = lives(server);
			DiamondThrowerMod.LOGGER.info("Reopen: attempt timer {} -> {}, lives {} -> {}", delayBefore, delayAfter, livesBefore.values(), livesAfter.values());
			check(delayBefore < ModConstants.SPAWN_INTERVAL_TICKS - 150 && delayAfter <= delayBefore && delayBefore - delayAfter < 400, "attempt timer must survive reopening");
			check(!livesAfter.isEmpty() && livesAfter.entrySet().stream().allMatch(e -> {
				int before = livesBefore.get(e.getKey());
				return before == 0 ? e.getValue() == 0 : e.getValue() <= before && before - e.getValue() < 400;
			}), "lifetimes must survive reopening");

			// Уход в срок: одному мобу оставляем 100 тиков, остальные должны остаться.
			UUID leaving = livesAfter.entrySet().stream().filter(e -> e.getValue() > 0).findFirst().orElseThrow().getKey();
			check(livesAfter.containsValue(0), "the summoned mob must be loaded");
			server.runCommand("data merge entity %s {DespawnDelay:100}".formatted(leaving));
			context.waitTicks(60);
			check(lives(server).containsKey(leaving), "mob must not leave early");
			context.waitTicks(80);
			Map<UUID, Integer> left = lives(server);
			check(!left.containsKey(leaving) && left.containsValue(0), "only the expired mob must leave");
			DiamondThrowerMod.LOGGER.info("Lifetime: expired mob left, {} remain", left.size());
		}
	}

	/** Команда набирается в чате с клавиатуры, как это делает игрок, до и после перезахода в мир. */
	private static void commandFromChat(ClientGameTestContext context) {
		setLanguage(context, "ru_ru");
		TestWorldSave save;
		int delayBefore;

		try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(ui -> ui.setAllowCommands(true)).create()) {
			save = world.getWorldSave();
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("gamerule spawn_mobs true"); // в тестовых мирах правило выключено
			context.waitTicks(100);
			typeInChat(context, "/diamond_thrower spawn");
			check(world.getServer().computeOnServer(s -> mobs(s).size()) == 1, "typed command must spawn one mob");
			context.takeScreenshot("stage6-command-before");
			delayBefore = world.getServer().computeOnServer(s -> SpawnerData.get(s).spawnDelay());
		}

		try (TestSingleplayerContext world = save.open()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			typeInChat(context, "/diamond_thrower spawn");
			int delayAfter = server.computeOnServer(s -> SpawnerData.get(s).spawnDelay());
			context.takeScreenshot("stage6-command-after");
			int total = lives(server).size();
			DiamondThrowerMod.LOGGER.info("Typed command: timer {} -> {}, mobs {}", delayBefore, delayAfter, total);
			check(delayAfter < delayBefore && total == 2, "timer must continue after reopening");

			typeInChat(context, "/data merge entity @e[type=diamond_thrower:diamond_thrower,limit=1,sort=nearest] {DespawnDelay:200}");
			context.waitTicks(150);
			check(lives(server).size() == 2, "mob must not leave early");
			context.waitTicks(60);
			check(lives(server).size() == 1, "mob must leave after 200 ticks");
			DiamondThrowerMod.LOGGER.info("Typed command: mob left after 200 ticks");
		}

		setLanguage(context, "en_us");
	}

	private static void typeInChat(ClientGameTestContext context, String text) {
		context.getInput().pressKey(options -> options.keyChat);
		context.waitTicks(3);
		context.getInput().typeChars(text);
		context.waitTicks(3);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(10);
	}

	private static void setLanguage(ClientGameTestContext context, String language) {
		context.runOnClient(client -> client.getLanguageManager().setSelected(language));
		context.runOnClient(client -> client.reloadResourcePacks());
		context.waitTicks(100);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static List<? extends DiamondThrowerEntity> mobs(MinecraftServer server) {
		return server.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER, Entity::isAlive);
	}

	private static Map<UUID, Integer> lives(TestServerContext server) {
		return server.computeOnServer(s -> {
			Map<UUID, Integer> result = new HashMap<>();
			mobs(s).forEach(m -> result.put(m.getUUID(), m.getDespawnDelay()));
			return result;
		});
	}

	/** Игрок в выживании стоит на месте; на каждой дистанции моб без ног бросает алмазы, игрок их подбирает. */
	private static void throwingRange(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");

		for (int distance : new int[] {3, 9, 15}) {
			server.runCommand("kill @e[type=!player]");
			server.runCommand("clear @a");
			context.waitTicks(25);
			server.runCommand("execute as @a at @s run summon diamond_thrower:diamond_thrower ~ ~ ~%d {attributes:[{id:\"minecraft:movement_speed\",base:0.0}]}".formatted(distance));
			context.waitTicks(20);
			server.waitFor(s -> !s.overworld().getEntities(EntityTypes.ITEM, e -> e.tickCount >= 6).isEmpty(), 200);
			context.takeScreenshot("stage5-throw-" + distance);
			context.waitTicks(150);
			server.runOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
				int picked = player.getInventory().countItem(Items.DIAMOND);
				DiamondThrowerMod.LOGGER.info("Distance {}: picked {}, health {}", distance, picked, player.getHealth());

				if (picked < 3 || player.getHealth() < player.getMaxHealth()) {
					throw new AssertionError("diamonds must reach the player and cause no damage, distance " + distance);
				}
			});
		}

		server.runCommand("gamemode creative @a");
	}

	/** Полоса препятствий: столбы, ступени и пруд. За минуту игры каждый из 10 мобов должен куда-то уйти. */
	private static void movementCourse(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=diamond_thrower:diamond_thrower]");
		server.runCommand("item replace entity @a weapon.mainhand with air");
		BlockPos center = server.computeOnServer(s -> {
			ServerLevel level = s.overworld();
			BlockPos c = s.getPlayerList().getPlayers().getFirst().blockPosition().offset(0, 0, 14);
			RandomSource random = RandomSource.create(42);

			for (int x = -12; x <= 12; x++) {
				for (int z = -12; z <= 12; z++) {
					boolean border = Math.abs(x) == 12 || Math.abs(z) == 12;

					if (border || random.nextInt(9) == 0) {
						int height = border ? 3 : 1 + random.nextInt(2);

						for (int y = 0; y < height; y++) {
							level.setBlockAndUpdate(c.offset(x, y, z), Blocks.STONE.defaultBlockState());
						}
					} else if (x > 3 && x < 10 && z > 3 && z < 10) {
						level.setBlockAndUpdate(c.offset(x, -1, z), Blocks.WATER.defaultBlockState());
						level.setBlockAndUpdate(c.offset(x, -2, z), Blocks.WATER.defaultBlockState());
					}
				}
			}

			for (int i = 0; i < 10; i++) {
				BlockPos pos = c.offset(i - 5, 0, -6 + i);
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
				level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
				ModEntityTypes.DIAMOND_THROWER.spawn(level, pos, EntitySpawnReason.COMMAND);
			}

			return c;
		});
		// Не наблюдатель: рядом с наблюдателем мобы перестают бродить (как и ванильные).
		server.runCommand("tp @a %d %d %d 0 25".formatted(center.getX(), center.getY() + 3, center.getZ() - 12));

		assertAllMove(context, server, 24, "course");
		context.waitTicks(40);
		context.takeScreenshot("stage4-look");
	}

	/** Обычный мир с холмами, деревьями и водой: мобы вокруг игрока, 40 секунд игры. */
	private static void naturalTerrain(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(ui -> {
			ui.setSeed("diamond");
			ui.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
			ui.setAllowCommands(true);
		}).create()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			server.runCommand("time set noon");
			server.runCommand("execute as @a at @s run spreadplayers ~ ~ 0 1 false @s");

			for (int i = 0; i < 10; i++) {
				server.runCommand("execute as @a at @s run summon diamond_thrower:diamond_thrower ~ ~ ~");
			}

			server.runCommand("execute as @a at @s run spreadplayers ~ ~ 2 12 false @e[type=diamond_thrower:diamond_thrower]");
			context.waitTicks(20);
			assertAllMove(context, server, 16, "terrain");
			context.takeScreenshot("stage4-terrain");
		}
	}

	private static void assertAllMove(ClientGameTestContext context, TestServerContext server, int samples, String name) {
		Map<UUID, Vec3> before = positions(server);
		Map<UUID, Double> farthest = new HashMap<>();
		Map<UUID, Vec3> now = before;

		for (int i = 0; i < samples; i++) {
			context.waitTicks(50);
			now = positions(server);
			now.forEach((id, pos) -> farthest.merge(id, pos.distanceTo(before.get(id)), Math::max));
		}

		DiamondThrowerMod.LOGGER.info("Movement {}: alive {}, farthest {}", name, now.size(),
				farthest.values().stream().map("%.1f"::formatted).toList());

		if (before.size() != 10 || now.size() != 10 || farthest.values().stream().anyMatch(d -> d < 1.5)) {
			throw new AssertionError("some mob got stuck or died: " + name);
		}
	}

	private static Map<UUID, Vec3> positions(TestServerContext server) {
		return server.computeOnServer(s -> {
			Map<UUID, Vec3> result = new HashMap<>();
			s.overworld().getEntities(ModEntityTypes.DIAMOND_THROWER, Entity::isAlive).forEach(e -> result.put(e.getUUID(), e.position()));
			return result;
		});
	}
}
