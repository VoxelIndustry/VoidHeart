package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.PendulumRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A heavy bob of voidstone girt with bronze, hung from the shackle in its crown, tapering to a point below and widest at its bronze band, where its one
 * eye stands out of its front. Its long arms hang folded at its sides, each forearm folded up along its upper arm with a hooked blade at its end; lashing,
 * they swing out level to either side, straighten and sweep across before it, then fold again. The whole bob leans along its chain from the shackle.
 * Its winch is a model of its own, a drum between two hangers, drawn under the ceiling where the chain is wound.
 */
public class PendulumModel extends EntityModel<PendulumRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "pendulum"), "main");
    public static final ModelLayerLocation WINCH = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "pendulum"), "winch");

    /** The bob's height, in pixels, from its point to the top of its shackle. */
    public static final float BOB_HEIGHT  = 34.7F;
    /** Where on the bob its shoulders are, from the top of its shackle, and how far out to either side. */
    private static final float SHOULDER_Y = 13;
    private static final float SHOULDER_X = 10.6F;
    private static final float UPPER_ARM  = 14;
    private static final float FOREARM    = 14;
    /** Its forearm folded up along its upper arm, a little before it. */
    private static final float FOLDED     = -2.95F;
    /** How far past its front its arms sweep. */
    private static final float SWEEP_PAST = 0.3F;
    /** Its lash: its arms swing out and straighten until this far through, sweep across until this far, then fold back. */
    private static final float WIND_END   = 0.35F;
    private static final float SWEEP_END  = 0.55F;
    private static final float SWAY_RATE  = 0.05F;
    private static final float SWAY       = 0.04F;

    private final ModelPart bob;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightForearm;
    private final ModelPart leftForearm;

    public PendulumModel(ModelPart root)
    {
        super(root);
        bob = root.getChild("bob");
        rightArm = bob.getChild("right_arm");
        leftArm = bob.getChild("left_arm");
        rightForearm = rightArm.getChild("forearm");
        leftForearm = leftArm.getChild("forearm");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // From the top of its shackle down: each piece sunk a little into the one under it, so no two faces share a plane
        var bob = root.addOrReplaceChild("bob", CubeListBuilder.create()
                        .texOffs(116, 0).addBox(-1, 0, -1, 2, 3, 2)
                        .texOffs(52, 24).addBox(-4, 2.95F, -4, 8, 3, 8)
                        .texOffs(64, 0).addBox(-7, 5.9F, -6, 14, 6, 12)
                        .texOffs(0, 0).addBox(-9, 11.85F, -7, 18, 10, 14)
                        .texOffs(0, 24).addBox(-7, 21.8F, -6, 14, 7, 12)
                        .texOffs(84, 25).addBox(-4, 28.75F, -4, 8, 4, 8)
                        .texOffs(64, 18).addBox(-2, 32.7F, -2, 4, 2, 4)
                        // Its eye, standing out of the band's front
                        .texOffs(96, 18).addBox(-3, 14, -7.95F, 6, 6, 1),
                PartPose.offset(0, 24 - BOB_HEIGHT, 0));

        for (int sign : new int[] { -1, 1 })
        {
            var name = sign < 0 ? "right_arm" : "left_arm";
            var arm = bob.addOrReplaceChild(name, CubeListBuilder.create().mirror(sign > 0)
                            .texOffs(0, 43).addBox(-1.5F, -1.5F, -1.5F, 3, UPPER_ARM + 1.5F, 3),
                    PartPose.offset(sign * SHOULDER_X, SHOULDER_Y, 0));
            var forearm = arm.addOrReplaceChild("forearm", CubeListBuilder.create().mirror(sign > 0)
                            .texOffs(12, 43).addBox(-1, -1, -1, 2, FOREARM + 1, 2),
                    PartPose.offsetAndRotation(0, UPPER_ARM - 1, -1.6F, FOLDED, 0, 0));
            forearm.addOrReplaceChild("blade", CubeListBuilder.create().mirror(sign > 0)
                            .texOffs(20, 43).addBox(-0.5F, 0, -3, 1, 7, 4),
                    PartPose.offset(0, FOREARM - 0.5F, 0));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** Its winch, hung from the ceiling over the point its chain leaves the drum, which turns about its own middle. */
    public static LayerDefinition createWinchLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("hangers", CubeListBuilder.create()
                        .texOffs(30, 43).addBox(-8, -11.95F, -2, 2, 10, 4)
                        .texOffs(30, 43).mirror().addBox(6, -11.95F, -2, 2, 10, 4),
                PartPose.ZERO);
        root.addOrReplaceChild("drum", CubeListBuilder.create()
                        .texOffs(42, 43).addBox(-6, -3, -3, 12, 6, 6, new CubeDeformation(-0.05F, 0, 0)),
                PartPose.offset(0, -3, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(PendulumRenderState state)
    {
        super.setupAnim(state);
        bob.xRot = state.leanForward;
        bob.zRot = -state.leanRight;

        float sway = Mth.sin(state.ageInTicks * SWAY_RATE) * SWAY;
        float lash = state.lash;
        float raise;
        float spread;
        float fold;
        if (lash <= 0)
        {
            raise = 0;
            spread = 0;
            fold = FOLDED + sway;
        }
        else if (lash < WIND_END)
        {
            float t = smooth(lash / WIND_END);
            raise = -Mth.HALF_PI * t;
            spread = Mth.HALF_PI * t;
            fold = Mth.lerp(t, FOLDED, 0);
        }
        else if (lash < SWEEP_END)
        {
            float t = smooth((lash - WIND_END) / (SWEEP_END - WIND_END));
            raise = -Mth.HALF_PI;
            spread = Mth.lerp(t, Mth.HALF_PI, -SWEEP_PAST);
            fold = 0;
        }
        else
        {
            float t = smooth((lash - SWEEP_END) / (1 - SWEEP_END));
            raise = Mth.lerp(t, -Mth.HALF_PI, 0);
            spread = Mth.lerp(t, -SWEEP_PAST, 0);
            fold = Mth.lerp(t, 0, FOLDED);
        }
        // Its right arm swings out to its right, at -x, and its left to +x, each then sweeping across its front
        rightArm.xRot = raise;
        rightArm.yRot = spread;
        leftArm.xRot = raise;
        leftArm.yRot = -spread;
        rightForearm.xRot = fold;
        leftForearm.xRot = fold;
    }

    private static float smooth(float t)
    {
        return t * t * (3 - 2 * t);
    }
}
