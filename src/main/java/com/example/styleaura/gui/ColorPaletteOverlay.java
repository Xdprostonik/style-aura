package com.example.styleaura.gui;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.render.RoundedRectRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.Locale;

/**
 * Модальное окно «Палитра» поверх экрана настроек: вкладки HUD/Меню/Акцент,
 * SV-квадрат, полоса оттенка, предпросмотр с ARGB HEX, слайдер прозрачности
 * на шахматной подложке, ручной HEX-ввод, пресеты и кнопка «Готово».
 * Редактируемый цвет коммитится в конфиг сразу при смене вкладки и при закрытии.
 */
public final class ColorPaletteOverlay {
	public enum Target {
		HUD_BG,
		MENU,
		ACCENT
	}

	private static final Target[] TAB_TARGETS = {Target.HUD_BG, Target.MENU, Target.ACCENT};
	private static final String[] TAB_KEYS = {"styleaura.palette.hud", "styleaura.palette.menu", "styleaura.palette.accent"};
	private static final int[] PRESETS = {0xFF6D28D9, 0xFF172554, 0xFF2563EB, 0xFF374151, 0xFFDB2777, 0xFF0D9488};

	private static final int SV_SIZE = 124;
	private static final int HUE_W = 14;

	private final TextRenderer textRenderer;
	private final Runnable onClose;

	private Target target;
	private int argb;
	private float hue;
	private float sat;
	private float val;
	private int alpha;
	private String hexText = "";
	private boolean focused;
	private boolean dragSv;
	private boolean dragHue;
	private boolean dragAlpha;

	// Прямоугольники из последнего render() (для хит-тестов).
	private int winX;
	private int winY;
	private int winW;
	private int winH;
	private final int[] tabX = new int[3];
	private final int[] tabY = new int[3];
	private final int[] tabW = new int[3];
	private final int[] tabH = new int[3];
	private int svX;
	private int svY;
	private int hueX;
	private int alphaX;
	private int alphaY;
	private int alphaW;
	private int hexX;
	private int hexY;
	private int hexW;
	private final int[] presetX = new int[PRESETS.length];
	private final int[] presetY = new int[PRESETS.length];
	private int presetS;
	private int doneX;
	private int doneY;
	private int doneW;
	private int doneH;

	public ColorPaletteOverlay(TextRenderer textRenderer, Target target, Runnable onClose) {
		this.textRenderer = textRenderer;
		this.onClose = onClose;
		loadTarget(target);
	}

	public int currentArgb() {
		return argb;
	}

	private void loadTarget(Target t) {
		target = t;
		AuraConfig cfg = ConfigManager.get();
		switch (t) {
			case HUD_BG -> argb = (cfg.hudBgColor & 0x00FFFFFF) | (clamp255(cfg.hudBgOpacity) << 24);
			case MENU -> argb = (cfg.menuTintColor & 0x00FFFFFF) | (clamp255(cfg.menuOpacity) << 24);
			default -> argb = cfg.accentColor;
		}
		float[] hsv = rgbToHsv(argb);
		hue = hsv[0];
		sat = hsv[1];
		val = hsv[2];
		alpha = (argb >>> 24) & 0xFF;
		hexText = hex6(argb);
		focused = false;
	}

	private void commit() {
		AuraConfig cfg = ConfigManager.get();
		switch (target) {
			case HUD_BG -> {
				cfg.hudBgColor = argb;
				cfg.hudBgOpacity = alpha;
			}
			case MENU -> {
				cfg.menuTintColor = argb;
				cfg.menuOpacity = alpha;
			}
			default -> cfg.accentColor = argb;
		}
		ConfigManager.markDirty();
	}

	private void syncFromHsv() {
		argb = (alpha << 24) | hsvToRgb(hue, sat, val);
		hexText = hex6(argb);
	}

	private void syncFromArgb() {
		float[] hsv = rgbToHsv(argb);
		hue = hsv[0];
		sat = hsv[1];
		val = hsv[2];
		alpha = (argb >>> 24) & 0xFF;
		hexText = hex6(argb);
	}

	private void applyHexTyped() {
		String t = hexText.trim();
		if (t.length() == 6 || t.length() == 8) {
			try {
				long v = Long.parseLong(t, 16);
				if (t.length() == 8) {
					alpha = (int) (v >>> 24) & 0xFF;
					argb = (alpha << 24) | (int) (v & 0xFFFFFF);
				} else {
					argb = (alpha << 24) | (int) v;
				}
				float[] hsv = rgbToHsv(argb);
				hue = hsv[0];
				sat = hsv[1];
				val = hsv[2];
			} catch (NumberFormatException ignored) {
				// hexText фильтруется при вводе; сюда попадаем только при пустом поле.
			}
		}
	}

