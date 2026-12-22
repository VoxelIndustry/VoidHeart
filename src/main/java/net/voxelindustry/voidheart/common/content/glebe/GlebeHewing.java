package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/** How invaders beat a glebe down. A cell they strike falls back to a sprout rather than dying, so the glebe grows back wherever it is left alone. */
public final class GlebeHewing
{
    private static final int   SCRAPS = 14;
    /** How far under something rolling over a glebe the ground it crushes lies, a root being a block of it. */
    private static final double UNDERFOOT = 0.5;

    private GlebeHewing()
    {
    }

    /** Beats a cell down to a sprout in a spray of leaves; false when nothing past sprouting stands there. */
    public static boolean hew(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!GlebeState.get(level).hew(level, pos))
            return false;
        // A root's leaves stand on it
        double height = state.is(GlebeContent.GLEBE_ROOT) ? 1.2 : 0.4;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5, SCRAPS, 0.3, 0.2, 0.3, 0.08);
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_BREAK, SoundSource.BLOCKS, 0.9F, 0.7F + level.getRandom().nextFloat() * 0.2F);
        return true;
    }

    /** Beats down every cell something heavy rolls over or through, a stalk to its top. */
    public static void crush(ServerLevel level, AABB body)
    {
        for (var pos : BlockPos.betweenClosed(Mth.floor(body.minX), Mth.floor(body.minY - UNDERFOOT), Mth.floor(body.minZ),
                Mth.floor(body.maxX), Mth.floor(body.maxY), Mth.floor(body.maxZ)))
        {
            if (!GlebeContent.isCell(level.getBlockState(pos)))
                continue;
            var cell = pos.mutable();
            hew(level, cell.immutable());
            while (level.getBlockState(cell).is(GlebeContent.GLEBE_STALK) && level.getBlockState(cell.move(0, 1, 0)).is(GlebeContent.GLEBE_STALK))
                hew(level, cell.immutable());
        }
    }

    /**
     * The Armed head nearest a point within a reach of it, or null.
     *
     * @param striker one that struck and so is spent, which counts as a head until it is hewn
     * @param passed  heads to leave out
     */
    public static @Nullable BlockPos nearestHead(ServerLevel level, Vec3 from, double reach, @Nullable BlockPos striker, Set<BlockPos> passed)
    {
        var glebe = GlebeState.get(level).glebe();
        BlockPos nearest = null;
        double best = reach * reach;
        if (striker != null && !passed.contains(striker) && stands(level, striker) && Vec3.atCenterOf(striker).distanceToSqr(from) <= best)
        {
            nearest = striker;
            best = Vec3.atCenterOf(striker).distanceToSqr(from);
        }
        for (var planting : glebe.plantings())
        {
            if (planting.genome().expressed(Locus.YIELD) != Allele.ARMED)
                continue;
            for (long head : glebe.heads(planting.id()))
            {
                var pos = BlockPos.of(head);
                double distance = Vec3.atCenterOf(pos).distanceToSqr(from);
                if (distance < best && !passed.contains(pos))
                {
                    nearest = pos;
                    best = distance;
                }
            }
        }
        return nearest;
    }

    /** Whether an Armed cell past sprouting stands at the position, a head or a spent one, for a blow to beat down. */
    public static boolean stands(ServerLevel level, BlockPos pos)
    {
        var glebe = GlebeState.get(level).glebe();
        var cell = glebe.cell(pos.asLong());
        return cell != null && cell.stage() != Glebe.Stage.SPROUT && glebe.planting(cell.planting()).genome().expressed(Locus.YIELD) == Allele.ARMED;
    }

    /** Whether a blow from a point reaches the cell with nothing solid between, but the thickets its root raised. */
    public static boolean within(ServerLevel level, Vec3 eye, BlockPos pos, double reach)
    {
        if (new AABB(pos).distanceToSqr(eye) > reach * reach)
            return false;
        var hit = GlebeStrikes.sight(level, eye, Vec3.atCenterOf(pos));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }
}
