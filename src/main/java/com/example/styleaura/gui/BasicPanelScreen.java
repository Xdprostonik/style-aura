package com.example.styleaura.gui;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.core.ModuleState;
import com.example.styleaura.core.TargetSelector;
import com.example.styleaura.profile.ProfileManager;
import com.example.styleaura.profile.StyleProfile;
import com.example.styleaura.render.BackdropCapture;
import com.example.styleaura.render.GlassRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;

/**
 * Экран настроек: сетка независимых Liquid Glass карточек (Основные / HUD / Стекло меню)
 * с кастомными контролами вместо ванильных виджетов и модальной палитрой цветов.
 */
public final class BasicPanelScreen extends Screen {
	// Порядок переключателей строго соответствует порядкам в AuraConfig (условия боя).
	private static final String[] CONDITION_KEYS = {
			"styleaura.condition.only_with_sword",
			"styleaura.condition.dont_hit_while_mining",
			"styleaura.condition.dont_hit_in_inventory",
			"styleaura.condition.dont_hit_while_eating",
			"styleaura.condition.disable_on_death_or_kill"
	};

	private static final int HEADER_H = 18;
	private static final int PAD = 8;

	private static final class Card {
		int x;
		int y;
		int w;
		int h;
		Text title;
		boolean main;
		final List<Control> controls = new ArrayList<>();
	}

	private final List<Card> cards = new ArrayList<>();
	private ColorPaletteOverlay palette;
	private GlassButton priorityButton;

	private int rowToggleH;
	private int rowSliderH;
	private int rowButtonH;
	private int rowGap;
	private int statusOffY;
	private int profileOffY;
	private int targetOffY;

