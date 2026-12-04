package dev.doctor4t.wathe.compat;

import dev.doctor4t.wathe.Wathe;
import dev.doctor4t.wathe.WatheConfig;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.GameMode;
import dev.doctor4t.wathe.api.WatheGameModes;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.cca.GameTimeComponent;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.SecretMurderTeamSize;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Read optional addon settings on the server; clients never need local copies of those settings. */
public final class SecretMurderRoleCompat {
    private SecretMurderRoleCompat() {}

    public static boolean isSecretMurder(GameMode mode) {
        return mode == WatheGameModes.SECRET_MURDER || mode != null && mode.getClass().getName()
                .equals("org.agmas.harpymodloader.modded_murder.SecretModdedMurderGameMode");
    }

    public static GameMode withAddonRoles(GameMode mode) {
        if (mode == WatheGameModes.SECRET_MURDER && LegacyRoleAddons.needsHmlPatch()) {
            return WatheGameModes.GAME_MODES.getOrDefault(Identifier.of("harpymodloader", "secret_modded"), mode);
        }
        return mode;
    }

    private static Collection<?> disabledRoles(boolean reload) throws ReflectiveOperationException {
        Class<?> configType = Class.forName("org.agmas.harpymodloader.config.HarpyModLoaderConfig");
        Class<?> handlerType = Class.forName("dev.isxander.yacl3.config.v2.api.ConfigClassHandler");
        Object handler = configType.getField("HANDLER").get(null);
        if (reload) handlerType.getMethod("load").invoke(handler);
        return (Collection<?>) configType.getField("disabled").get(handlerType.getMethod("instance").invoke(handler));
    }

    public static void reloadRoleConfig() {
        try {
            disabledRoles(true);
        } catch (ReflectiveOperationException | LinkageError exception) {
            LoggerFactory.getLogger("wathe").warn("Could not reload Harpy Mod Loader role settings", exception);
        }
    }

    private enum WeaponAccess { AVAILABLE, UNAVAILABLE, UNKNOWN }

    public static boolean hasWeaponAccess(Role role, ServerWorld world) {
        return weaponAccess(role, world) == WeaponAccess.AVAILABLE;
    }

    public static void filterKillerPool(List<Role> pool, ServerWorld world) {
        Collection<?> disabled;
        try {
            disabled = disabledRoles(false);
        } catch (ReflectiveOperationException | LinkageError exception) {
            Wathe.LOGGER.warn("Could not read enabled Secret Murder roles", exception);
            pool.removeIf(role -> !hasWeaponAccess(role, world));
            return;
        }
        List<Identifier> uncovered = new ArrayList<>();
        List<Identifier> unavailable = new ArrayList<>();
        pool.removeIf(role -> {
            if (disabled.contains(role.identifier().toString())) return true;
            WeaponAccess access = weaponAccess(role, world);
            if (access == WeaponAccess.AVAILABLE) return false;
            if (access == WeaponAccess.UNKNOWN) uncovered.add(role.identifier());
            else unavailable.add(role.identifier());
            return true;
        });
        if (!uncovered.isEmpty()) Wathe.LOGGER.warn("Secret Murder excluded enabled killer roles with no weapon-access rule: {}", uncovered);
        if (!unavailable.isEmpty()) Wathe.LOGGER.warn("Secret Murder excluded roles without weapon access: {}", unavailable);
    }

