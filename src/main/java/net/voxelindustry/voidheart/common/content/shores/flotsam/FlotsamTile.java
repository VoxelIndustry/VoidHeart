package net.voxelindustry.voidheart.common.content.shores.flotsam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a bundle of flotsam holds: a hopper's worth, rolled from its world's table the first time anything reaches in, a player or a Gleaner. It keeps the
 * tide time the next tide covers it, and crumbles then, its things lost with it, whether it was loaded all the while or comes back into the world later; and
 * it crumbles whenever the tide is over it, so a clock shifted for review takes it too.
 */
public class FlotsamTile extends RandomizableContainerBlockEntity
{
    public static final int  SIZE  = 5;
    /** How often it looks at the tide. */
    private static final int LOOKS = 20;

    private NonNullList<ItemStack> items   = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private long                   takenAt = Long.MAX_VALUE;

    public FlotsamTile(BlockPos pos, BlockState state)
    {
        super(ShoresContent.FLOTSAM_TILE, pos, state);
    }

    /** Fills it from its world's table, to be taken back at a tide time, as the tide leaves it. */
    public void wash(ResourceKey<LootTable> table, long seed, long takenAt)
    {
        setLootTable(table, seed);
        this.takenAt = takenAt;
        setChanged();
    }

    /** Whether nothing has reached in yet, so it is still worth racing for. */
    public boolean sealed()
    {
        return getLootTable() != null;
    }

    public long takenAt()
    {
        return takenAt;
    }

    void serverTick(ServerLevel level)
    {
        if ((level.getGameTime() + getBlockPos().hashCode()) % LOOKS != 0)
            return;
        FlotsamTides.lies(level, getBlockPos(), this);
        double tide = level.getGameTime() + ShoresClocks.get(level.getServer()).tideShift();
        if (tide >= takenAt || ShoresTide.covers(tide, -getBlockPos().getZ()))
            crumble(level);
    }

    /** Taken back by the tide: it crumbles with whatever is still in it. */
    public void crumble(ServerLevel level)
    {
        empty();
        level.playSound(null, getBlockPos(), SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.8F, 0.6F);
        level.destroyBlock(getBlockPos(), false);
    }

    /** Torn open by a Gleaner, which takes all it held. */
    public List<ItemStack> glean(ServerLevel level)
    {
        unpackLootTable(null);
        var taken = new ArrayList<ItemStack>();
        for (var stack : items)
        {
            if (!stack.isEmpty())
                taken.add(stack.copy());
        }
        empty();
        level.destroyBlock(getBlockPos(), false);
        return taken;
    }

    private void empty()
    {
        setLootTable(null);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        setChanged();
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        if (level instanceof ServerLevel server)
            FlotsamTides.gone(server, getBlockPos());
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (!trySaveLootTable(output))
            ContainerHelper.saveAllItems(output, items);
        output.putLong("taken_at", takenAt);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(input))
            ContainerHelper.loadAllItems(input, items);
        takenAt = input.getLongOr("taken_at", Long.MAX_VALUE);
    }

    @Override
    public int getContainerSize()
    {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems()
    {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items)
    {
        this.items = items;
    }

    @Override
    protected Component getDefaultName()
    {
        var state = getBlockState();
        var shape = state.hasProperty(FlotsamBlock.SHAPE) ? state.getValue(FlotsamBlock.SHAPE) : FlotsamBlock.Shape.CRATE;
        return Component.translatable("container." + MODID + ".flotsam_" + shape.getSerializedName());
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory)
    {
        return new HopperMenu(containerId, inventory, this);
    }

    @Override
    public void startOpen(ContainerUser user)
    {
        if (!remove && !user.getLivingEntity().isSpectator() && level != null)
            level.playSound(null, getBlockPos(), SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.6F, 0.65F);
    }
}
