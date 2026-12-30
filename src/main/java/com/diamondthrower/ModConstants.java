package com.diamondthrower;

/** Все настраиваемые числа мода. 20 тиков = 1 секунда. */
public final class ModConstants {
	/** Радиус поиска цели, в блоках. */
	public static final double TARGET_RADIUS = 16.0;
	/** Интервал между бросками: 2 секунды. */
	public static final int THROW_INTERVAL_TICKS = 40;
	/** Сколько алмазов бросить, прежде чем искать другую цель. */
	public static final int THROWS_PER_TARGET = 5;

	/** Интервал между попытками появления: 2 минуты. У странствующего торговца 24000. */
	public static final int SPAWN_INTERVAL_TICKS = 2400;
	/** Шанс попытки в процентах: начальный, прибавка после каждой неудачи и предел. Как у торговца. */
	public static final int SPAWN_CHANCE_MIN = 25;
	public static final int SPAWN_CHANCE_INCREASE = 25;
	public static final int SPAWN_CHANCE_MAX = 75;
	/** Вторая проверка торговца: из прошедших шанс попыток срабатывает одна из десяти. */
	public static final int SPAWN_ONE_IN = 10;
	/** Наибольшее расстояние до игрока по горизонтали, в блоках. */
	public static final int SPAWN_RADIUS = 48;
	/** Сколько раз искать безопасное место за одну попытку. */
	public static final int SPAWN_POSITION_ATTEMPTS = 10;
	/** Время жизни моба, появившегося самостоятельно: около 40 минут. */
	public static final int LIFETIME_TICKS = 48000;

	private ModConstants() {
	}
}
