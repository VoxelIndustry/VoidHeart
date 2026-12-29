package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The Almoner, who promised riches. A purse hangs from its right hand, and its move is the fling: it raises its left hand at its target and flings a
 * handful of gold coins out of its purse over the floor round them, one where they stand. Each lies glinting a few seconds, then opens a mouth of teeth and
 * snaps shut on whoever stands on it. The handful grows and scatters wider as its pattern does. At each rune its hall fills with more coin: drifts of gold
 * heap over its floor ({@link AlmonerDrifts}) that slow whoever wades through them and hide the coins that land in them, so bare stone is the safe ground.
 * At whoever keeps to its side it scatters coins in rings all round itself, that lie only a moment.
 */
public class Almoner extends Pilgrim
{
    public static final byte FLING   = 1;
    /** Scatters coins in rings round itself, at whoever keeps to its side. */
    public static final byte SCATTER = 2;

    /** How long its hand stays raised once the coins are flung. */
    private static final int AFTER = 10;
    /** How many cells of drift it lays a tick as its drifts spread to where its runes say, and how often the spreading clinks. */
    private static final int DRIFT_PER_TICK    = 3;
    private static final int DRIFT_SOUND_EVERY = 12;
    /** Gold kicked up where a drift heaps. */
    private static final int DRIFT_GOLD        = 3;

    private final List<BitingCoin>                  coins     = new ArrayList<>();
    private @Nullable List<AlmonerDrifts.Heap>      heaps;
    private final ArrayDeque<AlmonerDrifts.Cell>    spreading = new ArrayDeque<>();
    private int                                     driftsLaid;

    public Almoner(EntityType<? extends Almoner> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.ALMONER;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    /** The coins it has flung that are still flying or lying. */
    public List<BitingCoin> coins()
    {
        coins.removeIf(BitingCoin::isRemoved);
        return coins;
    }

    /** Whether its drifts are still spreading to where its runes say. */
    public boolean driftsSpreading()
    {
        return !spreading.isEmpty();
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        return FLING;
    }

    /** Coins round itself as well while anyone is at its side, so they open between those of its handful. */
    @Override
    protected byte chooseSecond(ServerLevel level, int step, LivingEntity target)
    {
        return atSide(target) ? SCATTER : FLING;
    }

    @Override
    protected byte chooseClose(ServerLevel level, LivingEntity target)
    {
        return SCATTER;
    }

    /** Scatters coins at everyone at its side, one under each, and in rings all round itself, to lie only a moment. */
    private void scatter(ServerLevel level)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        var places = new ArrayList<double[]>();
        for (var fighter : fightersIn(level, citadel, false))
            if (atSide(fighter) && AlmonerPattern.clear(places, fighter.getX(), fighter.getZ(), AlmonerPattern.SCATTER_SPACING))
                places.add(new double[] { fighter.getX(), fighter.getZ() });
        for (int ring = 0; ring < AlmonerPattern.SCATTER_RADII.length; ring++)
            for (double[] at : PilgrimRunes.ring(getX(), getZ(), AlmonerPattern.SCATTER_RADII[ring], AlmonerPattern.SCATTER_COINS[ring],
                    random.nextDouble() * Math.TAU))
                if (AlmonerPattern.clear(places, at[0], at[1], AlmonerPattern.SCATTER_SPACING))
                    places.add(at);
        toss(this, level, places, purse(), AlmonerPattern.SCATTER_LIES, coins);
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (move == SCATTER)
        {
            if (ticks == TELEGRAPH)
                scatter(level);
            return ticks >= TELEGRAPH + AFTER;
        }
        return flingTick(this, level, ticks, target, PilgrimRunes.step(broken()), coins);
    }

    /** Flings a handful of coins over its hall's floor round a place, the first onto it. */
    public void fling(ServerLevel level, double x, double z, int step)
    {
        fling(this, level, x, z, step, purse(), coins);
    }

    /** Works a fling a tick for a pilgrim, its coins flung from its hand as its telegraph ends; whether it is done. */
    static boolean flingTick(Pilgrim pilgrim, ServerLevel level, int ticks, @Nullable LivingEntity target, int step, List<BitingCoin> into)
    {
        if (ticks == TELEGRAPH && target != null && target.isAlive())
        {
            var purse = purse(pilgrim);
            var flung = new ArrayList<double[]>();
            for (var aim : pilgrim.aims(level, target))
                toss(pilgrim, level, handful(pilgrim, aim.getX(), aim.getZ(), step, flung), purse, AlmonerPattern.LIES, into);
        }
        return ticks >= TELEGRAPH + AFTER;
    }

    /** Flings a handful of a pilgrim's coins from a place over its hall's floor round another, the first onto it, keeping them in a list. */
    static void fling(Pilgrim pilgrim, ServerLevel level, double x, double z, int step, Vec3 purse, List<BitingCoin> into)
    {
        toss(pilgrim, level, handful(pilgrim, x, z, step, new ArrayList<>()), purse, AlmonerPattern.LIES, into);
    }

    /** Where a handful falls round a place, leaving room round the coins flung with it at others, which it joins. */
    private static List<double[]> handful(Pilgrim pilgrim, double x, double z, int step, List<double[]> flung)
    {
        var places = new ArrayList<double[]>();
        for (double[] offset : AlmonerPattern.scatter(pilgrim.getRandom().nextLong(), step))
            if (AlmonerPattern.clear(flung, x + offset[0], z + offset[1], AlmonerPattern.SPACING))
                places.add(new double[] { x + offset[0], z + offset[1] });
        flung.addAll(places);
        return places;
    }

