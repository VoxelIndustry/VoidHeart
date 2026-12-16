package net.voxelindustry.voidheart.common.energy.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.energy.IVoidHolder;
import net.voxelindustry.voidheart.common.energy.creative.CreativeSources;
import net.voxelindustry.voidheart.common.energy.storage.CellSocketTile.Activity;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * Four rubrum cells set in a wall, each moving its energy like a cell socket's: out into the field covering it, or in
 * from that field while the wall is powered. Habits change them as in a socket, and Wrung cells drink harm nearby.
 */
public class SocketWallTile extends TileBase implements HarmDrinker, IVoidHolder
{
    private static final int SYNC_PERIOD   = 10;
    private static final int TARGET_RESCAN = 100;

    private final ItemStack[] cells      = new ItemStack[SocketWallGeometry.SLOTS];
    private final Activity[]  activities = new Activity[SocketWallGeometry.SLOTS];
    /** Harm each Wrung cell has banked and not yet taken in. */
    private final long[]      wrungBanks = new long[SocketWallGeometry.SLOTS];
    /** Whether a glebe grows near enough to feed a Verdant cell, looked for every {@link RubrumBalance#VERDANT_TICKS}. Not saved. */
    private boolean           glebeNear;
    /** Each cell's charge as last sent to clients: cells can charge and discharge at once and leave the total unchanged. */
    private final long[]      syncedCharges = new long[SocketWallGeometry.SLOTS];

    // Server only
    /** Whether the wall was powered at its last tick, read by the grid drawing on it between ticks. */
    private boolean      powered;
    private boolean      poweredKnown;
    /** What the grid drew from each cell since the wall last ticked. */
    private final long[] drained   = new long[SocketWallGeometry.SLOTS];
    /** What the grid drew from each cell in the tick of {@link #drawTick}, so no cell gives past its rate in a tick. */
    private final long[] drawnThisTick = new long[SocketWallGeometry.SLOTS];
    private long         drawTick  = Long.MIN_VALUE;

    // Client only
    private @Nullable Vec3 moteTarget;
    private long           targetScannedAt = Long.MIN_VALUE;
    private final long[]   nextMotes       = new long[SocketWallGeometry.SLOTS];

    public SocketWallTile(BlockPos pos, BlockState state)
    {
        super(RubrumContent.SOCKET_WALL_TILE, pos, state);
        Arrays.fill(cells, ItemStack.EMPTY);
        Arrays.fill(activities, Activity.IDLE);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SocketWallTile tile)
    {
        if (level.isClientSide())
            tile.clientTick();
        else
            tile.serverTick((ServerLevel) level);
    }

