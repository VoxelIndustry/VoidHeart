package net.voxelindustry.voidheart.common.energy.distil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBalance;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.machine.PowerMeter;
import net.voxelindustry.voidheart.common.ley.Ley;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * The machine of a Distilling Pit, set in its curb. It reads the shaft below every {@link DistillBalance#SCAN_TICKS}, draws void energy for every
 * band from the field round it, and holds each band's essence: what it takes in and what it made, waiting to go down to the band below or out
 * through the band's taps. It burns catalysts from its one slot, fed by hand or hopper.
 */
public class PitHeadTile extends TileBase implements WorldlyContainer, net.voxelindustry.voidheart.common.energy.PulseStruck
{
    private static final int[] SLOTS = {0};

    /** A working pit simmers about once in this many ticks, at random. */
    private static final int     SIMMER_TICKS  = 60;
    /** The simmer's pitch at Steady, lowered at each faster pace by {@link #SIMMER_PITCH_STEP}, and its volume, raised by {@link #SIMMER_LOUDER}. */
    private static final float   SIMMER_PITCH  = 1F;
    private static final float   SIMMER_PITCH_STEP = 0.1F;
    private static final float   SIMMER_VOLUME = 0.7F;
    private static final float   SIMMER_LOUDER = 0.15F;

    /**
     * Why a band isn't distilling, for Jade.
     */
    public enum BandState
    {
        RUNNING,
        BROKEN,
        NO_COILS,
        UNSTUDIED,
        /** The Contravoid band with no ley node within reach of the Head. */
        NO_NODE,
        /** The Contravoid band beside a node not tainted enough. */
        CLEAN_NODE,
        DRY,
        FULL,
        STARVED
    }

    @Nullable
    private UUID owner;
    @Nullable
    private UUID widenedTo;
    private DistillPace pace = DistillPace.STEADY;

    private ItemStack slot = ItemStack.EMPTY;
    @Nullable
    private DistillCatalyst catalyst;
    private int catalystTicks;

    private final int[]    inputs   = new int[DistillBalance.MAX_BANDS];
    private final int[]    outputs  = new int[DistillBalance.MAX_BANDS];
    private final double[] progress = new double[DistillBalance.MAX_BANDS];

    // Server only, read again every scan
    private PitLayout.@Nullable Pit pit;
    private long lastScan = -DistillBalance.SCAN_TICKS;
    private final BandState[] states  = new BandState[DistillBalance.MAX_BANDS];
    /** Whether its placer has studied each band's rung, read again every scan rather than every tick. */
    private final boolean[]   studied = new boolean[DistillBalance.MAX_BANDS];
    private final PowerMeter  meter  = new PowerMeter();
    /** The ley node within reach of the Head, found at each scan, and its taint, read once a second. */
    @Nullable
    private Long   node;
    private float  nodeTaint;
    /** Taint the Contravoid band made since it was last pushed into its node, once a second. */
    private double pendingTaint;
    /** What each band asked and the pit drew last tick, for Jade. */
    private final long[] lastAsks = new long[DistillBalance.MAX_BANDS];
    private long         lastDrawn;
    /** When each band last drew, so a band whose draw falters a tick keeps its haze. */
    private final long[] lastDrew = new long[DistillBalance.MAX_BANDS];

    // Synced to clients for the haze: which bands work, as bits from the shallowest, and where the shaft's centre lies from the Head
    private int working;
    private int centreDx;
    private int centreDz;

    /** Client only: how thick each band's haze is drawn, gathering and thinning, and when the renderer last moved it. */
    public final float[] hazeShown = new float[DistillBalance.MAX_BANDS];
    public double        hazeSeenAt = -1;

    /** Whether the Contravoid band drew this tick, so its haze sickens. */
    private boolean hazeWorking;

    /** Pit Heads loaded on the server, which glebe cells lining a shaft look for. */
    private static final java.util.Set<PitHeadTile> LOADED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public PitHeadTile(BlockPos pos, BlockState state)
    {
        super(DistilContent.PIT_HEAD_TILE, pos, state);
        Arrays.fill(states, BandState.BROKEN);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, PitHeadTile head)
    {
        if (level instanceof ServerLevel serverLevel)
            head.serverTick(serverLevel);
    }

    private void serverTick(ServerLevel level)
    {
        LOADED.add(this);
        if (level.getGameTime() - lastScan >= DistillBalance.SCAN_TICKS)
            scan(level);
        if (pit == null)
        {
            if (working != 0)
            {
                working = 0;
                sync();
            }
            Arrays.fill(lastAsks, 0);
            lastDrawn = 0;
            meter.record(0, 0);
            return;
        }

        var depth = pit.depth();
        var bands = new DistillStep.Band[depth];
        var active = new boolean[depth];
        var anyActive = false;
        for (int i = 0; i < depth; i++)
        {
            var band = pit.bands().get(i);
            var taint = band.rung().tainting() ? contravoidFactor(level) : 1;
            states[i] = stateOf(i, band, taint);
            active[i] = states[i] == BandState.RUNNING;
            anyActive |= active[i];
            bands[i] = new DistillStep.Band(band.rung(), band.coils(), pace, DistillCatalyst.costFactorOf(catalyst), taint);
        }

        if (catalyst == null && anyActive && startCatalyst())
            for (int i = 0; i < depth; i++)
                bands[i] = new DistillStep.Band(bands[i].rung(), bands[i].coils(), pace, DistillCatalyst.costFactorOf(catalyst), bands[i].taintFactor());

        var asks = new long[depth];
        var total = 0L;
        for (int i = 0; i < depth; i++)
        {
            if (!active[i])
                continue;
            asks[i] = DistillStep.ask(bands[i], inputs[i], DistillBalance.BAND_TANK - outputs[i], progress[i]);
            // Asking nothing with units it could make means its progress already pays for them, as when a catalyst lowers the price: it still runs
            if (bands[i].possible(inputs[i], DistillBalance.BAND_TANK - outputs[i]) <= 0)
                states[i] = outputs[i] >= DistillBalance.BAND_TANK ? BandState.FULL : BandState.DRY;
            total += asks[i];
        }

        var drawn = total > 0 ? VoidEnergy.draw(level, worldPosition, total) : 0;
        System.arraycopy(asks, 0, lastAsks, 0, depth);
        Arrays.fill(lastAsks, depth, lastAsks.length, 0);
        lastDrawn = drawn;
        var shares = DistillStep.share(asks, drawn);
        for (int i = 0; i < depth; i++)
        {
            if (!active[i])
                continue;
            if (asks[i] > 0 && shares[i] <= 0)
                states[i] = BandState.STARVED;
            var step = DistillStep.run(bands[i], inputs[i], DistillBalance.BAND_TANK - outputs[i], progress[i], shares[i]);
            if (bands[i].rung().input() > 0)
                inputs[i] -= step.inputTaken();
            outputs[i] += step.made();
            progress[i] = step.progress();
            if (bands[i].rung().tainting() && step.made() > 0)
                pendingTaint += step.made() * DistillTaint.perUnit(pace);
        }
        passDown(depth, active);
        updateWorking(level, depth, active, shares);
        hazeWorking = depth > DistillRung.CONTRAVOID.band() && active[DistillRung.CONTRAVOID.band()] && shares[DistillRung.CONTRAVOID.band()] > 0;

        if (level.getGameTime() % 20 == 0)
            feedNode(level);
        if (drawn > 0 && level.getRandom().nextInt(SIMMER_TICKS) == 0)
            simmer(level, active);
        if (hazeWorking && level.getGameTime() % VoidFissureBalance.SICKNESS_INTERVAL == 0)
            sicken(level);

        // A catalyst only wears while the pit draws
        if (drawn > 0 && catalyst != null && --catalystTicks <= 0)
        {
            catalyst = null;
            catalystTicks = 0;
            sync();
        }

        meter.record(total, drawn);
        if (level.getGameTime() % 20 == 0)
            setChanged();
    }

    /**
     * Sends what each band made, this tick's included, down to the band below while that band runs and has room, before any tap can take it; the taps
     * take only what is left.
     */
    private void passDown(int depth, boolean[] active)
    {
        for (int i = 0; i + 1 < depth; i++)
        {
            if (!active[i + 1])
                continue;
            var moved = Math.min(outputs[i], DistillBalance.BAND_TANK - inputs[i + 1]);
            if (moved > 0)
            {
                outputs[i] -= moved;
                inputs[i + 1] += moved;
            }
        }
    }

    /**
     * Marks the bands that drew within {@link DistillBalance#HAZE_HOLD_TICKS}, and tells clients when that or the shaft's place changes.
     */
    private void updateWorking(ServerLevel level, int depth, boolean[] active, long[] shares)
    {
        var now = level.getGameTime();
        var mask = 0;
        for (int i = 0; i < depth; i++)
        {
            if (active[i] && shares[i] > 0)
                lastDrew[i] = now;
            if (lastDrew[i] > 0 && now - lastDrew[i] < DistillBalance.HAZE_HOLD_TICKS)
                mask |= 1 << i;
        }
        if (mask != working || pit.centreDx() != centreDx || pit.centreDz() != centreDz)
        {
            working = mask;
            centreDx = pit.centreDx();
            centreDz = pit.centreDz();
            sync();
        }
    }

    private BandState stateOf(int index, PitLayout.Band band, double taint)
    {
        if (!band.whole())
            return BandState.BROKEN;
        if (band.coils() <= 0)
            return BandState.NO_COILS;
        if (!studied[index])
            return BandState.UNSTUDIED;
        if (band.rung().tainting() && node == null)
            return BandState.NO_NODE;
        if (band.rung().tainting() && taint <= 0)
            return BandState.CLEAN_NODE;
        return BandState.RUNNING;
    }

    /**
     * How fast the Contravoid band may run, from the taint of the node within reach of the Head: cold below tainted, full at festering.
     */
    private double contravoidFactor(ServerLevel level)
    {
        return node == null ? 0 : DistillTaint.factor(nodeTaint);
    }

    /**
     * The ley node within {@link FoundationBalance#NODE_REACH} of the Head, as stones and spikes find theirs. Ley only runs in the overworld.
     */
    private static @Nullable Long findNode(ServerLevel level, BlockPos pos)
    {
        return LeyTopology.get(level)
                .flatMap(topology -> topology.lattice().nearestNode(pos.getX(), pos.getZ()))
                .filter(found -> found.distanceSq(pos.getX(), pos.getZ()) <= (double) FoundationBalance.NODE_REACH * FoundationBalance.NODE_REACH)
                .map(found -> found.id())
                .orElse(null);
    }

    /**
     * A low simmer rising out of the shaft from the deepest working band, deeper and louder the faster its pace.
     */
    private void simmer(ServerLevel level, boolean[] active)
    {
        if (pit == null)
            return;
        var deepest = -1;
        for (int i = 0; i < active.length; i++)
            if (active[i])
                deepest = i;
        if (deepest < 0)
            return;
        var y = worldPosition.getY() + PitLayout.topLayer(deepest);
        level.playSound(null, worldPosition.getX() + pit.centreDx() + 0.5, y, worldPosition.getZ() + pit.centreDz() + 0.5,
                net.voxelindustry.voidheart.common.setup.VoidHeartSounds.DISTILLING_PIT_SIMMER, net.minecraft.sounds.SoundSource.BLOCKS,
                SIMMER_VOLUME + SIMMER_LOUDER * pace.ordinal(), SIMMER_PITCH - SIMMER_PITCH_STEP * pace.ordinal() + (level.getRandom().nextFloat() - 0.5F) * 0.1F);
    }

    /**
     * Pushes what the Contravoid band fouled since the last second into its node, then reads the node's taint again.
     */
    private void feedNode(ServerLevel level)
    {
        if (node == null)
        {
            pendingTaint = 0;
            return;
        }
        if (pendingTaint > 0)
            Ley.addTaint(level, node, (float) pendingTaint, owner);
        pendingTaint = 0;
        nodeTaint = Ley.taint(level, node);
    }

    /**
     * Every living thing in the shaft at the Contravoid band's depth falls sick while the band works, save what resists void sickness; it lapses soon
     * after it climbs out.
     */
    private void sicken(ServerLevel level)
    {
        if (pit == null)
            return;
        var top = PitLayout.topLayer(DistillRung.CONTRAVOID.band());
        var radius = DistillBalance.SHAFT_RADIUS;
        var centre = worldPosition.offset(pit.centreDx(), 0, pit.centreDz());
        var haze = new AABB(centre.getX() - radius, centre.getY() + top - DistillBalance.BAND_HEIGHT + 1, centre.getZ() - radius,
                centre.getX() + radius + 1, centre.getY() + top + 1, centre.getZ() + radius + 1);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, haze,
                living -> living.isAlive() && !living.isSpectator() && !living.getType().builtInRegistryHolder().is(VoidHeartTags.RESISTS_VOID_SICKNESS)))
            living.addEffect(new MobEffectInstance(VoidHeartEffects.VOID_SICKNESS, DistillBalance.HAZE_SICKNESS_TICKS, 0, true, true));
    }

    /**
     * Sets the working catalyst outright with its full time, or none, leaving the slot be. For review.
     */
    public void setCatalyst(@Nullable DistillCatalyst kind)
    {
        setCatalyst(kind, kind == null ? 0 : kind.ticks());
    }

    /**
     * Sets the working catalyst outright with this many drawing ticks left, at most its full time, or none. For review.
     */
    public void setCatalyst(@Nullable DistillCatalyst kind, int ticks)
    {
        catalyst = kind;
        catalystTicks = kind == null ? 0 : Math.clamp(ticks, 1, kind.ticks());
        setChanged();
        sync();
    }

    /**
     * Fills every band that takes in the rung above with as much as it holds, so each runs at once without the bands above. For review.
     *
     * @return how many bands it filled
     */
    public int fill()
    {
        if (pit == null)
            return 0;
        var filled = 0;
        for (int i = 0; i < pit.depth(); i++)
            if (pit.bands().get(i).rung().input() > 0)
            {
                inputs[i] = DistillBalance.BAND_TANK;
                filled++;
            }
        setChanged();
        return filled;
    }

    /**
     * Sets the pace outright, for review.
     */
    public void setPace(DistillPace pace)
    {
        this.pace = pace;
        setChanged();
        sync();
    }

    /**
     * Sets the taint of the ley node within reach of the Head and reads it at once, for review.
     *
     * @return false when no node is within reach
     */
    public boolean setNodeTaint(ServerLevel level, float taint)
    {
        node = findNode(level, worldPosition);
        if (node == null)
            return false;
        net.voxelindustry.voidheart.common.ley.taint.LeyTaint.set(level, node, taint);
        nodeTaint = Ley.taint(level, node);
        return true;
    }

    private boolean startCatalyst()
    {
        var kind = DistilKinds.catalyst(slot);
        if (kind == null)
            return false;
        var remainder = slot.getItem().getCraftingRemainder();
        if (remainder != null)
            dropRemainder(remainder.create());
        slot.shrink(1);
        if (slot.isEmpty())
            slot = ItemStack.EMPTY;
        catalyst = kind;
        catalystTicks = kind.ticks();
        setChanged();
        sync();
        return true;
    }

    /**
     * Drops what a burned catalyst leaves, black blood's bottle, out of the Head: from its top, or when something stands on it, such as the hopper
     * feeding it, which would take the bottle back in, from the first open side away from the shaft.
     */
    private void dropRemainder(ItemStack remainder)
    {
        if (level == null || remainder.isEmpty())
            return;
        var faces = new ArrayList<Direction>();
        faces.add(Direction.UP);
        var inward = pit == null ? null : Direction.getApproximateNearest(pit.centreDx(), 0, pit.centreDz());
        if (inward != null)
            faces.add(inward.getOpposite());
        for (var side : Direction.Plane.HORIZONTAL)
            if (side != inward && !faces.contains(side))
                faces.add(side);
        var face = faces.stream()
                .filter(candidate -> level.getBlockState(worldPosition.relative(candidate)).getCollisionShape(level, worldPosition.relative(candidate)).isEmpty())
                .findFirst().orElse(Direction.UP);
        Block.popResourceFromFace(level, worldPosition, face, remainder);
    }

    /**
     * Reads the curb and the shaft under it, and tells every tap which band it serves.
     */
    public void scan(ServerLevel level)
    {
        lastScan = level.getGameTime();
        node = findNode(level, worldPosition);
        nodeTaint = node == null ? 0 : Ley.taint(level, node);
        var cells = new HashMap<BlockPos, PitLayout.Cell>();
        pit = PitLayout.scan((dx, dy, dz) -> cells.computeIfAbsent(worldPosition.offset(dx, dy, dz), pos -> cell(level, pos))).orElse(null);
        if (pit == null)
        {
            Arrays.fill(states, BandState.BROKEN);
            return;
        }
        for (int i = 0; i < pit.depth(); i++)
            studied[i] = owner != null && Knowledge.hasCompleted(level.getServer(), owner, DistilKinds.research(pit.bands().get(i).rung()));
        for (var band : pit.bands())
            for (var tap : band.taps())
                if (level.getBlockEntity(worldPosition.offset(tap.dx(), tap.dy(), tap.dz())) instanceof PitTapTile tapTile)
                    tapTile.attach(worldPosition);
    }

    /**
     * Sorts a block for {@link PitLayout}: anything nothing collides with, a ladder or a vine leaves the shaft open; a full block walls it.
     */
    private static PitLayout.Cell cell(ServerLevel level, BlockPos pos)
    {
        if (!level.isLoaded(pos))
            return PitLayout.Cell.OTHER;
        var state = level.getBlockState(pos);
        var block = state.getBlock();
        if (block == DistilContent.PIT_HEAD)
            return PitLayout.Cell.HEAD;
        if (block == DistilContent.PIT_CURB)
            return PitLayout.Cell.CURB;
        if (block == DistilContent.CONDENSING_COIL)
            return PitLayout.Cell.COIL;
        if (block == DistilContent.PIT_TAP)
            return PitLayout.Cell.TAP;
        if (!state.getFluidState().isEmpty())
            return PitLayout.Cell.OTHER;
        if (state.isAir() || state.is(BlockTags.CLIMBABLE) || state.getCollisionShape(level, pos).isEmpty())
            return PitLayout.Cell.OPEN;
        return state.isCollisionShapeFullBlock(level, pos) ? PitLayout.Cell.SOLID : PitLayout.Cell.OTHER;
    }

    /**
     * Pours essence a glebe cell standing in a band's shaft makes into that band's input, when it is what the band distils from. The essence is a
     * glebe's, so the pit saves the climb through the bands above but never makes the band's own.
     *
     * @return how much the band took
     */
    public static int lineWith(ServerLevel level, BlockPos cell, net.voxelindustry.voidheart.common.content.essence.EssenceType essence, int amount)
    {
        return lineWith(level, cell, essence, amount, false);
    }

    /** As {@link #lineWith}, only telling how much the band would take when simulating, adding nothing. */
    public static int lineWith(ServerLevel level, BlockPos cell, net.voxelindustry.voidheart.common.content.essence.EssenceType essence, int amount,
                               boolean simulate)
    {
        int reach = DistillBalance.RING_RADIUS + DistillBalance.MAX_BANDS * DistillBalance.BAND_HEIGHT + 1;
        for (var head : LOADED)
        {
            if (head.isRemoved() || head.level != level || head.pit == null || Math.abs(head.worldPosition.getY() - cell.getY()) > reach
                || Math.abs(head.worldPosition.getX() - cell.getX()) > reach || Math.abs(head.worldPosition.getZ() - cell.getZ()) > reach)
                continue;
            int band = PitLayout.bandAt(head.pit, cell.getX() - head.worldPosition.getX(), cell.getY() - head.worldPosition.getY(),
                    cell.getZ() - head.worldPosition.getZ());
            if (band < 0 || !head.pit.bands().get(band).whole())
                continue;
            var above = head.rung(band).above();
            if (above != null && DistilKinds.essence(above) == essence)
                return simulate ? Math.clamp(amount, 0, DistillBalance.BAND_TANK - head.inputs[band]) : head.addInput(band, amount);
        }
        return 0;
    }

    /**
     * @return the band a tap at this position serves, or -1 when it stands in none of this pit's walls
     */
    public int bandOfTap(BlockPos tap)
    {
        if (pit == null)
            return -1;
        for (int i = 0; i < pit.depth(); i++)
            for (var offset : pit.bands().get(i).taps())
                if (worldPosition.offset(offset.dx(), offset.dy(), offset.dz()).equals(tap))
                    return i;
        return -1;
    }

    // Band essence, through the taps

    public DistillRung rung(int band)
    {
        return DistillRung.values()[band];
    }

    public int input(int band)
    {
        return inputs[band];
    }

    public int output(int band)
    {
        return outputs[band];
    }

    public int addInput(int band, int amount)
    {
        var added = Math.clamp(amount, 0, DistillBalance.BAND_TANK - inputs[band]);
        inputs[band] += added;
        if (added > 0)
            setChanged();
        return added;
    }

    public int takeOutput(int band, int amount)
    {
        var taken = Math.clamp(amount, 0, outputs[band]);
        outputs[band] -= taken;
        if (taken > 0)
            setChanged();
        return taken;
    }

    /**
     * Puts back what was just taken and went nowhere, past the tank if need be, so none is lost.
     */
    public void restoreOutput(int band, int amount)
    {
        outputs[band] += Math.max(0, amount);
        setChanged();
    }

    // Controls

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        setChanged();
    }

    /**
     * Steps the pace up, wrapping round, for whoever the pit serves.
     *
     * @return the new pace, or null when the player may not set it
     */
    public @Nullable DistillPace stepPace(ServerPlayer player)
    {
        if (!Widening.reaches(player.level().getServer(), player.getUUID(), owner, widenedTo))
            return null;
        pace = pace.cycle(1);
        setChanged();
        sync();
        return pace;
    }

    public void toggleWidening(ServerPlayer player)
    {
        var outcome = Widening.toggle(player, owner, widenedTo);
        if (!outcome.changed())
            return;
        widenedTo = outcome.widenedTo();
        CovenantLook.show(level, worldPosition, widenedTo != null, false);
        setChanged();
        sync();
    }

    // Read by Jade

    public @Nullable UUID owner()
    {
        return owner;
    }

    public DistillPace pace()
    {
        return pace;
    }

    public @Nullable DistillCatalyst catalyst()
    {
        return catalyst;
    }

    /**
     * @return what is left of the working catalyst, 0 to 1
     */
    public float catalystLeft()
    {
        return catalyst == null ? 0 : catalystTicks / (float) catalyst.ticks();
    }

    public ItemStack slot()
    {
        return slot;
    }

    public int depth()
    {
        return pit == null ? 0 : pit.depth();
    }

    public boolean formed()
    {
        return pit != null;
    }

    public List<PitLayout.Band> bands()
    {
        return pit == null ? List.of() : pit.bands();
    }

    public BandState state(int band)
    {
        return states[band];
    }

    public long ask(int band)
    {
        return band >= 0 && band < lastAsks.length ? lastAsks[band] : 0;
    }

    public long drawn()
    {
        return lastDrawn;
    }

    /**
     * @return the Contravoid band's node taint, or -1 with no node in reach
     */
    public float nodeTaint()
    {
        return node == null ? -1 : nodeTaint;
    }

    /**
     * @return whether a band works, as last synced, for the haze
     */
    public boolean working(int band)
    {
        return (working >> band & 1) != 0;
    }

    public int centreDx()
    {
        return centreDx;
    }

    public int centreDz()
    {
        return centreDz;
    }

    public MachinePower power()
    {
        return meter.state();
    }

    // The catalyst slot

    @Override
    public int getContainerSize()
    {
        return 1;
    }

    @Override
    public boolean isEmpty()
    {
        return slot.isEmpty();
    }

    @Override
    public ItemStack getItem(int index)
    {
        return index == 0 ? slot : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int index, int amount)
    {
        if (index != 0 || slot.isEmpty())
            return ItemStack.EMPTY;
        var removed = slot.split(amount);
        setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index)
    {
        if (index != 0)
            return ItemStack.EMPTY;
        var removed = slot;
        slot = ItemStack.EMPTY;
        return removed;
    }

    @Override
    public void setItem(int index, ItemStack stack)
    {
        if (index != 0)
            return;
        slot = stack;
        stack.limitSize(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public boolean stillValid(Player player)
    {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent()
    {
        slot = ItemStack.EMPTY;
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack)
    {
        return index == 0 && DistilKinds.catalyst(stack) != null;
    }

    @Override
    public int[] getSlotsForFace(Direction direction)
    {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction)
    {
        return canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction)
    {
        return false;
    }

    /**
     * Puts a stack of catalysts from a player's hand into the slot.
     *
     * @return how many went in
     */
    public int insertCatalyst(ItemStack stack)
    {
        if (!canPlaceItem(0, stack))
            return 0;
        if (slot.isEmpty())
        {
            var put = stack.copyWithCount(Math.min(stack.getCount(), stack.getMaxStackSize()));
            slot = put;
            setChanged();
            return put.getCount();
        }
        if (!ItemStack.isSameItemSameComponents(slot, stack))
            return 0;
        var put = Math.min(stack.getCount(), slot.getMaxStackSize() - slot.getCount());
        slot.grow(put);
        if (put > 0)
            setChanged();
        return put;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        LOADED.remove(this);
        if (level != null && !slot.isEmpty())
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, slot);
        super.preRemoveSideEffects(pos, state);
    }

    // Saved state

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        widenedTo = tag.read("widened_to", UUIDUtil.CODEC).orElse(null);
        var paces = DistillPace.values();
        pace = paces[Math.clamp(tag.getIntOr("pace", 0), 0, paces.length - 1)];
        slot = tag.read("slot", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        var catalysts = DistillCatalyst.values();
        var kind = tag.getIntOr("catalyst", -1);
        catalyst = kind >= 0 && kind < catalysts.length ? catalysts[kind] : null;
        catalystTicks = catalyst == null ? 0 : Math.clamp(tag.getIntOr("catalyst_ticks", 0), 0, catalyst.ticks());
        if (catalyst != null && catalystTicks <= 0)
            catalyst = null;
        for (int i = 0; i < DistillBalance.MAX_BANDS; i++)
        {
            // Saved data may be stale: a tank never reads past its size nor below zero, and progress never below zero
            inputs[i] = Math.clamp(tag.getIntOr("input_" + i, 0), 0, DistillBalance.BAND_TANK);
            outputs[i] = Math.max(0, tag.getIntOr("output_" + i, 0));
            progress[i] = Math.max(0, tag.getDoubleOr("progress_" + i, 0));
        }
        meter.restore(MachinePower.byOrdinal(tag.getIntOr("power", 0)));
        working = tag.getIntOr("working", 0) & (1 << DistillBalance.MAX_BANDS) - 1;
        centreDx = Math.clamp(tag.getIntOr("centre_dx", 0), -DistillBalance.RING_RADIUS, DistillBalance.RING_RADIUS);
        centreDz = Math.clamp(tag.getIntOr("centre_dz", 0), -DistillBalance.RING_RADIUS, DistillBalance.RING_RADIUS);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        if (widenedTo != null)
            tag.store("widened_to", UUIDUtil.CODEC, widenedTo);
        tag.putInt("pace", pace.ordinal());
        if (!slot.isEmpty())
            tag.store("slot", ItemStack.OPTIONAL_CODEC, slot);
        if (catalyst != null)
        {
            tag.putInt("catalyst", catalyst.ordinal());
            tag.putInt("catalyst_ticks", catalystTicks);
        }
        for (int i = 0; i < DistillBalance.MAX_BANDS; i++)
        {
            tag.putInt("input_" + i, inputs[i]);
            tag.putInt("output_" + i, outputs[i]);
            tag.putDouble("progress_" + i, progress[i]);
        }
        tag.putInt("power", meter.state().ordinal());
        tag.putInt("working", working);
        tag.putInt("centre_dx", centreDx);
        tag.putInt("centre_dz", centreDz);
    }

    /**
     * A failed reactor's pulse undoes what every band had half condensed.
     */
    @Override
    public void struckByPulse()
    {
        java.util.Arrays.fill(progress, 0);
        setChanged();
        sync();
    }
}
