package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A breach's presence in the world. While loaded it grows the breach kept in {@link BreachState}: raises the ribs its mass has paid for a block at a
 * time, spreads the flesh as far as they reach, takes back what was mined out of it, and sends out gorgers. Clients get only what the tear's look needs.
 * <p>
 * Relays link to it and pour Contravoid into its suture. While its ribs are being broken or the suture fed it grows no more; left alone a while, it
 * mends its ribs and regrows the broken ones. With every rib down and the suture paid it draws shut, and {@link Breaches#close} closes it.
 * <p>
 * Left alone, before its suture is fed, its standing ribs breathe Contravoid out into the collectors attuned to it around the core.
 */
public class BreachCoreTile extends TileBase implements IEssenceReceiver
{
    public static final Set<BreachCoreTile> CLIENT_LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    private static final int RIB_BLOCK_TICKS      = 3;
    // Behind by this many blocks of rib, or columns of front, it hurries to catch up
    private static final int CATCH_UP_RIB_BLOCKS  = 40;
    private static final int CATCH_UP_RIB_RATE    = 6;
    private static final int FRONT_PER_TICK       = 2;
    private static final int CATCH_UP_COLUMNS     = 200;
    private static final int CATCH_UP_FRONT_RATE  = 12;
    private static final int RETAKE_TICKS         = 10;
    private static final int RETAKE_PER_ROUND     = 2;
    // How finely the ribs' rise is sent to clients
    private static final float SYNC_STEP          = 0.02F;

    // Saved and synced
    private long  node;
    private float ribsStanding;
    private long  openedAt = Long.MIN_VALUE;
    private long  lastFed  = Long.MIN_VALUE;
    private float sutured;
    private long  closingSince = -1;

    // Server only
    private boolean hurry;
    // Contravoid breathed out and not yet whole enough to hand out
    private float   leaked;
    // The share of the columns its front took that lie under raft, smoothed over its looks, or less than 0 before the first
    private float   raftShare = -1;

    public BreachCoreTile(BlockPos pos, BlockState state)
    {
        super(InvasionContent.BREACH_CORE_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BreachCoreTile core)
    {
        if (level instanceof ServerLevel server)
            core.serverTick(server);
    }

    void bind(ServerLevel level, Breach breach)
    {
        node = breach.node();
        openedAt = level.getGameTime();
        ribsStanding = breach.ribs();
        setChanged();
        sync();
    }

    private void serverTick(ServerLevel level)
    {
        var state = BreachState.get(level);
        var breach = state.breach(node);
        if (breach == null || !breach.isFormed() || !breach.core().equals(worldPosition))
        {
            // Left behind by a breach reset or moved: nothing holds it here
            level.removeBlock(worldPosition, false);
            return;
        }

        // One already drawing shut closes on time, whether or not it was ever refitted
        var siege = breach.siege();
        if (siege.isClosing())
        {
            if (level.getGameTime() - siege.closingSince() >= InvasionBalance.SUTURE_CLOSE_TICKS)
            {
                BreachRewards.closed(level, breach);
                Breaches.close(level, node);
            }
            return;
        }

        // Saved before breaches knew of water, it is refitted once before it grows on, waiting until all it covers is loaded
        if (!breach.isFitted())
        {
            if (!BreachRefit.isHeld() && BreachRefit.refit(level, breach) != null)
                state.changed();
            return;
        }
        // The sky tear above holds it open: its suture waits, paid, until a cannon has beamed that shut
        if (BreachClosing.sutured(breach.ribs(), siege.brokenMask(), siege.paid()) && !breach.holdsSkyTearOpen())
        {
            startClosing(level, breach);
            state.changed();
            return;
        }

        // Left alone long enough, it mends the harm on its ribs whether or not any broke
        boolean changed = BreachClosing.quiet(level.getGameTime(), siege.stirredAt()) && siege.mend();
        changed |= held(breach, level.getGameTime()) ? regrowRibs(level, breach) : growRibs(level, breach);
        changed |= spreadFlesh(level, breach);
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), 20) == 0)
        {
            leak(level, breach);
            changed |= trickle(level, breach);
        }
        if (level.getGameTime() % RETAKE_TICKS == 0)
            retake(level, breach);
        changed |= BreachTentacles.tick(level, worldPosition, breach, hurry);
        changed |= BreachSpire.tick(level, worldPosition, breach, hurry);
        changed |= BreachDescent.tick(level, worldPosition, breach);
        changed |= BreachHarvest.tick(level, worldPosition, breach);
        Gorgers.tick(level, this, breach);
        net.voxelindustry.voidheart.common.invasion.worm.Jormungandrs.tick(level, breach);
        if (level.getGameTime() % InvasionBalance.BILE_TENTACLE_CHECK == 0)
        {
            BileTentacles.tick(level, breach, breach.regrowAt(), false);
            TetherTentacles.tick(level, breach, breach.regrowAt(), false);
        }
        if (changed)
            state.changed();
        hurry = false;

        float standing = breach.ribsStanding(rib(breach, breach.ribs()).size());
        float paid = Math.min(1, siege.paid() / (float) breach.sutureCost());
        if (Math.abs(standing - ribsStanding) >= SYNC_STEP || (standing != ribsStanding && standing == Math.round(standing))
                || Math.abs(paid - sutured) >= SYNC_STEP || (paid != sutured && (paid == 0 || paid == 1)))
        {
            ribsStanding = standing;
            sutured = paid;
            setChanged();
            sync();
        }
    }

    /**
     * Whether it is under siege, a rib broken or a blow or Contravoid lately come, so it grows no new rib until it has been left alone and regrown
     * the broken ones.
     */
    private static boolean held(Breach breach, long now)
    {
        return BreachClosing.broken(breach.ribs(), breach.siege().brokenMask()) != 0 || !BreachClosing.quiet(now, breach.siege().stirredAt());
    }

    /**
     * Left alone long enough, it regrows the broken ribs, one at a time a block at a time.
     */
    private boolean regrowRibs(ServerLevel level, Breach breach)
    {
        var siege = breach.siege();
        long now = level.getGameTime();
        if (!BreachClosing.quiet(now, siege.stirredAt()))
            return false;
        int rib = BreachClosing.firstBroken(breach.ribs(), siege.brokenMask());
        if (rib < 0)
            return false;
        if (!hurry && now % RIB_BLOCK_TICKS != 0)
            return false;

        var blocks = rib(breach, rib);
        int rate = hurry ? Integer.MAX_VALUE : 1;
        for (int laid = 0; laid < rate; laid++)
        {
            if (siege.regrowBlocks() >= blocks.size())
            {
                siege.regrown(rib);
                ribRisen(level, breach);
                return true;
            }
            var block = blocks.get(siege.regrowBlocks());
            var pos = worldPosition.offset(block.dx(), block.dy(), block.dz());
            if (!level.isLoaded(pos))
                break;
            // Its tether rises from the sea floor before its mound, as it fell with it
            if (siege.regrowBlocks() == 0)
                BreachTethers.layRib(level, breach, rib);
            layRibBlock(level, pos, block, laid == 0);
            siege.setRegrowBlocks(siege.regrowBlocks() + 1);
        }
        return true;
    }

    /**
     * Once a second, hands out in whole units what the standing ribs breathed out to the Contravoid collectors in reach. What none takes is lost.
     */
    private void leak(ServerLevel level, Breach breach)
    {
        var siege = breach.siege();
        leaked += BreachClosing.leakPerSecond(breach.ribs(), siege.brokenMask(), siege.paid(), BreachClosing.quiet(level.getGameTime(), siege.stirredAt()));
        int whole = (int) Math.floor(leaked);
        if (whole <= 0)
            return;
        CollectorDraw.emit(level, worldPosition, InvasionBalance.LEAK_RANGE, EssenceRegistry.CONTRAVOID, whole);
        leaked -= whole;
    }

    /**
     * Once a second, the raft it laid feeds it, by how much of the land its front took lies under raft: a few of those columns are looked at, the share
     * rafted is smoothed, and the mass a minute so many blocks give comes in a second's worth. Nothing before its first rib, nor once it draws shut.
     *
     * @return whether it took anything
     */
    private boolean trickle(ServerLevel level, Breach breach)
    {
        if (breach.ribs() <= 0 || breach.siege().isClosing())
            return false;
        var front = front(breach);
        int taken = Math.min(breach.front(), front.size());
        if (taken <= 0)
            return false;
        var random = level.getRandom();
        int rafted = 0, sampled = 0;
        for (int i = 0; i < InvasionBalance.RAFT_SAMPLES; i++)
        {
            int index = random.nextInt(taken);
            int x = worldPosition.getX() + front.dx(index), z = worldPosition.getZ() + front.dz(index);
            var column = new BlockPos(x, worldPosition.getY(), z);
            if (!level.isLoaded(column))
                continue;
            sampled++;
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            if (level.getBlockState(column.atY(top)).is(InvasionContent.BREACH_BLOAT))
                rafted++;
        }
        raftShare = RaftTrickle.share(raftShare, rafted, sampled);
        double mass = RaftTrickle.perMinute(raftShare * taken) / 60;
        if (mass <= 0)
            return false;
        breach.addMass(mass);
        return true;
    }

    /**
     * How many blocks of raft it reckons it has, for review.
     */
    public float raftBlocks(Breach breach)
    {
        return Math.max(0, raftShare) * Math.min(breach.front(), front(breach).size());
    }

    private void startClosing(ServerLevel level, Breach breach)
    {
        breach.siege().startClosing(level.getGameTime());
        closingSince = level.getGameTime();
        sutured = 1;
        level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 2.5F, 0.6F);
        level.playSound(null, worldPosition, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2F, 0.5F);
        setChanged();
        sync();
    }

    /**
     * Contravoid paid into the suture, by a relay or a command. It holds the breach under siege as long as it keeps coming.
     */
    public int pay(int amount)
    {
        if (amount <= 0 || !(level instanceof ServerLevel server))
            return 0;
        var breach = breach();
        if (breach == null || breach.siege().isClosing())
            return 0;
        int taken = Math.min(amount, breach.sutureCost() - breach.siege().paid());
        if (taken <= 0)
            return 0;
        breach.siege().pay(taken);
        breach.siege().stir(server.getGameTime());
        BreachState.get(server).changed();
        // Paid in full for nothing yet: say why it doesn't draw shut
        if (isHeldBySky() && isPaid())
            BreachWarnings.tellNear(server, worldPosition, BreachWarnings.HELD_KEY);
        return taken;
    }

    /**
     * Whether its suture is paid in full.
     */
    public boolean isPaid()
    {
        var breach = breach();
        return breach != null && breach.siege().paid() >= breach.sutureCost();
    }

    /**
     * Whether an open sky tear holds it open, so its suture, paid or not, can't draw it shut.
     */
    public boolean isHeldBySky()
    {
        var breach = breach();
        return breach != null && breach.holdsSkyTearOpen();
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        if (type != EssenceRegistry.CONTRAVOID)
            return 0;
        var breach = breach();
        return breach == null || breach.siege().isClosing() ? 0 : Math.max(0, breach.sutureCost() - breach.siege().paid());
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

    /**
     * Suturing a breach is a choice: Contravoid only goes in through a relay, never from a store or collector that merely stands by.
     */
    /**
     * Only a relay bound to it by hand feeds the suture, so one carrying its leak away never stills its breath by pouring it back in.
     */
    @Override
    public boolean bindsDeliberately()
    {
        return true;
    }

    @Override
    public boolean directlyFed()
    {
        return false;
    }

    /**
     * Lays the next blocks of the rising rib, if its mass has paid for it.
     */
    private boolean growRibs(ServerLevel level, Breach breach)
    {
        int due = Math.min(BreachGrowth.ribsDue(breach.mass()), breach.siege().maxRibs());
        if (breach.ribs() >= due)
            return false;

        var blocks = rib(breach, breach.ribs());
        int behind = (due - breach.ribs() - 1) * blocks.size() + blocks.size() - breach.ribBlocks();
        int rate = hurry ? Integer.MAX_VALUE : behind > CATCH_UP_RIB_BLOCKS ? CATCH_UP_RIB_RATE : level.getGameTime() % RIB_BLOCK_TICKS == 0 ? 1 : 0;
        boolean changed = false;
        for (int laid = 0; laid < rate && breach.ribs() < due; laid++)
        {
            blocks = rib(breach, breach.ribs());
            if (breach.ribBlocks() >= blocks.size())
            {
                breach.finishRib();
                ribRisen(level, breach);
                changed = true;
                continue;
            }
            var block = blocks.get(breach.ribBlocks());
            var pos = worldPosition.offset(block.dx(), block.dy(), block.dz());
            if (!level.isLoaded(pos))
                break;
            // Over water a rib first sends its tether down to the sea floor, so its mound never floats
            if (breach.ribBlocks() == 0)
                BreachTethers.layRib(level, breach, breach.ribs());
            layRibBlock(level, pos, block, laid == 0);
            breach.setRibBlocks(breach.ribBlocks() + 1);
            changed = true;
        }
        return changed;
    }

    private static void layRibBlock(ServerLevel level, BlockPos pos, RibPlan.Block block, boolean audible)
    {
        var current = level.getBlockState(pos);
        if (!current.isAir() && current.getDestroySpeed(level, pos) < 0)
            return;
        var state = BreachFleshBlock.at(InvasionContent.ribState(block.part()), pos);
        if (current == state)
            return;
        // A rib grows round a chest or a machine in its way, and veins over it
        if (!FleshBlocks.replace(level, pos, state))
        {
            BreachVeinBlock.cover(level, pos);
            return;
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.05);
        if (audible)
            level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.6F, 0.6F + level.getRandom().nextFloat() * 0.2F);
    }

    private void ribRisen(ServerLevel level, Breach breach)
    {
        level.playSound(null, worldPosition, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.5F, 0.5F);
        level.playSound(null, worldPosition, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 2F, 0.5F);
    }

    /**
     * Takes as many columns as the standing ribs reach, a few a tick, waiting on any not loaded.
     */
    private boolean spreadFlesh(ServerLevel level, Breach breach)
    {
        // Nothing spreads before the first rib stands, though the ground under the core lies within a reach of 0
        int reach = BreachGrowth.reach(breach.ribs());
        if (reach <= 0)
            return false;
        var front = front(breach);
        int target = front.within(reach);
        if (breach.front() >= target)
            return false;

        int rate = hurry ? Integer.MAX_VALUE : target - breach.front() > CATCH_UP_COLUMNS ? CATCH_UP_FRONT_RATE : FRONT_PER_TICK;
        boolean changed = false;
        for (int taken = 0; taken < rate && breach.front() < target; taken++)
        {
            int index = breach.front();
            int x = worldPosition.getX() + front.dx(index);
            int z = worldPosition.getZ() + front.dz(index);
            if (!level.isLoaded(new BlockPos(x, worldPosition.getY(), z)))
                break;
            FleshBlocks.takeColumn(level, x, z, InvasionBalance.VEIN_SEED_CHANCE, raft(breach));
            breach.setFront(index + 1);
            changed = true;
        }
        return changed;
    }

    /**
     * Whatever was mined out of the flesh or built on it is taken again, a few columns at a time picked at random among those taken, and now and then a
     * vein sprouts there anew.
     */
    private void retake(ServerLevel level, Breach breach)
    {
        if (breach.front() <= 0)
            return;
        var front = front(breach);
        // A stale or hand-edited save may count more columns than the front holds
        int taken = Math.min(breach.front(), front.size());
        if (taken <= 0)
            return;
        var random = level.getRandom();
        for (int i = 0; i < RETAKE_PER_ROUND; i++)
        {
            int index = random.nextInt(taken);
            int x = worldPosition.getX() + front.dx(index);
            int z = worldPosition.getZ() + front.dz(index);
            if (level.isLoaded(new BlockPos(x, worldPosition.getY(), z)))
                FleshBlocks.takeColumn(level, x, z, InvasionBalance.VEIN_RESEED_CHANCE, raft(breach));
        }
    }

    /**
     * Which wet columns round it its flesh lays raft over: all its raft front takes but its throat, where its lampreys come and go.
     */
    private FleshBlocks.RaftRule raft(Breach breach)
    {
        return (x, z) -> RaftFront.rafted(breach.seed(), x - worldPosition.getX(), z - worldPosition.getZ())
                && !BreachThroat.holds(breach.yaw(), x - worldPosition.getX(), z - worldPosition.getZ());
    }

    /**
     * Raises every bile tentacle the pools hold now, for review.
     */
    public int raiseBileTentacles(ServerLevel level)
    {
        var breach = breach();
        return breach == null ? 0 : BileTentacles.tick(level, breach, breach.regrowAt(), true) + TetherTentacles.tick(level, breach, breach.regrowAt(), true);
    }

    /**
     * Everything due is done on the next tick at once, for review.
     */
    public void hurry()
    {
        hurry = true;
    }

    /**
     * A gorger burst at the tear, which twitches it.
     */
    public void fed(ServerLevel level)
    {
        lastFed = level.getGameTime();
        setChanged();
        sync();
    }

    public static java.util.List<RibPlan.Block> rib(Breach breach, int rib)
    {
        return BreachShapes.rib(breach, rib);
    }

    public static FleshFront front(Breach breach)
    {
        return BreachShapes.front(breach);
    }

    public long node()
    {
        return node;
    }

    public float ribsStanding()
    {
        return ribsStanding;
    }

    public long openedAt()
    {
        return openedAt;
    }

    public long lastFed()
    {
        return lastFed;
    }

    /**
     * Share of its suture paid, from 0 to 1.
     */
    public float sutured()
    {
        return sutured;
    }

    /**
     * When it began drawing shut, or -1.
     */
    public long closingSince()
    {
        return closingSince;
    }

    public @Nullable Breach breach()
    {
        return level instanceof ServerLevel server ? BreachState.get(server).breach(node) : null;
    }

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        if (level.isClientSide())
            CLIENT_LOADED.add(this);
    }

    @Override
    public void clearRemoved()
    {
        super.clearRemoved();
        if (getLevel() != null && getLevel().isClientSide())
            CLIENT_LOADED.add(this);
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        CLIENT_LOADED.remove(this);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        node = input.getLongOr("node", 0);
        float standing = input.getFloatOr("ribsStanding", 0);
        ribsStanding = Float.isFinite(standing) ? Math.clamp(standing, 0, InvasionBalance.RIBS) : 0;
        openedAt = input.getLongOr("openedAt", Long.MIN_VALUE);
        lastFed = input.getLongOr("lastFed", Long.MIN_VALUE);
        float paid = input.getFloatOr("sutured", 0);
        sutured = Float.isFinite(paid) ? Math.clamp(paid, 0, 1) : 0;
        closingSince = Math.max(-1, input.getLongOr("closingSince", -1));
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("node", node);
        output.putFloat("ribsStanding", ribsStanding);
        output.putLong("openedAt", openedAt);
        output.putLong("lastFed", lastFed);
        output.putFloat("sutured", sutured);
        output.putLong("closingSince", closingSince);
    }
}
