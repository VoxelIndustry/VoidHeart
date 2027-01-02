package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBoxes.Metal;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LinePath;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;

import java.util.function.UnaryOperator;

/** Draws a vat's blood, how high it stands in the sight-glasses, and the boards in its ends that drop for a body too low to clear the lip. Nine solid boxes. */
public class BloodVatRender extends StationRender<StationTile, BloodVatRender.State>
{
    private static final float RIM = 0.0125F;

    public static class State extends StationRender.State
    {
        float open;
    }

    public BloodVatRender(BlockEntityRendererProvider.Context context)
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
        var stop = stand.stop();
        var line = stand.line();
        state.open = stop == null ? 0 : VatWork.open(opens(stop, line, line.before()), opens(stop, line, UnaryOperator.identity()), line.since());
    }

    private static boolean opens(LinePath.Stop stop, LineLook line, UnaryOperator<HungBody> as)
    {
        var path = line.path();
        var bodies = line.bodies().stream().map(as).toList();
        // Nothing opens it while it has a body to bleed
        if (bodies.stream().anyMatch(body -> body.stage() == HungBody.Stage.PRESSED && path.place(body.at()) == stop.cell()))
            return false;
        return bodies.stream().anyMatch(body -> VatWork.low(LineBodies.shape(body.design()).feet()) && path.place(body.at()) >= 0
                && VatWork.opens(body, path.place(body.at()) - stop.cell()));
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
            float blood = VatWork.blood(state.open), sill = StationGeometry.SILL / 16F, lip = StationGeometry.LIP / 16F;
            boxes.box(state.station, px(5), 0.5F, px(5), px(43), blood, px(43), Metal.BLOOD);
            for (int glass = 0; glass < 3; glass++)
            {
                float x = StationGeometry.GLASS_X + glass * StationGeometry.GLASS_APART, low = (StationGeometry.GLASS_LOW + 1) / 16F;
                boxes.box(state.station, px(x + 1), low, px(47), px(x + StationGeometry.GLASS_WIDE - 1), StationGeometry.GLASS_HIGH / 16F, px(48) + RIM, Metal.DARK);
                if (blood > low)
                    boxes.box(state.station, px(x + 1), low, px(47), px(x + StationGeometry.GLASS_WIDE - 1), Math.min(StationGeometry.GLASS_HIGH / 16F, blood), px(48) + 2 * RIM, Metal.BLOOD);
            }
            float sunk = state.open * (lip + 0.125F - sill - 0.02F), z0 = px(StationGeometry.NOTCH), z1 = -z0;
            for (int end = 0; end < 2; end++)
            {
                boxes.box(state.station, px(end * 42 + 1.2F), sill - sunk, z0, px(end * 42 + 4.8F), lip - sunk, z1, Metal.POLISHED);
                boxes.box(state.station, px(end * 42 + 0.2F), lip - sunk, z0, px(end * 42 + 5.8F), lip + 0.12F - sunk, z1, Metal.BRONZE);
            }
        });
    }
}
