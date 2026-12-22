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
import net.voxelindustry.voidheart.client.render.state.NightjarRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A long low body between two wings of ink, each an arm and a hand with a web hung behind them and five feathers spread from its end; a broad tufted head
 * whose pale mask, its eyes shut, is hinged at its brow and lifts off a mouth as wide as the head; and two long legs that hold a vault. Modelled at half size, a pixel to
 * an eighth of a block, flying level. Folded, the arm lies back along its side, the hand forward along the arm and the feathers past its head, the webs
 * meeting under it.
 */
public class NightjarModel extends EntityModel<NightjarRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "nightjar"), "main");

    public static final float SCALE = 2;
    /** Its middle, half its body's box over its place. */
    private static final float MIDDLE = 12;

    private static final int     FEATHERS = 5, TAIL = 3, BRISTLES = 6, CLAWS = 3;
    private static final float   ARM = 36, HAND = 28, WEB = 26;
    private static final float[] LONG = { 34, 34, 31, 27, 22 };

    // Spread and folded, how its arm rolls, is drawn back and lies out, and how its hand and feathers lie on it
    private static final float FOLDED_ROLL = -0.78F, FOLDED_BACK = -1.5F, FOLDED_HAND = 3;
    /** How far round under its body its shoulders come as it folds them. */
    private static final float FOLDED_LOW = 5.5F;
    private static final float SPREAD_BACK = 0.1F, HAND_BACK = -0.16F;
    private static final float FAN = 0.27F, FOLDED_FAN = 0.16F;
    private static final float BEAT = 0.5F, BEAT_LAG = 0.9F;
    private static final float RAISED = 0.75F, HAND_RAISED = 0.35F;
    private static final float MASK_LIFT = 1.25F, JAW_DROP = 0.85F;

    private final ModelPart     body, neck, head, mask, jaw;
    private final ModelPart[]   arms = new ModelPart[2], hands = new ModelPart[2], legs = new ModelPart[2];
    private final ModelPart[][] feathers = new ModelPart[2][FEATHERS];
    private final ModelPart[]   tail = new ModelPart[TAIL];

    public NightjarModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        mask = head.getChild("mask");
        jaw = head.getChild("jaw");
        for (int side = 0; side < 2; side++)
        {
            arms[side] = body.getChild(name(side, "arm"));
            hands[side] = arms[side].getChild("hand");
            legs[side] = body.getChild(name(side, "leg"));
            for (int n = 0; n < FEATHERS; n++)
                feathers[side][n] = hands[side].getChild("feather" + n);
        }
        for (int n = 0; n < TAIL; n++)
            tail[n] = body.getChild("tail" + n);
    }

    private static String name(int side, String part)
    {
        return (side == 0 ? "left_" : "right_") + part;
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8, -6, -16, 16, 12, 38), PartPose.offset(0, MIDDLE, 0));
        head(body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(110, 0).addBox(-5, -4, -9, 10, 8, 10, ModelBoxes.SUNK), PartPose.offset(0, -1, -16)));
        for (int side = 0; side < 2; side++)
        {
            wing(body, side);
            leg(body, side);
        }
        for (int n = 0; n < TAIL; n++)
            body.addOrReplaceChild("tail" + n, CubeListBuilder.create()
                    .texOffs(170, 80).addBox(-4, 0, 0, 8, 0, 30, ModelBoxes.TOP), PartPose.offset((n - 1) * 3, -3 + Math.abs(n - 1) * 0.6F + n * 0.1F, 21));
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void head(PartDefinition neck)
    {
        var head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 52).addBox(-10, -6, -16, 20, 10, 9)
                .texOffs(0, 108).addBox(-7, -5, -7.5F, 14, 8, 8), PartPose.offset(0, 0, -7));
        head.addOrReplaceChild("mask", CubeListBuilder.create()
                .texOffs(142, 52).addBox(-9, -1, -2, 18, 6, 2)
                .texOffs(142, 62).addBox(-8, 5, -2, 16, 5, 2, new CubeDeformation(0, 0, -0.2F))
                .texOffs(142, 72).addBox(-4, 10, -2, 8, 4, 2, new CubeDeformation(0, 0, -0.4F)), PartPose.offset(0, -6, -16.4F));
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(74, 52).addBox(-9, 0, -8, 18, 3, 8)
                .texOffs(74, 66).addBox(-6, 0.3F, -15, 12, 2, 7), PartPose.offset(0, 4.2F, -0.6F));
        // Two long tufts swept back from its brow
        for (int side = 0; side < 2; side++)
            head.addOrReplaceChild(name(side, "tuft"), builder(side == 1)
                    .texOffs(60, 108).addBox(-2.5F, 0, 0, 5, 0, 16, ModelBoxes.TOP), PartPose.offsetAndRotation(side == 0 ? 7 : -7, -5.6F, -13, 0.42F, side == 0 ? 0.35F : -0.35F, side == 0 ? 0.5F : -0.5F));
        for (int n = 0; n < BRISTLES; n++)
        {
            boolean left = n < BRISTLES / 2;
            int row = n % (BRISTLES / 2);
            head.addOrReplaceChild("bristle" + n, CubeListBuilder.create()
                    .texOffs(170, 0).addBox(-0.5F, -0.5F, -9, 1, 1, 9), PartPose.offsetAndRotation((left ? 1 : -1) * (9.8F + row * 0.15F), -2 + row * 2.4F, -13 + row * 0.2F, 0.25F - row * 0.2F, left ? -0.75F : 0.75F, 0));
        }
    }

    private static void wing(PartDefinition body, int side)
    {
        boolean right = side == 1;
        var arm = body.addOrReplaceChild(name(side, "arm"), builder(right)
                .texOffs(110, 20).addBox(right ? -ARM : 0, -1.5F, -1.5F, ARM, 3, 3)
                .texOffs(0, 80).addBox(right ? -ARM : 0, 0, 1, ARM, 0, WEB, ModelBoxes.TOP), PartPose.offset(right ? -9 : 9, -3, -9));
        var hand = arm.addOrReplaceChild("hand", builder(right)
                .texOffs(110, 28).addBox(right ? -HAND : 0, -1, -1.2F, HAND, 2, 2)
                .texOffs(64, 80).addBox(right ? -HAND : 0, 0.1F, 0.8F, HAND, 0, WEB, ModelBoxes.TOP), PartPose.offset(right ? -ARM : ARM, 0, 0));
        for (int n = 0; n < FEATHERS; n++)
            hand.addOrReplaceChild("feather" + n, builder(right)
                    .texOffs(120, 80 + n * 8).addBox(right ? -LONG[n] : 0, 0, -3.5F, LONG[n], 0, 7, ModelBoxes.TOP), PartPose.offset(right ? 2 - HAND : HAND - 2, 0.3F + n * 0.25F, 0));
    }

    private static CubeListBuilder builder(boolean mirrored)
    {
        return mirrored ? CubeListBuilder.create().mirror() : CubeListBuilder.create();
    }

    private static void leg(PartDefinition body, int side)
    {
        boolean right = side == 1;
        var leg = body.addOrReplaceChild(name(side, "leg"), builder(right)
                .texOffs(190, 0).addBox(-1.5F, -1.5F, 0, 3, 3, 21), PartPose.offset(right ? -4.5F : 4.5F, 3, 19));
        for (int n = 0; n < CLAWS; n++)
            leg.addOrReplaceChild("claw" + n, CubeListBuilder.create()
                    .texOffs(152, 0).addBox(-1, -1, 0, 2, 2, 6), PartPose.offsetAndRotation((n - 1) * 1.2F, 0, 19.5F, n == 1 ? 0.75F : -0.6F, (n - 1) * 0.6F, 0));
    }

    @Override
    public void setupAnim(NightjarRenderState state)
    {
        super.setupAnim(state);
        float folded = Mth.smoothstep(state.folded), spread = 1 - folded;
        float breath = Mth.sin(state.ageInTicks * 0.05F);

        head.yRot = state.headYaw * 0.7F;
        neck.yRot = state.headYaw * 0.3F;
        // Level, its head is carried a little up; its body heaves against its wings' beats
        head.xRot = state.headPitch * 0.7F - 0.12F * spread;
        neck.xRot = state.headPitch * 0.3F - 0.1F * spread;
        mask.xRot = -MASK_LIFT * state.gape;
        jaw.xRot = JAW_DROP * state.gape;
        body.y += Mth.cos(state.flap) * 2.5F * state.beat * spread;

        float beat = Mth.sin(state.flap) * BEAT * state.beat, late = Mth.sin(state.flap - BEAT_LAG) * BEAT * state.beat;
        for (int side = 0; side < 2; side++)
        {
            float way = side == 0 ? 1 : -1;
            var arm = arms[side];
            arm.y += folded * FOLDED_LOW;
            arm.xRot = folded * (FOLDED_ROLL + breath * 0.03F);
            arm.yRot = way * Mth.lerp(folded, SPREAD_BACK, FOLDED_BACK);
            arm.zRot = way * spread * (beat - RAISED * state.raised - 0.04F);
            var hand = hands[side];
            hand.yRot = way * spread * HAND_BACK;
            hand.zRot = way * Mth.lerp(folded, late - HAND_RAISED * state.raised + 0.06F, FOLDED_HAND);
            for (int n = 0; n < FEATHERS; n++)
                feathers[side][n].yRot = way * (0.12F * spread - n * Mth.lerp(folded, FAN, FOLDED_FAN));
            var leg = legs[side];
            // Hanging, its legs stand straight up to the vault; flying they trail under its tail
            leg.xRot = spread * 0.12F;
            leg.yRot = way * spread * 0.1F;
        }
        for (int n = 0; n < TAIL; n++)
        {
            tail[n].yRot = (n - 1) * Mth.lerp(folded, 0.3F + 0.25F * state.raised, 0.08F);
            tail[n].xRot = folded * 0.85F + spread * (Mth.sin(state.flap - 1.8F) * 0.12F * state.beat - 0.35F * state.raised);
        }
    }
}
