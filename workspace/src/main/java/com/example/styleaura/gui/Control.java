package com.example.styleaura.gui;

import net.minecraft.client.gui.DrawContext;

/**
 * Кастомный элемент управления экрана настроек (без ванильных виджетов).
 * Координаты мыши — GUI-пиксели, как в Screen.mouseClicked/mouseDragged.
 */
public interface Control {
	void render(DrawContext ctx, int mouseX, int mouseY, float delta);

	boolean mouseClicked(double mouseX, double mouseY, int button);

	boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY);

	void mouseReleased(double mouseX, double mouseY, int button);
}
