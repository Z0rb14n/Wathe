package dev.doctor4t.wathe.mixin.client;

import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.client.WatheClient;
import dev.doctor4t.wathe.compat.SecretMurderRoleCompat;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WatheClient.class)
abstract class InstinctHighlightMixin {
    @Unique private static final Identifier THIEF = Identifier.of("stupid_express", "thief");
    @Unique private static final Identifier ARSONIST = Identifier.of("stupid_express", "arsonist");

    // Both addon handlers can return early from WatheClient's original highlight method.
    @Inject(method = "getInstinctHighlight", at = @At("HEAD"), order = 900, cancellable = true)
    private static void correctAddonHighlight(Entity entity, CallbackInfoReturnable<Integer> cir) {
        var viewer = MinecraftClient.getInstance().player;
        if (!(entity instanceof PlayerEntity target) || viewer == null
                || !GameFunctions.isPlayerAliveAndSurvival(viewer)
                || GameFunctions.isPlayerSpectatingOrCreative(target)) return;

        var game = GameWorldComponent.KEY.get(viewer.getWorld());
        var viewerRole = game.getRole(viewer);
        var targetRole = game.getRole(target);
        if (viewerRole == null || targetRole == null) return;

        if (THIEF.equals(viewerRole.identifier()) && ARSONIST.equals(targetRole.identifier())
                && WatheClient.isInstinctEnabled()) {
            cir.setReturnValue(0xFF808080);
        } else if (game.isRunning() && SecretMurderRoleCompat.isSecretMurder(game.getGameMode())
                && viewerRole.canUseKiller() && target != viewer && WatheClient.isInstinctEnabled()) {
            var apparentRole = WatheClient.getSecretMurderApparentRole(target.getUuid());
            cir.setReturnValue(apparentRole == null ? 0x4EDD35 : WatheClient.getFakeCohortColor(apparentRole));
        }
    }
}