	public void render(DrawContext ctx, int screenW, int screenH, int mouseX, int mouseY) {
		winW = Math.min(300, Math.max(220, screenW - 16));
		winH = Math.min(338, Math.max(280, screenH - 16));
		winX = (screenW - winW) / 2;
		winY = (screenH - winH) / 2;

		ctx.fill(0, 0, screenW, screenH, 0xB0000000);

		AuraConfig cfg = ConfigManager.get();
		RoundedRectRenderer.fillRounded(ctx, winX, winY, winW, winH, 10, cfg.accentColor,
				RoundedRectRenderer.CORNERS_ALL);
		RoundedRectRenderer.fillRounded(ctx, winX + 1, winY + 1, winW - 2, winH - 2, 9, 0xFF17181F,
				RoundedRectRenderer.CORNERS_ALL);

		ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("styleaura.palette.title"),
				winX + winW / 2, winY + 8, 0xFFF0F0F5);

		// Вкладки HUD | Меню | Акцент
		int tabsY = winY + 24;
		int tabsH = 18;
		int tabsW = winW - 24;
		int tabWEach = (tabsW - 8) / 3;
		for (int i = 0; i < 3; i++) {
			int tx = winX + 12 + i * (tabWEach + 4);
			tabX[i] = tx;
			tabY[i] = tabsY;
			tabW[i] = tabWEach;
			tabH[i] = tabsH;
			boolean selected = TAB_TARGETS[i] == target;
			int fill = selected ? cfg.accentColor : 0xFF23242C;
			RoundedRectRenderer.fillRounded(ctx, tx, tabsY, tabWEach, tabsH, 5, fill,
					RoundedRectRenderer.CORNERS_ALL);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable(TAB_KEYS[i]),
					tx + tabWEach / 2, tabsY + 5, 0xFFF0F0F5);
		}

		// SV-квадрат (градиент по столбцам: верх — hsv(h,s,1), низ — чёрный)
		svX = winX + 12;
		svY = tabsY + tabsH + 10;
		int cols = 31;
		int cellW = SV_SIZE / cols;
		for (int i = 0; i < cols; i++) {
			float s = i / (float) (cols - 1);
			int top = 0xFF000000 | hsvToRgb(hue, s, 1.0f);
			ctx.fillGradient(svX + i * cellW, svY, svX + (i + 1) * cellW, svY + SV_SIZE, top, 0xFF000000);
		}
		RoundedRectRenderer.fillRounded(ctx, svX, svY, SV_SIZE, SV_SIZE, 6, 0x00000000,
				RoundedRectRenderer.CORNERS_ALL);
		int ringX = svX + Math.round(sat * (SV_SIZE - 1)) - 6;
		int ringY = svY + Math.round((1.0f - val) * (SV_SIZE - 1)) - 6;
		drawRing(ctx, ringX, ringY, 12, 0xFFFFFFFF);
		drawRing(ctx, ringX + 1, ringY + 1, 10, 0xFF000000);

		// Полоса оттенка
		hueX = svX + SV_SIZE + 8;
		int bands = 36;
		for (int i = 0; i < bands; i++) {
			int y0 = svY + i * SV_SIZE / bands;
			int y1 = svY + (i + 1) * SV_SIZE / bands;
			int c = 0xFF000000 | hsvToRgb(i * 10.0f, 1.0f, 1.0f);
			ctx.fill(hueX, y0, hueX + HUE_W, y1, c);
		}
		int thumbY = svY + Math.round(hue / 360.0f * (SV_SIZE - 1));
		ctx.fill(hueX - 3, thumbY - 1, hueX + HUE_W + 3, thumbY + 1, 0xFFFFFFFF);
		ctx.fill(hueX - 3, thumbY - 2, hueX + HUE_W + 3, thumbY - 1, 0xFF000000);
		ctx.fill(hueX - 3, thumbY + 1, hueX + HUE_W + 3, thumbY + 2, 0xFF000000);

		// Предпросмотр результата + ARGB HEX
		int prevX = hueX + HUE_W + 10;
		int prevW = winX + winW - 12 - prevX;
		if (prevW > 30) {
			ColorSwatch.drawChecker(ctx, prevX, svY, prevW, 30);
			ctx.fill(prevX, svY, prevX + prevW, svY + 30, argb);
			ctx.drawText(textRenderer, Text.of(String.format(Locale.ROOT, "#%08X", argb)),
					prevX, svY + 36, 0xFFF0F0F5, false);
		}

		// Слайдер прозрачности на шахматной подложке
		alphaX = winX + 12;
		alphaW = winW - 24;
		alphaY = svY + SV_SIZE + 14;
		ctx.drawText(textRenderer, Text.translatable("styleaura.palette.alpha"),
				alphaX, alphaY - 11, 0xFFF0F0F5, false);
		ColorSwatch.drawChecker(ctx, alphaX, alphaY, alphaW, 10);
		int rgb = argb & 0x00FFFFFF;
		int segs = 24;
		for (int i = 0; i < segs; i++) {
			int a = Math.round(i / (float) (segs - 1) * 255.0f);
			int c = (a << 24) | rgb;
			int x0 = alphaX + i * alphaW / segs;
			int x1 = alphaX + (i + 1) * alphaW / segs;
			ctx.fill(x0, alphaY, x1, alphaY + 10, c);
		}
		int alphaThumbX = alphaX + Math.round(alpha / 255.0f * (alphaW - 1));
		ctx.fill(alphaThumbX - 1, alphaY - 2, alphaThumbX + 2, alphaY + 12, 0xFFFFFFFF);
		ctx.fill(alphaThumbX - 3, alphaY - 2, alphaThumbX - 1, alphaY + 12, 0xFF000000);
		ctx.fill(alphaThumbX + 2, alphaY - 2, alphaThumbX + 4, alphaY + 12, 0xFF000000);

		// Ручной ввод HEX
		hexY = alphaY + 20;
		hexW = 130;
		ctx.drawText(textRenderer, Text.of("HEX"), alphaX, hexY + 4, 0xFFF0F0F5, false);
		hexX = alphaX + 34;
		int hexFill = focused ? 0xFF23242C : 0xFF1B1C22;
		RoundedRectRenderer.fillRounded(ctx, hexX, hexY, hexW, 16, 4, hexFill, RoundedRectRenderer.CORNERS_ALL);
		String shown = focused ? hexText + "_" : hexText;
		ctx.drawText(textRenderer, Text.of(shown), hexX + 6, hexY + 4, 0xFFF0F0F5, false);

		// Пресеты
		int presetsY = hexY + 24;
		presetS = 22;
		for (int i = 0; i < PRESETS.length; i++) {
			int px = alphaX + i * (presetS + 6);
			presetX[i] = px;
			presetY[i] = presetsY;
			RoundedRectRenderer.fillRounded(ctx, px, presetsY, presetS, presetS, 5, 0xFF5A5B66,
					RoundedRectRenderer.CORNERS_ALL);
			RoundedRectRenderer.fillRounded(ctx, px + 1, presetsY + 1, presetS - 2, presetS - 2, 4,
					PRESETS[i], RoundedRectRenderer.CORNERS_ALL);
		}

		// Кнопка «Готово»
		doneX = winX + 12;
		doneW = winW - 24;
		doneH = 20;
		doneY = winY + winH - doneH - 10;
		boolean doneHover = mouseX >= doneX && mouseX < doneX + doneW && mouseY >= doneY && mouseY < doneY + doneH;
		RoundedRectRenderer.fillRounded(ctx, doneX, doneY, doneW, doneH, 6,
				doneHover ? cfg.accentColor : 0xFF23242C, RoundedRectRenderer.CORNERS_ALL);
		ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("styleaura.button.done"),
				doneX + doneW / 2, doneY + 6, 0xFFF0F0F5);
	}

	private void drawRing(DrawContext ctx, int x, int y, int size, int color) {
		ctx.fill(x, y, x + size, y + 2, color);
		ctx.fill(x, y + size - 2, x + size, y + size, color);
		ctx.fill(x, y, x + 2, y + size, color);
		ctx.fill(x + size - 2, y, x + size, y + size, color);
	}

	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != 0) {
			return true;
		}
		for (int i = 0; i < 3; i++) {
			if (inRect(mouseX, mouseY, tabX[i], tabY[i], tabW[i], tabH[i])) {
				if (TAB_TARGETS[i] != target) {
					commit();
					loadTarget(TAB_TARGETS[i]);
				}
				return true;
			}
		}
		if (inRect(mouseX, mouseY, svX, svY, SV_SIZE, SV_SIZE)) {
			dragSv = true;
			updateSv(mouseX, mouseY);
			return true;
		}
		if (inRect(mouseX, mouseY, hueX, svY, HUE_W, SV_SIZE)) {
			dragHue = true;
			updateHue(mouseY);
			return true;
		}
		if (inRect(mouseX, mouseY, alphaX, alphaY, alphaW, 10)) {
			dragAlpha = true;
			updateAlpha(mouseX);
			return true;
		}
		if (inRect(mouseX, mouseY, hexX, hexY, hexW, 16)) {
			focused = true;
			return true;
		}
		focused = false;
		for (int i = 0; i < PRESETS.length; i++) {
			if (inRect(mouseX, mouseY, presetX[i], presetY[i], presetS, presetS)) {
				argb = (alpha << 24) | (PRESETS[i] & 0x00FFFFFF);
				syncFromArgb();
				return true;
			}
		}
		if (inRect(mouseX, mouseY, doneX, doneY, doneW, doneH)) {
			commit();
			if (onClose != null) {
				onClose.run();
			}
			return true;
		}
		return true;
	}

	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (dragSv) {
			updateSv(mouseX, mouseY);
			return true;
		}
		if (dragHue) {
			updateHue(mouseY);
			return true;
		}
		if (dragAlpha) {
			updateAlpha(mouseX);
			return true;
		}
		return false;
	}

	public void mouseReleased(double mouseX, double mouseY, int button) {
		dragSv = false;
		dragHue = false;
		dragAlpha = false;
	}

	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == 256) {
			commit();
			if (onClose != null) {
				onClose.run();
			}
			return true;
		}
		if (!focused) {
			return false;
		}
		if (keyCode == 259) {
			if (!hexText.isEmpty()) {
				hexText = hexText.substring(0, hexText.length() - 1);
				applyHexTyped();
			}
			return true;
		}
		if (keyCode == 257 || keyCode == 335) {
			applyHexTyped();
			return true;
		}
		return false;
	}

	public boolean charTyped(char chr, int modifiers) {
		if (!focused || hexText.length() >= 8) {
			return false;
		}
		if (isHex(chr)) {
			hexText += Character.toLowerCase(chr);
			applyHexTyped();
			return true;
		}
		return false;
	}

	private void updateSv(double mouseX, double mouseY) {
		sat = clamp01((mouseX - svX) / (double) (SV_SIZE - 1));
		val = 1.0f - clamp01((mouseY - svY) / (double) (SV_SIZE - 1));
		syncFromHsv();
	}

	private void updateHue(double mouseY) {
		hue = clamp01((mouseY - svY) / (double) (SV_SIZE - 1)) * 360.0f;
		syncFromHsv();
	}

	private void updateAlpha(double mouseX) {
		alpha = Math.round(clamp01((mouseX - alphaX) / (double) Math.max(1, alphaW - 1)) * 255.0f);
		syncFromHsv();
	}

	private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static float clamp01(double v) {
		if (v < 0.0) {
			return 0.0f;
		}
		if (v > 1.0) {
			return 1.0f;
		}
		return (float) v;
	}

	private static int clamp255(int v) {
		return Math.max(0, Math.min(255, v));
	}

	private static String hex6(int argb) {
		return String.format(Locale.ROOT, "%06X", argb & 0xFFFFFF);
	}

	private static boolean isHex(char c) {
		return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
	}

	static int hsvToRgb(float h, float s, float v) {
		float hh = ((h % 360.0f) + 360.0f) % 360.0f;
		float c = v * s;
		float x = c * (1.0f - Math.abs((hh / 60.0f) % 2.0f - 1.0f));
		float m = v - c;
		float r;
		float g;
		float b;
		if (hh < 60.0f) {
			r = c; g = x; b = 0.0f;
		} else if (hh < 120.0f) {
			r = x; g = c; b = 0.0f;
		} else if (hh < 180.0f) {
			r = 0.0f; g = c; b = x;
		} else if (hh < 240.0f) {
			r = 0.0f; g = x; b = c;
		} else if (hh < 300.0f) {
			r = x; g = 0.0f; b = c;
		} else {
			r = c; g = 0.0f; b = x;
		}
		int ri = Math.round((r + m) * 255.0f);
		int gi = Math.round((g + m) * 255.0f);
		int bi = Math.round((b + m) * 255.0f);
		return (ri << 16) | (gi << 8) | bi;
	}

	static float[] rgbToHsv(int argb) {
		float r = ((argb >>> 16) & 0xFF) / 255.0f;
		float g = ((argb >>> 8) & 0xFF) / 255.0f;
		float b = (argb & 0xFF) / 255.0f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float delta = max - min;
		float h;
		if (delta == 0.0f) {
			h = 0.0f;
		} else if (max == r) {
			h = 60.0f * (((g - b) / delta) % 6.0f);
		} else if (max == g) {
			h = 60.0f * ((b - r) / delta + 2.0f);
		} else {
			h = 60.0f * ((r - g) / delta + 4.0f);
		}
		if (h < 0.0f) {
			h += 360.0f;
		}
		float s = max == 0.0f ? 0.0f : delta / max;
		return new float[]{h, s, max};
	}
}