    private static WeaponAccess weaponAccess(Role role, ServerWorld world) {
        if (!role.canUseKiller() || role.isInnocent()) return WeaponAccess.UNAVAILABLE;
        // Roles with replacement shops must be checked against their own loadout.
        boolean available;
        switch (role.identifier().toString()) {
            case "harpysimpleroles:bandit" -> { return WeaponAccess.AVAILABLE; }
            case "kinswathe:drugmaker", "kinswathe:hunter", "kinswathe:kidnapper" ->
                    available = LegacyRoleAddons.needsKinsPatch() && KinsWatheCompat.hasAffordableWeapon(role, world, weaponBudget(world));
            case "starexpress:muzzler" -> available = weaponBudget(world) >= 100;
            case "wathe:killer", "harpysimpleroles:killer", "kinswathe:bodymaker", "kinswathe:cleaner",
                 "noellesroles:morphling", "noellesroles:phantom", "noellesroles:swapper", "noellesroles:recon",
                 "noellesroles:the_insane_damned_paranoid_killer", "stupid_express:avaricious",
                 "stupid_express:necromancer" -> available = weaponBudget(world) >= Math.min(WatheConfig.knifePrice, WatheConfig.revolverPrice);
            case "harpysimpleroles:poisoner" -> { return WeaponAccess.UNAVAILABLE; }
            default -> { return WeaponAccess.UNKNOWN; }
        }
        return available ? WeaponAccess.AVAILABLE : WeaponAccess.UNAVAILABLE;
    }

    private static long weaponBudget(ServerWorld world) {
        int interval = WatheConfig.ticksBetweenMoneyIncrement;
        int duration = GameTimeComponent.KEY.get(world).getTime();
        long payouts = interval > 0 ? Math.max(0L, (duration - 1L) / interval) : 0L;
        return WatheConfig.startingMoney + payouts * Math.max(0, WatheConfig.moneyIncrementAmount);
    }

    public static SecretMurderTeamSize.Preview previewCohorts(GameWorldComponent game, int participants, long seed) {
        int fallback = Math.max(0, participants / Math.max(1, game.getKillerDividend()) - 1);
        if (!LegacyRoleAddons.needsHmlPatch()) {
            return new SecretMurderTeamSize.Preview(fallback, List.of());
        }
        try {
            Class<?> hml = Class.forName("org.agmas.harpymodloader.Harpymodloader");
            Collection<?> disabled = disabledRoles(false);
            Collection<?> vanilla = (Collection<?>) hml.getField("VANNILA_ROLES").get(null);
            Collection<?> nonMurder = (Collection<?>) hml.getField("NON_MURDER_ROLES").get(null);
            Map<?, ?> maxima = (Map<?, ?>) hml.getField("ROLE_MAX").get(null);

            Set<Role> visible = new HashSet<>();
            if (LegacyRoleAddons.needsNoellesPatch()) {
                Class<?> noelle = Class.forName("org.agmas.noellesroles.Noellesroles");
                visible.add((Role) noelle.getField("MIMIC").get(null));
                for (Object role : (Collection<?>) noelle.getField("KILLER_SIDED_NEUTRALS").get(null)) {
                    visible.add((Role) role);
                }
            }

            if (LegacyRoleAddons.needsKinsPatch()) visible.addAll(KinsWatheCompat.visibleNeutralRoles());

            List<SecretMurderTeamSize.RoleSlot> pool = new ArrayList<>();
            for (Role role : WatheRoles.ROLES) {
                if (role.canUseKiller() || vanilla.contains(role) || nonMurder.contains(role)
                        || disabled.contains(role.identifier().toString())) continue;
                Object maximum = maxima.get(role.identifier());
                pool.add(new SecretMurderTeamSize.RoleSlot(role.identifier().toString(), role.isInnocent(),
                        visible.contains(role), maximum instanceof Number number ? Math.max(0, number.intValue()) : -1));
            }
            return SecretMurderTeamSize.choose(participants, game.getKillerDividend(), game.getVigilanteDividend(),
                    pool, new Random(seed), (first, second) -> LegacyRoleAddons.needsKinsPatch()
                            && KinsWatheCompat.conflictingRoles(Identifier.of(first), Identifier.of(second)));
        } catch (ReflectiveOperationException | LinkageError exception) {
            LoggerFactory.getLogger("wathe").warn("Could not preview Secret Murder addon teammates; using the base count", exception);
            return new SecretMurderTeamSize.Preview(fallback, List.of());
        }
    }
}
