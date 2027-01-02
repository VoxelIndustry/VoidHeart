package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;

import java.util.ArrayList;
import java.util.List;

/**
 * A squad's way through the portal of a core at the end of its road: up to a step before it, then straight on past its door, the middle of its lane.
 * Pure and unit tested.
 */
public record Crossing(BlockPos core, int lane, Vec3 door, Direction way, List<Crosser> across)
{
    private static final double STEPS_BEFORE = 1.5, THROUGH = 0.2;

    public static final Codec<Crossing> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("core").forGetter(Crossing::core),
            Codec.INT.fieldOf("lane").forGetter(Crossing::lane),
            Vec3.CODEC.fieldOf("door").forGetter(Crossing::door),
            Direction.CODEC.fieldOf("way").forGetter(Crossing::way),
            Crosser.CODEC.listOf().fieldOf("across").forGetter(Crossing::across)
    ).apply(instance, Crossing::new));

    public Crossing(BlockPos core, int lane, Vec3 door, Direction way, List<Crosser> across)
    {
        this.core = core;
        this.lane = lane;
        this.door = door;
        this.way = way;
        this.across = new ArrayList<>(across);
    }

    static double stepsBefore(double width)
    {
        return STEPS_BEFORE + width / 2;
    }

    Vec3 doorstep(double width)
    {
        return door.subtract(way.getUnitVec3().scale(stepsBefore(width)));
    }

    /** How far before its plane a place lies, below zero past it. */
    double before(Vec3 at)
    {
        return door.subtract(at).dot(way.getUnitVec3());
    }

    boolean through(Vec3 at)
    {
        return before(at) < THROUGH;
    }

    /** The way on from the doorstep, or from wherever nearer the plane its head is, long enough for its last to pass. */
    List<MarchWay.Point> on(Vec3 from, boolean wide)
    {
        double left = before(from);
        int steps = Mth.ceil((Math.max(left, 0) + MusterRanks.length(MusterBalance.GREATER) + MusterRanks.LEADS) / MarchWay.STEP);
        var points = new ArrayList<MarchWay.Point>();
        for (int step = 0; step <= steps; step++)
        {
            double gone = step * MarchWay.STEP;
            var at = from.add(way.getUnitVec3().scale(gone));
            double risen = left <= 1 ? 1 : Math.clamp(gone / (left - 1), 0, 1);
            points.add(new MarchWay.Point(new Vec3(at.x, Mth.lerp(risen, from.y, door.y), at.z), wide));
        }
        return points;
    }
}
