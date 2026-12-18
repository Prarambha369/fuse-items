package dev.prarambha.fuseitems.mixin;

import dev.prarambha.fuseitems.FuseItems;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
abstract class ProjectileMixin {
    /** A fused snowball or ender pearl is thrown as the whole fused stack, so give it back where it lands. */
    @Inject(method = "onHit", at = @At("HEAD"))
    private void fuseitems$dropFusedThrowable(HitResult hitResult, CallbackInfo ci) {
        if (!((Object) this instanceof ThrowableItemProjectile projectile)
                || projectile.level().isClientSide()) {
            return;
        }
        ItemStack thrown = projectile.getItem();
        if (!thrown.is(FuseItems.FUSED_ITEM)) {
            return;
        }
        // Creative players keep the item in hand, so dropping it as well would duplicate it.
        if (projectile.getOwner() instanceof Player player && player.hasInfiniteMaterials()) {
            return;
        }
        Vec3 pos = hitResult.getLocation();
        projectile.level().addFreshEntity(
                new ItemEntity(projectile.level(), pos.x, pos.y, pos.z, thrown.copy()));
    }
}
