package com.example.styleaura.render;

import com.example.styleaura.config.AuraConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Точка входа Liquid Glass для HUD: выбирает SHADER или SIMPLE по настройкам,
 * наличию Iris и состоянию latch-ов ошибок, рисует фон панели, тёмный хедер
 * и тёмные карточки строк поверх стекла. При выключенном стекле ничего не рисует
 * (старое поведение — голый текст).
 */
public final class GlassRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger("style-aura");

	private static boolean irisChecked;
	private static boolean irisPresent;
	private static boolean loggedFailure;

	private GlassRenderer() {
	}

	public static void drawPanelBackground(DrawContext ctx, AuraConfig cfg, int x, int y, int w, int h) {
		if (ctx == null || cfg == null || !cfg.glassEnabled || w <= 0 || h <= 0) {
			return;
		}
		if (useShader(cfg)) {
			try {
				MinecraftClient client = MinecraftClient.getInstance();
				if (client != null && BackdropCapture.captureIfNeeded(client)) {
					Window window = client.getWindow();
					if (window != null && GlassShader.draw(ctx, client, cfg, x, y, w, h,
							BackdropCapture.textureId(),
							window.getFramebufferWidth(), window.getFramebufferHeight(),
							(float) window.getScaleFactor())) {
						return;
					}
				}
			} catch (Throwable t) {
				if (!loggedFailure) {
					loggedFailure = true;
					LOGGER.error("Liquid Glass: panel draw failed, falling back to SIMPLE", t);
				}
			}
		}
		drawSimplePanel(ctx, cfg, x, y, w, h);
	}

	public static void drawHeader(DrawContext ctx, AuraConfig cfg, int x, int y, int w, int headerHeight) {
		if (ctx == null || cfg == null || !cfg.glassEnabled || w <= 0 || headerHeight <= 0) {
			return;
		}
		RoundedRectRenderer.fillRounded(ctx, x, y, w, headerHeight, cfg.cornerRadius, cfg.headerColor,
				RoundedRectRenderer.CORNER_TOP_LEFT | RoundedRectRenderer.CORNER_TOP_RIGHT);
	}

	public static void drawRow(DrawContext ctx, AuraConfig cfg, int x, int y, int w, int h) {
		if (ctx == null || cfg == null || !cfg.glassEnabled || w <= 0 || h <= 0) {
			return;
		}
		int radius = Math.min(4, Math.max(0, cfg.cornerRadius));
		RoundedRectRenderer.fillRounded(ctx, x, y, w, h, radius, cfg.rowColor,
				RoundedRectRenderer.CORNERS_ALL);
	}

	private static boolean useShader(AuraConfig cfg) {
		if (cfg.glassMode == AuraConfig.GlassMode.SIMPLE) {
			return false;
		}
		if (GlassShader.failed() || BackdropCapture.failed()) {
			return false;
		}
		return !irisPresent();
	}

	private static boolean irisPresent() {
		if (!irisChecked) {
			irisChecked = true;
			try {
				irisPresent = FabricLoader.getInstance().isModLoaded("iris");
			} catch (Throwable t) {
				irisPresent = false;
			}
		}
		return irisPresent;
	}

	private static void drawSimplePanel(DrawContext ctx, AuraConfig cfg, int x, int y, int w, int h) {
		float opacity = Math.max(0.0f, Math.min(1.0f, cfg.glassOpacity));
		float highlight = Math.max(0.0f, Math.min(1.0f, cfg.borderHighlight));
		int alpha = Math.round(opacity * 255.0f);
		int fill = (cfg.glassTintColor & 0x00FFFFFF) | (alpha << 24);
		int top = mixTowardWhite(fill, highlight * 1.6f);
		int side = mixTowardWhite(fill, highlight);
		int bottom = mixTowardWhite(fill, highlight * 0.6f);
		RoundedRectRenderer.drawPanel(ctx, x, y, w, h, cfg.cornerRadius, fill, top, side, bottom);
	}

	private static int mixTowardWhite(int argb, float t) {
		float f = Math.max(0.0f, Math.min(1.0f, t));
		int a = (argb >>> 24) & 0xFF;
		int r = (argb >>> 16) & 0xFF;
		int g = (argb >>> 8) & 0xFF;
		int b = argb & 0xFF;
		r = Math.round(r + (255 - r) * f);
		g = Math.round(g + (255 - g) * f);
		b = Math.round(b + (255 - b) * f);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
