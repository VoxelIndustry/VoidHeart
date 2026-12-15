package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * What a sortie's rams and sappers break through: what someone built in their way, never the land itself, a block entity, the keep's own stone or what not
 * even a blast moves.
 */
public final class KeepBreaching
{
    private KeepBreaching()
    {
    }

    /** How far out from whoever it goes for a wall is looked for, and how thick it may be. */
    private static final int WALL_OUT   = 6;
    private static final int WALL_THICK = 3;

    /**
     * The outer face of the wall walling a foe in, straight out from them on the side something besieging them stands, at the foe's feet: the last block of
     * the wall before open ground, facing the open ground. Never a corner, unless the foe stands in one. Null where there is none, or where it may not be
     * broken.
     *
     * @param from where the besieger stands
     * @param breaks whether a block may be broken
     */
    public static @Nullable BlockHitResult wallOut(ServerLevel level, LivingEntity foe, Vec3 from, Predicate<BlockPos> breaks)
    {
        double dx = from.x - foe.getX();
        double dz = from.z - foe.getZ();
        var first = Math.abs(dx) >= Math.abs(dz) ? Direction.fromAxisAndDirection(Direction.Axis.X, dx >= 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE)
                : Direction.fromAxisAndDirection(Direction.Axis.Z, dz >= 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        var second = first.getAxis() == Direction.Axis.X
                ? Direction.fromAxisAndDirection(Direction.Axis.Z, dz >= 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE)
                : Direction.fromAxisAndDirection(Direction.Axis.X, dx >= 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        for (var out : new Direction[] { first, second })
        {
            var wall = wallAlong(level, foe.blockPosition(), out, breaks);
            if (wall != null)
                return new BlockHitResult(Vec3.atCenterOf(wall).relative(out, 0.5), out, wall, false);
        }
        return null;
    }

    private static @Nullable BlockPos wallAlong(ServerLevel level, BlockPos feet, Direction out, Predicate<BlockPos> breaks)
    {
        for (int step = 1; step <= WALL_OUT; step++)
        {
            var pos = feet.relative(out, step);
            if (open(level, pos))
                continue;
            // Through the wall to open ground beyond it, the last of it the face to set against
            for (int thick = 1; thick <= WALL_THICK; thick++)
            {
                var beyond = pos.relative(out, thick);
                if (open(level, beyond))
                {
                    var face = beyond.relative(out.getOpposite());
                    return breaks.test(face) ? face : null;
                }
            }
            return null;
        }
        return null;
    }

    private static boolean open(ServerLevel level, BlockPos pos)
    {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Whether a sapper's charge blows a block away. */
    public static boolean blown(ServerLevel level, BlockPos pos, BlockPos keep)
    {
        var state = level.getBlockState(pos);
        return built(level, pos, state, keep) && state.getBlock().getExplosionResistance() < KeepBalance.CHARGE_RESISTS;
    }

    /** Whether a ram batters a block down. */
    public static boolean battered(ServerLevel level, BlockPos pos, BlockPos keep)
    {
        var state = level.getBlockState(pos);
        return built(level, pos, state, keep) && state.getDestroySpeed(level, pos) <= KeepBalance.RAM_HARDEST;
    }

    /** How many of a ram's blows a block takes. */
    public static int blows(ServerLevel level, BlockPos pos)
    {
        float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
        return Math.clamp((int) Math.ceil(hardness * 2), 1, KeepBalance.RAM_MOST_HITS);
    }

    private static boolean built(ServerLevel level, BlockPos pos, BlockState state, BlockPos keep)
    {
        if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0)
            return false;
        if (Math.max(Math.abs(pos.getX() - keep.getX()), Math.abs(pos.getZ() - keep.getZ())) <= KeepPlan.REACH)
            return false;
        if (state.is(InvasionContent.KEEP_MASONRY) || state.is(InvasionContent.KEEP_PAVING))
            return false;
        return !natural(state);
    }

    /** The land as it lies: soil, stone, sand and gravel, trees. */
    static boolean natural(BlockState state)
    {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(Blocks.BEDROCK);
    }
}
