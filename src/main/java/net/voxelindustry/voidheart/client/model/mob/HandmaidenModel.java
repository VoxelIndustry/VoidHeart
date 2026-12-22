package net.voxelindustry.voidheart.client.model.mob;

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
import net.voxelindustry.voidheart.client.render.state.HandmaidenRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenArms;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance.*;

/**
 * Six thin arms of two bones each ending in a long four-fingered hand, and a narrow ribbed body still tied to the stone behind it by cords of ink, a long
 * neck stooping from it to a pale mask with its lips sewn, seven knitting pins fanned behind its veil. Modelled at half size, a pixel to an eighth of a
 * block, about the stain it comes out of. Its hands are where the server has them, and its arms are laid from its shoulders to them by
 * {@link HandmaidenArms}, their bones growing with the way they span.
 */
public class HandmaidenModel extends EntityModel<HandmaidenRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "handmaiden"), "main");

    public static final float SCALE = 2;
    private static final float PIXELS = 16 / SCALE;
    private static final float GROUND = 24;

    private static final int   FINGERS = 4, PINS = 7, CORDS = 4, NECK = 5, RIBS = 3;
    private static final float LONG = 60, NECK_LONG = 11;
    private static final float KNUCKLE = 11;
    // How far its body is behind the stain hidden and before it bared, in blocks
    private static final double HIDDEN = -3.6, BARED = 0.3;
    private static final float  BOW = 0.4F, PIN_FAN = 0.36F;
    // How a finger bends resting, open, closed and held out, and how much it does at work
    private static final float RESTING = 0.2F, OPEN = -0.12F, CLOSED = 1.05F, BEGGING = 0.28F, WORKING = 0.4F;

    private final ModelPart     body, head, veil;
    private final ModelPart[]   uppers = new ModelPart[HANDS], elbows = new ModelPart[HANDS], fores = new ModelPart[HANDS], hands = new ModelPart[HANDS];
    private final ModelPart[][] fingers = new ModelPart[HANDS][FINGERS + 1], tips = new ModelPart[HANDS][FINGERS + 1];
    private final ModelPart[]   neck = new ModelPart[NECK];

    public HandmaidenModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = root.getChild("head");
        veil = head.getChild("veil");
        for (int n = 0; n < NECK; n++)
            neck[n] = root.getChild("neck" + n);
        for (int hand = 0; hand < HANDS; hand++)
        {
            uppers[hand] = root.getChild("upper" + hand);
            elbows[hand] = root.getChild("elbow" + hand);
            fores[hand] = root.getChild("fore" + hand);
            hands[hand] = root.getChild("hand" + hand);
            for (int n = 0; n <= FINGERS; n++)
            {
                fingers[hand][n] = hands[hand].getChild("finger" + n);
                tips[hand][n] = fingers[hand][n].getChild("tip");
            }
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        body(root);
        head(root);
        var at = new Vec3[NECK + 1];
        neck(1, true, at);
        for (int n = 0; n < NECK; n++)
        {
            var bone = Bone.between(at[n], at[n + 1]);
            // Each a hair thinner than the one before it, so no two share a plane where they run into each other
            root.addOrReplaceChild("neck" + n, CubeListBuilder.create()
                    .texOffs(44, 64).addBox(-3.5F, -1, -3.5F, 7, 11, 7, new CubeDeformation(-n * 0.2F)), bone.pose());
        }
        var out = new Vec3(0, 0, 1);
        for (int hand = 0; hand < HANDS; hand++)
        {
            int side = HandmaidenArms.side(hand), row = HandmaidenArms.row(hand);
            var shoulder = HandmaidenArms.shoulder(hand, 1);
            var rest = new Vec3(side * (6 + row), 5 - row * 4.3, 0.4 + row * 0.03);
            var elbow = HandmaidenArms.elbow(shoulder, rest, HandmaidenArms.pole(hand, rest));
            var upper = Bone.between(shoulder, elbow);
            var fore = Bone.between(elbow, rest);
            root.addOrReplaceChild("upper" + hand, CubeListBuilder.create()
                    .texOffs(0, 50).addBox(-3, 0, -3, 6, LONG, 6), upper.pose());
            root.addOrReplaceChild("elbow" + hand, CubeListBuilder.create()
                    .texOffs(44, 50).addBox(-3.6F, -3.6F, -3.6F, 7, 7, 7), fore.pose());
            root.addOrReplaceChild("fore" + hand, CubeListBuilder.create()
                    .texOffs(24, 50).addBox(-2.5F, 0, -2.5F, 5, LONG, 5), fore.pose());
            hand(root, hand, turned(place(rest), new Vec3(rest.x, rest.y, 0), out.scale(-1)));
        }
        return LayerDefinition.create(mesh, 256, 128);
    }

    private static void body(PartDefinition root)
    {
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-13, -20, -7, 26, 36, 14)
                .texOffs(80, 72).addBox(-8, 15, -5, 16, 20, 10), PartPose.offset(0, GROUND, 0));
        // Its shoulders, drawn up round the root of its neck
        body.addOrReplaceChild("yoke", CubeListBuilder.create()
                .texOffs(80, 56).addBox(-15, -4, -5, 30, 6, 10), PartPose.offsetAndRotation(0, -18, -2, 0.3F, 0, 0));
        for (int side = 0; side < 2; side++)
            for (int n = 0; n < RIBS; n++)
                body.addOrReplaceChild((side == 0 ? "left_rib" : "right_rib") + n, (side == 0 ? CubeListBuilder.create() : CubeListBuilder.create().mirror())
                        .texOffs(80, 50).addBox(side == 0 ? 0 : -11, -1, -1, 11, 2, 2), PartPose.offsetAndRotation(side == 0 ? 1 : -1, -8 + n * 7, -7.6F, 0, side == 0 ? -0.12F : 0.12F, side == 0 ? 0.28F : -0.28F));
        for (int n = 0; n < CORDS; n++)
            body.addOrReplaceChild("cord" + n, CubeListBuilder.create()
                    .texOffs(134, 72).addBox(-1.5F, -1.5F, 0, 3, 3, 28), PartPose.offsetAndRotation((n % 2 == 0 ? -1 : 1) * 8, n < 2 ? -13 : 9, 6, (n < 2 ? 1 : -1) * 0.16F, (n % 2 == 0 ? -1 : 1) * 0.2F, 0));
    }

    private static void head(PartDefinition root)
    {
        var mask = place(HandmaidenArms.mask(true, 1));
        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(80, 0).addBox(-6, -10, -4, 12, 15, 12)
                .texOffs(132, 0).addBox(-5, -12, -6.2F, 10, 2, 2, new CubeDeformation(-ModelBoxes.GAP))
                .texOffs(132, 4).addBox(-7, -10, -6.2F, 14, 12, 2)
                .texOffs(132, 18).addBox(-6, 2, -6.2F, 12, 4, 2, new CubeDeformation(-ModelBoxes.GAP))
                .texOffs(160, 18).addBox(-4, 6, -6.2F, 8, 4, 2, new CubeDeformation(-2 * ModelBoxes.GAP))
                .texOffs(156, 0).addBox(-2, 10, -6.2F, 4, 2, 2, new CubeDeformation(-3 * ModelBoxes.GAP)), PartPose.offsetAndRotation(mask.x, mask.y, mask.z, BOW, 0, 0));
        head.addOrReplaceChild("veil", CubeListBuilder.create()
                .texOffs(176, 0).addBox(-11, 0, 0, 22, 34, 0, ModelBoxes.BACK), PartPose.offsetAndRotation(0, -10.5F, 8.6F, 0.12F, 0, 0));
        for (int n = 0; n < PINS; n++)
            head.addOrReplaceChild("pin" + n, CubeListBuilder.create()
                    .texOffs(72, 50).addBox(-1, -32, -1, 2, 30, 2, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, -4, 5 + n * 0.12F, -0.12F, 0, (n - (PINS - 1) / 2F) * PIN_FAN));
    }

    private static void hand(PartDefinition root, int hand, PartPose pose)
    {
        var palm = root.addOrReplaceChild("hand" + hand, CubeListBuilder.create()
                .texOffs(80, 28).addBox(-6, -7, -2.5F, 12, 13, 5), pose);
        for (int n = 0; n < FINGERS; n++)
            finger(palm, n, PartPose.offsetAndRotation(-4.4F + n * 2.95F, 5, 0, -RESTING, 0, spread(n)));
        int side = HandmaidenArms.side(hand);
        finger(palm, FINGERS, PartPose.offsetAndRotation(side * 5, -3, -0.6F, -RESTING, 0, -side * 0.9F));
    }

    private static void finger(PartDefinition palm, int n, PartPose pose)
    {
        palm.addOrReplaceChild("finger" + n, CubeListBuilder.create()
                .texOffs(114, 28).addBox(-1.5F, 0, -1.5F, 3, 11, 3, new CubeDeformation(-n * 0.03F)), pose)
                .addOrReplaceChild("tip", CubeListBuilder.create()
                        .texOffs(126, 28).addBox(-1, -0.5F, -1, 2, 12, 2, new CubeDeformation(-n * 0.03F)), PartPose.offsetAndRotation(0, KNUCKLE, 0, -RESTING, 0, 0));
    }

    private static float spread(int finger)
    {
        return (1.5F - finger) * 0.13F;
    }

    // From blocks right, up and out of the stain to the model's own space, which faces its front down -z

    private static Vector3f place(Vec3 local)
    {
        return way(local).mul(PIXELS).add(0, GROUND, 0);
    }

    private static Vector3f way(Vec3 local)
    {
        return new Vector3f((float) local.x, (float) -local.y, (float) -local.z);
    }

    /** A limb's bone, laid from one place to another. */
    private record Bone(Vector3f from, float lean, float turn, float along)
    {
        private static Bone between(Vec3 from, Vec3 to)
        {
            var way = way(to.subtract(from));
            float far = way.length();
            if (far < 1e-4F)
                return new Bone(place(from), 0, 0, 0.001F);
            way.div(far);
            return new Bone(place(from), (float) Math.acos(Mth.clamp(way.y, -1, 1)), (float) Mth.atan2(way.x, way.z), far * PIXELS);
        }

        private PartPose pose()
        {
            return PartPose.offsetAndRotation(from.x, from.y, from.z, lean, turn, 0);
        }

        private void lay(ModelPart part, float modelled)
        {
            part.x = from.x;
            part.y = from.y;
            part.z = from.z;
            part.xRot = lean;
            part.yRot = turn;
            part.yScale = along / modelled;
        }
    }

    /** A hand's pose, its fingers pointing one way and its palm facing another. */
    private static PartPose turned(Vector3f at, Vec3 fingers, Vec3 palm)
    {
        var along = way(fingers).normalize();
        var back = way(palm).negate();
        back.sub(new Vector3f(along).mul(back.dot(along)));
        if (back.lengthSquared() < 1e-6F)
            back.set(along.y, -along.x, 0).add(0, 0, 1e-3F);
        back.normalize();
        var angles = new Quaternionf().setFromNormalized(new Matrix3f(along.cross(back, new Vector3f()), along, back)).getEulerAnglesZYX(new Vector3f());
        return PartPose.offsetAndRotation(at.x, at.y, at.z, angles.x, angles.y, angles.z);
    }

    /** Its neck, from between its shoulders up, out and down to the back of its mask. */
    private static void neck(double bared, boolean wall, Vec3[] into)
    {
        double out = HIDDEN + (BARED - HIDDEN) * bared;
        var from = new Vec3(0, 2, out);
        var to = HandmaidenArms.mask(wall, bared).add(0, 0.5, -0.5);
        var over = new Vec3(0, 3.6, (out + to.z) / 2 + 1);
        for (int n = 0; n < into.length; n++)
        {
            double t = n / (double) (into.length - 1), left = 1 - t;
            into[n] = from.scale(left * left).add(over.scale(2 * left * t)).add(to.scale(t * t));
        }
    }

    private final Vec3[] joints = new Vec3[NECK + 1];

    @Override
    public void setupAnim(HandmaidenRenderState state)
    {
        super.setupAnim(state);
        boolean out = state.bared > 0.01F, wall = state.seat == null || state.seat.isWall();
        body.visible = head.visible = out;
        float breath = Mth.sin(state.ageInTicks * 0.07F);
        if (out)
        {
            double eased = Mth.smoothstep(state.bared);
            body.z = (float) -(HIDDEN + (BARED - HIDDEN) * eased) * PIXELS;
            body.xRot = (wall ? 0.12F : 0.5F) * (float) eased + breath * 0.02F;
            var mask = place(HandmaidenArms.mask(wall, eased));
            head.setPos(mask.x, mask.y + breath * 0.6F, mask.z);
            // Bent over its work, its gaze going from one hand to the other
            head.xRot = (wall ? BOW : BOW + 0.35F) + Mth.sin(state.ageInTicks * 0.11F) * 0.05F;
            head.yRot = Mth.sin(state.ageInTicks * 0.06F) * 0.22F;
            head.zRot = Mth.sin(state.ageInTicks * 0.045F) * 0.12F;
            veil.xRot += breath * 0.05F;
            neck(eased, wall, joints);
            for (int n = 0; n < NECK; n++)
                Bone.between(joints[n], joints[n + 1]).lay(neck[n], NECK_LONG - 1);
        }
        for (int n = 0; n < NECK; n++)
            neck[n].visible = out;
        for (int hand = 0; hand < HANDS; hand++)
            arm(state, hand);
    }

    private void arm(HandmaidenRenderState state, int hand)
    {
        var at = state.hands[hand];
        var shoulder = HandmaidenArms.shoulder(hand, Mth.smoothstep(state.bared));
        var elbow = HandmaidenArms.elbow(shoulder, at, HandmaidenArms.pole(hand, at));
        var fore = Bone.between(elbow, at);
        Bone.between(shoulder, elbow).lay(uppers[hand], LONG);
        fore.lay(elbows[hand], 1);
        // Small while the arm is only coming out of the stone
        float grown = Mth.clamp(fore.along / 24, 0.35F, 1);
        elbows[hand].xScale = elbows[hand].yScale = elbows[hand].zScale = grown;
        uppers[hand].xScale = uppers[hand].zScale = fores[hand].xScale = fores[hand].zScale = grown;
        fore.lay(fores[hand], LONG);

        hands[hand].loadPose(turned(place(at), state.fingers[hand], state.palms[hand]));
        float curl = Mth.lerp(state.grasp, Mth.lerp(state.beg, Mth.lerp(state.poise, RESTING, OPEN), BEGGING), CLOSED);
        for (int n = 0; n <= FINGERS; n++)
        {
            float work = state.busy * WORKING * (0.5F + 0.5F * Mth.sin(state.ageInTicks * 0.45F + n * 1.3F + hand * 2.1F));
            fingers[hand][n].xRot = -(curl + work) * (n == FINGERS ? 0.7F : 1);
            tips[hand][n].xRot = -(curl * 1.1F + work * 1.4F);
            if (n < FINGERS)
                fingers[hand][n].zRot = spread(n) * (1 + state.poise * 1.6F * (1 - state.grasp));
        }
    }
}
