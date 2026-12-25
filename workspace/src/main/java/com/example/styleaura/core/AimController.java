package com.example.styleaura.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public final class AimController {
    public static final float aimToleranceDeg = 8.0f;

    private static float desiredYaw;
    private static float desiredPitch;
    private static boolean hasAim;

    private AimController() {
    }

    public static Vec3d aimPoint(PlayerEntity target) {
        return new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.8, target.getZ());
    }

    public static void computeAim(PlayerEntity target) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null || target == null) {
            hasAim = false;
            return;
        }
        Vec3d eye = player.getEyePos();
        Vec3d point = aimPoint(target);
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        desiredYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        desiredPitch = (float) (-Math.toDegrees(Math.atan2(dy, horizontal)));
        hasAim = true;
    }

    public static void applyInstant() {
        if (!hasAim) {
            return;
        }
        // Потребляем сохранённую наводку: повторный вызов без нового computeAim — no-op,
        // а не повторный телепорт камеры по устаревшей цели.
        hasAim = false;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            return;
        }
        player.setYaw(desiredYaw);
        player.setPitch(desiredPitch);
    }

    public static boolean isAimedAt(PlayerEntity target, float toleranceDeg) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null || target == null) {
            return false;
        }
        Vec3d dir = aimPoint(target).subtract(player.getEyePos());
        if (dir.lengthSquared() < 1.0E-6) {
            return true;
        }
        Vec3d look = player.getRotationVec(1.0f);
        double dot = look.normalize().dotProduct(dir.normalize());
        dot = Math.max(-1.0, Math.min(1.0, dot));
        return Math.toDegrees(Math.acos(dot)) <= toleranceDeg;
    }
}
