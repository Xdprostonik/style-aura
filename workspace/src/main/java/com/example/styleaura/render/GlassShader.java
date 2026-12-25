package com.example.styleaura.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderLoader;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Кастомный core-шейдер жидкого стекла (SDF-скругление, преломление у краёв,
 * poisson-размытие фона, блик по контуру). Ключ регистрируется в ShaderProgramKeys
 * при инициализации клиента; программа достаётся через ShaderLoader и ставится
 * глобальным шейдером RenderSystem на время отрисовки квада.
 * После первой ошибки {@code failed} навсегда true — вызывающий код уходит в SIMPLE.
 */
public final class GlassShader {
	private static final Logger LOGGER = LoggerFactory.getLogger("style-aura");

	private static final ShaderProgramKey KEY = new ShaderProgramKey(
			Identifier.of("style-aura", "core/liquid_glass"), VertexFormats.POSITION, Defines.EMPTY);

	private static ShaderProgram program;
	private static boolean failed;
	private static boolean loggedFailure;

	private GlassShader() {
	}

	public static void registerKey() {
		ShaderProgramKeys.getAll().add(KEY);
	}

	public static boolean failed() {
		return failed;
	}

	public static boolean draw(DrawContext ctx, MinecraftClient client,
							   int x, int y, int w, int h, int tintColor, float opacity,
							   int cornerRadiusGuiPx, float distortion, float blurRadiusGuiPx,
							   float edgeWidthGuiPx, float highlight, float innerShadow,
							   int backdropTexture, int fbWidth, int fbHeight, float guiScale) {
		if (failed || ctx == null || client == null) {
			return false;
		}
		try {
			ShaderProgram shader = resolveProgram(client);
			if (shader == null) {
				return false;
			}
			shader.bind();
			shader.getUniformOrDefault("ScreenSize").set((float) fbWidth, (float) fbHeight);
			shader.getUniformOrDefault("RectPos").set(x * guiScale, y * guiScale);
			shader.getUniformOrDefault("RectSize").set(w * guiScale, h * guiScale);
			shader.getUniformOrDefault("GuiScale").set(guiScale);
			shader.getUniformOrDefault("CornerRadius").set(cornerRadiusGuiPx * guiScale);
			shader.getUniformOrDefault("EdgeWidth").set(edgeWidthGuiPx * guiScale);
			shader.getUniformOrDefault("Distortion").set(distortion);
			shader.getUniformOrDefault("BlurRadius").set(blurRadiusGuiPx * guiScale);
			shader.getUniformOrDefault("TintColor").set(
					((tintColor >>> 16) & 0xFF) / 255.0f,
					((tintColor >>> 8) & 0xFF) / 255.0f,
					(tintColor & 0xFF) / 255.0f,
					((tintColor >>> 24) & 0xFF) / 255.0f);
			shader.getUniformOrDefault("Opacity").set(opacity);
			shader.getUniformOrDefault("Highlight").set(highlight);
			shader.getUniformOrDefault("InnerShadow").set(innerShadow);

			RenderSystem.setShader(shader);
			RenderSystem.setShaderTexture(0, backdropTexture);
			RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
			Matrix4f matrix = ctx.getMatrices().peek().getPositionMatrix();
			BufferBuilder buffer = Tessellator.getInstance()
					.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);
			// Квад чуть шире прямоугольника, чтобы 1px AA-бахрома на границах затенялась шейдером.
			buffer.vertex(matrix, x - 1, y - 1, 50.0f);
			buffer.vertex(matrix, x - 1, y + h + 1, 50.0f);
			buffer.vertex(matrix, x + w + 1, y + h + 1, 50.0f);
			buffer.vertex(matrix, x + w + 1, y, 50.0f);
			BufferRenderer.drawWithGlobalProgram(buffer.end());

			RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
			RenderSystem.setShaderTexture(0, 0);
			shader.unbind();
			return true;
		} catch (Throwable t) {
			failed = true;
			if (!loggedFailure) {
				loggedFailure = true;
				LOGGER.error("Liquid Glass: shader draw failed, falling back to SIMPLE", t);
			}
			try {
				RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
				RenderSystem.setShaderTexture(0, 0);
			} catch (Throwable ignored) {
				// Состояние уже испорчено падением выше; latch failed гарантирует SIMPLE дальше.
				LOGGER.debug("Liquid Glass: state reset after shader failure also failed", ignored);
			}
			return false;
		}
	}

	private static ShaderProgram resolveProgram(MinecraftClient client) {
		if (program != null) {
			return program;
		}
		ShaderLoader loader = client.getShaderLoader();
		if (loader == null) {
			return null;
		}
		program = loader.getOrCreateProgram(KEY);
		return program;
	}
}
