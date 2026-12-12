package dev.prarambha.fuseitems.client;

import dev.prarambha.fuseitems.logic.FusionData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.file.Path;

public final class FusedItemClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext ignored = context.worldBuilder().create()) {
            context.waitFor(minecraft -> minecraft.player != null && minecraft.level != null);
            context.runOnClient(minecraft -> {
                ItemStack fused = FusionData.create(new ItemStack(Items.WOODEN_SWORD),
                        new ItemStack(Items.BOW), minecraft.level.registryAccess());
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.player.setItemInHand(InteractionHand.MAIN_HAND, fused);
            });
            context.waitTicks(2);

            Path screenshotDirectory = Path.of(
                    System.getProperty("user.dir"), "branding", "screenshots").toAbsolutePath();
            java.nio.file.Files.createDirectories(screenshotDirectory);
            context.takeScreenshot(TestScreenshotOptions.of("fused-item-in-hand")
                    .disableCounterPrefix().withDestinationDir(screenshotDirectory));

            context.getInput().pressKey(minecraft -> minecraft.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            context.takeScreenshot(TestScreenshotOptions.of("fused-item-in-inventory")
                    .disableCounterPrefix().withDestinationDir(screenshotDirectory));
            context.getInput().pressKey(minecraft -> minecraft.keyInventory);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not create branding/screenshots", exception);
        }
    }
}
