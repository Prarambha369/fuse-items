package dev.prarambha.fuseitems.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class FusionTableBlockEntity extends BlockEntity {
    private ItemStack firstInput = ItemStack.EMPTY;

    public FusionTableBlockEntity(BlockPos pos, BlockState state) {
        super(dev.prarambha.fuseitems.FuseItems.FUSION_TABLE_ENTITY, pos, state);
    }

    public ItemStack getFirstInput() {
        return firstInput;
    }

    public void setFirstInput(ItemStack input) {
        firstInput = input;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("firstInput", ItemStack.OPTIONAL_CODEC, firstInput);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        firstInput = input.read("firstInput", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }
}