    /** Tosses a coin from a pilgrim's purse onto each place its hall has floor at, to lie so many ticks before they snap. */
    private static void toss(Pilgrim pilgrim, ServerLevel level, List<double[]> places, Vec3 purse, int lies, List<BitingCoin> into)
    {
        var citadel = pilgrim.citadel();
        if (citadel == null)
            return;
        var random = pilgrim.getRandom();
        int order = 0;
        for (double[] at : places)
        {
            var floor = pilgrim.floorUnder(level, citadel, at[0], at[1]);
            if (floor == null)
                continue;
            var lands = new Vec3(at[0], floor.getY() + lift(level, floor), at[1]);
            boolean hidden = level.getBlockState(floor).is(ShoresContent.COIN_DRIFT);
            into.add(BitingCoin.fling(level, pilgrim, lands, purse, AlmonerPattern.flight(order++), lies, hidden));
        }
        if (order > 0)
            level.playSound(null, purse.x, purse.y, purse.z, VoidHeartSounds.ALMONER_FLING, SoundSource.HOSTILE, 1.5F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** How far over its floor's top a coin lies: on blood pooled there or a drift heaped there, not in it. */
    private static double lift(ServerLevel level, BlockPos floor)
    {
        var shape = level.getBlockState(floor).getShape(level, floor);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }

    /** Where its purse hangs from its right hand. */
    public Vec3 purse()
    {
        return purse(this);
    }

    /** Where a pilgrim's purse hangs from its right hand. */
    static Vec3 purse(Pilgrim pilgrim)
    {
        return pilgrim.inRightHand(AlmonerPattern.PURSE_AHEAD, AlmonerPattern.PURSE_RIGHT, AlmonerPattern.PURSE_UP);
    }

    private long driftSeed(ServerLevel level)
    {
        return level.getSeed() ^ dominion() * 0x632BE59BD9B4E019L;
    }

    private List<AlmonerDrifts.Heap> heaps(ServerLevel level, ShoresCitadel citadel)
    {
        if (heaps == null)
            heaps = AlmonerDrifts.heaps(citadel.hallFloor(), driftSeed(level));
        return heaps;
    }

    private static int depthAt(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.is(ShoresContent.COIN_DRIFT) ? state.getValue(CoinDriftBlock.DEPTH) : 0;
    }

    /** At each rune its drifts spread and heap to where its broken runes say, a few cells a tick from the heaps' hearts out. */
    @Override
    protected void runesBroken(ServerLevel level, ShoresCitadel citadel, int broken)
    {
        spreading.clear();
        int floor = citadel.hall()[1];
        var cursor = new BlockPos.MutableBlockPos();
        for (var cell : AlmonerDrifts.lying(citadel.hallFloor(), heaps(level, citadel), broken, driftSeed(level)))
        {
            cursor.set(cell.x(), floor, cell.z());
            if (depthAt(level, cursor) < cell.depth())
                spreading.add(cell);
        }
        if (!spreading.isEmpty())
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.ALMONER_DRIFT, SoundSource.HOSTILE, 3, 0.8F);
    }

    @Override
    protected void tickFight(ServerLevel level, ShoresCitadel citadel)
    {
        int floor = citadel.hall()[1];
        var cursor = new BlockPos.MutableBlockPos();
        for (int laid = 0; laid < DRIFT_PER_TICK && !spreading.isEmpty(); laid++)
        {
            var cell = spreading.poll();
            cursor.set(cell.x(), floor, cell.z());
            var state = level.getBlockState(cursor);
            if (!state.canBeReplaced() && !state.is(ShoresContent.COIN_DRIFT))
                continue;
            var drift = ShoresContent.COIN_DRIFT.defaultBlockState().setValue(CoinDriftBlock.DEPTH, cell.depth());
            Block.pushEntitiesUp(state, drift, level, cursor);
            level.setBlock(cursor, drift, Block.UPDATE_CLIENTS);
            buryCoins(cursor, CoinDriftBlock.height(cell.depth()) / 16.0);
            level.sendParticles(new DustParticleOptions(BitingCoin.GOLD, 0.7F), cell.x() + 0.5, floor + 0.3, cell.z() + 0.5, DRIFT_GOLD, 0.3, 0.1, 0.3, 0.02);
            if (++driftsLaid % DRIFT_SOUND_EVERY == 0)
                level.playSound(null, cell.x() + 0.5, floor, cell.z() + 0.5, VoidHeartSounds.ALMONER_DRIFT, SoundSource.HOSTILE, 1.2F,
                        1.2F + random.nextFloat() * 0.4F);
        }
    }

    /** Coins lying or about to land where a drift heaps sink into it, out of sight. */
    private void buryCoins(BlockPos cell, double top)
    {
        for (var coin : coins())
            if (!coin.isRemoved() && coin.blockPosition().equals(cell))
                coin.bury(cell.getY() + top);
    }

    /** Every drift in its hall gone, and none spreading. */
    private void clearDrifts(ServerLevel level)
    {
        spreading.clear();
        var citadel = citadel();
        if (citadel == null)
            return;
        int floor = citadel.hall()[1];
        var cursor = new BlockPos.MutableBlockPos();
        for (int[] cell : citadel.hallFloor())
        {
            cursor.set(cell[0], floor, cell[1]);
            if (level.getBlockState(cursor).is(ShoresContent.COIN_DRIFT))
                level.removeBlock(cursor, false);
        }
    }

    /** Woken, its floor is bare whatever an earlier fight left on it. */
    @Override
    public void wake(ServerLevel level)
    {
        if (!isAwake())
            clearDrifts(level);
        super.wake(level);
    }

    /** As the fight lays itself out or it falls, its coins and drifts are gone. */
    @Override
    protected void clearMoves(ServerLevel level)
    {
        for (var coin : coins)
            coin.discard();
        coins.clear();
        clearDrifts(level);
    }
}
