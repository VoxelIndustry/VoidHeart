package net.voxelindustry.voidheart.client.render.energy.fissure;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBlock;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;

import java.util.ArrayList;
import java.util.List;

/**
 * Where beams and strands touch a fissure or wound: points on the middle of its crack as it is drawn, rather than anywhere on the block it stands in,
 * which a narrow crack mostly leaves bare and a wide one runs far out of.
 */
public final class CrackFooting
{
    /** Share of the crack's half length the points keep to, clear of its thin ends. */
    static final float KEPT = 0.7F;

    private CrackFooting()
    {
    }

    /**
     * Points spread evenly along the crack, from the corner of its block. They draw in toward its middle as it closes.
     *
     * @param reach how far from the crack's middle they may lie, whatever its length
     */
    public static List<Vec3> points(VoidFissureTile tile, int count, float reach, float partialTicks)
    {
        var time = tile.getLevel() == null ? 0 : GameClock.exact(tile.getLevel().getGameTime(), partialTicks);
        var extent = CrackExtent.of(tile, time);
        var shape = new CrackShape();
        shape.build(tile.seed(), extent.length(), extent.half(), tile.isWound(), (joint, edge) -> 0, extent.closed());

        var state = tile.getBlockState();
        var axisX = VoidFissureBlock.axis(state) == Direction.Axis.X;
        var points = new ArrayList<Vec3>(count);
        for (var i = 0; i < count; i++)
        {
            var along = along(i, count, reach, extent.length(), extent.closed());
            var across = shape.centerAt(along);
            points.add(new Vec3(0.5 + (axisX ? along : across), VoidFissureRender.DEPTH_Y, 0.5 + (axisX ? across : along)));
        }
        return points;
    }

    static float along(int index, int count, float reach, float length, float closed)
    {
        var half = Math.min(reach, length / 2 * KEPT) * (1 - closed);
        return count <= 1 ? 0 : Mth.lerp(index / (count - 1F), -half, half);
    }
}
