package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.render.conquest.factory.ArmouryWork.Arm;
import net.voxelindustry.voidheart.client.render.conquest.factory.ArmouryWork.Work;
import net.voxelindustry.voidheart.client.render.conquest.factory.Limb.Reach;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.conquest.factory.ArmouryTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Draws an Armoury's two arms, the weapons and shields on its rack, and whatever is on its way from there to a body's hands, turning from standing to lying as
 * the hand holds it. What a hand holds already is drawn with the body.
 */
public class ArmouryRender extends StationRender<ArmouryTile, ArmouryRender.State>
{
    private static final float WEAPON = 0.75F, SHIELD = 1.05F, GRIPPED = 7 / 16F;

    /** Something drawn, and where from the middle of the station's floor. */
    record Shown(ItemStackRenderState item, Matrix4f place)
    {
    }

    public static class State extends StationRender.State
    {
        final Map<Arm, Reach> arms  = new EnumMap<>(Arm.class);
        final List<Shown>     shown = new ArrayList<>();
    }

    private final ItemModelResolver items;

    public ArmouryRender(BlockEntityRendererProvider.Context context)
    {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    void extract(ArmouryTile tile, Stand stand, State state, Level level, float partialTicks)
    {
        lay(state, stand, tile.stock(), tile.nextWeapon(), tile.nextShield(), items, level);
    }

    /** @param weapon the places the next body's weapon and {@code shield} come from, below 0 for none */
    static void lay(State state, Stand stand, List<ItemStack> stock, int weapon, int shield, ItemModelResolver items, Level level)
    {
        state.shown.clear();
        var hung = stand.hung();
        var body = hung != null && hung.body().wants(Station.ARMOURY) ? hung.body() : null;
        var hands = new Rack(state, items, level);
        for (int slot = 0; slot < stock.size(); slot++)
        {
            boolean taken = body != null && (slot == weapon && gone(true, body.worked(), hung.since()) || slot == shield && gone(false, body.worked(), hung.since()));
            if (!taken && !stock.get(slot).isEmpty())
                hands.show(stock.get(slot), ItemDisplayContext.FIXED, racked(slot));
        }
        if (body == null || weapon < 0)
        {
            for (var arm : Arm.values())
                state.arms.put(arm, arm.rest);
            return;
        }

        var shape = LineBodies.shape(body.design());
        var model = LineBodies.model(body.design(), body.parts());
        var pose = new AbominationRenderState();
        pose.design = body.design();
        pose.hang = 1;
        var stands = Mould.station(shape, hung.east());
        var right = new Matrix4f(stands).mul(LineBodies.hand(model, pose, HumanoidArm.RIGHT));
        var left = new Matrix4f(stands).mul(LineBodies.hand(model, pose, HumanoidArm.LEFT));
        var work = new Work(place(weapon), shield < 0 ? null : place(shield), right.getTranslation(new Vector3f()), left.getTranslation(new Vector3f()),
                flank(stands, shape, 1), flank(stands, shape, -1));
        for (var arm : Arm.values())
        {
            var from = ArmouryWork.at(arm, work, hung.before().worked());
            state.arms.put(arm, ArmouryWork.moving(from, ArmouryWork.at(arm, work, body.worked()), hung.since(), arm == work.right()));
        }
        hands.carry(stock.get(weapon), true, body, hung.since(), right, state.arms.get(work.right()));
        if (shield >= 0)
            hands.carry(stock.get(shield), false, body, hung.since(), left, state.arms.get(work.right() == Arm.WEST ? Arm.EAST : Arm.WEST));
    }

    private static boolean gone(boolean weapon, int beat, float since)
    {
        return ArmouryWork.carried(weapon, beat, since) || ArmouryWork.set(weapon, beat, since);
    }

    private static Vector3f flank(Matrix4f stands, HungShape shape, int side)
    {
        return stands.transformPosition(new Vector3f(side * shape.half().x, shape.heart(), 0));
    }

    /** What the state shows of what the rack holds, on it or on its way off it. */
    private record Rack(State state, ItemModelResolver items, Level level)
    {
        void carry(ItemStack stack, boolean weapon, HungBody body, float since, Matrix4f hand, Reach reach)
        {
            if (!ArmouryWork.carried(weapon, body.worked(), since))
                return;
            float turned = ArmouryWork.turned(weapon, body.worked(), since);
            var stands = new Quaternionf().rotationY(Mth.HALF_PI);
            var scale = new Vector3f(weapon ? WEAPON : SHIELD).lerp(hand.getScale(new Vector3f()), turned);
            show(stack, weapon ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    new Matrix4f().translation(reach.at()).rotate(stands.slerp(hand.getNormalizedRotation(new Quaternionf()), turned)).scale(scale));
        }

        void show(ItemStack stack, ItemDisplayContext context, Matrix4f place)
        {
            var item = new ItemStackRenderState();
            items.updateForTopItem(item, stack, context, level, null, 0);
            state.shown.add(new Shown(item, place));
        }
    }

    /** Where a thing on the rack is taken hold of, from the middle of the station's floor. */
    static Vector3f place(int slot)
    {
        boolean weapon = slot < StationStock.WEAPONS;
        int of = weapon ? StationStock.WEAPONS : StationStock.SHIELDS, along = weapon ? slot : slot - StationStock.WEAPONS;
        float apart = (48 - 2 * StationGeometry.RACK_X) / (float) of;
        return new Vector3f(px(StationGeometry.RACK_X + (along + 0.5F) * apart), weapon ? StationGeometry.LEDGE / 16F + GRIPPED : StationGeometry.SHIELDS_HIGH / 16F,
                px(StationGeometry.WEAPONS_DEEP));
    }

    /** A weapon's sprite runs from corner to corner, so it is turned to stand on its grip. */
    private static Matrix4f racked(int slot)
    {
        boolean weapon = slot < StationStock.WEAPONS;
        var place = new Matrix4f().translation(place(slot));
        return weapon ? place.rotate(Axis.ZP.rotationDegrees(-45)).scale(WEAPON) : place.scale(SHIELD);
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
            state.arms.forEach((arm, reach) -> GraftingArmsRender.arm(boxes, state.station, arm.limb, reach));
        });
        for (var shown : state.shown)
        {
            poseStack.pushPose();
            poseStack.mulPose(state.station);
            poseStack.mulPose(shown.place);
            shown.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }
}
