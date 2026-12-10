package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * The Lamplighter, whose gift was light. Lamps on stands light its hall's floor, and it takes their light away: as each rune breaks it snuffs the one
 * lighting the most of its fighters, and between it raises its hand and snuffs the one a fighter stands by, more often as its runes go. A player kindles a
 * snuffed lamp again by standing at its stand for a few seconds. Each lamp lights less of the floor as its runes break, and burns lower at each step its
 * pattern grows. Nothing else is its own: the dark it leaves does the rest.
 */
public class Lamplighter extends Pilgrim
{
    public static final byte SNUFF = 1;

    /** How long its hand stays raised once the lamp is out. */
    private static final int    AFTER        = 12;
    /** How much of the kindling a lamp loses each tick nobody stands at it. */
    private static final int    KINDLE_FADES = 2;
    /** Sparks at a kindling lamp's wick every so many ticks, more as it comes. */
    private static final int    SPARK_EVERY  = 4;
    private static final int    EMBER        = 0xD8F0C4;
    /** Smoke puffed out of a snuffed lamp. */
    private static final int    SMOKE        = 10;
    /** How far under a lamp its stand's foot lies, and how far below that foot and over the lamp someone may stand to kindle it. */
    private static final int    STAND_FOOT   = 2;
    private static final double KINDLE_BELOW = 1.5;
    private static final double KINDLE_ABOVE = 0.5;

    /** Its hall's lamps, in the order the plan lays them, and their stands' middles flat. */
    private @Nullable List<int[]> lamps;
    private double[][]            stands = new double[0][];
    /** How long a player has stood at each snuffed lamp. */
    private int[]                 kindling = new int[0];
    /** The lamp it is about to snuff, or -1. */
    private int                   snuffing = -1;
    private long                  lastSnuff;

    public Lamplighter(EntityType<? extends Lamplighter> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.LAMPLIGHTER;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    /** Its hall's lamps in world coordinates, the lamp on top of each stand, or none away from its hall. */
    public List<int[]> lamps()
    {
        if (lamps == null)
        {
            var citadel = citadel();
            if (citadel == null)
                return List.of();
            lamps = citadel.lamps();
            stands = new double[lamps.size()][];
            for (int i = 0; i < lamps.size(); i++)
                stands[i] = new double[] { lamps.get(i)[0] + 0.5, lamps.get(i)[2] + 0.5 };
            kindling = new int[lamps.size()];
        }
        return lamps;
    }

    /** Which of its lamps burn now, read from the blocks. */
    private boolean[] litNow(ServerLevel level)
    {
        var all = lamps();
        boolean[] lit = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++)
        {
            var state = level.getBlockState(at(i));
            lit[i] = state.is(ShoresContent.NAVE_LAMP) && NaveLampBlock.lit(state);
        }
        return lit;
    }

    private BlockPos at(int lamp)
    {
        int[] pos = lamps().get(lamp);
        return new BlockPos(pos[0], pos[1], pos[2]);
    }

