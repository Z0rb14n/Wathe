package dev.doctor4t.wathe.compat;

import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.index.WatheItems;
import net.minecraft.server.world.ServerWorld;
import org.BsXinQin.kinswathe.KinsWatheItems;
import org.BsXinQin.kinswathe.KinsWatheShops;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import org.BsXinQin.kinswathe.KinsWatheConfig;
import org.BsXinQin.kinswathe.KinsWatheRoles;

/** Replaces KW 1.6.4's two injections into the removed util gun receiver. */
final class KinsWatheCompat {
    private KinsWatheCompat() {}

    static boolean hasAffordableWeapon(Role role, ServerWorld world, long budget) {
        var shop = role == KinsWatheRoles.DRUGMAKER ? KinsWatheShops.getDrugmakerShop(world)
                : role == KinsWatheRoles.HUNTER ? KinsWatheShops.getHunterShop(world)
                : KinsWatheShops.getKidnapperShop(world);
        return shop.stream().anyMatch(entry -> entry.price() <= budget
                && (entry.stack().isOf(WatheItems.KNIFE) || entry.stack().isOf(WatheItems.REVOLVER)
                    || entry.stack().isOf(KinsWatheItems.HUNTING_KNIFE)));
    }

    static java.util.Collection<Role> visibleNeutralRoles() {
        return KinsWatheRoles.KILLER_NEUTRAL_ROLES;
    }

    static boolean conflictingRoles(net.minecraft.util.Identifier first, net.minecraft.util.Identifier second) {
        var firstRole = dev.doctor4t.wathe.api.WatheRoles.ROLES.stream()
                .filter(role -> role.identifier().equals(first)).findFirst().orElse(null);
        var secondRole = dev.doctor4t.wathe.api.WatheRoles.ROLES.stream()
                .filter(role -> role.identifier().equals(second)).findFirst().orElse(null);
        return firstRole != null && secondRole != null && KinsWatheRoles.conflictRolesGenerate(firstRole, secondRole);
    }

    static boolean keepRevolver(ServerPlayerEntity player) {
        if (!GameFunctions.isPlayerAliveAndSurvival(player)) return false;
        GameWorldComponent game = GameWorldComponent.KEY.get(player.getWorld());
        if (game.isRole(player, KinsWatheRoles.LICENSED_VILLAIN)) return true;
        KinsWatheConfig config = KinsWatheConfig.HANDLER.instance();
        return config.EnableWatheModify && config.PreventKillerDropRevolver
                && game.canUseKillerFeatures(player);
    }
}
