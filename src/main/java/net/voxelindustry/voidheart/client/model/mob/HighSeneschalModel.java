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
import net.voxelindustry.voidheart.client.render.state.HighSeneschalRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The High Seneschal come down from its statues: a tall narrow body of ink in a robe of the halls' own stone, hung about it in long slabs that never quite touch,
 * a long pale mask under a crown of three steles, and a staff taller than it is with a lit socket held in its ring. A pixel to a sixteenth of a block.
 */
public class HighSeneschalModel extends EntityModel<HighSeneschalRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "high_seneschal"), "main");
    /** Its staff alone, standing on its foot, as it is left behind. */
    public static final ModelLayerLocation STAFF = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "high_seneschal"), "staff");

    private static final float GROUND = 24;
    private static final float WAIST = 80, SHOULDERS = 113, ARMS = 108;
    private static final float ARM = 34;
    private static final int   PANELS = 4;
    /** How far its staff goes below where it is held upright, and above. */
    private static final float FOOT = 60, TOP = 88;
    private static final float FRONT_OUT = 0.1F, SIDE_OUT = 0.12F;
    private static final float KNEEL_DROP = 30;
    private static final float TWIST = 0.4F, TWIST_MOST = 0.8F;
    /** How long a swing of its robe is as it glides, in blocks. */
    private static final float SWAY = 3.4F;

    private final ModelPart   body, chest, head, train, staff, socket;
    private final ModelPart[] panels = new ModelPart[PANELS], sides = new ModelPart[2], mantle = new ModelPart[2], lower = new ModelPart[2];
    private final ModelPart[] arms = new ModelPart[2], forearms = new ModelPart[2], sleeves = new ModelPart[2], hands = new ModelPart[2];
    private final GisantModel.Bone bone = new GisantModel.Bone();

    public HighSeneschalModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        chest = body.getChild("chest");
        head = chest.getChild("head");
        train = body.getChild("train");
        staff = root.getChild("staff");
        socket = staff.getChild("socket");
        for (int n = 0; n < PANELS; n++)
            panels[n] = body.getChild("panel" + n);
        for (int side = 0; side < 2; side++)
        {
            sides[side] = body.getChild("side" + side);
            mantle[side] = chest.getChild("mantle" + side);
            lower[side] = chest.getChild("lower" + side);
            arms[side] = root.getChild("arm" + side);
            forearms[side] = root.getChild("forearm" + side);
            sleeves[side] = forearms[side].getChild("sleeve");
            hands[side] = root.getChild("hand" + side);
        }
    }

    /** The mask's outline down from its brow: {first column, columns, first row, rows}, a corner of it gone. */
    private static final int[][] MASK = { { 2, 6, 0, 1 }, { 1, 10, 1, 2 }, { 0, 12, 3, 9 }, { 1, 10, 12, 3 }, { 2, 8, 15, 3 }, { 3, 6, 18, 2 }, { 4, 4, 20, 2 } };

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(228, 0).addBox(-11, 1, -8, 22, 72, 16), PartPose.offset(0, GROUND - WAIST, 0));
        for (int n = 0; n < PANELS; n++)
        {
            boolean right = n % 2 == 1, rear = n >= 2;
            body.addOrReplaceChild("panel" + n, CubeListBuilder.create()
                    .texOffs(n * 36, 0).addBox(right ? -15.5F : 0.5F, 0, -1.5F, 15, 74, 3), PartPose.offset(0, 0, rear ? 11 : -11));
        }
        for (int side = 0; side < 2; side++)
            body.addOrReplaceChild("side" + side, CubeListBuilder.create()
                    .texOffs(144 + side * 42, 0).addBox(-1.5F, 0, -9, 3, 74, 18), PartPose.offset(side == 1 ? -16.8F : 16.8F, 1, 0));
        body.addOrReplaceChild("train", CubeListBuilder.create()
                .texOffs(0, 144).addBox(-11, 0, 0, 22, 78, 0, ModelBoxes.BACK), PartPose.offset(0, 2, 13.4F));

        // Its chest and all over it, which bows at the waist
        var chest = body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(304, 0).addBox(-11, -33, -7, 22, 36, 14, ModelBoxes.SUNK), PartPose.ZERO);
        for (int side = 0; side < 2; side++)
        {
            boolean right = side == 1;
            chest.addOrReplaceChild("mantle" + side, CubeListBuilder.create()
                    .texOffs(304 + side * 74, 52).addBox(right ? -17 : 0, -3, -10, 17, 5, 20), PartPose.offsetAndRotation(right ? -5 : 5, -33, 0, 0, 0, right ? -0.3F : 0.3F));
            chest.addOrReplaceChild("lower" + side, CubeListBuilder.create()
                    .texOffs(304 + side * 56, 78).addBox(-2, 0, -9, 4, 24, 18), PartPose.offsetAndRotation(right ? -19 : 19, -27, 0, 0, 0, right ? 0.16F : -0.16F));
        }
        chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(456, 60).addBox(-3.5F, -14, -3.5F, 7, 16, 7), PartPose.offset(0, -33, 0));
        var head = chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(448, 0).addBox(-7, -21, -6, 14, 20, 14), PartPose.offset(0, -41, 0));
        // Cut to the face's outline a few rows at a time, all from one sheet of it
        var mask = CubeListBuilder.create();
        for (int[] rows : MASK)
            mask.texOffs(448 + rows[0], 36 + rows[2]).addBox(rows[0] - 6, rows[2] - 22, -9, rows[1], rows[3], 2);
        head.addOrReplaceChild("mask", mask, PartPose.ZERO);
        for (int n = -1; n <= 1; n++)
            head.addOrReplaceChild("stele" + (n + 1), CubeListBuilder.create()
                    .texOffs(476 + (n + 1) * 12, 36).addBox(-2, n == 0 ? -20 : -15, -1, 4, 20, 2), PartPose.offsetAndRotation(n * 5, -20, 1, 0, 0, n * 0.16F));

        for (int side = 0; side < 2; side++)
        {
            root.addOrReplaceChild("arm" + side, CubeListBuilder.create()
                    .texOffs(0, 96).addBox(-3.5F, 0, -3.5F, 7, 34, 7), PartPose.offset(side == 1 ? -15 : 15, GROUND - ARMS, 0));
            var forearm = root.addOrReplaceChild("forearm" + side, CubeListBuilder.create()
                    .texOffs(28, 96).addBox(-2.5F, 0, -2.5F, 5, 34, 5), PartPose.offset(side == 1 ? -15 : 15, GROUND - ARMS + 34, 0));
            forearm.addOrReplaceChild("sleeve", CubeListBuilder.create()
                    .texOffs(80, 96).addBox(-4, 0, -2, 8, 25, 12), PartPose.offset(0, 3, 0));
            var hand = root.addOrReplaceChild("hand" + side, CubeListBuilder.create()
                    .texOffs(52, 96).addBox(-3, -3, -3, 6, 8, 6), PartPose.offset(side == 1 ? -15 : 15, GROUND - ARMS + 70, 0));
            for (int n = 0; n < 3; n++)
                hand.addOrReplaceChild("finger" + n, CubeListBuilder.create()
                        .texOffs(52, 112).addBox(-1, 0, -1, 2, 8, 2), PartPose.offsetAndRotation((n - 1) * 2.1F, 4.2F, -2, 0.9F, 0, 0));
        }
        staff(root, PartPose.offset(-20, GROUND - FOOT, -14));
        return LayerDefinition.create(mesh, 512, 256);
    }

    public static LayerDefinition createStaffLayer()
    {
        var mesh = new MeshDefinition();
        staff(mesh.getRoot(), PartPose.offsetAndRotation(0, GROUND - FOOT, 0, -Mth.HALF_PI, 0, 0));
        return LayerDefinition.create(mesh, 512, 256);
    }

    /** A staff along its own z, its head forward, held at its middle. */
    private static void staff(PartDefinition root, PartPose pose)
    {
        var staff = root.addOrReplaceChild("staff", CubeListBuilder.create()
                .texOffs(120, 96).addBox(-1.5F, -1.5F, -14, 3, 3, 74)
                .texOffs(120, 96).addBox(-1.5F, -1.5F, -TOP, 3, 3, 74, ModelBoxes.SUNK), pose);
        // A square ring about a socket, and three spines over it
        staff.addOrReplaceChild("ring", CubeListBuilder.create()
                .texOffs(280, 124).addBox(-10, -2, -TOP - 22, 3, 4, 20)
                .texOffs(280, 124).addBox(7, -2, -TOP - 22, 3, 4, 20)
                .texOffs(330, 124).addBox(-10, -2, -TOP - 2, 20, 4, 3, ModelBoxes.PROUD)
                .texOffs(330, 124).addBox(-10, -2, -TOP - 25, 20, 4, 3, ModelBoxes.PROUD), PartPose.ZERO);
        staff.addOrReplaceChild("socket", CubeListBuilder.create()
                .texOffs(380, 124).addBox(-4, -4, -4, 8, 8, 8), PartPose.offset(0, 0, -TOP - 12));
        for (int n = -1; n <= 1; n++)
            staff.addOrReplaceChild("spine" + (n + 1), CubeListBuilder.create()
                    .texOffs(414, 124).addBox(-1, -1, n == 0 ? -16 : -10, 2, 2, 16), PartPose.offsetAndRotation(n * 7, 0, -TOP - 24, 0, -n * 0.24F, 0));
    }

    @Override
    public void setupAnim(HighSeneschalRenderState state)
    {
        super.setupAnim(state);
        float kneel = Mth.smoothstep(state.kneel), breath = Mth.sin(state.ageInTicks * 0.05F);
        float sway = state.stride / SWAY * Mth.PI;
        float level = Mth.clamp(1.2F - Mth.abs(state.up), 0, 1);
        float twist = Mth.clamp(state.round * TWIST * level, -TWIST_MOST, TWIST_MOST);
        // It glides rather than walks, a hand over the floor
        body.y += kneel * KNEEL_DROP - breath * 0.8F;
        body.yRot = twist * 0.5F;
        body.xRot = 0.08F * state.pace;
        chest.yRot = twist * 0.5F;
        chest.xRot = state.bend + kneel * 0.4F + 0.06F * state.pace;
        head.yRot = state.headYaw - twist;
        head.xRot = state.headPitch - state.bend * 0.3F + kneel * 0.3F;
        for (int n = 0; n < PANELS; n++)
        {
            float way = n % 2 == 1 ? -1 : 1, rear = n >= 2 ? 1 : -1;
            panels[n].xRot = rear * (FRONT_OUT + 0.03F * Mth.sin(state.ageInTicks * 0.05F + n * 1.7F) + 0.75F * kneel) + 0.12F * state.pace * (1 + 0.6F * Mth.sin(sway + n * 1.3F));
            panels[n].zRot = -way * (0.05F + 0.12F * kneel);
        }
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            sides[side].zRot = -way * (SIDE_OUT + 0.03F * Mth.sin(state.ageInTicks * 0.045F + side * 2) + 0.7F * kneel);
            sides[side].xRot = 0.14F * state.pace * (1 + 0.5F * Mth.sin(sway + side * 2));
            mantle[side].zRot += way * breath * 0.02F;
            lower[side].zRot -= way * (breath * 0.02F + 0.1F * state.bend);
        }
        train.xRot = 0.24F + 0.3F * state.pace + 0.5F * kneel + breath * 0.03F;
        staff(state, kneel, twist);
        socket.zRot = state.ageInTicks * 0.03F;
        socket.xRot = state.ageInTicks * 0.021F;
    }

    private void staff(HighSeneschalRenderState state, float kneel, float twist)
    {
        // Upright it stands by its side, its foot to the floor; worked it is held out before its chest, and raised over its head
        float upright = Mth.clamp(state.up / 1.4F, 0, 1), raised = Mth.clamp((state.up - 1.6F) / 0.7F, 0, 1), planted = Mth.clamp(state.bend * 1.6F, 0, 1);
        float drop = body.y - (GROUND - WAIST);
        float holdX = Mth.lerp(upright * (1 - raised), -Mth.sin(state.round) * 16, Mth.lerp(Math.max(planted, kneel), -24, -8));
        float holdZ = Mth.lerp(upright, -10 - Math.max(0.1F, Mth.cos(state.round)) * 16, Mth.lerp(Math.max(planted, kneel), -15, -27)) + raised * 6;
        float holdY = Mth.lerp(upright, GROUND - 82 + drop, GROUND - FOOT - 1) - raised * 50;
        staff.x = holdX;
        staff.y = holdY;
        staff.z = holdZ;
        staff.xRot = -state.up;
        staff.yRot = state.round * (1 - upright * (1 - raised) * 0.6F);
        float round = staff.yRot;
        float wayX = -Mth.sin(round) * Mth.cos(state.up), wayY = -Mth.sin(state.up), wayZ = -Mth.cos(round) * Mth.cos(state.up);
        // Its shoulders go with its bow
        float lean = chest.xRot + body.xRot, over = ARMS - WAIST;
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            float acrossX = way * 15 * Mth.cos(twist), acrossZ = -way * 15 * Mth.sin(twist);
            float shoulderX = acrossX, shoulderY = body.y - over * Mth.cos(lean), shoulderZ = acrossZ - over * Mth.sin(lean);
            float along = side == 1 ? Mth.lerp(upright, -10, 16 - 26 * Math.max(planted, kneel)) : 16;
            float toX = holdX + wayX * along, toY = holdY + wayY * along, toZ = holdZ + wayZ * along;
            // Left to itself its other hand is held before it, open
            float free = side == 0 ? upright * (1 - raised) * (1 - Math.max(planted, kneel)) : 0;
            toX = Mth.lerp(free, toX, 17);
            toY = Mth.lerp(free, toY, body.y - 6 + Mth.sin(state.ageInTicks * 0.05F));
            toZ = Mth.lerp(free, toZ, -20);
            bone.bend(shoulderX, shoulderY, shoulderZ, toX, toY, toZ, ARM - 1, way * 0.9F, 0.7F, 0.5F);
            GisantModel.Bone.lay(arms[side], shoulderX, shoulderY, shoulderZ, bone.midX, bone.midY, bone.midZ);
            GisantModel.Bone.lay(forearms[side], bone.midX, bone.midY, bone.midZ, bone.endX, bone.endY, bone.endZ);
            GisantModel.Bone.lay(hands[side], bone.endX, bone.endY, bone.endZ, bone.endX * 2 - bone.midX, bone.endY * 2 - bone.midY, bone.endZ * 2 - bone.midZ);
        }
    }
}
