package com.example.styleaura.gui;

import com.example.styleaura.render.RoundedRectRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;

/**
 * Слайдер: подпись слева, точное значение справа, тонкая дорожка с акцентной
 * заливкой до ползунка и круглым ползунком на её конце.
 */
public final class GlassSlider implements Control {
	private final int x;
	private final int y;
	private final int w;
	private final int h;
	private final TextRenderer textRenderer;
	private final Text label;
	private final double min;
	private final double max;
	private final double step;
	private final DoubleSupplier getter;
	private final DoubleConsumer setter;
	private final Function<Double, String> formatter;
	private final IntSupplier accentColor;
	private final IntSupplier textColor;
	private final Runnable onRelease;

	private boolean dragging;

	public GlassSlider(int x, int y, int w, int h, TextRenderer textRenderer, Text label,
					   double min, double max, double step,
					   DoubleSupplier getter, DoubleConsumer setter,
					   Function<Double, String> formatter,
					   IntSupplier accentColor, IntSupplier textColor, Runnable onRelease) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.textRenderer = textRenderer;
		this.label = label;
		this.min = min;
		this.max = max;
		this.step = step;
		this.getter = getter;
		this.setter = setter;
		this.formatter = formatter;
		this.accentColor = accentColor;
		this.textColor = textColor;
		this.onRelease = onRelease;
	}

	private int trackX() {
		return x + 1;
	}

	private int trackW() {
		return Math.max(8, w - 2);
	}

	private int trackY() {
		return y + 13;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		double value = getter.getAsDouble();
		ctx.drawText(textRenderer, label, x, y + 1, textColor.getAsInt(), false);
		String valueText = formatter.apply(value);
		int vw = textRenderer.getWidth(valueText);
		ctx.drawText(textRenderer, Text.of(valueText), x + w - vw, y + 1, accentColor.getAsInt(), false);

		int tx = trackX();
		int tw = trackW();
		int ty = trackY();
		int th = 4;
		double frac = max > min ? (value - min) / (max - min) : 0.0;
		if (frac < 0.0) {
			frac = 0.0;
		}
		if (frac > 1.0) {
			frac = 1.0;
		}
		RoundedRectRenderer.fillRounded(ctx, tx, ty, tw, th, th / 2, 0xFF3A3B42, RoundedRectRenderer.CORNERS_ALL);
		int fillW = Math.round((float) (frac * tw));
		if (fillW > 0) {
			RoundedRectRenderer.fillRounded(ctx, tx, ty, Math.max(fillW, th), th, th / 2,
					accentColor.getAsInt(), RoundedRectRenderer.CORNERS_ALL);
		}
		int cx = tx + fillW;
		int thumbX = Math.max(tx - 2, Math.min(cx - 5, tx + tw - 8));
		RoundedRectRenderer.fillRounded(ctx, thumbX, ty - 3, 10, 10, 5, 0xFFFFFFFF,
				RoundedRectRenderer.CORNERS_ALL);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && inside(mouseX, mouseY)) {
			dragging = true;
			updateFromMouse(mouseX);
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (dragging) {
			updateFromMouse(mouseX);
			return true;
		}
		return false;
	}

	@Override
	public void mouseReleased(double mouseX, double mouseY, int button) {
		if (dragging) {
			dragging = false;
			if (onRelease != null) {
				onRelease.run();
			}
		}
	}

	private void updateFromMouse(double mouseX) {
		double frac = (mouseX - trackX()) / (double) trackW();
		if (frac < 0.0) {
			frac = 0.0;
		}
		if (frac > 1.0) {
			frac = 1.0;
		}
		double raw = min + frac * (max - min);
		double value = step > 0.0 ? Math.round((raw - min) / step) * step + min : raw;
		if (value < min) {
			value = min;
		}
		if (value > max) {
			value = max;
		}
		setter.accept(value);
	}

	private boolean inside(double mouseX, double mouseY) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}
}
