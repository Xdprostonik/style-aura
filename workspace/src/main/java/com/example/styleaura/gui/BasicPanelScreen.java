package com.example.styleaura.gui;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import com.example.styleaura.core.TargetSelector;
import com.example.styleaura.profile.ProfileManager;
import com.example.styleaura.profile.StyleProfile;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BasicPanelScreen extends Screen {
	// Порядок переключателей строго соответствует порядкам в AuraConfig/ТЗ (1B):
	// onlyWithSword, dontHitWhileMining, dontHitInInventory, dontHitWhileEating, disableOnDeathOrKill.
	private static final String[] CONDITION_KEYS = {
			"styleaura.condition.only_with_sword",
			"styleaura.condition.dont_hit_while_mining",
			"styleaura.condition.dont_hit_in_inventory",
			"styleaura.condition.dont_hit_while_eating",
			"styleaura.condition.disable_on_death_or_kill"
	};

	private static final int BUTTON_WIDTH = 200;
	private static final int BUTTON_HEIGHT = 18;
	private static final int ROW_STEP = 20;

	private ButtonWidget moduleButton;
	private ButtonWidget priorityButton;
	private ButtonWidget profileToggleButton;
	private ButtonWidget hudToggleButton;
	private ButtonWidget glassToggleButton;
	private ButtonWidget glassModeButton;
	private final List<ButtonWidget> conditionButtons = new ArrayList<>();
	private RangeSlider rangeSlider;
	private Text moduleStatusText;
	private Text profileInfoText;
	private Text targetStatusText;
	private boolean cachedEnabled;
	private double cachedRange;
	private AuraConfig.Priority cachedPriority;
	private int cachedConditionMask = -1;
	private boolean cachedApplyProfile;
	private boolean cachedHudEnabled;
	private boolean cachedGlassEnabled;
	private AuraConfig.GlassMode cachedGlassMode;
	private int cachedProfileSamples = Integer.MIN_VALUE;
	private long cachedProfileIntervalMs = Long.MIN_VALUE;
	private long cachedProfileAimTenths = Long.MIN_VALUE;
	private String cachedTargetName;
	private long cachedTargetDistanceTenths = Long.MIN_VALUE;
	private boolean textCacheInitialized;

	public BasicPanelScreen() {
		super(Text.translatable("styleaura.screen.title"));
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		int centerY = this.height / 2;
		this.conditionButtons.clear();

		this.moduleButton = this.addDrawableChild(ButtonWidget.builder(moduleButtonText(), button -> {
			ModuleState.enabled = !ModuleState.enabled;
			refreshTextCache();
		}).dimensions(centerX - BUTTON_WIDTH / 2, centerY - 88, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		this.priorityButton = this.addDrawableChild(ButtonWidget.builder(priorityButtonText(), button -> {
			AuraConfig config = ConfigManager.get();
			AuraConfig.Priority[] values = AuraConfig.Priority.values();
			config.priority = values[(config.priority.ordinal() + 1) % values.length];
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX - BUTTON_WIDTH / 2, centerY - 68, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		this.profileToggleButton = this.addDrawableChild(ButtonWidget.builder(profileToggleText(), button -> {
			AuraConfig config = ConfigManager.get();
			config.applyProfile = !config.applyProfile;
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX - BUTTON_WIDTH / 2, centerY - 48, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		this.hudToggleButton = this.addDrawableChild(ButtonWidget.builder(hudToggleText(), button -> {
			AuraConfig config = ConfigManager.get();
			config.hudEnabled = !config.hudEnabled;
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX - BUTTON_WIDTH / 2, centerY - 28, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		this.glassToggleButton = this.addDrawableChild(ButtonWidget.builder(glassToggleText(), button -> {
			AuraConfig config = ConfigManager.get();
			config.glassEnabled = !config.glassEnabled;
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX - 100, centerY - 8, 98, BUTTON_HEIGHT).build());

		this.glassModeButton = this.addDrawableChild(ButtonWidget.builder(glassModeText(), button -> {
			AuraConfig config = ConfigManager.get();
			AuraConfig.GlassMode[] values = AuraConfig.GlassMode.values();
			config.glassMode = values[(config.glassMode.ordinal() + 1) % values.length];
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX + 2, centerY - 8, 98, BUTTON_HEIGHT).build());

		AuraConfig rangeConfig = ConfigManager.get();
		double sliderValue = (rangeConfig.range - 1.0) / 5.0;
		if (sliderValue < 0.0) {
			sliderValue = 0.0;
		}
		if (sliderValue > 1.0) {
			sliderValue = 1.0;
		}
		this.rangeSlider = this.addDrawableChild(
				new RangeSlider(centerX - BUTTON_WIDTH / 2, centerY + 12, BUTTON_WIDTH, BUTTON_HEIGHT, sliderValue));

		AuraConfig config = ConfigManager.get();
		for (int i = 0; i < CONDITION_KEYS.length; i++) {
			final int index = i;
			ButtonWidget button = ButtonWidget.builder(conditionButtonText(index, config), ignored -> {
				AuraConfig current = ConfigManager.get();
				setCondition(current, index, !getCondition(current, index));
				ConfigManager.markDirty();
				refreshTextCache();
			}).dimensions(centerX - BUTTON_WIDTH / 2, centerY + 32 + index * ROW_STEP,
					BUTTON_WIDTH, BUTTON_HEIGHT).build();
			this.conditionButtons.add(button);
			this.addDrawableChild(button);
		}

		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.profile.reset"), button -> {
			ProfileManager.clear();
			refreshTextCache();
		}).dimensions(centerX - 100, centerY + 144, 98, BUTTON_HEIGHT).build());
		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.profile.apply"), button -> {
			ProfileManager.rebuild(true);
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX + 2, centerY + 144, 98, BUTTON_HEIGHT).build());

		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.button.done"), button -> this.close())
				.dimensions(centerX - BUTTON_WIDTH / 2, centerY + 176, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
		this.refreshTextCache();
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		refreshTextCache();
		int centerY = this.height / 2;
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, centerY - 112, 0xFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, this.moduleStatusText, this.width / 2, centerY - 98, 0xFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, this.profileInfoText, this.width / 2, centerY + 134, 0xFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, this.targetStatusText, this.width / 2, centerY + 166, 0xFFFFFF);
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

	private Text priorityButtonText() {
		return Text.translatable("styleaura.priority.label",
				Text.translatable(priorityKey(ConfigManager.get().priority)));
	}

	private Text profileToggleText() {
		return Text.translatable("styleaura.profile.toggle",
				Text.translatable(ConfigManager.get().applyProfile ? "styleaura.state.on" : "styleaura.state.off"));
	}

	private Text hudToggleText() {
		return Text.translatable("styleaura.hud.toggle",
				Text.translatable(ConfigManager.get().hudEnabled ? "styleaura.state.on" : "styleaura.state.off"));
	}

	private Text glassToggleText() {
		return Text.translatable("styleaura.glass.toggle",
				Text.translatable(ConfigManager.get().glassEnabled ? "styleaura.state.on" : "styleaura.state.off"));
	}

	private Text glassModeText() {
		return Text.translatable("styleaura.glass.mode",
				Text.translatable(glassModeKey(ConfigManager.get().glassMode)));
	}

	private static String glassModeKey(AuraConfig.GlassMode mode) {
		if (mode == null) {
			mode = AuraConfig.GlassMode.AUTO;
		}
		return switch (mode) {
			case AUTO -> "styleaura.glass.mode.auto";
			case SHADER -> "styleaura.glass.mode.shader";
			case SIMPLE -> "styleaura.glass.mode.simple";
		};
	}

	private static String priorityKey(AuraConfig.Priority priority) {
		return switch (priority) {
			case CLOSEST -> "styleaura.priority.closest";
			case LOW_HP -> "styleaura.priority.lowhp";
			case FOV -> "styleaura.priority.fov";
		};
	}

	private static Text conditionButtonText(int index, AuraConfig config) {
		return Text.translatable(CONDITION_KEYS[index],
				Text.translatable(getCondition(config, index) ? "styleaura.state.on" : "styleaura.state.off"));
	}

	private static boolean getCondition(AuraConfig config, int index) {
		return switch (index) {
			case 0 -> config.onlyWithSword;
			case 1 -> config.dontHitWhileMining;
			case 2 -> config.dontHitInInventory;
			case 3 -> config.dontHitWhileEating;
			default -> config.disableOnDeathOrKill;
		};
	}

	private static void setCondition(AuraConfig config, int index, boolean value) {
		switch (index) {
			case 0 -> config.onlyWithSword = value;
			case 1 -> config.dontHitWhileMining = value;
			case 2 -> config.dontHitInInventory = value;
			case 3 -> config.dontHitWhileEating = value;
			default -> config.disableOnDeathOrKill = value;
		}
	}

	private static int conditionMask(AuraConfig config) {
		int mask = 0;
		for (int i = 0; i < CONDITION_KEYS.length; i++) {
			if (getCondition(config, i)) {
				mask |= 1 << i;
			}
		}
		return mask;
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
		if (!textCacheInitialized || cachedPriority != config.priority) {
			cachedPriority = config.priority;
			if (priorityButton != null) {
				priorityButton.setMessage(priorityButtonText());
			}
		}
		if (!textCacheInitialized || cachedApplyProfile != config.applyProfile) {
			cachedApplyProfile = config.applyProfile;
			if (profileToggleButton != null) {
				profileToggleButton.setMessage(profileToggleText());
			}
		}
		if (!textCacheInitialized || cachedHudEnabled != config.hudEnabled) {
			cachedHudEnabled = config.hudEnabled;
			if (hudToggleButton != null) {
				hudToggleButton.setMessage(hudToggleText());
			}
		}
		if (!textCacheInitialized || cachedGlassEnabled != config.glassEnabled) {
			cachedGlassEnabled = config.glassEnabled;
			if (glassToggleButton != null) {
				glassToggleButton.setMessage(glassToggleText());
			}
		}
		if (!textCacheInitialized || cachedGlassMode != config.glassMode) {
			cachedGlassMode = config.glassMode;
			if (glassModeButton != null) {
				glassModeButton.setMessage(glassModeText());
			}
		}
		int mask = conditionMask(config);
		if (!textCacheInitialized || cachedConditionMask != mask) {
			cachedConditionMask = mask;
			for (int i = 0; i < this.conditionButtons.size(); i++) {
				this.conditionButtons.get(i).setMessage(conditionButtonText(i, config));
			}
		}
		if (!textCacheInitialized || Double.compare(cachedRange, config.range) != 0) {
			cachedRange = config.range;
			if (rangeSlider != null) {
				rangeSlider.setMessage(Text.translatable("styleaura.screen.range_value",
						String.format(Locale.ROOT, "%.1f", cachedRange)));
			}
		}
		refreshProfileInfo(config);
		refreshTargetText();
		textCacheInitialized = true;
	}

	private void refreshProfileInfo(AuraConfig config) {
		StyleProfile profile = config.profile;
		int samples = profile == null ? 0 : profile.sampleCount;
		long intervalMs = profile == null ? 0 : profile.avgIntervalMs;
		long aimTenths = profile == null ? 0 : Math.round(profile.avgAimErrorDeg * 10.0);
		if (!textCacheInitialized || samples != cachedProfileSamples
				|| intervalMs != cachedProfileIntervalMs || aimTenths != cachedProfileAimTenths) {
			cachedProfileSamples = samples;
			cachedProfileIntervalMs = intervalMs;
			cachedProfileAimTenths = aimTenths;
			profileInfoText = Text.translatable("styleaura.profile.info", samples, intervalMs,
					String.format(Locale.ROOT, "%.1f", aimTenths / 10.0));
		}
	}

	/** Ползунок дистанции: шаг 0.1 блока в диапазоне 1.0–6.0 (значение внутри — 0..1). */
	private static final class RangeSlider extends SliderWidget {
		RangeSlider(int x, int y, int width, int height, double value) {
			super(x, y, width, height, Text.of(""), value);
		}

		@Override
		protected void updateMessage() {
			setMessage(Text.translatable("styleaura.screen.range_value",
					String.format(Locale.ROOT, "%.1f", quantized())));
		}

		@Override
		protected void applyValue() {
			AuraConfig config = ConfigManager.get();
			double q = quantized();
			if (Double.compare(config.range, q) != 0) {
				config.range = q;
				ConfigManager.markDirty();
			}
		}

		private double quantized() {
			double raw = 1.0 + this.value * 5.0;
			double q = Math.round(raw * 10.0) / 10.0;
			if (q < 1.0) {
				q = 1.0;
			}
			if (q > 6.0) {
				q = 6.0;
			}
			return q;
		}
	}

	private void refreshTargetText() {
		PlayerEntity target = TargetSelector.currentTarget();
		if (target == null) {
			if (targetStatusText == null || cachedTargetName != null) {
				cachedTargetName = null;
				cachedTargetDistanceTenths = Long.MIN_VALUE;
				targetStatusText = Text.translatable("styleaura.target.none");
			}
			return;
		}
		String name = TargetSelector.name();
		long distanceTenths = Math.round(TargetSelector.distance() * 10.0);
		if (!name.equals(cachedTargetName) || distanceTenths != cachedTargetDistanceTenths) {
			cachedTargetName = name;
			cachedTargetDistanceTenths = distanceTenths;
			targetStatusText = Text.translatable("styleaura.target.status", name,
					String.format(Locale.ROOT, "%.1f", distanceTenths / 10.0));
		}
	}
}
