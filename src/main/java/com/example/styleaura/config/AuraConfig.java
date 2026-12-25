package com.example.styleaura.config;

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
