package com.example.styleaura.render;

import com.example.styleaura.config.AuraConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Фон карточек меню: шейдерное стекло (захват фона + рефракция + внутренняя
 * тень + блик) либо SIMPLE-полупрозрачная заливка. Шейдер участвует только
 * когда стекло меню включено, Iris отсутствует, а latch-и ошибок чисты.
 * Маппинг настроек меню в юниформы шейдера живёт здесь и только здесь.
 */
public final class GlassRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger("style-aura");

	// Ширина зоны рефракции/внутренней тени у краёв карточки, GUI-пиксели.
	private static final float EDGE_WIDTH_GUI_PX = 14.0f;

	private static boolean irisChecked;
	private static boolean irisPresent;
	private static boolean loggedFailure;

	private GlassRenderer() {
	}

	public static void drawCardBackground(DrawContext ctx, AuraConfig cfg, int x, int y, int w, int h) {
		if (ctx == null || cfg == null || w <= 0 || h <= 0) {
			return;
		}
		if (cfg.menuGlassEnabled && useShader()) {
			try {
				MinecraftClient client = MinecraftClient.getInstance();
				if (client != null && BackdropCapture.captureIfNeeded(client)) {
					Window window = client.getWindow();
					if (window != null && GlassShader.draw(ctx, client, x, y, w, h,
							cfg.menuTintColor,
							cfg.menuOpacity / 255.0f,
							cfg.menuCornerRadius,
							// Слайдер 0..5 -> юниформ 0..0.8 (0.8 — очень сильная линза у краёв).
							cfg.menuRefraction ? cfg.menuDistortion * 0.16f : 0.0f,
							(float) cfg.menuBlurRadius,
							EDGE_WIDTH_GUI_PX,
							cfg.menuHighlight / 100.0f,
							cfg.menuInnerShadow ? 0.8f : 0.0f,
							BackdropCapture.textureId(),
							window.getFramebufferWidth(), window.getFramebufferHeight(),
							(float) window.getScaleFactor())) {
						return;
					}
				}
			} catch (Throwable t) {
				if (!loggedFailure) {
					loggedFailure = true;
					LOGGER.error("Liquid Glass: menu card draw failed, falling back to SIMPLE", t);
				}
			}
		}
		drawSimpleCard(ctx, cfg, x, y, w, h);
	}

	private static boolean useShader() {
		return !GlassShader.failed() && !BackdropCapture.failed() && !irisPresent();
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

	private static void drawSimpleCard(DrawContext ctx, AuraConfig cfg, int x, int y, int w, int h) {
		// SIMPLE держит ту же «честную» альфу, что и шейдер: база + доля от ползунка.
		float opacity = Math.max(0, Math.min(255, cfg.menuOpacity)) / 255.0f;
		int alpha = Math.round(255.0f * Math.max(0.0f, Math.min(0.85f, 0.15f + opacity * 0.55f)));
		int fill = (cfg.menuTintColor & 0x00FFFFFF) | (alpha << 24);
		float highlight = Math.max(0, Math.min(100, cfg.menuHighlight)) / 100.0f;
		int top = mixTowardWhite(fill, highlight * 1.2f);
		int side = mixTowardWhite(fill, highlight * 0.7f);
		int bottom = mixTowardWhite(fill, highlight * 0.35f);
		RoundedRectRenderer.drawPanel(ctx, x, y, w, h, cfg.menuCornerRadius, fill, top, side, bottom);
		if (cfg.menuInnerShadow && w > 4 && h > 4) {
			int shadow = (Math.max(0, Math.min(255, cfg.menuOpacity)) / 4 << 24);
			ctx.fill(x + 1, y + 1, x + w - 1, y + 3, shadow);
			ctx.fill(x + 1, y + 1, x + 3, y + h - 1, shadow);
		}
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
