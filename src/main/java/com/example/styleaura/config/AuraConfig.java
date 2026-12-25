package com.example.styleaura.config;

import com.example.styleaura.profile.StyleProfile;
import org.lwjgl.glfw.GLFW;

public final class AuraConfig {
	public int schemaVersion = 1;
	public double range = 3.0;
	public boolean tpsSync = false;
	public int intervalTicks = 4;
	public int baseIntervalMs = 200;
	public Priority priority = Priority.CLOSEST;
	public boolean onlyWithSword = true;
	public boolean dontHitWhileMining = true;
	public boolean dontHitInInventory = true;
	public boolean dontHitWhileEating = true;
	public boolean disableOnDeathOrKill = false;
	public boolean applyProfile = false;
	public boolean hudEnabled = true;
	public boolean hudShowTargetBox = true;
	public StyleProfile profile = new StyleProfile();
	public HotkeyType hotkeyType = HotkeyType.KEYBOARD;
	public int hotkeyCode = GLFW.GLFW_KEY_R;

	public void sanitize() {
		schemaVersion = 1;
		if (!Double.isFinite(range)) {
			range = 3.0;
		}
		range = Math.max(1.0, Math.min(6.0, range));
		intervalTicks = Math.max(1, Math.min(20, intervalTicks));
		baseIntervalMs = Math.max(50, Math.min(2000, baseIntervalMs));
		if (priority == null) {
			priority = Priority.CLOSEST;
		}
		if (hotkeyType == null) {
			hotkeyType = HotkeyType.KEYBOARD;
		}
		if (profile == null) {
			profile = new StyleProfile();
		}
		if (profile.sampleCount < 0) {
			profile.sampleCount = 0;
		}
		if (profile.avgIntervalMs < 0) {
			profile.avgIntervalMs = 200;
		}
		if (profile.p90IntervalMs < 0) {
			profile.p90IntervalMs = 300;
		}
		if (!Float.isFinite(profile.avgAimErrorDeg) || profile.avgAimErrorDeg < 0) {
			profile.avgAimErrorDeg = 6.0f;
		}
		if (!Float.isFinite(profile.avgDistance) || profile.avgDistance < 0) {
			profile.avgDistance = 3.0f;
		}
	}

	public enum Priority {
		CLOSEST,
		LOW_HP,
		FOV
	}

	public enum HotkeyType {
		KEYBOARD,
		MOUSE
	}
}
