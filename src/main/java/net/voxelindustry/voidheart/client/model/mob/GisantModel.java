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
import net.voxelindustry.voidheart.client.render.state.GisantRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A figure of the halls' steel, to the pixel the one its blocks make, and what stands inside it: a lean body of ink with a long pale mask. Woken, the
 * steel opens on its own seams, the head's front in two leaves folding back to either side of the mask, the shoulders lifting off its arms as a mantle and
 * the robe hanging out from its hips in six plates, and its hands draw a glaive longer than it is tall. Modelled at a pixel to a sixteenth of a block, as
 * the blocks are.
 */
public class GisantModel extends EntityModel<GisantRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "gisant"), "main");

    private static final float GROUND = 24;
    // How high its hips, its robe's top, its shoulders and its head's foot are, in pixels over the ground
    private static final float HIPS = 47, WAIST = 56, SHOULDERS = 96, ARMS = 89;
    private static final float LEG = 26, ARM = 34;
    private static final int   ROBE = 6, MANTLE = 4;

    // Open: how much of their depth the plates keep, and how far each hangs out
    private static final float THIN = 0.34F;
    private static final float FRONT_OUT = 0.2F, BACK_OUT = 0.26F, SIDE_OUT = 0.3F;
    private static final float LEAF_OPEN = 1.95F, MANTLE_LIFT = 0.62F, MANTLE_SPLAY = 0.3F;
    // Its stride: how long one step of either foot is in blocks, and how far a foot swings and lifts in pixels
    private static final float STEP = 2.6F, SWING = 15, LIFT = 7;
    private static final float KNEEL_DROP = 25, KNEEL_LEAN = 0.34F;
    /** How much of the glaive's way round its shoulders go with. */
    private static final float TWIST = 0.4F, TWIST_MOST = 0.75F;

    private final ModelPart   body, neck, head, skull, mask, crown, chest, back, train, glaive, blade;
    private final ModelPart[] leaves = new ModelPart[2], thighs = new ModelPart[2], shins = new ModelPart[2], arms = new ModelPart[2], forearms = new ModelPart[2], hands = new ModelPart[2];
    private final ModelPart[] robe = new ModelPart[ROBE], mantle = new ModelPart[MANTLE];
    private final Bone        bone = new Bone();

    public GisantModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = body.getChild("head");
        skull = head.getChild("skull");
        mask = skull.getChild("mask");
        crown = head.getChild("crown");
        chest = body.getChild("chest");
        back = body.getChild("back");
        train = body.getChild("train");
        glaive = body.getChild("glaive");
        blade = glaive.getChild("blade");
        for (int side = 0; side < 2; side++)
        {
            leaves[side] = head.getChild("leaf" + side);
            thighs[side] = root.getChild("thigh" + side);
            shins[side] = root.getChild("shin" + side);
            arms[side] = body.getChild("arm" + side);
            forearms[side] = body.getChild("forearm" + side);
            hands[side] = body.getChild("hand" + side);
        }
        for (int n = 0; n < ROBE; n++)
            robe[n] = body.getChild("robe" + n);
        for (int n = 0; n < MANTLE; n++)
            mantle[n] = body.getChild("mantle" + n);
    }

    /** A place on its body, hung from its hips. */
    private static float over(float up)
    {
        return HIPS - up;
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 128).addBox(-11, over(92), -7, 22, 42, 14), PartPose.offset(0, GROUND - HIPS, 0));

        body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(196, 128).addBox(-3.5F, -10, -4, 7, 12, 7), PartPose.offset(0, over(91), 0));
        var head = body.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0, over(SHOULDERS), 0));
        var skull = head.addOrReplaceChild("skull", CubeListBuilder.create()
                .texOffs(224, 128).addBox(-5, -24, -9.5F, 10, 22, 9), PartPose.ZERO);
        skull.addOrReplaceChild("mask", CubeListBuilder.create()
                .texOffs(262, 128).addBox(-4.5F, -23.5F, -12, 9, 20, 2), PartPose.ZERO);
        head.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(352, 72).addBox(-8, -32, 0, 16, 32, 16, ModelBoxes.SUNK), PartPose.ZERO);
        for (int side = 0; side < 2; side++)
        {
            boolean right = side == 1;
            float way = right ? -1 : 1;
            // The head's front, each half hung at its outer edge
            head.addOrReplaceChild("leaf" + side, CubeListBuilder.create()
                    .texOffs(right ? 464 : 416, 72).addBox(right ? 0 : -8, -32, -16, 8, 32, 16, ModelBoxes.SUNK), PartPose.offset(way * 8, 0, 0));
            root.addOrReplaceChild("thigh" + side, CubeListBuilder.create()
                    .texOffs(72, 128).addBox(-3.5F, 0, -4, 7, 26, 8), PartPose.offset(way * 7, GROUND - HIPS, 0));
            root.addOrReplaceChild("shin" + side, CubeListBuilder.create()
                    .texOffs(102, 128).addBox(-3, 0.2F, -3.5F, 6, 26, 7, ModelBoxes.SUNK), PartPose.offset(way * 7, GROUND - HIPS + 21, 0));
            body.addOrReplaceChild("arm" + side, CubeListBuilder.create()
                    .texOffs(128, 128).addBox(-3, 0, -3, 6, 34, 6), PartPose.offsetAndRotation(way * 17, over(ARMS), 0, 0, 0, 0));
            body.addOrReplaceChild("forearm" + side, CubeListBuilder.create()
                    .texOffs(152, 128).addBox(-2.5F, 0, -2.5F, 5, 34, 5), PartPose.offsetAndRotation(way * 17, over(ARMS) + 3, 1, 0, 0, 0));
            var hand = body.addOrReplaceChild("hand" + side, CubeListBuilder.create()
                    .texOffs(172, 128).addBox(-3, -3, -3, 6, 7, 6, ModelBoxes.proud(4, 4, 4)), PartPose.offset(way * 17, over(ARMS) + 30, 2));
            for (int n = 0; n < 3; n++)
                hand.addOrReplaceChild("finger" + n, CubeListBuilder.create()
                        .texOffs(172, 142).addBox(-1, 0, -1, 2, 6, 2), PartPose.offsetAndRotation((n - 1) * 2.1F, 3.2F, -2, 0.9F, 0, 0));
        }

        body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 72).addBox(-12, 0, 0, 24, 40, 8, ModelBoxes.SUNK), PartPose.offset(0, over(SHOULDERS), -16));
        body.addOrReplaceChild("back", CubeListBuilder.create()
                .texOffs(64, 72).addBox(-12, 0, -8, 24, 40, 8, ModelBoxes.SUNK), PartPose.offset(0, over(SHOULDERS), 16));
        for (int n = 0; n < MANTLE; n++)
        {
            boolean right = n % 2 == 1, rear = n >= 2;
            body.addOrReplaceChild("mantle" + n, CubeListBuilder.create()
                    .texOffs(128 + n * 56, 72).addBox(right ? -12 : 0, 0, rear ? 0 : -16, 12, 40, 16, ModelBoxes.SUNK), PartPose.offset(right ? -12 : 12, over(SHOULDERS), 0));
        }
        // Two plates before, two behind, one at either side, hung from the waist
        for (int n = 0; n < 4; n++)
        {
            boolean right = n % 2 == 1, rear = n >= 2;
            body.addOrReplaceChild("robe" + n, CubeListBuilder.create()
                    .texOffs(n * 64, 0).addBox(right ? -24 : 0, 0, rear ? -8 : 0, 24, 56, 8, ModelBoxes.SUNK), PartPose.offset(0, over(WAIST), rear ? 16 : -16));
        }
        for (int side = 0; side < 2; side++)
            body.addOrReplaceChild("robe" + (4 + side), CubeListBuilder.create()
                    .texOffs(256 + side * 48, 0).addBox(side == 1 ? 0 : -8, 0, -8, 8, 56, 16, ModelBoxes.SUNK), PartPose.offset(side == 1 ? -24 : 24, over(WAIST), 0));
        body.addOrReplaceChild("train", CubeListBuilder.create()
                .texOffs(0, 190).addBox(-10, 0, 0, 20, 54, 0, ModelBoxes.FRONT), PartPose.offset(0, over(WAIST), 7.3F));

        var glaive = body.addOrReplaceChild("glaive", CubeListBuilder.create()
                .texOffs(352, 0).addBox(-1.5F, -1.5F, -35, 3, 3, 69)
                .texOffs(352, 0).addBox(-1.5F, -1.5F, -104, 3, 3, 69, ModelBoxes.SUNK), PartPose.offset(0, over(64), -20));
        var blade = glaive.addOrReplaceChild("blade", CubeListBuilder.create()
                .texOffs(284, 128).addBox(-2.5F, -2.5F, -102, 5, 5, 8)
                .texOffs(310, 128).addBox(-1, -3, -120, 2, 16, 22, ModelBoxes.SUNK), PartPose.ZERO);
        // The rest of it bent back from its edge to a point, and a spur on its other side
        blade.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(358, 128).addBox(-1, 0, -23, 2, 13, 24, ModelBoxes.proud(-3, -3, -3)), PartPose.offsetAndRotation(0, -2, -118, -0.3F, 0, 0));
        blade.addOrReplaceChild("spur", CubeListBuilder.create()
                .texOffs(410, 128).addBox(-1, -6, -12, 2, 6, 12, ModelBoxes.proud(-5, -5, -5)), PartPose.offsetAndRotation(0, -1, -97, -0.5F, 0, 0));
        return LayerDefinition.create(mesh, 512, 256);
    }

    /** Two bones from a joint to a place, bent toward a way, and each part laid along its own. */
    private static final class Bone
    {
        private float midX, midY, midZ, endX, endY, endZ;

        private void bend(float x, float y, float z, float toX, float toY, float toZ, float length, float bendX, float bendY, float bendZ)
        {
            float wayX = toX - x, wayY = toY - y, wayZ = toZ - z;
            float far = Math.max(1e-3F, Mth.sqrt(wayX * wayX + wayY * wayY + wayZ * wayZ));
            float reach = Mth.clamp(far, 2, length * 1.99F);
            wayX /= far;
            wayY /= far;
            wayZ /= far;
            float off = Mth.sqrt(Math.max(0, length * length - reach * reach / 4));
            // The bend's way squared off the line between the two ends
            float dot = bendX * wayX + bendY * wayY + bendZ * wayZ;
            bendX -= dot * wayX;
            bendY -= dot * wayY;
            bendZ -= dot * wayZ;
            float long_ = Math.max(1e-3F, Mth.sqrt(bendX * bendX + bendY * bendY + bendZ * bendZ));
            midX = x + wayX * reach / 2 + bendX / long_ * off;
            midY = y + wayY * reach / 2 + bendY / long_ * off;
            midZ = z + wayZ * reach / 2 + bendZ / long_ * off;
            endX = x + wayX * reach;
            endY = y + wayY * reach;
            endZ = z + wayZ * reach;
        }

        /** Lays a part that hangs down its own y from one place toward another. */
        private static void lay(ModelPart part, float x, float y, float z, float toX, float toY, float toZ)
        {
            float wayX = toX - x, wayY = toY - y, wayZ = toZ - z;
            float far = Math.max(1e-3F, Mth.sqrt(wayX * wayX + wayY * wayY + wayZ * wayZ));
            part.x = x;
            part.y = y;
            part.z = z;
            part.xRot = (float) Math.acos(Mth.clamp(wayY / far, -1, 1));
            part.yRot = (float) Mth.atan2(wayX, wayZ);
            part.zRot = 0;
        }
    }

    @Override
    public void setupAnim(GisantRenderState state)
    {
        super.setupAnim(state);
        float open = Mth.smoothstep(state.open), shut = 1 - open, kneel = Mth.smoothstep(state.kneel);
        float breath = Mth.sin(state.ageInTicks * 0.06F) * open;
        // The leaves of its head part before the rest of it does
        float leaf = Mth.smoothstep(Mth.clamp(state.open * 1.7F, 0, 1));
        float step = state.stride / STEP * Mth.PI;

        float twist = Mth.clamp(state.round * TWIST * Mth.clamp(1.2F - state.up, 0, 1), -TWIST_MOST, TWIST_MOST) * state.drawn;
        body.y += kneel * KNEEL_DROP + Mth.abs(Mth.sin(step)) * 1.6F * state.pace;
        body.yRot = twist;
        body.xRot = kneel * KNEEL_LEAN + 0.05F * state.pace;

        head.yRot = state.headYaw - twist;
        head.xRot = state.headPitch + kneel * 0.35F;
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            leaves[side].yRot = -way * LEAF_OPEN * leaf;
            leaves[side].xScale = Mth.lerp(leaf, 1, THIN);
        }
        crown.zScale = Mth.lerp(open, 1, 0.55F);

        chest.zScale = back.zScale = Mth.lerp(open, 1, THIN);
        chest.z += open * 6.4F;
        back.z -= open * 6.4F;
        chest.xRot = -0.05F * open - breath * 0.012F;
        for (int n = 0; n < MANTLE; n++)
        {
            float way = n % 2 == 1 ? -1 : 1, rear = n >= 2 ? 1 : -1;
            mantle[n].xScale = Mth.lerp(open, 1, THIN);
            mantle[n].zRot = -way * open * (MANTLE_LIFT + breath * 0.03F + 0.12F * kneel);
            mantle[n].yRot = way * rear * -MANTLE_SPLAY * open;
            mantle[n].y -= open * 2;
        }
        for (int n = 0; n < 4; n++)
        {
            float way = n % 2 == 1 ? -1 : 1, rear = n >= 2 ? 1 : -1;
            float swung = Mth.sin(step) * way * rear * state.pace;
            robe[n].zScale = Mth.lerp(open, 1, THIN);
            robe[n].z -= rear * open * 5;
            robe[n].xRot = rear * open * ((rear > 0 ? BACK_OUT : FRONT_OUT) + 0.1F * Math.max(0, swung) + 0.5F * kneel);
            robe[n].zRot = -way * open * (0.09F + 0.05F * kneel);
        }
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            robe[4 + side].xScale = Mth.lerp(open, 1, THIN);
            robe[4 + side].x -= way * open * 4;
            robe[4 + side].zRot = -way * open * (SIDE_OUT + 0.35F * kneel + breath * 0.01F);
        }
        train.visible = open > 0.05F;
        train.xRot = open * (0.34F + 0.25F * state.pace + 0.3F * kneel + breath * 0.03F);

        for (int side = 0; side < 2; side++)
            leg(side, step, kneel, open, state.pace);
        glaive(state, open, kneel, twist);
    }

    private void leg(int side, float step, float kneel, float open, float pace)
    {
        float way = side == 0 ? 1 : -1;
        float swing = Mth.sin(step) * way * pace, lift = Math.max(0, Mth.cos(step) * way) * pace;
        float hipX = way * 7, hipY = body.y, hipZ = 0;
        // Kneeling, one knee before and one under it
        float footX = way * Mth.lerp(open, 7, 9), footY = GROUND - 2 - lift * LIFT, footZ = -swing * SWING + kneel * (side == 0 ? -9 : 21);
        bone.bend(hipX, hipY, hipZ, footX, footY, footZ, LEG - 2, 0, 0, -1);
        Bone.lay(thighs[side], hipX, hipY, hipZ, bone.midX, bone.midY, bone.midZ);
        Bone.lay(shins[side], bone.midX, bone.midY, bone.midZ, bone.endX, bone.endY, bone.endZ);
    }

    private void glaive(GisantRenderState state, float open, float kneel, float twist)
    {
        // Carried it stands by its right side, worked it is held out before its chest, and raised over its head
        float carried = Mth.clamp(state.up / 1.4F, 0, 1), raised = Mth.clamp((state.up - 1.5F) / 0.5F, 0, 1);
        float round = state.round - twist;
        float holdX = Mth.lerp(carried * (1 - raised), -Mth.sin(round) * 13, -25), holdUp = Mth.lerp(carried, 66, 60) + raised * 36;
        float holdZ = Mth.lerp(carried, -8 - Math.max(0.2F, Mth.cos(round)) * 14, -15) + raised * 4;
        glaive.visible = state.drawn > 0.02F;
        glaive.x = holdX;
        glaive.y = over(holdUp);
        glaive.z = holdZ;
        glaive.xRot = -state.up;
        glaive.yRot = round;
        glaive.zScale = Math.max(0.02F, Mth.smoothstep(state.drawn));
        blade.zRot = state.roll;

        // Its hands on the shaft, the right the further back
        float wayX = -Mth.sin(round) * Mth.cos(state.up), wayY = -Mth.sin(state.up), wayZ = -Mth.cos(round) * Mth.cos(state.up);
        float grip = Mth.smoothstep(Mth.clamp(state.open * 2 - 1, 0, 1));
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            float along = side == 0 ? Mth.lerp(carried, 9, 22) : Mth.lerp(carried, -20, -8);
            float shoulderX = way * 15, shoulderY = over(ARMS), shoulderZ = 0;
            float toX = Mth.lerp(grip, way * 18, holdX + wayX * along), toY = Mth.lerp(grip, over(ARMS - 62), glaive.y + wayY * along), toZ = Mth.lerp(grip, 0, holdZ + wayZ * along);
            // Left to itself its other hand hangs, the glaive carried in one
            if (side == 0)
            {
                float hangs = grip * carried * (1 - raised);
                toX = Mth.lerp(hangs, toX, 25);
                toY = Mth.lerp(hangs, toY, over(ARMS - 57));
                toZ = Mth.lerp(hangs, toZ, -6 - 5 * Mth.sin(state.stride / STEP * Mth.PI) * state.pace);
            }
            // Shut in, its elbows lie back within the steel
            bone.bend(shoulderX, shoulderY, shoulderZ, toX, toY, toZ, ARM - 2, way * 0.8F * grip, 0.5F * grip, 0.8F);
            Bone.lay(arms[side], shoulderX, shoulderY, shoulderZ, bone.midX, bone.midY, bone.midZ);
            Bone.lay(forearms[side], bone.midX, bone.midY, bone.midZ, bone.endX, bone.endY, bone.endZ);
            Bone.lay(hands[side], bone.endX, bone.endY, bone.endZ, bone.endX * 2 - bone.midX, bone.endY * 2 - bone.midY, bone.endZ * 2 - bone.midZ);
        }
    }
}
