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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Drives a creative singleplayer world through the real Fusion Table interaction and captures the
 * screenshots used by the README.
 *
 * <p>The interaction is performed through the vanilla client player controller
 * ({@code MultiPlayerGameMode}), which is what a right-click ends up calling after the mouse and
 * key bindings have been processed. That keeps the whole network and block behaviour path intact
 * while making the test independent of window focus and of the raw input layer.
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

            // TEMP: control shot with a plain vanilla bow at the same camera angle.
            giveHeldItem(context, server, Items.BOW);
            context.getInput().lookAt(tablePos);
            context.waitTicks(5);
            context.takeScreenshot(TestScreenshotOptions.of("control-vanilla-bow")
                    .disableCounterPrefix()
                    .withDestinationDir(Path.of("/tmp/opencode")));

            // Aim at the table so the shot shows both the fused item and where it came from.
            selectHotbarSlot(context, server, 0);
            context.getInput().lookAt(tablePos);
            context.waitTicks(5);
            capture(context, "fused-item-first-person");

            // The fused sword-bow keeps the bow as its active part, so holding the use button
            // draws it exactly like a vanilla bow.
            lookAt(context, 180.0F, -45.0F);
            startUsingHeldItem(context);
            context.waitTicks(14);
            capture(context, "fused-item-bow-drawing");
            stopUsingHeldItem(context);
            context.waitTicks(3);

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
            sneak(context, server, true);
            startUsingHeldItem(context);
            server.waitFor(state -> FusionData.read(heldItem(state), state.overworld().registryAccess())
                    .map(parts -> parts.first().is(Items.DIAMOND_AXE)
                            && parts.second().is(Items.DIAMOND_PICKAXE))
                    .orElse(false));
            sneak(context, server, false);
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

            // TEMP: control shot with a plain vanilla item in hand.
            closeScreen(context);
            selectHotbarSlot(context, server, 0);
            context.getInput().lookAt(tablePos);
            context.waitTicks(5);
            context.takeScreenshot(TestScreenshotOptions.of("debug-vanilla-sword")
                    .disableCounterPrefix()
                    .withDestinationDir(Path.of("/tmp/opencode")));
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

    private static void startUsingHeldItem(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
            // Keep the held item in its using pose even if the client side of the prediction did
            // not start the animation on its own.
            if (!minecraft.player.isUsingItem()) {
                minecraft.player.startUsingItem(InteractionHand.MAIN_HAND);
            }
        });
        context.waitTicks(2);
    }

    private static void stopUsingHeldItem(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.gameMode.releaseUsingItem(minecraft.player);
            minecraft.player.stopUsingItem();
        });
    }

    private static void sneak(ClientGameTestContext context, TestServerContext server, boolean sneaking) {
        context.runOnClient(minecraft -> minecraft.player.setShiftKeyDown(sneaking));
        server.runOnServer(state -> player(state).setShiftKeyDown(sneaking));
        context.waitTicks(2);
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
