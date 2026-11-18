package dev.doctor4t.wathe.mixin.compat.hml;

import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.compat.SecretMurderRoleCompat;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

@Mixin(targets = "org.agmas.harpymodloader.modded_murder.ModdedMurderGameMode", remap = false)
abstract class SecretMurderKillerPoolMixin {
    @ModifyVariable(method = "assignKillerReplacingRoles", at = @At("STORE"), ordinal = 0)
    private ArrayList<Role> filterKillerPool(ArrayList<Role> pool, int count, ServerWorld world,
                                            GameWorldComponent game, List<ServerPlayerEntity> players) {
        if (SecretMurderRoleCompat.isSecretMurder(game.getGameMode())) {
            pool.removeIf(role -> !SecretMurderRoleCompat.hasWeaponAccess(role, world));
        }
        return pool;
    }
}
