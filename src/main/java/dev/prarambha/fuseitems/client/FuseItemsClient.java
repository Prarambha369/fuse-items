package dev.prarambha.fuseitems.client;

import dev.prarambha.fuseitems.FuseItems;
import dev.prarambha.fuseitems.logic.FusionData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class FuseItemsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(context -> context.modifyItemModelAfterBake().register((model, modelContext) ->
                modelContext.itemId().equals(FuseItems.id("fused_item"))
                        ? new FusedItemModel(model)
                        : model));
    }

    private record FusedItemModel(ItemModel fallback) implements ItemModel {
        @Override
        public void update(ItemStackRenderState renderState, ItemStack stack, ItemModelResolver resolver,
                           ItemDisplayContext displayContext, ClientLevel level, ItemOwner owner, int seed) {
            if (level != null) {
                var parts = FusionData.read(stack, level.registryAccess());
                if (parts.isPresent()) {
                    resolver.appendItemLayers(renderState, parts.get().first(), displayContext, level, owner, seed);
                    resolver.appendItemLayers(renderState, parts.get().second(), displayContext, level, owner, seed + 1);
                    return;
                }
            }

            fallback.update(renderState, stack, resolver, displayContext, level, owner, seed);
        }
    }
}
