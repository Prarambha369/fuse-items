package dev.prarambha.fuseitems.logic;

import dev.prarambha.fuseitems.FuseItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FusionData {
    public record Parts(ItemStack first, ItemStack second, String firstName, String secondName,
                        String firstId, String secondId) {
    }

    private FusionData() {
    }

    public static ItemStack create(ItemStack first, ItemStack second, HolderLookup.Provider registries) {
        if (!isValidPart(first) || !isValidPart(second)) {
            throw new IllegalArgumentException("Fusion parts must be non-empty supported items");
        }
        ItemStack fused = new ItemStack(FuseItems.FUSED_ITEM);
        ItemStack activePart = activePart(first, second);
        fused.applyComponents(activePart.getComponents());
        // Copying the active part's components also copies its item model, which would make the
        // fused stack render as that one part. The fused model is what draws both parts.
        fused.set(DataComponents.ITEM_MODEL, FuseItems.id("fused_item"));

        CompoundTag tag = new CompoundTag();
        tag.put("first", encodeStack(first, registries));
        tag.put("second", encodeStack(second, registries));
        tag.putString("firstName", first.getHoverName().getString());
        tag.putString("secondName", second.getHoverName().getString());
        tag.putString("firstId", BuiltInRegistries.ITEM.getKey(first.getItem()).toString());
        tag.putString("secondId", BuiltInRegistries.ITEM.getKey(second.getItem()).toString());
        tag.putString("useAnimation", activePart.getUseAnimation().name());
        fused.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        FusionMath.Stats combinedStats = FusionMath.combine(
                stats(first), stats(second), FusionConfig.damageCap);
        int initialDamage = (int) Math.min(combinedStats.durability() - 1L,
                (long) first.getDamageValue() + second.getDamageValue());
        applyCombinedComponents(fused, first, second, initialDamage, combinedStats);
        fused.setCount(1);
        return fused;
    }

    public static Optional<Parts> read(ItemStack fused, HolderLookup.Provider registries) {
        if (!fused.is(FuseItems.FUSED_ITEM)) {
            return Optional.empty();
        }
        CustomData customData = fused.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return Optional.empty();
        }

        CompoundTag tag = customData.copyTag();
        Optional<ItemStack> first = decodeStack(tag.getCompound("first").orElse(new CompoundTag()), registries);
        Optional<ItemStack> second = decodeStack(tag.getCompound("second").orElse(new CompoundTag()), registries);
        if (first.isEmpty() || second.isEmpty()
                || !isValidPart(first.get()) || !isValidPart(second.get())) {
            return Optional.empty();
        }
        // Loading a crossbow or emptying a bundle changes the fused stack, not the stored part.
        ItemStack activePart = activePart(first.get(), second.get());
        copyIfPresent(DataComponents.CHARGED_PROJECTILES, fused, activePart);
        copyIfPresent(DataComponents.BUNDLE_CONTENTS, fused, activePart);
        return Optional.of(new Parts(first.get(), second.get(),
                tag.getStringOr("firstName", "Item"), tag.getStringOr("secondName", "Item"),
                tag.getStringOr("firstId", ""), tag.getStringOr("secondId", "")));
    }

    private static <T> void copyIfPresent(DataComponentType<T> type, ItemStack from, ItemStack to) {
        if (from.has(type) && to.has(type)) {
            to.set(type, from.get(type));
        }
    }

    public static boolean isValidPart(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(FuseItems.FUSED_ITEM)
                && !stack.is(ItemTags.SHULKER_BOXES)
                && !stack.is(Items.BOOK)
                && !stack.is(Items.WRITABLE_BOOK)
                && !stack.is(Items.WRITTEN_BOOK)
                && !stack.is(Items.ENCHANTED_BOOK)
                && !stack.is(Items.KNOWLEDGE_BOOK);
    }

    public static void swap(ItemStack fused, HolderLookup.Provider registries) {
        Optional<Parts> current = read(fused, registries);
        if (current.isEmpty()) {
            return;
        }
        int damage = fused.getDamageValue();
        CompoundTag tag = fused.get(DataComponents.CUSTOM_DATA).copyTag();
        String firstName = tag.getStringOr("firstName", "Item");
        String firstId = tag.getStringOr("firstId", "");
        ItemStack first = current.get().second();
        ItemStack second = current.get().first();
        tag.put("first", encodeStack(first, registries));
        tag.put("second", encodeStack(second, registries));
        tag.putString("firstName", tag.getStringOr("secondName", "Item"));
        tag.putString("secondName", firstName);
        tag.putString("firstId", tag.getStringOr("secondId", ""));
        tag.putString("secondId", firstId);
        ItemStack activePart = activePart(first, second);
        tag.putString("useAnimation", activePart.getUseAnimation().name());
        fused.applyComponents(activePart.getComponents());
        fused.set(DataComponents.ITEM_MODEL, FuseItems.id("fused_item"));
        fused.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        applyCombinedComponents(fused, first, second, damage,
                FusionMath.combine(stats(first), stats(second), FusionConfig.damageCap));
    }

    public static ItemStack activePart(Parts parts) {
        return activePart(parts.first(), parts.second());
    }

    private static ItemStack activePart(ItemStack first, ItemStack second) {
        FusionMath.UseAction firstAction = toUseAction(first.getUseAnimation());
        FusionMath.UseAction secondAction = toUseAction(second.getUseAnimation());
        return FusionMath.useAction(firstAction, secondAction).second() ? second : first;
    }

    public static ItemUseAnimation useAnimation(ItemStack fused) {
        return Optional.ofNullable(fused.get(DataComponents.CUSTOM_DATA))
                .map(CustomData::copyTag)
                .map(tag -> tag.getStringOr("useAnimation", ItemUseAnimation.NONE.name()))
                .map(FusionData::parseAnimation)
                .orElse(ItemUseAnimation.NONE);
    }

    private static CompoundTag encodeStack(ItemStack stack, HolderLookup.Provider registries) {
        Tag encoded = ItemStack.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), stack)
                .result().orElseThrow(() -> new IllegalStateException("Could not encode fused item part"));
        if (!(encoded instanceof CompoundTag compound)) {
            throw new IllegalStateException("Fused item part did not encode as a compound");
        }
        return compound;
    }

    private static Optional<ItemStack> decodeStack(CompoundTag tag, HolderLookup.Provider registries) {
        return ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, registries), tag).result();
    }

    private static ItemUseAnimation parseAnimation(String value) {
        try {
            return ItemUseAnimation.valueOf(value);
        } catch (IllegalArgumentException exception) {
            return ItemUseAnimation.NONE;
        }
    }

    private static FusionMath.Stats stats(ItemStack stack) {
        double attackDamage = 0;
        ItemAttributeModifiers modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers != null) {
            for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
                if (entry.attribute().equals(Attributes.ATTACK_DAMAGE)) {
                    attackDamage += entry.modifier().amount();
                }
            }
        }
        Tool tool = stack.get(DataComponents.TOOL);
        return new FusionMath.Stats(attackDamage,
                tool == null ? 0 : tool.defaultMiningSpeed(),
                stack.getMaxDamage());
    }

    private static FusionMath.UseAction toUseAction(ItemUseAnimation animation) {
        return switch (animation) {
            case NONE -> FusionMath.UseAction.NONE;
            case EAT -> FusionMath.UseAction.EAT;
            case DRINK -> FusionMath.UseAction.DRINK;
            case BLOCK -> FusionMath.UseAction.BLOCK;
            case BOW -> FusionMath.UseAction.BOW;
            case CROSSBOW -> FusionMath.UseAction.CROSSBOW;
            case TRIDENT, SPEAR -> FusionMath.UseAction.SPEAR;
            case SPYGLASS -> FusionMath.UseAction.SPYGLASS;
            case TOOT_HORN -> FusionMath.UseAction.TOOT_HORN;
            case BRUSH -> FusionMath.UseAction.BRUSH;
            case BUNDLE -> FusionMath.UseAction.BUNDLE;
        };
    }

    private static void combineAttributes(ItemStack fused, ItemStack first, ItemStack second,
                                          FusionMath.Stats stats) {
        ItemAttributeModifiers firstModifiers = first.get(DataComponents.ATTRIBUTE_MODIFIERS);
        ItemAttributeModifiers secondModifiers = second.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (firstModifiers == null) {
            firstModifiers = ItemAttributeModifiers.EMPTY;
        }
        if (secondModifiers == null) {
            secondModifiers = ItemAttributeModifiers.EMPTY;
        }

        ItemAttributeModifiers.Builder merged = ItemAttributeModifiers.builder();
        Map<EquipmentSlotGroup, Double> attackDamage = new EnumMap<>(EquipmentSlotGroup.class);
        Map<EquipmentSlotGroup, Double> attackSpeed = new EnumMap<>(EquipmentSlotGroup.class);
        int index = 0;
        for (ItemAttributeModifiers modifiers : List.of(firstModifiers, secondModifiers)) {
            for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
                if (entry.attribute().equals(Attributes.ATTACK_DAMAGE)) {
                    attackDamage.merge(entry.slot(), entry.modifier().amount(), Double::sum);
                } else if (entry.attribute().equals(Attributes.ATTACK_SPEED)) {
                    // Summing two tool penalties (pickaxe -2.8, axe -3) drops attack speed to 0, so
                    // the item never recharges an attack. Keep the faster part's speed instead.
                    attackSpeed.merge(entry.slot(), entry.modifier().amount(), Math::max);
                } else {
                    AttributeModifier modifier = entry.modifier();
                    Identifier id = FuseItems.id("part" + index++ + "_modifier");
                    merged.add(entry.attribute(),
                            new AttributeModifier(id, modifier.amount(), modifier.operation()),
                            entry.slot(), entry.display());
                }
            }
        }
        double totalAttackDamage = attackDamage.values().stream().mapToDouble(Double::doubleValue).sum();
        double damageScale = totalAttackDamage > 0 ? stats.attackDamage() / totalAttackDamage : 0;
        attackDamage.forEach((slot, amount) -> merged.add(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(FuseItems.id("attack_damage_" + slot.getSerializedName()),
                        amount * damageScale, AttributeModifier.Operation.ADD_VALUE), slot));
        attackSpeed.forEach((slot, amount) -> merged.add(Attributes.ATTACK_SPEED,
                new AttributeModifier(FuseItems.id("attack_speed_" + slot.getSerializedName()),
                        amount, AttributeModifier.Operation.ADD_VALUE), slot));
        fused.set(DataComponents.ATTRIBUTE_MODIFIERS, merged.build());
    }

    private static void combineTools(ItemStack fused, ItemStack first, ItemStack second,
                                     FusionMath.Stats stats) {
        Tool firstTool = first.get(DataComponents.TOOL);
        Tool secondTool = second.get(DataComponents.TOOL);
        if (firstTool == null && secondTool == null) {
            return;
        }
        List<Tool.Rule> rules = new ArrayList<>();
        if (firstTool != null) {
            rules.addAll(firstTool.rules());
        }
        if (secondTool != null) {
            rules.addAll(secondTool.rules());
        }
        float speed = (float) stats.miningSpeed();
        int damage = Math.max(firstTool == null ? 0 : firstTool.damagePerBlock(),
                secondTool == null ? 0 : secondTool.damagePerBlock());
        boolean creative = (firstTool != null && firstTool.canDestroyBlocksInCreative())
                || (secondTool != null && secondTool.canDestroyBlocksInCreative());
        fused.set(DataComponents.TOOL, new Tool(rules, speed, damage, creative));
    }

    private static void combineEnchantments(ItemStack fused, ItemStack first, ItemStack second,
                                             net.minecraft.core.component.DataComponentType<ItemEnchantments> type) {
        ItemEnchantments firstEnchantments = first.get(type);
        ItemEnchantments secondEnchantments = second.get(type);
        if ((firstEnchantments == null || firstEnchantments.isEmpty())
                && (secondEnchantments == null || secondEnchantments.isEmpty())) {
            return;
        }
        ItemEnchantments.Mutable merged = new ItemEnchantments.Mutable(
                firstEnchantments == null ? ItemEnchantments.EMPTY : firstEnchantments);
        if (secondEnchantments != null) {
            for (var enchantment : secondEnchantments.keySet()) {
                merged.set(enchantment, Math.min(5,
                        merged.getLevel(enchantment) + secondEnchantments.getLevel(enchantment)));
            }
        }
        fused.set(type, merged.toImmutable());
    }

    private static void applyCombinedComponents(ItemStack fused, ItemStack first, ItemStack second, int damage,
                                                FusionMath.Stats stats) {
        fused.set(DataComponents.MAX_STACK_SIZE, 1);
        combineAttributes(fused, first, second, stats);
        combineTools(fused, first, second, stats);
        combineEnchantments(fused, first, second, DataComponents.ENCHANTMENTS);
        combineEnchantments(fused, first, second, DataComponents.STORED_ENCHANTMENTS);

        Equippable firstEquippable = first.get(DataComponents.EQUIPPABLE);
        Equippable secondEquippable = second.get(DataComponents.EQUIPPABLE);
        if (firstEquippable != null) {
            fused.set(DataComponents.EQUIPPABLE, firstEquippable);
        } else if (secondEquippable != null) {
            fused.set(DataComponents.EQUIPPABLE, secondEquippable);
        }

        int maxDamage = stats.durability();
        if (maxDamage > 0) {
            fused.set(DataComponents.MAX_DAMAGE, maxDamage);
            fused.set(DataComponents.DAMAGE, Math.min(damage, maxDamage - 1));
        }
    }
}
