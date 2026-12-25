package com.example.styleaura.gui;

import com.example.styleaura.render.RoundedRectRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.IntSupplier;

/**
 * Контурная кнопка действия в стиле карточек (без ванильных текстур):
 * тёмная заливка, тонкая рамка, подсветка при наведении.
 */
public final class GlassButton implements Control {
	private final int x;
	private final int y;
	private final int w;
	private final int h;
	private final TextRenderer textRenderer;
	private final Runnable action;
	private final IntSupplier accentColor;
	private final IntSupplier textColor;
	private Text label;

	public GlassButton(int x, int y, int w, int h, TextRenderer textRenderer, Text label,
					   Runnable action, IntSupplier accentColor, IntSupplier textColor) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.textRenderer = textRenderer;
		this.label = label;
		this.action = action;
		this.accentColor = accentColor;
		this.textColor = textColor;
	}

	public void setLabel(Text label) {
		this.label = label;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		int radius = Math.min(6, h / 2);
		int border = hover ? accentColor.getAsInt() : 0xFF5A5B66;
		RoundedRectRenderer.fillRounded(ctx, x, y, w, h, radius, border, RoundedRectRenderer.CORNERS_ALL);
		int fill = hover ? 0xFF2E2F38 : 0xFF23242C;
		RoundedRectRenderer.fillRounded(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, radius - 1), fill,
				RoundedRectRenderer.CORNERS_ALL);
		ctx.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + (h - 9) / 2, textColor.getAsInt());
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h) {
			action.run();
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
}
