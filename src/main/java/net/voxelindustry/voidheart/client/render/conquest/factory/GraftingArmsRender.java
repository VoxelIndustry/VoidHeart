package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.render.conquest.factory.ArmWork.Arm;
import net.voxelindustry.voidheart.client.render.conquest.factory.Limb.Reach;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBoxes.Metal;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Draws a station's three arms at what its line's body needs of them, and the moulds on its rack. Solid boxes of the line's metals, some seventy a station. */
public class GraftingArmsRender extends StationRender<StationTile, GraftingArmsRender.State>
{
    private static final float SHOULDER = 0.38F, UPPER = 0.19F, ELBOW = 0.25F, LOWER = 0.13F, WRIST = 0.15F, FINGER = 0.055F;
    private static final int   FINGERS = 3;
    private static final float OPEN = 0.17F, SHUT = 0.075F;
    private static final float PLAQUE = StationGeometry.MOULD / 16F, SHOWN = 0.36F, CARRIED = 0.42F;

    public static class State extends StationRender.State
    {
        final Map<Arm, Reach>            arms    = new EnumMap<>(Arm.class);
        final List<ItemStackRenderState> moulds  = new ArrayList<>();
        int                              carried = -1;
    }

    private final ItemModelResolver items;

    public GraftingArmsRender(BlockEntityRendererProvider.Context context)
    {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    void extract(StationTile tile, Stand stand, State state, Level level, float partialTicks)
    {
        lay(state, stand, tile.moulds(), items, level);
    }

    static void lay(State state, Stand stand, List<ItemStack> moulds, ItemModelResolver items, Level level)
    {
        while (state.moulds.size() < moulds.size())
            state.moulds.add(new ItemStackRenderState());
        while (state.moulds.size() > moulds.size())
            state.moulds.removeLast();
        for (int i = 0; i < moulds.size(); i++)
            items.updateForTopItem(state.moulds.get(i), moulds.get(i), ItemDisplayContext.FIXED, level, null, 0);

        state.carried = -1;
        var hung = stand.hung();
        if (hung == null || !hung.body().design().parts().isEmpty() && hung.body().stage() != HungBody.Stage.BLED)
        {
            for (var arm : Arm.values())
                state.arms.put(arm, arm.rest);
            return;
        }
        HungBody body = hung.body(), before = hung.before();
        var now = work(moulds, body, hung.east());
        // The part a body has just been given was being held a beat ago
        var then = before.parts() == body.parts() ? now : work(moulds, before, hung.east());
        for (var arm : Arm.values())
            state.arms.put(arm, ArmWork.moving(arm, ArmWork.at(arm, then, before.worked()), ArmWork.at(arm, now, body.worked()), hung.since()));
        if (body.parts() < body.design().parts().size() && ArmWork.carried(body.worked(), hung.since()))
            state.carried = StationStock.mouldOf(moulds, body.design(), body.design().parts().get(body.parts()));
    }

    private static ArmWork.@Nullable Work work(List<ItemStack> moulds, HungBody body, boolean east)
    {
        if (body.parts() >= body.design().parts().size())
            return null;
        var shape = LineBodies.shape(body.design());
        var part = body.design().parts().get(body.parts());
        var hung = Mould.station(shape, east);
        var seams = shape.parts().getOrDefault(part, List.of(new Vector3f(0, shape.heart(), 0))).stream().map(seam -> hung.transformPosition(seam, new Vector3f())).toList();
        float flank = shape.half().x, end = shape.half().y;
        float skin = shape.upright() ? 0.2F : flank, apart = shape.upright() ? flank : end * 0.55F, heart = shape.feet() + shape.heart();
        return new ArmWork.Work(body.number() * 31 + body.parts(), mould(Math.max(0, StationStock.mouldOf(moulds, body.design(), part))),
                new Vector3f(-Math.clamp((shape.upright() ? flank : end) + 0.32F, 0.8F, 1.25F), heart + 0.2F, -0.3F),
                nearest(seams, Arm.BACK.limb.shoulder()), nearest(seams, new Vector3f(0, 1.5F, 1.2F)),
                new Vector3f(-apart, heart - 0.08F, skin), new Vector3f(apart, heart + 0.06F, skin), skin * 0.8F);
    }

    private static Vector3f nearest(List<Vector3f> seams, Vector3f to)
    {
        return seams.stream().min(Comparator.comparingDouble(seam -> seam.distanceSquared(to))).orElseThrow();
    }

    /** The middle of a mould's face, from the middle of the station's floor. */
    static Vector3f mould(int index)
    {
        float column = (48 - 2 * StationGeometry.RACK_X) / (float) StationGeometry.MOULD_COLUMNS;
        return new Vector3f((StationGeometry.RACK_X + (index % StationGeometry.MOULD_COLUMNS + 0.5F) * column) / 16 - 1.5F,
                (StationGeometry.RACK_Y + index / StationGeometry.MOULD_COLUMNS * (StationGeometry.MOULD + 1) + StationGeometry.MOULD / 2F) / 16,
                (StationGeometry.RACK_FACE + 1) / 16F - 1.5F);
    }

    // Drawing ---------------------------------------------------------------------------------------------------------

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
            for (int i = 0; i < state.moulds.size(); i++)
            {
                var at = mould(i);
                boxes.box(state.station, at.x - PLAQUE / 2, at.y - PLAQUE / 2, at.z - 1 / 16F, at.x + PLAQUE / 2, at.y + PLAQUE / 2, at.z, Metal.DULL_LEAD);
            }
            state.arms.forEach((arm, reach) -> arm(boxes, state.station, arm.limb, reach));
        });
        poseStack.pushPose();
        poseStack.mulPose(state.station);
        for (int i = 0; i < state.moulds.size(); i++)
            show(state.moulds.get(i), mould(i).add(0, 0, 0.012F), SHOWN, poseStack, collector, state.lightCoords);
        var back = state.arms.get(Arm.BACK);
        if (state.carried >= 0 && state.carried < state.moulds.size() && back != null)
            show(state.moulds.get(state.carried), new Vector3f(back.at()), CARRIED, poseStack, collector, state.lightCoords);
        poseStack.popPose();
    }

    private static void show(ItemStackRenderState item, Vector3f at, float size, PoseStack poseStack, SubmitNodeCollector collector, int light)
    {
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.scale(size, size, size);
        item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    static void arm(LineBoxes boxes, Matrix4f station, Limb arm, Reach reach)
    {
        var bent = arm.elbowAndWrist(reach);
        Vector3f elbow = bent[0], wrist = bent[1];
        boxes.cube(station, arm.shoulder(), SHOULDER, Metal.LEAD);
        boxes.rod(station, arm.shoulder(), elbow, UPPER, Metal.POLISHED);
        boxes.cube(station, elbow, ELBOW, Metal.BRONZE);
        boxes.rod(station, elbow, wrist, LOWER, Metal.LEAD);
        boxes.cube(station, wrist, WRIST, Metal.BRONZE);

        var way = reach.way();
        var side = new Vector3f(way).cross(0, 1, 0);
        // Two pointing straight up or down have no side of their own
        if (side.lengthSquared() < 1e-3F)
            side.set(1, 0, 0);
        side.normalize();
        var over = new Vector3f(side).cross(way);
        float spread = Mth.lerp(reach.grip(), OPEN, SHUT), tips = Mth.lerp(reach.grip(), OPEN * 0.8F, 0.012F);
        for (int i = 0; i < FINGERS; i++)
        {
            float angle = i * Mth.TWO_PI / FINGERS + 0.5F;
            var out = new Vector3f(side).mul(Mth.cos(angle)).add(new Vector3f(over).mul(Mth.sin(angle)));
            var knuckle = new Vector3f(wrist).add(out.x * spread + way.x * 0.13F, out.y * spread + way.y * 0.13F, out.z * spread + way.z * 0.13F);
            var tip = new Vector3f(wrist).add(out.x * tips + way.x * Limb.HAND, out.y * tips + way.y * Limb.HAND, out.z * tips + way.z * Limb.HAND);
            boxes.rod(station, new Vector3f(wrist).add(out.x * 0.05F, out.y * 0.05F, out.z * 0.05F), knuckle, FINGER, Metal.BONE);
            boxes.rod(station, knuckle, tip, FINGER * 0.85F, Metal.BONE);
        }
    }
}
