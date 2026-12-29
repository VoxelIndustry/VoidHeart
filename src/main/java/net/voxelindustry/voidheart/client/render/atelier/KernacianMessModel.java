package net.voxelindustry.voidheart.client.render.atelier;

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
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * The Kernacian Mess, four and a half blocks of pewter plate over a blackened frame, its four arms of one build splayed so all four show. Each
 * part's texture is one material's swatch, so its faces are speckled metal whatever their size.
 */
public class KernacianMessModel extends EntityModel<KernacianMessRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "kernacian_mess"), "main");

    /** Where each material's swatch starts on the texture, which every part of that material draws from. */
    static final int[] VOID = { 0, 0 }, BRASS = { 64, 0 }, IRON = { 128, 0 }, VERDIGRIS = { 192, 0 }, STEEL = { 0, 64 }, WALNUT = { 64, 64 },
            CABLE = { 128, 64 }, GLOW = { 192, 64 }, PEWTER = { 0, 128 }, HOT = { 64, 128 }, CORE = { 128, 128 };
    /** The core's middle in the chest, the heights of the ribs across its cavity, and each iris leaf's corner of the iris. */
    private static final float CORE_Y = -10, CORE_Z = -0.5F;
    static final float[] RIBS_Y = { -14, -10, -6 };
    private static final int[][] IRIS_SIDE = { { -1, -1 }, { 1, -1 }, { -1, 1 }, { 1, 1 } };
    /** How far the doors swing out, the ribs fold back and the iris leaves draw apart when the chest is open. */
    private static final float DOOR_ANGLE = 1.9F, RIB_ANGLE = 1.45F, IRIS_DRAW = 2.6F;
    private static final float OUTER_RING_SPIN = 0.12F, INNER_RING_SPIN = 0.08F, VENTING_SPIN = 0.3F;
    /** How much the core swells as the beam charges, and while it fires. */
    private static final float CHARGED_SWELL = 0.3F, FIRING_SWELL = 0.15F;
    private static final float THIGH = 16, SHIN = 14;
    private static final float UPPER_ARM = 13, FOREARM = 11;
    /** How far the swords are turned in the hand from the forearm's line, so they point ahead rather than at the floor. */
    private static final float SWORD_TILT = -0.7F;
    /** How far behind the forearm a weapon lies turned back along it, out of the way of what the hand catches, and what the arm holds past its hand. */
    private static final float STOWED_BEHIND = 3, HELD_MIDDLE = 11;
    private static final float BAND_SPIN = 0.05F;
    private static final float WALK_SWING = 0.5F;
    private static final float WALK_RATE = 0.45F;
    private static final float HUNCH = 0.1F;
    private static final float BROW_SLOPE = 0.3F;
    /** Where its sword blades run, from past the guard to the tip, along the sword. */
    private static final float BLADE_BASE = 5.5F, BLADE_TIP = 39;

    // Its arms in order, and each one's pose as {upper arm forward, upper arm out, forearm forward}
    private static final int UPPER_RIGHT = 0, UPPER_LEFT = 1, LOWER_RIGHT = 2, LOWER_LEFT = 3, ARMS = 4;
    private static final float[][] READY = { { -0.15F, 0.35F, -0.45F }, { -0.15F, -0.35F, -0.45F }, { -0.3F, 0.45F, -0.45F }, { -0.35F, -0.45F, -1.2F } };
    /** At rest, with the swords planted before it and the hammer and arbalest at its sides, each with its end on the floor. */
    private static final float[][] RESTING = { { -0.5F, -0.3F, 0 }, { -0.5F, 0.3F, 0 }, { -0.05F, 0.3F, -0.7F }, { -0.3F, -0.15F, 0 } };
    /** How much further along each weapon the hand holds it at rest, so its end reaches the floor. */
    private static final float[] RESTING_GRIP = { 0, 0, 0, 5 };
    private static final float[] PLANTED_YAW = { 0, 0, 0, Mth.HALF_PI };
    /** When each arm starts to lift as it wakes, lower right first, at uneven gaps; each takes {@value #ARM_LIFT_TICKS} ticks. */
    private static final int[] WAKING_STARTS = { 45, 55, 14, 26 };
    private static final float ARM_LIFT_TICKS = 12;
    private static final float DORMANT_BOW = 0.2F, DORMANT_HEAD = 0.55F;
    /** The hammer arm, the bow and the bend when the hammer meets the floor: in a slam, coming down from a leap, and wedged after it. */
    private static final float[] SLAM = { -0.75F, 0.1F, -0.4F }, LEAP_STRIKE = { -0.6F, 0.1F, -0.25F }, WEDGED_STRIKE = { -0.65F, 0.1F, -0.35F };
    private static final float SLAM_BOW = 0.6F, SLAM_BEND = 0.5F, LEAP_BOW = 0.45F, LEAP_TUCK = 0.6F, WEDGED_BOW = 0.35F, WEDGED_BEND = 0.75F;
    /** Its upper arms held out for a spin, sloping down so the blades pass at the height of whoever stands round it, on bent legs. */
    private static final float[][] SPUN = { { 0, 0.95F, 0 }, { 0, -0.95F, 0 } };
    private static final float SPIN_BEND = 0.55F;
    /** Kneeling as its chest opens: its arms flung wide, its chest leant back and its head thrown back. */
    private static final float[][] FLUNG = { { -0.3F, 1.25F, -0.2F }, { -0.3F, -1.25F, -0.2F }, { 0.1F, 0.95F, -0.3F }, { 0.1F, -0.95F, -0.3F } };
    private static final float OPENING_KNEEL = 0.9F, OPENING_LEAN = -0.25F, OPENING_HEAD = -0.35F;
    /** Fallen: which arm lets its weapon go first, how its arms hang slack after, and how deep it kneels and bows. */
    private static final int[] DROP_ORDER = { UPPER_RIGHT, UPPER_LEFT, LOWER_LEFT, LOWER_RIGHT };
    private static final float[][] SLACK = { { 0.05F, 0.12F, 0 }, { 0.05F, -0.12F, 0 }, { 0.05F, 0.18F, 0 }, { 0.05F, -0.18F, 0 } };
    /** Where a cut leaves its swords, as {upper arm forward, upper arm out} of the right one: spread wide after a forehand, crossed low after a backhand. */
    private static final float[] SPREAD = { -0.6F, 1.1F }, CROSSED = { -0.75F, -0.55F };
    /** How long the swords take to come back from a cut while another weapon strikes the next blow. */
    private static final float SWORDS_BACK_TICKS = 8;
    private static final float SLACKEN_TICKS = 6, KNEEL_TICKS = 10;
    /** Where its swords are drawn back to before a backhand, and raised to before a forehand. */
    private static final float[] DRAWN_WIDE = { -1.35F, 1.75F }, RAISED = { -2.9F, -0.45F };
    private static final float SLUMP_TICKS = 10, SLUMPED_BOW = 1.15F, SLUMPED_HEAD = 0.9F, SLUMP_DROP = 9;
    private static final float BAND_EASE = 10;
    private static final float FALLEN_KNEEL = 0.9F, FALLEN_BOW = 0.45F, FALLEN_HEAD = 0.75F;
    private static final float[][] BARED = { { 0.1F, 0.75F, -0.6F }, { 0.1F, -0.75F, -0.6F }, { 0.15F, 0.6F, -0.4F }, { 0.15F, -0.6F, -1.0F } };

    private final ModelPart body;
    private final ModelPart band;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart rightLeg, leftLeg, rightShin, leftShin;
    private final ModelPart rightUpper, leftUpper, rightLower, leftLower;
    private final ModelPart rightUpperFore, leftUpperFore, rightLowerFore, leftLowerFore;
    private final ModelPart crank, bolt, boltHead;
    private final ModelPart[] uppers, fores, weapons;
    private final ModelPart[] rightBlade, leftBlade;
    private final ModelPart leftDoor, rightDoor, core, outerRing, innerRing;
    private final ModelPart[] leftRibs = new ModelPart[3], rightRibs = new ModelPart[3];
    private final ModelPart[] iris = new ModelPart[4];
    private final ModelPart[] coreChain;

    public KernacianMessModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        var waist = body.getChild("waist");
        band = waist.getChild("band");
        chest = waist.getChild("chest");
        head = chest.getChild("head");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        rightShin = rightLeg.getChild("shin");
        leftShin = leftLeg.getChild("shin");
        rightUpper = chest.getChild("right_upper");
        leftUpper = chest.getChild("left_upper");
        rightLower = chest.getChild("right_lower");
        leftLower = chest.getChild("left_lower");
        rightUpperFore = rightUpper.getChild("fore");
        leftUpperFore = leftUpper.getChild("fore");
        rightLowerFore = rightLower.getChild("fore");
        leftLowerFore = leftLower.getChild("fore");
        var arbalest = leftLowerFore.getChild("hand").getChild("arbalest");
        crank = arbalest.getChild("crank");
        bolt = arbalest.getChild("bolt");
        boltHead = arbalest.getChild("bolt_head");
        var rightSword = rightUpperFore.getChild("hand").getChild("sword");
        var leftSword = leftUpperFore.getChild("hand").getChild("sword");
        uppers = new ModelPart[] { rightUpper, leftUpper, rightLower, leftLower };
        fores = new ModelPart[] { rightUpperFore, leftUpperFore, rightLowerFore, leftLowerFore };
        weapons = new ModelPart[] { rightSword, leftSword, rightLowerFore.getChild("hand").getChild("hammer"), arbalest };
        leftDoor = chest.getChild("left_door");
        rightDoor = chest.getChild("right_door");
        for (int rib = 0; rib < RIBS_Y.length; rib++)
        {
            leftRibs[rib] = chest.getChild("left_rib_" + rib);
            rightRibs[rib] = chest.getChild("right_rib_" + rib);
        }
        core = chest.getChild("core");
        outerRing = chest.getChild("outer_ring");
        innerRing = chest.getChild("inner_ring");
        for (int leaf = 0; leaf < 4; leaf++)
            iris[leaf] = chest.getChild("iris_" + leaf);
        coreChain = new ModelPart[] { root, body, waist, chest, core };
        rightBlade = new ModelPart[] { root, body, waist, chest, rightUpper, rightUpperFore, rightUpperFore.getChild("hand"), rightSword };
        leftBlade = new ModelPart[] { root, body, waist, chest, leftUpper, leftUpperFore, leftUpperFore.getChild("hand"), leftSword };
    }

    static CubeListBuilder cube(int[] material)
    {
        return CubeListBuilder.create().texOffs(material[0], material[1]);
    }

    public static LayerDefinition createBodyLayer()
    {
        return LayerDefinition.create(createMesh(), 256, 256);
    }

    static MeshDefinition createMesh()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        for (int side = -1; side <= 1; side += 2)
        {
            var leg = root.addOrReplaceChild(side < 0 ? "right_leg" : "left_leg", cube(VOID).addBox(-2.5F, 0, -2.5F, 5, THIGH, 5), PartPose.offset(side * 5, -6, 0));
            leg.addOrReplaceChild("plate", cube(PEWTER).addBox(-3, 1, -3.5F, 6, 10, 2), PartPose.ZERO);
            leg.addOrReplaceChild("knee", cube(BRASS).addBox(-3.5F, THIGH - 3, -4, 7, 4, 3), PartPose.ZERO);
            var shin = leg.addOrReplaceChild("shin", cube(VOID).addBox(-2.25F, 0, -2.25F, 4.5F, SHIN - 2, 4.5F), PartPose.offset(0, THIGH, 0));
            shin.addOrReplaceChild("greave", cube(PEWTER).addBox(-2.75F, 1.5F, -3.5F, 5.5F, 9, 2), PartPose.ZERO);
            shin.addOrReplaceChild("foot", cube(IRON).addBox(-3, SHIN - 3, -5, 6, 3, 8), PartPose.ZERO);
            shin.addOrReplaceChild("piston", cube(BRASS).addBox(-0.75F, 2, 2.5F, 1.5F, 8, 1.5F), PartPose.ZERO);
        }

        var body = root.addOrReplaceChild("body", cube(VOID).addBox(-6, -4, -3.5F, 12, 5, 7), PartPose.offset(0, -6, 0));
        body.addOrReplaceChild("tassets", cube(PEWTER).addBox(-7, -2, -4.5F, 6, 7, 1.5F).addBox(1, -2, -4.5F, 6, 7, 1.5F), PartPose.ZERO);
        var waist = body.addOrReplaceChild("waist", cube(VOID).addBox(-2.5F, -8, -2.5F, 5, 8.5F, 5), PartPose.offset(0, -4, 0));
        waist.addOrReplaceChild("pistons", cube(BRASS).addBox(-4.1F, -7, -0.75F, 1.8F, 6, 1.5F).addBox(2.3F, -7, -0.75F, 1.8F, 6, 1.5F), PartPose.ZERO);
        var band = waist.addOrReplaceChild("band", cube(BRASS).addBox(-6, -0.5F, -6, 12, 1, 1)
                .addBox(-6, -0.5F, 5, 12, 1, 1).addBox(-6, -0.5F, -5, 1, 1, 10).addBox(5, -0.5F, -5, 1, 1, 10), PartPose.offset(0, -4, 0));
        band.addOrReplaceChild("stay", cube(BRASS).addBox(-0.5F, -0.5F, -5, 1, 1, 10), PartPose.rotation(0, Mth.HALF_PI / 2, 0));

        // A cabinet hollow behind its doors: the back, the pillars at its sides and the sills over and under the core's cavity
        var chest = waist.addOrReplaceChild("chest", cube(VOID).addBox(-8, -20, 0, 16, 20, 4.5F), PartPose.offset(0, -8, 0));
        chest.addOrReplaceChild("pillars", cube(VOID).addBox(-8, -20, -4.5F, 3, 20, 4.5F).addBox(5, -20, -4.5F, 3, 20, 4.5F), PartPose.ZERO);
        chest.addOrReplaceChild("sills", cube(VOID).addBox(-5, -20, -4.5F, 10, 4, 4.5F).addBox(-5, -4, -4.5F, 10, 4, 4.5F), PartPose.ZERO);
        var leftDoor = chest.addOrReplaceChild("left_door", cube(PEWTER).addBox(0, 0, -1, 8, 16, 1), PartPose.offset(-8, -18, -4.5F));
        chest.addOrReplaceChild("right_door", cube(PEWTER).addBox(-8, 0, -1, 8, 16, 1), PartPose.offset(8, -18, -4.5F));
        leftDoor.addOrReplaceChild("seam", cube(BRASS).addBox(7.5F, 0, -1.25F, 1, 16, 0.25F), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2)
            for (int rib = 0; rib < RIBS_Y.length; rib++)
                chest.addOrReplaceChild((side < 0 ? "left_rib_" : "right_rib_") + rib, cube(IRON).addBox(side < 0 ? 0 : -5, RIBS_Y[rib] - 0.5F, -0.4F, 5, 1, 0.8F),
                        PartPose.offset(side * 5, 0, -4));
        // The iris in four leaves before the core, and the core in its two rings
        for (int leaf = 0; leaf < 4; leaf++)
            chest.addOrReplaceChild("iris_" + leaf, cube(BRASS).addBox(-1.25F, -1.25F, -0.25F, 2.5F, 2.5F, 0.5F),
                    PartPose.offset(IRIS_SIDE[leaf][0] * 1.25F, CORE_Y + IRIS_SIDE[leaf][1] * 1.25F, -3));
        chest.addOrReplaceChild("core", cube(CORE).addBox(-2, -2, -2, 4, 4, 4), PartPose.offset(0, CORE_Y, CORE_Z));
        chest.addOrReplaceChild("outer_ring", ring(4, 0.75F), PartPose.offset(0, CORE_Y, CORE_Z));
        chest.addOrReplaceChild("inner_ring", ring(3, 0.5F), PartPose.offset(0, CORE_Y, CORE_Z));
        chest.addOrReplaceChild("yoke", cube(PEWTER).addBox(-12, -23, -4, 24, 3, 8), PartPose.ZERO);
        chest.addOrReplaceChild("brackets", cube(IRON).addBox(-10.5F, -11, -3, 3, 6, 6).addBox(7.5F, -11, -3, 3, 6, 6), PartPose.ZERO);
        chest.addOrReplaceChild("vents", cube(IRON).addBox(-4, -16, 4.5F, 8, 9, 1.5F), PartPose.ZERO);
        chest.addOrReplaceChild("cables", cube(CABLE).addBox(-7, -15, 4.5F, 1, 11, 1).addBox(6, -15, 4.5F, 1, 11, 1), PartPose.ZERO);

        var head = chest.addOrReplaceChild("head", cube(VOID).addBox(-4.5F, -8, -4, 9, 8, 8), PartPose.offset(0, -22, -1.5F));
        head.addOrReplaceChild("cap", cube(PEWTER).addBox(-5, -9, -4.5F, 10, 2.5F, 9), PartPose.ZERO);
        // The brow in two halves sloping down to meet over the middle of the slit, one a hair proud where they cross
        for (int side = -1; side <= 1; side += 2)
            head.addOrReplaceChild(side < 0 ? "right_brow" : "left_brow", cube(PEWTER).addBox(-2.75F, -1.5F, -1, 5.5F, 3, 2, side < 0 ? ModelBoxes.PROUD : CubeDeformation.NONE),
                    PartPose.offsetAndRotation(side * 2.5F, -6.75F, -4.25F, 0, 0, -side * BROW_SLOPE));
        head.addOrReplaceChild("slit", cube(GLOW).addBox(-3, -4.5F, -4.25F, 6, 1, 1), PartPose.ZERO);
        head.addOrReplaceChild("jaw", cube(PEWTER).addBox(-3.5F, -3.5F, -4.75F, 7, 3.25F, 1.5F), PartPose.ZERO);
        head.addOrReplaceChild("cheeks", cube(PEWTER).addBox(-5.25F, -6.5F, -3.5F, 1, 6, 6).addBox(4.25F, -6.5F, -3.5F, 1, 6, 6), PartPose.ZERO);
        head.addOrReplaceChild("crest", cube(IRON).addBox(-0.5F, -11.5F, -3, 1, 3, 8), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2)
            head.addOrReplaceChild(side < 0 ? "right_blade" : "left_blade", cube(IRON).addBox(-0.5F, -1, 0, 1, 2, 7),
                    PartPose.offsetAndRotation(side * 4, -7.5F, 1.5F, 0.5F, side * 0.3F, 0));

        arm(chest, "right_upper", -13, -21.5F, 0.35F, true, hand -> sword(hand));
        arm(chest, "left_upper", 13, -21.5F, -0.35F, true, hand -> sword(hand));
        arm(chest, "right_lower", -10.5F, -8, 0.45F, false, hand ->
        {
            var hammer = hand.addOrReplaceChild("hammer", cube(WALNUT).addBox(-0.75F, -6, -0.75F, 1.5F, 30, 1.5F), PartPose.offset(0, 2, 0));
            hammer.addOrReplaceChild("head", cube(HOT).addBox(-5, 21, -3.5F, 10, 7, 7), PartPose.ZERO);
            hammer.addOrReplaceChild("bands", cube(BRASS).addBox(-5.25F, 22, -3.75F, 1.5F, 5, 7.5F).addBox(3.75F, 22, -3.75F, 1.5F, 5, 7.5F), PartPose.ZERO);
            hammer.addOrReplaceChild("spike", cube(IRON).addBox(-1, 23, 3.5F, 2, 3, 3), PartPose.ZERO);
        });
        arm(chest, "left_lower", 10.5F, -8, -0.45F, false, hand ->
        {
            var arbalest = hand.addOrReplaceChild("arbalest", cube(WALNUT).addBox(-1.5F, 0, -1.5F, 3, 18, 3), PartPose.offset(0, 2, 0));
            arbalest.addOrReplaceChild("limbs", cube(STEEL).addBox(-11, 14, -1, 22, 1.5F, 1.5F), PartPose.ZERO);
            arbalest.addOrReplaceChild("tips", cube(STEEL).addBox(-11.5F, 11, -1, 1.5F, 4.75F, 1.5F, ModelBoxes.PROUD).addBox(10, 11, -1, 1.5F, 4.75F, 1.5F, ModelBoxes.PROUD), PartPose.ZERO);
            arbalest.addOrReplaceChild("string", cube(CABLE).addBox(-10, 11.5F, -0.5F, 20, 0.5F, 0.5F), PartPose.ZERO);
            arbalest.addOrReplaceChild("bolt", cube(STEEL).addBox(-0.5F, 4, -2.5F, 1, 14, 1), PartPose.ZERO);
            arbalest.addOrReplaceChild("bolt_head", cube(BRASS).addBox(-0.75F, 18, -2.75F, 1.5F, 2, 1.5F), PartPose.ZERO);
            arbalest.addOrReplaceChild("canister", cube(VERDIGRIS).addBox(-2.25F, 3, 1.5F, 4.5F, 7, 3.5F), PartPose.ZERO);
            arbalest.addOrReplaceChild("crank", cube(BRASS).addBox(0, -0.75F, -2.5F, 1.5F, 1.5F, 5), PartPose.offset(1.5F, 4, 0));
        });
        return mesh;
    }

    /** A square brass ring in the plane facing ahead, {@code radius} out from its middle to its outer edge. */
    private static CubeListBuilder ring(float radius, float thickness)
    {
        float inner = radius - thickness, half = thickness / 2;
        return cube(BRASS).addBox(-radius, -radius, -half, radius * 2, thickness, thickness).addBox(-radius, inner, -half, radius * 2, thickness, thickness)
                .addBox(-radius, -inner, -half, thickness, inner * 2, thickness).addBox(inner, -inner, -half, thickness, inner * 2, thickness);
    }

    /**
     * One of the four arms, all of a build: plate over the frame, a brass elbow, an iron hand, and a pauldron for the upper pair. It rests
     * splayed by {@code splay}, so the pairs hang apart.
     */
    private static void arm(PartDefinition chest, String name, float x, float y, float splay, boolean upper, java.util.function.Consumer<PartDefinition> holding)
    {
        var arm = chest.addOrReplaceChild(name, cube(PEWTER).addBox(-2, -1, -2, 4, UPPER_ARM, 4), PartPose.offsetAndRotation(x, y, 0, 0, 0, splay));
        if (upper)
        {
            arm.addOrReplaceChild("shoulder", cube(PEWTER).addBox(-3.5F, -3, -3.5F, 7, 5, 7, ModelBoxes.PROUD), PartPose.ZERO);
            arm.addOrReplaceChild("ridge", cube(IRON).addBox(-0.5F, -4.5F, -3, 1, 2, 6), PartPose.ZERO);
        }
        else
            arm.addOrReplaceChild("shoulder", cube(IRON).addBox(-2.5F, -2, -2.5F, 5, 4, 5, ModelBoxes.PROUD), PartPose.ZERO);
        var forearm = arm.addOrReplaceChild("fore", cube(PEWTER).addBox(-1.75F, 0, -1.75F, 3.5F, FOREARM, 3.5F), PartPose.offset(0, UPPER_ARM - 1, 0));
        forearm.addOrReplaceChild("elbow", cube(BRASS).addBox(-2.25F, -1.5F, -2.25F, 4.5F, 3, 4.5F), PartPose.ZERO);
        holding.accept(forearm.addOrReplaceChild("hand", cube(IRON).addBox(-2, 0, -2, 4, 4, 4), PartPose.offset(0, FOREARM, 0)));
    }

    private static void sword(PartDefinition hand)
    {
        var sword = hand.addOrReplaceChild("sword", cube(WALNUT).addBox(-0.75F, -1, -0.75F, 1.5F, 5, 1.5F), PartPose.offsetAndRotation(0, 3, 0, SWORD_TILT, 0, 0));
        sword.addOrReplaceChild("pommel", cube(BRASS).addBox(-1, -2.5F, -1, 2, 1.5F, 2), PartPose.ZERO);
        sword.addOrReplaceChild("guard", cube(BRASS).addBox(-3.5F, 4, -1.25F, 7, 1.5F, 2.5F, ModelBoxes.PROUD), PartPose.ZERO);
        sword.addOrReplaceChild("blade", cube(STEEL).addBox(-1.5F, 5.5F, -0.5F, 3, 30, 1), PartPose.ZERO);
        sword.addOrReplaceChild("tip", cube(STEEL).addBox(-1, 35.5F, -0.5F, 2, 2, 1).addBox(-0.5F, 37.5F, -0.5F, 1, 1.5F, 1), PartPose.ZERO);
    }

    @Override
    public void setupAnim(KernacianMessRenderState state)
    {
        super.setupAnim(state);
        float t = state.actionTicks;
        boolean asleep = state.action == Action.DORMANT || state.action == Action.STIRRING;
        float spun = state.action == Action.WAKING ? Math.max(0, t - WAKE_PULSE) * Math.max(0, t - WAKE_PULSE) / (2 * BAND_EASE) : state.ageInTicks;
        band.yRot = asleep ? 0 : spun * BAND_SPIN;
        head.yRot = Mth.clamp(state.yRot, -60, 60) * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;

        float swing = Mth.cos(state.walkAnimationPos * WALK_RATE) * WALK_SWING * state.walkAnimationSpeed;
        rightLeg.xRot = swing;
        leftLeg.xRot = -swing;
        ready();
        if (state.linkedFrom == Action.TWIN_CUT && state.link > 0 && state.action != Action.TWIN_CUT)
            swords(cutEnd(state), READY[UPPER_RIGHT][2], 1 - eased(t / SWORDS_BACK_TICKS));

        switch (state.action)
        {
            case DORMANT, STIRRING -> dormant();
            case WAKING -> waking(t);
            case TWIN_CUT -> twinCut(state, t, state.cutWindup);
            case SPIN_CUT -> spinCut(t, state.spinWindup);
            case HAMMER -> hammer(t, state.hammerWindup);
            case ARBALEST -> aim(t, state.xRot);
            case CROUCH -> crouch(Math.min(1, t / state.crouchTicks));
            case LEAP -> leap(Math.min(1, t / LEAP_FLIGHT));
            case WEDGED -> wedged(1 - Math.max(0, (t - WEDGED_TICKS + 8) / 8));
            case OPENING -> opening(t);
            case BEAM -> bareTheCore();
            default ->
            {
            }
        }
        chest(state);
        for (var weapon : weapons)
            weapon.visible = true;
        if (state.deathTime > 0)
            falling(state.deathTime);
        if (state.asideTicks >= 0)
            aimAside(state.asideTicks, state.asideYaw, state.asidePitch);
        else if (state.reloadTicks > 0 && state.action != Action.ARBALEST)
        {
            leftLower.xRot = -0.5F;
            leftLowerFore.xRot = -1.1F;
            crank.xRot = state.ageInTicks * 0.6F;
        }
        if (state.catching > 0)
            reach(state.catchArm, state.catchWay, state.bodyRot, state.catching);
        bolt.visible = boltHead.visible = state.reloadTicks == 0 && !(state.action == Action.ARBALEST && state.actionTicks >= ARBALEST_AIM);
    }

    private void chest(KernacianMessRenderState state)
    {
        boolean opening = state.action == Action.OPENING;
        float open = CORE_FULL + RIB_FOLD;
        float t = opening ? state.actionTicks : state.coreOpen ? open : 0;
        leftDoor.yRot = DOOR_ANGLE * eased((t - LEFT_DOOR) / DOOR_SWING);
        rightDoor.yRot = -DOOR_ANGLE * eased((t - RIGHT_DOOR) / DOOR_SWING);
        // The doors stay open for good, while the ribs and the iris behind them run back and forth along the end of the same motion
        if (!opening && state.coreOpen)
            t = Mth.lerp(state.iris, FIRST_RIB, open);
        for (int rib = 0; rib < RIBS_Y.length; rib++)
        {
            float folded = eased((t - FIRST_RIB - rib * RIB_STAGGER) / RIB_FOLD);
            leftRibs[rib].yRot = -RIB_ANGLE * folded;
            rightRibs[rib].yRot = RIB_ANGLE * folded;
        }
        for (int leaf = 0; leaf < 4; leaf++)
        {
            float drawn = eased((t - FIRST_LEAF - leaf * LEAF_STAGGER) / LEAF_DRAW);
            iris[leaf].x += IRIS_SIDE[leaf][0] * IRIS_DRAW * drawn;
            iris[leaf].y += IRIS_SIDE[leaf][1] * IRIS_DRAW * drawn;
        }
        float spin = opening ? Math.max(0, t - CORE_FULL + 6) * Math.max(0, t - CORE_FULL + 6) / 20 : (state.ageInTicks - state.deathTime) * (state.coreOpen ? 1 : 0)
                                                                                                    * (state.venting > 0 ? VENTING_SPIN : 1);
        outerRing.zRot = spin * OUTER_RING_SPIN;
        innerRing.yRot = spin * INNER_RING_SPIN;
        float swell = 1;
        if (state.action == Action.BEAM)
            swell += state.actionTicks <= VoidFireBeam.CHARGE_TICKS ? CHARGED_SWELL * state.actionTicks / VoidFireBeam.CHARGE_TICKS : FIRING_SWELL;
        core.xScale = core.yScale = core.zScale = swell;
    }

    /** The middle of what one of its hands holds past its palm, in blocks in the model's own frame, as posed for {@code state}. */
    public void hand(KernacianMessRenderState state, Vector3f at)
    {
        setupAnim(state);
        var pose = new PoseStack();
        for (var part : new ModelPart[] { coreChain[0], coreChain[1], coreChain[2], coreChain[3], uppers[state.catchArm], fores[state.catchArm] })
            part.translateAndRotate(pose);
        pose.last().pose().transformPosition(0, (FOREARM + HELD_MIDDLE) / 16, 0, at);
    }

    /**
     * Holds one arm out straight along a way in the world, whatever its chest does, its weapon turned back along the forearm so its hand is free.
     */
    private void reach(int arm, Vec3 way, float bodyRot, float amount)
    {
        float yaw = (bodyRot - 180) * Mth.DEG_TO_RAD;
        double x = way.x * Math.cos(yaw) + way.z * Math.sin(yaw), z = -way.x * Math.sin(yaw) + way.z * Math.cos(yaw);
        var held = new Quaternionf().rotationZYX(chest.zRot, chest.yRot, chest.xRot);
        var out = held.conjugate().mul(new Quaternionf().rotationTo(0, 1, 0, (float) -x, (float) -way.y, (float) z));
        var upper = uppers[arm];
        var angles = new Quaternionf().rotationZYX(upper.zRot, upper.yRot, upper.xRot).slerp(out, amount).getEulerAnglesZYX(new Vector3f());
        upper.setRotation(angles.x, angles.y, angles.z);
        fores[arm].xRot = Mth.lerp(amount, fores[arm].xRot, 0);
        weapons[arm].xRot = Mth.lerp(amount, weapons[arm].xRot, -Mth.PI);
        weapons[arm].z += STOWED_BEHIND * amount;
    }

    /** Where its core's middle is, in blocks in the model's own frame, as posed for {@code state}. */
    public void core(KernacianMessRenderState state, Vector3f at)
    {
        setupAnim(state);
        var pose = new PoseStack();
        for (var part : coreChain)
            part.translateAndRotate(pose);
        pose.last().pose().transformPosition(0, 0, 0, at);
    }

    /** Where one of its swords runs from just past the guard to the tip, in blocks in the model's own frame, as posed for {@code state}. */
    public void blade(KernacianMessRenderState state, boolean right, Vector3f base, Vector3f tip)
    {
        setupAnim(state);
        var pose = new PoseStack();
        for (var part : right ? rightBlade : leftBlade)
            part.translateAndRotate(pose);
        var matrix = pose.last().pose();
        matrix.transformPosition(0, BLADE_BASE / 16, 0, base);
        matrix.transformPosition(0, BLADE_TIP / 16, 0, tip);
    }

    /** Hunched, its arms at the ready and splayed so all four show: swords out ahead, the hammer hanging out to the side, the arbalest carried level. */
    private void ready()
    {
        chest.xRot = HUNCH;
        for (int arm = 0; arm < ARMS; arm++)
            pose(arm, READY[arm], 1);
    }

    /** Stood at rest with its head bowed, its arms down and each weapon planted on the floor. */
    private void dormant()
    {
        chest.xRot = DORMANT_BOW;
        head.xRot = DORMANT_HEAD;
        for (int arm = 0; arm < ARMS; arm++)
            rest(arm, 1);
    }

    /** Its head lifts, then its arms come up one at a time, each weapon pulled from the floor. */
    private void waking(float t)
    {
        float up = eased(t / 20);
        head.xRot = Mth.lerp(up, DORMANT_HEAD, head.xRot);
        chest.xRot = Mth.lerp(up, DORMANT_BOW, HUNCH);
        for (int arm = 0; arm < ARMS; arm++)
            rest(arm, 1 - eased((t - WAKING_STARTS[arm]) / ARM_LIFT_TICKS));
    }

    /** Eases an arm from where it is towards its resting pose, and its weapon towards standing planted on the floor. */
    private void rest(int arm, float amount)
    {
        if (amount <= 0)
            return;
        pose(arm, RESTING[arm], amount);
        weapons[arm].y = Mth.lerp(amount, weapons[arm].getInitialPose().y(), weapons[arm].getInitialPose().y() + RESTING_GRIP[arm]);
        plant(weapons[arm], amount, PLANTED_YAW[arm], chest, uppers[arm], fores[arm]);
    }

    /** Eases an arm towards a pose of {upper arm forward, upper arm out, forearm forward}. */
    private void pose(int arm, float[] to, float amount)
    {
        uppers[arm].xRot = Mth.lerp(amount, uppers[arm].xRot, to[0]);
        uppers[arm].zRot = Mth.lerp(amount, uppers[arm].zRot, to[1]);
        fores[arm].xRot = Mth.lerp(amount, fores[arm].xRot, to[2]);
    }

    /**
     * Turns a weapon in its hand so it stands straight up and down whatever the arm holding it does, turned about the upright by {@code yaw},
     * eased there from how it is held by {@code amount}.
     */
    private static void plant(ModelPart weapon, float amount, float yaw, ModelPart... holding)
    {
        var held = new Quaternionf();
        for (var part : holding)
            held.mul(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        var upright = held.conjugate().rotateY(yaw);
        var turned = new Quaternionf().rotationZYX(weapon.zRot, weapon.yRot, weapon.xRot).slerp(upright, amount);
        var angles = turned.getEulerAnglesZYX(new Vector3f());
        weapon.xRot = angles.x;
        weapon.yRot = angles.y;
        weapon.zRot = angles.z;
    }

    private void opening(float t)
    {
        float down = eased(t / 8) * (1 - eased((t - OPENING_TICKS + 6) / 6));
        bend(OPENING_KNEEL * down);
        chest.xRot = Mth.lerp(down, HUNCH, OPENING_LEAN);
        head.xRot = Mth.lerp(down, head.xRot, OPENING_HEAD);
        for (int arm = 0; arm < ARMS; arm++)
            pose(arm, FLUNG[arm], down);
    }

    private void falling(float t)
    {
        for (int i = 0; i < ARMS; i++)
        {
            int arm = DROP_ORDER[i];
            weapons[arm].visible = t < DEATH_DROPS[i];
            pose(arm, SLACK[arm], eased((t - DEATH_DROPS[i]) / SLACKEN_TICKS));
        }
        float kneel = eased((t - DEATH_KNEELS) / KNEEL_TICKS);
        bend(FALLEN_KNEEL * kneel);
        chest.xRot = Mth.lerp(kneel, chest.xRot, FALLEN_BOW);
        head.xRot = Mth.lerp(kneel, head.xRot, FALLEN_HEAD);
        float slump = eased((t - DEATH_COLLAPSE + SLUMP_TICKS) / SLUMP_TICKS);
        chest.xRot = Mth.lerp(slump, chest.xRot, SLUMPED_BOW);
        head.xRot = Mth.lerp(slump, head.xRot, SLUMPED_HEAD);
        body.y += SLUMP_DROP * slump;
        rightLeg.y += SLUMP_DROP * slump;
        leftLeg.y += SLUMP_DROP * slump;
    }

    public ModelPart weapon(int arm)
    {
        return weapons[arm];
    }

    /** Its arms held back from its chest so the core has a clear line, as it charges and fires the beam. */
    private void bareTheCore()
    {
        for (int arm = 0; arm < ARMS; arm++)
            pose(arm, BARED[arm], 1);
    }

    /** @return where the cut its present blow follows left its swords */
    private static float[] cutEnd(KernacianMessRenderState state)
    {
        return MessTactics.isBackhand(state.link - 1) ? CROSSED : SPREAD;
    }

    /** Eases both swords' arms, one the mirror of the other, towards a pose of {upper arm forward, upper arm out} and the forearm's bend. */
    private void swords(float[] to, float fore, float amount)
    {
        rightUpper.xRot = Mth.lerp(amount, rightUpper.xRot, to[0]);
        rightUpper.zRot = Mth.lerp(amount, rightUpper.zRot, to[1]);
        rightUpperFore.xRot = Mth.lerp(amount, rightUpperFore.xRot, fore);
        leftUpper.xRot = rightUpper.xRot;
        leftUpper.zRot = -rightUpper.zRot;
        leftUpperFore.xRot = rightUpperFore.xRot;
    }

    /**
     * Both swords rise crossed over its head, then scissor forward and out. Every other cut of a chain is a backhand: from there they draw back wide
     * and cross in before it. Each starts from where the blow before left them.
     */
    private void twinCut(KernacianMessRenderState state, float t, float windup)
    {
        boolean backhand = MessTactics.isBackhand(state.link);
        if (state.link > 0 && state.linkedFrom == Action.TWIN_CUT)
            swords(cutEnd(state), READY[UPPER_RIGHT][2], 1);
        if (!backhand && state.link == 0)
        {
            forehand(t, windup);
            return;
        }
        float rise = eased(t / windup), strike = eased((t - windup) / 4), recover = eased((t - windup - TWIN_CUT_SECOND_BLADE - TWIN_CUT_GAP) / 6);
        float fore = READY[UPPER_RIGHT][2];
        swords(backhand ? DRAWN_WIDE : RAISED, 0, rise);
        swords(backhand ? CROSSED : SPREAD, fore, strike);
        swords(READY[UPPER_RIGHT], fore, recover);
        chest.xRot = Mth.lerp(recover, Mth.lerp(strike, Mth.lerp(rise, 0.2F, -0.08F), 0.24F), HUNCH);
    }

    private void forehand(float t, float windup)
    {
        float rise = eased(t / windup);
        float strike = eased((t - windup) / 4);
        float recover = eased((t - windup - TWIN_CUT_SECOND_BLADE - TWIN_CUT_GAP) / 6);
        float x = Mth.lerp(rise, READY[UPPER_RIGHT][0], -2.9F);
        x = Mth.lerp(strike, x, -0.6F);
        x = Mth.lerp(recover, x, READY[UPPER_RIGHT][0]);
        float z = Mth.lerp(rise, READY[UPPER_RIGHT][1], -0.45F);
        z = Mth.lerp(strike, z, 1.1F);
        z = Mth.lerp(recover, z, READY[UPPER_RIGHT][1]);
        rightUpper.xRot = x;
        rightUpper.zRot = z;
        leftUpper.xRot = x;
        leftUpper.zRot = -z;
        rightUpperFore.xRot = Mth.lerp(rise * (1 - strike), READY[UPPER_RIGHT][2], 0);
        leftUpperFore.xRot = rightUpperFore.xRot;
        chest.xRot = Mth.lerp(strike * (1 - recover), -0.08F * rise, 0.2F);
    }

    /**
     * Its swords go out to either side as it settles on its legs, then everything above its waist turns once round clockwise, its head
     * still held on whom it faces.
     */
    private void spinCut(float t, float windup)
    {
        float out = eased(t / (windup * 0.6F)) * (1 - eased((t - windup - SPIN_TICKS - 4) / (SPIN_RECOVER - 4)));
        for (int arm = UPPER_RIGHT; arm <= UPPER_LEFT; arm++)
        {
            pose(arm, SPUN[arm], out);
            weapons[arm].xRot = Mth.lerp(out, SWORD_TILT, 0);
        }
        chest.xRot = Mth.lerp(out, HUNCH, 0);
        chest.yRot = Mth.TWO_PI * Mth.clamp((t - windup) / SPIN_TICKS, 0, 1);
        head.yRot -= chest.yRot;
        bend(SPIN_BEND * out);
    }

    /** Its arbalest arm turned out at someone else while the rest of it strikes, kicking as the bolt leaves, then drawn in to be reloaded. */
    private void aimAside(float t, float yaw, float pitch)
    {
        float raise = eased(t / 6), done = eased((t - ARBALEST_AIM - 3) / (ARBALEST_RECOVER - 3));
        float kick = Math.max(0, 1 - Math.abs(t - ARBALEST_AIM - 1) / 3);
        // Held on its line whatever its chest does as it bends into a blow
        float level = -1.45F + pitch * Mth.DEG_TO_RAD - chest.xRot * Mth.cos(yaw * Mth.DEG_TO_RAD) - 0.35F * kick;
        leftLower.xRot = Mth.lerp(done, Mth.lerp(raise, READY[LOWER_LEFT][0], level), -0.5F);
        leftLower.yRot = yaw * Mth.DEG_TO_RAD * raise * (1 - done);
        leftLower.zRot = Mth.lerp(raise * (1 - done), READY[LOWER_LEFT][1], 0);
        leftLowerFore.xRot = Mth.lerp(done, Mth.lerp(raise, READY[LOWER_LEFT][2], -0.1F), -1.1F);
    }

    /** The hammer goes up over its head, then it bends into the blow and brings it down on the floor before it. */
    private void hammer(float t, float windup)
    {
        float rise = eased(t / windup);
        float slam = Mth.clamp((t - windup) / 2, 0, 1);
        float recover = eased((t - windup - 6) / 10);
        float down = slam * (1 - recover);
        float x = Mth.lerp(rise, READY[LOWER_RIGHT][0], -3.0F);
        x = Mth.lerp(slam, x, SLAM[0]);
        rightLower.xRot = Mth.lerp(recover, x, READY[LOWER_RIGHT][0]);
        rightLower.zRot = Mth.lerp(rise * (1 - recover), READY[LOWER_RIGHT][1], SLAM[1]);
        rightLowerFore.xRot = Mth.lerp(down, READY[LOWER_RIGHT][2], SLAM[2]);
        chest.xRot = Mth.lerp(down, -0.1F * rise, SLAM_BOW);
        bend(SLAM_BEND * down);
    }

    /** The arbalest raised along its line to the target, kicking up as the bolt leaves. */
    private void aim(float t, float pitch)
    {
        float raise = eased(t / 6);
        float kick = Math.max(0, 1 - Math.abs(t - ARBALEST_AIM - 1) / 3);
        leftLower.xRot = Mth.lerp(raise, READY[LOWER_LEFT][0], -1.45F + pitch * Mth.DEG_TO_RAD) - 0.35F * kick;
        leftLowerFore.xRot = Mth.lerp(raise, READY[LOWER_LEFT][2], -0.1F);
        leftLower.zRot = Mth.lerp(raise, READY[LOWER_LEFT][1], -0.1F);
    }

    /** It sinks on its legs while its pistons compress, the hammer drawn back. */
    private void crouch(float c)
    {
        bend(eased(c));
        rightLower.xRot = Mth.lerp(c, READY[LOWER_RIGHT][0], 0.6F);
        rightUpper.xRot = leftUpper.xRot = Mth.lerp(c, READY[UPPER_RIGHT][0], 0.45F);
    }

    /**
     * In the air with its legs tucked and the hammer over its head; as it falls it swings the hammer down under it, so the hammer's head is the
     * lowest of it and meets the floor first.
     */
    private void leap(float f)
    {
        tuck(LEAP_TUCK);
        float strike = eased((f - 0.55F) / 0.35F);
        rightLower.xRot = Mth.lerp(strike, -3.0F, LEAP_STRIKE[0]);
        rightLower.zRot = Mth.lerp(strike, READY[LOWER_RIGHT][1], LEAP_STRIKE[1]);
        rightLowerFore.xRot = Mth.lerp(strike, READY[LOWER_RIGHT][2], LEAP_STRIKE[2]);
        chest.xRot = Mth.lerp(strike, HUNCH, LEAP_BOW);
        rightUpper.xRot = leftUpper.xRot = -0.9F;
        rightUpper.zRot = 0.7F;
        leftUpper.zRot = -0.7F;
    }

    /** Come down on bent legs behind its hammer, whose head is driven into the floor before it. */
    private void wedged(float amount)
    {
        bend(WEDGED_BEND * amount);
        rightLower.xRot = Mth.lerp(amount, READY[LOWER_RIGHT][0], WEDGED_STRIKE[0]);
        rightLower.zRot = Mth.lerp(amount, READY[LOWER_RIGHT][1], WEDGED_STRIKE[1]);
        rightLowerFore.xRot = Mth.lerp(amount, READY[LOWER_RIGHT][2], WEDGED_STRIKE[2]);
        chest.xRot = Mth.lerp(amount, HUNCH, WEDGED_BOW);
        rightUpper.xRot = leftUpper.xRot = Mth.lerp(amount, READY[UPPER_RIGHT][0], 0.1F);
    }

    private void tuck(float amount)
    {
        rightLeg.xRot = leftLeg.xRot = -1.0F * amount;
        rightShin.xRot = leftShin.xRot = 1.8F * amount;
    }

    /** Bends both legs and lowers everything they hold by what the bend takes off their height. */
    private void bend(float amount)
    {
        tuck(amount);
        float thigh = -1.0F * amount, knee = 1.8F * amount;
        float drop = THIGH + SHIN - (THIGH * Mth.cos(thigh) + SHIN * Mth.cos(thigh + knee));
        body.y += drop;
        rightLeg.y += drop;
        leftLeg.y += drop;
    }

    private static float eased(float f)
    {
        f = Mth.clamp(f, 0, 1);
        return f * f * (3 - 2 * f);
    }
}