    /** Whether a place in its hall lies in a lit lamp's light now. */
    public boolean inLight(ServerLevel level, double x, double z)
    {
        lamps();
        return LamplighterPattern.lit(x, z, stands, litNow(level), broken());
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        if (level.getGameTime() - lastSnuff < LamplighterPattern.snuffGap(broken()))
            return RESTING;
        lamps();
        int lamp = LamplighterPattern.nearestLit(target.getX(), target.getZ(), stands, litNow(level));
        if (lamp < 0)
            return RESTING;
        snuffing = lamp;
        setFlame(level, lamp, LamplighterPattern.GUTTERING);
        var pos = at(lamp);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, VoidHeartSounds.LAMPLIGHTER_GUTTER, SoundSource.HOSTILE, 2, 1);
        return SNUFF;
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (ticks == TELEGRAPH)
        {
            if (snuffing >= 0)
                snuff(level, snuffing);
            snuffing = -1;
            lastSnuff = level.getGameTime();
        }
        return ticks >= TELEGRAPH + AFTER;
    }

    /** As runes break, its lamps burn lower and it snuffs the one lighting the most of its fighters. */
    @Override
    protected void runesBroken(ServerLevel level, ShoresCitadel citadel, int broken)
    {
        int flame = LamplighterPattern.flame(broken);
        boolean[] lit = litNow(level);
        for (int i = 0; i < lit.length; i++)
            if (lit[i] && i != snuffing)
                setFlame(level, i, flame);
        if (snuffing >= 0)
            lit[snuffing] = false;
        var fighters = fightersIn(level, citadel, false);
        double[][] standing = new double[fighters.size()][];
        for (int i = 0; i < fighters.size(); i++)
            standing[i] = new double[] { fighters.get(i).getX(), fighters.get(i).getZ() };
        int lamp = LamplighterPattern.mostStoodBy(standing, stands, lit, broken);
        if (lamp >= 0)
            snuff(level, lamp);
    }

    /** Whoever stands at a snuffed lamp's stand kindles it, a little each tick, losing it slowly once they step away. */
    @Override
    protected void tickFight(ServerLevel level, ShoresCitadel citadel)
    {
        var all = lamps();
        if (all.isEmpty())
            return;
        var fighters = fightersIn(level, citadel, false);
        long now = level.getGameTime();
        for (int i = 0; i < all.size(); i++)
        {
            var pos = at(i);
            var state = level.getBlockState(pos);
            if (!state.is(ShoresContent.NAVE_LAMP) || state.getValue(NaveLampBlock.FLAME) != LamplighterPattern.OUT)
            {
                kindling[i] = 0;
                continue;
            }
            boolean tended = false;
            for (var fighter : fighters)
                tended |= tends(fighter, i, pos);
            kindling[i] = tended ? kindling[i] + 1 : Math.max(0, kindling[i] - KINDLE_FADES);
            if (kindling[i] >= LamplighterPattern.KINDLE_TICKS)
            {
                kindling[i] = 0;
                setFlame(level, i, LamplighterPattern.flame(broken()));
                level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, VoidHeartSounds.LAMPLIGHTER_KINDLE, SoundSource.BLOCKS, 2, 1);
                level.sendParticles(new DustParticleOptions(EMBER, 0.8F), pos.getX() + 0.5, pos.getY() + NaveLampBlock.WICK + 0.2, pos.getZ() + 0.5, 8, 0.12, 0.1,
                        0.12, 0.02);
            }
            else if (tended && now % SPARK_EVERY == 0)
            {
                int sparks = 1 + kindling[i] * 3 / LamplighterPattern.KINDLE_TICKS;
                level.sendParticles(new DustParticleOptions(EMBER, 0.6F), pos.getX() + 0.5, pos.getY() + NaveLampBlock.WICK + 0.1, pos.getZ() + 0.5, sparks, 0.06,
                        0.04, 0.06, 0.01);
            }
        }
    }

    /** Whether a player stands at a lamp's stand, near enough and on the floor or slab it rises from. */
    private boolean tends(Player player, int lamp, BlockPos pos)
    {
        double foot = pos.getY() - STAND_FOOT;
        return LamplighterPattern.atStand(player.getX(), player.getZ(), stands[lamp]) && player.getY() >= foot - KINDLE_BELOW
               && player.getY() <= pos.getY() + KINDLE_ABOVE;
    }

    private void snuff(ServerLevel level, int lamp)
    {
        var pos = at(lamp);
        if (!level.getBlockState(pos).is(ShoresContent.NAVE_LAMP))
            return;
        setFlame(level, lamp, LamplighterPattern.OUT);
        kindling[lamp] = 0;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + NaveLampBlock.WICK + 0.4, pos.getZ() + 0.5, SMOKE, 0.12, 0.15, 0.12,
                0.01);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, VoidHeartSounds.LAMPLIGHTER_SNUFF, SoundSource.HOSTILE, 3, 1);
    }

    private void setFlame(ServerLevel level, int lamp, int flame)
    {
        var pos = at(lamp);
        BlockState state = level.getBlockState(pos);
        if (state.is(ShoresContent.NAVE_LAMP) && state.getValue(NaveLampBlock.FLAME) != flame)
            level.setBlock(pos, state.setValue(NaveLampBlock.FLAME, flame), Block.UPDATE_CLIENTS);
    }

    /** Snuffs the lamp nearest a place, for review. */
    public void snuffNear(ServerLevel level, double x, double z)
    {
        lamps();
        int lamp = LamplighterPattern.nearestLit(x, z, stands, litNow(level));
        if (lamp >= 0)
            snuff(level, lamp);
    }

    /** Every lamp of its hall lit full again. */
    public void kindleAll(ServerLevel level)
    {
        for (int i = 0; i < lamps().size(); i++)
            setFlame(level, i, LamplighterPattern.FULL);
        Arrays.fill(kindling, 0);
    }

    @Override
    public void wake(ServerLevel level)
    {
        if (!isAwake())
        {
            kindleAll(level);
            lastSnuff = level.getGameTime();
        }
        super.wake(level);
    }

    /** As the fight lays itself out or it falls, its lamps all burn again. */
    @Override
    protected void clearMoves(ServerLevel level)
    {
        kindleAll(level);
        snuffing = -1;
        lastSnuff = 0;
    }
}
