package com.diamondthrower.entity;

import com.diamondthrower.entity.ai.PausableMoveControl;
import com.diamondthrower.entity.ai.ThrowDiamondsGoal;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Моб, который бросает алмазы. PathfinderMob – базовый класс мобов, умеющих искать путь. */
public class DiamondThrowerEntity extends PathfinderMob {
	/** Предел длины пути. Со стандартными 16 блоками обход стены обрывается на полпути. */
	private static final float PATH_LENGTH = 48.0F;

	private final PausableMoveControl pausableMoveControl;
	/** Сколько тиков осталось жить. 0 – без ограничения (моб из яйца). */
	private int despawnDelay;

	public DiamondThrowerEntity(EntityType<? extends DiamondThrowerEntity> type, Level level) {
		super(type, level);
		this.pausableMoveControl = new PausableMoveControl(this);
		this.moveControl = this.pausableMoveControl;
		this.getNavigation().setRequiredPathLength(PATH_LENGTH);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25);
	}

	public PausableMoveControl getPausableMoveControl() {
		return this.pausableMoveControl;
	}

	/** Меньше число – выше приоритет. Цели с разными флагами (MOVE, LOOK, JUMP) работают одновременно. */
	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new ThrowDiamondsGoal(this));
		this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
	}

	/** Моб не исчезает из-за расстояния до игрока. */
	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	public void setDespawnDelay(int despawnDelay) {
		this.despawnDelay = despawnDelay;
	}

	public int getDespawnDelay() {
		return this.despawnDelay;
	}

	/** Как у торговца: по истечении срока моб уходит. */
	@Override
	public void aiStep() {
		super.aiStep();

		if (!this.level().isClientSide() && this.despawnDelay > 0 && --this.despawnDelay == 0) {
			this.discard();
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("DespawnDelay", this.despawnDelay);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.despawnDelay = input.getIntOr("DespawnDelay", 0);
	}
}
