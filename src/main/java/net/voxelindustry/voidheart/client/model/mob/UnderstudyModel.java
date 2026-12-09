package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.mob.UnderstudyRenderState;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire.Act;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Understudy: a tailor's dummy on a jointed wooden frame. A blank linen head, a padded dress form for a torso, and limbs of turned dowels with
 * ball joints, laid out on a player's pivots so a copy of its foe's armour sits on it as on them. Each act it has learned has a gilded stage prop that
 * appears in its hand: a sword, an axe, a trident, a mace in the right and a bow in the left. In the light, every act opens on a flourish.
 */
public class UnderstudyModel extends HumanoidModel<UnderstudyRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "understudy"), "main");

    private static final float HALF_PI = Mth.HALF_PI;
    private static final net.minecraft.client.model.geom.builders.CubeDeformation MACE_GROWTH = ModelBoxes.proud(2, 2, 2);

    /** The flourish: right arm flung up, left arm out, a turn of the body. */
    private static final float FLOURISH_RAISE = -2.7F;
    private static final float FLOURISH_SPREAD = -1.1F;
    private static final float FLOURISH_TWIST = 0.5F;

    private static final float SLAP_DRAW = -1.0F;
    private static final float SWORD_RAISE = -2.3F;
    private static final float SWORD_TURN = 0.7F;
    private static final float AXE_RAISE = -3.0F;
    private static final float THRUST_DRAW = 0.7F;
    private static final float MACE_RAISE = -3.0F;
    private static final float LEARN_TILT = 0.35F;

    private final ModelPart sword;
    private final ModelPart axe;
    private final ModelPart trident;
    private final ModelPart mace;
    private final ModelPart bow;

    public UnderstudyModel(ModelPart root)
    {
        super(root);
        sword = rightArm.getChild("sword");
        axe = rightArm.getChild("axe");
        trident = rightArm.getChild("trident");
        mace = rightArm.getChild("mace");
        bow = leftArm.getChild("bow");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3, -8, -3, 6, 8, 6)
                .texOffs(24, 0).addBox(-1.5F, -0.5F, -1.5F, 3, 2, 3), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-4, 0, -2.5F, 8, 6, 5)
                .texOffs(26, 16).addBox(-3, 6, -2, 6, 3, 4)
                .texOffs(0, 28).addBox(-4, 9, -2.5F, 8, 3, 5), PartPose.ZERO);

        var rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(48, 0).addBox(-2.5F, -2.5F, -1.5F, 3, 3, 3)
                .texOffs(48, 6).addBox(-2, 0.5F, -1, 2, 9, 2)
                .texOffs(60, 0).addBox(-2.5F, 9, -1.5F, 3, 3, 3), PartPose.offset(-5, 2, 0));
        var leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                .texOffs(48, 0).addBox(-0.5F, -2.5F, -1.5F, 3, 3, 3)
                .texOffs(48, 6).addBox(0, 0.5F, -1, 2, 9, 2)
                .texOffs(60, 0).addBox(-0.5F, 9, -1.5F, 3, 3, 3), PartPose.offset(5, 2, 0));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(72, 0).addBox(-1.5F, -0.5F, -1.5F, 3, 3, 3)
                .texOffs(56, 6).addBox(-1, 2, -1, 2, 9, 2)
                .texOffs(64, 6).addBox(-1.5F, 11, -2.5F, 3, 1, 4), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                .texOffs(72, 0).addBox(-1.5F, -0.5F, -1.5F, 3, 3, 3)
                .texOffs(56, 6).addBox(-1, 2, -1, 2, 9, 2)
                .texOffs(64, 6).addBox(-1.5F, 11, -2.5F, 3, 1, 4), PartPose.offset(1.9F, 12, 0));

        // Props, held at the hand's middle and pointing ahead of it as a held item does. Only one shows at a time, but each is grown or shrunk a
        // little so their hafts would never share a plane
        var hand = PartPose.offset(-1, 10.5F, 0);
        rightArm.addOrReplaceChild("sword", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-0.5F, -0.5F, -2, 1, 1, 4)
                .texOffs(10, 40).addBox(-1, -1, 2, 2, 2, 1)
                .texOffs(16, 40).addBox(-2, -1, -3, 4, 2, 1)
                .texOffs(0, 45).addBox(-0.5F, -1, -13, 1, 2, 10), hand);
        rightArm.addOrReplaceChild("axe", CubeListBuilder.create()
                .texOffs(26, 40).addBox(-0.5F, -0.5F, -12, 1, 1, 15, ModelBoxes.PROUD)
                .texOffs(58, 40).addBox(-1, -1.5F, -12.5F, 2, 5, 4, ModelBoxes.PROUD), hand);
        rightArm.addOrReplaceChild("trident", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-0.5F, -0.5F, -14, 1, 1, 17, ModelBoxes.SUNK)
                .texOffs(104, 40).addBox(-2.5F, -0.5F, -15, 5, 1, 1, ModelBoxes.SUNK)
                .texOffs(104, 42).addBox(-0.5F, -0.5F, -19, 1, 1, 4, ModelBoxes.SUNK)
                .texOffs(114, 42).addBox(-2.5F, -0.5F, -18, 1, 1, 3, ModelBoxes.SUNK)
                .texOffs(114, 42).addBox(1.5F, -0.5F, -18, 1, 1, 3, ModelBoxes.SUNK), hand);
        rightArm.addOrReplaceChild("mace", CubeListBuilder.create()
                .texOffs(70, 40).addBox(-0.5F, -0.5F, -7, 1, 1, 10, MACE_GROWTH)
                .texOffs(92, 40).addBox(-1.5F, -1.5F, -10, 3, 3, 3, MACE_GROWTH), hand);
        leftArm.addOrReplaceChild("bow", CubeListBuilder.create()
                .texOffs(104, 48).addBox(-0.5F, 0.5F, -2, 1, 1, 4, ModelBoxes.SUNK)
                .texOffs(114, 48).addBox(-0.5F, -0.5F, -7, 1, 1, 5)
                .texOffs(114, 48).addBox(-0.5F, -0.5F, 2, 1, 1, 5)
                .texOffs(104, 54).addBox(-0.5F, -1.5F, -8, 1, 1, 1)
                .texOffs(104, 54).addBox(-0.5F, -1.5F, 7, 1, 1, 1), PartPose.offset(1, 10.5F, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(UnderstudyRenderState state)
    {
        super.setupAnim(state);
        var prop = state.act != null && state.act != Act.SLAP ? state.act : state.prop;
        sword.visible = prop == Act.SWORD;
        axe.visible = prop == Act.AXE;
        trident.visible = prop == Act.TRIDENT;
        mace.visible = prop == Act.MACE;
        bow.visible = prop == Act.BOW;
        trident.xRot = 0;

        if (state.learnTicks > 0)
        {
            // Turning the new prop over in its hand, head cocked
            float look = Mth.sin(state.learnTicks / 20 * Mth.PI);
            head.zRot = LEARN_TILT * look;
            head.xRot = 0.4F * look;
            rightArm.xRot = Mth.lerp(look, rightArm.xRot, -1.1F);
            rightArm.yRot = -0.3F * look;
        }
        if (state.act == null)
            return;

        float t = state.actTicks;
        float flourish = state.performing ? UnderstudyRepertoire.FLOURISH_TICKS : 0;
        int strike = UnderstudyRepertoire.strikeAt(state.act, state.performing);
        if (t < flourish)
        {
            float up = Mth.sin(Math.min(1, t / flourish) * Mth.PI);
            rightArm.xRot = FLOURISH_RAISE * up;
            rightArm.zRot = 0.4F * up;
            leftArm.zRot = FLOURISH_SPREAD * up;
            body.yRot = FLOURISH_TWIST * Mth.sin(t / flourish * Mth.TWO_PI);
            head.zRot = -0.25F * up;
            return;
        }
        float windup = Mth.clamp((t - flourish) / Math.max(1, strike - flourish), 0, 1);
        float struck = Mth.clamp((t - strike) / 3, 0, 1);
        switch (state.act)
        {
            case SLAP ->
            {
                rightArm.xRot = Mth.lerp(struck, SLAP_DRAW * windup, -1.5F);
                rightArm.yRot = Mth.lerp(struck, 0.6F * windup, -0.6F);
            }
            case SWORD ->
            {
                rightArm.xRot = Mth.lerp(struck, SWORD_RAISE * windup, -1.2F);
                rightArm.yRot = Mth.lerp(struck, SWORD_TURN * windup, -1.0F);
                body.yRot = Mth.lerp(struck, 0.4F * windup, -0.45F);
            }
            case AXE ->
            {
                rightArm.xRot = Mth.lerp(struck, AXE_RAISE * windup, -0.5F);
                leftArm.xRot = Mth.lerp(struck, AXE_RAISE * windup, -0.5F);
                rightArm.yRot = -0.15F;
                leftArm.yRot = 0.35F;
                body.xRot = Mth.lerp(struck, -0.15F * windup, 0.35F);
            }
            case BOW ->
            {
                float aim = head.xRot;
                leftArm.xRot = -HALF_PI + aim;
                leftArm.yRot = 0.1F + head.yRot;
                rightArm.xRot = -HALF_PI + aim;
                rightArm.yRot = -0.1F + head.yRot - 0.5F * windup * (1 - struck);
            }
            case TRIDENT ->
            {
                rightArm.xRot = Mth.lerp(struck, THRUST_DRAW * windup, -HALF_PI);
                body.yRot = Mth.lerp(struck, 0.35F * windup, -0.2F);
                // Held point first along the arm as it lunges
                trident.xRot = struck * HALF_PI;
            }
            case MACE ->
            {
                boolean down = struck >= 1 && !state.airborne;
                rightArm.xRot = down ? -0.4F : MACE_RAISE * Math.max(windup, struck);
                leftArm.xRot = down ? -0.2F : -0.8F * windup;
                body.xRot = down ? 0.4F : 0.15F * windup;
            }
        }
    }
}
