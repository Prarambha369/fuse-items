package dev.prarambha.fuseitems;

import dev.prarambha.fuseitems.block.FusionTableBlock;
import dev.prarambha.fuseitems.block.FusionTableBlockEntity;
import dev.prarambha.fuseitems.item.FusedItem;
import dev.prarambha.fuseitems.logic.FusionConfig;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.core.Registry;

import java.util.Set;

public final class FuseItems implements ModInitializer {
    public static final String MOD_ID = "fuseitems";

    public static final Block FUSION_TABLE = Registry.register(
            BuiltInRegistries.BLOCK,
            id("fusion_table"),
            new FusionTableBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id("fusion_table")))
                    .mapColor(MapColor.WOOD)
                    .strength(3.5F)));
    public static final Item FUSION_TABLE_ITEM = Registry.register(
            BuiltInRegistries.ITEM,
            id("fusion_table"),
            new BlockItem(FUSION_TABLE, new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id("fusion_table")))));
    public static final Item FUSED_ITEM = Registry.register(
            BuiltInRegistries.ITEM,
            id("fused_item"),
            new FusedItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id("fused_item")))
                    .stacksTo(1)));
    public static final BlockEntityType<FusionTableBlockEntity> FUSION_TABLE_ENTITY =
            Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("fusion_table"),
                    new BlockEntityType<>(FusionTableBlockEntity::new, Set.of(FUSION_TABLE)));

    @Override
    public void onInitialize() {
        FusionConfig.load();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
