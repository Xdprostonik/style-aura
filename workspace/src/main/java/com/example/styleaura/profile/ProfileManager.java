package com.example.styleaura.profile;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;

public final class ProfileManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("style-aura");
	private static final int MAX = 400;
	private static final long MAX_GAP_MS = 3000L;
	private static final int MIN_SAMPLES = 8;
	private static final int REBUILD_EVERY_SAMPLES = 20;

	private static final long[] intervals = new long[MAX];
	private static final float[] errors = new float[MAX];
	private static final float[] dists = new float[MAX];
	private static int count;
	private static int idx;
	private static int lastRebuildCount;
	private static long lastAttackMs;
	private static long lastApplyMs;
	private static boolean logged;

	private ProfileManager() {
	}

	public static void onPlayerAttack(PlayerEntity player, Entity target) {
		if (player == null || target == null || target == player) {
			return;
		}
		// Учимся только на ручных ударах: удары самой ауры в выборку не попадают.
		if (ModuleState.enabled) {
			return;
		}
		long now = System.currentTimeMillis();
		long previous = lastAttackMs;
		lastAttackMs = now;
		if (previous == 0L) {
			return;
		}
		long gap = now - previous;
		if (gap > MAX_GAP_MS || gap < 40L) {
			return;
		}
		intervals[idx] = gap;
		errors[idx] = aimError(player, target);
		dists[idx] = (float) player.getPos().distanceTo(target.getPos());
		idx = (idx + 1) % MAX;
		if (count < MAX) {
			count++;
		}
		// Пересборка — по приросту выборки, а не по count % 20: когда буфер полон,
		// count перестаёт расти и условие ТЗ срабатывало на КАЖДЫЙ удар (сортировка 3×400).
		if (count - lastRebuildCount >= REBUILD_EVERY_SAMPLES) {
			rebuild(false);
		}
	}

	public static void rebuild(boolean force) {
		if (count < MIN_SAMPLES) {
			return;
		}
		lastRebuildCount = count;
		long[] sortedIntervals = Arrays.copyOf(intervals, count);
		float[] sortedErrors = Arrays.copyOf(errors, count);
		float[] sortedDistances = Arrays.copyOf(dists, count);
		Arrays.sort(sortedIntervals);
		Arrays.sort(sortedErrors);
		Arrays.sort(sortedDistances);

		StyleProfile profile = profile();
		profile.sampleCount = count;
		profile.avgIntervalMs = avg(sortedIntervals);
		// Nearest-rank для p90: индекс по ТЗ (floor(0.9*n)) для малых n давал максимум выборки.
		int p90Index = (int) Math.ceil(sortedIntervals.length * 0.9) - 1;
		p90Index = Math.max(0, Math.min(sortedIntervals.length - 1, p90Index));
		profile.p90IntervalMs = sortedIntervals[p90Index];
		profile.avgAimErrorDeg = avgF(sortedErrors);
		profile.avgDistance = avgF(sortedDistances);
		profile.updatedAtMs = System.currentTimeMillis();
		ConfigManager.markDirty();
	}

	public static void clear() {
		count = 0;
		idx = 0;
		lastRebuildCount = 0;
		lastAttackMs = 0L;
		StyleProfile profile = profile();
		profile.sampleCount = 0;
		profile.avgIntervalMs = 200;
		profile.p90IntervalMs = 300;
		profile.avgAimErrorDeg = 6.0f;
		profile.avgDistance = 3.0f;
		profile.updatedAtMs = 0L;
		ConfigManager.markDirty();
	}

	private static StyleProfile profile() {
		AuraConfig config = ConfigManager.get();
		if (config.profile == null) {
			config.profile = new StyleProfile();
		}
		return config.profile;
	}

	/** Профиль — статистическая модель, НЕ нейросеть: применяет средний интервал ручных ударов. */
	public static void tick(MinecraftClient client) {
		AuraConfig cfg = ConfigManager.get();
		if (!cfg.applyProfile) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now - lastApplyMs < 1000L) {
			return;
		}
		lastApplyMs = now;
		StyleProfile profile = cfg.profile;
		if (profile == null || profile.sampleCount < MIN_SAMPLES) {
			return;
		}
		if (cfg.tpsSync) {
			long rounded = Math.round(profile.avgIntervalMs / 50.0);
			if (rounded < 1L) {
				rounded = 1L;
			}
			if (rounded > 20L) {
				rounded = 20L;
			}
			int ticks = (int) rounded;
			if (cfg.intervalTicks != ticks) {
				cfg.intervalTicks = ticks;
				ConfigManager.markDirty();
			}
		} else {
			long clamped = profile.avgIntervalMs;
			if (clamped < 50L) {
				clamped = 50L;
			}
			if (clamped > 2000L) {
				clamped = 2000L;
			}
			int intervalMs = (int) clamped;
			if (cfg.baseIntervalMs != intervalMs) {
				cfg.baseIntervalMs = intervalMs;
				ConfigManager.markDirty();
			}
		}
	}

	public static void logOnce(Throwable throwable) {
		if (logged) {
			return;
		}
		logged = true;
		LOGGER.error("Profile error", throwable);
	}

	private static float aimError(PlayerEntity player, Entity target) {
		Vec3d eye = player.getEyePos();
		Vec3d to = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.8, target.getZ()).subtract(eye);
		if (to.lengthSquared() < 1.0E-4) {
			return 0f;
		}
		double dot = Math.max(-1.0, Math.min(1.0,
				player.getRotationVec(1.0f).normalize().dotProduct(to.normalize())));
		return (float) Math.toDegrees(Math.acos(dot));
	}

	private static long avg(long[] values) {
		long sum = 0;
		for (long value : values) {
			sum += value;
		}
		return values.length == 0 ? 0 : sum / values.length;
	}

	private static float avgF(float[] values) {
		float sum = 0;
		for (float value : values) {
			sum += value;
		}
		return values.length == 0 ? 0f : sum / values.length;
	}
}
