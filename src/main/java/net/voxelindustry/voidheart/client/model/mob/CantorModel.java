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
import net.voxelindustry.voidheart.client.render.state.CantorRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A tall Fallen under a choir cope: a skull with a jaw that sings, deep in its hood, an open hymnal of bone held up in one hand and a cantor's staff in
 * the other. It lifts its head and its hymnal on the held note, and hangs them both when its line is broken.
 */
public class CantorModel extends EntityModel<CantorRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "cantor"), "main");

    private static final int HEM_STRIPS = 8;
    private static final int FINGERS = 4;
    private static final float WALK_RATE = 0.6F;
    private static final float WALK_REACH = 0.35F;
    private static final float HEM_SWAY = 0.08F;
    /** How the hymnal arm is held before its chest, bent at the elbow, raised toward its face on the held note and hung when its line breaks. */
    private static final float BOOK_UPPER = -0.3F;
    private static final float BOOK_FOREARM = -1.6F;
    private static final float BOOK_UPPER_HELD = -0.75F;
    private static final float BOOK_FOREARM_HELD = -1.55F;
    private static final float BOOK_UPPER_BROKEN = -0.05F;
    private static final float BOOK_FOREARM_BROKEN = -0.35F;
    /** Turns the hymnal arm in, so the book comes before its chest. */
    private static final float BOOK_TURN = 0.4F;
    private static final float LEAF_OPEN = 0.22F;
    private static final float JAW_SING = 0.3F;
    private static final float JAW_HELD = 0.62F;
    private static final float JAW_SLACK = 0.45F;
    private static final float HEAD_HELD = -0.3F;
    private static final float HEAD_BROKEN = 0.45F;
    /** How long its stagger lasts once its line breaks. */
    private static final float STAGGER_TICKS = 24;
    private static final float STAFF_SWING = -1.9F;

    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart hymnal;
    private final ModelPart leftLeaf;
    private final ModelPart rightLeaf;
    private final ModelPart rightFoot;
    private final ModelPart leftFoot;
    private final ModelPart[] strips = new ModelPart[HEM_STRIPS];

    public CantorModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        jaw = head.getChild("jaw");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        leftForearm = leftArm.getChild("forearm");
        hymnal = leftForearm.getChild("hymnal");
        leftLeaf = hymnal.getChild("left_leaf");
        rightLeaf = hymnal.getChild("right_leaf");
        rightFoot = root.getChild("right_foot");
        leftFoot = root.getChild("left_foot");
        var robe = root.getChild("robe");
        for (int i = 0; i < HEM_STRIPS; i++)
            strips[i] = robe.getChild("strip_" + i);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, -7, -3.5F, 7, 5, 7)
                        .texOffs(28, 0).addBox(-5, -10, -7, 10, 1, 11)
                        .texOffs(70, 0).addBox(-5, -9, -7, 1, 9, 11, ModelBoxes.PROUD)
                        .texOffs(70, 0).mirror().addBox(4, -9, -7, 1, 9, 11, ModelBoxes.PROUD).mirror(false)
                        .texOffs(94, 0).addBox(-5, -9, 3, 10, 9, 1)
                        .texOffs(94, 10).addBox(-4, -3, 4, 8, 8, 1),
                PartPose.offset(0, -10, 0));
        // Hinged at the back of the skull, so it drops open at the front
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 12).addBox(-3, 0, -6, 6, 2, 6, ModelBoxes.SUNK), PartPose.offset(0, -2, 2.5F));

        var robe = root.addOrReplaceChild("robe", CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-7, -10, -4, 14, 4, 8)
                        .texOffs(44, 20).addBox(-5.5F, -6, -3.5F, 11, 13, 7)
                        .texOffs(0, 32).addBox(-6.5F, 6, -4.5F, 13, 16, 9)
                        // The cope: its mantle over the shoulders, its back hanging to the calves, its orphreys down the front, its morse at the chest
                        .texOffs(38, 57).addBox(-8, -10.5F, -5, 16, 3, 10.3F)
                        .texOffs(0, 57).addBox(-7.5F, -7.3F, 5.2F, 15, 27, 1)
                        .texOffs(32, 57).addBox(-7, -7.4F, -5.7F, 2, 27, 1)
                        .texOffs(32, 57).mirror().addBox(5, -7.4F, -5.7F, 2, 27, 1).mirror(false)
                        .texOffs(28, 12).addBox(-1.5F, -8, -6.1F, 3, 3, 1),
                PartPose.ZERO);
        for (int i = 0; i < HEM_STRIPS; i++)
        {
            boolean front = i < HEM_STRIPS / 2;
            float x = -4.5F + (i % (HEM_STRIPS / 2)) * 3;
            // Neighbours overlap, so every other one hangs a hair further out
            float out = 4.6F + (i % 2) * ModelBoxes.GAP;
            robe.addOrReplaceChild("strip_" + i, CubeListBuilder.create().texOffs(80, 20).addBox(-2, 0, 0, 4, 6, 0, front ? ModelBoxes.FRONT : ModelBoxes.BACK),
                    PartPose.offset(x, 18, front ? -out : out));
        }

        var rightArm = addArm(root, "right_arm", -8, false, false);
        rightArm.addOrReplaceChild("staff", CubeListBuilder.create()
                        .texOffs(90, 57).addBox(-0.5F, -30, -0.5F, 1, 38, 1)
                        .texOffs(94, 57).addBox(-1.5F, -34, -1.5F, 3, 4, 3),
                PartPose.offset(0, 21, -2.6F));

        var leftArm = addArm(root, "left_arm", 8, true, true);
        var hymnal = leftArm.getChild("forearm").addOrReplaceChild("hymnal", CubeListBuilder.create(), PartPose.offset(0, 22.5F - ELBOW, 0));
        // Each leaf is a page over a bone board, opened from the spine
        hymnal.addOrReplaceChild("left_leaf", CubeListBuilder.create().texOffs(0, 85).addBox(-5, -1, -3.5F, 5, 1, 7), PartPose.offset(-ModelBoxes.GAP, 0, 0));
        hymnal.addOrReplaceChild("right_leaf", CubeListBuilder.create().texOffs(0, 85).mirror().addBox(0, -1, -3.5F, 5, 1, 7), PartPose.offset(ModelBoxes.GAP, 0, 0));

        root.addOrReplaceChild("right_foot", CubeListBuilder.create().texOffs(88, 37).addBox(-1.5F, -2, -4, 3, 2, 5), PartPose.offset(-3, 24, 0));
        root.addOrReplaceChild("left_foot", CubeListBuilder.create().texOffs(88, 37).mirror().addBox(-1.5F, -2, -4, 3, 2, 5), PartPose.offset(3, 24, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Where the forearm leaves the sleeve, down the arm from the shoulder. */
    private static final float ELBOW = 10;

    /** An arm: a sleeve, a bare forearm, a hand and its fingers. A bent one carries its forearm on an elbow of its own, under the name "forearm". */
    private static PartDefinition addArm(PartDefinition root, String name, float x, boolean mirror, boolean bent)
    {
        var sleeve = CubeListBuilder.create();
        if (mirror)
            sleeve.mirror();
        // The sleeve's top sits a hair under the shoulders' so they don't share it
        sleeve.texOffs(88, 20).addBox(-2.5F, -2, -2.5F, 5, 12, 5, ModelBoxes.proud(0, -1, 0));
        var arm = root.addOrReplaceChild(name, sleeve, PartPose.offset(x, -8, 0));
        float from = bent ? ELBOW : 0;
        var forearmCubes = CubeListBuilder.create();
        if (mirror)
            forearmCubes.mirror();
        forearmCubes.texOffs(108, 20).addBox(-1, 10 - from, -1, 2, 10, 2)
                .texOffs(116, 20).addBox(-1.5F, 20 - from, -1.5F, 3, 2, 3);
        var forearm = arm.addOrReplaceChild(bent ? "forearm" : "bare_arm", forearmCubes, PartPose.offset(0, from, 0));
        float[][] spots = { { -1, -1 }, { 1, -1 }, { -1, 1 }, { 1, 1 } };
        for (int i = 0; i < FINGERS; i++)
        {
            forearm.addOrReplaceChild("finger_" + i, CubeListBuilder.create().texOffs(116, 25).addBox(-0.5F, 0, -0.5F, 1, 4, 1, ModelBoxes.proud(-1, 0, -1)),
                    PartPose.offset(spots[i][0], 21.5F - from, spots[i][1]));
        }
        return arm;
    }

    @Override
    public void setupAnim(CantorRenderState state)
    {
        super.setupAnim(state);

        float age = state.ageInTicks;
        float speed = state.walkAnimationSpeed;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * speed;
        rightFoot.z = stride * 3;
        leftFoot.z = -stride * 3;
        rightFoot.y += Math.max(0, -stride) * -1;
        leftFoot.y += Math.max(0, stride) * -1;

        // How far it leans into the held note, and how far a broken line has it staggering
        float held = switch (state.stage)
        {
            case HELD -> Mth.clamp(state.progress * 4, 0, 1);
            case ANSWER -> 1 - Mth.clamp(state.progress * 3, 0, 1);
            default -> 0;
        };
        float stagger = state.brokenAge < 0 ? 0 : Mth.clamp(1 - state.brokenAge / STAGGER_TICKS, 0, 1);
        stagger = stagger * stagger * (3 - 2 * stagger);

        float jawOpen = switch (state.stage)
        {
            case CALL -> JAW_SING * (0.5F + 0.5F * Mth.sin(age * 0.9F)) * Mth.clamp(state.progress * 6, 0, 1);
            case HELD -> JAW_HELD * held;
            case ANSWER -> JAW_HELD * held;
            case REST -> 0;
        };
        jaw.xRot = Mth.lerp(stagger, jawOpen, JAW_SLACK);

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = Mth.lerp(stagger, state.xRot * Mth.DEG_TO_RAD + HEAD_HELD * held, HEAD_BROKEN);

        float upper = Mth.lerp(held, BOOK_UPPER, BOOK_UPPER_HELD);
        float lower = Mth.lerp(held, BOOK_FOREARM, BOOK_FOREARM_HELD);
        leftArm.xRot = Mth.lerp(stagger, upper + stride * 0.08F, BOOK_UPPER_BROKEN);
        leftArm.yRot = Mth.lerp(stagger, BOOK_TURN, BOOK_TURN * 0.3F);
        leftArm.zRot = 0;
        leftForearm.xRot = Mth.lerp(stagger, lower, BOOK_FOREARM_BROKEN);
        // The hymnal lies open toward its face whatever the arm does
        hymnal.xRot = -(leftArm.xRot + leftForearm.xRot) - 0.55F;
        hymnal.yRot = 0;
        hymnal.zRot = 0;
        float open = Mth.lerp(stagger, LEAF_OPEN, LEAF_OPEN * 3);
        leftLeaf.zRot = open;
        rightLeaf.zRot = -open;

        // The staff swings down on its foe
        float swing = state.attack > 0 ? Mth.sin(state.attack * Mth.PI) : 0;
        rightArm.xRot = -stride * WALK_REACH + swing * STAFF_SWING;
        rightArm.zRot = 0.06F;

        for (int i = 0; i < HEM_STRIPS; i++)
        {
            float wave = Mth.sin(age * 0.07F + i * 1.1F) * HEM_SWAY;
            strips[i].xRot = wave + speed * (i < HEM_STRIPS / 2 ? -0.2F : 0.2F);
        }
    }
}
