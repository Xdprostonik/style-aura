package com.example.styleaura;

import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.KillAuraEngine;
import com.example.styleaura.hud.AuraHud;
import com.example.styleaura.input.HotkeyPoller;
import com.example.styleaura.profile.ProfileManager;
import com.example.styleaura.render.GlassShader;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class StyleAuraClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ConfigManager.load();
		GlassShader.registerKey();
		AuraHud.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			HotkeyPoller.onEndClientTick(client);
			KillAuraEngine.tick(client);
			ProfileManager.tick(client);
			ConfigManager.tick();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ConfigManager.flush());
	}
}
