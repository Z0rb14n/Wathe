package dev.doctor4t.wathe.mixin.compat.noellesroles;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerPoisonComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.UUID;

@Mixin(PlayerPoisonComponent.class)
abstract class RobotInfectionMixin {
    @Shadow @Final private PlayerEntity player;

    // Wrap the NoellesRoles poison-to-infection conversion as well as the original setter.
    @WrapMethod(method = "setPoisonTicks", order = 1100)
    private void blockRobotInfection(int ticks, UUID poisoner, Operation<Void> original) {
        var role = GameWorldComponent.KEY.get(player.getWorld()).getRole(player);
        if (role == null || !role.identifier().equals(Identifier.of("kinswathe", "robot"))) {
            original.call(ticks, poisoner);
        }
    }
}
