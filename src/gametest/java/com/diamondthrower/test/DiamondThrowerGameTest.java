package com.diamondthrower.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.diamondthrower.entity.DiamondThrowerEntity;
import com.diamondthrower.entity.ModEntityTypes;
import com.diamondthrower.entity.ai.ThrowDiamondsGoal;
import com.diamondthrower.spawn.DiamondThrowerSpawner;
import com.diamondthrower.spawn.SpawnerData;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Серверные тесты: запускаются на сервере без клиентских классов. Площадка теста 8x8x8. */
public class DiamondThrowerGameTest {
	@GameTest
	public void spawnsWithAttributes(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER, 3, 1, 3);
		helper.assertTrue(mob.isAlive() && mob.getHealth() == 20.0F, "mob must be alive with 20 HP");
		helper.assertTrue(!mob.removeWhenFarAway(1.0E6), "mob must not despawn by distance");
		helper.succeed();
	}

	/** 600 тиков в глубокой воде: воздуха хватает на 300, так что утонувший моб потерял бы здоровье. */
	@GameTest(maxTicks = 700)
	public void doesNotDrown(GameTestHelper helper) {
		room(helper, Blocks.WATER);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER, 3, 1, 3);
		helper.runAfterDelay(600, () -> {
			helper.assertTrue(mob.isAlive() && mob.getHealth() == mob.getMaxHealth(), "mob must not take drowning damage");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 1300)
	public void wanders(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER, 3, 1, 3);
		Vec3 start = mob.position();
		helper.onEachTick(() -> mob.setNoActionTime(0)); // как будто рядом есть игрок
		helper.succeedWhen(() -> helper.assertTrue(mob.position().distanceTo(start) > 2.0, "mob must wander"));
	}

	/** Стена высотой 2 с проходом у края: путь к точке за ней есть только в обход. */
	@GameTest(maxTicks = 300)
	public void walksAroundWall(GameTestHelper helper) {
		room(helper, Blocks.AIR);

		for (int x = 1; x <= 5; x++) {
			helper.setBlock(x, 1, 4, Blocks.STONE);
			helper.setBlock(x, 2, 4, Blocks.STONE);
		}

		DiamondThrowerEntity mob = helper.spawnWithNoFreeWill(ModEntityTypes.DIAMOND_THROWER, 2, 1, 2);
		Vec3 goal = helper.absoluteVec(new Vec3(2.5, 1.0, 6.5));
		// Путь строится, только когда моб уже стоит на земле, поэтому не в тик появления.
		helper.runAfterDelay(10, () -> helper.assertTrue(
				mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 0, 1.0), "path around the wall must exist"));
		helper.succeedWhen(() -> helper.assertTrue(mob.position().distanceTo(goal) < 1.0, "mob must walk around the wall, now at " + helper.relativeVec(mob.position())));
	}

	@GameTest(maxTicks = 100)
	public void looksAtTarget(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 5, 1, 1);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER, 2, 1, 6);
		// Без блуждания: на ходу голова ограничена 75 градусами от туловища и не всегда достаёт до цели.
		mob.removeAllGoals(goal -> !(goal instanceof ThrowDiamondsGoal));
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(headError(mob, pig) < 10.0F, "head must point at the pig, error " + headError(mob, pig));
			helper.succeed();
		});
	}

	/** Себе подобные и стойка для брони – не цели; свинья – цель, пока она ближе 16 блоков. */
	@GameTest(maxTicks = 200)
	public void choosesValidTargets(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER, 2, 1, 2);
		helper.spawnWithNoFreeWill(ModEntityTypes.DIAMOND_THROWER, 4, 1, 2);
		helper.spawn(EntityTypes.ARMOR_STAND, 2, 1, 4);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(targetOf(mob) == null, "own kind and armor stand must be ignored, got " + targetOf(mob));
			LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 5, 1, 5);
			pig.setNoGravity(true);
			helper.runAfterDelay(30, () -> {
				helper.assertTrue(targetOf(mob) == pig, "pig must become the target");
				pig.setPos(pig.getX(), pig.getY() + 20.0, pig.getZ());
				helper.runAfterDelay(30, () -> {
					helper.assertTrue(targetOf(mob) == null, "pig 20 blocks away must be dropped");
					helper.succeed();
				});
			});
		});
	}

	/** Две свиньи: 10 бросков. Проверяем интервал, точность, отсутствие урона и смену цели после 5 бросков. */
	@GameTest(maxTicks = 600)
	public void throwsDiamonds(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		LivingEntity first = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 4);
		LivingEntity second = helper.spawnWithNoFreeWill(EntityTypes.PIG, 6, 1, 6);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER, 2, 1, 1);
		List<Long> throwTicks = new ArrayList<>();
		List<LivingEntity> targets = new ArrayList<>();
		Map<UUID, Double> closest = new LinkedHashMap<>();
		Map<UUID, LivingEntity> aimedAt = new HashMap<>();
		LivingEntity[] lastTarget = new LivingEntity[1];
		helper.onEachTick(() -> {
			for (ItemEntity item : helper.getEntities(EntityTypes.ITEM)) {
				if (item.tickCount <= 1 && !aimedAt.containsKey(item.getUUID())) {
					helper.assertTrue(item.getItem().is(Items.DIAMOND) && item.getItem().getCount() == 1, "must throw one diamond");
					throwTicks.add(helper.getTick());
					targets.add(lastTarget[0]);
					aimedAt.put(item.getUUID(), lastTarget[0]);
				}

				LivingEntity aim = aimedAt.get(item.getUUID());

				if (aim != null) {
					closest.merge(item.getUUID(), Math.sqrt(aim.getBoundingBox().distanceToSqr(item.position())), Math::min);
				}
			}

			lastTarget[0] = targetOf(mob);

			if (throwTicks.size() < 11) {
				return;
			}

			for (int i = 1; i < throwTicks.size(); i++) {
				long gap = throwTicks.get(i) - throwTicks.get(i - 1);
				helper.assertTrue(gap >= 40 && gap <= 45, "throw interval must be 40 ticks, got " + throwTicks);
			}

			LivingEntity other = targets.getFirst() == first ? second : first;
			helper.assertTrue(targets.subList(0, 5).stream().allMatch(t -> t == targets.getFirst())
					&& targets.subList(5, 10).stream().allMatch(t -> t == other), "target must change after 5 throws");
			helper.assertTrue(closest.values().stream().limit(10).allMatch(d -> d < 0.5), "diamonds must reach the target, misses " + closest.values());
			helper.assertTrue(first.getHealth() == first.getMaxHealth() && second.getHealth() == second.getMaxHealth(), "no damage allowed");
			helper.succeed();
		});
	}

	/** Другой цели нет: после 5 бросков моб продолжает бросать в ту же. */
	@GameTest(maxTicks = 500)
	public void keepsSingleTarget(GameTestHelper helper) {
		room(helper, Blocks.AIR);
		LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 5, 1, 5);
		DiamondThrowerEntity mob = helper.spawn(ModEntityTypes.DIAMOND_THROWER, 2, 1, 2);
		Set<UUID> diamonds = new HashSet<>();
		helper.onEachTick(() -> helper.getEntities(EntityTypes.ITEM).forEach(item -> diamonds.add(item.getUUID())));
		helper.succeedWhen(() -> helper.assertTrue(diamonds.size() >= 7 && targetOf(mob) == pig, "must keep throwing at the only target"));
	}

	/** Шансы как у торговца: 26%, 51%, 76%, 76%... и затем 1 из 10. Расчётное среднее – 14.1 попытки. */
	@GameTest
	public void spawnChancesMatchTrader(GameTestHelper helper) {
		RandomSource random = RandomSource.create(1);
		int spawns = 20000;
		int attempts = 0;

		for (int i = 0; i < spawns; i++) {
			SpawnerData data = new SpawnerData();
			boolean spawned = false;

			while (!spawned) {
				attempts++;
				spawned = DiamondThrowerSpawner.rollChance(data, random) && DiamondThrowerSpawner.rollOneIn(random);
			}
		}

		double average = (double) attempts / spawns;
		helper.assertTrue(average > 13.6 && average < 14.7, "average attempts must be about 14.1, got " + average);
		helper.succeed();
	}

	private static @Nullable LivingEntity targetOf(DiamondThrowerEntity mob) {
		ThrowDiamondsGoal goal = mob.getGoalSelector().getAvailableGoals().stream()
				.map(WrappedGoal::getGoal)
				.filter(ThrowDiamondsGoal.class::isInstance)
				.map(ThrowDiamondsGoal.class::cast)
				.findFirst().orElseThrow();
		return goal.getTarget();
	}

	private static float headError(LivingEntity mob, LivingEntity target) {
		double yaw = Math.toDegrees(Math.atan2(target.getZ() - mob.getZ(), target.getX() - mob.getX())) - 90.0;
		return Math.abs(Mth.wrapDegrees((float) yaw - mob.getYHeadRot()));
	}

	/** Каменная комната без крыши, чтобы соседние тесты не видели друг друга. */
	private static void room(GameTestHelper helper, Block filling) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
				helper.setBlock(x, 0, z, Blocks.STONE);

				for (int y = 1; y <= 4; y++) {
					helper.setBlock(x, y, z, wall ? Blocks.STONE : y <= 3 ? filling : Blocks.AIR);
				}
			}
		}
	}
}
