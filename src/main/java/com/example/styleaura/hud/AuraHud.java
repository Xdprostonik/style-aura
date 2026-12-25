package com.example.styleaura.hud;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import com.example.styleaura.core.TargetSelector;
import com.example.styleaura.profile.StyleProfile;
import com.example.styleaura.render.RoundedRectRenderer;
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

	// Компоновка тёмной карточки HUD (без стекла): заголовок, разделитель, 4 строки текста.
	private static final int PAD = 6;
	private static final int PANEL_H = 60;
	private static final int LINES_Y = 17;
	private static final int LINE_STEP = 10;

	/** Собранные строки HUD и ширина самой длинной из них. */
	public static final class Lines {
		public Text title;
		public Text first;
		public Text second;
		public Text third;
		public Text fourth;
		public int contentW;
	}

	public static Lines buildLines(AuraConfig cfg, MinecraftClient client) {
		Lines lines = new Lines();
		String firstLine = (ModuleState.enabled ? "§aKillAura ON" : "§7KillAura OFF")
				+ "§r  |  §b" + cfg.priority.name()
				+ "§r  |  R: " + String.format(Locale.ROOT, "%.1f", cfg.range);
		// §-коды парсит Text.of (StringVisitable); Text.literal оставил бы их сырым текстом.
		lines.title = Text.translatable("styleaura.hud.title");
		lines.first = Text.of(firstLine);

		PlayerEntity target = TargetSelector.currentTarget();
		lines.second = target == null
				? Text.translatable("styleaura.target.none")
				: Text.translatable("styleaura.target.status", TargetSelector.name(),
						String.format(Locale.ROOT, "%.1f", TargetSelector.distance()));

		StyleProfile profile = cfg.profile;
		lines.third = Text.translatable("styleaura.profile.info",
				profile == null ? 0 : profile.sampleCount,
				profile == null ? 0 : profile.avgIntervalMs,
				String.format(Locale.ROOT, "%.1f", profile == null ? 0f : profile.avgAimErrorDeg));

		lines.fourth = Text.translatable("styleaura.stats.line",
				AuraStats.attacks, AuraStats.kills,
				String.format(Locale.ROOT, "%.1f", AuraStats.avgDistance()));

		TextRenderer tr = client.textRenderer;
		int w = tr.getWidth(firstLine);
		w = Math.max(w, tr.getWidth(lines.second));
		w = Math.max(w, tr.getWidth(lines.third));
		w = Math.max(w, tr.getWidth(lines.fourth));
		w = Math.max(w, tr.getWidth(lines.title));
		lines.contentW = w;
		return lines;
	}

	public static int panelWidth(Lines lines) {
		return lines.contentW + PAD * 2;
	}

	public static int panelHeight() {
		return PANEL_H;
	}

	public static float hudScale(AuraConfig cfg) {
		float s = cfg.hudScale;
		if (!Float.isFinite(s)) {
			s = 1.0f;
		}
		return Math.max(0.5f, Math.min(2.0f, s));
	}

	/**
	 * Тёмная карточка HUD в точке (x, y): 1px акцентная рамка, полупрозрачный фон,
	 * акцентный заголовок с разделителем, строки в textColor. Масштаб — матрицей вокруг (x, y).
	 * Используется и обычным HUD, и экраном перетаскивания.
	 */
	public static void drawCard(DrawContext ctx, AuraConfig cfg, MinecraftClient client, Lines lines, int x, int y) {
		int w = panelWidth(lines);
		int h = PANEL_H;
		int r = Math.max(0, Math.min(15, cfg.hudCornerRadius));
		float s = hudScale(cfg);

		MatrixStack matrices = ctx.getMatrices();
		matrices.push();
		matrices.translate(x, y, 0.0f);
		matrices.scale(s, s, 1.0f);
		matrices.translate(-x, -y, 0.0f);

		RoundedRectRenderer.fillRounded(ctx, x, y, w, h, r, cfg.accentColor, RoundedRectRenderer.CORNERS_ALL);
		int alpha = Math.max(0, Math.min(255, cfg.hudBgOpacity));
		int bg = (cfg.hudBgColor & 0x00FFFFFF) | (alpha << 24);
		RoundedRectRenderer.fillRounded(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), bg,
				RoundedRectRenderer.CORNERS_ALL);

		TextRenderer tr = client.textRenderer;
		ctx.drawText(tr, lines.title, x + PAD, y + 1, cfg.accentColor, true);
		int divider = (110 << 24) | (cfg.accentColor & 0x00FFFFFF);
		ctx.fill(x + PAD, y + 12, x + w - PAD, y + 13, divider);
		ctx.drawText(tr, lines.first, x + PAD, y + LINES_Y, cfg.textColor, true);
		ctx.drawText(tr, lines.second, x + PAD, y + LINES_Y + LINE_STEP, cfg.textColor, true);
		ctx.drawText(tr, lines.third, x + PAD, y + LINES_Y + LINE_STEP * 2, cfg.textColor, true);
		ctx.drawText(tr, lines.fourth, x + PAD, y + LINES_Y + LINE_STEP * 3, cfg.textColor, true);

		matrices.pop();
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
		Lines lines = buildLines(cfg, client);
		float s = hudScale(cfg);
		int effW = Math.round(panelWidth(lines) * s);
		int effH = Math.round(PANEL_H * s);
		int maxX = Math.max(0, client.getWindow().getScaledWidth() - effW);
		int maxY = Math.max(0, client.getWindow().getScaledHeight() - effH);
		int x = Math.max(0, Math.min(cfg.hudX, maxX));
		int y = Math.max(0, Math.min(cfg.hudY, maxY));
		drawCard(ctx, cfg, client, lines, x, y);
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
