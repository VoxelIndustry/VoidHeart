package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;

/** A level's ground as a body of one size walks it, dry-shod. */
public final class LevelGround implements Ground
{
    private static final double HAIR = 1e-4;

    private final ServerLevel level;
    private final double      half, tall;
    private       boolean     strayed;

    public LevelGround(ServerLevel level, EntityDimensions body)
    {
        this.level = level;
        half = body.width() / 2 - HAIR;
        tall = body.height();
    }

    /** Whether any of it that was asked about isn't loaded. */
    public boolean strayed()
    {
        return strayed;
    }

    @Override
    public double stand(double x, double z, double from)
    {
        if (!level.isLoaded(BlockPos.containing(x, from, z)))
        {
            strayed = true;
            return Double.NaN;
        }
        var boxes = new ArrayList<AABB>();
        for (var shape : level.getBlockCollisions(null, new AABB(x - half, from - DROP - HAIR, z - half, x + half, from + CLIMB + tall, z + half)))
            boxes.addAll(shape.toAabbs());
        double highest = Double.NaN;
        for (var box : boxes)
        {
            double top = box.maxY;
            if (top <= from + CLIMB + HAIR && top >= from - DROP - HAIR && !(top <= highest) && fits(boxes, x, top, z))
                highest = top;
        }
        return Double.isNaN(highest) || !level.getFluidState(BlockPos.containing(x, highest + HAIR, z)).isEmpty() ? Double.NaN : highest;
    }

    private boolean fits(Iterable<AABB> boxes, double x, double y, double z)
    {
        for (var box : boxes)
            if (box.intersects(x - half, y + HAIR, z - half, x + half, y + tall, z + half))
                return false;
        return true;
    }
}
