package dev.prarambha.fuseitems.block;

import dev.prarambha.fuseitems.FuseItems;
import dev.prarambha.fuseitems.item.FusedItem;
import dev.prarambha.fuseitems.logic.FusionData;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class FusionGameTests {
    @GameTest(maxTicks = 5)
    public void fusesAndSplitsCombatAndToolPairs(GameTestHelper helper) {
        // Creative players can draw a bow without any arrow being found, which would hide a broken lookup.
        TableFixture fixture = table(helper, GameType.SURVIVAL);
        fixture.player().experienceLevel = 9;

        ItemStack swordBow = fuse(fixture, Items.WOODEN_SWORD, Items.BOW);
        helper.assertTrue(swordBow.is(FuseItems.FUSED_ITEM), "Sword-bow fusion should produce a fused item");
        helper.assertTrue(swordBow.getUseAnimation() == ItemUseAnimation.BOW,
                "Sword-bow fusion should retain the bow use action");
        Player player = fixture.player();
        player.setItemInHand(InteractionHand.MAIN_HAND, swordBow.copy());
        player.getInventory().add(new ItemStack(Items.ARROW));
        InteractionResult bowUse = swordBow.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(bowUse.consumesAction() && player.isUsingItem(),
                "Sword-bow fusion should start bow use");
        player.stopUsingItem();
        split(fixture, swordBow, Items.WOODEN_SWORD, Items.BOW);

        ItemStack swordAxe = fuse(fixture, Items.WOODEN_SWORD, Items.WOODEN_AXE);
        double expectedDamage = attackDamage(new ItemStack(Items.WOODEN_SWORD))
                + attackDamage(new ItemStack(Items.WOODEN_AXE));
        helper.assertTrue(Math.abs(attackDamage(swordAxe) - expectedDamage) < 0.001,
                "Sword-axe fusion should combine both attack damage modifiers");
        split(fixture, swordAxe, Items.WOODEN_SWORD, Items.WOODEN_AXE);

        ItemStack pickaxeAxe = fuse(fixture, Items.WOODEN_PICKAXE, Items.WOODEN_AXE);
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
        helper.assertTrue(Math.abs(attackSpeed(pickaxeAxe) - attackSpeed(new ItemStack(Items.WOODEN_PICKAXE))) < 0.001,
                "Pickaxe-axe should keep the faster part's attack speed instead of summing penalties");
        split(fixture, pickaxeAxe, Items.WOODEN_PICKAXE, Items.WOODEN_AXE);
        helper.succeed();
    }

    @GameTest(maxTicks = 5)
    public void preservesInputDamageEnchantmentsAndStackRemainders(GameTestHelper helper) {
        TableFixture fixture = table(helper);
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var sharpness = enchantments.getOrThrow(Enchantments.SHARPNESS);
        var unbreaking = enchantments.getOrThrow(Enchantments.UNBREAKING);
        ItemStack sword = new ItemStack(Items.WOODEN_SWORD, 3);
        sword.setDamageValue(12);
        sword.enchant(sharpness, 2);
        ItemStack axe = new ItemStack(Items.WOODEN_AXE, 2);
        axe.setDamageValue(7);
        axe.enchant(unbreaking, 1);

        ItemStack fused = fuse(fixture, sword, axe);
        helper.assertTrue(sword.getCount() == 2 && axe.getCount() == 1,
                "Fusion should consume one item from each input stack");
        helper.assertTrue(fused.getDamageValue() == 19,
                "Fused durability should account for damage already on both parts");
        helper.assertTrue(fused.get(DataComponents.ENCHANTMENTS).getLevel(sharpness) == 2
                        && fused.get(DataComponents.ENCHANTMENTS).getLevel(unbreaking) == 1,
                "Fused item should combine enchantments from both parts");
        FusionData.Parts parts = FusionData.read(fused, helper.getLevel().registryAccess()).orElseThrow();
        helper.assertTrue(parts.first().getDamageValue() == 12 && parts.second().getDamageValue() == 7,
                "Stored parts should preserve their original damage");
        helper.assertTrue(parts.first().getEnchantments().getLevel(sharpness) == 2
                        && parts.second().getEnchantments().getLevel(unbreaking) == 1,
                "Stored parts should preserve their original enchantments");

        fused.setDamageValue(fused.getDamageValue() + 20);
        split(fixture, fused, Items.WOODEN_SWORD, Items.WOODEN_AXE);
        helper.assertTrue(fixture.player().getInventory().contains(stack ->
                        stack.is(Items.WOODEN_SWORD) && stack.getDamageValue() == 23
                                && stack.getEnchantments().getLevel(sharpness) == 2),
                "Split sword should retain its enchantment and receive only the fusion wear");
        helper.assertTrue(fixture.player().getInventory().contains(stack ->
                        stack.is(Items.WOODEN_AXE) && stack.getDamageValue() == 18
                                && stack.getEnchantments().getLevel(unbreaking) == 1),
                "Split axe should retain its enchantment and receive only the fusion wear");
        helper.succeed();
    }

    @GameTest(maxTicks = 5)
    public void loadedArrowsAndBundleContentsAreNeitherLostNorDuplicated(GameTestHelper helper) {
        TableFixture fixture = table(helper);
        Player player = fixture.player();
        var registries = helper.getLevel().registryAccess();
        var loaded = ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW)));

        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, loaded);
        ItemStack pair = FusionData.create(new ItemStack(Items.CROSSBOW), crossbow, registries);
        FusionData.swap(pair, registries);
        helper.assertTrue(!CrossbowItem.isCharged(pair), "Swapping should activate the empty crossbow");
        FusionData.swap(pair, registries);
        helper.assertTrue(CrossbowItem.isCharged(pair), "Swapping back should find the loaded crossbow");

        player.setItemInHand(InteractionHand.MAIN_HAND, pair);
        pair.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        split(fixture, pair, Items.CROSSBOW, Items.CROSSBOW);
        helper.assertTrue(!player.getInventory().contains(CrossbowItem::isCharged),
                "A crossbow fused while loaded and then shot should split unloaded");
        player.getInventory().clearContent();

        ItemStack swordCrossbow = fuse(fixture, Items.WOODEN_SWORD, Items.CROSSBOW);
        swordCrossbow.set(DataComponents.CHARGED_PROJECTILES, loaded);
        split(fixture, swordCrossbow, Items.WOODEN_SWORD, Items.CROSSBOW);
        helper.assertTrue(player.getInventory().contains(CrossbowItem::isCharged),
                "A crossbow loaded after fusing should split loaded");

        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS,
                new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND)))));
        ItemStack swordBundle = FusionData.create(new ItemStack(Items.WOODEN_SWORD), bundle, registries);
        swordBundle.onUseTick(helper.getLevel(), player, swordBundle.getUseDuration(player));
        helper.assertTrue(swordBundle.get(DataComponents.BUNDLE_CONTENTS).isEmpty()
                        && FusionData.read(swordBundle, registries).orElseThrow().second()
                        .get(DataComponents.BUNDLE_CONTENTS).isEmpty(),
                "Emptying a fused bundle should also empty the stored bundle");
        helper.succeed();
    }

    @GameTest(maxTicks = 5)
    public void foodUsePreservesTheOtherPart(GameTestHelper helper) {
        TableFixture fixture = table(helper, GameType.SURVIVAL);
        fixture.player().experienceLevel = 6;

        ItemStack appleSword = fuse(fixture, Items.GOLDEN_APPLE, Items.IRON_SWORD);
        helper.assertTrue(appleSword.getUseAnimation() == ItemUseAnimation.EAT,
                "Food fusion should expose the eating action");
        ItemStack eaten = appleSword.getItem().finishUsingItem(
                appleSword.copy(), helper.getLevel(), fixture.player());
        helper.assertTrue(eaten.is(Items.IRON_SWORD),
                "Eating a fused food should return the non-food part instead of deleting it");
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void thrownFusedItemsDropWhereTheyLand(GameTestHelper helper) {
        var level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.STONE);
        ItemStack fused = FusionData.create(new ItemStack(Items.SNOWBALL),
                new ItemStack(Items.WOODEN_SWORD), level.registryAccess());

        Snowball snowball = new Snowball(level, player, fused.copy());
        snowball.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))));
        snowball.shoot(1.0, 0.0, 0.0, 1.0F, 0.0F);
        level.addFreshEntity(snowball);

        // The throw consumes the fused stack, so the item entity at the wall is what keeps it.
        helper.succeedWhen(() -> helper.assertItemEntityPresent(FuseItems.FUSED_ITEM));
    }

    @GameTest(maxTicks = 5)
    public void blockPlacementAndArmorEffectsSurviveFusion(GameTestHelper helper) {
        TableFixture fixture = table(helper, GameType.SURVIVAL);
        fixture.player().experienceLevel = 6;
        BlockPos supportPos = new BlockPos(2, 1, 1);
        helper.setBlock(supportPos, Blocks.STONE);

        ItemStack dirtBow = fuse(fixture, Items.DIRT, Items.BOW);
        fixture.player().setItemInHand(InteractionHand.MAIN_HAND, dirtBow.copy());
        BlockHitResult blockHit = new BlockHitResult(
                Vec3.atCenterOf(helper.absolutePos(supportPos)), Direction.UP,
                helper.absolutePos(supportPos), false);
        InteractionResult placeResult = dirtBow.getItem().useOn(
                new UseOnContext(fixture.player(), InteractionHand.MAIN_HAND, blockHit));
        helper.assertTrue(placeResult.consumesAction(),
                "A fused block item should return a successful placement result, got " + placeResult);
        helper.assertTrue(helper.getBlockState(supportPos.above()).is(Blocks.DIRT),
                "A fused block item should still place its block, got "
                        + helper.getBlockState(supportPos.above()));
        helper.assertTrue(fixture.player().getItemInHand(InteractionHand.MAIN_HAND).is(Items.BOW),
                "Placing the block part should leave the other part in hand");

        ItemStack armorFeather = fuse(fixture, Items.IRON_CHESTPLATE, Items.FEATHER);
        helper.assertTrue(armorFeather.has(DataComponents.EQUIPPABLE),
                "Armor fusion should remain equippable");
        ((FusedItem) armorFeather.getItem()).inventoryTick(
                armorFeather, helper.getLevel(), fixture.player(), EquipmentSlot.CHEST);
        helper.assertTrue(fixture.player().hasEffect(MobEffects.SLOW_FALLING),
                "A feather fused into armor should grant slow falling");
        helper.succeed();
    }

    @GameTest(maxTicks = 5)
    public void rejectsAirBooksAndShulkerBoxesAndSplitsFusedInputs(GameTestHelper helper) {
        TableFixture fixture = table(helper);
        FusionTableBlock table = fixture.table();
        Player player = fixture.player();
        BlockPos tablePos = fixture.tablePos();
        BlockHitResult hit = fixture.hit();

        helper.assertTrue(table.useWithoutItem(helper.getLevel().getBlockState(tablePos),
                        helper.getLevel(), tablePos, player, hit) == InteractionResult.PASS,
                "An empty hand on an empty table should be a safe no-op");
        for (Item invalid : new Item[]{Items.BOOK, Items.WRITTEN_BOOK, Items.SHULKER_BOX}) {
            ItemStack held = new ItemStack(invalid);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            helper.assertTrue(table.useItemOn(held, helper.getLevel().getBlockState(tablePos),
                            helper.getLevel(), tablePos, player, InteractionHand.MAIN_HAND, hit)
                            == InteractionResult.FAIL,
                    invalid + " should be rejected cleanly");
            helper.assertTrue(held.getCount() == 1,
                    "Rejected inputs should not be consumed");
        }

        ItemStack pending = new ItemStack(Items.STICK);
        player.setItemInHand(InteractionHand.MAIN_HAND, pending);
        helper.assertTrue(table.useItemOn(pending, helper.getLevel().getBlockState(tablePos),
                        helper.getLevel(), tablePos, player, InteractionHand.MAIN_HAND, hit)
                        == InteractionResult.CONSUME,
                "A valid first item should remain insertable");
        ItemStack invalidSecond = new ItemStack(Items.BOOK);
        player.setItemInHand(InteractionHand.MAIN_HAND, invalidSecond);
        helper.assertTrue(table.useItemOn(invalidSecond, helper.getLevel().getBlockState(tablePos),
                        helper.getLevel(), tablePos, player, InteractionHand.MAIN_HAND, hit)
                        == InteractionResult.FAIL
                        && invalidSecond.getCount() == 1
                        && fixture.tableEntity().getFirstInput().is(Items.STICK),
                "An invalid second item should leave both it and the pending input untouched");

        ItemStack fused = FusionData.create(new ItemStack(Items.WOODEN_SWORD),
                new ItemStack(Items.BOW), helper.getLevel().registryAccess());
        player.setItemInHand(InteractionHand.MAIN_HAND, fused);
        helper.assertTrue(table.useItemOn(fused, helper.getLevel().getBlockState(tablePos),
                        helper.getLevel(), tablePos, player, InteractionHand.MAIN_HAND, hit)
                        == InteractionResult.CONSUME,
                "Holding a fused item at the table should split it, not nest another fusion");
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(Items.WOODEN_SWORD))
                        && player.getInventory().contains(stack -> stack.is(Items.BOW))
                        && fixture.tableEntity().getFirstInput().is(Items.STICK),
                "Splitting a fused item should return both parts and preserve a separate pending input");
        helper.succeed();
    }

    private static TableFixture table(GameTestHelper helper) {
        return table(helper, GameType.CREATIVE);
    }

    private static TableFixture table(GameTestHelper helper, GameType gameType) {
        BlockPos relativePos = new BlockPos(1, 1, 1);
        BlockPos tablePos = helper.absolutePos(relativePos);
        helper.setBlock(relativePos, FuseItems.FUSION_TABLE);
        Player player = helper.makeMockPlayer(gameType);
        player.getAbilities().instabuild = gameType == GameType.CREATIVE;
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(tablePos), Direction.UP, tablePos, false);
        return new TableFixture(helper, player, (FusionTableBlock) FuseItems.FUSION_TABLE,
                tablePos, hit);
    }

    private static ItemStack fuse(TableFixture fixture, Item first, Item second) {
        return fuse(fixture, new ItemStack(first), new ItemStack(second));
    }

    private static ItemStack fuse(TableFixture fixture, ItemStack first, ItemStack second) {
        Player player = fixture.player();
        player.setItemInHand(InteractionHand.MAIN_HAND, first);
        fixture.helper().assertTrue(fixture.table().useItemOn(first,
                        fixture.helper().getLevel().getBlockState(fixture.tablePos()),
                        fixture.helper().getLevel(), fixture.tablePos(), player,
                        InteractionHand.MAIN_HAND, fixture.hit()) == InteractionResult.CONSUME,
                "First item should be accepted by the table");

        player.setItemInHand(InteractionHand.MAIN_HAND, second);
        fixture.helper().assertTrue(fixture.table().useItemOn(second,
                        fixture.helper().getLevel().getBlockState(fixture.tablePos()),
                        fixture.helper().getLevel(), fixture.tablePos(), player,
                        InteractionHand.MAIN_HAND, fixture.hit()) == InteractionResult.CONSUME,
                "Second item should fuse at the table");

        ItemStack fused = takeItem(player.getInventory(), FuseItems.FUSED_ITEM);
        fixture.helper().assertTrue(!fused.isEmpty(), "Fused item should be given to the player");
        return fused;
    }

    private static void split(TableFixture fixture, ItemStack fused, Item first, Item second) {
        Player player = fixture.player();
        ItemStack held = fused.copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        fixture.helper().assertTrue(fixture.table().useItemOn(held,
                        fixture.helper().getLevel().getBlockState(fixture.tablePos()),
                        fixture.helper().getLevel(), fixture.tablePos(), player,
                        InteractionHand.MAIN_HAND, fixture.hit()) == InteractionResult.CONSUME,
                "Fused item should split at the table");
        fixture.helper().assertTrue(held.isEmpty(), "Splitting should consume the fused item");
        fixture.helper().assertTrue(player.getInventory().contains(stack -> stack.is(first)),
                "Split should return the first source item");
        fixture.helper().assertTrue(player.getInventory().contains(stack -> stack.is(second)),
                "Split should return the second source item");
    }

    private static ItemStack takeItem(Inventory inventory, Item item) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                return inventory.removeItem(slot, 1);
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

    private static double attackSpeed(ItemStack stack) {
        var modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) {
            return 0;
        }
        return modifiers.modifiers().stream()
                .filter(entry -> entry.attribute().equals(Attributes.ATTACK_SPEED))
                .mapToDouble(entry -> entry.modifier().amount())
                .sum();
    }

    private record TableFixture(GameTestHelper helper, Player player, FusionTableBlock table,
                                BlockPos tablePos, BlockHitResult hit) {
        private FusionTableBlockEntity tableEntity() {
            return (FusionTableBlockEntity) helper.getLevel().getBlockEntity(tablePos);
        }
    }
}
