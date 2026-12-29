package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;

/**
 * The Tallyman, who kept the count. It marks a fighter with a count of five strokes over their head, which runs down a stroke at a time and, run out,
 * brings down the stroke across it where they stand: a heavy blow, raised for a beat first, that whoever moves in time steps out from under. Marking
 * someone already marked runs their count on. A marked player strikes their count off by standing a moment at one of the tally stones lit in its hall,
 * which then goes dark a while. As runes break, the count runs faster, it marks more often, the stones stay dark longer, and at each rune it marks every
 * fighter not yet marked. On whoever keeps to its side, and right after a mark once enough runes are broken, it brings the stroke down with no count.
 */
public class Tallyman extends Pilgrim
{
    public static final byte MARK   = 1;
    /** Brings its stroke down with no count: on whoever keeps to its side, or on whoever it fights right after a mark. */
    public static final byte STROKE = 2;

    /** How long its hand stays raised once the mark is made. */
    private static final int    AFTER       = 10;
    /** How far below a stone's stand's foot and over the stone someone may stand to strike at it. */
    private static final double STRIKE_BELOW = 1.5;
    private static final double STRIKE_ABOVE = 0.5;
    /** Motes rising off a stone being struck at, every so many ticks. */
    private static final int    GLINT_EVERY = 3;
    private static final int    GLINT       = 0x9CF6B5;

    /** Its hall's stones, in the order the plan lays them, and their stands' middles flat. */
    private @Nullable List<int[]> stones;
    private double[][]            stands = new double[0][];
    /** When each dark stone lights again. */
    private long[]                darkUntil = new long[0];
    private final List<TallyMark> marks = new ArrayList<>();
    /** Those it is about to mark. */
    private final List<Player>    marking = new ArrayList<>();
    private long                  lastMark;

    public Tallyman(EntityType<? extends Tallyman> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.TALLYMAN;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    /** Its hall's tally stones in world coordinates, or none away from its hall. */
    public List<int[]> stones()
    {
        if (stones == null)
        {
            var citadel = citadel();
            if (citadel == null)
                return List.of();
            stones = citadel.tallies();
            stands = new double[stones.size()][];
            for (int i = 0; i < stones.size(); i++)
                stands[i] = new double[] { stones.get(i)[0] + 0.5, stones.get(i)[2] + 0.5 };
            if (darkUntil.length != stones.size())
                darkUntil = new long[stones.size()];
        }
        return stones;
    }

    private BlockPos at(int stone)
    {
        int[] pos = stones().get(stone);
        return new BlockPos(pos[0], pos[1], pos[2]);
    }

    /** Which of its stones are lit now, read from the blocks. */
    private boolean[] litNow(ServerLevel level)
    {
        var all = stones();
        boolean[] lit = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++)
        {
            var state = level.getBlockState(at(i));
            lit[i] = state.is(ShoresContent.TALLY_STONE) && state.getValue(TallyStoneBlock.LIT);
        }
        return lit;
    }

    /** The count it keeps on a player, if any is running. */
    public @Nullable TallyMark markOn(Player player)
    {
        for (var mark : marks)
            if (!mark.isRemoved() && mark.marks(player))
                return mark;
        return null;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        if (!(target instanceof Player player) || level.getGameTime() - lastMark < TallymanPattern.markGap(broken()))
            return RESTING;
        marking.clear();
        for (var aim : aims(level, player))
            if (aim instanceof Player marked)
                marking.add(marked);
        return MARK;
    }

    @Override
    protected byte chooseSecond(ServerLevel level, int step, LivingEntity target)
    {
        return STROKE;
    }

    @Override
    protected byte chooseClose(ServerLevel level, LivingEntity target)
    {
        return STROKE;
    }

