package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The Weeper, whose gift was black blood. It weeps onto places it marks round whoever it fights, where the blood falls and pools, and sweeps veils of
 * blood down its hall with a gap or two to pass through. Each rune it loses floods more of its hall's floor, from the walls in, until only the dais and the
 * raised slabs are dry. Whoever keeps to its side it drives off by weeping all round itself.
 */
public class Weeper extends Pilgrim
{
    public static final byte WEEP  = 1;
    public static final byte SWEEP = 2;
    /** Weeps onto the floor all round itself, on whoever keeps to its side. */
    public static final byte POUR  = 3;

    /** How far round it the tears of a pour fall, how many, and how long it takes: they spread from its telegraph's start, so they fall soon after it. */
    private static final double POUR_RADIUS = 2.4;
    private static final int    POUR_TEARS  = 7;

    /** How many places it weeps onto, and how many more for each step its pattern has grown. */
    public static final int    TEARS          = 3;
    public static final int    TEARS_PER_STEP = 2;
    /** How far from whoever it fights the other places fall, at most. */
    public static final double  SPREAD        = 4.5;
    /** How long its hand stays raised once the tears are marked or the veil falls. */
    private static final int    AFTER         = 12;
    /** How likely it turns to its other move rather than repeating the last. */
    private static final float  SWITCH        = 0.7F;
    /** With its pattern grown fully, a second veil follows the first this long after. */
    public static final int     SECOND_AFTER  = 40;
    /** How many cells of its floor the flood reaches a tick as it creeps to where its runes say. */
    private static final int    FLOOD_PER_TICK = 24;
    private static final int    FLOOD_SOUND_EVERY = 30;

    private byte        lastMove = SWEEP;
    private double      sweepFromZ;
    private boolean     sweepSouth;
    private @Nullable List<int[]> floodOrder;
    private int         floodLaid;
    private int         floodTarget;

    public Weeper(EntityType<? extends Weeper> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.WEEPER;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        byte other = lastMove == WEEP ? SWEEP : WEEP;
        lastMove = random.nextFloat() < SWITCH ? other : lastMove;
        if (lastMove == SWEEP)
            aimSweep(target);
        return lastMove;
    }

    /** Its other move, so a veil and tears come together. */
    @Override
    protected byte chooseSecond(ServerLevel level, int step, LivingEntity target)
    {
        lastMove = lastMove == WEEP ? SWEEP : WEEP;
        if (lastMove == SWEEP)
            aimSweep(target);
        return lastMove;
    }

    @Override
    protected byte chooseClose(ServerLevel level, LivingEntity target)
    {
        return POUR;
    }

    /** From where it hangs, down the hall toward whoever it fights. */
    private void aimSweep(LivingEntity target)
    {
        sweepFromZ = getZ();
        sweepSouth = target.getZ() >= getZ();
    }

