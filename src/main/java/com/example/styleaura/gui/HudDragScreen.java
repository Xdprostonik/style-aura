package com.example.styleaura.gui;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.hud.AuraHud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * Режим перетаскивания HUD: панель следует за курсором,
 * левый клик сохраняет позицию в конфиг, Esc отменяет. Возврат — в родительский экран.
 */
public final class HudDragScreen extends Screen {
	private final Screen parent;
	private AuraHud.Lines lastLines;
	private int lastX;
	private int lastY;
	private int lastW;
	private int lastH;
	private boolean saved;

	public HudDragScreen(Screen parent) {
		super(Text.translatable("styleaura.hud.drag"));
		this.parent = parent;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.textRenderer == null) {
			return;
		}
		AuraConfig cfg = ConfigManager.get();
		AuraHud.Lines lines = AuraHud.buildLines(cfg, client);
		float s = AuraHud.hudScale(cfg);
		int effW = Math.round(AuraHud.panelWidth(lines) * s);
		int effH = Math.round(AuraHud.panelHeight() * s);
		int x = clamp(mouseX, 0, Math.max(0, this.width - effW));
		int y = clamp(mouseY, 0, Math.max(0, this.height - effH));
		lastLines = lines;
		lastX = x;
		lastY = y;
		lastW = effW;
		lastH = effH;
		AuraHud.drawCard(context, cfg, client, lines, x, y);
		context.drawCenteredTextWithShadow(this.textRenderer,
				Text.translatable("styleaura.drag.hint"), this.width / 2, this.height - 24, 0xFFFFFF);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && lastLines != null) {
			AuraConfig cfg = ConfigManager.get();
			cfg.hudX = lastX;
			cfg.hudY = lastY;
			ConfigManager.markDirty();
			ConfigManager.flush();
			saved = true;
			if (this.client != null) {
				this.client.setScreen(parent);
			}
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public void close() {
		if (this.client != null) {
			this.client.setScreen(parent);
		} else {
			super.close();
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}
}
