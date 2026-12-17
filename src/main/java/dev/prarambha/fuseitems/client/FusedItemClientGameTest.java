package dev.prarambha.fuseitems.client;

import dev.prarambha.fuseitems.FuseItems;
import dev.prarambha.fuseitems.block.FusionTableBlockEntity;
import dev.prarambha.fuseitems.logic.FusionData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Drives a creative singleplayer world through the real Fusion Table interaction and captures the
 * screenshots used by the README.
 *
 * <p>Table clicks go through the vanilla client player controller ({@code MultiPlayerGameMode}), so
 * they do not depend on aiming. Everything the player holds is used by pressing the real use and
 * sneak keys: a use that the item itself refuses to start must show up here as a failure.
 */
public final class FusedItemClientGameTest implements FabricClientGameTest {
    private static final Path SCREENSHOT_DIRECTORY = Path.of(System.getProperty("user.dir"))
            .resolveSibling("branding").resolve("screenshots").toAbsolutePath();
    /** Hotbar slot used to hold the item that is currently being fused. */
    private static final int WORK_SLOT = 8;
    /** Index of hotbar slot 0 inside the player inventory menu. */
    private static final int FIRST_HOTBAR_MENU_SLOT = 36;
    private static final int INVENTORY_IMAGE_WIDTH = 176;
    private static final int INVENTORY_IMAGE_HEIGHT = 166;
    private static final int ARROWS = 31;

    /** Collected instead of thrown at once, so one broken item does not hide the others. */
    private final List<String> failures = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        createScreenshotDirectory();

