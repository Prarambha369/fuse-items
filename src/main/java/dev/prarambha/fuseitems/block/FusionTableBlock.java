package dev.prarambha.fuseitems.block;

import dev.prarambha.fuseitems.FuseItems;
import dev.prarambha.fuseitems.logic.FusionConfig;
import dev.prarambha.fuseitems.logic.FusionData;
import dev.prarambha.fuseitems.logic.FusionMath;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;

import java.util.Optional;

public final class FusionTableBlock extends Block implements EntityBlock {
    public FusionTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FusionTableBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof FusionTableBlockEntity table)) {
            return InteractionResult.PASS;
        }

        if (held.isEmpty()) {
            return InteractionResult.PASS;
        }

        if (held.is(FuseItems.FUSED_ITEM)) {
            Optional<FusionData.Parts> decoded = FusionData.read(held, level.registryAccess());
            if (decoded.isEmpty()) {
                player.sendOverlayMessage(Component.translatable("message.fuseitems.invalid_fused"));
                return InteractionResult.FAIL;
            }
            FusionData.Parts parts = decoded.get();
            int damage = held.getDamageValue();
            FusionMath.SplitDurability split = FusionMath.split(damage,
                    parts.first().getDamageValue(), parts.second().getDamageValue(),
                    parts.first().getMaxDamage(), parts.second().getMaxDamage());
            ItemStack first = parts.first().copy();
            ItemStack second = parts.second().copy();
            if (first.isDamageableItem()) {
                first.setDamageValue(split.firstDamage());
            }
            if (second.isDamageableItem()) {
                second.setDamageValue(split.secondDamage());
            }
            held.shrink(1);
            give(player, first);
            give(player, second);
            player.sendOverlayMessage(Component.translatable("message.fuseitems.split",
                    parts.firstName(), parts.secondName()));
            return InteractionResult.CONSUME;
        }

        if (!FusionData.isValidPart(held)) {
            player.sendOverlayMessage(Component.translatable("message.fuseitems.unsupported_item"));
            return InteractionResult.FAIL;
        }

        if (table.getFirstInput().isEmpty()) {
            ItemStack stored = held.copyWithCount(1);
            held.shrink(1);
            table.setFirstInput(stored);
            player.sendOverlayMessage(Component.translatable("message.fuseitems.first_item_inserted",
                    stored.getHoverName()));
            return InteractionResult.CONSUME;
        }

        ItemStack first = table.getFirstInput();
        if (!FusionConfig.allowAnyItems && !isSupported(first, held)) {
            player.sendOverlayMessage(Component.translatable("message.fuseitems.item_not_supported"));
            return InteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild && player.experienceLevel < FusionConfig.xpCost) {
            player.sendOverlayMessage(Component.translatable("message.fuseitems.xp_required",
                    FusionConfig.xpCost));
            return InteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild) {
            player.giveExperienceLevels(-FusionConfig.xpCost);
        }

        ItemStack second = held.copyWithCount(1);
        held.shrink(1);
        ItemStack fused = FusionData.create(first, second, level.registryAccess());
        table.setFirstInput(ItemStack.EMPTY);
        give(player, fused);
        player.sendOverlayMessage(Component.translatable("message.fuseitems.fused",
                first.getHoverName(), second.getHoverName()));
        return InteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof FusionTableBlockEntity table)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack pending = table.getFirstInput();
        if (pending.isEmpty()) {
            return InteractionResult.PASS;
        }
        give(player, pending.copy());
        table.setFirstInput(ItemStack.EMPTY);
        player.sendOverlayMessage(Component.translatable("message.fuseitems.pending_returned",
                pending.getHoverName()));
        return InteractionResult.CONSUME;
    }

    private static boolean isSupported(ItemStack first, ItemStack second) {
        return first.isDamageableItem() || second.isDamageableItem()
                || first.getUseAnimation() != ItemUseAnimation.NONE
                || second.getUseAnimation() != ItemUseAnimation.NONE;
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }
}
