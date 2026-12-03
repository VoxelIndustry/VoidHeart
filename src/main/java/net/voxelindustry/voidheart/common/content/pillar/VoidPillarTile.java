package net.voxelindustry.voidheart.common.content.pillar;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.Containers;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.inventorymover.SingleStackExtractable;
import net.voxelindustry.voidheart.common.content.inventorymover.SingleStackInsertable;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class VoidPillarTile extends TileBase implements SingleStackInsertable, SingleStackExtractable
{
    @Getter
    private ItemStack stack = ItemStack.EMPTY;

    /**
     * Whoever set the item lying here, by hand, through their Officiant or through an inserter they placed, whose research a forge fed by this pillar checks;
     * null when nobody is known to have.
     */
    @Getter
    private @Nullable UUID placer;

    private final List<BlockPos> altars = new ArrayList<>();

    /**
     * Shatter Forge using this pillar as its item source, its item is raised to the forge beam height.
     */
    private BlockPos sourceOfForge;

    public VoidPillarTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.VOID_PILLAR, pos, state);
    }

    @Override
    public void setLevel(Level world)
    {
        super.setLevel(world);

        // Called on world load
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);

        stack = tag.read("stack", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        placer = tag.read("placer", UUIDUtil.CODEC).orElse(null);

        altars.clear();
        int pillarCount = tag.getIntOr("pillarCount", 0);
        for (int index = 0; index < pillarCount; index++)
            altars.add(BlockPos.of(tag.getLongOr("pillar" + index, 0L)));

        sourceOfForge = tag.getBooleanOr("hasSourceOfForge", false) ? BlockPos.of(tag.getLongOr("sourceOfForge", 0L)) : null;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.store("stack", ItemStack.OPTIONAL_CODEC, stack);
        if (placer != null)
            tag.store("placer", UUIDUtil.CODEC, placer);

        tag.putInt("pillarCount", altars.size());
        for (int index = 0; index < altars.size(); index++)
            tag.putLong("pillar" + index, altars.get(index).asLong());

        tag.putBoolean("hasSourceOfForge", sourceOfForge != null);
        if (sourceOfForge != null)
            tag.putLong("sourceOfForge", sourceOfForge.asLong());

        super.saveAdditional(tag);
    }

    /**
     * @return the Shatter Forge this pillar feeds, or null
     */
    public BlockPos getSourceOfForge()
    {
        return sourceOfForge;
    }

    /**
     * Tells the forge this pillar feeds that a hand or an inserter took its item.
     */
    public void taken()
    {
        if (sourceOfForge != null && level != null && level.getBlockEntity(sourceOfForge) instanceof net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile forge)
            forge.sourceTaken();
    }

    @Override
    public void onExtracted()
    {
        taken();
    }

    public boolean isForgeSource()
    {
        return sourceOfForge != null;
    }

    public void setSourceOfForge(BlockPos forgePos)
    {
        if (forgePos.equals(sourceOfForge))
            return;
        sourceOfForge = forgePos;
        setChanged();
        sync();
    }

    /**
     * Only clears when the given forge is the one using this pillar.
     */
    public void clearSourceOfForge(BlockPos forgePos)
    {
        if (!forgePos.equals(sourceOfForge))
            return;
        sourceOfForge = null;
        setChanged();
        sync();
    }

    /** Sets an item no player is known to have set. */
    public void setStack(ItemStack stack)
    {
        setStack(stack, null);
    }

    @Override
    public void setStack(ItemStack stack, @Nullable UUID placer)
    {
        this.stack = stack;
        this.placer = stack.isEmpty() ? null : placer;

        setChanged();
        sync();

        if (level != null && !level.isClientSide())
            notifyLinkedTiles();
    }

    private void notifyLinkedTiles()
    {
        for (var altarPos : new ArrayList<>(altars))
        {
            if (level.getBlockEntity(altarPos) instanceof PillarLinkedTile linkedTile)
                linkedTile.onPillarStackChanged(this);
        }
    }

    public void addAltar(BlockPos pos)
    {
        if (!altars.contains(pos))
            altars.add(pos);

        setActive(true);
    }

    public void removeAltar(BlockPos pos)
    {
        altars.remove(pos);

        if (altars.isEmpty())
            setActive(false);
    }

    private void setActive(boolean active)
    {
        BlockState cachedState = getBlockState();

        if (cachedState.getBlock() != VoidHeartBlocks.VOID_PILLAR)
            return;

        if (cachedState.getValue(BlockStateProperties.LIT) != active)
            getLevel().setBlockAndUpdate(getBlockPos(), cachedState.setValue(BlockStateProperties.LIT, active));
    }

    public void removeItself()
    {
        for (var altarPos : new ArrayList<>(altars))
        {
            if (getLevel().getBlockEntity(altarPos) instanceof PillarLinkedTile linkedTile)
                linkedTile.removePillar(this);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        removeItself();
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, getStack());
        super.preRemoveSideEffects(pos, state);
    }
}
