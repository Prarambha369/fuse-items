package dev.prarambha.fuseitems.block;

import dev.prarambha.fuseitems.FuseItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class FusionGameTests {
    @GameTest(maxTicks = 5)
    public void fusesAndSplitsCombatAndToolPairs(GameTestHelper helper) {
        BlockPos relativeTablePos = new BlockPos(1, 1, 1);
        BlockPos tablePos = helper.absolutePos(relativeTablePos);
        helper.setBlock(relativeTablePos, FuseItems.FUSION_TABLE);
        FusionTableBlock table = (FusionTableBlock) FuseItems.FUSION_TABLE;
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().instabuild = true;
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(tablePos), Direction.UP, tablePos, false);

        ItemStack swordBow = fuse(table, helper, player, tablePos, hit, Items.WOODEN_SWORD, Items.BOW);
        helper.assertTrue(swordBow.is(FuseItems.FUSED_ITEM), "Sword-bow fusion should produce a fused item");
        helper.assertTrue(swordBow.getUseAnimation() == ItemUseAnimation.BOW,
                "Sword-bow fusion should retain the bow use action");
        double swordDamage = attackDamage(new ItemStack(Items.WOODEN_SWORD));
        helper.assertTrue(swordDamage > 0 && attackDamage(swordBow) >= swordDamage,
                "Sword-bow fusion should preserve sword attack damage");
        player.getInventory().add(new ItemStack(Items.ARROW));
        player.setItemInHand(InteractionHand.MAIN_HAND, swordBow.copy());
        InteractionResult bowUse = swordBow.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(bowUse == InteractionResult.CONSUME && player.isUsingItem(),
                "Sword-bow fusion should start bow use");
        player.stopUsingItem();
        split(table, helper, player, tablePos, hit, swordBow, Items.WOODEN_SWORD, Items.BOW);

        ItemStack pickaxeAxe = fuse(table, helper, player, tablePos, hit,
                Items.WOODEN_PICKAXE, Items.WOODEN_AXE);
        helper.assertTrue(pickaxeAxe.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()),
                "Pickaxe-axe fusion should be a correct stone tool");
        helper.assertTrue(pickaxeAxe.isCorrectToolForDrops(Blocks.OAK_LOG.defaultBlockState()),
                "Pickaxe-axe fusion should be a correct wood tool");
        helper.assertTrue(pickaxeAxe.getDestroySpeed(Blocks.STONE.defaultBlockState())
                        >= new ItemStack(Items.WOODEN_PICKAXE).getDestroySpeed(Blocks.STONE.defaultBlockState()),
                "Pickaxe-axe fusion should preserve pickaxe mining speed");
        helper.assertTrue(pickaxeAxe.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState())
                        >= new ItemStack(Items.WOODEN_AXE).getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()),
                "Pickaxe-axe fusion should preserve axe mining speed");
        split(table, helper, player, tablePos, hit, pickaxeAxe, Items.WOODEN_PICKAXE, Items.WOODEN_AXE);
        helper.succeed();
    }

    private static ItemStack fuse(FusionTableBlock table, GameTestHelper helper, Player player, BlockPos tablePos,
                                  BlockHitResult hit, Item first, Item second) {
        var state = helper.getLevel().getBlockState(tablePos);
        ItemStack firstStack = new ItemStack(first);
        player.setItemInHand(InteractionHand.MAIN_HAND, firstStack);
        helper.assertTrue(table.useItemOn(firstStack, state, helper.getLevel(), tablePos, player,
                        InteractionHand.MAIN_HAND, hit) == InteractionResult.CONSUME,
                "First item should be accepted by the table");

        ItemStack secondStack = new ItemStack(second);
        player.setItemInHand(InteractionHand.MAIN_HAND, secondStack);
        helper.assertTrue(table.useItemOn(secondStack, state, helper.getLevel(), tablePos, player,
                        InteractionHand.MAIN_HAND, hit) == InteractionResult.CONSUME,
                "Second item should fuse at the table");

        ItemStack fused = findItem(player.getInventory(), FuseItems.FUSED_ITEM);
        helper.assertTrue(!fused.isEmpty(), "Fused item should be given to the player");
        return fused;
    }

    private static void split(FusionTableBlock table, GameTestHelper helper, Player player, BlockPos tablePos,
                              BlockHitResult hit, ItemStack fused, Item first, Item second) {
        ItemStack held = fused.copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        helper.assertTrue(table.useItemOn(held, helper.getLevel().getBlockState(tablePos), helper.getLevel(),
                        tablePos, player, InteractionHand.MAIN_HAND, hit) == InteractionResult.CONSUME,
                "Fused item should split at the table");
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(first)),
                "Split should return the first source item");
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(second)),
                "Split should return the second source item");
    }

    private static ItemStack findItem(Inventory inventory, Item item) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static double attackDamage(ItemStack stack) {
        var modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) {
            return 0;
        }
        return modifiers.modifiers().stream()
                .filter(entry -> entry.attribute().equals(Attributes.ATTACK_DAMAGE))
                .mapToDouble(entry -> entry.modifier().amount())
                .sum();
    }
}
