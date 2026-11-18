package dev.doctor4t.wathe.mixin.compat.hml;

import dev.doctor4t.wathe.WatheConfig;
import dev.doctor4t.wathe.api.WatheGameModes;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.compat.SecretMurderRoleCompat;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(targets = "org.agmas.harpymodloader.modded_murder.SecretModdedMurderGameMode", remap = false)
abstract class SecretModdedMurderMixin {
    @Inject(method = "initializeGame", at = @At(value = "INVOKE",
            target = "Lorg/agmas/harpymodloader/Harpymodloader;refreshRoles()V", shift = At.Shift.AFTER))
    private void prepareKillerAssignment(ServerWorld world, GameWorldComponent game, List<ServerPlayerEntity> players, CallbackInfo ci) {
        for (ServerPlayerEntity player : players) {
            PlayerShopComponent.KEY.get(player).setBalance(WatheConfig.startingMoney);
        }
        SecretMurderRoleCompat.reloadRoleConfig();
    }

    @Inject(method = "initializeGame", at = @At("RETURN"))
    private void equipFallbackKillers(ServerWorld world, GameWorldComponent game, List<ServerPlayerEntity> players, CallbackInfo ci) {
        if (!SecretMurderRoleCompat.canAffordBasicWeapon(world)) {
            for (ServerPlayerEntity player : players) {
                if (game.isRole(player, WatheRoles.KILLER)) player.giveItemStack(WatheItems.KNIFE.getDefaultStack());
            }
        }
    }

    @Inject(method = "tickServerGameLoop", at = @At("HEAD"), cancellable = true)
    private void runSecretMurderLoop(ServerWorld world, GameWorldComponent game, CallbackInfo ci) {
        WatheGameModes.SECRET_MURDER.tickServerGameLoop(world, game);
        ci.cancel();
    }
}
