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
import net.voxelindustry.voidheart.client.render.state.FallenSoldierRenderState;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keep's soldier: a Fallen's bare skull and thin limbs inside the worn plate of the lost world, a tabard hanging front and back, the helm's slit lit
 * amber. Each rank is a layer of its own, its plate and arms built on the same figure:
 * <ul>
 *     <li>the hallebardier in a padded coat and a sallet open below the eyes, a halberd standing beside it at its post and levelled once it fights;</li>
 *     <li>the guard in half plate and a snouted bascinet, a tower shield on its arm and a short blade;</li>
 *     <li>the knight in full plate under a crested great helm, a long sword and a heater shield.</li>
 * </ul>
 * Each weapon is built along its own -y from the fist, so it stands up from a hanging arm and turns a quarter forward to be levelled. The texture layout is
 * shared with {@code .claude/tools/keep_troops.lua}, which paints every rank on it.
 */
public class FallenSoldierModel extends EntityModel<FallenSoldierRenderState>
{
    public enum Rank
    {
        GUARD,
        HALLEBARDIER,
        KNIGHT;

        public final ModelLayerLocation layer = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "fallen_" + name().toLowerCase(Locale.ROOT)), "main");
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
    private static final float SHOULDERED       = 0.25F;
    private static final float SHIELD_RAISED    = -0.55F;
    private static final float SHIELD_HELD      = -0.15F;
    private static final float WOUND_BACK       = -2.9F;
    private static final float LANCE_ARM        = -1.35F;
    private static final float TABARD_FOLLOW    = 0.6F;
    private static final float TABARD_SWAY      = 0.05F;
    private static final float ATTENTION_ARM_IN = 0.04F;
    /** A long sword at rest points down and ahead, its point clear of the ground. */
    private static final float SWORD_LOWERED    = Mth.PI - 0.75F;
    /** Seated on a wyvern: its legs forward and apart as vanilla's riders sit, and how far a lance blow drives the arm on. */
    private static final float SEAT_LEG         = -1.41F;
    private static final float SEAT_SPLAY       = 0.31F;
    private static final float LANCE_DRIVE      = 3;

    // The fist, in the arm's frame, and the weapon held a little in front of it
    private static final float FIST_Y = 9.5F;
    private static final float FIST_Z = -2.1F;
    private static final float ARM_X  = 5.45F;

    private final Rank      rank;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart tabardFront;
    private final ModelPart tabardBack;
    private final ModelPart held;
    private final ModelPart lance;

    public FallenSoldierModel(ModelPart root, Rank rank)
    {
        super(root);
        this.rank = rank;
        head = root.getChild("head");
        var body = root.getChild("body");
        tabardFront = body.getChild("tabard_front");
        tabardBack = body.getChild("tabard_back");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        held = rightArm.getChild("weapon");
        lance = rank == Rank.KNIGHT ? rightArm.getChild("lance") : null;
    }

    public static LayerDefinition createLayer(Rank rank)
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        var head = CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8);
        switch (rank)
        {
            // Open below the eyes, the skull's jaw showing, its tail over the nape
            case HALLEBARDIER -> head.texOffs(32, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 5, 9)
                    .texOffs(68, 0).addBox(-3.5F, -3.65F, 3, 7, 1, 3);
            // Down to the jaw, a snout of a visor before its slit
            case GUARD -> head.texOffs(32, 0).addBox(-4.5F, -8.7F, -4.5F, 9, 8, 9)
                    .texOffs(68, 0).addBox(-2.5F, -5.5F, -6.4F, 5, 4, 2);
            // A pot closed all round, a crest along its crown
            case KNIGHT -> head.texOffs(32, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 9, 9)
                    .texOffs(68, 0).addBox(-0.5F, -11.55F, -3.5F, 1, 3, 7);
        }
        root.addOrReplaceChild("head", head, PartPose.ZERO);

        var body = CubeListBuilder.create().texOffs(0, 16).addBox(-4, 0, -2, 8, 12, 4);
        switch (rank)
        {
            case HALLEBARDIER -> body.texOffs(24, 16).addBox(-4.5F, -0.4F, -2.5F, 9, 13, 5);
            case GUARD -> body.texOffs(24, 16).addBox(-4.5F, -0.4F, -2.5F, 9, 9, 5);
            case KNIGHT -> body.texOffs(24, 16).addBox(-4.5F, -0.4F, -2.5F, 9, 10, 5);
        }
        var bodyPart = root.addOrReplaceChild("body", body, PartPose.ZERO);
        // One flat plate each side, the front showing its north face and the back its south face of the same unwrap
        bodyPart.addOrReplaceChild("tabard_front", CubeListBuilder.create().texOffs(52, 16).addBox(-3, 0, 0, 6, 15, 0, ModelBoxes.FRONT),
                PartPose.offset(0, 1, -2.6F));
        bodyPart.addOrReplaceChild("tabard_back", CubeListBuilder.create().texOffs(52, 16).addBox(-3, 0, 0, 6, 15, 0, ModelBoxes.BACK),
                PartPose.offset(0, 1, 2.6F));

        var rightArm = addArm(root, "right_arm", -ARM_X, false, rank);
        var leftArm = addArm(root, "left_arm", ARM_X, true, rank);
        rightArm.addOrReplaceChild("weapon", switch (rank)
        {
            case HALLEBARDIER -> halberd();
            case GUARD -> shortBlade();
            case KNIGHT -> longSword();
        }, PartPose.offset(0, FIST_Y, FIST_Z));
        // Carried only on a wyvern, in the sword's place
        if (rank == Rank.KNIGHT)
            rightArm.addOrReplaceChild("lance", lance(), PartPose.offset(0, FIST_Y, FIST_Z - ModelBoxes.GAP));
        switch (rank)
        {
            // Hung before the body from shoulder to knee
            case GUARD -> leftArm.addOrReplaceChild("shield", CubeListBuilder.create()
                    .texOffs(36, 36).addBox(-5, -7, -1, 10, 17, 1)
                    .texOffs(58, 36).addBox(-1.5F, -1, -1.95F, 3, 3, 1), PartPose.offset(-3.5F, 4, -3.15F));
            case KNIGHT -> leftArm.addOrReplaceChild("shield", CubeListBuilder.create()
                    .texOffs(36, 36).addBox(-3.5F, -4, -1, 7, 10, 1), PartPose.offset(0, 5, -2.5F));
            case HALLEBARDIER ->
            {
            }
        }

        addLeg(root, "right_leg", -2, false, rank);
        addLeg(root, "left_leg", 2, true, rank);
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static PartDefinition addArm(PartDefinition root, String name, float x, boolean mirror, Rank rank)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(64, 16).addBox(-1.5F, -2, -1.5F, 3, 12, 3);
        if (rank == Rank.HALLEBARDIER)
            builder.texOffs(76, 16).addBox(-2, -2.6F, -2, 4, 7, 4);
        else
            builder.texOffs(76, 16).addBox(-2.5F, -3, -2.75F, 5, 4, 5);
        if (rank == Rank.KNIGHT)
            builder.texOffs(96, 16).addBox(-2, 4, -2.2F, 4, 5, 4);
        return root.addOrReplaceChild(name, builder, PartPose.offset(x, 2, 0));
    }

    private static void addLeg(PartDefinition root, String name, float x, boolean mirror, Rank rank)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        // Narrowed a little so the two legs and the body over them never share a face, and sunk a little into both the body and the ground
        builder.texOffs(0, 32).addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(-0.1F, 0.15F, -0.1F));
        if (rank == Rank.KNIGHT)
            builder.texOffs(16, 32).addBox(-1.95F + (mirror ? 0 : -0.1F), 5, -2.5F, 4, 7, 5);
        root.addOrReplaceChild(name, builder, PartPose.offset(x, 12, 0));
    }

    /** A long haft, an axe's bit before it, a hook behind and a spike on top. */
    private static CubeListBuilder halberd()
    {
        return CubeListBuilder.create()
                .texOffs(124, 0).addBox(-0.5F, -24, -0.5F, 1, 30, 1)
                .texOffs(88, 0).addBox(-0.5F, -22, -4.45F, 1, 5, 4, ModelBoxes.proud(1, 0, 0))
                .texOffs(98, 0).addBox(-0.5F, -21, 0.45F, 1, 2, 2, ModelBoxes.proud(1, 0, 0))
                .texOffs(104, 0).addBox(-0.5F, -26.9F, -0.5F, 1, 3, 1, ModelBoxes.proud(1, 0, 1));
    }

    /** A short straight blade: grip, guard, blade and point. */
    private static CubeListBuilder shortBlade()
    {
        return CubeListBuilder.create()
                .texOffs(88, 0).addBox(-0.5F, -1, -0.5F, 1, 3, 1)
                .texOffs(92, 0).addBox(-2.5F, -2, -0.5F, 5, 1, 1, ModelBoxes.proud(0, 1, 1))
                .texOffs(104, 0).addBox(-0.5F, -10, -1, 1, 8, 2)
                .texOffs(110, 0).addBox(-0.5F, -11, -0.5F, 1, 1, 1, ModelBoxes.proud(1, 1, 0));
    }

    /** A knight's long sword, its guard wide. */
    private static CubeListBuilder longSword()
    {
        return CubeListBuilder.create()
                .texOffs(88, 0).addBox(-0.5F, -1, -0.5F, 1, 4, 1)
                .texOffs(92, 0).addBox(-3.5F, -2, -0.5F, 7, 1, 1, ModelBoxes.proud(0, 1, 1))
                .texOffs(108, 0).addBox(-0.5F, -16, -1, 1, 14, 2)
                .texOffs(114, 0).addBox(-0.5F, -17, -0.5F, 1, 1, 1, ModelBoxes.proud(1, 1, 0));
    }

    /** A knight's lance: a long shaft, a vamplate round the fist and a steel head. A hair thicker than the sword's grip it shares the fist with. */
    private static CubeListBuilder lance()
    {
        return CubeListBuilder.create()
                .texOffs(124, 0).addBox(-0.5F, -24, -0.5F, 1, 30, 1, ModelBoxes.proud(2, 0, 2))
                .texOffs(92, 4).addBox(-2, -0.6F, -2, 4, 2, 4)
                .texOffs(118, 0).addBox(-0.5F, -27.2F, -0.5F, 1, 3, 1, ModelBoxes.proud(3, 0, 3));
    }

    @Override
    public void setupAnim(FallenSoldierRenderState state)
    {
        super.setupAnim(state);

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;

        float speed = state.walkAnimationSpeed;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * WALK_REACH * speed;
        rightLeg.xRot = stride;
        leftLeg.xRot = -stride;
        rightArm.zRot = 0.06F;
        leftArm.zRot = -0.06F;

        switch (rank)
        {
            case HALLEBARDIER -> halberdArms(state, stride);
            case GUARD, KNIGHT -> shieldArms(state, stride);
        }

        if (lance != null)
        {
            lance.visible = state.mounted;
            held.visible = !state.mounted;
        }
        if (state.mounted)
            seat(state);

        tabardFront.xRot = -Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F) * TABARD_SWAY;
        tabardBack.xRot = Math.abs(stride) * TABARD_FOLLOW + Mth.sin(state.ageInTicks * 0.07F + 1.3F) * TABARD_SWAY;
    }

    /** Astride a wyvern, the lance couched under the arm and driven on at a blow, the shield held up before it. */
    private void seat(FallenSoldierRenderState state)
    {
        rightLeg.xRot = SEAT_LEG;
        leftLeg.xRot = SEAT_LEG;
        rightLeg.yRot = SEAT_SPLAY;
        leftLeg.yRot = -SEAT_SPLAY;
        rightArm.xRot = LANCE_ARM;
        rightArm.zRot = 0;
        rightArm.z -= Mth.sin(state.attack * Mth.PI) * LANCE_DRIVE;
        leftArm.xRot = SHIELD_RAISED;
        lance.xRot = LEVELLED;
    }

    private void halberdArms(FallenSoldierRenderState state, float stride)
    {
        if (state.atAttention)
        {
            // Standing up from its fist beside it
            rightArm.xRot = 0;
            leftArm.xRot = 0;
            rightArm.zRot = ATTENTION_ARM_IN;
            leftArm.zRot = -ATTENTION_ARM_IN;
            held.xRot = 0;
        }
        else if (state.guarding)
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
        else
        {
            // Carried at the shoulder, leaning a little forward
            rightArm.xRot = HOLD_FORWARD * 0.5F - stride * 0.3F;
            leftArm.xRot = stride * 0.8F;
            held.xRot = SHOULDERED;
        }
    }

    private void shieldArms(FallenSoldierRenderState state, float stride)
    {
        leftArm.xRot = state.guarding || state.rushing ? SHIELD_RAISED : SHIELD_HELD + stride * 0.2F;
        if (state.winding)
        {
            // Drawn back over the shoulder before the run
            rightArm.xRot = WOUND_BACK;
            held.xRot = LEVELLED;
        }
        else if (state.rushing)
        {
            // Levelled before it like a lance
            rightArm.xRot = LANCE_ARM;
            held.xRot = LEVELLED;
        }
        else if (state.aggressive)
        {
            float chop = Mth.sin(state.attack * Mth.PI);
            rightArm.xRot = RAISE_ARM + (CHOP_END - RAISE_ARM) * chop;
            held.xRot = LEVELLED;
        }
        else if (state.atAttention)
        {
            rightArm.xRot = 0;
            rightArm.zRot = ATTENTION_ARM_IN;
            held.xRot = rank == Rank.KNIGHT ? SWORD_LOWERED : 0;
        }
        else
        {
            rightArm.xRot = HOLD_FORWARD - stride * 0.5F;
            held.xRot = LEVELLED;
        }
    }
}
