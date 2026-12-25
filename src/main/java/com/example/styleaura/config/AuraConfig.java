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
	public int accentColor = 0xFF8B5CF6;
	public int textColor = 0xFFF0F0F5;
	// HUD: строгая тёмная карточка без стекла; позиция перетаскивается в HudDragScreen.
	public int hudX = 4;
	public int hudY = 4;
	public int hudBgColor = 0xFF15161C;
	public int hudBgOpacity = 215;
	public int hudCornerRadius = 6;
	public float hudScale = 1.0f;
	// Меню настроек: Liquid Glass карточек (шейдер/SIMPLE fallback, клампы — в sanitize()).
	public boolean menuGlassEnabled = true;
	public boolean menuRefraction = true;
	public boolean menuInnerShadow = true;
	public int menuTintColor = 0xFF7C3AED;
	public int menuOpacity = 80;
	public int menuCornerRadius = 16;
	public int menuBlurRadius = 4;
	public float menuDistortion = 1.2f;
	public int menuHighlight = 30;
	public float menuScale = 1.0f;
	public StyleProfile profile = new StyleProfile();
	public HotkeyType hotkeyType = HotkeyType.KEYBOARD;
	public int hotkeyCode = GLFW.GLFW_KEY_R;

	/**
	 * Сброс только визуальных настроек (стекло меню, HUD-карточка, акцент) к эталонным
	 * значениям. Функциональные настройки (дистанция, приоритет, условия, профиль,
	 * позиция HUD) не трогает. Вызывается при миграции старого конфига и кнопкой в GUI.
	 */
	public void resetVisualSettings() {
		accentColor = 0xFF8B5CF6;
		hudBgColor = 0xFF15161C;
		hudBgOpacity = 215;
		hudCornerRadius = 6;
		hudScale = 1.0f;
		menuGlassEnabled = true;
		menuRefraction = true;
		menuInnerShadow = true;
		menuTintColor = 0xFF7C3AED;
		menuOpacity = 80;
		menuCornerRadius = 16;
		menuBlurRadius = 4;
		menuDistortion = 1.2f;
		menuHighlight = 30;
		menuScale = 1.0f;
	}

	public void sanitize() {
		// Миграция: конфиги, сохранённые старой версией (schemaVersion 1), один раз
		// сбрасывают визуал к новым эталонным значениям — иначе сохранённые
		// menuOpacity/tint навсегда перекрывают дефолты в коде.
		if (schemaVersion < 2) {
			resetVisualSettings();
			schemaVersion = 2;
		}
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
		if (hudX < 0) {
			hudX = 0;
		}
		if (hudY < 0) {
			hudY = 0;
		}
		hudBgOpacity = Math.max(0, Math.min(255, hudBgOpacity));
		hudCornerRadius = Math.max(0, Math.min(15, hudCornerRadius));
		if (!Float.isFinite(hudScale)) {
			hudScale = 1.0f;
		}
		hudScale = Math.max(0.5f, Math.min(2.0f, hudScale));
		menuOpacity = Math.max(0, Math.min(255, menuOpacity));
		menuCornerRadius = Math.max(0, Math.min(25, menuCornerRadius));
		menuBlurRadius = Math.max(0, Math.min(8, menuBlurRadius));
		if (!Float.isFinite(menuDistortion)) {
			menuDistortion = 1.2f;
		}
		menuDistortion = Math.max(0.0f, Math.min(5.0f, menuDistortion));
		menuHighlight = Math.max(0, Math.min(100, menuHighlight));
		if (!Float.isFinite(menuScale)) {
			menuScale = 1.0f;
		}
		menuScale = Math.max(0.5f, Math.min(1.5f, menuScale));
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
