package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBoxes.Metal;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.conquest.factory.KilnTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.joml.Matrix4f;

/** Draws a kiln's two doors, three leaves each, the embers in its bed and the light they throw up its walls and out through its seams. Some thirty boxes. */
public class QuickeningKilnRender extends StationRender<KilnTile, QuickeningKilnRender.State>
{
    private static final Metal[] EMBERS = { Metal.EMBER_0, Metal.EMBER_1, Metal.EMBER_2, Metal.EMBER_3 };
    private static final int     FRAME_TICKS = 7;
    /** In pixels: how thick a leaf is, how far apart two lie, how much of the light shows round them and where the middle of one stops short of the chain. */
    private static final float   LEAF = 1.1F, APART = 1.2F, SEAM = 1, CHAIN_CLEAR = 48;
    /** How low the light behind the doors falls as it flickers. */
    private static final int     LOWEST = 11;

    public static class State extends StationRender.State
    {
        float   west, east, heat;
        boolean firing;
        int     frame;
    }

    public QuickeningKilnRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    private static float since(Level level, long at, float partialTicks)
    {
        return (float) Math.clamp(GameClock.exact(level.getGameTime() - at, partialTicks), 0, SETTLED);
    }

    @Override
    void extract(KilnTile kiln, Stand stand, State state, Level level, float partialTicks)
    {
        float fired = since(level, kiln.firedAt(), partialTicks), opened = since(level, kiln.openedAt(), partialTicks);
        lay(state, kiln.out() == StationGeometry.along(stand.front()), kiln.firing(), fired, kiln.open(), opened, level.getGameTime());
    }

    /** @param fired ticks since it began to fire or stopped, and {@code opened} since its far door, in its east end or not, was lifted or let down */
    static void lay(State state, boolean east, boolean firing, float fired, boolean open, float opened, long time)
    {
        float in = KilnWork.door(!firing, fired), out = KilnWork.door(open, opened);
        state.west = east ? in : out;
        state.east = east ? out : in;
        state.firing = firing;
        state.heat = KilnWork.heat(firing, fired);
        state.frame = (int) (time / FRAME_TICKS % 1000);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        draw(state, poseStack, collector);
    }

    static void draw(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float bed = StationGeometry.BED_HIGH / 16F, low = px(StationGeometry.BED), high = -low;
        collector.submitCustomGeometry(poseStack, LineBoxes.SOLID, (pose, buffer) ->
        {
            var boxes = new LineBoxes(pose, buffer, state.lightCoords);
            boxes.box(state.station, low, StationGeometry.HEARTH / 16F, low, high, bed, high, Metal.COAL);
            for (int end = -1; end <= 1; end += 2)
                door(boxes, end < 0 ? new Matrix4f(state.station).rotateY((float) Math.PI) : state.station, end < 0 ? state.west : state.east, state.firing, state.lightCoords, state.frame);
        });
        if (state.heat <= 0.01F)
            return;
        int glow = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), Math.round(15 * state.heat)), LightCoordsUtil.sky(state.lightCoords));
        collector.submitCustomGeometry(poseStack, LineBoxes.CUTOUT, (pose, buffer) ->
                new LineBoxes(pose, buffer, glow).box(state.station, low, bed - 0.1F, low, high, bed + 0.02F, high, EMBERS[state.frame % EMBERS.length]));
        collector.submitCustomGeometry(poseStack, LineBoxes.GLOW, (pose, buffer) ->
        {
            var boxes = new LineBoxes(pose, buffer, LightCoordsUtil.FULL_BRIGHT).tinted(ARGB.white(state.heat));
            float wall = px(7.2F), foot = StationGeometry.HEARTH / 16F, top = 2.9F;
            boxes.sheet(state.station, px(7), foot, wall, px(41), top, wall, Metal.LIGHT);
            boxes.sheet(state.station, px(41), foot, -wall, px(7), top, -wall, Metal.LIGHT);
        });
    }

    /** The door in the east end, each leaf in two halves that clear the chain and a middle that stops under it, set in the light that shows round it. */
    private static void door(LineBoxes boxes, Matrix4f at, float up, boolean firing, int light, int frame)
    {
        float tall = KilnWork.tall(), near = StationGeometry.MOUTH, slot = StationGeometry.SLOT, seam = firing ? SEAM : 0;
        int glow = LightCoordsUtil.pack(LOWEST + Math.round((15 - LOWEST) * Beat.noise(frame, 77)), 15);
        if (firing)
            boxes.lit(glow).box(at, px(41.6F), KilnWork.leaf(0, up) / 16, px(near), px(42), (StationGeometry.LINTEL + 3) / 16F, px(48 - near), Metal.SEAM);
        for (int leaf = 0; leaf < KilnWork.LEAVES; leaf++)
        {
            float x0 = px(42.2F + leaf * APART), x1 = px(42.2F + leaf * APART + LEAF), foot = KilnWork.leaf(leaf, up), y0 = foot + seam, y1 = foot + tall - (leaf == 0 ? 0 : seam);
            if (firing)
                boxes.lit(glow).box(at, x0 - 0.01F, foot / 16, px(near), x1 - 0.03F, Math.min(foot + tall, CHAIN_CLEAR) / 16, px(48 - near), Metal.SEAM);
            boxes.lit(light);
            boxes.box(at, x0, y0 / 16, px(near + seam), x1, y1 / 16, px(slot), Metal.DULL_LEAD);
            boxes.box(at, x0, y0 / 16, px(48 - slot), x1, y1 / 16, px(48 - near - seam), Metal.DULL_LEAD);
            float middle = Math.min(y1, CHAIN_CLEAR);
            if (middle > y0)
                boxes.box(at, x0, y0 / 16, px(slot), x1, middle / 16, px(48 - slot), Metal.DULL_LEAD);
            boxes.box(at, x0 - 0.01F, y0 / 16, px(near + seam), x1 + 0.01F, (y0 + 1) / 16, px(slot), Metal.BRONZE);
            boxes.box(at, x0 - 0.01F, y0 / 16, px(48 - slot), x1 + 0.01F, (y0 + 1) / 16, px(48 - near - seam), Metal.BRONZE);
        }
    }
}
