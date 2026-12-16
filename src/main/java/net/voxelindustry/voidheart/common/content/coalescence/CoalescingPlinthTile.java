package net.voxelindustry.voidheart.common.content.coalescence;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import org.jspecify.annotations.Nullable;

import java.util.stream.IntStream;

/**
 * Keeps a Boundless Vessel standing on itself for a pearl to press onto: it raises an empty one whenever its top is clear, and takes a full one down as
 * soon as it is bound, then raises the next. Hoppers and pipes bring it empty vessels from any side and take only coalesced essence out.
 * <p>
 * Slot 0 holds the empty vessels, and each fill has a slot of its own after it. With the slot for a fill full, a vessel bound with it stays up, and the
 * pearl over it waits, keeping what it pressed.
 */
public class CoalescingPlinthTile extends TileBase implements WorldlyContainer
{
    /** Vessels each slot holds. */
    public static final int HELD = 8;

    /** Ticks between looks at the block on top. */
    private static final int LOOK_TICKS = 5;

    /** Ticks an empty vessel takes to rise out of the plinth before it stands on top. */
    public static final int RISE_TICKS = 12;

    private static final VesselFill[] FILLS = java.util.Arrays.stream(VesselFill.values()).filter(fill -> fill != VesselFill.EMPTY).toArray(VesselFill[]::new);
    private static final int[]        SLOTS = IntStream.rangeClosed(0, FILLS.length).toArray();

    private final ItemStack[] slots = new ItemStack[FILLS.length + 1];

    /** Ticks left of a vessel rising, taken from slot 0 already, or 0 while none is. Synced for the rise. */
    private int  riseLeft;
    /** Client only: the client tick it saw the rise start, since its clock can trail the server's. */
    private long riseSeenAt = Long.MIN_VALUE;

    public CoalescingPlinthTile(BlockPos pos, BlockState state)
    {
        super(CoalescenceContent.COALESCING_PLINTH_TILE, pos, state);
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoalescingPlinthTile plinth)
    {
        if (plinth.riseLeft > 0)
        {
            if (--plinth.riseLeft == 0)
                plinth.finishRise((ServerLevel) level);
            return;
        }
        if ((level.getGameTime() + pos.asLong()) % LOOK_TICKS == 0)
            plinth.tend((ServerLevel) level);
    }

