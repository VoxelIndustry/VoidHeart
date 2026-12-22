package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An Armed glebe's strikes and thickets on a research scene's stage, laid by what draws them in the world. */
public final class GlebeStageRender
{
    /** How far off the eye stands: a stage has no point it is seen from, only a way it is seen. */
    private static final double EYE = 1000;

    private GlebeStageRender()
    {
    }

    /**
     * @param stages   the blocks standing on the stage, its floor's first
     * @param toViewer the way to the stage's camera, in scene blocks
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, SceneFrame frame, List<List<SceneFrame.ShownBlock>> stages,
                              Vector3f toViewer, int light)
    {
        if (frame.strikes().isEmpty() && frame.thickets().isEmpty())
            return;
        var brush = new GlebeBrush(new Vec3(toViewer).scale(EYE), Vec3.ZERO);
        if (!frame.strikes().isEmpty())
        {
            var blocks = new HashMap<BlockPos, BlockState>();
            for (var stage : stages)
                for (var block : stage)
                    blocks.put(block.pos(), block.state());
            var ground = new Stage(blocks, light);
            for (var strike : frame.strikes())
                GlebeStrikeRender.stage(ground, brush, strike);
        }
        for (var shown : frame.thickets())
            thicket(brush, shown, light);
        if (!brush.quads().isEmpty())
            collector.submitCustomGeometry(poseStack, GlebeBrush.TYPE, brush::stage);
    }

    private static void thicket(GlebeBrush brush, SceneFrame.ShownThicket shown, int light)
    {
        var thicket = shown.thicket();
        boolean great = thicket.strike().great();
        int side = great ? GlebeBalance.GREAT_THICKET_SIDE : GlebeBalance.THICKET_SIDE;
        int height = great ? GlebeBalance.GREAT_THICKET_HEIGHT : GlebeBalance.THICKET_HEIGHT;
        for (int column = -side; column <= side; column++)
            for (int up = 0; up < height; up++)
                GlebeThicketRender.draw(brush, new GlebeThicketRender.Tangle(thicket.foot().offset(thicket.alongX() ? column : 0, up, thicket.alongX() ? 0 : column),
                        thicket.alongX(), Math.abs(column), up, height, column > -side, column < side, thicket.strike().temper(), thicket.feed()),
                        shown.age(), shown.left(), light);
    }

    /** A stage's blocks, lit evenly. */
    private record Stage(Map<BlockPos, BlockState> blocks, int brightness) implements StrikeGround
    {
        @Override
        public BlockState block(BlockPos pos)
        {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public int light(Vec3 at)
        {
            return brightness;
        }

        @Override
        public @Nullable Vec3 under(Vec3 from, double depth)
        {
            var pos = BlockPos.containing(from);
            for (; pos.getY() + 1 >= from.y - depth; pos = pos.below())
            {
                var shape = block(pos).getCollisionShape(EmptyBlockGetter.INSTANCE, pos);
                double top = shape.isEmpty() ? Double.NaN : pos.getY() + shape.max(Direction.Axis.Y);
                if (top <= from.y && top >= from.y - depth)
                    return new Vec3(from.x, top, from.z);
            }
            return null;
        }
    }
}
