package net.voxelindustry.voidheart.client.model.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.VotaryRenderState;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Votary: a tall figure in a robe falling to the floor in two tiers, a mantle over its shoulders and a hood drawn far forward, broad and deep, with
 * nothing in it but dark and one glint at its back. A thin halo of sixteen dashes stands behind the hood, leaning back a little, and turns slowly.
 * <p>
 * At rest its forearms lie level before its belly, turned in so the cuffs of its sleeves meet. While its threads are out its arms reach out toward
 * what it looks at, a little apart, the cuffs hanging open from the wrists, and the halo turns faster; casting, its arms lift high and spread, then
 * fall back; stepping out of its veil it shudders and its hem flares and settles. The hem sways as it walks.
 * <p>
 * The cuffs meet at an angle, so no face of one shares a plane with the other's, and each part of a sleeve is a hair wider than the part before it.
 */
public class VotaryModel extends EntityModel<VotaryRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "votary"), "main");

    /** Model units from the model's pivot down to the floor, where its hem rests. */
    private static final float FLOOR = 24;
    /** The hood sits this far back, so its back doesn't share a plane with the mantle's. */
    private static final float HOOD_BACK = 0.3F;

    private static final int   HALO_DASHES  = 16;
    private static final float DASH_SPACING = Mth.TWO_PI / HALO_DASHES;
    private static final float HALO_RADIUS  = 7;
    private static final float HALO_UP      = -5;
    private static final float HALO_BACK    = 7;
    private static final float HALO_TILT    = -0.2F;
    private static final float HALO_TURN    = 0.015F;
    /** Its faster turn while the threads are out, kept within one dash's spacing: the ring looks the same a dash on, so it never jumps. */
    private static final float HALO_HASTE   = 0.07F;

    // A sleeve: where it hangs from the shoulder, the elbow down the upper sleeve, the wrist along the forearm and the cuff's mouth past that
    private static final float SHOULDER_X = 6;
    private static final float SHOULDER_Y = -2.3F;
    private static final float ELBOW      = 6;
    private static final float WRIST      = 5;
    private static final float CUFF       = 4;

    // At rest the forearms lie level, turned in so the cuffs meet before its belly
    private static final float REST_ARM    = -0.1F;
    private static final float REST_SPREAD = 0.05F;
    private static final float FOLD_IN     = 0.66F;

    // Unwinding, its arms reach out toward what it looks at, a little apart, the elbows nearly straight and the cuffs hanging open
    private static final float REACH_ARM   = -Mth.HALF_PI;
    private static final float REACH_APART = 0.15F;
    private static final float REACH_ELBOW = Mth.HALF_PI + 0.15F;
    private static final float REACH_DROOP = 0.5F;
    private static final float REACH_TICKS = 8;
    private static final float REACH_TURN  = 50 * Mth.DEG_TO_RAD;

    // Casting, its arms lift high and spread, hold, then fall back
    private static final float CAST_ARM    = -2.7F;
    private static final float CAST_SPREAD = 0.6F;
    private static final float CAST_DROOP  = 0.6F;
    private static final float CAST_RISE   = 5;
    private static final float CAST_HOLD   = 11;
    private static final float CAST_TICKS  = 20;

    // Stepping out of its veil it shudders, its hem flared and settling
    private static final float VEIL_TICKS   = 20;
    private static final float VEIL_SHUDDER = 0.9F;
    private static final float VEIL_LEAN    = 0.06F;
    private static final float VEIL_RATE    = 2.3F;
    private static final float VEIL_FLARE   = 0.14F;

    private static final float WALK_RATE     = 0.6F;
    private static final float HEM_SWING     = 0.16F;
    private static final float HEM_IDLE      = 0.025F;
    private static final float HEM_IDLE_RATE = 0.05F;
    private static final float HEAD_TURN     = 40 * Mth.DEG_TO_RAD;
    private static final float HEAD_PITCH    = 0.6F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart spin;
    private final ModelPart hem;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart rightCuff;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart leftCuff;
    private final ModelPart[] rightChain;
    private final ModelPart[] leftChain;

    public VotaryModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        var robe = body.getChild("robe");
        head = robe.getChild("head");
        spin = head.getChild("halo").getChild("spin");
        hem = robe.getChild("hem");
        rightArm = robe.getChild("right_arm");
        rightForearm = rightArm.getChild("forearm");
        rightCuff = rightForearm.getChild("cuff");
        leftArm = robe.getChild("left_arm");
        leftForearm = leftArm.getChild("forearm");
        leftCuff = leftForearm.getChild("cuff");
        rightChain = new ModelPart[] { root, body, robe, rightArm, rightForearm, rightCuff };
        leftChain = new ModelPart[] { root, body, robe, leftArm, leftForearm, leftCuff };
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Pivoted at its feet so it leans from the floor; the robe's frame is the model's own
        var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, FLOOR, 0));
        var robe = body.addOrReplaceChild("robe", CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-6.5F, -4, -4, 13, 3, 8)
                        .texOffs(42, 20).addBox(-5, -1.5F, -3, 10, 8, 6)
                        .texOffs(74, 20).addBox(-5.5F, 6, -3.5F, 11, 8, 7)
                        .texOffs(88, 0).addBox(-4.5F, -3, 3.6F, 9, 7, 1),
                PartPose.offset(0, -FLOOR, 0));

        // The hood: a roof with a brim, two sides and a back, open at the front onto the dark inside
        var head = robe.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, -10, -7, 10, 1, 11)
                        .texOffs(42, 0).addBox(-5, -9, -6, 1, 9, 10)
                        .texOffs(42, 0).mirror().addBox(4, -9, -6, 1, 9, 10).mirror(false)
                        .texOffs(64, 0).addBox(-4, -9, 3, 8, 9, 1),
                PartPose.offset(0, -3, HOOD_BACK));
        var halo = head.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offsetAndRotation(0, HALO_UP, HALO_BACK, HALO_TILT, 0, 0));
        var spin = halo.addOrReplaceChild("spin", CubeListBuilder.create(), PartPose.ZERO);
        for (int i = 0; i < HALO_DASHES; i++)
        {
            float angle = i * DASH_SPACING;
            spin.addOrReplaceChild("dash_" + i, CubeListBuilder.create().texOffs(82, 0).addBox(-1, -0.5F, -0.5F, 2, 1, 1),
                    PartPose.offsetAndRotation(Mth.cos(angle) * HALO_RADIUS, Mth.sin(angle) * HALO_RADIUS, 0, 0, 0, angle + Mth.HALF_PI));
        }

        robe.addOrReplaceChild("hem", CubeListBuilder.create().texOffs(0, 36).addBox(-6.5F, 0, -4.5F, 13, 11, 9), PartPose.offset(0, 13, 0));

        arm(robe, "right_arm", 1);
        arm(robe, "left_arm", -1);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /**
     * An upper sleeve hanging from the shoulder, a forearm a hair wider from the elbow and a cuff wider still from the wrist, in their rest pose.
     *
     * @param side 1 for the right arm, -1 for the left
     */
    private static void arm(PartDefinition robe, String name, float side)
    {
        boolean left = side < 0;
        var arm = robe.addOrReplaceChild(name, CubeListBuilder.create().mirror(left).texOffs(44, 36).addBox(-2, -1.5F, -2, 4, 8, 4, new CubeDeformation(-0.2F)),
                PartPose.offsetAndRotation(-side * SHOULDER_X, SHOULDER_Y, 0, REST_ARM, 0, side * REST_SPREAD));
        var forearm = arm.addOrReplaceChild("forearm", CubeListBuilder.create().mirror(left).texOffs(60, 36).addBox(-2, -2, -WRIST, 4, 4, WRIST,
                new CubeDeformation(0.1F)), PartPose.offsetAndRotation(0, ELBOW, 0, -REST_ARM, -side * FOLD_IN, 0));
        forearm.addOrReplaceChild("cuff", CubeListBuilder.create().mirror(left).texOffs(78, 36).addBox(-2.5F, -2.5F, -CUFF, 5, 5, CUFF),
                PartPose.offset(0, 0, -WRIST));
    }

    @Override
    public void setupAnim(VotaryRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks + state.seed * 7;

        head.yRot = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -HEAD_TURN, HEAD_TURN);
        head.xRot = state.xRot * Mth.DEG_TO_RAD * HEAD_PITCH;
        float haste = state.unwindAge >= 0 ? (state.unwindAge * HALO_HASTE) % DASH_SPACING : 0;
        spin.zRot = age * HALO_TURN + haste;

        hem.xRot = Mth.cos(state.walkAnimationPos * WALK_RATE) * HEM_SWING * state.walkAnimationSpeed + Mth.sin(age * HEM_IDLE_RATE) * HEM_IDLE;

        float reach = state.unwindAge >= 0 ? smooth(state.unwindAge / REACH_TICKS) : 0;
        float cast = cast(state.castAge);
        float yaw = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -REACH_TURN, REACH_TURN);
        float pitch = state.xRot * Mth.DEG_TO_RAD;
        pose(rightArm, rightForearm, rightCuff, 1, reach, cast, yaw, pitch);
        pose(leftArm, leftForearm, leftCuff, -1, reach, cast, yaw, pitch);

        if (state.veilAge >= 0)
        {
            float fade = Math.max(0, 1 - state.veilAge / VEIL_TICKS);
            body.x += Mth.sin(state.veilAge * VEIL_RATE) * VEIL_SHUDDER * fade;
            body.zRot += Mth.sin(state.veilAge * VEIL_RATE * 1.3F) * VEIL_LEAN * fade;
            hem.xScale = hem.zScale = 1 + VEIL_FLARE * fade;
        }
    }

    /** Folded, reaching and casting, blended in that order. */
    private static void pose(ModelPart arm, ModelPart forearm, ModelPart cuff, float side, float reach, float cast, float yaw, float pitch)
    {
        float armX = Mth.lerp(reach, REST_ARM, REACH_ARM + pitch);
        float armY = Mth.lerp(reach, 0, yaw + side * REACH_APART);
        float armZ = side * REST_SPREAD * (1 - reach);
        float foreX = Mth.lerp(reach, -REST_ARM, REACH_ELBOW);
        float foreY = Mth.lerp(reach, -side * FOLD_IN, 0);
        float droop = reach * REACH_DROOP;

        arm.xRot = Mth.lerp(cast, armX, CAST_ARM);
        arm.yRot = Mth.lerp(cast, armY, 0);
        arm.zRot = Mth.lerp(cast, armZ, side * CAST_SPREAD);
        forearm.xRot = Mth.lerp(cast, foreX, Mth.HALF_PI);
        forearm.yRot = Mth.lerp(cast, foreY, 0);
        cuff.xRot = Mth.lerp(cast, droop, CAST_DROOP);
    }

    /** How far into its cast it stands: rising, held, then falling back. */
    private static float cast(float age)
    {
        if (age < 0 || age >= CAST_TICKS)
            return 0;
        if (age < CAST_RISE)
            return smooth(age / CAST_RISE);
        if (age < CAST_HOLD)
            return 1;
        return 1 - smooth((age - CAST_HOLD) / (CAST_TICKS - CAST_HOLD));
    }

    private static float smooth(float t)
    {
        float c = Mth.clamp(t, 0, 1);
        return c * c * (3 - 2 * c);
    }

    /** Where its sleeves' mouths open, in blocks in the model's own frame, as posed for {@code state}. */
    public void sleeveMouths(VotaryRenderState state, Vector3f right, Vector3f left)
    {
        setupAnim(state);
        mouth(rightChain, right);
        mouth(leftChain, left);
    }

    private static void mouth(ModelPart[] chain, Vector3f at)
    {
        var pose = new PoseStack();
        for (var part : chain)
            part.translateAndRotate(pose);
        pose.last().pose().transformPosition(0, 0, -CUFF / 16, at);
    }
}
