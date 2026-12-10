package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerBlock.Contents;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/** What a catalogue drawer holds: one stack, filed by the Registrar, kept until it is pulled out. */
public class CatalogueDrawerTile extends BlockEntity
{
    private ItemStack held = ItemStack.EMPTY;

    public CatalogueDrawerTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.CATALOGUE_DRAWER, pos, state);
    }

    public ItemStack held()
    {
        return held;
    }

    public boolean isFull()
    {
        return !held.isEmpty();
    }

    /** Files the stack away and lights the drawer's label, unless it already stands open. */
    public void file(ItemStack stack)
    {
        held = stack.copy();
        setChanged();
        setContents(getBlockState().getValue(CatalogueDrawerBlock.CONTENTS) == Contents.OPEN ? Contents.OPEN : Contents.FILLED);
    }

    /** Pulls out what it holds, leaving it empty, its label dark. */
    public ItemStack takeOut()
    {
        var taken = held;
        held = ItemStack.EMPTY;
        setChanged();
        if (getBlockState().getValue(CatalogueDrawerBlock.CONTENTS) == Contents.FILLED)
            setContents(Contents.EMPTY);
        return taken;
    }

    /** The Registrar has fallen: the drawer springs open, whatever it holds still in it to be taken. */
    public void springOpen()
    {
        setContents(Contents.OPEN);
    }

    private void setContents(Contents contents)
    {
        var state = getBlockState();
        if (level != null && state.getValue(CatalogueDrawerBlock.CONTENTS) != contents)
            level.setBlock(worldPosition, state.setValue(CatalogueDrawerBlock.CONTENTS, contents), Block.UPDATE_ALL);
    }

    /** Broken open, it drops what it holds before it. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (held.isEmpty() || level == null)
            return;
        var front = state.getValue(CatalogueDrawerBlock.FACING);
        var item = new ItemEntity(level, pos.getX() + 0.5 + front.getStepX() * 0.7, pos.getY() + 0.3, pos.getZ() + 0.5 + front.getStepZ() * 0.7, held.copy());
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        held = ItemStack.EMPTY;
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        held = input.read("held", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.store("held", ItemStack.OPTIONAL_CODEC, held);
    }
}
