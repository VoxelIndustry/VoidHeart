package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Lamplighter, whose gift was light. Lamps on stands light its hall's floor, and it takes their light away: as each rune breaks it snuffs the one
 * lighting the most of its fighters, and between it raises its hand and snuffs the one a fighter stands by, more often as its runes go. A player kindles a
 * snuffed lamp again by standing at its stand for a few seconds. Each lamp lights less of the floor as its runes break, and burns lower at each step its
 * pattern grows. The dark it leaves does the rest, but for whoever keeps to its side: hands reach up at them out of its own shadow, lamplight or not.
 */
public class Lamplighter extends Pilgrim
{
    public static final byte SNUFF  = 1;
    /** Calls hands up out of its own shadow, all round itself, at whoever keeps to its side. */
    public static final byte CLUTCH = 2;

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
    /** The lamps it is about to snuff, one for each it aims at. */
    private final Set<Integer>    snuffing = new HashSet<>();
    private long                  lastSnuff;
    /** How long each fighter has stood in the dark, by who they are; stepping into the light forgets them. */
    private final Map<UUID, Integer> inDark = new HashMap<>();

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
        return gutter(level, target);
    }

    /** Has the lamp nearest each it aims at gutter, to be snuffed as its telegraph ends. */
    private byte gutter(ServerLevel level, LivingEntity target)
    {
        lamps();
        snuffing.clear();
        boolean[] lit = litNow(level);
        for (var aim : aims(level, target))
        {
            int lamp = LamplighterPattern.nearestLit(aim.getX(), aim.getZ(), stands, lit);
            if (lamp < 0)
                break;
            snuffing.add(lamp);
            lit[lamp] = false;
            setFlame(level, lamp, LamplighterPattern.GUTTERING);
            var pos = at(lamp);
            level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, VoidHeartSounds.LAMPLIGHTER_GUTTER, SoundSource.HOSTILE, 2, 1);
        }
        return snuffing.isEmpty() ? RESTING : SNUFF;
    }

    /** Another lamp at once, whatever the gap between two snuffings. */
    @Override
    protected byte chooseSecond(ServerLevel level, int step, LivingEntity target)
    {
        return gutter(level, target);
    }

    @Override
    protected byte chooseClose(ServerLevel level, LivingEntity target)
    {
        return CLUTCH;
    }

    /** Its own shadow stirs under it through the telegraph, then hands reach up out of it all round, lamplight or not. */
    private boolean clutchTick(ServerLevel level, int ticks)
    {
        var citadel = citadel();
        if (citadel == null)
            return true;
        if (ticks < TELEGRAPH)
        {
            double[] radii = LamplighterHands.CLUTCH_RADII;
            double radius = radii[radii.length - 1] * Math.sqrt(random.nextDouble()), angle = random.nextDouble() * Math.TAU;
            double x = getX() + Math.cos(angle) * radius, z = getZ() + Math.sin(angle) * radius;
            var floor = floorUnder(level, citadel, x, z);
            if (floor != null)
                level.sendParticles(ParticleTypes.SQUID_INK, x, floor.getY() + 0.1, z, 2, 0.25, 0.02, 0.25, 0.01);
        }
        else if (ticks == TELEGRAPH)
        {
            for (int ring = 0; ring < LamplighterHands.CLUTCH_RADII.length; ring++)
                for (double[] at : PilgrimRunes.ring(getX(), getZ(), LamplighterHands.CLUTCH_RADII[ring], LamplighterHands.CLUTCH_HANDS[ring],
                        random.nextDouble() * Math.TAU))
                {
                    var floor = floorUnder(level, citadel, at[0], at[1]);
                    if (floor != null)
                        DarkHand.raise(level, this, at[0], floor.getY(), at[1], (float) Math.toDegrees(Math.atan2(at[0] - getX(), getZ() - at[1])));
                }
        }
        return ticks >= TELEGRAPH + AFTER;
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (move == CLUTCH)
            return clutchTick(level, ticks);
        if (ticks == TELEGRAPH)
        {
            for (int lamp : snuffing)
                snuff(level, lamp);
            snuffing.clear();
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
            if (lit[i] && !snuffing.contains(i))
                setFlame(level, i, flame);
        for (int lamp : snuffing)
            lit[lamp] = false;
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
        var tending = new HashSet<UUID>();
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
                if (tends(fighter, i, pos))
                {
                    tended = true;
                    tending.add(fighter.getUUID());
                }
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
        reachForTheLingering(level, citadel, fighters, tending);
    }

    /**
     * Whoever stands in the dark past their grace has hands reach up at them, wave after wave while they stay; whoever tends a snuffed lamp stands in
     * its kindling and is let be.
     */
    private void reachForTheLingering(ServerLevel level, ShoresCitadel citadel, List<Player> fighters, Set<UUID> tending)
    {
        boolean[] lit = litNow(level);
        int broken = broken();
        var still = new HashSet<UUID>();
        for (var fighter : fighters)
        {
            if (tending.contains(fighter.getUUID()) || LamplighterPattern.lit(fighter.getX(), fighter.getZ(), stands, lit, broken))
                continue;
            still.add(fighter.getUUID());
            int ticks = inDark.merge(fighter.getUUID(), 1, Integer::sum);
            if (LamplighterHands.comes(ticks, broken))
                reachFor(level, citadel, fighter, lit, broken);
        }
        inDark.keySet().retainAll(still);
    }

    /** A wave of hands round a fighter, each on the dark floor of its hall where it falls, the first where they are heading. */
    private void reachFor(ServerLevel level, ShoresCitadel citadel, Player fighter, boolean[] lit, int broken)
    {
        double dx = fighter.getX() - fighter.xo, dz = fighter.getZ() - fighter.zo;
        var hands = LamplighterHands.wave(fighter.getX(), fighter.getZ(), dx, dz, LamplighterHands.count(broken), random.nextDouble() * Math.TAU);
        for (double[] at : hands)
        {
            if (LamplighterPattern.lit(at[0], at[1], stands, lit, broken))
                continue;
            double floor = floorUnder(level, at[0], fighter.getY(), at[1]);
            if (Double.isNaN(floor) || !citadel.inHall(at[0], floor, at[1]))
                continue;
            double toX = fighter.getX() - at[0], toZ = fighter.getZ() - at[1];
            float heading = Math.hypot(toX, toZ) < 0.3 ? fighter.getYRot() + 180 : (float) Math.toDegrees(Math.atan2(-toX, toZ));
            DarkHand.raise(level, this, at[0], floor, at[1], heading);
        }
    }

    /** The top of the floor under a place near someone's feet, or NaN where there is none or a stand or wall rises there. */
    private static double floorUnder(ServerLevel level, double x, double feet, double z)
    {
        var cursor = new BlockPos.MutableBlockPos();
        for (int y = (int) Math.floor(feet) + 1; y >= (int) Math.floor(feet) - FLOOR_BELOW; y--)
        {
            cursor.set(Math.floor(x), y, Math.floor(z));
            var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (shape.isEmpty())
                continue;
            double top = y + shape.max(Direction.Axis.Y);
            return top > feet + FLOOR_ABOVE ? Double.NaN : top;
        }
        return Double.NaN;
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

    /** How far under someone's feet a hand may rise from, and how far over them a floor may lie before it counts as a stand or a wall. */
    private static final int    FLOOR_BELOW = 3;
    private static final double FLOOR_ABOVE = 0.6;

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
        snuffing.clear();
        lastSnuff = 0;
        inDark.clear();
    }
}