	private Text moduleStatusText;
	private Text profileInfoText;
	private Text targetStatusText;
	private boolean cachedEnabled;
	private AuraConfig.Priority cachedPriority;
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
		buildLayout();
		refreshTextCache();
	}

	private void buildLayout() {
		this.cards.clear();
		this.palette = null;
		AuraConfig cfg = ConfigManager.get();
		float scale = Math.max(0.5f, Math.min(1.5f, cfg.menuScale));
		rowToggleH = Math.max(16, Math.round(18 * scale));
		rowSliderH = Math.max(20, Math.round(26 * scale));
		rowButtonH = Math.max(16, Math.round(20 * scale));
		rowGap = Math.max(3, Math.round(4 * scale));

		int cardW = Math.round(232 * scale);
		cardW = Math.max(170, Math.min(340, cardW));
		cardW = Math.min(cardW, Math.max(170, this.width - 16));
		int gap = 8;
		int cols = 1;
		if (this.width >= 16 + 3 * cardW + 2 * gap) {
			cols = 3;
		} else if (this.width >= 16 + 2 * cardW + gap) {
			cols = 2;
		}

		// Высота каждой карточки — пробным проходом билдеров на временной карточке.
		int[] heights = new int[3];
		heights[0] = buildMainCard(new Card(), 0, 0, cardW);
		heights[1] = buildHudCard(new Card(), 0, 0, cardW);
		heights[2] = buildMenuCard(new Card(), 0, 0, cardW);

		int rows = (3 + cols - 1) / cols;
		int totalH = 0;
		for (int r = 0; r < rows; r++) {
			int rowH = 0;
			for (int c = 0; c < cols; c++) {
				int idx = r * cols + c;
				if (idx < 3) {
					rowH = Math.max(rowH, heights[idx]);
				}
			}
			totalH += rowH + (r > 0 ? gap : 0);
		}
		int gridW = cols * cardW + gap * (cols - 1);
		int startX = Math.max(4, (this.width - gridW) / 2);
		int startY = Math.max(6, (this.height - totalH) / 2);

		int y = startY;
		for (int r = 0; r < rows; r++) {
			int rowH = 0;
			for (int c = 0; c < cols; c++) {
				int idx = r * cols + c;
				if (idx < 3) {
					rowH = Math.max(rowH, heights[idx]);
				}
			}
			for (int c = 0; c < cols; c++) {
				int idx = r * cols + c;
				if (idx >= 3) {
					continue;
				}
				Card card = new Card();
				card.x = startX + c * (cardW + gap);
				card.y = y;
				card.w = cardW;
				card.h = heights[idx];
				switch (idx) {
					case 0 -> {
						card.title = Text.translatable("styleaura.card.main");
						card.main = true;
						buildMainCard(card, card.x, card.y, card.w);
					}
					case 1 -> {
						card.title = Text.translatable("styleaura.card.hud");
						buildHudCard(card, card.x, card.y, card.w);
					}
					default -> {
						card.title = Text.translatable("styleaura.card.menu_glass");
						buildMenuCard(card, card.x, card.y, card.w);
					}
				}
				this.cards.add(card);
			}
			y += rowH + gap;
		}
	}

	private int buildMainCard(Card card, int x, int y, int w) {
		AuraConfig cfg = ConfigManager.get();
		int innerX = x + PAD;
		int innerW = w - PAD * 2;
		int cy = y + HEADER_H + PAD;

		statusOffY = cy - y;
		cy += 10 + rowGap;
		cy = toggle(card, innerX, innerW, cy, "styleaura.module.toggle",
				() -> ModuleState.enabled,
				value -> {
					ModuleState.enabled = value;
					refreshTextCache();
				});
		priorityButton = new GlassButton(innerX, cy, innerW, rowButtonH, this.textRenderer,
				priorityButtonText(), () -> {
					AuraConfig config = ConfigManager.get();
					AuraConfig.Priority[] values = AuraConfig.Priority.values();
					config.priority = values[(config.priority.ordinal() + 1) % values.length];
					ConfigManager.markDirty();
					refreshTextCache();
				}, accentSupplier(), textColorSupplier());
		card.controls.add(priorityButton);
		cy += rowButtonH + rowGap;
		cy = toggle(card, innerX, innerW, cy, "styleaura.profile.toggle",
				() -> cfg.applyProfile,
				value -> {
					cfg.applyProfile = value;
					ConfigManager.markDirty();
				});
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.range.label"),
				1.0, 6.0, 0.1,
				() -> cfg.range,
				value -> {
					if (Double.compare(cfg.range, value) != 0) {
						cfg.range = value;
						ConfigManager.markDirty();
					}
				},
				value -> String.format(Locale.ROOT, "%.1f", value), null);
		for (int i = 0; i < CONDITION_KEYS.length; i++) {
			final int index = i;
			cy = toggle(card, innerX, innerW, cy, CONDITION_KEYS[index],
					() -> getCondition(ConfigManager.get(), index),
					value -> {
						setCondition(ConfigManager.get(), index, value);
						ConfigManager.markDirty();
					});
		}
		int halfW = (innerW - 6) / 2;
		card.controls.add(new GlassButton(innerX, cy, halfW, rowButtonH, this.textRenderer,
				Text.translatable("styleaura.profile.reset"), () -> {
					ProfileManager.clear();
					refreshTextCache();
				}, accentSupplier(), textColorSupplier()));
		card.controls.add(new GlassButton(innerX + halfW + 6, cy, innerW - halfW - 6, rowButtonH, this.textRenderer,
				Text.translatable("styleaura.profile.apply"), () -> {
					ProfileManager.rebuild(true);
					ConfigManager.markDirty();
					refreshTextCache();
				}, accentSupplier(), textColorSupplier()));
		cy += rowButtonH + rowGap;
		profileOffY = cy - y;
		cy += 10 + 2;
		targetOffY = cy - y;
		cy += 10 + rowGap;
		card.controls.add(new GlassButton(innerX, cy, innerW, rowButtonH, this.textRenderer,
				Text.translatable("styleaura.button.done"), this::close, accentSupplier(), textColorSupplier()));
		cy += rowButtonH;
		return cy + PAD - y;
	}

	private int buildHudCard(Card card, int x, int y, int w) {
		AuraConfig cfg = ConfigManager.get();
		int innerX = x + PAD;
		int innerW = w - PAD * 2;
		int cy = y + HEADER_H + PAD;

		cy = toggle(card, innerX, innerW, cy, "styleaura.hud.toggle",
				() -> cfg.hudEnabled,
				value -> {
					cfg.hudEnabled = value;
					ConfigManager.markDirty();
				});
		card.controls.add(new GlassButton(innerX, cy, innerW, rowButtonH, this.textRenderer,
				Text.translatable("styleaura.hud.drag"), () -> {
					if (this.client != null) {
						this.client.setScreen(new HudDragScreen(this));
					}
				}, accentSupplier(), textColorSupplier()));
		cy += rowButtonH + rowGap;
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.hud.bg_opacity"),
				0.0, 255.0, 1.0,
				() -> cfg.hudBgOpacity,
				value -> {
					cfg.hudBgOpacity = Math.round((float) value);
					ConfigManager.markDirty();
				},
				value -> String.valueOf(Math.round(value)), null);
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.hud.corner_radius"),
				0.0, 15.0, 1.0,
				() -> cfg.hudCornerRadius,
				value -> {
					cfg.hudCornerRadius = Math.round((float) value);
					ConfigManager.markDirty();
				},
				value -> String.valueOf(Math.round(value)), null);
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.hud.scale"),
				0.5, 2.0, 0.05,
				() -> cfg.hudScale,
				value -> {
					cfg.hudScale = (float) value;
					ConfigManager.markDirty();
				},
				value -> String.format(Locale.ROOT, "%.2f", value), null);
		card.controls.add(new ColorSwatch(innerX, cy, innerW, rowToggleH, this.textRenderer,
				Text.translatable("styleaura.hud.bg_color"),
				() -> cfg.hudBgColor, () -> openPalette(ColorPaletteOverlay.Target.HUD_BG), textColorSupplier()));
		cy += rowToggleH + rowGap;
		card.controls.add(new ColorSwatch(innerX, cy, innerW, rowToggleH, this.textRenderer,
				Text.translatable("styleaura.accent_color"),
				() -> cfg.accentColor, () -> openPalette(ColorPaletteOverlay.Target.ACCENT), textColorSupplier()));
		cy += rowToggleH;
		return cy + PAD - y;
	}

	private int buildMenuCard(Card card, int x, int y, int w) {
		AuraConfig cfg = ConfigManager.get();
		int innerX = x + PAD;
		int innerW = w - PAD * 2;
		int cy = y + HEADER_H + PAD;

		cy = toggle(card, innerX, innerW, cy, "styleaura.menu.glass",
				() -> cfg.menuGlassEnabled,
				value -> {
					cfg.menuGlassEnabled = value;
					ConfigManager.markDirty();
				});
		cy = toggle(card, innerX, innerW, cy, "styleaura.menu.refraction",
				() -> cfg.menuRefraction,
				value -> {
					cfg.menuRefraction = value;
					ConfigManager.markDirty();
				});
		cy = toggle(card, innerX, innerW, cy, "styleaura.menu.inner_shadow",
				() -> cfg.menuInnerShadow,
				value -> {
					cfg.menuInnerShadow = value;
					ConfigManager.markDirty();
				});
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.menu.opacity"),
				0.0, 255.0, 1.0,
				() -> cfg.menuOpacity,
				value -> {
					cfg.menuOpacity = Math.round((float) value);
					ConfigManager.markDirty();
				},
				value -> String.valueOf(Math.round(value)), null);
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.menu.radius"),
				0.0, 25.0, 1.0,
				() -> cfg.menuCornerRadius,
				value -> {
					cfg.menuCornerRadius = Math.round((float) value);
					ConfigManager.markDirty();
				},
				value -> String.valueOf(Math.round(value)), null);
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.menu.distortion"),
				0.0, 5.0, 0.1,
				() -> cfg.menuDistortion,
				value -> {
					cfg.menuDistortion = (float) value;
					ConfigManager.markDirty();
				},
				value -> String.format(Locale.ROOT, "%.1f", value), null);
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.menu.highlight"),
				0.0, 100.0, 1.0,
				() -> cfg.menuHighlight,
				value -> {
					cfg.menuHighlight = Math.round((float) value);
					ConfigManager.markDirty();
				},
				value -> String.valueOf(Math.round(value)), null);
		cy = slider(card, innerX, innerW, cy, Text.translatable("styleaura.menu.scale"),
				0.5, 1.5, 0.05,
				() -> cfg.menuScale,
				value -> {
					cfg.menuScale = (float) value;
					ConfigManager.markDirty();
				},
				value -> String.format(Locale.ROOT, "%.2f", value),
				this::buildLayout);
		card.controls.add(new ColorSwatch(innerX, cy, innerW, rowToggleH, this.textRenderer,
				Text.translatable("styleaura.menu.color"),
				() -> cfg.menuTintColor, () -> openPalette(ColorPaletteOverlay.Target.MENU), textColorSupplier()));
		cy += rowToggleH + rowGap;
		card.controls.add(new GlassButton(innerX, cy, innerW, rowButtonH, this.textRenderer,
				Text.translatable("styleaura.menu.reset_view"), () -> {
					cfg.resetVisualSettings();
					ConfigManager.markDirty();
					this.buildLayout();
				}, accentSupplier(), textColorSupplier()));
		cy += rowButtonH;
		return cy + PAD - y;
	}

	private int toggle(Card card, int x, int w, int y, String labelKey,
					   BooleanSupplier getter, Consumer<Boolean> setter) {
		card.controls.add(new GlassToggle(x, y, w, rowToggleH, this.textRenderer, labelKey,
				getter, setter, accentSupplier(), textColorSupplier()));
		return y + rowToggleH + rowGap;
	}

	private int slider(Card card, int x, int w, int y, Text label, double min, double max, double step,
					   DoubleSupplier getter, DoubleConsumer setter,
					   Function<Double, String> formatter, Runnable onRelease) {
		card.controls.add(new GlassSlider(x, y, w, rowSliderH, this.textRenderer, label,
				min, max, step, getter, setter, formatter, accentSupplier(), textColorSupplier(), onRelease));
		return y + rowSliderH + rowGap;
	}

	private IntSupplier accentSupplier() {
		return () -> ConfigManager.get().accentColor;
	}

	private IntSupplier textColorSupplier() {
		return () -> ConfigManager.get().textColor;
	}

	private void openPalette(ColorPaletteOverlay.Target target) {
		this.palette = new ColorPaletteOverlay(this.textRenderer, target, () -> this.palette = null);
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		// Без ванильного блюра: фон для стекла меню захватывает BackdropCapture.
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		refreshTextCache();
		AuraConfig cfg = ConfigManager.get();
		if (cfg.menuGlassEnabled) {
			BackdropCapture.captureIfNeeded(this.client);
		}
		for (Card card : this.cards) {
			GlassRenderer.drawCardBackground(context, cfg, card.x, card.y, card.w, card.h);
			int titleW = this.textRenderer.getWidth(card.title);
			context.drawText(this.textRenderer, card.title, card.x + (card.w - titleW) / 2, card.y + 5,
					cfg.accentColor, false);
			int divider = (110 << 24) | (cfg.accentColor & 0x00FFFFFF);
			context.fill(card.x + 10, card.y + HEADER_H - 2, card.x + card.w - 10, card.y + HEADER_H - 1, divider);
			for (Control control : card.controls) {
				control.render(context, mouseX, mouseY, delta);
			}
			if (card.main) {
				int cx = card.x + card.w / 2;
				context.drawCenteredTextWithShadow(this.textRenderer, this.moduleStatusText, cx,
						card.y + statusOffY, 0xFFF0F0F5);
				context.drawCenteredTextWithShadow(this.textRenderer, this.profileInfoText, cx,
						card.y + profileOffY, 0xFFF0F0F5);
				context.drawCenteredTextWithShadow(this.textRenderer, this.targetStatusText, cx,
						card.y + targetOffY, 0xFFF0F0F5);
			}
		}
		if (this.palette != null) {
			this.palette.render(context, this.width, this.height, mouseX, mouseY);
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (this.palette != null) {
			return this.palette.mouseClicked(mouseX, mouseY, button);
		}
		for (Card card : this.cards) {
			for (Control control : card.controls) {
				if (control.mouseClicked(mouseX, mouseY, button)) {
					return true;
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (this.palette != null) {
			return this.palette.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
		}
		for (Card card : this.cards) {
			for (Control control : card.controls) {
				if (control.mouseDragged(mouseX, mouseY, button, deltaX, deltaY)) {
					return true;
				}
			}
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (this.palette != null) {
			this.palette.mouseReleased(mouseX, mouseY, button);
			return true;
		}
		for (Card card : this.cards) {
			for (Control control : card.controls) {
				control.mouseReleased(mouseX, mouseY, button);
			}
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (this.palette != null) {
			this.palette.keyPressed(keyCode, scanCode, modifiers);
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean charTyped(char chr, int modifiers) {
		if (this.palette != null) {
			return this.palette.charTyped(chr, modifiers);
		}
		return super.charTyped(chr, modifiers);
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

	private void refreshTextCache() {
		AuraConfig config = ConfigManager.get();
		if (!textCacheInitialized || cachedEnabled != ModuleState.enabled) {
			cachedEnabled = ModuleState.enabled;
			moduleStatusText = Text.translatable(
					"styleaura.screen.module_status",
					Text.translatable(cachedEnabled ? "styleaura.status.enabled" : "styleaura.status.disabled")
			);
		}
		if (!textCacheInitialized || cachedPriority != config.priority) {
			cachedPriority = config.priority;
			if (priorityButton != null) {
				priorityButton.setLabel(priorityButtonText());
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
