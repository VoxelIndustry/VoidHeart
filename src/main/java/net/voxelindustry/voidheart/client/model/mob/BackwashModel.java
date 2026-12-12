package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.BackwashRenderState;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Backwash: one long pale arm standing out of the tide, an upper arm, a thinner forearm bent at the elbow, and an open hand of four jointed fingers and a
 * thumb, each tipped with a dark nail. Waiting, it sways and its fingers flex; rearing, it leans back with its hand thrown open; holding, it reaches down
 * at whoever it seized with its fingers clenched, trembling with the pull. Its texture comes from {@code .claude/tools/backwash_texture.lua}.
 */
public class BackwashModel extends EntityModel<BackwashRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "backwash"), "main");

    /** How tall it stands, in blocks, which its renderer sinks it by while it rises and sinks. */
    public static final float HEIGHT = 56 / 16F;

    private static final float UPPER   = 24;
    private static final float FORE    = 18;
    private static final float PALM    = 5;
    private static final float FINGER  = 5;
    private static final float[] FINGER_X = {-1.9F, -0.65F, 0.65F, 1.9F};

    /** Its sway, how far and how fast, and how its fingers flex while it waits. */
    private static final float SWAY        = 0.12F;
    private static final float SWAY_RATE   = 0.07F;
    private static final float FLEX        = 0.25F;
    private static final float FLEX_RATE   = 0.11F;
    private static final float WAIT_ELBOW  = 0.25F;
    private static final float WAIT_CURL   = 0.35F;
    /** Rearing back: the lean, the elbow, the hand thrown open. */
    private static final float REAR_LEAN   = -0.4F;
    private static final float REAR_ELBOW  = -0.55F;
    private static final float REAR_OPEN   = -0.35F;
    /** Reaching down at whoever it holds, how fast it strikes into that reach, its clenched fingers and how it trembles. */
    private static final float HOLD_LEAN   = 0.65F;
    private static final float HOLD_ELBOW  = 0.75F;
    private static final float HOLD_WRIST  = 0.45F;
    private static final float HOLD_CURL   = 1.2F;
    private static final float HOLD_TIP    = 1.0F;
    private static final float STRIKE_TICKS = 3;
    private static final float TREMBLE     = 0.04F;
    private static final float TREMBLE_RATE = 1.7F;
    /** Rising, it claws up out of the tide; sinking, its hand closes. */
    private static final float RISE_CLAW   = -0.2F;
    private static final float SINK_CURL   = 1.3F;

    private final ModelPart upper;
    private final ModelPart fore;
    private final ModelPart hand;
    private final ModelPart[] fingers = new ModelPart[FINGER_X.length];
    private final ModelPart[] tips    = new ModelPart[FINGER_X.length];
    private final ModelPart thumb;
    private final ModelPart thumbTip;

    public BackwashModel(ModelPart root)
    {
        super(root);
        upper = root.getChild("upper");
        fore = upper.getChild("fore");
        hand = fore.getChild("hand");
        for (int i = 0; i < FINGER_X.length; i++)
        {
            fingers[i] = hand.getChild("finger_" + i);
            tips[i] = fingers[i].getChild("tip");
        }
        thumb = hand.getChild("thumb");
        thumbTip = thumb.getChild("tip");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Each piece sinks a pixel into the one it grows from, so no two share a face; the joints' last pieces sit a hair inside theirs
        var upper = root.addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -UPPER, -2, 4, UPPER, 4), PartPose.offset(0, 24, 0));
        var fore = upper.addOrReplaceChild("fore", CubeListBuilder.create().texOffs(16, 0).addBox(-1.5F, -FORE, -1.5F, 3, FORE + 1, 3),
                PartPose.offset(0, -UPPER, 0));
        var hand = fore.addOrReplaceChild("hand", CubeListBuilder.create().texOffs(28, 0).addBox(-2.5F, -PALM, -1, 5, PALM + 1, 2),
                PartPose.offset(0, -FORE, 0));
        for (int i = 0; i < FINGER_X.length; i++)
            jointed(hand, "finger_" + i, 28, 10, FINGER, 4, PartPose.offset(FINGER_X[i], -PALM, 0));
        jointed(hand, "thumb", 36, 10, 4, 3, PartPose.offsetAndRotation(2.0F, -2, 0, 0, 0, 0.6F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** A finger of two joints, its first sunk a pixel into the palm, its nailed tip a hair inside the first. */
    private static void jointed(PartDefinition hand, String name, int u, int v, float first, float second, PartPose pose)
    {
        var finger = hand.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(-0.5F, -first, -0.5F, 1, first + 1, 1), pose);
        finger.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(u + 4, v).addBox(-0.5F, -second, -0.5F, 1, second + 1, 1, ModelBoxes.SUNK),
                PartPose.offset(0, -first, 0));
    }

    @Override
    public void setupAnim(BackwashRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float sway = Mth.sin(age * SWAY_RATE) * SWAY;
        float flex = (Mth.sin(age * FLEX_RATE) * 0.5F + 0.5F) * FLEX;
        upper.zRot = sway;
        upper.xRot = Mth.sin(age * SWAY_RATE * 0.7F + 1) * SWAY * 0.5F;
        fore.xRot = WAIT_ELBOW;
        fore.zRot = -sway * 0.6F;
        hand.xRot = 0;
        float curl = WAIT_CURL + flex;
        float tip = curl * 0.6F;

        switch (state.state)
        {
            case Backwash.RISING ->
            {
                curl = RISE_CLAW + flex * 0.5F;
                tip = curl;
                fore.xRot = WAIT_ELBOW * 0.5F;
            }
            case Backwash.REARING ->
            {
                float rear = smooth(state.stateAge / Backwash.REAR_TICKS);
                upper.xRot = Mth.lerp(rear, upper.xRot, REAR_LEAN);
                upper.zRot = Mth.lerp(rear, sway, 0);
                fore.xRot = Mth.lerp(rear, WAIT_ELBOW, REAR_ELBOW);
                hand.xRot = rear * REAR_OPEN * 0.5F;
                curl = Mth.lerp(rear, curl, REAR_OPEN);
                tip = Mth.lerp(rear, tip, REAR_OPEN * 0.5F);
            }
            case Backwash.HOLDING ->
            {
                float strike = smooth(state.stateAge / STRIKE_TICKS);
                float tremble = Mth.sin(age * TREMBLE_RATE) * TREMBLE * strike;
                upper.xRot = Mth.lerp(strike, REAR_LEAN, HOLD_LEAN) + tremble;
                upper.zRot = tremble;
                fore.xRot = Mth.lerp(strike, REAR_ELBOW, HOLD_ELBOW);
                fore.zRot = 0;
                hand.xRot = strike * HOLD_WRIST;
                curl = Mth.lerp(strike, REAR_OPEN, HOLD_CURL);
                tip = Mth.lerp(strike, 0, HOLD_TIP);
            }
            case Backwash.SINKING ->
            {
                float sink = smooth(state.stateAge / Backwash.SINK_TICKS);
                curl = Mth.lerp(sink, curl, SINK_CURL);
                tip = Mth.lerp(sink, tip, SINK_CURL * 0.8F);
            }
            default ->
            {
            }
        }

        for (int i = 0; i < fingers.length; i++)
        {
            // Each finger a little out of step with the next, so the hand never closes like a hinge
            float lag = 1 + (i - 1.5F) * 0.08F;
            fingers[i].xRot = curl * lag;
            tips[i].xRot = tip * lag;
            fingers[i].zRot = (i - 1.5F) * 0.06F;
        }
        thumb.xRot = curl * 0.6F;
        thumb.zRot = 0.6F - Math.max(0, curl) * 0.35F;
        thumbTip.xRot = tip * 0.5F;
    }

    private static float smooth(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