    private void serverTick(ServerLevel level)
    {
        powered = level.hasNeighborSignal(worldPosition);
        poweredKnown = true;
        var changedActivity = false;
        var wrung = false;
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), RubrumBalance.VERDANT_TICKS) == 0)
            glebeNear = java.util.Arrays.stream(cells).anyMatch(stack -> !stack.isEmpty() && CrystalBundles.habitOf(stack) == CrystalHabit.VERDANT)
                        && CellHabits.glebeNear(level, worldPosition);
        for (var slot = 0; slot < cells.length; slot++)
        {
            if (!cells[slot].isEmpty())
            {
                var charge = RubrumCellItem.charge(cells[slot]);
                var trickled = CellHabits.trickle(CrystalBundles.habitOf(cells[slot]), glebeNear, charge);
                if (trickled > 0)
                {
                    RubrumCellItem.setCharge(cells[slot], charge + trickled);
                    setChanged();
                }
            }
            if (isWrung(slot))
            {
                wrung = true;
                var charge = RubrumCellItem.charge(cells[slot]);
                var drunk = CellHabits.drink(wrungBanks[slot], charge);
                if (drunk > 0)
                {
                    wrungBanks[slot] -= drunk;
                    RubrumCellItem.setCharge(cells[slot], charge + drunk);
                    // The bank shrinks even when discharge leaves the charge where it was synced, so save it either way
                    setChanged();
                }
            }
            else
                wrungBanks[slot] = 0;

            var next = CellTransfer.step(level, worldPosition, cells[slot], powered, RubrumBalance.SOCKET_WALL_RATE);
            if (next == Activity.IDLE && drained[slot] > 0)
                next = Activity.DISCHARGING;
            drained[slot] = 0;
            changedActivity |= next != activities[slot];
            activities[slot] = next;
        }

        CellSocketTile.drinking(this, wrung);

        var changedCharge = false;
        for (var slot = 0; slot < cells.length; slot++)
            changedCharge |= RubrumCellItem.charge(cells[slot]) != syncedCharges[slot];
        if (changedCharge)
            setChanged();
        if (changedActivity || (changedCharge && level.getGameTime() % SYNC_PERIOD == 0))
        {
            noteSyncedCharges();
            sync();
        }
    }

    private void clientTick()
    {
        var time = level.getGameTime();
        for (var slot = 0; slot < cells.length; slot++)
        {
            var activity = activities[slot];
            if (activity == Activity.IDLE || time < nextMotes[slot])
                continue;
            if (targetScannedAt == Long.MIN_VALUE || time - targetScannedAt >= TARGET_RESCAN)
            {
                targetScannedAt = time;
                moteTarget = CellTransfer.moteTarget(level, worldPosition);
            }
            // A Searing cell letting go streams its motes out
            nextMotes[slot] = activity == Activity.BURSTING ? time + 1 : time + 5 + level.getRandom().nextInt(6);
            var cell = Vec3.atLowerCornerOf(worldPosition).add(SocketWallGeometry.cellCenter(facing(), slot));
            CellTransfer.mote(level, cell, moteTarget, activity);
        }
    }

    private boolean isWrung(int slot)
    {
        return !cells[slot].isEmpty() && CrystalBundles.habitOf(cells[slot]) == CrystalHabit.WRUNG;
    }

    @Override
    public boolean reaches(ServerLevel level, Vec3 at)
    {
        return HarmDrinker.reaches(isRemoved(), this.level, worldPosition, level, at);
    }

    /**
     * Each Wrung cell in the wall banks the harm on its own, as it would in a socket.
     */
    @Override
    public void drinkHarm(ServerLevel level, Vec3 from, float damage, float width)
    {
        for (var slot = 0; slot < cells.length; slot++)
        {
            if (!isWrung(slot))
                continue;
            var banked = CellHabits.bank(wrungBanks[slot], damage);
            if (banked == wrungBanks[slot])
                continue;
            wrungBanks[slot] = banked;
            setChanged();
            HarmDrinker.sendWisps(level, from, damage, width, Vec3.atLowerCornerOf(worldPosition).add(SocketWallGeometry.cellCenter(facing(), slot)));
        }
    }

    /**
     * Harm banked by the Wrung cell in a slot, not yet taken in.
     */
    public long wrungBank(int slot)
    {
        return wrungBanks[slot];
    }

    public Direction facing()
    {
        return getBlockState().getValue(SocketWallBlock.FACING);
    }

    public ItemStack getCell(int slot)
    {
        return cells[slot];
    }

    /**
     * @return the first slot holding no cell, or -1 when all four do
     */
    public int firstEmpty()
    {
        for (var slot = 0; slot < cells.length; slot++)
            if (cells[slot].isEmpty())
                return slot;
        return -1;
    }

    public int cellCount()
    {
        var count = 0;
        for (var cell : cells)
            if (!cell.isEmpty())
                count++;
        return count;
    }

    @Override
    public void discharge()
    {
        for (var slot = 0; slot < cells.length; slot++)
        {
            if (RubrumCellItem.charge(cells[slot]) <= 0)
                continue;
            var emptied = cells[slot].copy();
            RubrumCellItem.setCharge(emptied, 0);
            setCell(slot, emptied);
        }
    }

    public void setCell(int slot, ItemStack cell)
    {
        cells[slot] = cell.copy();
        activities[slot] = Activity.IDLE;
        wrungBanks[slot] = 0;
        drained[slot] = 0;
        drawnThisTick[slot] = 0;
        noteSyncedCharges();
        setChanged();
        sync();
    }

    //
    // Stored energy the grid draws on
    //

    /**
     * What each cell may still give the grid this tick.
     */
    private long[] room()
    {
        var room = new long[cells.length];
        // A creative well's field has the cells pushed into it each tick instead, so they never give twice
        if (!(level instanceof ServerLevel serverLevel) || CreativeSources.wells(serverLevel).covers(worldPosition))
            return room;
        if (!poweredKnown)
        {
            powered = serverLevel.hasNeighborSignal(worldPosition);
            poweredKnown = true;
        }
        var time = serverLevel.getGameTime();
        if (time != drawTick)
        {
            drawTick = time;
            Arrays.fill(drawnThisTick, 0);
        }
        for (var slot = 0; slot < cells.length; slot++)
        {
            if (cells[slot].isEmpty())
                continue;
            var rate = CellDischarge.rate(CrystalBundles.habitOf(cells[slot]), powered, RubrumCellItem.charge(cells[slot]), RubrumBalance.SOCKET_WALL_RATE);
            room[slot] = Math.max(0, Math.min(rate - drawnThisTick[slot], RubrumCellItem.charge(cells[slot])));
        }
        return room;
    }

    @Override
    public long stored()
    {
        var stored = 0L;
        var room = room();
        for (var slot = 0; slot < cells.length; slot++)
            if (room[slot] > 0)
                stored += RubrumCellItem.charge(cells[slot]);
        return stored;
    }

    @Override
    public long capacity()
    {
        return RubrumBalance.CELL_CAPACITY * cellCount();
    }

    /**
     * What the discharging cells give together in a tick. The ledger counts its own use against it, and each cell keeps its own rate too.
     */
    @Override
    public long maxRate()
    {
        var rate = 0L;
        if (!(level instanceof ServerLevel serverLevel) || CreativeSources.wells(serverLevel).covers(worldPosition))
            return 0;
        if (!poweredKnown)
        {
            powered = serverLevel.hasNeighborSignal(worldPosition);
            poweredKnown = true;
        }
        for (var cell : cells)
            if (!cell.isEmpty())
                rate += CellDischarge.rate(CrystalBundles.habitOf(cell), powered, RubrumCellItem.charge(cell), RubrumBalance.SOCKET_WALL_RATE);
        return rate;
    }

    /**
     * Charging stays each cell's own draw, as a machine's, so the grid never fills the wall as a holder.
     */
    @Override
    public long maxRateIn()
    {
        return 0;
    }

    @Override
    public long insert(long amount, boolean simulate)
    {
        return 0;
    }

    @Override
    public long extract(long amount, boolean simulate)
    {
        var taken = CellDischarge.split(room(), amount);
        var total = 0L;
        for (var slot = 0; slot < cells.length; slot++)
        {
            total += taken[slot];
            if (simulate || taken[slot] <= 0)
                continue;
            RubrumCellItem.setCharge(cells[slot], RubrumCellItem.charge(cells[slot]) - taken[slot]);
            drained[slot] += taken[slot];
            drawnThisTick[slot] += taken[slot];
        }
        return total;
    }

    public Activity activity(int slot)
    {
        return activities[slot];
    }

    public float fill(int slot)
    {
        return cells[slot].isEmpty() ? 0 : Mth.clamp(RubrumCellItem.fill(cells[slot]), 0, 1);
    }

    public long totalCharge()
    {
        var total = 0L;
        for (var cell : cells)
            total += RubrumCellItem.charge(cell);
        return total;
    }

    /**
     * A comparator reads how full the wall is out of four full cells, and at least 1 while any charge is held.
     */
    public int comparatorSignal()
    {
        var total = totalCharge();
        if (total <= 0)
            return 0;
        var capacity = RubrumBalance.CELL_CAPACITY * SocketWallGeometry.SLOTS;
        return 1 + (int) Math.floor(14D * Math.min(total, capacity) / capacity);
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        CellSocketTile.drinking(this, false);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null)
            for (var cell : cells)
                if (!cell.isEmpty())
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, cell);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        for (var slot = 0; slot < cells.length; slot++)
        {
            var cell = tag.read("cell" + slot, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            // Only cells belong here, whatever a stale save says
            cells[slot] = cell.is(RubrumContent.RUBRUM_CELL) ? cell : ItemStack.EMPTY;
            activities[slot] = Activity.values()[Mth.clamp(tag.getIntOr("activity" + slot, 0), 0, Activity.values().length - 1)];
            wrungBanks[slot] = Math.clamp(tag.getLongOr("wrungBank" + slot, 0L), 0, RubrumBalance.WRUNG_BANK);
        }
        noteSyncedCharges();
    }

    private void noteSyncedCharges()
    {
        for (var slot = 0; slot < cells.length; slot++)
            syncedCharges[slot] = RubrumCellItem.charge(cells[slot]);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        for (var slot = 0; slot < cells.length; slot++)
        {
            tag.store("cell" + slot, ItemStack.OPTIONAL_CODEC, cells[slot]);
            tag.putInt("activity" + slot, activities[slot].ordinal());
            tag.putLong("wrungBank" + slot, wrungBanks[slot]);
        }
        super.saveAdditional(tag);
    }
}
