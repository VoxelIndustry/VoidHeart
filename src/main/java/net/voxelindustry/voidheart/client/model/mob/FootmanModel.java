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
import net.voxelindustry.voidheart.client.render.state.FootmanRenderState;
import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanBalance;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Footman's body: thin limbs and a hood of ink with nothing in it, a short mantle of dark steel, a skirt torn to strips, and a glaive as tall as itself.
 * At its post it stands to attention, the glaive upright; hunting it holds it level in both hands, and strikes by bringing it over its hood and down. Its mask is a
 * model of its own ({@link FootmanMaskModel}), as it outlasts the body. The texture is laid out with {@code .claude/tools/footman_textures.lua}.
 */
public class FootmanModel extends EntityModel<FootmanRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "footman"), "main");

    private static final float WALK_RATE = 0.8F, WALK_REACH = 0.55F;
    // Both hands on a shaft held level before it, its blade ahead and a little up. The glaive turns with the arm, so its own turn makes up for the arm's
    private static final float HOLD_ARM = -0.95F, HOLD_IN = 0.15F, HOLD_SUPPORT = -1.15F, HOLD_SUPPORT_IN = 0.75F, LEVEL = 2.15F;
    // Back over its hood, and brought down past level
    private static final float UP_ARM = -2.75F, UP_LEVEL = 2.35F, DOWN_ARM = -0.75F, DOWN_LEVEL = 2.5F;
    /** How long the glaive takes going up, holds its foe's eye, and takes coming down on the tick the blow lands, then to be drawn back. */
    private static final float RISES = 5, FALLS = 2.5F, DRAWN = 9;
    private static final float LEAN_UP = -0.12F, LEAN_DOWN = 0.32F;
    private static final float ATTENTION_IN = 0.05F;
    private static final float SKIRT_FOLLOW = 0.7F, SKIRT_SWAY = 0.045F, HOOD_SWAY = 0.012F;
    private static final float FIST_Y = 11, FIST_Z = -1.6F;

    private final ModelPart body, head, rightArm, leftArm, rightLeg, leftLeg, glaive;
    private final ModelPart skirtFront, skirtBack;

    public FootmanModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        glaive = rightArm.getChild("glaive");
        skirtFront = body.getChild("skirt_front");
        skirtBack = body.getChild("skirt_back");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Leaning turns it at the hips
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-3, -12, -1.5F, 6, 12, 3)
                .texOffs(20, 18).addBox(-5, -12.5F, -3, 10, 4, 6), PartPose.offset(0, 12, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -8, -3.5F, 7, 8, 7, new CubeDeformation(0, -0.6F, 0))
                .texOffs(30, 0).addBox(-2.5F, -6.8F, 2.5F, 5, 7, 2), PartPose.offset(0, -12, 0));

        body.addOrReplaceChild("skirt_front", CubeListBuilder.create().texOffs(56, 18).addBox(-3, 0, 0, 6, 10, 0, ModelBoxes.FRONT), PartPose.offset(0, -2, -1.75F));
        body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(56, 30).addBox(-3, 0, 0, 6, 12, 0, ModelBoxes.BACK), PartPose.offset(0, -3, 1.75F));

        var rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 36).addBox(-1, -1, -1, 2, 13, 2), PartPose.offset(-4.2F, -10.5F, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror().texOffs(0, 36).addBox(-1, -1, -1, 2, 13, 2), PartPose.offset(4.2F, -10.5F, 0));

        // Built along its own -y from the fist, so that it stands up from a hanging arm: a shaft, a socket and a long blade, its edge to the front
        rightArm.addOrReplaceChild("glaive", CubeListBuilder.create()
                .texOffs(100, 0).addBox(-0.5F, -15, -0.5F, 1, 26, 1)
                .texOffs(104, 0).addBox(-0.5F, -17, -1, 1, 2, 2, ModelBoxes.proud(3, 1, 3))
                .texOffs(110, 0).addBox(-0.5F, -26, -2, 1, 9, 3, ModelBoxes.proud(-2, 0, 0))
                .texOffs(118, 0).addBox(-0.5F, -28, -2, 1, 2, 2, ModelBoxes.proud(-4, 2, -2))
                .texOffs(118, 4).addBox(-0.5F, -29, -2, 1, 1, 1, ModelBoxes.proud(-6, 4, -4)), PartPose.offset(0, FIST_Y, FIST_Z));

        var leg = CubeListBuilder.create().texOffs(10, 36).addBox(-1, 0, -1, 2, 12, 2, new CubeDeformation(0, 0.1F, 0));
        root.addOrReplaceChild("right_leg", leg, PartPose.offset(-1.6F, 12, 0));
        root.addOrReplaceChild("left_leg", leg, PartPose.offset(1.6F, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** How far up the glaive is, 0 level to 1 over its hood, and how far down past level it has struck. */
    private static float up(float blow)
    {
        float lands = FootmanBalance.LAND_TICKS;
        if (blow < 0 || blow >= lands)
            return 0;
        if (blow < RISES)
            return ease(blow / RISES);
        return blow < lands - FALLS ? 1 : 1 - ease((blow - lands + FALLS) / FALLS);
    }

    private static float down(float blow)
    {
        float since = blow - FootmanBalance.LAND_TICKS;
        if (since < -FALLS)
            return 0;
        return since < 0 ? ease((since + FALLS) / FALLS) : 1 - ease(Math.min(1, since / DRAWN));
    }

    private static float ease(float t)
    {
        return t * t * (3 - 2 * t);
    }

    @Override
    public void setupAnim(FootmanRenderState state)
    {
        super.setupAnim(state);
        head.yRot = (state.yRot + state.hoodYaw) * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.7F;
        head.zRot = Mth.sin(state.ageInTicks * 0.05F) * HOOD_SWAY;

        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * WALK_REACH * state.walkAnimationSpeed;
        rightLeg.xRot = stride;
        leftLeg.xRot = -stride;

        if (state.atPost)
        {
            rightArm.zRot = ATTENTION_IN;
            leftArm.zRot = -ATTENTION_IN;
            leftArm.xRot = stride * 0.4F;
        }
        else
        {
            float up = up(state.blow), down = down(state.blow);
            rightArm.xRot = Mth.lerp(down, Mth.lerp(up, HOLD_ARM, UP_ARM), DOWN_ARM);
            glaive.xRot = Mth.lerp(down, Mth.lerp(up, LEVEL, UP_LEVEL), DOWN_LEVEL);
            rightArm.yRot = -HOLD_IN;
            leftArm.xRot = Mth.lerp(down, Mth.lerp(up, HOLD_SUPPORT, UP_ARM), DOWN_ARM - 0.2F);
            leftArm.yRot = HOLD_SUPPORT_IN * (1 - up * 0.5F);
            body.xRot = LEAN_UP * up + LEAN_DOWN * down;
        }
        skirtFront.xRot = -Math.abs(stride) * SKIRT_FOLLOW + Mth.sin(state.ageInTicks * 0.06F) * SKIRT_SWAY - body.xRot;
        skirtBack.xRot = Math.abs(stride) * SKIRT_FOLLOW + Mth.sin(state.ageInTicks * 0.06F + 1.4F) * SKIRT_SWAY - body.xRot;
    }

    /** How far its body leans, which carries its mask with it. */
    static float lean(FootmanRenderState state)
    {
        return state.atPost ? 0 : LEAN_UP * up(state.blow) + LEAN_DOWN * down(state.blow);
    }
}
