package net.voxelindustry.voidheart.common.content.shores.survey;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueOarBlock;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/** The survey marks' shapes from the boxes their models are built of, for a mark facing north turned as the blockstate turns its model. */
final class SurveyShapes
{
    private SurveyShapes()
    {
    }

    static Map<Direction, VoxelShape> shapes(double[][] boxes)
    {
        var shapes = new EnumMap<Direction, VoxelShape>(Direction.class);
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            var shape = Shapes.empty();
            for (double[] box : boxes)
            {
                double[] turned = BarqueOarBlock.turn(box, facing);
                shape = Shapes.or(shape, Block.box(turned[0], turned[1], turned[2], turned[3], turned[4], turned[5]));
            }
            shapes.put(facing, shape.optimize());
        }
        return shapes;
    }

    /** A box cut off at its block's top, for a part that stands on past it. */
    static double[] clip(double[] box)
    {
        var clipped = box.clone();
        clipped[4] = Math.min(clipped[4], 16);
        return clipped;
    }

    static double[][] with(double[][] boxes, double[] box)
    {
        var all = Arrays.copyOf(boxes, boxes.length + 1);
        all[boxes.length] = box;
        return all;
    }
}
