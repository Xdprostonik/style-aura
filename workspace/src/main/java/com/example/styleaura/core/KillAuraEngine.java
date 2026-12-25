package com.example.styleaura.core;

import com.example.styleaura.config.AuraConfig;
import com.example.styleaura.config.ConfigManager;
import com.example.styleaura.hud.AuraStats;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.SwordItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

public final class KillAuraEngine {
    private static final Logger LOGGER = LoggerFactory.getLogger("style-aura");
    private static final long KILL_WINDOW_MS = 1500L;

    private static long lastAttackMs;
    private static UUID lastAttackTargetUuid;
    private static PlayerEntity lastAttackTargetRef;
    private static long lastAttackTimeMs;

    // Нижний порог интервала, выставляет профиль (1C) через applyProfile(...).
    private static long effectiveMinMs = 0L;

    private static boolean errorLogged;

    private KillAuraEngine() {
    }

    public static void setEffectiveMinMs(long ms) {
        effectiveMinMs = Math.max(0L, ms);
    }

    public static boolean enabled() {
        return ModuleState.enabled;
    }

    public static long lastAttackMs() {
        return lastAttackMs;
    }

    public static void reset() {
        TargetSelector.reset();
        lastAttackMs = 0L;
        lastAttackTargetUuid = null;
        lastAttackTargetRef = null;
        lastAttackTimeMs = 0L;
    }

    public static void tick(MinecraftClient client) {
        try {
            tickInternal(client);
            // Успешный тик сбрасывает флаг: следующая (уже другая) ошибка снова залогируется.
            errorLogged = false;
        } catch (Throwable throwable) {
            if (!errorLogged) {
                errorLogged = true;
                LOGGER.error("KillAura tick failed", throwable);
            }
        }
    }

    private static void tickInternal(MinecraftClient client) {
        AuraConfig cfg = ConfigManager.get();

        // 1. Гейт модуля.
        if (!ModuleState.enabled) {
            TargetSelector.reset();
            return;
        }

        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) {
            return;
        }

        long now = System.currentTimeMillis();
        AuraStats.tickActive(now);

        // 3a. Смерть самого игрока.
        if (player.isDead() || player.getHealth() <= 0.0f) {
            if (cfg.disableOnDeathOrKill) {
                ModuleState.enabled = false;
            }
            TargetSelector.reset();
            return;
        }

        // 3b. Цель умерла в течение 1500 мс после нашей атаки.
        // Килл в статистику считаем всегда; выключаем модуль — только по флагу
        // (в ТЗ onKill стоял внутри проверки флага, и без него статистика киллов не росла).
        if (lastAttackTargetRef != null && lastAttackTargetUuid != null) {
            long since = now - lastAttackTimeMs;
            if (since >= 0L && since <= KILL_WINDOW_MS) {
                PlayerEntity previous = lastAttackTargetRef;
                if (previous.isDead() || previous.getHealth() <= 0.0f) {
                    AuraStats.onKill();
                    lastAttackTargetUuid = null;
                    lastAttackTargetRef = null;
                    if (cfg.disableOnDeathOrKill) {
                        ModuleState.enabled = false;
                        TargetSelector.reset();
                        return;
                    }
                }
            } else {
                lastAttackTargetUuid = null;
                lastAttackTargetRef = null;
            }
        }

        // 4. Цель. Селектор дёргаем ДО анти-условий: иначе при блокировке
        // (еда/инвентарь/добыча) состояние цели замораживалось и панель показывала призрака.
        TargetSelector.tick(client, cfg);
        PlayerEntity target = TargetSelector.currentTarget();
        if (target == null) {
            return;
        }

        // 2. Анти-условия.
        boolean blocked =
                (cfg.onlyWithSword && !(player.getMainHandStack().getItem() instanceof SwordItem))
                        || (cfg.dontHitWhileMining && client.options.attackKey.isPressed()
                        && client.crosshairTarget instanceof BlockHitResult)
                        || (cfg.dontHitInInventory && client.currentScreen != null)
                        || (cfg.dontHitWhileEating && player.isUsingItem());
        if (blocked) {
            return;
        }

        // 5. Интервал.
        applyProfile(cfg, player);
        long intervalMs = cfg.tpsSync
                ? (long) cfg.intervalTicks * 50L
                : (long) cfg.baseIntervalMs;
        intervalMs = Math.max(intervalMs, effectiveMinMs);
        long sinceLastAttack = now - lastAttackMs;
        if (lastAttackMs != 0L && sinceLastAttack >= 0L && sinceLastAttack < intervalMs) {
            return;
        }

        // 6. Наведение.
        AimController.computeAim(target);
        AimController.applyInstant();
        if (!AimController.isAimedAt(target, AimController.aimToleranceDeg)) {
            return;
        }

        // 7. Атака: максимум одна за тик.
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        lastAttackMs = now;
        lastAttackTimeMs = now;
        lastAttackTargetUuid = target.getUuid();
        lastAttackTargetRef = target;
        AuraStats.onAttack(TargetSelector.distance());
    }

    /**
     * Профиль (1C). При {@code cfg.applyProfile} нижний порог интервала равен полной
     * перезарядке удара текущего оружия (ванильный attack cooldown: 20 / attack_speed тиков,
     * меч = 625 мс, кулак = 250 мс). Без профиля порог снимается.
     */
    private static void applyProfile(AuraConfig cfg, ClientPlayerEntity player) {
        if (!cfg.applyProfile) {
            setEffectiveMinMs(0L);
            return;
        }
        float cooldownTicks = player.getAttackCooldownProgressPerTick();
        if (!Float.isFinite(cooldownTicks) || cooldownTicks <= 0.0f) {
            setEffectiveMinMs(0L);
            return;
        }
        setEffectiveMinMs((long) Math.ceil(cooldownTicks * 50.0));
    }
}
