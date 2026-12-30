package com.diamondthrower.spawn;

import com.diamondthrower.DiamondThrowerMod;
import com.diamondthrower.ModConstants;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Состояние появления, которое хранится в папке мира. Codec – описание сериализации, как JsonConverter в C#. */
public class SpawnerData extends SavedData {
	private static final Codec<SpawnerData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("spawn_delay", ModConstants.SPAWN_INTERVAL_TICKS).forGetter(SpawnerData::spawnDelay),
			Codec.INT.optionalFieldOf("spawn_chance", ModConstants.SPAWN_CHANCE_MIN).forGetter(SpawnerData::spawnChance)
	).apply(i, SpawnerData::new));
	private static final SavedDataType<SpawnerData> TYPE =
			new SavedDataType<>(DiamondThrowerMod.id("spawner"), SpawnerData::new, CODEC, null);

	private int spawnDelay;
	private int spawnChance;

	public SpawnerData() {
		this(ModConstants.SPAWN_INTERVAL_TICKS, ModConstants.SPAWN_CHANCE_MIN);
	}

	private SpawnerData(int spawnDelay, int spawnChance) {
		this.spawnDelay = spawnDelay;
		this.spawnChance = spawnChance;
	}

	public static SpawnerData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Тиков до следующей попытки. */
	public int spawnDelay() {
		return this.spawnDelay;
	}

	public void setSpawnDelay(int spawnDelay) {
		this.spawnDelay = spawnDelay;
		this.setDirty();
	}

	public int spawnChance() {
		return this.spawnChance;
	}

	public void setSpawnChance(int spawnChance) {
		this.spawnChance = spawnChance;
		this.setDirty();
	}
}
