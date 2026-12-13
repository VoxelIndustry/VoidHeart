package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The arteries a gathering breach runs from each of its infestations back to its flesh: each grows a column at a time from its nexus along its
 * {@link ArteryPath}, laid on the ground or floating on the water, and carries the infestation's mass home. Cut anywhere, the infestation's mass stops
 * reaching the breach until the cord has grown back over the cut and on to its end, which starts a while after the cut. A column the cord can't lie on,
 * a fence or a machine, it passes over without a block. Where the land steps between two lengths, the lower one's arm climbs the step's face and
 * drapes hang the cord down the rest of a taller one ({@link #join}).
 */
public final class Arteries
{
    private static final Map<BlockPos, Plan> PLANS = new HashMap<>();
    // The nexuses whose whole cords have been joined over their steps since the server started
    private static final Set<BlockPos> SETTLED = new HashSet<>();

    private record Plan(int coreX, int coreZ, int reach, List<ArteryPath.Column> columns)
    {
    }

    private Arteries()
    {
    }

    public static void install()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            PLANS.clear();
            SETTLED.clear();
        });
    }

    /**
     * The breach an infestation carries for, if it is gathering and so runs arteries.
     */
    private static @Nullable Breach gathering(ServerLevel level, InfestationState.Infestation infestation)
    {
        var breach = BreachState.get(level).breach(infestation.node());
        if (breach == null || !breach.isFormed() || !breach.stage().atLeast(HarvestStage.GATHERING))
            return null;
        return breach;
    }

    /**
     * Its artery's columns, from beside its nexus to the edge of its breach's flesh.
     */
    public static List<ArteryPath.Column> path(Breach breach, InfestationState.Infestation infestation)
    {
        int reach = BreachGrowth.reach(breach.ribs());
        var plan = PLANS.get(infestation.nexus());
        if (plan == null || plan.coreX() != breach.x() || plan.coreZ() != breach.z() || plan.reach() != reach)
        {
            var nexus = infestation.nexus();
            plan = new Plan(breach.x(), breach.z(), reach, ArteryPath.plan(nexus.getX(), nexus.getZ(), breach.x(), breach.z(), reach,
                    nexus.asLong() * 0x9E3779B97F4A7C15L ^ breach.seed()));
            PLANS.put(infestation.nexus(), plan);
        }
        return plan.columns();
    }

    /**
     * Grows an infestation's artery a column, or all it can at once if hurried. Called by its nexus each tick.
     */
    static void grow(ServerLevel level, InfestationState.Infestation infestation, boolean hurry)
    {
        var breach = gathering(level, infestation);
        if (breach == null)
            return;
        long now = level.getGameTime();
        if (infestation.isCut() && now < infestation.cutAt() + InvasionBalance.ARTERY_REGROW_TICKS && !hurry)
            return;
        var path = path(breach, infestation);
        if (infestation.artery() >= path.size())
        {
            if (infestation.isCut())
                heal(level, infestation);
            // A cord grown whole before it climbed steps, or while the ground beside a step was unloaded, is settled over them once its ground is in
            if (now % InvasionBalance.ARTERY_TICKS == 0 && !SETTLED.contains(infestation.nexus()) && settle(level, path))
                SETTLED.add(infestation.nexus());
            return;
        }
        if (!hurry && now % InvasionBalance.ARTERY_TICKS != 0)
            return;
        int laid = infestation.artery();
        int placed = 0;
        while (laid < path.size() && (hurry || placed == 0))
        {
            var column = path.get(laid);
            if (!level.isLoaded(new BlockPos(column.x(), infestation.nexus().getY(), column.z())))
                break;
            // Grown back over a cut, the length past it still lies there and is passed at once
            if (lay(level, infestation, path, laid))
                placed++;
            if (laid > 0)
                join(level, path.get(laid - 1), path.get(laid));
            laid++;
        }
        if (laid != infestation.artery())
        {
            infestation.setArtery(laid);
            InfestationState.get(level).changed();
        }
        if (laid >= path.size() && infestation.isCut())
            heal(level, infestation);
    }

    /**
     * Joins every pair of lengths along a whole cord over the steps between them.
     *
     * @return whether all its ground was loaded, so every pair was joined
     */
    private static boolean settle(ServerLevel level, List<ArteryPath.Column> path)
    {
        for (var column : path)
            if (!level.isLoaded(new BlockPos(column.x(), level.getMinY(), column.z())))
                return false;
        for (int i = 1; i < path.size(); i++)
            join(level, path.get(i - 1), path.get(i));
        return true;
    }

    private static void heal(ServerLevel level, InfestationState.Infestation infestation)
    {
        infestation.heal();
        InfestationState.get(level).changed();
    }

    /**
     * Lays a column of the cord on the ground or water there, coming in from the column before it and flowing on to the next.
     *
     * @return whether a block was laid, rather than found already lying there or passed over
     */
    private static boolean lay(ServerLevel level, InfestationState.Infestation infestation, List<ArteryPath.Column> path, int index)
    {
        var column = path.get(index);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.x(), column.z());
        var pos = new BlockPos(column.x(), top, column.z());
        var state = level.getBlockState(pos);
        // Already lying there, or on the column under the surface where a block went over it since
        if (state.is(InvasionContent.BREACH_ARTERY) || level.getBlockState(pos.below()).is(InvasionContent.BREACH_ARTERY))
            return false;
        if (!state.canBeReplaced() || !state.getFluidState().isEmpty() || state.hasBlockEntity())
            return false;
        var artery = (BreachArteryBlock) InvasionContent.BREACH_ARTERY;
        var laid = artery.laid(from(infestation, path, index), flow(infestation, path, index), false);
        if (!laid.canSurvive(level, pos))
            return false;
        level.setBlock(pos, laid, 2);
        return true;
    }

    /**
     * Where the land steps between two lengths lying side by side, the cord goes down the step's face: the lower length's arm toward the higher climbs
     * it, and drapes hang in the lower column against it up to the ledge the higher one lies on.
     */
    private static void join(ServerLevel level, ArteryPath.Column before, ArteryPath.Column after)
    {
        int yBefore = lying(level, before), yAfter = lying(level, after);
        if (yBefore == NONE || yAfter == NONE)
            return;
        // Level again, the land under one of them dug or built since, neither climbs to the other any more
        if (yBefore == yAfter)
        {
            unclimb(level, before, yBefore, BreachArteryBlock.CLIMBS_FLOW, ArteryPath.side(before, after));
            unclimb(level, after, yAfter, BreachArteryBlock.CLIMBS_FROM, ArteryPath.side(after, before));
            return;
        }
        boolean afterLower = yAfter < yBefore;
        var lower = afterLower ? after : before;
        var higher = afterLower ? before : after;
        int low = Math.min(yBefore, yAfter), high = Math.max(yBefore, yAfter);
        // The higher one's arm only ever lies on its ledge, whichever way the step stood before
        unclimb(level, higher, high, afterLower ? BreachArteryBlock.CLIMBS_FLOW : BreachArteryBlock.CLIMBS_FROM, ArteryPath.side(higher, lower));
        var pos = new BlockPos(lower.x(), low, lower.z());
        var state = level.getBlockState(pos);
        // The lower one's arm to the other: its from if it is the later of the two, else its flow
        var climbs = afterLower ? BreachArteryBlock.CLIMBS_FROM : BreachArteryBlock.CLIMBS_FLOW;
        if (!state.getValue(climbs))
            level.setBlock(pos, state.setValue(climbs, true), 2);
        var side = ArteryPath.side(lower, higher);
        var hangs = BreachArteryDrapeBlock.SIDES.get(side);
        // A step grown shorter leaves no drape hanging over its ledge
        dropDrapes(level, lower, high, side);
        for (int y = low + 1; y < high; y++)
        {
            var at = new BlockPos(lower.x(), y, lower.z());
            var there = level.getBlockState(at);
            if (there.is(InvasionContent.BREACH_ARTERY_DRAPE))
            {
                if (!there.getValue(hangs))
                    level.setBlock(at, there.setValue(hangs, true), 2);
                continue;
            }
            // Whatever stands in the way, a plant aside, the cord hangs behind it
            if (!there.canBeReplaced() || !there.getFluidState().isEmpty() || there.hasBlockEntity())
                continue;
            level.setBlock(at, InvasionContent.BREACH_ARTERY_DRAPE.defaultBlockState().setValue(hangs, true), 2);
        }
    }

    /**
     * A length's arm to a side no longer climbs, and the drapes over it no longer hang against that side.
     */
    private static void unclimb(ServerLevel level, ArteryPath.Column column, int y, BooleanProperty climbs,
            ArterySide side)
    {
        var pos = new BlockPos(column.x(), y, column.z());
        var state = level.getBlockState(pos);
        if (state.is(InvasionContent.BREACH_ARTERY) && state.getValue(climbs))
            level.setBlock(pos, state.setValue(climbs, false), 2);
        dropDrapes(level, column, y + 1, side);
    }

    /**
     * Takes a side off the drapes stacked in a column from a height up, and those left hanging against nothing.
     */
    private static void dropDrapes(ServerLevel level, ArteryPath.Column column, int from, ArterySide side)
    {
        var hangs = BreachArteryDrapeBlock.SIDES.get(side);
        for (int y = from; ; y++)
        {
            var at = new BlockPos(column.x(), y, column.z());
            var there = level.getBlockState(at);
            if (!there.is(InvasionContent.BREACH_ARTERY_DRAPE))
                return;
            if (!there.getValue(hangs))
                continue;
            var left = there.setValue(hangs, false);
            boolean any = false;
            for (var property : BreachArteryDrapeBlock.SIDES.values())
                any |= left.getValue(property);
            level.setBlock(at, any ? left : Blocks.AIR.defaultBlockState(), any ? 2 : 3);
        }
    }

    private static final int NONE = Integer.MIN_VALUE;

    /**
     * The height a length of the cord lies at in a column, or {@link #NONE} where none does.
     */
    private static int lying(ServerLevel level, ArteryPath.Column column)
    {
        if (!level.isLoaded(new BlockPos(column.x(), level.getMinY(), column.z())))
            return NONE;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.x(), column.z());
        for (int y = top; y >= top - 1; y--)
            if (level.getBlockState(new BlockPos(column.x(), y, column.z())).is(InvasionContent.BREACH_ARTERY))
                return y;
        return NONE;
    }

    private static ArterySide from(InfestationState.Infestation infestation, List<ArteryPath.Column> path, int index)
    {
        var column = path.get(index);
        int px, pz;
        if (index == 0)
        {
            px = infestation.nexus().getX();
            pz = infestation.nexus().getZ();
        }
        else
        {
            px = path.get(index - 1).x();
            pz = path.get(index - 1).z();
        }
        return side(px - column.x(), pz - column.z());
    }

    private static ArterySide flow(InfestationState.Infestation infestation, List<ArteryPath.Column> path, int index)
    {
        var column = path.get(index);
        if (index + 1 < path.size())
            return side(path.get(index + 1).x() - column.x(), path.get(index + 1).z() - column.z());
        // The last flows on into the flesh, the way it came: from the column before, or from the nexus for a cord one column long
        int bx = index == 0 ? infestation.nexus().getX() : path.get(index - 1).x();
        int bz = index == 0 ? infestation.nexus().getZ() : path.get(index - 1).z();
        return side(column.x() - bx, column.z() - bz);
    }

    private static ArterySide side(int dx, int dz)
    {
        return ArterySide.of(dx, dz);
    }

    /**
     * The artery lying at a spot is gone: every infestation whose cord ran through it stops feeding its breach until the cord grows back over the cut.
     */
    static void cut(ServerLevel level, BlockPos pos)
    {
        for (var infestation : InfestationState.get(level).all())
        {
            var breach = gathering(level, infestation);
            if (breach == null)
                continue;
            int index = path(breach, infestation).indexOf(new ArteryPath.Column(pos.getX(), pos.getZ()));
            if (index < 0 || index >= infestation.artery())
                continue;
            infestation.cut(index, level.getGameTime());
            InfestationState.get(level).changed();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.2,
                    pos.getZ() + 0.5, 30, 0.3, 0.1, 0.3, 0.25);
            level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.2F, 0.6F);
        }
    }

    /**
     * Whether a live, gathering infestation's cord runs through a spot's column, so a length lying there is kept.
     */
    static boolean carried(ServerLevel level, BlockPos pos)
    {
        var column = new ArteryPath.Column(pos.getX(), pos.getZ());
        for (var infestation : InfestationState.get(level).all())
        {
            var breach = gathering(level, infestation);
            if (breach != null && path(breach, infestation).contains(column))
                return true;
        }
        return false;
    }

    /**
     * Grows every artery of a breach whole at once where its ground is loaded, for review.
     */
    public static void hurry(ServerLevel level, long node)
    {
        for (var infestation : InfestationState.get(level).all())
            if (infestation.node() == node)
                grow(level, infestation, true);
    }
}
