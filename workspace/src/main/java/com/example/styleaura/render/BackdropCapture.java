package com.example.styleaura.render;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.util.Window;
import net.minecraft.util.Util;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Копирует содержимое главного framebuffer в отдельную текстуру фона для Liquid Glass.
 * Не более одного blit за кадр (вызов — один раз в начале отрисовки HUD-панели),
 * пересоздание буфера при ресайзе окна. Любая ошибка глушится в latch: дальше всегда SIMPLE.
 */
public final class BackdropCapture {
	private static final Logger LOGGER = LoggerFactory.getLogger("style-aura");

	private static SimpleFramebuffer buffer;
	private static int width;
	private static int height;
	private static long lastCaptureMs = Long.MIN_VALUE;
	private static boolean failed;
	private static boolean loggedFailure;

	private BackdropCapture() {
	}

	public static boolean failed() {
		return failed;
	}

	public static int textureId() {
		return buffer == null ? 0 : buffer.colorAttachment;
	}

	public static boolean captureIfNeeded(MinecraftClient client) {
		if (failed || client == null) {
			return false;
		}
		try {
			Window window = client.getWindow();
			Framebuffer main = client.getFramebuffer();
			if (window == null || main == null) {
				return false;
			}
			int fbW = window.getFramebufferWidth();
			int fbH = window.getFramebufferHeight();
			if (fbW <= 0 || fbH <= 0) {
				return false;
			}
			long now = Util.getMeasuringTimeMs();
			if (buffer != null && fbW == width && fbH == height && now == lastCaptureMs) {
				return true;
			}
			ensureBuffer(fbW, fbH);
			int mainFbo = main.fbo;
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainFbo);
			GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, buffer.fbo);
			GL30.glBlitFramebuffer(0, 0, fbW, fbH, 0, 0, fbW, fbH,
					GL30.GL_COLOR_BUFFER_BIT, GL30.GL_NEAREST);
			GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, mainFbo);
			lastCaptureMs = now;
			return true;
		} catch (Throwable t) {
			failed = true;
			if (!loggedFailure) {
				loggedFailure = true;
				LOGGER.error("Liquid Glass: backdrop capture failed, falling back to SIMPLE", t);
			}
			return false;
		}
	}

	private static void ensureBuffer(int fbW, int fbH) {
		if (buffer != null && fbW == width && fbH == height) {
			return;
		}
		if (buffer != null) {
			buffer.delete();
			buffer = null;
		}
		buffer = new SimpleFramebuffer(fbW, fbH, false);
		width = fbW;
		height = fbH;
	}
}
