package com.example.styleaura.hud;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import com.example.styleaura.core.TargetSelector;
import com.example.styleaura.profile.StyleProfile;
import com.example.styleaura.render.GlassRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

public final class AuraHud {
	private static final Logger LOGGER = LoggerFactory.getLogger("style-aura");
	private static boolean logged;

	private AuraHud() {
	}

	public static void register() {
		HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
			try {
				draw(ctx);
			} catch (Throwable t) {
				logOnce(t);
			}
		});
		WorldRenderEvents.AFTER_ENTITIES.register(wctx -> {
			try {
				drawBox(wctx.matrixStack(), wctx.consumers());
			} catch (Throwable t) {
				logOnce(t);
			}
		});
	}

	private static void draw(DrawContext ctx) {
		AuraConfig cfg = ConfigManager.get();
		if (!cfg.hudEnabled) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.player == null || client.options == null || client.options.hudHidden) {
			return;
		}
		int x = 4;
		int y = 4;
		String firstLine = (ModuleState.enabled ? "§aKillAura ON" : "§7KillAura OFF")
				+ "§r  |  §b" + cfg.priority.name()
				+ "§r  |  R: " + String.format(Locale.ROOT, "%.1f", cfg.range);
		// §-коды парсит Text.of (StringVisitable); Text.literal оставил бы их сырым текстом.
		Text firstLineText = Text.of(firstLine);

		PlayerEntity target = TargetSelector.currentTarget();
		Text secondLine = target == null
				? Text.translatable("styleaura.target.none")
				: Text.translatable("styleaura.target.status", TargetSelector.name(),
						String.format(Locale.ROOT, "%.1f", TargetSelector.distance()));

		StyleProfile profile = cfg.profile;
		Text thirdLine = Text.translatable("styleaura.profile.info",
				profile == null ? 0 : profile.sampleCount,
				profile == null ? 0 : profile.avgIntervalMs,
				String.format(Locale.ROOT, "%.1f", profile == null ? 0f : profile.avgAimErrorDeg));

		Text fourthLine = Text.translatable("styleaura.stats.line",
				AuraStats.attacks, AuraStats.kills,
				String.format(Locale.ROOT, "%.1f", AuraStats.avgDistance()));

		if (!cfg.glassEnabled) {
			ctx.drawText(client.textRenderer, firstLineText, x, y, cfg.textColor, true);
			y += 10;
			ctx.drawText(client.textRenderer, secondLine, x, y, cfg.textColor, true);
			y += 10;
			ctx.drawText(client.textRenderer, thirdLine, x, y, cfg.textColor, true);
			y += 10;
			ctx.drawText(client.textRenderer, fourthLine, x, y, cfg.textColor, true);
			return;
		}

		// Liquid Glass: фон панели (shader/SIMPLE + один capture фона за кадр),
		// тёмный хедер с акцентным заголовком, тёмные карточки строк.
		TextRenderer textRenderer = client.textRenderer;
		Text titleText = Text.translatable("styleaura.hud.title");
		int pad = 6;
		int headerH = 12;
		int rowH = 12;
		int rowGap = 2;
		int contentW = textRenderer.getWidth(firstLine);
		contentW = Math.max(contentW, textRenderer.getWidth(secondLine));
		contentW = Math.max(contentW, textRenderer.getWidth(thirdLine));
		contentW = Math.max(contentW, textRenderer.getWidth(fourthLine));
		contentW = Math.max(contentW, textRenderer.getWidth(titleText));
		int panelW = contentW + pad * 2;
		int panelH = headerH + 2 + (4 * rowH + 3 * rowGap) + 4;

		GlassRenderer.drawPanelBackground(ctx, cfg, x, y, panelW, panelH);
		GlassRenderer.drawHeader(ctx, cfg, x, y, panelW, headerH);
		ctx.drawText(textRenderer, titleText, x + pad, y + 2, cfg.accentColor, true);

		int rowY = y + headerH + 2;
		rowY = drawRowLine(ctx, cfg, textRenderer, firstLineText, x, pad, panelW, rowY, rowH);
		rowY = drawRowLine(ctx, cfg, textRenderer, secondLine, x, pad, panelW, rowY, rowH);
		rowY = drawRowLine(ctx, cfg, textRenderer, thirdLine, x, pad, panelW, rowY, rowH);
		drawRowLine(ctx, cfg, textRenderer, fourthLine, x, pad, panelW, rowY, rowH);
	}

	private static int drawRowLine(DrawContext ctx, AuraConfig cfg, TextRenderer textRenderer, Text line,
								   int x, int pad, int panelW, int rowY, int rowH) {
		GlassRenderer.drawRow(ctx, cfg, x + 2, rowY, panelW - 4, rowH);
		ctx.drawText(textRenderer, line, x + pad, rowY + 1, cfg.textColor, true);
		return rowY + rowH + 2;
	}

	private static void drawBox(MatrixStack matrixStack, VertexConsumerProvider consumers) {
		AuraConfig cfg = ConfigManager.get();
		if (!cfg.hudEnabled || !cfg.hudShowTargetBox) {
			return;
		}
		if (!ModuleState.enabled || consumers == null || matrixStack == null) {
			return;
		}
		PlayerEntity target = TargetSelector.currentTarget();
		if (target == null) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.gameRenderer == null) {
			return;
		}
		Vec3d cam = client.gameRenderer.getCamera().getPos();
		Box box = target.getBoundingBox().expand(0.05);
		// В AFTER_ENTITIES провайдером является Immediate (WorldRenderer создаёт его сам) — каст безопасен.
		// Координаты вершин обязаны быть относительными камере (javadoc WorldRenderContext.consumers):
		// getBoundingBox() даёт мировые координаты, поэтому вычитаем позицию камеры.
		VertexConsumerProvider.Immediate immediate = (VertexConsumerProvider.Immediate) consumers;
		VertexRendering.drawBox(matrixStack, immediate.getBuffer(RenderLayer.getLines()),
				box.minX - cam.x, box.minY - cam.y, box.minZ - cam.z,
				box.maxX - cam.x, box.maxY - cam.y, box.maxZ - cam.z, 0.25f, 0.9f, 1.0f, 0.8f);
		immediate.draw(RenderLayer.getLines());
	}

	private static void logOnce(Throwable throwable) {
		if (logged) {
			return;
		}
		logged = true;
		LOGGER.error("HUD error", throwable);
	}
}
