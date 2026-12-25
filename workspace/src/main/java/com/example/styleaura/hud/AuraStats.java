package com.example.styleaura.hud;

public final class AuraStats {
	public static long attacks = 0;
	public static long kills = 0;
	public static long activeMs = 0;
	public static double sumDistance = 0;

	private static long lastActiveSeenMs;

	private AuraStats() {
	}

	public static void onAttack(double dist) {
		attacks++;
		sumDistance += dist;
	}

	public static void onKill() {
		kills++;
	}

	public static double avgDistance() {
		return attacks == 0 ? 0 : sumDistance / attacks;
	}

	/** Накапливает время работы модуля (вызывается из тика движка, пока модуль включён). */
	public static void tickActive(long nowMs) {
		if (lastActiveSeenMs != 0L) {
			long delta = nowMs - lastActiveSeenMs;
			if (delta > 0L && delta <= 1000L) {
				activeMs += delta;
			}
		}
		lastActiveSeenMs = nowMs;
	}

	public static void reset() {
		attacks = 0;
		kills = 0;
		activeMs = 0;
		sumDistance = 0;
		lastActiveSeenMs = 0L;
	}
}
