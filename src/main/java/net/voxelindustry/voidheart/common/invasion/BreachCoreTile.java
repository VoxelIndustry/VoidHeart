package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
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
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A breach's presence in the world. While loaded it grows the breach kept in {@link BreachState}: raises the ribs its mass has paid for a block at a
 * time, spreads the flesh as far as they reach, takes back what was mined out of it, and sends out gorgers. Clients get only what the tear's look needs.
 */
public class BreachCoreTile extends TileBase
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

    // Server only
    private boolean hurry;
    // When each pool, by its tentacle's index, may grow a bile tentacle again after one was cut down
    private final Int2LongOpenHashMap regrowAt = new Int2LongOpenHashMap();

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

        boolean changed = growRibs(level, breach);
        changed |= spreadFlesh(level, breach);
        if (level.getGameTime() % RETAKE_TICKS == 0)
            retake(level, breach);
        changed |= BreachTentacles.tick(level, worldPosition, breach, hurry);
        Gorgers.tick(level, this, breach);
        if (level.getGameTime() % InvasionBalance.BILE_TENTACLE_CHECK == 0)
            BileTentacles.tick(level, breach, regrowAt, false);
        if (changed)
            state.changed();
        hurry = false;

        float standing = breach.ribsStanding(rib(breach, breach.ribs()).size());
        if (Math.abs(standing - ribsStanding) >= SYNC_STEP || (standing != ribsStanding && standing == Math.round(standing)))
        {
            ribsStanding = standing;
            setChanged();
            sync();
        }
    }

    /**
     * Lays the next blocks of the rising rib, if its mass has paid for it.
     */
    private boolean growRibs(ServerLevel level, Breach breach)
    {
        int due = BreachGrowth.ribsDue(breach.mass());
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
        var front = front(breach);
        int target = front.within(BreachGrowth.reach(breach.ribs()));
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
            FleshBlocks.takeColumn(level, x, z, InvasionBalance.VEIN_SEED_CHANCE);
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
        var random = level.getRandom();
        for (int i = 0; i < RETAKE_PER_ROUND; i++)
        {
            int index = random.nextInt(breach.front());
            int x = worldPosition.getX() + front.dx(index);
            int z = worldPosition.getZ() + front.dz(index);
            if (level.isLoaded(new BlockPos(x, worldPosition.getY(), z)))
                FleshBlocks.takeColumn(level, x, z, InvasionBalance.VEIN_RESEED_CHANCE);
        }
    }

    /**
     * A pool's bile tentacle was cut down: it waits before growing another.
     */
    public void tentacleCut(int pool, long now)
    {
        regrowAt.put(pool, now + InvasionBalance.BILE_TENTACLE_REGROW);
    }

    /**
     * Raises every bile tentacle the pools hold now, for review.
     */
    public int raiseBileTentacles(ServerLevel level)
    {
        var breach = breach();
        return breach == null ? 0 : BileTentacles.tick(level, breach, regrowAt, true);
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
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("node", node);
        output.putFloat("ribsStanding", ribsStanding);
        output.putLong("openedAt", openedAt);
        output.putLong("lastFed", lastFed);
    }
}
