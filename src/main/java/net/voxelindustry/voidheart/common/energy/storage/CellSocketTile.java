package net.voxelindustry.voidheart.common.energy.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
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
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.creative.CreativeSources;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Holds a rubrum cell and moves its energy: out into the field covering it, or in from that field while powered. The cell's habit changes how, as
 * {@link CellHabits} says, and a Wrung cell drinks the harm done to living things around it.
 */
public class CellSocketTile extends TileBase implements HarmDrinker, IVoidHolder
{
    public enum Activity
    {
        IDLE,
        DISCHARGING,
        CHARGING,
        // A Searing cell letting go of its whole charge at once
        BURSTING
    }

    /** Sockets and walls holding a Wrung cell on the server, which harm nearby is offered to. */
    private static final Set<HarmDrinker> DRINKERS = Collections.newSetFromMap(new WeakHashMap<>());

    private static final int    SYNC_PERIOD     = 10;
    private static final int    TARGET_RESCAN   = 100;

    private ItemStack cell = ItemStack.EMPTY;
    private Activity  activity = Activity.IDLE;
    private long      syncedCharge;
    private long      wrungBank;
    /** Whether a glebe grows near enough to feed a Verdant cell, looked for every {@link RubrumBalance#VERDANT_TICKS}. Not saved. */
    private boolean   glebeNear;

    // Server only
    /** Whether the socket was powered at its last tick, read by the grid drawing on it between ticks. */
    private boolean powered;
    private boolean poweredKnown;
    /** What the grid drew from the cell since the socket last ticked. */
    private long    drained;

    // Client only
    private @Nullable Vec3 moteTarget;
    private long           targetScannedAt = Long.MIN_VALUE;
    private long           nextMote;

