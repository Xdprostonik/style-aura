package com.example.styleaura.gui;

import com.example.styleaura.render.RoundedRectRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * Тоггл-переключатель: подпись с состоянием слева, скруглённая «пилюля» справа,
 * ползунок анимированно сдвигается и заливается акцентом во включённом состоянии.
 */
public final class GlassToggle implements Control {
	private final int x;
	private final int y;
	private final int w;
	private final int h;
	private final TextRenderer textRenderer;
	private final String labelKey;
	private final BooleanSupplier getter;
	private final Consumer<Boolean> setter;
	private final IntSupplier accentColor;
	private final IntSupplier textColor;

	private boolean lastValue;
	private boolean labelBuilt;
	private Text label;
	private float anim;

	public GlassToggle(int x, int y, int w, int h, TextRenderer textRenderer, String labelKey,
					   BooleanSupplier getter, Consumer<Boolean> setter,
					   IntSupplier accentColor, IntSupplier textColor) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.textRenderer = textRenderer;
		this.labelKey = labelKey;
		this.getter = getter;
		this.setter = setter;
		this.accentColor = accentColor;
		this.textColor = textColor;
		this.lastValue = getter.getAsBoolean();
		this.anim = this.lastValue ? 1.0f : 0.0f;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		boolean value = getter.getAsBoolean();
		if (!labelBuilt || value != lastValue) {
			label = Text.translatable(labelKey,
					Text.translatable(value ? "styleaura.state.on" : "styleaura.state.off"));
			lastValue = value;
			labelBuilt = true;
		}
		float target = value ? 1.0f : 0.0f;
		anim += (target - anim) * 0.35f;
		if (Math.abs(target - anim) < 0.02f) {
			anim = target;
		}

		ctx.drawText(textRenderer, label, x, y + (h - 9) / 2, textColor.getAsInt(), false);

		int pw = 36;
		int ph = Math.min(20, h);
		if (ph < 12) {
			ph = h;
		}
		int px = x + w - pw;
		int py = y + (h - ph) / 2;
		int track = value ? mixTowardBlack(accentColor.getAsInt(), 0.12f) : 0xFF33343D;
		RoundedRectRenderer.fillRounded(ctx, px, py, pw, ph, ph / 2, track, RoundedRectRenderer.CORNERS_ALL);
		int knob = ph - 6;
		int kx = px + 3 + Math.round(anim * (pw - knob - 6));
		int knobColor = value ? 0xFF14151A : 0xFF9A9BA4;
		RoundedRectRenderer.fillRounded(ctx, kx, py + 3, knob, knob, knob / 2, knobColor,
				RoundedRectRenderer.CORNERS_ALL);
	}

	private static int mixTowardBlack(int argb, float t) {
		float f = Math.max(0.0f, Math.min(1.0f, t));
		int a = (argb >>> 24) & 0xFF;
		int r = Math.round(((argb >>> 16) & 0xFF) * (1.0f - f));
		int g = Math.round(((argb >>> 8) & 0xFF) * (1.0f - f));
		int b = Math.round((argb & 0xFF) * (1.0f - f));
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && inside(mouseX, mouseY)) {
			setter.accept(!getter.getAsBoolean());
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

	private boolean inside(double mouseX, double mouseY) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}
}
