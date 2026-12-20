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
import net.voxelindustry.voidheart.client.render.state.TakenRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A man-height figure under a deep pale hood whose face is all shadow, a mantle over its shoulders and a tattered tabard hanging front and back over the gear
 * of the world it was taken from, which is painted on its limbs and body. It carries one of four weapons in its right fist, each a model of its own: standing at its post the weapon
 * stands upright beside it, otherwise it is levelled forward.
 * <p>
 * Each weapon is built along its own -y, from the fist outward, so that it stands up from a hanging arm and turns a quarter forward to be levelled. The
 * texture layout is shared with {@code .claude/tools/taken_texture.lua}, which paints every origin on it.
 */
public class TakenModel extends EntityModel<TakenRenderState>
{
    /** One layer for each weapon, as the four would cross each other in one model. */
    public static final ModelLayerLocation[] LAYERS = new ModelLayerLocation[TakenOrigin.Weapon.values().length];

    static
    {
        for (var weapon : TakenOrigin.Weapon.values())
            LAYERS[weapon.ordinal()] = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "taken"), weaponName(weapon));
    }

    private static final float WALK_RATE        = 0.7F;
    private static final float WALK_REACH       = 0.6F;
    private static final float HOLD_FORWARD     = -0.35F;
    private static final float RAISE_ARM        = -2.6F;
    private static final float CHOP_END         = -0.6F;
    private static final float COUCHED          = -Mth.HALF_PI + 0.15F;
    private static final float THRUST           = 4;
    private static final float SUPPORT_YAW      = 0.5F;
    private static final float LEVELLED         = Mth.HALF_PI;
    private static final float TABARD_FOLLOW    = 0.6F;
    private static final float TABARD_SWAY      = 0.05F;
    private static final float ATTENTION_ARM_IN = 0.04F;
    /** Presenting arms: the weapon brought up upright before the hood, the other hand on it. */
    private static final float PRESENT_ARM      = -1.0F;
    private static final float PRESENT_IN       = -0.35F;
    private static final float PRESENT_SUPPORT  = -0.9F;
    private static final float PRESENT_SUPPORT_IN = 0.5F;
    /** A stamp's foot raised before it comes down. */
    private static final float STAMP_RAISE      = -0.6F;
    /** Carrying: both arms out before it under the burden, a little in toward it. */
    private static final float CARRY_ARM        = -1.15F;
    private static final float CARRY_IN         = 0.25F;

    // The fist, in the arm's frame, and the weapon held a little in front of it
    private static final float FIST_Y = 9.5F;
    private static final float FIST_Z = -2.1F;

    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart tabardFront;
    private final ModelPart tabardBack;
    private final ModelPart held;
    private final ModelPart crate;
    private final ModelPart sack;
    private final TakenOrigin.Weapon weapon;

    public TakenModel(ModelPart root, TakenOrigin.Weapon weapon)
    {
        super(root);
        head = root.getChild("head");
        var body = root.getChild("body");
        tabardFront = body.getChild("tabard_front");
        tabardBack = body.getChild("tabard_back");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        this.weapon = weapon;
        held = rightArm.getChild("weapon");
        crate = root.getChild("crate");
        sack = root.getChild("sack");
    }

    private static boolean isPolearm(TakenOrigin.Weapon weapon)
    {
        return weapon == TakenOrigin.Weapon.PITCHFORK || weapon == TakenOrigin.Weapon.GLAIVE;
    }

    private static String weaponName(TakenOrigin.Weapon weapon)
    {
        return weapon.name().toLowerCase(java.util.Locale.ROOT);
    }

    public static LayerDefinition createLayer(TakenOrigin.Weapon weapon)
    {
        var mesh = new MeshDefinition();
        var figure = figure(mesh.getRoot());
        figure.rightArm().addOrReplaceChild("weapon", switch (weapon)
        {
            case AXE -> axe();
            case PITCHFORK -> pitchfork();
            case BLADE -> blade();
            case GLAIVE -> glaive();
        }, PartPose.offset(0, FIST_Y, FIST_Z));
        // What a carrier holds out before it between its hands: a crate, or a sack bound at its neck
        mesh.getRoot().addOrReplaceChild("crate", CubeListBuilder.create().texOffs(64, 42).addBox(-4, 3, -11, 8, 7, 6, new CubeDeformation(-0.1F)),
                PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("sack", CubeListBuilder.create()
                .texOffs(96, 42).addBox(-3.5F, 2.5F, -11, 7, 8, 6)
                .texOffs(96, 56).addBox(-1.5F, 0.5F + ModelBoxes.GAP, -9.5F, 3, 2, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The parts of the figure others of the army hang their own things on. */
    record Figure(PartDefinition head, PartDefinition body, PartDefinition rightArm)
    {
    }

    /**
     * The hooded figure every one of the army is built on, its texture laid out as {@code .claude/tools/taken_texture.lua} paints it: hood, body with its
     * mantle and tabard, arms and legs.
     */
    static Figure figure(PartDefinition root)
    {
        // The hood: a deep cowl standing a hair clear of the mantle under it, a point on its crown and a tail drooping behind
        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5F, -9.2F, -4.5F, 9, 9, 9)
                .texOffs(36, 0).addBox(-1.5F, -8, 4, 3, 5, 2)
                .texOffs(46, 0).addBox(-1, -10.5F, -0.5F, 2, 2, 3), PartPose.ZERO);

        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-4, 0, -2, 8, 12, 4)
                .texOffs(24, 18).addBox(-5, -0.5F, -3, 10, 4, 6), PartPose.ZERO);
        // One flat plate each side, the front showing its north face and the back its south face of the same unwrap
        body.addOrReplaceChild("tabard_front", CubeListBuilder.create().texOffs(0, 34).addBox(-3, 0, 0, 6, 17, 0, ModelBoxes.FRONT),
                PartPose.offset(0, 1, -2.3F));
        body.addOrReplaceChild("tabard_back", CubeListBuilder.create().texOffs(0, 34).addBox(-3, 0, 0, 6, 17, 0, ModelBoxes.BACK),
                PartPose.offset(0, 1, 2.3F));

        var rightArm = addArm(root, "right_arm", -5.45F, false);
        addArm(root, "left_arm", 5.45F, true);
        addLeg(root, "right_leg", -2, false);
        addLeg(root, "left_leg", 2, true);
        return new Figure(head, body, rightArm);
    }

    private static PartDefinition addArm(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(24, 28).addBox(-1.5F, -1.8F, -1.5F, 3, 12, 3);
        return root.addOrReplaceChild(name, builder, PartPose.offset(x, 2, 0));
    }

    private static void addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        // Narrowed a little so the two legs and the body over them never share a face, and sunk a little into both the body and the ground
        builder.texOffs(36, 28).addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(-0.1F, 0.15F, -0.1F));
        root.addOrReplaceChild(name, builder, PartPose.offset(x, 12, 0));
    }

    /** A woodsman's axe, its bit hanging under the haft's end once levelled. */
    private static CubeListBuilder axe()
    {
        return CubeListBuilder.create()
                .texOffs(64, 0).addBox(-0.5F, -10, -0.5F, 1, 14, 1)
                .texOffs(68, 0).addBox(-0.5F, -10.2F, -4.45F, 1, 3, 4, ModelBoxes.proud(1, 0, 0));
    }

    /** A long haft, a crossbar and three tines. */
    private static CubeListBuilder pitchfork()
    {
        var builder = CubeListBuilder.create()
                .texOffs(78, 0).addBox(-0.5F, -14, -0.5F, 1, 20, 1)
                .texOffs(82, 0).addBox(-2.5F, -15, -0.5F, 5, 1, 1, ModelBoxes.proud(1, 1, 1));
        for (int tine = -2; tine <= 2; tine += 2)
            builder.texOffs(82, 2).addBox(tine - 0.5F, -19, -0.5F, 1, 4, 1);
        return builder;
    }

    /** A straight sword: grip, guard, blade and a point. */
    private static CubeListBuilder blade()
    {
        return CubeListBuilder.create()
                .texOffs(68, 7).addBox(-0.5F, -1, -0.5F, 1, 3, 1)
                .texOffs(82, 7).addBox(-2.5F, -2, -0.5F, 5, 1, 1, ModelBoxes.proud(0, 1, 1))
                .texOffs(94, 0).addBox(-0.5F, -14, -1, 1, 12, 2)
                .texOffs(72, 7).addBox(-0.5F, -15, -0.5F, 1, 1, 1, ModelBoxes.proud(1, 1, 0));
    }

    /** A long blade on a haft, with a spike behind its edge. */
    private static CubeListBuilder glaive()
    {
        return CubeListBuilder.create()
                .texOffs(100, 0).addBox(-0.5F, -12, -0.5F, 1, 18, 1)
                .texOffs(104, 0).addBox(-0.5F, -19, -1.5F, 1, 7, 3, ModelBoxes.proud(1, 1, 1))
                .texOffs(112, 0).addBox(-0.5F, -16, 1.5F, 1, 1, 2, ModelBoxes.proud(2, 0, 0));
    }

    @Override
    public void setupAnim(TakenRenderState state)
    {
        super.setupAnim(state);

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;

        float speed = state.walkAnimationSpeed;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * WALK_REACH * speed;
        rightLeg.xRot = stride;
        leftLeg.xRot = -stride;

        boolean carrying = state.burden != Taken.EMPTY_HANDED && !state.aggressive;
        crate.visible = carrying && state.burden == Taken.CRATE;
        sack.visible = carrying && state.burden == Taken.SACK;
        held.visible = !carrying;
        if (carrying)
        {
            rightArm.xRot = CARRY_ARM;
            leftArm.xRot = CARRY_ARM;
            rightArm.yRot = -CARRY_IN;
            leftArm.yRot = CARRY_IN;
            rightArm.zRot = 0;
            leftArm.zRot = 0;
        }
        else if (state.bearing == ArmyMob.PRESENTING && !state.aggressive)
        {
            // The weapon brought up upright before the hood, the other hand on its haft
            rightArm.xRot = PRESENT_ARM;
            rightArm.yRot = PRESENT_IN;
            leftArm.xRot = PRESENT_SUPPORT;
            leftArm.yRot = PRESENT_SUPPORT_IN;
            rightArm.zRot = 0;
            leftArm.zRot = 0;
            held.xRot = -PRESENT_ARM;
        }
        else if (state.atAttention)
        {
            // Arms at its sides, the weapon standing up from its fist
            rightArm.xRot = 0;
            leftArm.xRot = 0;
            rightArm.zRot = ATTENTION_ARM_IN;
            leftArm.zRot = -ATTENTION_ARM_IN;
            held.xRot = 0;
        }
        else if (state.aggressive && isPolearm(weapon))
        {
            // Couched along the arm held out level, the other hand on the haft, and thrust
            float thrust = Mth.sin(state.attack * Mth.PI);
            rightArm.xRot = COUCHED;
            rightArm.z -= thrust * THRUST;
            leftArm.xRot = COUCHED;
            leftArm.yRot = SUPPORT_YAW;
            rightArm.zRot = 0;
            leftArm.zRot = 0;
            held.xRot = Mth.PI;
        }
        else if (state.aggressive)
        {
            // Raised back over the shoulder and brought down through the swing
            float chop = Mth.sin(state.attack * Mth.PI);
            rightArm.xRot = RAISE_ARM + (CHOP_END - RAISE_ARM) * chop;
            leftArm.xRot = stride * 0.8F;
            rightArm.zRot = 0.06F;
            leftArm.zRot = -0.06F;
            held.xRot = LEVELLED;
        }
        else
        {
            rightArm.xRot = HOLD_FORWARD - stride * 0.5F;
            leftArm.xRot = stride * 0.8F;
            rightArm.zRot = 0.06F;
            leftArm.zRot = -0.06F;
            held.xRot = LEVELLED;
        }

        if (state.bearing == ArmyMob.STAMPING && !state.aggressive)
            rightLeg.xRot = STAMP_RAISE;

        tabardFront.xRot = -Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F) * TABARD_SWAY;
        tabardBack.xRot = Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F + 1.3F) * TABARD_SWAY;
    }
}