    public CellSocketTile(BlockPos pos, BlockState state)
    {
        super(RubrumContent.CELL_SOCKET_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CellSocketTile tile)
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
        var next = Activity.IDLE;
        var habit = CrystalBundles.habitOf(cell);
        var wrung = !cell.isEmpty() && habit == CrystalHabit.WRUNG;
        drinking(this, wrung);
        if (!wrung)
            wrungBank = 0;

        if (habit != CrystalHabit.VERDANT || cell.isEmpty())
            glebeNear = false;
        else if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), RubrumBalance.VERDANT_TICKS) == 0)
            glebeNear = CellHabits.glebeNear(level, worldPosition);

        if (!cell.isEmpty())
        {
            var charge = RubrumCellItem.charge(cell);
            var trickled = CellHabits.trickle(habit, glebeNear, charge);
            if (trickled > 0)
            {
                charge += trickled;
                RubrumCellItem.setCharge(cell, charge);
                setChanged();
            }
            var drunk = CellHabits.drink(wrungBank, charge);
            if (drunk > 0)
            {
                wrungBank -= drunk;
                charge += drunk;
                RubrumCellItem.setCharge(cell, charge);
                setChanged();
            }
            switch (CellHabits.way(habit, powered, charge))
            {
                case CHARGE ->
                {
                    var room = RubrumBalance.CELL_CAPACITY - charge;
                    var drawn = VoidEnergy.draw(level, worldPosition, Math.min(RubrumBalance.CELL_SOCKET_RATE, room));
                    if (drawn > 0)
                    {
                        RubrumCellItem.setCharge(cell, charge + drawn);
                        next = Activity.CHARGING;
                    }
                }
                case DISCHARGE ->
                {
                    // Otherwise the grid draws on it as stored energy, behind every source
                    if (habit == CrystalHabit.SEARING || CreativeSources.wells(level).covers(worldPosition))
                    {
                        var offered = VoidEnergy.offer(level, worldPosition, Math.min(CellHabits.dischargeRate(habit), charge));
                        if (offered > 0)
                        {
                            RubrumCellItem.setCharge(cell, charge - offered);
                            next = habit == CrystalHabit.SEARING ? Activity.BURSTING : Activity.DISCHARGING;
                        }
                    }
                    else if (drained > 0)
                        next = Activity.DISCHARGING;
                }
                case IDLE ->
                {
                }
            }
        }

        drained = 0;

        var charge = RubrumCellItem.charge(cell);
        if (charge != syncedCharge)
            setChanged();
        if (next != activity || (charge != syncedCharge && level.getGameTime() % SYNC_PERIOD == 0))
        {
            activity = next;
            syncedCharge = charge;
            sync();
        }
    }

    /** Health a creature had before the hit being taken, so a killing blow is counted no deeper than it could go. */
    private static final java.util.Map<LivingEntity, Float> HEALTH_BEFORE = new WeakHashMap<>();
    /** Creatures whose killing blow was counted this tick, so a totem that saves them doesn't count the same hit again. */
    private static final java.util.Map<LivingEntity, Long>  KILL_COUNTED  = new WeakHashMap<>();

    /**
     * Before a hit lands: notes the health it may take, while any Wrung cell is there to drink it.
     */
    public static boolean beforeHarm(LivingEntity entity)
    {
        if (!DRINKERS.isEmpty())
            HEALTH_BEFORE.put(entity, entity.getHealth());
        return true;
    }

    /**
     * A hit the creature survived. One whose killing blow was already counted, as when a totem saves it, isn't counted again.
     */
    public static void afterHarm(LivingEntity entity, float damage)
    {
        HEALTH_BEFORE.remove(entity);
        var counted = KILL_COUNTED.remove(entity);
        if (counted != null && counted == entity.level().getGameTime())
            return;
        onHarm(entity, damage);
    }

    /**
     * A hit that would kill: counted up to the health the creature had, since AFTER_DAMAGE never hears of it.
     *
     * @return always true, never keeping anything alive
     */
    public static boolean killingBlow(LivingEntity entity, float damage)
    {
        var before = HEALTH_BEFORE.remove(entity);
        if (DRINKERS.isEmpty())
            return true;
        KILL_COUNTED.put(entity, entity.level().getGameTime());
        onHarm(entity, Math.min(damage, before != null ? before : entity.getMaxHealth()));
        return true;
    }

    /**
     * Offers harm done to a living thing to the Wrung cells around it. Each banks it and shows crimson wisps rising from the hurt into the cell.
     */
    public static void onHarm(LivingEntity entity, float damage)
    {
        if (!(damage > 0) || DRINKERS.isEmpty() || !(entity.level() instanceof ServerLevel level))
            return;
        var at = entity.position().add(0, entity.getBbHeight() * 0.6, 0);
        for (var drinker : List.copyOf(DRINKERS))
            if (drinker.reaches(level, at))
                drinker.drinkHarm(level, at, damage, entity.getBbWidth());
    }

    /**
     * Adds or removes a holder of Wrung cells from those harm is offered to.
     */
    public static void drinking(HarmDrinker drinker, boolean drinks)
    {
        if (drinks)
            DRINKERS.add(drinker);
        else
            DRINKERS.remove(drinker);
    }

    @Override
    public boolean reaches(ServerLevel level, Vec3 at)
    {
        return HarmDrinker.reaches(isRemoved(), this.level, worldPosition, level, at);
    }

    @Override
    public void drinkHarm(ServerLevel level, Vec3 from, float damage, float width)
    {
        var banked = CellHabits.bank(wrungBank, damage);
        if (banked == wrungBank)
            return;
        wrungBank = banked;
        setChanged();
        HarmDrinker.sendWisps(level, from, damage, width, Vec3.atBottomCenterOf(worldPosition).add(0, CellSocketGeometry.CELL_TOP, 0));
    }

    /**
     * Harm banked by a Wrung cell, not yet taken in.
     */
    public long wrungBank()
    {
        return wrungBank;
    }

    private void clientTick()
    {
        if (activity == Activity.IDLE)
            return;

        var time = level.getGameTime();
        if (targetScannedAt == Long.MIN_VALUE || time - targetScannedAt >= TARGET_RESCAN)
        {
            targetScannedAt = time;
            moteTarget = CellTransfer.moteTarget(level, worldPosition);
        }
        if (time < nextMote)
            return;

        var random = level.getRandom();
        // A Searing cell letting go streams its motes out
        nextMote = activity == Activity.BURSTING ? time + 1 : time + 5 + random.nextInt(6);
        var cellTop = Vec3.atBottomCenterOf(worldPosition).add(0, CellSocketGeometry.CELL_TOP, 0);
        var target = moteTarget != null ? moteTarget : cellTop.add(0, 3, 0);
        boolean out = activity == Activity.DISCHARGING || activity == Activity.BURSTING;
        var start = out ? cellTop : target;
        var end = out ? target : cellTop;
        level.addParticle(RubrumContent.RUBRUM_MOTE, start.x, start.y, start.z, end.x, end.y, end.z);
    }

    public ItemStack getCell()
    {
        return cell;
    }

    //
    // Stored energy the grid draws on
    //

    private long dischargeRate()
    {
        // A creative well's field has the cell pushed into it each tick instead, so it never gives twice
        if (cell.isEmpty() || !(level instanceof ServerLevel serverLevel) || CreativeSources.wells(serverLevel).covers(worldPosition))
            return 0;
        if (!poweredKnown)
        {
            powered = serverLevel.hasNeighborSignal(worldPosition);
            poweredKnown = true;
        }
        return CellDischarge.rate(CrystalBundles.habitOf(cell), powered, RubrumCellItem.charge(cell), RubrumBalance.CELL_SOCKET_RATE);
    }

    @Override
    public long stored()
    {
        return dischargeRate() > 0 ? RubrumCellItem.charge(cell) : 0;
    }

    @Override
    public long capacity()
    {
        return cell.isEmpty() ? 0 : RubrumBalance.CELL_CAPACITY;
    }

    @Override
    public long maxRate()
    {
        return dischargeRate();
    }

    /**
     * Charging stays the socket's own draw, as a machine's, so the grid never fills it as a holder.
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
        var taken = Math.max(0, Math.min(amount, dischargeRate()));
        if (!simulate && taken > 0)
        {
            RubrumCellItem.setCharge(cell, RubrumCellItem.charge(cell) - taken);
            drained += taken;
        }
        return taken;
    }

    @Override
    public void discharge()
    {
        if (RubrumCellItem.charge(cell) <= 0)
            return;
        var emptied = cell.copy();
        RubrumCellItem.setCharge(emptied, 0);
        setCell(emptied);
    }

    public void setCell(ItemStack cell)
    {
        this.cell = cell.copy();
        wrungBank = 0;
        drained = 0;
        syncedCharge = RubrumCellItem.charge(this.cell);
        activity = Activity.IDLE;
        setChanged();
        sync();
    }

    public Activity activity()
    {
        return activity;
    }

    public float fill()
    {
        return cell.isEmpty() ? 0 : Mth.clamp(RubrumCellItem.fill(cell), 0, 1);
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        DRINKERS.remove(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !cell.isEmpty())
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, cell);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        cell = tag.read("cell", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        activity = Activity.values()[Mth.clamp(tag.getIntOr("activity", 0), 0, Activity.values().length - 1)];
        syncedCharge = RubrumCellItem.charge(cell);
        wrungBank = Math.clamp(tag.getLongOr("wrungBank", 0L), 0, RubrumBalance.WRUNG_BANK);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.store("cell", ItemStack.OPTIONAL_CODEC, cell);
        tag.putLong("wrungBank", wrungBank);
        tag.putInt("activity", activity.ordinal());
        super.saveAdditional(tag);
    }
}
