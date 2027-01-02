package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBoxes.Metal;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** Draws a press's two dies, each hollowed to the outline of the body it presses, and the rods that drive them. Solid boxes, some sixty a station. */
public class FramePressRender extends StationRender<StationTile, FramePressRender.State>
{
    /** Of a die's thickness, how much is the plate behind its hollow, in pixels. */
    private static final int   PLATE = 3;
    private static final float ROD = 0.14F, PISTON = 0.12F, RIB = 0.05F;
    /** What braces a die's back, in pixels: where its ribs stand across it and its bands lie up it. */
    private static final float[] RIBS = { 7, 23 }, BANDS = { 6, 26 };

    public static class State extends StationRender.State
    {
        List<Mould.Block> proud = List.of();
        float             leaf  = 1, ram;
    }

    public FramePressRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    void extract(StationTile tile, Stand stand, State state, Level level, float partialTicks)
    {
        lay(state, stand);
    }

    static void lay(State state, Stand stand)
    {
        var hung = stand.hung();
        AbominationDesign design = hung != null ? hung.body().design() : stand.line() == null ? null : stand.line().next();
        state.proud = design == null ? List.of(new Mould.Block(0, 0, StationGeometry.DIE_X1 - StationGeometry.DIE_X0, StationGeometry.DIE_TALL))
                : LineBodies.mould(design, stand.east()).proud();
        int beat = hung != null && hung.body().stage() == HungBody.Stage.HOOKS ? hung.body().worked() : 0;
        state.leaf = PressWork.leaf(beat, hung == null ? SETTLED : hung.since());
        state.ram = hung == null ? 0 : PressWork.ram(hung.body().number(), beat, hung.since());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        draw(state, poseStack, collector);
    }

    static void draw(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        collector.submitCustomGeometry(poseStack, LineBoxes.SOLID, (pose, buffer) ->
        {
            var boxes = new LineBoxes(pose, buffer, state.lightCoords);
            float back = Mth.lerp(state.ram, StationGeometry.DIE_OPEN, StationGeometry.DIE_LOW);
            die(boxes, new Matrix4f(state.station).translate(px(StationGeometry.DIE_X0), StationGeometry.DIE_LOW / 16F, px(back)), state.proud, false);
            for (int x = 16; x <= 32; x += 16)
                for (int y = 22; y <= 40; y += 18)
                    boxes.rod(state.station, new Vector3f(px(x), y / 16F, px(3)), new Vector3f(px(x), y / 16F, px(back + 0.5F)), ROD, Metal.BRONZE);

            var leaf = leaf(state);
            die(boxes, leaf, state.proud, true);
            for (int side = 0; side < 2; side++)
            {
                float x = side == 0 ? 0.03F : (StationGeometry.DIE_X1 - StationGeometry.DIE_X0) / 16F - 0.03F;
                var held = state.station.invert(new Matrix4f()).mul(leaf).transformPosition(new Vector3f(x, 1.2F, -0.12F));
                boxes.rod(state.station, new Vector3f(px(side == 0 ? 4 : 44), 0.7F, px(44)), held, PISTON, Metal.BRONZE);
                boxes.cube(state.station, held, PISTON * 1.5F, Metal.DULL_LEAD);
            }
        });
    }

    /** The front leaf, from the back of its foot, leaning out and sliding down into its pit. */
    private static Matrix4f leaf(State state)
    {
        float slid = PressWork.slid(state.leaf);
        return new Matrix4f(state.station).translate(px(StationGeometry.DIE_X0), Mth.lerp(slid, StationGeometry.DIE_LOW, 1) / 16,
                px(Mth.lerp(slid, StationGeometry.DIE_LOW + 2 * StationGeometry.DIE_THICK, StationGeometry.LEAF_FOOT))).rotateX(PressWork.lean(state.leaf));
    }

    /** A die from the low west corner of its back, its face to the south, or to the north for the leaf. */
    private static void die(LineBoxes boxes, Matrix4f at, List<Mould.Block> proud, boolean leaf)
    {
        float wide = (StationGeometry.DIE_X1 - StationGeometry.DIE_X0) / 16F, tall = StationGeometry.DIE_TALL / 16F, plate = PLATE / 16F, thick = StationGeometry.DIE_THICK / 16F;
        boxes.box(at, 0, 0, leaf ? -plate : 0, wide, tall, leaf ? 0 : plate, Metal.DULL_LEAD);
        float back = leaf ? 0 : -RIB, front = leaf ? RIB : 0;
        for (float x : RIBS)
            boxes.box(at, x / 16, 0.06F, back, (x + 4) / 16, tall - 0.06F, front, Metal.POLISHED);
        for (float y : BANDS)
            boxes.box(at, 0.06F, y / 16, back * 0.6F, wide - 0.06F, (y + 2) / 16, front * 0.6F, Metal.BRONZE);
        boxes.box(at, 0.02F, 0.02F, leaf ? -plate - 0.02F : plate - 0.02F, wide - 0.02F, tall - 0.02F, leaf ? -plate + 0.02F : plate + 0.02F, Metal.DARK);
        for (var block : proud)
            boxes.box(at, block.x0() / 16F, block.y0() / 16F, leaf ? -thick : plate, block.x1() / 16F, block.y1() / 16F, leaf ? -plate : thick, Metal.DULL_LEAD);
    }
}
