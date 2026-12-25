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
	// Liquid Glass HUD: настройки стеклянной панели (shader/SIMPLE fallback, клампы — в sanitize()).
	public boolean glassEnabled = true;
	public GlassMode glassMode = GlassMode.AUTO;
	public int glassTintColor = 0xFF5B2FC9;
	public float glassOpacity = 0.45f;
	public int cornerRadius = 8;
	public float distortionStrength = 0.35f;
	public int distortionEdgeWidth = 10;
	public int blurRadius = 4;
	public float borderHighlight = 0.30f;
	public int accentColor = 0xFF5CE6A8;
	public int textColor = 0xFFF0F0F5;
	public int headerColor = 0xE61E1F22;
	public int rowColor = 0xFF1E1F22;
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
		if (glassMode == null) {
			glassMode = GlassMode.AUTO;
		}
		if (!Float.isFinite(glassOpacity)) {
			glassOpacity = 0.45f;
		}
		glassOpacity = Math.max(0.0f, Math.min(1.0f, glassOpacity));
		cornerRadius = Math.max(0, Math.min(16, cornerRadius));
		if (!Float.isFinite(distortionStrength)) {
			distortionStrength = 0.35f;
		}
		distortionStrength = Math.max(0.0f, Math.min(1.0f, distortionStrength));
		distortionEdgeWidth = Math.max(2, Math.min(24, distortionEdgeWidth));
		blurRadius = Math.max(0, Math.min(8, blurRadius));
		if (!Float.isFinite(borderHighlight)) {
			borderHighlight = 0.30f;
		}
		borderHighlight = Math.max(0.0f, Math.min(1.0f, borderHighlight));
	}

	public enum GlassMode {
		AUTO,
		SHADER,
		SIMPLE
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