    /** Marks the floor under it and all round it, where its tears will fall. */
    private void pour(ServerLevel level)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        var under = floorUnder(level, citadel, getX(), getZ());
        if (under != null)
            WeeperTear.mark(level, this, under);
        for (double[] at : PilgrimRunes.ring(getX(), getZ(), POUR_RADIUS, POUR_TEARS, random.nextDouble() * Math.TAU))
        {
            var spot = floorUnder(level, citadel, at[0], at[1]);
            if (spot != null)
                WeeperTear.mark(level, this, spot);
        }
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WEEPER_WEEP, SoundSource.HOSTILE, 3, 0.8F);
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (move == POUR)
        {
            if (ticks == 1)
                pour(level);
            return ticks >= TELEGRAPH + AFTER;
        }
        int step = PilgrimRunes.step(broken());
        if (move == WEEP)
            return weepTick(this, level, ticks, target, step);
        return sweepTick(this, level, ticks, sweepFromZ, sweepSouth, step);
    }

    /** Works a weep a tick for a pilgrim, its tears marked as its telegraph ends; whether it is done. */
    static boolean weepTick(Pilgrim pilgrim, ServerLevel level, int ticks, @Nullable LivingEntity target, int step)
    {
        if (ticks == TELEGRAPH)
            weep(pilgrim, level, target, step);
        return ticks >= TELEGRAPH + AFTER;
    }

    /** Works a sweep a tick for a pilgrim, from where it hung down its hall toward one end, its veils falling in turn; whether it is done. */
    static boolean sweepTick(Pilgrim pilgrim, ServerLevel level, int ticks, double fromZ, boolean south, int step)
    {
        int veils = veils(step);
        if (ticks == TELEGRAPH || veils > 1 && ticks == TELEGRAPH + SECOND_AFTER)
            veil(pilgrim, level, fromZ, south, step);
        return ticks >= TELEGRAPH + (veils - 1) * SECOND_AFTER + AFTER;
    }

    /** How many veils follow one another down its hall in a sweep, as its pattern grows. */
    private static int veils(int step)
    {
        return step >= 2 ? 2 : 1;
    }

    /** Sweeps a veil of blood down a pilgrim's hall, with two wide gaps at first, then two narrow ones, then one. */
    private static void veil(Pilgrim pilgrim, ServerLevel level, double fromZ, boolean south, int step)
    {
        var citadel = pilgrim.citadel();
        if (citadel == null)
            return;
        int[] hall = citadel.hall();
        int gaps = WeeperPattern.gaps(new java.util.Random(pilgrim.getRandom().nextLong()), hall[3] - hall[0] + 1, step >= 2 ? 1 : 2, step == 0 ? 3 : 2);
        WeeperSweep.sweep(level, pilgrim, citadel, fromZ, south, gaps);
        level.playSound(null, pilgrim.getX(), pilgrim.getY(), pilgrim.getZ(), VoidHeartSounds.WEEPER_SWEEP, SoundSource.HOSTILE, 3, 0.8F);
    }

    @Override
    protected void runesBroken(ServerLevel level, ShoresCitadel citadel, int broken)
    {
        floodTarget = WeeperPattern.flooded(floodOrder(level, citadel).size(), broken);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WEEPER_FLOOD, SoundSource.HOSTILE, 3, 1);
    }

    /** The flood creeps on over the floor to where its broken runes say, a few cells a tick. */
    @Override
    protected void tickFight(ServerLevel level, ShoresCitadel citadel)
    {
        if (floodTarget == 0 && broken() > 0)
            floodTarget = WeeperPattern.flooded(floodOrder(level, citadel).size(), broken());
        if (floodLaid >= floodTarget)
            return;
        var order = floodOrder(level, citadel);
        var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
        int floor = citadel.hall()[1];
        var cursor = new BlockPos.MutableBlockPos();
        for (int laid = 0; laid < FLOOD_PER_TICK && floodLaid < Math.min(floodTarget, order.size()); laid++)
        {
            int[] cell = order.get(floodLaid++);
            cursor.set(cell[0], floor, cell[1]);
            var existing = level.getBlockState(cursor);
            if (existing.is(ShoresContent.BLACK_BLOOD_POOL) ? !existing.getValue(BlackBloodPoolBlock.SPILLED) : !existing.canBeReplaced())
                continue;
            var state = pool.placed(level, cursor);
            if (state != null)
                level.setBlock(cursor, state, BlackBloodPoolBlock.UPDATE_ALL);
        }
        if (level.getGameTime() % FLOOD_SOUND_EVERY == 0)
        {
            int[] cell = order.get(Math.max(0, floodLaid - 1));
            level.playSound(null, cell[0] + 0.5, floor, cell[1] + 0.5, VoidHeartSounds.WEEPER_FLOOD, SoundSource.HOSTILE, 2, 0.9F + random.nextFloat() * 0.2F);
        }
    }

    private List<int[]> floodOrder(ServerLevel level, ShoresCitadel citadel)
    {
        if (floodOrder == null)
            floodOrder = WeeperPattern.floodOrder(citadel.hallFloor(), citadel.axis(), level.getSeed() ^ dominion() * 0x5DEECE66DL);
        return floodOrder;
    }

    /** Marks a place under each a pilgrim aims at and others round them and the rest in its hall, where its tears will fall. */
    private static void weep(Pilgrim pilgrim, ServerLevel level, @Nullable LivingEntity target, int step)
    {
        var citadel = pilgrim.citadel();
        if (citadel == null)
            return;
        var fighters = pilgrim.fightersIn(level, citadel, false);
        if (target == null && fighters.isEmpty())
            return;
        var random = pilgrim.getRandom();
        var aims = pilgrim.aims(level, target);
        int count = TEARS + TEARS_PER_STEP * (step + Math.max(0, aims.size() - 1));
        int laid = 0;
        for (var aim : aims)
        {
            var under = pilgrim.floorUnder(level, citadel, aim.getX(), aim.getZ());
            if (under != null)
            {
                WeeperTear.mark(level, pilgrim, under);
                laid++;
            }
        }
        for (int tries = 0; laid < count && tries < count * 6; tries++)
        {
            LivingEntity near = fighters.isEmpty() ? target : fighters.get(random.nextInt(fighters.size()));
            if (near == null)
                break;
            double angle = random.nextDouble() * Math.PI * 2;
            double reach = 1.5 + random.nextDouble() * (SPREAD - 1.5);
            var spot = pilgrim.floorUnder(level, citadel, near.getX() + Math.cos(angle) * reach, near.getZ() + Math.sin(angle) * reach);
            if (spot == null || !level.getEntitiesOfClass(WeeperTear.class, new AABB(spot).inflate(WeeperTear.RADIUS)).isEmpty())
                continue;
            WeeperTear.mark(level, pilgrim, spot);
            laid++;
        }
        level.playSound(null, pilgrim.getX(), pilgrim.getY(), pilgrim.getZ(), VoidHeartSounds.WEEPER_WEEP, SoundSource.HOSTILE, 3, 1);
    }

    /** Puts away the tears and veils a pilgrim left in its hall. */
    static void clearTears(ServerLevel level, ShoresCitadel citadel)
    {
        int[] hall = citadel.hall();
        var box = new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
        level.getEntitiesOfClass(WeeperTear.class, box).forEach(WeeperTear::discard);
        level.getEntitiesOfClass(WeeperSweep.class, box.inflate(1)).forEach(WeeperSweep::discard);
    }

    @Override
    protected void clearMoves(ServerLevel level)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        clearTears(level, citadel);
        floodLaid = 0;
        floodTarget = 0;
        lastMove = SWEEP;
    }
}
