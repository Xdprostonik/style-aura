package com.example.styleaura.hud;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import com.example.styleaura.core.TargetSelector;
import com.example.styleaura.profile.StyleProfile;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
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
		ctx.drawText(client.textRenderer, Text.of(firstLine), x, y, 0xFFFFFF, true);
		y += 10;

		PlayerEntity target = TargetSelector.currentTarget();
		Text secondLine = target == null
				? Text.translatable("styleaura.target.none")
				: Text.translatable("styleaura.target.status", TargetSelector.name(),
						String.format(Locale.ROOT, "%.1f", TargetSelector.distance()));
		ctx.drawText(client.textRenderer, secondLine, x, y, 0xFFFFFF, true);
		y += 10;

		StyleProfile profile = cfg.profile;
		ctx.drawText(client.textRenderer, Text.translatable("styleaura.profile.info",
				profile == null ? 0 : profile.sampleCount,
				profile == null ? 0 : profile.avgIntervalMs,
				String.format(Locale.ROOT, "%.1f", profile == null ? 0f : profile.avgAimErrorDeg)),
				x, y, 0xFFFFFF, true);
		y += 10;

		ctx.drawText(client.textRenderer, Text.translatable("styleaura.stats.line",
				AuraStats.attacks, AuraStats.kills,
				String.format(Locale.ROOT, "%.1f", AuraStats.avgDistance())),
				x, y, 0xFFFFFF, true);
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
