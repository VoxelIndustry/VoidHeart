package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The arteries a gathering breach runs from each of its infestations back to its flesh: each grows a column at a time from its nexus along its
 * {@link ArteryPath}, laid on the ground or floating on the water, and carries the infestation's mass home. Cut anywhere, the infestation's mass stops
 * reaching the breach until the cord has grown back over the cut and on to its end, which starts a while after the cut. A column the cord can't lie on,
 * a fence or a machine, it passes over without a block.
 */
public final class Arteries
{
    private static final Map<BlockPos, Plan> PLANS = new HashMap<>();

    private record Plan(int coreX, int coreZ, int reach, List<ArteryPath.Column> columns)
    {
    }

    private Arteries()
    {
    }

    public static void install()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLANS.clear());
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
