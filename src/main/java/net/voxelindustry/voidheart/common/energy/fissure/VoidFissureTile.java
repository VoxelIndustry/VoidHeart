package net.voxelindustry.voidheart.common.energy.fissure;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.CollectorDraw;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.VoidHarvest;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.ley.Ley;
import net.voxelindustry.voidheart.common.ley.LeyEdge;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * A Void Fissure or Void Wound. A fissure offers void energy through {@link VoidEnergy#offer} by its width, and only what the network takes; a wound
 * offers none. Both seep: the seep spreads from the crack a block a minute up to its width's radius, weakens wards and hastens corruption inside it,
 * lets weak void creatures through, and taints the node of a ley line close by. Both trickle Void essence into collectors attuned to it nearby, and a
 * fissure, not a wound, leaks Contravoid into those attuned to that.
 * <p>
 * Relays link to it as to any receiver and pour Contravoid in. Once its cost is paid it draws shut over {@link VoidFissureBalance#CLOSE_TICKS}, its seep
 * thinning with it, and is gone.
 */
public class VoidFissureTile extends TileBase implements IEssenceReceiver
{
    public static final Set<VoidFissureTile> CLIENT_LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    public static final int ACTIVITY_STEPS = 4;

    private static final int    IDLE_GRACE_TICKS   = 10;
    private static final double OUTPUT_SMOOTHING   = 0.1;
    private static final int    TARGET_SCAN_TICKS  = 40;
    private static final int    TAINT_TICKS        = 20;
    private static final int    PROGRESS_SAVE_TICKS = 100;

    // Saved and synced
    private float width        = 1;
    /** Whoever tore it open, or for a wound the one who lit the reactor that failed: the taint it seeps into the line is theirs. */
    private @Nullable UUID owner;
    private float seepFrom;
    private long  seepSince    = -1;
    // How fast the seep spreads, slowed by the Seep-fed glebe drawing on it
    private float spreadPace   = 1;
    private long  tornAt       = Long.MIN_VALUE;
    private long  closingSince = -1;
    private int   paid;
    @Nullable
    private BlockPos outputTarget;
    private int      activity;
    // A wound opened with full faces on every side, as inside a failed reactor's shell, keeps its crack to its own block
    private boolean  confined;

    // Saved, server only
    private float spawnProgress;
    // Contravoid leaked and not yet whole enough to hand out
    private float contravoid;

    // Server only
    private long   lastOutput;
    private double averageOutput;
    private int    ticksSinceOutput = IDLE_GRACE_TICKS;
    private long   targetScannedAt  = -TARGET_SCAN_TICKS;

    // Client only
    private final FissureAnimation animation = new FissureAnimation();

    public VoidFissureTile(BlockPos pos, BlockState state)
    {
        super(VoidFissureContent.VOID_FISSURE_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, VoidFissureTile fissure)
    {
        if (level instanceof ServerLevel serverLevel)
            fissure.serverTick(serverLevel);
        else
            fissure.animation.tick(level, fissure);
    }

    private void serverTick(ServerLevel level)
    {
        long now = level.getGameTime();
        if (seepSince < 0)
            open(level, width, now);

        if (closingSince >= 0)
        {
            if (now - closingSince >= VoidFissureBalance.CLOSE_TICKS)
            {
                level.removeBlock(worldPosition, false);
                return;
            }
            updateShown(level, false);
            return;
        }

        if (!isWound())
        {
            lastOutput = VoidEnergy.offer(level, worldPosition, SeepMath.output(width()));
            averageOutput += (lastOutput - averageOutput) * OUTPUT_SMOOTHING;
            ticksSinceOutput = lastOutput > 0 ? 0 : Math.min(IDLE_GRACE_TICKS, ticksSinceOutput + 1);
        }
        var drawn = ticksSinceOutput < IDLE_GRACE_TICKS && !isWound();
        updateShown(level, drawn);

        if (Math.floorMod(now + worldPosition.hashCode(), TAINT_TICKS) == 0)
            taintNearbyLine(level);
        if (Math.floorMod(now + worldPosition.hashCode(), VoidFissureBalance.GLEBE_COUNT_TICKS) == 0)
            countDrawingGlebe(level, now);
        if (VoidHarvest.pours(now, worldPosition))
        {
            VoidHarvest.emit(level, worldPosition, VoidHarvest.fromFissure(size()));
            leakContravoid(level);
        }

        // Progress toward the next creature, so a fissure that starts or stops being drawn on mid-wait keeps what it has gathered
        spawnProgress += 1F / SeepMath.spawnIntervalTicks(width, drawn);
        if (spawnProgress >= 1)
        {
            spawnProgress = 0;
            SeepCreatures.tryBringThrough(level, this, now);
            setChanged();
        }
        // Saved now and then rather than every tick, so the chunk isn't dirtied and the neighbours updated each tick
        else if (Math.floorMod(now + worldPosition.hashCode(), PROGRESS_SAVE_TICKS) == 0)
            setChanged();
    }

    /**
     * Starts the seep and tears the crack open, for a seed just placed or a wound just opened.
     */
    void open(ServerLevel level, float width, long now)
    {
        this.width = SeepMath.clampWidth(width);
        seepFrom = 0;
        seepSince = now;
        tornAt = now;
        spawnProgress = 0;
        level.playSound(null, worldPosition, SoundEvents.WARDEN_DIG, SoundSource.BLOCKS, 0.8F, 0.55F);
        setChanged();
        sync();
    }

    /**
     * One step wider: more output, a larger seep spreading on from where it stood, and a dearer closing. Contravoid already paid is kept.
     */
    /**
     * Makes the player its owner, unless it has one: the taint it causes is theirs.
     */
    public void claim(UUID player)
    {
        if (owner == null)
        {
            owner = player;
            setChanged();
        }
    }

    public @Nullable UUID owner()
    {
        return owner;
    }

    void widen(ServerLevel level)
    {
        long now = level.getGameTime();
        seepFrom = seepRadius(now);
        seepSince = now;
        width = Math.min(VoidFissureBalance.MAX_WIDTH, width() + 1);
        tornAt = now;
        level.playSound(null, worldPosition, SoundEvents.WARDEN_DIG, SoundSource.BLOCKS, 1F, 0.45F);
        level.sendParticles(ParticleTypes.SQUID_INK, worldPosition.getX() + 0.5, worldPosition.getY() + 0.1, worldPosition.getZ() + 0.5, 12, width * 0.4, 0.05, 0.2, 0.01);
        setChanged();
        sync();
    }

    /**
     * Counts the ripe Seep-fed glebe inside a seep still spreading and slows its spread by it, carrying on from where the seep stands.
     */
    public void countDrawingGlebe(ServerLevel level, long now)
    {
        var radius = seepRadius(now);
        // A seep at its full reach spreads no further, so nothing draws on its spread, and a later widening starts from a fresh count
        var pace = radius >= SeepMath.targetRadius(width) ? 1F
                : SeepMath.spreadPace(GlebeState.ripeCellsFedOn(level, Allele.SEEP, worldPosition, radius));
        if (pace == spreadPace)
            return;
        seepFrom = radius;
        seepSince = now;
        spreadPace = pace;
        setChanged();
        sync();
    }

    /**
     * Whether a Seep-fed glebe is drawing on this seep, slowing its spread.
     */
    public boolean isDrawnOn()
    {
        return spreadPace < 1;
    }

    /**
     * For review and tests: sets the seep's radius now, held below its width's radius.
     */
    public void setSeepRadius(ServerLevel level, float radius)
    {
        seepFrom = Math.clamp(radius, 0, SeepMath.targetRadius(width));
        seepSince = level.getGameTime();
        setChanged();
        sync();
    }

    /**
     * For review and tests: sets a fissure's width at once, the seep spreading on from where it stood.
     */
    public void setWidth(ServerLevel level, int width)
    {
        long now = level.getGameTime();
        seepFrom = Math.min(seepRadius(now), SeepMath.targetRadius(width));
        seepSince = now;
        this.width = SeepMath.clampWidth(width);
        tornAt = now;
        setChanged();
        sync();
    }

    /**
     * Once a second, what the fissure leaked hands out in whole units to the Contravoid collectors in reach; what none takes is lost, as a spike's is.
     * It never pays its own closing: that takes a relay, and {@link #directlyFed} keeps collectors standing by from feeding it.
     */
    private void leakContravoid(ServerLevel level)
    {
        contravoid += SeepMath.contravoidPerSecond(width, isWound(), isClosing());
        int whole = (int) Math.floor(contravoid);
        if (whole <= 0)
            return;
        CollectorDraw.emit(level, worldPosition, VoidFissureBalance.CONTRAVOID_RANGE, EssenceRegistry.CONTRAVOID, whole);
        contravoid -= whole;
    }

    private void taintNearbyLine(ServerLevel level)
    {
        var line = Ley.lineNear(level, worldPosition, VoidFissureBalance.LINE_REACH);
        if (line.isEmpty())
            return;
        var distance = Math.sqrt(line.get().distanceSq(worldPosition.getX() + 0.5, worldPosition.getZ() + 0.5));
        var perMinute = SeepMath.taintPerMinute(width, distance);
        // Where the seep reaches the line inside a Scoured field, it taints the line half as much
        if (perMinute > 0 && VoidGrid.inScouredField(level, nearestOnLine(line.get())))
            perMinute *= VoidFissureBalance.SCOURED_SEEP;
        if (perMinute > 0)
            Ley.addTaint(level, line.get().from(), perMinute * TAINT_TICKS / SeepMath.TICKS_PER_MINUTE, owner);
    }

    /**
     * The point of the line nearest the crack, at the crack's height.
     */
    private BlockPos nearestOnLine(LeyEdge edge)
    {
        double px = worldPosition.getX() + 0.5, pz = worldPosition.getZ() + 0.5;
        double dx = edge.toX() - edge.fromX(), dz = edge.toZ() - edge.fromZ();
        double lengthSq = dx * dx + dz * dz;
        double t = lengthSq == 0 ? 0 : Math.clamp(((px - edge.fromX()) * dx + (pz - edge.fromZ()) * dz) / lengthSq, 0, 1);
        return BlockPos.containing(edge.fromX() + dx * t, worldPosition.getY(), edge.fromZ() + dz * t);
    }

    private void updateShown(ServerLevel level, boolean active)
    {
        var newActivity = active ? Math.clamp(Math.round(averageOutput / SeepMath.output(width()) * ACTIVITY_STEPS), 1, ACTIVITY_STEPS) : 0;
        var newTarget = outputTarget;
        if (!active)
            newTarget = null;
        else if (outputTarget == null || level.getGameTime() - targetScannedAt >= TARGET_SCAN_TICKS)
        {
            targetScannedAt = level.getGameTime();
            newTarget = VoidGrid.arcTarget(level, worldPosition).orElse(null);
        }

        if (newActivity == activity && Objects.equals(newTarget, outputTarget))
            return;
        activity = newActivity;
        outputTarget = newTarget;
        setChanged();
        sync();
    }

    /**
     * How strongly this one seeps at a point: 1 at the crack falling to 0 at the seep's edge, thinning out while it closes.
     */
    public float seepStrength(double x, double y, double z, long now)
    {
        var radius = seepRadius(now);
        if (radius <= 0)
            return 0;
        var distance = Math.sqrt(worldPosition.distToCenterSqr(x, y, z));
        return SeepMath.strength(distance, radius) * (1 - SeepMath.closing(closingSince, now));
    }

    public float seepRadius(long now)
    {
        if (seepSince < 0)
            return 0;
        return SeepMath.radiusAt(seepFrom, seepSince, now, SeepMath.targetRadius(width), spreadPace);
    }

    public boolean isWound()
    {
        return getBlockState().getBlock() instanceof VoidFissureBlock block && block.isWound();
    }

    /**
     * Whether it opened closed in on every side, so its crack stays inside its own block. Its seep is as wide as ever.
     */
    public boolean isConfined()
    {
        return confined;
    }

    void confine(boolean confined)
    {
        this.confined = confined;
        setChanged();
    }

    public int width()
    {
        return Math.round(width);
    }

    /**
     * The width it seeps at, fractional for a wound.
     */
    public float size()
    {
        return width;
    }

    public int cost()
    {
        return SeepMath.closeCost(width);
    }

    public int paid()
    {
        return paid;
    }

    public boolean isClosing()
    {
        return closingSince >= 0;
    }

    public long closingSince()
    {
        return closingSince;
    }

    public long tornAt()
    {
        return tornAt;
    }

    public long lastOutput()
    {
        return lastOutput;
    }

    public double averageOutput()
    {
        return averageOutput;
    }

    public int activity()
    {
        return activity;
    }

    @Nullable
    public BlockPos outputTarget()
    {
        return outputTarget;
    }

    public FissureAnimation animation()
    {
        return animation;
    }

    /**
     * Stable per crack, so its shape survives reloads and looks the same to everyone.
     */
    public long seed()
    {
        return worldPosition.asLong() * 0x9E3779B97F4A7C15L;
    }

    /**
     * Contravoid paid in, by a relay or a command. Once the cost is met it starts to close.
     */
    public int pay(int amount)
    {
        if (isClosing() || amount <= 0 || !(level instanceof ServerLevel server) || waitsOnDeadZone())
            return 0;
        var taken = Math.min(amount, cost() - paid);
        if (taken <= 0)
            return 0;
        paid += taken;
        if (paid >= cost())
            startClosing(server);
        setChanged();
        return taken;
    }

    private void startClosing(ServerLevel level)
    {
        closingSince = level.getGameTime();
        activity = 0;
        outputTarget = null;
        level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.9F, 0.6F);
        setChanged();
        sync();
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return type == EssenceRegistry.CONTRAVOID && !isClosing() && !waitsOnDeadZone() ? Math.max(0, cost() - paid) : 0;
    }

    /**
     * A wound left by a failed reactor takes nothing while the dead zone around it stands.
     */
    public boolean waitsOnDeadZone()
    {
        return isWound() && level instanceof ServerLevel server && ReactorScars.inDeadZone(server, worldPosition);
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        return type == EssenceRegistry.CONTRAVOID ? pay(amount) : 0;
    }

    /**
     * Nothing paid can be drawn back out.
     */
    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        track(level);
    }

    @Override
    public void clearRemoved()
    {
        super.clearRemoved();
        if (getLevel() != null)
            track(getLevel());
    }

    private void track(Level level)
    {
        if (level instanceof ServerLevel server)
            VoidFissures.add(server, this);
        else if (level.isClientSide())
            CLIENT_LOADED.add(this);
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        if (getLevel() instanceof ServerLevel server)
            VoidFissures.remove(server, this);
        else if (getLevel() != null)
        {
            CLIENT_LOADED.remove(this);
            if (isClosing())
                FissureScars.leave(this);
        }
    }

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);
        width = SeepMath.clampWidth(nbt.getFloatOr("width", 1));
        var from = nbt.getFloatOr("seepFrom", 0);
        seepFrom = Float.isFinite(from) ? Math.max(0, from) : 0;
        seepSince = nbt.getLongOr("seepSince", -1);
        var pace = nbt.getFloatOr("spreadPace", 1);
        spreadPace = Float.isFinite(pace) ? Math.clamp(pace, 0, 1) : 1;
        tornAt = nbt.getLongOr("tornAt", Long.MIN_VALUE);
        closingSince = Math.max(-1, nbt.getLongOr("closingSince", -1));
        paid = Math.clamp(nbt.getIntOr("paid", 0), 0, cost());
        var progress = nbt.getFloatOr("spawnProgress", 0);
        spawnProgress = Float.isFinite(progress) ? Math.clamp(progress, 0, 1) : 0;
        var leaked = nbt.getFloatOr("contravoid", 0);
        contravoid = Float.isFinite(leaked) ? Math.clamp(leaked, 0, 1) : 0;
        outputTarget = nbt.read("outputTarget", BlockPos.CODEC).orElse(null);
        activity = Math.clamp(nbt.getIntOr("activity", 0), 0, ACTIVITY_STEPS);
        confined = nbt.getBooleanOr("confined", false);
        owner = nbt.read("owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);
        nbt.putFloat("width", width);
        nbt.putFloat("seepFrom", seepFrom);
        nbt.putLong("seepSince", seepSince);
        nbt.putFloat("spreadPace", spreadPace);
        nbt.putLong("tornAt", tornAt);
        nbt.putLong("closingSince", closingSince);
        nbt.putInt("paid", paid);
        nbt.putFloat("spawnProgress", spawnProgress);
        nbt.putFloat("contravoid", contravoid);
        if (outputTarget != null)
            nbt.store("outputTarget", BlockPos.CODEC, outputTarget);
        nbt.putInt("activity", activity);
        if (confined)
            nbt.putBoolean("confined", true);
        nbt.storeNullable("owner", UUIDUtil.CODEC, owner);
    }

    /**
     * Closing a fissure is a choice: Contravoid only goes in through a relay, never from a store or collector that merely stands by.
     */
    /**
     * A fissure is fed only by a relay bound to it by hand, never one standing by to carry its leak away. A wound leaks nothing, so any relay seeing it
     * may close it, as those feeding a failed reactor's intakes do.
     */
    @Override
    public boolean bindsDeliberately()
    {
        return !isWound();
    }

    @Override
    public boolean directlyFed()
    {
        return false;
    }
}
