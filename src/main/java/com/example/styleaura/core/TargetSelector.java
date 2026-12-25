package com.example.styleaura.core;

import com.example.styleaura.config.AuraConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class TargetSelector {
    private static final List<PlayerEntity> CANDIDATES = new ArrayList<>();

    private static PlayerEntity currentTarget;
    private static double currentDistance = Double.MAX_VALUE;
    private static String currentName = "";

    private TargetSelector() {
    }

    public static void reset() {
        currentTarget = null;
        currentDistance = Double.MAX_VALUE;
        currentName = "";
        CANDIDATES.clear();
    }

    public static void tick(MinecraftClient client, AuraConfig config) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            reset();
            return;
        }

        // Правило удержания: валидная цель в пределах range сохраняется.
        if (currentTarget != null) {
            if (isValidTarget(player, config, currentTarget)) {
                currentDistance = centerDistance(player, currentTarget);
                currentName = nameOf(currentTarget);
                return;
            }
            currentTarget = null;
            currentDistance = Double.MAX_VALUE;
            currentName = "";
        }

        CANDIDATES.clear();
        for (PlayerEntity candidate : client.world.getPlayers()) {
            if (isValidTarget(player, config, candidate)) {
                CANDIDATES.add(candidate);
            }
        }
        if (CANDIDATES.isEmpty()) {
            return;
        }

        Vec3d look = player.getRotationVec(1.0f);
        PlayerEntity best = null;
        double bestDist = Double.MAX_VALUE;
        double bestAngle = Double.MAX_VALUE;
        float bestHealth = Float.MAX_VALUE;

        for (int i = 0; i < CANDIDATES.size(); i++) {
            PlayerEntity candidate = CANDIDATES.get(i);
            double dist = centerDistance(player, candidate);
            switch (config.priority) {
                case CLOSEST -> {
                    if (dist < bestDist) {
                        best = candidate;
                        bestDist = dist;
                    }
                }
                case LOW_HP -> {
                    float health = candidate.getHealth();
                    if (health < bestHealth || (health == bestHealth && dist < bestDist)) {
                        best = candidate;
                        bestHealth = health;
                        bestDist = dist;
                    }
                }
                case FOV -> {
                    double angle = angleDeg(look, dirTo(player, candidate));
                    if (angle < bestAngle) {
                        best = candidate;
                        bestAngle = angle;
                    }
                }
            }
        }

        if (best != null) {
            currentTarget = best;
            currentDistance = centerDistance(player, best);
            currentName = nameOf(best);
        }
    }

    public static PlayerEntity currentTarget() {
        return currentTarget;
    }

    public static double distance() {
        return currentDistance;
    }

    public static String name() {
        return currentName;
    }

    private static boolean isValidTarget(ClientPlayerEntity player, AuraConfig config, PlayerEntity candidate) {
        if (candidate == null || candidate == player) {
            return false;
        }
        // Сущность выгружена (игрок вышел / сменил мир / respawn) — удерживаемая ссылка "призрак".
        if (candidate.isRemoved() || candidate.getWorld() != player.getWorld()) {
            return false;
        }
        if (candidate.isDead() || candidate.getHealth() <= 0.0f) {
            return false;
        }
        if (candidate.isSpectator()) {
            return false;
        }
        return centerDistance(player, candidate) <= config.range;
    }

    private static String nameOf(PlayerEntity target) {
        // GameProfile у offline/неполных профилей может иметь null-имя — не падаем в тике.
        if (target.getGameProfile() != null && target.getGameProfile().getName() != null) {
            return target.getGameProfile().getName();
        }
        return target.getName().getString();
    }

    private static double centerDistance(ClientPlayerEntity player, PlayerEntity target) {
        // Центр–центр: раньше из dy вычитались ноги игрока, из-за чего дистанция
        // на ровной поверхности завышалась примерно на полвысоты цели (~0.9 блока),
        // и валидные цели у границы range отбрасывались.
        double dx = target.getX() - player.getX();
        double dy = (target.getY() + target.getHeight() / 2.0)
                - (player.getY() + player.getHeight() / 2.0);
        double dz = target.getZ() - player.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static Vec3d dirTo(ClientPlayerEntity player, PlayerEntity target) {
        Vec3d eye = player.getEyePos();
        return new Vec3d(
                target.getX() - eye.x,
                (target.getY() + target.getHeight() / 2.0) - eye.y,
                target.getZ() - eye.z);
    }

    private static double angleDeg(Vec3d a, Vec3d b) {
        double la = a.length();
        double lb = b.length();
        if (la < 1.0E-6 || lb < 1.0E-6) {
            return 0.0;
        }
        double dot = a.dotProduct(b) / (la * lb);
        dot = Math.max(-1.0, Math.min(1.0, dot));
        return Math.toDegrees(Math.acos(dot));
    }
}
