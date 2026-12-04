package dev.doctor4t.wathe.mixin.compat.hml;

import com.llamalad7.mixinextras.sugar.Local;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.compat.SecretMurderRoleCompat;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(targets = "org.agmas.harpymodloader.modded_murder.ModdedMurderGameMode", remap = false)
abstract class SecretMurderKillerPoolMixin {
    @Inject(method = "assignKillerReplacingRoles", at = @At(value = "INVOKE", target = "Ljava/util/Collections;shuffle(Ljava/util/List;)V"))
    private void filterKillerPool(int count, ServerWorld world, GameWorldComponent game, List<ServerPlayerEntity> players,
                                  CallbackInfo ci, @Local(ordinal = 0) ArrayList<Role> pool) {
        if (!SecretMurderRoleCompat.isSecretMurder(game.getGameMode())) return;
        SecretMurderRoleCompat.filterKillerPool(pool, world);
    }
}