    /**
     * Stands the risen vessel on top, or takes it back if something took the top meanwhile, dropping it when there is no room.
     */
    private void finishRise(ServerLevel level)
    {
        var top = worldPosition.above();
        if (level.getBlockState(top).isAir() && level.setBlockAndUpdate(top, CoalescenceContent.BOUNDLESS_VESSEL.defaultBlockState()))
            level.playSound(null, top, SoundEvents.LODESTONE_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
        else if (slots[0].getCount() < HELD)
            slots[0] = slots[0].isEmpty() ? new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL) : slots[0].copyWithCount(slots[0].getCount() + 1);
        else
            Containers.dropItemStack(level, top.getX() + 0.5, top.getY() + 0.2, top.getZ() + 0.5, new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL));
        setChanged();
        sync();
    }

    /**
     * Takes a full vessel down if there is room for it, then raises an empty one onto a clear top.
     */
    void tend(ServerLevel level)
    {
        var top = worldPosition.above();
        var above = level.getBlockState(top);
        if (above.getBlock() instanceof BoundlessVesselBlock)
        {
            var fill = above.getValue(BoundlessVesselBlock.FILL);
            int slot = slotOf(fill);
            if (slot <= 0 || slots[slot].getCount() >= HELD)
                return;
            level.removeBlock(top, false);
            if (slots[slot].isEmpty())
                slots[slot] = new ItemStack(CoalescenceContent.coalesced(fill));
            else
                slots[slot].grow(1);
            setChanged();
            level.playSound(null, top, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.5F, 1.4F);
            above = level.getBlockState(top);
        }
        if (above.isAir() && !slots[0].isEmpty())
        {
            // It rises out of the plinth first, and only stands on top once risen
            slots[0].shrink(1);
            if (slots[0].isEmpty())
                slots[0] = ItemStack.EMPTY;
            riseLeft = RISE_TICKS;
            setChanged();
            sync();
            level.playSound(null, top, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.35F, 0.7F);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, top.getX() + 0.5, top.getY() + 0.05, top.getZ() + 0.5, 8, 0.15, 0.02, 0.15, 0.02);
        }
    }

    /** Whether a vessel is rising out of it now. */
    public boolean isRising()
    {
        return riseLeft > 0;
    }

    /** Client only: how far the vessel has risen, from 0 inside the plinth to 1 standing on top, or a negative number while none rises. */
    public float riseShare(float partialTicks)
    {
        if (riseLeft <= 0 || level == null || riseSeenAt == Long.MIN_VALUE)
            return -1;
        return Math.clamp((level.getGameTime() - riseSeenAt + partialTicks) / RISE_TICKS, 0F, 1F);
    }

    /** The slot a fill is kept in, 0 for empty vessels, or -1 for none. */
    public static int slotOf(VesselFill fill)
    {
        if (fill == VesselFill.EMPTY)
            return 0;
        for (int i = 0; i < FILLS.length; i++)
            if (FILLS[i] == fill)
                return i + 1;
        return -1;
    }

    /** The slot an item goes in: empty vessels in 0, each coalesced essence in its fill's, or -1 for anything else. */
    private static int slotOf(ItemStack stack)
    {
        if (stack.is(CoalescenceContent.BOUNDLESS_VESSEL.asItem()))
            return 0;
        if (stack.getItem() instanceof CoalescedEssenceItem coalesced)
            return slotOf(coalesced.fill());
        return -1;
    }

    /**
     * Puts empty vessels from a hand in, as many as fit.
     *
     * @return how many went in
     */
    public int insertVessels(ItemStack stack)
    {
        if (slotOf(stack) != 0)
            return 0;
        int moved = Math.min(HELD - slots[0].getCount(), stack.getCount());
        if (moved <= 0)
            return 0;
        if (slots[0].isEmpty())
            slots[0] = stack.copyWithCount(moved);
        else
            slots[0].grow(moved);
        stack.shrink(moved);
        setChanged();
        return moved;
    }

    /** Hands over every coalesced essence it holds, emptying their slots. */
    public java.util.List<ItemStack> takeCoalesced()
    {
        var taken = new java.util.ArrayList<ItemStack>();
        for (int i = 1; i < slots.length; i++)
        {
            if (!slots[i].isEmpty())
                taken.add(slots[i]);
            slots[i] = ItemStack.EMPTY;
        }
        if (!taken.isEmpty())
            setChanged();
        return taken;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !level.isClientSide())
        {
            Containers.dropContents(level, pos, this);
            if (riseLeft > 0)
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL));
            riseLeft = 0;
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public int[] getSlotsForFace(Direction side)
    {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        return slot == 0 && slotOf(stack) == 0;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side)
    {
        return canPlaceItem(slot, stack);
    }

    /** Only coalesced essence comes out; the empty vessels stay to be raised. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side)
    {
        return slot > 0;
    }

    @Override
    public int getContainerSize()
    {
        return slots.length;
    }

    @Override
    public int getMaxStackSize()
    {
        return HELD;
    }

    @Override
    public boolean isEmpty()
    {
        for (var stack : slots)
            if (!stack.isEmpty())
                return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot)
    {
        return slot >= 0 && slot < slots.length ? slots[slot] : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount)
    {
        if (slot < 0 || slot >= slots.length || slots[slot].isEmpty() || amount <= 0)
            return ItemStack.EMPTY;
        var taken = slots[slot].split(amount);
        if (slots[slot].isEmpty())
            slots[slot] = ItemStack.EMPTY;
        setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        if (slot < 0 || slot >= slots.length)
            return ItemStack.EMPTY;
        var taken = slots[slot];
        slots[slot] = ItemStack.EMPTY;
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        if (slot < 0 || slot >= slots.length)
            return;
        slots[slot] = stack.isEmpty() ? ItemStack.EMPTY : stack;
        if (slots[slot].getCount() > HELD)
            slots[slot].setCount(HELD);
        setChanged();
    }

    @Override
    public boolean stillValid(Player player)
    {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent()
    {
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
        setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
        // Kept by fill name, so a fill added later never shifts what a slot holds; a stack that isn't what its key names is left out
        for (int i = 0; i < slots.length; i++)
        {
            int slot = i;
            slots[i] = tag.read(keyOf(i), ItemStack.CODEC).filter(stack -> slotOf(stack) == slot).orElse(ItemStack.EMPTY);
            if (slots[i].getCount() > HELD)
                slots[i].setCount(HELD);
        }
        boolean was = riseLeft > 0;
        riseLeft = Math.clamp(tag.getIntOr("riseLeft", 0), 0, RISE_TICKS);
        // The client times the rise from when it sees it start
        if (level != null && level.isClientSide() && riseLeft > 0 && !was)
            riseSeenAt = level.getGameTime() - (RISE_TICKS - riseLeft);
    }

    private static String keyOf(int slot)
    {
        return slot == 0 ? "empty" : FILLS[slot - 1].getSerializedName();
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        for (int i = 0; i < slots.length; i++)
            if (!slots[i].isEmpty())
                tag.store(keyOf(i), ItemStack.CODEC, slots[i]);
        if (riseLeft > 0)
            tag.putInt("riseLeft", riseLeft);
    }
}
