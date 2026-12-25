package com.example.styleaura.gui;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import com.example.styleaura.core.TargetSelector;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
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
	private final List<ButtonWidget> conditionButtons = new ArrayList<>();
	private Text moduleStatusText;
	private Text rangeValueText;
	private Text targetStatusText;
	private boolean cachedEnabled;
	private double cachedRange;
	private AuraConfig.Priority cachedPriority;
	private int cachedConditionMask = -1;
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
		}).dimensions(centerX - BUTTON_WIDTH / 2, centerY - 86, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		this.priorityButton = this.addDrawableChild(ButtonWidget.builder(priorityButtonText(), button -> {
			AuraConfig config = ConfigManager.get();
			AuraConfig.Priority[] values = AuraConfig.Priority.values();
			config.priority = values[(config.priority.ordinal() + 1) % values.length];
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX - BUTTON_WIDTH / 2, centerY - 64, BUTTON_WIDTH, BUTTON_HEIGHT).build());

		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.button.range.decrease"), button -> {
			AuraConfig config = ConfigManager.get();
			config.range = Math.max(1.0, config.range - 0.5);
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX - 100, centerY - 42, 40, BUTTON_HEIGHT).build());
		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.button.range.increase"), button -> {
			AuraConfig config = ConfigManager.get();
			config.range = Math.min(6.0, config.range + 0.5);
			ConfigManager.markDirty();
			refreshTextCache();
		}).dimensions(centerX + 60, centerY - 42, 40, BUTTON_HEIGHT).build());

		AuraConfig config = ConfigManager.get();
		for (int i = 0; i < CONDITION_KEYS.length; i++) {
			final int index = i;
			ButtonWidget button = ButtonWidget.builder(conditionButtonText(index, config), ignored -> {
				AuraConfig current = ConfigManager.get();
				setCondition(current, index, !getCondition(current, index));
				ConfigManager.markDirty();
				refreshTextCache();
			}).dimensions(centerX - BUTTON_WIDTH / 2, centerY - 20 + index * ROW_STEP,
					BUTTON_WIDTH, BUTTON_HEIGHT).build();
			this.conditionButtons.add(button);
			this.addDrawableChild(button);
		}

		this.addDrawableChild(ButtonWidget.builder(Text.translatable("styleaura.button.done"), button -> this.close())
				.dimensions(centerX - BUTTON_WIDTH / 2, centerY + 92, BUTTON_WIDTH, BUTTON_HEIGHT)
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
		context.drawCenteredTextWithShadow(this.textRenderer, this.rangeValueText, this.width / 2, centerY - 37, 0xFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, this.targetStatusText, this.width / 2, centerY + 82, 0xFFFFFF);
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
		int mask = conditionMask(config);
		if (!textCacheInitialized || cachedConditionMask != mask) {
			cachedConditionMask = mask;
			for (int i = 0; i < this.conditionButtons.size(); i++) {
				this.conditionButtons.get(i).setMessage(conditionButtonText(i, config));
			}
		}
		if (!textCacheInitialized || Double.compare(cachedRange, config.range) != 0) {
			cachedRange = config.range;
			rangeValueText = Text.translatable("styleaura.screen.range_value", String.format(Locale.ROOT, "%.1f", cachedRange));
		}
		refreshTargetText();
		textCacheInitialized = true;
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
