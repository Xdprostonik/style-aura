package com.example.styleaura.input;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import com.example.styleaura.gui.BasicPanelScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class HotkeyPoller {
	private static boolean previousHotkeyDown;
	private static boolean previousPanelKeyDown;

	private HotkeyPoller() {
	}

	public static void onEndClientTick(MinecraftClient client) {
		AuraConfig config = ConfigManager.get();
		// До создания окна (ранние тики/перезапуск) getWindow() может быть null.
		if (client.getWindow() == null) {
			previousHotkeyDown = false;
			previousPanelKeyDown = false;
			return;
		}
		long windowHandle = client.getWindow().getHandle();
		boolean hotkeyDown = config.hotkeyType == AuraConfig.HotkeyType.KEYBOARD
				? isKeyDown(windowHandle, config.hotkeyCode)
				: isMouseButtonDown(windowHandle, config.hotkeyCode);
		boolean panelKeyDown = InputUtil.isKeyPressed(windowHandle, GLFW.GLFW_KEY_BACKSLASH);
		boolean hotkeyPressed = hotkeyDown && !previousHotkeyDown;
		boolean panelKeyPressed = panelKeyDown && !previousPanelKeyDown;
		previousHotkeyDown = hotkeyDown;
		previousPanelKeyDown = panelKeyDown;

		if (client.player == null || client.currentScreen != null) {
			return;
		}

		if (panelKeyPressed) {
			client.setScreen(new BasicPanelScreen());
		}
		if (hotkeyPressed) {
			ModuleState.enabled = !ModuleState.enabled;
		}
	}

	// Невалидный код → GLFW_INVALID_ENUM в error-callback каждый тик; поэтому диапазон проверяем сами.
	private static boolean isKeyDown(long windowHandle, int key) {
		if (key < GLFW.GLFW_KEY_SPACE || key > GLFW.GLFW_KEY_LAST) {
			return false;
		}
		return InputUtil.isKeyPressed(windowHandle, key);
	}

	private static boolean isMouseButtonDown(long windowHandle, int button) {
		if (button < GLFW.GLFW_MOUSE_BUTTON_1 || button > GLFW.GLFW_MOUSE_BUTTON_LAST) {
			return false;
		}
		return GLFW.glfwGetMouseButton(windowHandle, button) == GLFW.GLFW_PRESS;
	}
}
