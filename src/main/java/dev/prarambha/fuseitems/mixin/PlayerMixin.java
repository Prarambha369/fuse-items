package dev.prarambha.fuseitems.mixin;

import dev.prarambha.fuseitems.logic.FusionData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** Vanilla only finds arrows for a ProjectileWeaponItem, which the fused item is not, so ask for its active part. */
    @ModifyVariable(method = "getProjectile", at = @At("HEAD"), argsOnly = true)
    private ItemStack fuseitems$findAmmoForActivePart(ItemStack weapon) {
        return FusionData.read(weapon, ((Player) (Object) this).level().registryAccess())
                .map(FusionData::activePart).orElse(weapon);
    }
}
