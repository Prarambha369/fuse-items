package dev.prarambha.fuseitems.client;

import dev.prarambha.fuseitems.FuseItems;
import dev.prarambha.fuseitems.logic.FusionData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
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
                    ItemStack active = FusionData.activePart(parts.get());
                    ItemStack inactive = active == parts.get().first() ? parts.get().second() : parts.get().first();
                    // The inactive part is drawn first so the active part stays on top. That way
                    // swapping the active part visibly changes the held model and the inventory
                    // icon instead of leaving the same sprite on top forever.
                    appendPart(renderState, stack, inactive, resolver, displayContext, level, owner, seed);
                    appendPart(renderState, stack, active, resolver, displayContext, level, owner, seed + 1);
                    return;
                }
            }

            fallback.update(renderState, stack, resolver, displayContext, level, owner, seed);
        }

        /**
         * Appends the baked model of one fused part.
         *
         * <p>While the owner is using this exact stack, the part is resolved through the fused
         * stack with the part's model swapped in, because the {@code minecraft:using_item}
         * model property compares the stack by identity. Resolving a detached copy of the part
         * would therefore never produce animations such as drawing a fused bow correctly.
         */
        private static void appendPart(ItemStackRenderState renderState, ItemStack fused, ItemStack part,
                                       ItemModelResolver resolver, ItemDisplayContext displayContext,
                                       ClientLevel level, ItemOwner owner, int seed) {
            Identifier model = part.get(DataComponents.ITEM_MODEL);
            if (model == null) {
                model = BuiltInRegistries.ITEM.getKey(part.getItem());
            }
            if (model == null) {
                return;
            }
            LivingEntity user = owner == null ? null : owner.asLivingEntity();
            if (user != null && user.isUsingItem() && user.getUseItem() == fused) {
                Identifier previous = fused.get(DataComponents.ITEM_MODEL);
                fused.set(DataComponents.ITEM_MODEL, model);
                try {
                    resolver.appendItemLayers(renderState, fused, displayContext, level, owner, seed);
                } finally {
                    fused.set(DataComponents.ITEM_MODEL, previous);
                }
                return;
            }
            if (part.get(DataComponents.ITEM_MODEL) == null) {
                // Restored stacks from old worlds may not carry a model component, so borrow the
                // item default instead of rendering nothing.
                part.set(DataComponents.ITEM_MODEL, model);
            }
            resolver.appendItemLayers(renderState, part, displayContext, level, owner, seed);
        }
    }
}
