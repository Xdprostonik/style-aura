package com.example.styleaura.gui;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.Locale;

public final class BasicPanelScreen extends Screen {
	private ButtonWidget moduleButton;
	private Text moduleStatusText;
	private Text rangeValueText;
	private boolean cachedEnabled;
	private double cachedRange;
	private boolean textCacheInitialized;

	public BasicPanelScreen() {
		super(Text.translatable("styleaura.screen.title"));
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		this.moduleButton = this.addDrawableChild(ButtonWidget.builder(moduleButtonText(), button -> {
			ModuleState.enabled = !ModuleState.enabled;
			refreshTextCache();
		}).dimensions(centerX - 100, this.height / 2 - 45, 200, 20).build());
		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.button.range.decrease"), button -> {
			AuraConfig config = ConfigManager.get();
			config.range = Math.max(1.0, config.range - 0.5);
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX - 100, this.height / 2 - 10, 40, 20).build());
		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.button.range.increase"), button -> {
			AuraConfig config = ConfigManager.get();
			config.range = Math.min(6.0, config.range + 0.5);
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX + 60, this.height / 2 - 10, 40, 20).build());
		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.button.done"), button -> this.close())
				.dimensions(centerX - 100, this.height / 2 + 25, 200, 20)
				.build());
		this.refreshTextCache();
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		refreshTextCache();
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 100, 0xFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, this.moduleStatusText, this.width / 2, this.height / 2 - 65, 0xFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, this.rangeValueText, this.width / 2, this.height / 2 - 5, 0xFFFFFF);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void close() {
		ConfigManager.flush();
		super.close();
	}

	private Text moduleButtonText() {
		return Text.translatable(ModuleState.enabled ? "styleaura.button.module.disable" : "styleaura.button.module.enable");
	}

	private void refreshTextCache() {
		AuraConfig config = ConfigManager.get();
		if (!textCacheInitialized || cachedEnabled != ModuleState.enabled) {
			cachedEnabled = ModuleState.enabled;
			moduleStatusText = Text.translatable(
					"styleaura.screen.module_status",
					Text.translatable(cachedEnabled ? "styleaura.status.enabled" : "styleaura.status.disabled")
			);
			if (moduleButton != null) {
				moduleButton.setMessage(moduleButtonText());
			}
		}
		if (!textCacheInitialized || Double.compare(cachedRange, config.range) != 0) {
			cachedRange = config.range;
			rangeValueText = Text.translatable("styleaura.screen.range_value", String.format(Locale.ROOT, "%.1f", cachedRange));
		}
		textCacheInitialized = true;
	}
}
