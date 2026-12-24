package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

import java.util.function.BiPredicate;
import java.util.function.LongPredicate;

/**
 * A made-up field for tests and the preview: flat ground at {@link #GROUND}, cells standing on it from {@code (0, 0)} to {@code (width, depth)}, with salted
 * blocks no strain crosses and a feed rule per position.
 */
class GlebeField implements GlebeGround
{
    static final int GROUND = 64;
    static final int SURFACE = GROUND + 1;

    final int                               width;
    final int                               depth;
    final LongOpenHashSet                   salted = new LongOpenHashSet();
    BiPredicate<Long, Allele> feed = (position, allele) -> true;
    BiPredicate<Long, Allele> quicken = (position, allele) -> false;
    BiPredicate<Long, Pressure> marks = (position, pressure) -> false;
    LongPredicate walls = position -> false;

    GlebeField(int width, int depth)
    {
        this.width = width;
        this.depth = depth;
    }

    static long at(int x, int z)
    {
        return BlockPos.asLong(x, SURFACE, z);
    }

    void salt(int x, int z)
    {
        salted.add(at(x, z));
    }

    int area()
    {
        return width * depth;
    }

    @Override
    public boolean holds(long position, Allele habit, int lineage)
    {
        int x = BlockPos.getX(position);
        int z = BlockPos.getZ(position);
        if (habit == Allele.CREEPER && !walls.test(position))
            return false;
        return BlockPos.getY(position) == SURFACE && x >= 0 && z >= 0 && x < width && z < depth && !salted.contains(position);
    }

    @Override
    public boolean barred(long from, long to)
    {
        int x0 = BlockPos.getX(from);
        int z0 = BlockPos.getZ(from);
        int dx = BlockPos.getX(to) - x0;
        int dz = BlockPos.getZ(to) - z0;
        int steps = Math.max(Math.abs(dx), Math.abs(dz)) * 2;
        for (int step = 1; step < steps; step++)
        {
            if (salted.contains(at(Math.round(x0 + dx * step / (float) steps), Math.round(z0 + dz * step / (float) steps))))
                return true;
        }
        return false;
    }

    @Override
    public boolean fed(long position, Allele allele)
    {
        return feed.test(position, allele);
    }

    @Override
    public boolean marked(long position, Pressure pressure)
    {
        return marks.test(position, pressure);
    }

    @Override
    public double quickening(long position, Allele allele)
    {
        return quicken.test(position, allele) ? GlebeBalance.VOID_QUICKENING : 0;
    }
}