        try (TestSingleplayerContext singleplayer = context.worldBuilder()
                .adjustSettings(settings -> {
                    settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                    settings.setAllowCommands(true);
                })
                .create()) {
            TestServerContext server = singleplayer.getServer();
            context.waitFor(minecraft -> minecraft.player != null && minecraft.level != null);
            context.runOnClient(minecraft -> {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.options.bobView().set(false);
                // Resize once up front: a screenshot time resize leaves the HUD laid out for the
                // old size while the world is rendered at the new one.
                minecraft.getWindow().setWidth(1280);
                minecraft.getWindow().setHeight(720);
            });
            context.waitTicks(20);
            runCommand(server, "time set noon");
            runCommand(server, "gamerule doDaylightCycle false");
            runCommand(server, "clear @a");
            // Fusing costs experience levels outside creative mode.
            runCommand(server, "xp add @a 30 levels");
            // Switching through the server API keeps the "Your game mode has been updated" chat
            // line out of the screenshots, unlike running /gamemode.
            server.runOnServer(state -> player(state).setGameMode(GameType.SURVIVAL));

            BlockPos tablePos = placeTable(server);
            context.waitTicks(5);

            // Fuse three pairs through the real table, one after the other.
            fuse(context, server, tablePos, Items.DIAMOND_SWORD, Items.BOW, 0);
            fuse(context, server, tablePos, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, 1);
            fuse(context, server, tablePos, Items.DIAMOND_SWORD, Items.GOLDEN_APPLE, 2);

            // Let the action bar messages from the fusions fade before taking screenshots.
            context.waitTicks(70);

            // Aim at the table so the shot shows both the fused item and where it came from.
            selectHotbarSlot(context, server, 0);
            context.getInput().lookAt(tablePos);
            context.waitTicks(5);
            capture(context, "fused-item-first-person");

            // The fused sword-bow keeps the bow as its active part, so holding the use button
            // draws it exactly like a vanilla bow.
            runCommand(server, "item replace entity @a hotbar.3 with arrow " + ARROWS);
            lookAt(context, 180.0F, -45.0F);
            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(16);
            check("table-fused bow draws", isUsing(context, server, ItemUseAnimation.BOW), "");
            capture(context, "fused-item-bow-drawing");
            context.getInput().releaseKey(options -> options.keyUse);
            context.waitTicks(3);
            runCommand(server, "clear @a arrow");

            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.waitTicks(5);
            capture(context, "fused-item-third-person");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(3);

            openInventory(context);
            capture(context, "fused-items-inventory");
            hoverSlot(context, FIRST_HOTBAR_MENU_SLOT);
            capture(context, "fused-item-tooltip");
            closeScreen(context);

            // Sneak + use swaps the active part. The pickaxe-axe pair is used here because both
            // parts are plain tools, so swapping visibly changes which sprite is drawn on top.
            selectHotbarSlot(context, server, 1);
            lookAt(context, -135.0F, -12.0F);
            context.waitTicks(3);
            sneakUse(context);
            server.waitFor(state -> FusionData.read(heldItem(state), state.overworld().registryAccess())
                    .map(parts -> parts.first().is(Items.DIAMOND_AXE)
                            && parts.second().is(Items.DIAMOND_PICKAXE))
                    .orElse(false));
            context.waitTicks(3);
            capture(context, "fused-item-after-swap");

            // Use the fused sword-bow on the table to split it back into both parts.
            selectHotbarSlot(context, server, 0);
            context.getInput().lookAt(tablePos);
            context.waitTicks(3);
            useOnTable(context, tablePos);
            server.waitFor(state -> playerInventory(state).contains(stack -> stack.is(Items.DIAMOND_SWORD))
                    && playerInventory(state).contains(stack -> stack.is(Items.BOW))
                    && !playerInventory(state).contains(stack -> stack.is(FuseItems.FUSED_ITEM)
                            && FusionData.read(stack, state.overworld().registryAccess())
                            .map(parts -> parts.first().is(Items.DIAMOND_SWORD)
                                    && parts.second().is(Items.BOW))
                            .orElse(false)));
            context.waitTicks(5);

            openInventory(context);
            capture(context, "fused-item-after-split");
            closeScreen(context);

            checkBow(context, server);
            checkCrossbow(context, server);
            checkTrident(context, server);
            checkOtherHeldUses(context, server);
        }
        if (!failures.isEmpty()) {
            throw new AssertionError("Held use failures:\n" + String.join("\n", failures));
        }
    }

    private void checkBow(ClientGameTestContext context, TestServerContext server) {
        equip(context, server, level -> new ItemStack(Items.BOW), ARROWS, 0, GameType.SURVIVAL);
        checkShot("vanilla bow", shoot(context, server, ItemUseAnimation.BOW), 1, 1);

        PartFactory sword = level -> enchanted(level, Items.DIAMOND_SWORD, Enchantments.LOOTING, 2);
        PartFactory bow = level -> enchanted(level, Items.BOW, Enchantments.PUNCH, 1);
        PartFactory swordBow = fused(sword, bow);
        equip(context, server, swordBow, ARROWS, 0, GameType.SURVIVAL);
        checkShot("fused bow", shoot(context, server, ItemUseAnimation.BOW), 1, 1);
        checkParts(server, "fused bow", sword, bow);
        sneakUse(context);
        checkParts(server, "swapped bow", bow, sword);
        checkShot("swapped bow", shoot(context, server, ItemUseAnimation.BOW), 1, 1);
        checkParts(server, "swapped bow after shot", bow, sword);

        equip(context, server, swordBow, 0, ARROWS, GameType.SURVIVAL);
        checkShot("fused bow, offhand arrows", shoot(context, server, ItemUseAnimation.BOW), 1, 1);

        equip(context, server, fused(sword, level -> enchanted(level, Items.BOW, Enchantments.INFINITY, 1)),
                1, 0, GameType.SURVIVAL);
        checkShot("fused Infinity bow", shoot(context, server, ItemUseAnimation.BOW), 0, 1);

        equip(context, server, swordBow, 0, 0, GameType.CREATIVE);
        checkShot("fused bow, creative without arrows", shoot(context, server, ItemUseAnimation.BOW), 0, 0);

        equip(context, server, swordBow, 0, 0, GameType.SURVIVAL);
        Shot empty = shoot(context, server, ItemUseAnimation.BOW);
        check("fused bow without arrows does nothing",
                !empty.started() && empty.damage() == 0 && empty.durabilityUsed() == 0, empty);
    }

    private void checkCrossbow(ClientGameTestContext context, TestServerContext server) {
        PartFactory sword = level -> enchanted(level, Items.DIAMOND_SWORD, Enchantments.LOOTING, 2);
        PartFactory crossbow = level -> new ItemStack(Items.CROSSBOW);
        for (boolean fuse : new boolean[]{false, true}) {
            String name = fuse ? "fused crossbow" : "vanilla crossbow";
            equip(context, server, fuse ? fused(sword, crossbow) : crossbow, ARROWS, 0, GameType.SURVIVAL);
            Shot load = shoot(context, server, ItemUseAnimation.CROSSBOW);
            check(name + " loads one arrow", load.started() && load.arrowsUsed() == 1 && load.damage() == 0
                    && server.computeOnServer(state -> CrossbowItem.isCharged(heldItem(state))), load);
            if (fuse) {
                sneakUse(context);
                sneakUse(context);
                check("fused crossbow stays loaded after swapping twice",
                        server.computeOnServer(state -> CrossbowItem.isCharged(heldItem(state))), "");
            }
            Shot shot = shoot(context, server, null);
            check(name + " shoots", shot.damage() > 0 && shot.arrowsUsed() == 0 && shot.durabilityUsed() == 1
                    && !server.computeOnServer(state -> CrossbowItem.isCharged(heldItem(state))), shot);
        }
        checkParts(server, "fused crossbow after shot", sword, crossbow);
    }

    private void checkTrident(ClientGameTestContext context, TestServerContext server) {
        PartFactory sword = level -> enchanted(level, Items.DIAMOND_SWORD, Enchantments.LOOTING, 2);
        for (var enchantment : List.of(Enchantments.IMPALING, Enchantments.LOYALTY)) {
            PartFactory trident = level -> enchanted(level, Items.TRIDENT, enchantment, 3);
            String name = "fused trident with " + enchantment.identifier().getPath();
            equip(context, server, fused(sword, trident), 0, 0, GameType.SURVIVAL);
            Vec3 start = server.computeOnServer(state -> player(state).position());
            Shot thrown = shoot(context, server, ItemUseAnimation.TRIDENT);
            check(name + " is thrown", thrown.started() && thrown.damage() > 0, thrown);
            if (enchantment == Enchantments.IMPALING) {
                check(name + " leaves the hand", server.computeOnServer(state -> heldItem(state).isEmpty()), "");
                server.runOnServer(state -> state.overworld()
                        .getEntitiesOfClass(ThrownTrident.class, player(state).getBoundingBox().inflate(32))
                        .forEach(entity -> player(state).teleportTo(entity.getX(), entity.getY(), entity.getZ())));
            }
            context.waitTicks(60);
            checkParts(server, name + " after pickup", sword, trident);
            check(name + " loses durability once",
                    server.computeOnServer(state -> heldItem(state).getDamageValue()) == 1, "");
            server.runOnServer(state -> player(state).teleportTo(start.x, start.y, start.z));
        }
    }

    private void checkOtherHeldUses(ClientGameTestContext context, TestServerContext server) {
        PartFactory sword = level -> new ItemStack(Items.DIAMOND_SWORD);

        equip(context, server, fused(sword, level -> new ItemStack(Items.SHIELD)), 0, 0, GameType.SURVIVAL);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(10);
        check("fused shield blocks", server.computeOnServer(state -> player(state).isBlocking()),
                server.computeOnServer(state -> "offhand=" + player(state).getOffhandItem()));
        releaseUse(context);

        equip(context, server, fused(sword, level -> new ItemStack(Items.GOLDEN_APPLE)), 0, 0, GameType.SURVIVAL);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(10);
        check("fused food is eaten", isUsing(context, server, ItemUseAnimation.EAT), "");
        context.waitTicks(30);
        releaseUse(context);
        check("eating leaves the other part", server.computeOnServer(state ->
                heldItem(state).is(Items.DIAMOND_SWORD) && player(state).hasEffect(MobEffects.REGENERATION)), "");

        equip(context, server, fused(sword, level -> new ItemStack(Items.SPYGLASS)), 0, 0, GameType.SURVIVAL);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(10);
        check("fused spyglass is used", isUsing(context, server, ItemUseAnimation.SPYGLASS), "");
        releaseUse(context);

        equip(context, server, fused(sword, level -> new ItemStack(Items.BRUSH)), 0, 0, GameType.SURVIVAL);
        BlockPos sand = server.computeOnServer(state -> player(state).blockPosition().offset(0, 0, 2));
        server.runOnServer(state -> state.overworld()
                .setBlockAndUpdate(sand, Blocks.SUSPICIOUS_SAND.defaultBlockState()));
        context.getInput().lookAt(sand);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(120);
        releaseUse(context);
        check("fused brush brushes", server.computeOnServer(state ->
                state.overworld().getBlockState(sand).is(Blocks.SAND)), "");
    }

    private interface PartFactory {
        ItemStack create(ServerLevel level);
    }

    private record Shot(boolean started, float damage, int arrowsUsed, int durabilityUsed) {
    }

    private static ItemStack enchanted(ServerLevel level, Item item, ResourceKey<Enchantment> enchantment, int power) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), power);
        return stack;
    }

    private static PartFactory fused(PartFactory first, PartFactory second) {
        return level -> FusionData.create(first.create(level), second.create(level), level.registryAccess());
    }

    /** Empties the inventory, then puts the item in the selected slot and arrows where asked. */
    private static void equip(ClientGameTestContext context, TestServerContext server, PartFactory item,
                              int hotbarArrows, int offhandArrows, GameType gameType) {
        server.runOnServer(state -> {
            ServerPlayer player = player(state);
            player.setGameMode(gameType);
            player.removeAllEffects();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, item.create(state.overworld()));
            player.getInventory().setItem(4, new ItemStack(Items.ARROW, hotbarArrows));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, offhandArrows));
        });
        selectHotbarSlot(context, server, 0);
        context.waitTicks(5);
    }

    /**
     * Holds the real use key for 30 ticks with a fresh husk five blocks ahead, then releases it.
     * A null animation means the item is expected to act at once instead of being held.
     */
    private static Shot shoot(ClientGameTestContext context, TestServerContext server, ItemUseAnimation animation) {
        removeMobs(server);
        runCommand(server, "execute at @p run summon husk ~ ~ ~5 {NoAI:1b,Silent:1b}");
        lookAt(context, 0.0F, 5.0F);
        context.waitTicks(5);
        int arrows = server.computeOnServer(state -> playerInventory(state).countItem(Items.ARROW));
        int damage = server.computeOnServer(state -> heldItem(state).getDamageValue());
        boolean started = false;
        if (animation == null) {
            context.getInput().pressKey(options -> options.keyUse);
        } else {
            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(30);
            started = isUsing(context, server, animation);
            context.getInput().releaseKey(options -> options.keyUse);
        }
        context.waitTicks(15);
        Shot shot = new Shot(started,
                server.computeOnServer(state -> (float) mobs(state).stream()
                        .mapToDouble(mob -> mob.getMaxHealth() - mob.getHealth()).sum()),
                arrows - server.computeOnServer(state -> playerInventory(state).countItem(Items.ARROW)),
                server.computeOnServer(state -> heldItem(state).getDamageValue()) - damage);
        removeMobs(server);
        return shot;
    }

    private static List<Mob> mobs(MinecraftServer state) {
        return state.overworld().getEntitiesOfClass(Mob.class, player(state).getBoundingBox().inflate(32));
    }

    private static void removeMobs(TestServerContext server) {
        server.runOnServer(state -> mobs(state).forEach(Mob::discard));
    }

    /** True when both sides agree the held item is in use with the given pose. */
    private static boolean isUsing(ClientGameTestContext context, TestServerContext server,
                                   ItemUseAnimation animation) {
        return context.computeOnClient(minecraft -> minecraft.player.isUsingItem()
                && minecraft.player.getUseItem().getUseAnimation() == animation)
                && server.computeOnServer(state -> player(state).isUsingItem());
    }

    private void checkShot(String name, Shot shot, int arrowsUsed, int durabilityUsed) {
        check(name, shot.started() && shot.damage() > 0 && shot.arrowsUsed() == arrowsUsed
                && shot.durabilityUsed() == durabilityUsed, shot);
    }

    /** The held item must still be one fused item whose stored parts are exactly the originals. */
    private void checkParts(TestServerContext server, String name, PartFactory first, PartFactory second) {
        check(name + " keeps both parts", server.computeOnServer(state -> {
            ServerLevel level = state.overworld();
            ItemStack expected = fused(first, second).create(level);
            return playerInventory(state).countItem(FuseItems.FUSED_ITEM) == 1
                    && heldItem(state).getEnchantments().equals(expected.getEnchantments())
                    && FusionData.read(heldItem(state), level.registryAccess())
                    .map(parts -> ItemStack.isSameItemSameComponents(parts.first(), first.create(level))
                            && ItemStack.isSameItemSameComponents(parts.second(), second.create(level)))
                    .orElse(false);
        }), server.computeOnServer(state -> heldItem(state).toString()));
    }

    private void check(String name, boolean passed, Object detail) {
        String line = (passed ? "PASS " : "FAIL ") + name + " " + detail;
        System.out.println("[held-use] " + line);
        if (!passed) {
            failures.add(line);
        }
    }

    private static void createScreenshotDirectory() {
        try {
            Files.createDirectories(SCREENSHOT_DIRECTORY);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not create " + SCREENSHOT_DIRECTORY, exception);
        }
    }

    private static TestScreenshotOptions screenshot(String name) {
        return TestScreenshotOptions.of(name)
                .disableCounterPrefix()
                .withDestinationDir(SCREENSHOT_DIRECTORY);
    }

    /** Clears leftover toasts, then captures one README screenshot. */
    private static void capture(ClientGameTestContext context, String name) {
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        // Switching slots resets attack strength, which keeps the held item lowered until it recovers.
        context.waitFor(minecraft -> minecraft.player.getAttackStrengthScale(0.0F) >= 1.0F);
        context.waitTicks(2);
        context.takeScreenshot(screenshot(name));
    }

    /** Runs a command without echoing its result into the player's chat. */
    private static void runCommand(TestServerContext server, String command) {
        server.runOnServer(state -> state.getCommands()
                .performPrefixedCommand(state.createCommandSourceStack().withSuppressedOutput(), command));
    }

    private static BlockPos placeTable(TestServerContext server) {
        return server.computeOnServer(state -> {
            BlockPos tablePos = player(state).blockPosition().offset(3, 0, 0);
            state.overworld().setBlockAndUpdate(tablePos, FuseItems.FUSION_TABLE.defaultBlockState());
            return tablePos;
        });
    }

    /**
     * Fuses two items through real table interactions and moves the result into {@code targetSlot}
     * so the next fusion starts from an empty working slot.
     */
    private static void fuse(ClientGameTestContext context, TestServerContext server, BlockPos tablePos,
                             Item firstItem, Item secondItem, int targetSlot) {
        giveHeldItem(context, server, firstItem);
        useOnTable(context, tablePos);
        server.waitFor(state -> !tableInput(state, tablePos).isEmpty());

        giveHeldItem(context, server, secondItem);
        useOnTable(context, tablePos);
        server.waitFor(state -> findFused(state, firstItem, secondItem).isPresent());
        stageFusedItem(server, firstItem, secondItem, targetSlot);
        context.waitTicks(2);
        context.waitFor(minecraft -> minecraft.player.getInventory().getItem(targetSlot).is(FuseItems.FUSED_ITEM));
    }

    private static void giveHeldItem(ClientGameTestContext context, TestServerContext server, Item item) {
        selectHotbarSlot(context, server, WORK_SLOT);
        runCommand(server, "item replace entity @a hotbar." + WORK_SLOT + " with "
                + BuiltInRegistries.ITEM.getKey(item));
        context.waitTicks(2);
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(item));
    }

    /**
     * Performs a right-click on the Fusion Table using the vanilla client player controller, which
     * is the same path a real click takes once the input layer has been processed.
     */
    private static void useOnTable(ClientGameTestContext context, BlockPos tablePos) {
        context.runOnClient(minecraft -> {
            BlockHitResult hit = minecraft.hitResult instanceof BlockHitResult blockHit
                    && blockHit.getBlockPos().equals(tablePos)
                    ? blockHit
                    : new BlockHitResult(Vec3.atCenterOf(tablePos), Direction.UP, tablePos, false);
            minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, hit);
        });
        context.waitTicks(2);
    }

    private static void releaseUse(ClientGameTestContext context) {
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(5);
    }

    private static void sneakUse(ClientGameTestContext context) {
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(5);
    }

    private static void selectHotbarSlot(ClientGameTestContext context, TestServerContext server, int slot) {
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(slot));
        server.runOnServer(state -> {
            player(state).getInventory().setSelectedSlot(slot);
            player(state).containerMenu.broadcastChanges();
        });
        context.waitTicks(2);
    }

    private static void lookAt(ClientGameTestContext context, float yaw, float pitch) {
        context.getInput().lookAt(yaw, pitch);
        context.waitTicks(2);
    }

    private static void stageFusedItem(TestServerContext server, Item firstItem, Item secondItem, int targetSlot) {
        server.runOnServer(state -> {
            Inventory inventory = player(state).getInventory();
            int found = findFused(state, firstItem, secondItem)
                    .orElseThrow(() -> new IllegalStateException("Fusing did not produce a fused item"));
            if (found != targetSlot) {
                ItemStack fused = inventory.getItem(found);
                inventory.setItem(found, inventory.getItem(targetSlot));
                inventory.setItem(targetSlot, fused);
            }
            player(state).containerMenu.broadcastChanges();
        });
    }

    private static java.util.OptionalInt findFused(MinecraftServer state, Item firstItem, Item secondItem) {
        Inventory inventory = playerInventory(state);
        String firstId = BuiltInRegistries.ITEM.getKey(firstItem).toString();
        String secondId = BuiltInRegistries.ITEM.getKey(secondItem).toString();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(FuseItems.FUSED_ITEM)) {
                continue;
            }
            boolean matches = FusionData.read(stack, state.overworld().registryAccess())
                    .map(parts -> parts.firstId().equals(firstId) && parts.secondId().equals(secondId))
                    .orElse(false);
            if (matches) {
                return java.util.OptionalInt.of(slot);
            }
        }
        return java.util.OptionalInt.empty();
    }

    private static void openInventory(ClientGameTestContext context) {
        Player player = context.computeOnClient(minecraft -> minecraft.player);
        context.setScreen(() -> new InventoryScreen(player));
        context.waitForScreen(InventoryScreen.class);
        context.waitTicks(2);
    }

    private static void closeScreen(ClientGameTestContext context) {
        context.setScreen(() -> null);
        context.waitForScreen(null);
        context.waitTicks(2);
    }

    /** Moves the mouse over a slot so the item tooltip is rendered. */
    private static void hoverSlot(ClientGameTestContext context, int menuSlot) {
        double[] cursor = context.computeOnClient(minecraft -> {
            if (!(minecraft.gui.screen() instanceof InventoryScreen screen)) {
                throw new IllegalStateException("Expected the inventory screen to be open");
            }
            Slot slot = screen.getMenu().slots.get(menuSlot);
            int left = (screen.width - INVENTORY_IMAGE_WIDTH) / 2;
            int top = (screen.height - INVENTORY_IMAGE_HEIGHT) / 2;
            double scale = (double) minecraft.getWindow().getScreenWidth()
                    / minecraft.getWindow().getGuiScaledWidth();
            return new double[]{(left + slot.x + 8) * scale, (top + slot.y + 8) * scale};
        });
        // The first mouse move after the cursor was released can be swallowed, so move twice.
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(1);
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(3);
    }

    private static ServerPlayer player(MinecraftServer state) {
        return state.getPlayerList().getPlayers().get(0);
    }

    private static Inventory playerInventory(MinecraftServer state) {
        return player(state).getInventory();
    }

    private static ItemStack heldItem(MinecraftServer state) {
        return player(state).getMainHandItem();
    }

    private static ItemStack tableInput(MinecraftServer state, BlockPos tablePos) {
        ServerLevel level = state.overworld();
        return level.getBlockEntity(tablePos) instanceof FusionTableBlockEntity table
                ? table.getFirstInput()
                : ItemStack.EMPTY;
    }
}
