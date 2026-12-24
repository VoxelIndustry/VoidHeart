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
import net.voxelindustry.voidheart.client.render.state.ForgeMasterRenderState;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.Weapon;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The master of the forge: a broad bent body in an apron, a pale smith's mask with one slit in it, two short stacks smoking on his back, thick arms for what he
 * holds and two more under them burnt down to the bone. The dark limb he is at work on lies on the anvil, hangs on his back while he fights, and is worn in the
 * place of one of those once he has nothing else. A pixel to a sixteenth of a block.
 */
public class ForgeMasterModel extends EntityModel<ForgeMasterRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "forge_master"), "main");
    /** His hammer alone, standing on its head, as it is left behind. */
    public static final ModelLayerLocation HAMMER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "forge_master"), "hammer");

    private static final float GROUND = 24;
    private static final float HIPS = 38, WAIST = 4, LEAN = 0.32F;
    private static final float ARM = 30, BURNT = 23, LEG = 19.5F, ANKLE = 4.6F;
    /** The top of his anvil and how far before him its middle lies. */
    private static final float ANVIL = 32, ANVIL_OUT = 48;
    private static final int   LIMB = 10;
    private static final float LIMB_LONG = 30;
    private static final float KNEEL_DROP = 13, STEP = 2.6F, STEP_LONG = 13;
    private static final float TWIST = 0.4F, TWIST_MOST = 0.75F;

    private final ModelPart   body, chest, head, skirt, tails, hammer, limbHand;
    private final ModelPart[] weapons = new ModelPart[Weapon.values().length];
    private final List<List<ModelPart>> warps = new ArrayList<>();
    private final ModelPart[] arms = new ModelPart[2], forearms = new ModelPart[2], hands = new ModelPart[2];
    private final ModelPart[] burnt = new ModelPart[2], burntFore = new ModelPart[2], burntHands = new ModelPart[2];
    private final ModelPart[] thighs = new ModelPart[2], shins = new ModelPart[2], feet = new ModelPart[2], limb = new ModelPart[LIMB];
    private final GisantModel.Bone bone = new GisantModel.Bone();
    private final float[] point = new float[3], end = new float[3];

    public ForgeMasterModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        chest = body.getChild("chest");
        head = chest.getChild("head");
        skirt = body.getChild("skirt");
        tails = body.getChild("tails");
        hammer = root.getChild("hammer");
        limbHand = root.getChild("limb_hand");
        for (var weapon : Weapon.values())
        {
            var part = root.getChild(name(weapon));
            weapons[weapon.ordinal()] = part;
            var warp = new ArrayList<ModelPart>();
            collect(part, warp);
            warps.add(warp);
        }
        for (int side = 0; side < 2; side++)
        {
            arms[side] = root.getChild("arm" + side);
            forearms[side] = root.getChild("forearm" + side);
            hands[side] = root.getChild("hand" + side);
            burnt[side] = root.getChild("burnt" + side);
            burntFore[side] = root.getChild("burnt_fore" + side);
            burntHands[side] = root.getChild("burnt_hand" + side);
            thighs[side] = root.getChild("thigh" + side);
            shins[side] = root.getChild("shin" + side);
            feet[side] = root.getChild("foot" + side);
        }
        for (int n = 0; n < LIMB; n++)
            limb[n] = root.getChild("limb" + n);
    }

    private static String name(Weapon weapon)
    {
        return weapon.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static void collect(ModelPart part, List<ModelPart> warp)
    {
        if (part.hasChild("warp"))
            warp.add(part.getChild("warp"));
        for (int n = 0; n < 3; n++)
        {
            if (part.hasChild("blade" + n))
                collect(part.getChild("blade" + n), warp);
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(242, 0).addBox(-10, -6, -7, 20, 12, 14), PartPose.offset(0, GROUND - HIPS, 0));
        body.addOrReplaceChild("skirt", CubeListBuilder.create()
                .texOffs(348, 0).addBox(-9, 0, -1, 18, 26, 1), PartPose.offset(0, 1, -7.6F));
        body.addOrReplaceChild("tails", CubeListBuilder.create()
                .texOffs(386, 0).addBox(-10, 0, 0, 20, 24, 1), PartPose.offset(0, 1, 7.6F));
        var chest = body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-13, -30, -9, 26, 30, 18, ModelBoxes.SUNK), PartPose.offset(0, -WAIST, 0));
        chest.addOrReplaceChild("hump", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-12, -7, -6, 24, 14, 12), PartPose.offsetAndRotation(0, -32, 4, -0.25F, 0, 0));
        chest.addOrReplaceChild("apron", CubeListBuilder.create()
                .texOffs(310, 0).addBox(-9, 0, -1, 18, 28, 1), PartPose.offset(0, -23, -9.3F));
        chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(392, 50).addBox(-4, -9, -4, 8, 10, 8), PartPose.offsetAndRotation(0, -29, -5, 0.7F, 0, 0));
        var head = chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(160, 0).addBox(-6, -11, -7, 12, 14, 12), PartPose.offset(0, -35, -13));
        head.addOrReplaceChild("mask", CubeListBuilder.create()
                .texOffs(208, 0).addBox(-7, -13, -9.6F, 14, 18, 3), PartPose.ZERO);
        for (int side = 0; side < 2; side++)
        {
            boolean right = side == 1;
            float x = right ? -1 : 1;
            var stack = chest.addOrReplaceChild("stack" + side, CubeListBuilder.create()
                    .texOffs(428, 0).addBox(-3.5F, -20, -3.5F, 7, 20, 7), PartPose.offsetAndRotation(x * 7, -33, 9, -0.5F, 0, x * 0.14F));
            stack.addOrReplaceChild("cap", CubeListBuilder.create()
                    .texOffs(456, 0).addBox(-4.5F, -22, -4.5F, 9, 4, 9), PartPose.ZERO);
            chest.addOrReplaceChild("pauldron" + side, CubeListBuilder.create()
                    .texOffs(456, 14).addBox(-6, -5, -6, 12, 8, 12), PartPose.offsetAndRotation(x * 15, -28, -1, 0, 0, x * 0.22F));

            root.addOrReplaceChild("arm" + side, CubeListBuilder.create()
                    .texOffs(0, 50).addBox(-5, -2, -5, 10, 30, 10), PartPose.offset(x * 16, GROUND - 67, -9));
            var forearm = root.addOrReplaceChild("forearm" + side, CubeListBuilder.create()
                    .texOffs(40, 50).addBox(-4.5F, -1, -4.5F, 9, 29, 9), PartPose.offset(x * 16, GROUND - 38, -9));
            forearm.addOrReplaceChild("cuff", CubeListBuilder.create()
                    .texOffs(76, 50).addBox(-5.5F, 17, -5.5F, 11, 9, 11), PartPose.ZERO);
            var hand = root.addOrReplaceChild("hand" + side, CubeListBuilder.create()
                    .texOffs(76, 72).addBox(-4, -4, -4.8F, 8, 8, 9), PartPose.offset(x * 16, GROUND - 8, -9));
            for (int n = 0; n < 3; n++)
                hand.addOrReplaceChild("finger" + n, CubeListBuilder.create()
                        .texOffs(112, 72).addBox(-1, 0, -1.5F, 2, 7, 3), PartPose.offsetAndRotation((n - 1) * 2.7F, 3, -3, 0.9F, 0, 0));

            root.addOrReplaceChild("burnt" + side, CubeListBuilder.create()
                    .texOffs(250, 50).addBox(-2, 0, -2, 4, 24, 4), PartPose.offset(x * 12, GROUND - 51, -10));
            root.addOrReplaceChild("burnt_fore" + side, CubeListBuilder.create()
                    .texOffs(268, 50).addBox(-1.5F, 0, -1.5F, 3, 24, 3), PartPose.offset(x * 12.3F, GROUND - 28, -10.3F));
            var bones = root.addOrReplaceChild("burnt_hand" + side, CubeListBuilder.create()
                    .texOffs(282, 50).addBox(-2.5F, 0, -1, 5, 5, 2), PartPose.offset(x * 12, GROUND - 5, -14));
            for (int n = 0; n < 3; n++)
                bones.addOrReplaceChild("claw" + n, CubeListBuilder.create()
                        .texOffs(298, 50).addBox(-0.5F, 0, -0.5F, 1, 8, 1), PartPose.offsetAndRotation((n - 1) * 1.7F, 4.5F, 0, -0.5F, 0, -(n - 1) * 0.2F));

            root.addOrReplaceChild("thigh" + side, CubeListBuilder.create()
                    .texOffs(122, 50).addBox(-5, -1, -5, 10, 22, 10), PartPose.offset(x * 7, GROUND - 36, 0));
            root.addOrReplaceChild("shin" + side, CubeListBuilder.create()
                    .texOffs(162, 50).addBox(-4, -1, -4, 8, 21, 9), PartPose.offset(x * 8.3F, GROUND - 20.3F, -3.2F));
            root.addOrReplaceChild("foot" + side, CubeListBuilder.create()
                    .texOffs(196, 50).addBox(-5, -0.5F, -10, 10, 5, 16), PartPose.offset(x * 9, GROUND - ANKLE, 1));
        }
        for (int n = 0; n < LIMB; n++)
            root.addOrReplaceChild("limb" + n, CubeListBuilder.create()
                    .texOffs(310, 50).addBox(-3.5F, 0, -3.5F, 7, 30, 7), PartPose.offset(40 + n * 9, GROUND - 40, 30));
        var hand = root.addOrReplaceChild("limb_hand", CubeListBuilder.create()
                .texOffs(340, 50).addBox(-5, -1, -4, 10, 9, 8), PartPose.offset(40, GROUND - 9, 30));
        for (int n = 0; n < 4; n++)
            hand.addOrReplaceChild("claw" + n, CubeListBuilder.create()
                    .texOffs(378, 50).addBox(-1, 0, -1.5F, 2, 12, 3), PartPose.offsetAndRotation(n == 3 ? 5 : (n - 1) * 3.4F, n == 3 ? 2 : 7, n == 3 ? 0 : -1, 0.35F, 0, n == 3 ? -0.8F : -(n - 1) * 0.16F));

        hammer(root, PartPose.offset(-20, GROUND - 40, -20));
        needle(root);
        scythe(root);
        pike(root);
        repeater(root);
        return LayerDefinition.create(mesh, 512, 256);
    }

    public static LayerDefinition createHammerLayer()
    {
        var mesh = new MeshDefinition();
        hammer(mesh.getRoot(), PartPose.offsetAndRotation(0, GROUND - 40, 0, Mth.HALF_PI, 0, 0));
        return LayerDefinition.create(mesh, 512, 256);
    }

    // What he holds: each along its own z, its tip forward, held at its middle

    private static void hammer(PartDefinition root, PartPose pose)
    {
        var hammer = root.addOrReplaceChild("hammer", CubeListBuilder.create()
                .texOffs(0, 102).addBox(-1.5F, -1.5F, -40, 3, 3, 60), pose);
        hammer.addOrReplaceChild("block", CubeListBuilder.create()
                .texOffs(428, 50).addBox(-5, -10, -38, 10, 20, 12), PartPose.ZERO);
        for (int n = 0; n < 2; n++)
            hammer.addOrReplaceChild("band" + n, CubeListBuilder.create()
                    .texOffs(428, 84).addBox(-5.5F, n == 0 ? -8 : 5, -38.5F, 11, 3, 13), PartPose.ZERO);
    }

    private static void needle(PartDefinition root)
    {
        var needle = root.addOrReplaceChild("needle", CubeListBuilder.create()
                .texOffs(126, 102).addBox(-1, -2, -68, 2, 4, 60)
                .texOffs(462, 130).addBox(-2.5F, -2.5F, -9, 5, 5, 6, ModelBoxes.PROUD)
                .texOffs(462, 130).addBox(-1.5F, -1.5F, -4, 3, 3, 14), PartPose.offset(-30, GROUND - 40, -20));
        needle.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(126, 102).addBox(-0.5F, -1, -92, 1, 2, 25), PartPose.ZERO);
        // The eye a thread goes through, at the wrong end of it
        needle.addOrReplaceChild("eye", CubeListBuilder.create()
                .texOffs(432, 130).addBox(-1, -5, 9, 2, 2, 12)
                .texOffs(432, 130).addBox(-1, 3, 9, 2, 2, 12)
                .texOffs(432, 130).addBox(-0.9F, -4.9F, 20, 1.8F, 9.8F, 2), PartPose.ZERO);
        needle.addOrReplaceChild("warp", CubeListBuilder.create()
                .texOffs(0, 168).addBox(-0.5F, -3.1F, -66, 1, 1, 60)
                .texOffs(0, 168).addBox(-0.5F, 2.1F, -66, 1, 1, 60), PartPose.ZERO);
    }

    private static void scythe(PartDefinition root)
    {
        var scythe = root.addOrReplaceChild("scythe", CubeListBuilder.create()
                .texOffs(0, 102).addBox(-1.5F, -1.5F, -22, 3, 3, 60)
                .texOffs(0, 102).addBox(-1.5F, -1.5F, -81, 3, 3, 60, ModelBoxes.SUNK)
                .texOffs(0, 102).addBox(-1.5F, -1.5F, -112, 3, 3, 60, ModelBoxes.PROUD)
                .texOffs(462, 130).addBox(-2.5F, -2.5F, -113, 5, 5, 9), PartPose.offset(-40, GROUND - 40, -20));
        var on = scythe;
        for (int n = 0; n < 3; n++)
        {
            float deep = 9 - n * 2.5F;
            on = on.addOrReplaceChild("blade" + n, CubeListBuilder.create()
                    .texOffs(250, 102).addBox(-1, -1 + n * 0.2F, -deep, 28, 2 - n * 0.4F, deep), PartPose.offsetAndRotation(n == 0 ? 1 : 26, 0, n == 0 ? -106 : 0, 0, n == 0 ? 0.72F : -0.36F, 0));
            on.addOrReplaceChild("warp", CubeListBuilder.create()
                    .texOffs(126, 168).addBox(-0.5F, -0.5F, 0.1F, 27, 1, 1), PartPose.ZERO);
        }
    }

    private static void pike(PartDefinition root)
    {
        var pike = root.addOrReplaceChild("pike", CubeListBuilder.create()
                .texOffs(0, 102).addBox(-1.5F, -1.5F, -16, 3, 3, 60)
                .texOffs(0, 102).addBox(-1.5F, -1.5F, -75, 3, 3, 60, ModelBoxes.SUNK)
                .texOffs(462, 130).addBox(-2.5F, -2.5F, -78, 5, 5, 6), PartPose.offset(-50, GROUND - 40, -20));
        pike.addOrReplaceChild("leaf", CubeListBuilder.create()
                .texOffs(250, 114).addBox(-4.5F, -1, -100, 9, 2, 24)
                .texOffs(250, 114).addBox(-2.5F, -0.8F, -110, 5, 1.6F, 11), PartPose.ZERO);
        // The hole it opens is in it already
        pike.addOrReplaceChild("hole", CubeListBuilder.create()
                .texOffs(126, 172).addBox(-2, -2, -2, 4, 4, 4), PartPose.offsetAndRotation(0, 0, -88, 0, Mth.PI / 4, 0));
        pike.addOrReplaceChild("warp", CubeListBuilder.create()
                .texOffs(0, 168).addBox(-5.6F, -0.5F, -99, 1, 1, 60)
                .texOffs(0, 168).addBox(4.6F, -0.5F, -99, 1, 1, 60), PartPose.ZERO);
    }

    private static void repeater(PartDefinition root)
    {
        var repeater = root.addOrReplaceChild("repeater", CubeListBuilder.create()
                .texOffs(330, 102).addBox(-3, -4, -30, 6, 8, 44)
                .texOffs(432, 102).addBox(-4, -13, -14, 8, 10, 16), PartPose.offset(-60, GROUND - 40, -20));
        for (int n = 0; n < 2; n++)
        {
            float x = n == 0 ? 1 : -1;
            var limb = repeater.addOrReplaceChild("blade" + n, CubeListBuilder.create()
                    .texOffs(250, 148).addBox(n == 0 ? 0 : -30, -2.5F, -2, 30, 5, 4), PartPose.offsetAndRotation(x * 2, -0.3F, -26, 0, x * -0.38F, 0));
            limb.addOrReplaceChild("warp", CubeListBuilder.create()
                    .texOffs(126, 168).addBox(n == 0 ? 1.5F : -29.5F, -0.5F, -3.1F, 28, 1, 1), PartPose.ZERO);
        }
        repeater.addOrReplaceChild("warp", CubeListBuilder.create()
                .texOffs(126, 172).addBox(-2, -15.5F, -8, 4, 4, 4), PartPose.ZERO);
    }

    /** A place on his chest as it leans and turns, from the model's root. */
    private float[] onChest(float x, float y, float z, float[] at)
    {
        float cos = Mth.cos(chest.xRot), sin = Mth.sin(chest.xRot);
        float leanY = y * cos - z * sin, leanZ = y * sin + z * cos;
        float turn = chest.yRot, turnX = x * Mth.cos(turn) + leanZ * Mth.sin(turn), turnZ = -x * Mth.sin(turn) + leanZ * Mth.cos(turn);
        at[0] = turnX + body.x;
        at[1] = leanY + body.y - WAIST;
        at[2] = turnZ + body.z;
        return at;
    }

    @Override
    public void setupAnim(ForgeMasterRenderState state)
    {
        super.setupAnim(state);
        float kneel = Mth.smoothstep(state.kneel), breath = Mth.sin(state.ageInTicks * 0.07F);
        float step = state.stride / STEP * Mth.PI;
        float level = Mth.clamp(1.2F - Mth.abs(state.up), 0, 1);
        float twist = Mth.clamp(Mth.lerp(level, state.side * 0.3F, state.side * TWIST), -TWIST_MOST, TWIST_MOST);
        body.y += kneel * KNEEL_DROP + Mth.abs(Mth.sin(step)) * 1.8F * state.pace + state.tuck * 2;
        chest.yRot = -twist;
        chest.xRot = LEAN + breath * 0.015F + kneel * 0.35F + state.lean + 0.1F * state.pace;
        head.xRot = -chest.xRot * 0.8F + state.headPitch + kneel * 0.4F;
        head.yRot = state.headYaw + twist;
        skirt.xRot = -0.1F - 0.55F * kneel - 0.5F * state.tuck - 0.25F * state.pace * Mth.abs(Mth.sin(step));
        tails.xRot = 0.12F + 0.25F * state.pace + 0.4F * state.tuck + breath * 0.02F;

        legs(state, kneel, step);
        // His weapons: one in his hand, or on the anvil
        for (var weapon : Weapon.values())
        {
            var part = weapons[weapon.ordinal()];
            part.visible = weapon == state.held || weapon == state.lain;
            for (var warp : warps.get(weapon.ordinal()))
                warp.visible = state.warp;
            if (weapon == state.lain)
                lie(part, weapon);
        }
        float holdX = -Mth.sin(state.side) * state.reach * 16, holdY = GROUND - state.height * 16, holdZ = -Mth.cos(state.side) * state.reach * 16;
        var used = state.held == null ? hammer : weapons[state.held.ordinal()];
        used.x = holdX;
        used.y = holdY;
        used.z = holdZ;
        used.xRot = -state.up;
        used.yRot = -state.round;
        if (state.held != null)
        {
            // Hung head down at his hip
            hammer.x = 17;
            hammer.y = body.y - 6;
            hammer.z = 6;
            hammer.xRot = 1.45F + 0.1F * Mth.sin(step) * state.pace;
            hammer.yRot = 0;
        }
        arms(state, holdX, holdY, holdZ);
        burnt(state, breath, kneel);
        limb(state);
    }

    private static void lie(ModelPart part, Weapon weapon)
    {
        // Across the anvil on its flat, its middle over the anvil's
        float middle = switch (weapon)
        {
            case NEEDLE -> 40;
            case SCYTHE -> 60;
            case PIKE -> 40;
            case REPEATER -> 8;
        };
        part.x = middle;
        part.y = GROUND - ANVIL - (weapon == Weapon.REPEATER ? 4.2F : weapon == Weapon.NEEDLE ? 5.1F : 2.7F);
        part.z = -ANVIL_OUT;
        part.xRot = 0;
        part.yRot = Mth.HALF_PI;
    }

    private void legs(ForgeMasterRenderState state, float kneel, float step)
    {
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1, turn = step + (side == 0 ? 0 : Mth.PI);
            float footX = way * 10, footZ = 2 + way * 3 + Mth.cos(turn) * STEP_LONG * state.pace, lift = Math.max(0, -Mth.sin(turn)) * 7 * state.pace;
            // Down on one knee, its foot behind it; drawn up under him as he leaps
            footZ += kneel * (side == 0 ? 15 : -7) + state.tuck * 5;
            lift += state.tuck * 9;
            float hipX = way * 6.5F, hipY = body.y + 3, ankle = GROUND - ANKLE - lift;
            bone.bend(hipX, hipY, 0, footX, ankle, footZ, LEG, way * 0.35F, 0, -1);
            GisantModel.Bone.lay(thighs[side], hipX, hipY, 0, bone.midX, bone.midY, bone.midZ);
            GisantModel.Bone.lay(shins[side], bone.midX, bone.midY, bone.midZ, bone.endX, bone.endY, bone.endZ);
            feet[side].x = bone.endX;
            feet[side].y = bone.endY;
            feet[side].z = bone.endZ;
            feet[side].xRot = Math.min(0.9F, lift * 0.07F) + (side == 0 ? kneel * 0.7F : 0);
            feet[side].yRot = -way * 0.18F;
        }
    }

    private void arms(ForgeMasterRenderState state, float holdX, float holdY, float holdZ)
    {
        float wayX = Mth.sin(-state.round) * Mth.cos(state.up), wayY = -Mth.sin(state.up), wayZ = -Mth.cos(state.round) * Mth.cos(state.up);
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            onChest(way * 16, -27, -1, point);
            float toX = holdX, toY = holdY, toZ = holdZ;
            if (side == 0)
            {
                float along = state.held == null ? 9 : state.held == Weapon.REPEATER ? 17 : 22;
                if (state.both)
                {
                    toX += wayX * along;
                    toY += wayY * along;
                    toZ += wayZ * along;
                }
                else if (state.steadies)
                {
                    toX = 17;
                    toY = GROUND - ANVIL - 6;
                    toZ = -ANVIL_OUT + 4;
                }
                else
                {
                    // Open and held off his side
                    toX = 27;
                    toY = body.y + 1 + Mth.sin(state.ageInTicks * 0.07F);
                    toZ = -15 - 6 * state.pace * Mth.sin(state.stride / STEP * Mth.PI);
                }
            }
            bone.bend(point[0], point[1], point[2], toX, toY, toZ, ARM - 2, way * 1.2F, 0.6F, 0.5F);
            GisantModel.Bone.lay(arms[side], point[0], point[1], point[2], bone.midX, bone.midY, bone.midZ);
            GisantModel.Bone.lay(forearms[side], bone.midX, bone.midY, bone.midZ, bone.endX, bone.endY, bone.endZ);
            GisantModel.Bone.lay(hands[side], bone.endX, bone.endY, bone.endZ, bone.endX * 2 - bone.midX, bone.endY * 2 - bone.midY, bone.endZ * 2 - bone.midZ);
        }
    }

    private void burnt(ForgeMasterRenderState state, float breath, float kneel)
    {
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            boolean gone = side == 0 && state.worn;
            burnt[side].visible = burntFore[side].visible = burntHands[side].visible = !gone;
            onChest(way * 12, -11, -7, point);
            // Folded before him, and at the work when there is any
            float busy = state.working || state.lain != null ? 1 : 0;
            float toX = Mth.lerp(busy, way * 5, way * 13 + 2 * Mth.sin(state.ageInTicks * 0.23F + side * 2)), toY = Mth.lerp(busy, point[1] + 6 + breath, GROUND - ANVIL - 8), toZ = Mth.lerp(busy, point[2] - 15, -ANVIL_OUT + 6);
            bone.bend(point[0], point[1], point[2], toX, toY + kneel * 4, toZ, BURNT, way * 1.1F, 0.8F, 0.3F);
            GisantModel.Bone.lay(burnt[side], point[0], point[1], point[2], bone.midX, bone.midY, bone.midZ);
            GisantModel.Bone.lay(burntFore[side], bone.midX, bone.midY, bone.midZ, bone.endX, bone.endY, bone.endZ);
            GisantModel.Bone.lay(burntHands[side], bone.endX, bone.endY, bone.endZ, bone.endX * 2 - bone.midX, bone.endY * 2 - bone.midY, bone.endZ * 2 - bone.midZ);
        }
    }

    private void limb(ForgeMasterRenderState state)
    {
        for (var piece : limb)
            piece.visible = false;
        if (state.working)
        {
            point[0] = 24;
            end[0] = 24 - LIMB_LONG;
            point[1] = end[1] = GROUND - ANVIL - 3.6F;
            point[2] = end[2] = -ANVIL_OUT;
            along(LIMB_LONG);
        }
        else if (!state.worn)
        {
            // Slung across his back
            onChest(11, -36, 15.5F, point);
            onChest(-8, -13, 14.5F, end);
            along(LIMB_LONG);
        }
        else
        {
            onChest(12, -11, -7, point);
            float shoulderX = point[0], shoulderY = point[1], shoulderZ = point[2];
            if (state.grasp > 0.01F)
            {
                float out = Mth.lerp(state.grasp, 30, (float) ForgeBalance.GRASP_LONG * 16 - 14);
                end[0] = Mth.lerp(state.grasp, 14, 0);
                end[1] = Mth.lerp(state.grasp, shoulderY + 10, GROUND - 13);
                end[2] = -out;
                along(Mth.sqrt(Mth.square(end[0] - shoulderX) + Mth.square(end[1] - shoulderY) + Mth.square(end[2] - shoulderZ)));
                return;
            }
            bone.bend(shoulderX, shoulderY, shoulderZ, 21, body.y + 6, -24, LIMB_LONG - 3, 1.3F, 0.6F, 0.6F);
            limb[0].visible = limb[1].visible = true;
            GisantModel.Bone.lay(limb[0], shoulderX, shoulderY, shoulderZ, bone.midX, bone.midY, bone.midZ);
            GisantModel.Bone.lay(limb[1], bone.midX, bone.midY, bone.midZ, bone.endX, bone.endY, bone.endZ);
            limb[1].xScale = limb[1].zScale = 0.9F;
            GisantModel.Bone.lay(limbHand, bone.endX, bone.endY, bone.endZ, bone.endX * 2 - bone.midX, bone.endY * 2 - bone.midY, bone.endZ * 2 - bone.midZ);
        }
    }

    /** Lays as many pieces of the limb as it takes in a line from one place toward another, its hand past the last. */
    private void along(float length)
    {
        float far = Math.max(1e-3F, Mth.sqrt(Mth.square(end[0] - point[0]) + Mth.square(end[1] - point[1]) + Mth.square(end[2] - point[2])));
        float wayX = (end[0] - point[0]) / far, wayY = (end[1] - point[1]) / far, wayZ = (end[2] - point[2]) / far;
        int count = Mth.clamp(Mth.ceil((length - 0.5F) / LIMB_LONG), 1, LIMB);
        for (int n = 0; n < count; n++)
        {
            float at = n == count - 1 ? Math.max(0, length - LIMB_LONG) : n * LIMB_LONG;
            float x = point[0] + wayX * at, y = point[1] + wayY * at, z = point[2] + wayZ * at;
            limb[n].visible = true;
            limb[n].xScale = limb[n].zScale = n % 2 == 0 ? 1 : 0.9F;
            GisantModel.Bone.lay(limb[n], x, y, z, x + wayX, y + wayY, z + wayZ);
        }
        float x = point[0] + wayX * length, y = point[1] + wayY * length, z = point[2] + wayZ * length;
        GisantModel.Bone.lay(limbHand, x, y, z, x + wayX, y + wayY, z + wayZ);
    }
}
