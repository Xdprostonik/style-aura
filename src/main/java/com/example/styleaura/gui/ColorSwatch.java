package com.example.styleaura.gui;

import com.example.styleaura.render.RoundedRectRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.IntSupplier;

/**
 * Строка выбора цвета: подпись слева, небольшой скруглённый квадрат текущего
 * цвета справа; клик открывает модальную палитру. Альфа < 255 показана шахматкой.
 */
public final class ColorSwatch implements Control {
	private final int x;
	private final int y;
	private final int w;
	private final int h;
	private final TextRenderer textRenderer;
	private final Text label;
	private final IntSupplier colorGetter;
	private final Runnable onClick;
	private final IntSupplier textColor;

	public ColorSwatch(int x, int y, int w, int h, TextRenderer textRenderer, Text label,
					   IntSupplier colorGetter, Runnable onClick, IntSupplier textColor) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.textRenderer = textRenderer;
		this.label = label;
		this.colorGetter = colorGetter;
		this.onClick = onClick;
		this.textColor = textColor;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ctx.drawText(textRenderer, label, x, y + (h - 9) / 2, textColor.getAsInt(), false);
		int sw = 26;
		int sh = Math.min(16, h);
		int sx = x + w - sw;
		int sy = y + (h - sh) / 2;
		int color = colorGetter.getAsInt();
		RoundedRectRenderer.fillRounded(ctx, sx, sy, sw, sh, 4, 0xFF5A5B66, RoundedRectRenderer.CORNERS_ALL);
		if (((color >>> 24) & 0xFF) < 255) {
			drawChecker(ctx, sx + 1, sy + 1, sw - 2, sh - 2);
		}
		RoundedRectRenderer.fillRounded(ctx, sx + 1, sy + 1, sw - 2, sh - 2, 3, color,
				RoundedRectRenderer.CORNERS_ALL);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h) {
			onClick.run();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		return false;
	}

	@Override
	public void mouseReleased(double mouseX, double mouseY, int button) {
	}

	static void drawChecker(DrawContext ctx, int x, int y, int w, int h) {
		int cell = 4;
		for (int cy = y; cy < y + h; cy += cell) {
			for (int cx = x; cx < x + w; cx += cell) {
				boolean light = ((cx - x) / cell + (cy - y) / cell) % 2 == 0;
				ctx.fill(cx, cy, Math.min(cx + cell, x + w), Math.min(cy + cell, y + h),
						light ? 0xFF9A9A9A : 0xFF55555A);
			}
		}
	}
}
