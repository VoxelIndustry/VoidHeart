package net.voxelindustry.voidheart.client.render.palatine.wreck;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation;
import net.voxelindustry.voidheart.common.world.palatine.Wreck;

import java.util.Locale;

/** A Kernacian Dragoon as it was left where it fell, on the Dragoon's own mesh with nothing it had learnt to turn blows with on it. */
class DragoonWreckModel extends Model<DragoonWreckModel.State>
{
    /** Down from its middle to the floor, how deep it is before its spine and behind it, and how far down its length its middle is. */
    private static final float FLOOR = 24, FRONT_DEEP = 5, BACK_DEEP = 6, MIDDLE = 3;

    static class State
    {
        Wreck.Kind kind = Wreck.Kind.DRAGOON_PRONE;
        /** Which half of one cut in two: its legs, or the rest. */
        boolean legs;
        /** How it differs from the next of its kind, -1 to 1. */
        float askew;
    }

    private final ModelPart body, head, rightArm, leftArm, rightLeg, leftLeg;

    DragoonWreckModel(ModelPart root)
    {
        super(root, RenderTypes::entityCutout);
        body = root.getChild("body");
        head = root.getChild("head");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        for (var holder : new ModelPart[] { body, head, rightArm, leftArm, rightLeg, leftLeg })
        {
            for (var kind : DragoonAdaptation.Kind.values())
            {
                for (int tier = 1; tier <= DragoonAdaptation.TIERS.length; tier++)
                {
                    var name = kind.name().toLowerCase(Locale.ROOT) + "_" + tier;
                    if (holder.hasChild(name))
                        holder.getChild(name).visible = false;
                }
            }
        }
    }

    @Override
    public void setupAnim(State state)
    {
        super.setupAnim(state);
        float askew = state.askew;
        body.visible = head.visible = rightArm.visible = leftArm.visible = true;
        rightLeg.visible = leftLeg.visible = true;
        switch (state.kind)
        {
            case DRAGOON_SUPINE ->
            {
                lie(-1, BACK_DEEP);
                head.zRot = 0.5F * askew;
                head.xRot = 0.1F;
                rightArm.zRot = 1.5F + 0.3F * askew;
                leftArm.zRot = -0.7F;
                leftArm.xRot = -0.25F;
                rightLeg.xRot = -0.5F;
                leftLeg.zRot = -0.22F;
            }
            case DRAGOON_SLUMPED ->
            {
                root.y = FLOOR - 9;
                root.z = 3;
                rightLeg.xRot = -1.42F;
                leftLeg.xRot = -1.5F;
                rightLeg.yRot = 0.28F;
                leftLeg.yRot = -0.35F;
                body.xRot = head.xRot = 0.12F;
                head.xRot = 0.75F;
                head.zRot = 0.25F * askew;
                rightArm.xRot = -0.55F;
                rightArm.zRot = 0.28F;
                leftArm.xRot = -0.2F;
                leftArm.zRot = -0.3F;
            }
            case DRAGOON_HALVED ->
            {
                lie(1, state.legs ? 3 : FRONT_DEEP);
                body.visible = head.visible = rightArm.visible = leftArm.visible = !state.legs;
                rightLeg.visible = leftLeg.visible = state.legs;
                if (state.legs)
                {
                    root.z += 8;
                    root.x = 5 * askew;
                    root.yRot = 0.45F * askew;
                    rightLeg.zRot = 0.2F;
                    leftLeg.zRot = -0.35F;
                }
                else
                {
                    root.z -= 5;
                    root.yRot = -0.3F * askew;
                    // Still dragging itself on when it stopped
                    rightArm.zRot = 2.8F;
                    leftArm.zRot = -2.2F;
                    head.xRot = -0.4F;
                }
            }
            case DRAGOON_PRESSED ->
            {
                root.y = 19;
                root.xRot = 0.14F;
                root.zRot = 0.12F * askew;
                rightLeg.visible = leftLeg.visible = false;
                head.xRot = -0.55F;
                head.yRot = 0.3F * askew;
                rightArm.xRot = -2.1F;
                rightArm.zRot = 0.5F;
                leftArm.xRot = -1.45F;
                leftArm.zRot = -0.75F;
            }
            default ->
            {
                lie(1, FRONT_DEEP);
                head.yRot = 0.5F * askew;
                head.xRot = -0.15F;
                rightArm.zRot = 2.6F;
                leftArm.zRot = -0.5F - 0.3F * askew;
                rightLeg.zRot = 0.15F;
                leftLeg.zRot = -0.3F;
            }
        }
    }

    /** Laid flat, on its face or on its back, its middle over the block it lies on. */
    private void lie(int side, float deep)
    {
        root.xRot = side * Mth.HALF_PI;
        root.y = FLOOR - deep;
        root.z = -side * MIDDLE;
    }
}
