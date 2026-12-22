package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.SecurityMobRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A tall, narrow gunner on long legs: a slim iron frame with a boiler on its back, a small helmed head with a rangefinder of three amber lenses stacked
 * before its right eye, and a long steam rifle, its stock at its right shoulder and a steam cylinder under its barrel. Asleep, it stands with the rifle's
 * muzzle grounded before it; awake, it holds it low across its body, and laying a shot, it shoulders it along its aim as its lenses turn. Clubbing, it
 * swings the rifle upright and drives its butt forward.
 * <p>
 * The rifle turns at its shoulder where {@link net.voxelindustry.voidheart.common.content.underway.security.Gunlayer} has the way of a round leave from.
 */
public class GunlayerModel extends EntityModel<SecurityMobRenderState.Gunlayer>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "gunlayer"), "main");

    private static final float WALK_RATE = 0.55F;
    private static final float WALK_REACH = 0.45F;
    /** Asleep, its rifle's muzzle rests on the floor before it and its head is bowed; awake, it holds the rifle low and across. */
    private static final float RIFLE_GROUNDED = 1.25F;
    private static final float RIFLE_LOW = 0.6F;
    private static final float RIFLE_ACROSS = 0.35F;
    private static final float HEAD_BOWED = 0.35F;
    /** Its arms hold the rifle: the right at its grip, elbow down, the left reaching along it to the cylinder. */
    private static final float RIGHT_UPPER = 0.35F;
    private static final float RIGHT_FORE = -1.75F;
    private static final float LEFT_UPPER = -1.0F;
    private static final float LEFT_FORE = -0.45F;
    private static final float LEFT_IN = -0.35F;
    /** Clubbing, the rifle swings upright and its butt drives forward this far, in model pixels, as it leans in. */
    private static final float CLUB_THRUST = 6;
    private static final float CLUB_LEAN = 0.3F;
    /** How fast each of its lenses turns against the last as it ranges. */
    private static final float[] LENS_RATES = { 1.0F, -1.6F, 2.3F };

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart[] lenses = new ModelPart[3];
    private final ModelPart rifle;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public GunlayerModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        var rangefinder = head.getChild("rangefinder");
        for (int i = 0; i < lenses.length; i++)
            lenses[i] = rangefinder.getChild("lens_" + i);
        rifle = body.getChild("rifle");
        rightArm = body.getChild("right_arm");
        rightForearm = rightArm.getChild("forearm");
        leftArm = body.getChild("left_arm");
        leftForearm = leftArm.getChild("forearm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // A slim frame over narrow hips, its boiler on its back
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -13, -2.5F, 8, 12, 5)
                        .texOffs(26, 0).addBox(-2.5F, -12, 2.5F, 5, 9, 3)
                        .texOffs(26, 12).addBox(-3.5F, -1, -2, 7, 3, 4, ModelBoxes.PROUD),
                PartPose.offset(0, 7, 0));

        // A small head under a helm whose brim juts over its face
        var head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(42, 0).addBox(-2.5F, -7, -3, 5, 7, 5)
                        .texOffs(62, 0).addBox(-3, -9, -3.5F, 6, 2, 6),
                PartPose.offset(0, -13, 0));
        // The rangefinder: a brass collar round its right eye, and three amber lenses stacked before it, each a little further out
        var rangefinder = head.addOrReplaceChild("rangefinder", CubeListBuilder.create()
                        .texOffs(86, 0).addBox(-1.5F, -1.5F, -2, 3, 3, 2),
                PartPose.offset(-1.2F, -5, -3));
        for (int i = 0; i < 3; i++)
            rangefinder.addOrReplaceChild("lens_" + i, CubeListBuilder.create().texOffs(86, 5).addBox(-1.5F, -1.5F, -0.5F, 3, 3, 1),
                    PartPose.offset(0, 0, -2.6F - i * 1.2F));

        // The rifle turns at its right shoulder: a stock behind, the receiver, a steam cylinder slung under a long barrel, and a muzzle brake
        body.addOrReplaceChild("rifle", CubeListBuilder.create()
                        .texOffs(0, 17).addBox(-1, -1, 0, 2, 3, 5)
                        .texOffs(14, 19).addBox(-1.5F, -1.5F, -7, 3, 3, 7)
                        .texOffs(34, 19).addBox(-1, 1.5F, -15, 2, 2, 8)
                        .texOffs(0, 29).addBox(-0.5F, -0.5F, -23, 1, 1, 16)
                        .texOffs(54, 19).addBox(-1, -1, -24, 2, 2, 2),
                PartPose.offset(-2, -14, -2));

        // Long arms in two pieces, a pauldron at each shoulder
        var rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(98, 0).addBox(-1.5F, -1, -1.5F, 3, 7, 3)
                        .texOffs(98, 10).addBox(-2, -1.5F, -2, 4, 3, 4, ModelBoxes.PROUD),
                PartPose.offset(-5.5F, -12, 0));
        rightArm.addOrReplaceChild("forearm", CubeListBuilder.create().texOffs(110, 0).addBox(-1.5F, 0, -1.5F, 3, 7, 3), PartPose.offset(0, 6, 0));
        var leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(98, 0).addBox(-1.5F, -1, -1.5F, 3, 7, 3)
                        .texOffs(98, 10).addBox(-2, -1.5F, -2, 4, 3, 4, ModelBoxes.PROUD),
                PartPose.offset(5.5F, -12, 0));
        leftArm.addOrReplaceChild("forearm", CubeListBuilder.create().mirror().texOffs(110, 0).addBox(-1.5F, 0, -1.5F, 3, 7, 3), PartPose.offset(0, 6, 0));

        // Long legs on narrow feet
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(114, 10).addBox(-1.5F, -1, -1.5F, 3, 16, 3)
                        .texOffs(62, 8).addBox(-2, 15, -3.5F, 4, 2, 5),
                PartPose.offset(-2, 7, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(114, 10).addBox(-1.5F, -1, -1.5F, 3, 16, 3)
                        .texOffs(62, 8).addBox(-2, 15, -3.5F, 4, 2, 5),
                PartPose.offset(2, 7, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(SecurityMobRenderState.Gunlayer state)
    {
        super.setupAnim(state);
        float up = Mth.clamp(state.wake * 2 - 1, 0, 1);
        float yaw = state.yRot * Mth.DEG_TO_RAD;
        float pitch = state.xRot * Mth.DEG_TO_RAD;

        head.yRot = yaw * up;
        head.xRot = Mth.lerp(up, HEAD_BOWED, pitch);
        for (int i = 0; i < lenses.length; i++)
            lenses[i].zRot = state.lenses * LENS_RATES[i];

        // Grounded asleep, low across its body awake, shouldered along its aim as it lays
        float restPitch = Mth.lerp(up, RIFLE_GROUNDED, RIFLE_LOW);
        float restYaw = RIFLE_ACROSS * up;
        rifle.xRot = Mth.lerp(state.shoulder, restPitch, pitch);
        rifle.yRot = Mth.lerp(state.shoulder, restYaw, yaw);

        if (state.club > 0)
        {
            // Swung upright as it draws back, then driven butt first
            float raise = Mth.clamp(state.club * 2, 0, 1);
            float drive = Mth.sin(Mth.clamp(state.club * 2 - 1, 0, 1) * Mth.PI);
            rifle.xRot = Mth.lerp(raise, rifle.xRot, -Mth.HALF_PI);
            rifle.yRot = Mth.lerp(raise, rifle.yRot, 0);
            rifle.z -= drive * CLUB_THRUST;
            body.xRot = drive * CLUB_LEAN - (1 - drive) * raise * CLUB_LEAN * 0.5F;
        }

        // Its arms follow the rifle
        rightArm.xRot = RIGHT_UPPER + rifle.xRot * 0.5F;
        rightArm.yRot = rifle.yRot * 0.5F;
        rightForearm.xRot = RIGHT_FORE + rifle.xRot * 0.5F;
        leftArm.xRot = LEFT_UPPER + rifle.xRot;
        leftArm.yRot = LEFT_IN + rifle.yRot;
        leftForearm.xRot = LEFT_FORE;

        if (up <= 0)
            return;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed;
        rightLeg.xRot = stride * WALK_REACH;
        leftLeg.xRot = -stride * WALK_REACH;
        SecurityKick.pose(rightLeg, state.kick);
    }
}
