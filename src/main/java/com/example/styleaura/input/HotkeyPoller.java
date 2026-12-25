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
		long windowHandle = client.getWindow().getHandle();
		boolean hotkeyDown = config.hotkeyType == AuraConfig.HotkeyType.KEYBOARD
				? InputUtil.isKeyPressed(windowHandle, config.hotkeyCode)
				: GLFW.glfwGetMouseButton(windowHandle, config.hotkeyCode) == GLFW.GLFW_PRESS;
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
}