    /** Raises its stroke over everyone at its side, or over each it aims at with nobody there. */
    private void strokes(ServerLevel level, @Nullable LivingEntity target)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        List<? extends LivingEntity> under = fightersIn(level, citadel, false).stream().filter(this::atSide).toList();
        for (var fighter : under.isEmpty() ? aims(level, target) : under)
            marks.add(TallyMark.stroke(level, this, fighter.position()));
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (move == STROKE)
        {
            if (ticks == TELEGRAPH)
                strokes(level, target);
            return ticks >= TELEGRAPH + AFTER;
        }
        if (ticks == TELEGRAPH)
        {
            for (var player : marking)
                if (player.isAlive() && !player.isSpectator())
                    mark(level, player);
            marking.clear();
            lastMark = level.getGameTime();
        }
        return ticks >= TELEGRAPH + AFTER;
    }

    /** Marks a player, or runs their count on if it already runs. */
    public void mark(ServerLevel level, Player player)
    {
        marks.removeIf(TallyMark::isRemoved);
        var mark = markOn(player);
        if (mark != null)
            mark.hasten();
        else
            marks.add(TallyMark.mark(level, this, player));
    }

    /** At each rune, every fighter it hasn't marked is marked. */
    @Override
    protected void runesBroken(ServerLevel level, ShoresCitadel citadel, int broken)
    {
        marks.removeIf(TallyMark::isRemoved);
        for (var fighter : fightersIn(level, citadel, false))
            if (markOn(fighter) == null)
                marks.add(TallyMark.mark(level, this, fighter));
    }

    /** Dark stones light again once rested, and a marked player standing at a lit one strikes their count off there. */
    @Override
    protected void tickFight(ServerLevel level, ShoresCitadel citadel)
    {
        var all = stones();
        if (all.isEmpty())
            return;
        long now = level.getGameTime();
        for (int i = 0; i < all.size(); i++)
            if (darkUntil[i] != 0 && now >= darkUntil[i])
                relight(level, i);
        marks.removeIf(TallyMark::isRemoved);
        boolean[] lit = litNow(level);
        for (var mark : List.copyOf(marks))
        {
            if (mark.falling() || !(mark.target() instanceof Player player))
                continue;
            int stone = TallymanPattern.stoneAt(player.getX(), player.getZ(), stands, lit);
            if (stone >= 0 && !reaches(player, at(stone)))
                stone = -1;
            mark.strike(stone >= 0);
            if (stone < 0)
                continue;
            var pos = at(stone);
            if (mark.striking() >= TallymanPattern.STRIKE_TICKS)
            {
                mark.strikeOff(level, pos);
                darken(level, stone, now);
                lit[stone] = false;
            }
            else if (now % GLINT_EVERY == 0)
                level.sendParticles(new DustParticleOptions(GLINT, 0.7F), pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                        1 + mark.striking() * 3 / TallymanPattern.STRIKE_TICKS, 0.2, 0.05, 0.2, 0.01);
        }
    }

    /** Whether a player stands at a stone's height, on the floor or slab its stand rises from. */
    private static boolean reaches(Player player, BlockPos stone)
    {
        double foot = stone.getY() - ShoresCitadel.TALLY_STAND;
        return player.getY() >= foot - STRIKE_BELOW && player.getY() <= stone.getY() + STRIKE_ABOVE;
    }

    private void darken(ServerLevel level, int stone, long now)
    {
        setLit(level, stone, false);
        darkUntil[stone] = now + TallymanPattern.stoneRest(broken());
    }

    private void relight(ServerLevel level, int stone)
    {
        darkUntil[stone] = 0;
        if (setLit(level, stone, true))
        {
            var pos = at(stone);
            level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, VoidHeartSounds.TALLY_STRUCK, SoundSource.BLOCKS, 1, 0.7F);
        }
    }

    /** @return whether the stone changed */
    private boolean setLit(ServerLevel level, int stone, boolean lit)
    {
        var pos = at(stone);
        var state = level.getBlockState(pos);
        if (!state.is(ShoresContent.TALLY_STONE) || state.getValue(TallyStoneBlock.LIT) == lit)
            return false;
        level.setBlock(pos, state.setValue(TallyStoneBlock.LIT, lit), Block.UPDATE_CLIENTS);
        return true;
    }

    /** Every stone of its hall lit again. */
    public void relightAll(ServerLevel level)
    {
        for (int i = 0; i < stones().size(); i++)
        {
            darkUntil[i] = 0;
            setLit(level, i, true);
        }
    }

    /** Ends every count it keeps. */
    private void clearMarks()
    {
        for (var mark : marks)
            mark.discard();
        marks.clear();
    }

    @Override
    public void wake(ServerLevel level)
    {
        if (!isAwake())
        {
            relightAll(level);
            lastMark = level.getGameTime() - TallymanPattern.markGap(broken()) + TallymanPattern.FIRST_MARK;
        }
        super.wake(level);
    }

    /** As the fight lays itself out or it falls, its counts end and its stones all light again. */
    @Override
    protected void clearMoves(ServerLevel level)
    {
        clearMarks();
        relightAll(level);
        marking.clear();
        lastMark = 0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("dark_until", Codec.LONG_STREAM, Arrays.stream(darkUntil));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        darkUntil = input.read("dark_until", Codec.LONG_STREAM).map(LongStream::toArray).orElse(new long[0]);
        stones = null;
    }
}
