package com.example.styleaura.render;

import net.minecraft.client.gui.DrawContext;

/**
 * Скруглённые прямоугольники для SIMPLE-пути и контролов (без кастомных шейдеров).
 * Заливка — горизонтальные полосы по кэшу ширин строк радиуса 0..25;
 * край угловых строк дополнительно рисуется с половинной альфой (дешёвое AA).
 */
public final class RoundedRectRenderer {
	public static final int CORNER_TOP_LEFT = 1;
	public static final int CORNER_TOP_RIGHT = 2;
	public static final int CORNER_BOTTOM_RIGHT = 4;
	public static final int CORNER_BOTTOM_LEFT = 8;
	public static final int CORNERS_ALL = CORNER_TOP_LEFT | CORNER_TOP_RIGHT
			| CORNER_BOTTOM_RIGHT | CORNER_BOTTOM_LEFT;

	private static final int MAX_RADIUS = 25;
	private static final int[][] ROW_INSETS = buildInsets();

	private RoundedRectRenderer() {
	}

	private static int[][] buildInsets() {
		int[][] insets = new int[MAX_RADIUS + 1][];
		insets[0] = new int[0];
		for (int r = 1; r <= MAX_RADIUS; r++) {
			int[] rows = new int[r];
			for (int i = 0; i < r; i++) {
				double cy = i + 0.5;
				double dy = r - cy;
				double dx = Math.sqrt(Math.max(0.0, (double) r * r - dy * dy));
				rows[i] = Math.max(0, r - (int) Math.floor(dx));
			}
			insets[r] = rows;
		}
		return insets;
	}

	public static void fillRounded(DrawContext ctx, int x, int y, int w, int h,
								   int radius, int color, int corners) {
		if (ctx == null || w <= 0 || h <= 0) {
			return;
		}
		int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
		if (r == 0) {
			ctx.fill(x, y, x + w, y + h, color);
			return;
		}
		r = Math.min(r, MAX_RADIUS);
		int[] rows = ROW_INSETS[r];
		boolean tl = (corners & CORNER_TOP_LEFT) != 0;
		boolean tr = (corners & CORNER_TOP_RIGHT) != 0;
		boolean bl = (corners & CORNER_BOTTOM_LEFT) != 0;
		boolean br = (corners & CORNER_BOTTOM_RIGHT) != 0;

		for (int i = 0; i < r; i++) {
			int insetTl = tl ? rows[i] : 0;
			int insetTr = tr ? rows[i] : 0;
			if (insetTl + insetTr < w) {
				ctx.fill(x + insetTl, y + i, x + w - insetTr, y + i + 1, color);
			}
			// Нижняя строка на расстоянии i от низа берёт тот же инсет rows[i], что и верхняя от верха.
			int insetBl = bl ? rows[i] : 0;
			int insetBr = br ? rows[i] : 0;
			if (insetBl + insetBr < w) {
				ctx.fill(x + insetBl, y + h - 1 - i, x + w - insetBr, y + h - i, color);
			}
		}
		ctx.fill(x, y + r, x + w, y + h - r, color);

		int half = halfAlpha(color);
		for (int i = 0; i < r; i++) {
			if (tl && rows[i] > 0) {
				ctx.fill(x + rows[i] - 1, y + i, x + rows[i], y + i + 1, half);
			}
			if (tr && rows[i] > 0) {
				ctx.fill(x + w - rows[i], y + i, x + w - rows[i] + 1, y + i + 1, half);
			}
			int row = rows[i];
			if (bl && row > 0) {
				ctx.fill(x + row - 1, y + h - 1 - i, x + row, y + h - i, half);
			}
			if (br && row > 0) {
				ctx.fill(x + w - row, y + h - 1 - i, x + w - row + 1, y + h - i, half);
			}
		}
	}

	/**
	 * Панель SIMPLE-пути: полупрозрачная заливка тоном + тонкий блик по контуру
	 * (верхняя кромка ярче, нижняя слабее, боковые — между ними).
	 */
	public static void drawPanel(DrawContext ctx, int x, int y, int w, int h, int radius,
								 int fillColor, int topHighlight, int sideHighlight, int bottomHighlight) {
		fillRounded(ctx, x, y, w, h, radius, fillColor, CORNERS_ALL);
		if (ctx == null || w <= 0 || h <= 0) {
			return;
		}
		int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
		if (h > 1 && w > 2 * r) {
			ctx.fill(x + r, y, x + w - r, y + 1, topHighlight);
			ctx.fill(x + r, y + h - 1, x + w - r, y + h, bottomHighlight);
		}
		if (h > 2 * r && w > 1) {
			ctx.fill(x, y + r, x + 1, y + h - r, sideHighlight);
			ctx.fill(x + w - 1, y + r, x + w, y + h - r, sideHighlight);
		}
	}

	private static int halfAlpha(int argb) {
		int a = (argb >>> 24) / 2;
		return (a << 24) | (argb & 0x00FFFFFF);
	}
}
