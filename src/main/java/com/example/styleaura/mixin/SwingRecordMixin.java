package com.example.styleaura.mixin;

import com.example.styleaura.profile.ProfileManager;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public class SwingRecordMixin {
	@Inject(method = "attackEntity", at = @At("HEAD"))
	private void styleaura$record(PlayerEntity player, Entity target, CallbackInfo ci) {
		try {
			ProfileManager.onPlayerAttack(player, target);
		} catch (Throwable t) {
			ProfileManager.logOnce(t);
		}
	}
}
