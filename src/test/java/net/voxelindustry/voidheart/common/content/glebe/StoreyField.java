package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

import java.util.function.BiPredicate;

/**
 * A made-up plot with room for every habit, for tests of what they give each other: soil three deep under {@link #SURFACE}, a carpet's or stalk's foot on
 * it, a canopy two over that, and creepers on the stalks of the glebe growing there. Its feeds are met where {@link #feed} says, everywhere by default.
 */
class StoreyField implements GlebeGround
{
    static final int SURFACE = 65;
    static final int SOIL    = SURFACE - 1;
    static final int LEAVES  = SURFACE + LevelGlebeGround.CANOPY_HEIGHT - 1;

    final Glebe           glebe;
    final int             width;
    final int             depth;
    final LongOpenHashSet stone = new LongOpenHashSet();
    BiPredicate<Long, Allele> feed = (position, allele) -> true;

    StoreyField(Glebe glebe, int width, int depth)
    {
        this.glebe = glebe;
        this.width = width;
        this.depth = depth;
    }

    static long at(int x, int y, int z)
    {
        return BlockPos.asLong(x, y, z);
    }

    @Override
    public boolean holds(long position, Allele habit, int lineage)
    {
        int x = BlockPos.getX(position);
        int y = BlockPos.getY(position);
        int z = BlockPos.getZ(position);
        if (x < 0 || z < 0 || x >= width || z >= depth || stone.contains(position))
            return false;
        return switch (habit.kind())
        {
            case CARPET -> y == SURFACE;
            case ROOT -> y <= SOIL && y > SOIL - LevelGlebeGround.ROOT_DEPTH;
            case CANOPY -> y == LEAVES;
            case STALK -> y == SURFACE || y > SURFACE && y < SURFACE + LevelGlebeGround.STALK_HEIGHT && stalk(at(x, y - 1, z), lineage);
            case CREEPER -> stalk(at(x + 1, y, z), lineage) || stalk(at(x - 1, y, z), lineage) || stalk(at(x, y, z + 1), lineage) || stalk(at(x, y, z - 1), lineage);
            default -> false;
        };
    }

    private boolean stalk(long position, int lineage)
    {
        var cell = glebe.cell(position);
        return cell != null && glebe.planting(cell.planting()).genome().expressed(Locus.HABIT) == Allele.STALK;
    }

    @Override
    public boolean barred(long from, long to)
    {
        return false;
    }

    @Override
    public boolean fed(long position, Allele allele)
    {
        return feed.test(position, allele);
    }

    /** Every lineage of the plot is one planter's. */
    @Override
    public boolean sameSide(int lineage, int other)
    {
        return true;
    }
}
