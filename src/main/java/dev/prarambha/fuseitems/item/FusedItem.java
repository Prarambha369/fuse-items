package dev.prarambha.fuseitems.item;

import dev.prarambha.fuseitems.logic.FusionData;
import dev.prarambha.fuseitems.logic.SpecialPairs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Optional;
import java.util.function.Consumer;

public final class FusedItem extends Item {
    public FusedItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        var customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return Component.translatable("item.fuseitems.fused_item");
        }
        var tag = customData.copyTag();
        return Component.literal(tag.getStringOr("firstName", "Item") + "-"
                + tag.getStringOr("secondName", "Item"));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.fuseitems.parts"));
        var customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            var tag = customData.copyTag();
            tooltip.accept(Component.literal("- " + tag.getStringOr("firstName", "Item")));
            tooltip.accept(Component.literal("- " + tag.getStringOr("secondName", "Item")));
        }
        tooltip.accept(Component.translatable("tooltip.fuseitems.swap"));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Optional<FusionData.Parts> parts = FusionData.read(stack, level.registryAccess());
        if (parts.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            FusionData.swap(stack, level.registryAccess());
            FusionData.read(stack, level.registryAccess()).ifPresent(swapped ->
                    player.sendOverlayMessage(Component.translatable("message.fuseitems.swapped",
                            FusionData.activePart(swapped).getHoverName())));
            return InteractionResult.SUCCESS;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable != null && equippable.swappable()) {
            return equippable.swapWithEquipmentSlot(stack, player);
        }
        ItemStack activePart = FusionData.activePart(parts.get());
        return activePart.getItem().use(level, player, hand);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Optional<FusionData.Parts> parts = FusionData.read(stack, context.getLevel().registryAccess());
        if (parts.isEmpty()) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            FusionData.swap(stack, context.getLevel().registryAccess());
            FusionData.read(stack, context.getLevel().registryAccess()).ifPresent(swapped ->
                    player.sendOverlayMessage(Component.translatable("message.fuseitems.swapped",
                            FusionData.activePart(swapped).getHoverName())));
            return InteractionResult.SUCCESS;
        }
        ItemStack activePart = useOnPart(parts.get());
        if (activePart.getItem() instanceof BlockItem && player != null) {
            player.setItemInHand(context.getHand(), activePart.copy());
            InteractionResult result = activePart.getItem().useOn(
                    new UseOnContext(player, context.getHand(), new BlockHitResult(
                            context.getClickLocation(), context.getClickedFace(),
                            context.getClickedPos(), context.isInside())));
            ItemStack remainder = player.getItemInHand(context.getHand());
            if (result.consumesAction()) {
                if (player.getAbilities().instabuild && !remainder.isEmpty()) {
                    player.setItemInHand(context.getHand(), stack);
                } else {
                    if (!remainder.isEmpty() && !player.getInventory().add(remainder)) {
                        player.drop(remainder, false, net.minecraft.util.Prediction.SERVER_ONLY);
                    }
                    player.setItemInHand(context.getHand(), inactivePart(parts.get(), activePart).copy());
                }
            } else {
                player.setItemInHand(context.getHand(), stack);
            }
            return result;
        }
        return activePart.getItem().useOn(context);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
        FusionData.read(stack, level.registryAccess()).ifPresent(parts ->
                FusionData.activePart(parts).getItem().onUseTick(level, entity, stack, remainingTicks));
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        return FusionData.read(stack, level.registryAccess()).map(parts -> {
            ItemStack activePart = FusionData.activePart(parts);
            return activePart.getItem().releaseUsing(stack, level, entity, timeLeft);
        }).orElse(false);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        Optional<FusionData.Parts> parts = FusionData.read(stack, level.registryAccess());
        if (parts.isEmpty()) {
            return stack;
        }
        ItemStack activePart = FusionData.activePart(parts.get());
        ItemStack result = activePart.getItem().finishUsingItem(stack, level, entity);
        if (result.isEmpty()) {
            return inactivePart(parts.get(), activePart).copy();
        }
        return result;
    }

    private static ItemStack useOnPart(FusionData.Parts parts) {
        ItemStack activePart = FusionData.activePart(parts);
        if (activePart.getItem() instanceof BlockItem) {
            return activePart;
        }
        if (parts.first().getItem() instanceof BlockItem) {
            return parts.first();
        }
        if (parts.second().getItem() instanceof BlockItem) {
            return parts.second();
        }
        return activePart;
    }

    private static ItemStack inactivePart(FusionData.Parts parts, ItemStack activePart) {
        return activePart == parts.first() ? parts.second() : parts.first();
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return FusionData.useAnimation(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return FusionData.read(stack, entity.level().registryAccess())
                .map(parts -> FusionData.activePart(parts).getItem().getUseDuration(stack, entity))
                .orElse(0);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        // Inventory.tick passes a null slot for items that are merely carried, so the
        // slot has to be null-checked before asking whether it is an armor slot.
        if (!(entity instanceof Player player) || slot == null || !slot.isArmor()) {
            return;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null || equippable.slot() != slot) {
            return;
        }
        var customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return;
        }
        var tag = customData.copyTag();
        for (var effect : SpecialPairs.effectsFor(
                tag.getStringOr("firstId", ""), tag.getStringOr("secondId", ""))) {
            MobEffectInstance current = player.getEffect(effect);
            if (current == null || current.getDuration() <= 20) {
                player.addEffect(new MobEffectInstance(effect, 80, 0, true, false, true));
            }
        }
    }
}
