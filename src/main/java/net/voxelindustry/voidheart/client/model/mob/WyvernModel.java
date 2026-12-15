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
import net.voxelindustry.voidheart.client.render.state.WyvernRenderState;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern.Phase;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keep's wyvern, a beast built rather than born: a riveted iron hull on a keel and three ribs, a long plated neck to a blunt head whose lower jaw drops on a
 * furnace throat, a jointed tail ending in a vane, hind legs with iron talons, and two wings of canvas stretched on iron spars, seven blocks across
 * once drawn at its {@link #SCALE}. A saddle
 * sits behind its shoulders for its Knight.
 * <p>
 * In its bay it grows a part at a time, its frame first, then its plates, then its canvas, each part shown once {@code built} passes its share; its wings fold
 * along its flanks until it is launched. Flying, it glides with slow beats, quicker climbing or carrying, banks into its turns and throws its talons forward
 * to snatch. Downed it rolls, its wings flailing, and broken on the ground it lies on its side with a wing torn away. The texture layout is shared with
 * {@code .claude/tools/wyvern_textures.lua}.
 */
public class WyvernModel extends EntityModel<WyvernRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "wyvern"), "main");
    /** It is drawn this much larger than its model: a horse's length of body and seven blocks across the wings. */
    public static final float SCALE = 1.4F;

    private static final float BODY_Y = 12;
    /** Its wingbeat: slow gliding, quicker climbing out of its bay or carrying a catch. */
    private static final float GLIDE_RATE  = 0.2F;
    private static final float GLIDE_SWING = 0.18F;
    private static final float BEAT_RATE   = 0.45F;
    private static final float BEAT_SWING  = 0.6F;
    private static final float BEAT_LAG    = 0.7F;
    private static final float DIHEDRAL    = 0.08F;
    /** Folded in its bay: each wing swept back along a flank, its outer half folded forward over it. */
    private static final float FOLD_BACK   = 1.3F;
    private static final float FOLD_OUTER  = 2.75F;
    private static final float FOLD_LIFT   = 0.2F;
    /** Its neck rises from its shoulders and its head levels out at the end of it. */
    private static final float NECK_RISE   = -0.3F;
    private static final float JAW_DROP    = 0.8F;
    /** Its talons tucked back in flight, thrown forward to snatch and closed under it carrying. */
    private static final float TALONS_TUCKED  = 1.1F;
    private static final float TALONS_THROWN  = -1.0F;
    private static final float TALONS_HOLDING = -0.35F;
    /** Falling it rolls and flails; broken it lies on its side, settled this far down. */
    private static final float CRASH_ROLL     = 0.9F;
    private static final float CRASH_PITCH    = 0.5F;
    private static final float FLAIL_RATE     = 0.9F;
    private static final float WRECK_ROLL     = 1.25F;
    private static final float WRECK_DROP     = 5;

    /** A part of its frame, its plating or its canvas, shown once its frame has grown to {@code from}. */
    private record Grown(ModelPart part, float from) {}

    private final List<Grown> grown = new ArrayList<>();
    private final ModelPart   body;
    private final ModelPart   neck;
    private final ModelPart   head;
    private final ModelPart   jaw;
    private final ModelPart   tail;
    private final ModelPart   tailEnd;
    private final ModelPart[] wings      = new ModelPart[2];
    private final ModelPart[] outers     = new ModelPart[2];
    private final ModelPart[] outerCloth = new ModelPart[2];
    private final ModelPart[] legs       = new ModelPart[2];

    public WyvernModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        jaw = head.getChild("jaw");
        tail = body.getChild("tail");
        tailEnd = tail.getChild("tail_end");

        grow(body, "keel", 0);
        grow(body, "rib_0", 0.05F);
        grow(body, "rib_1", 0.1F);
        grow(body, "rib_2", 0.15F);
        grow(neck, "neck_spar", 0.2F);
        grow(body, "hull", 0.36F);
        grown.add(new Grown(tail, 0.42F));
        grow(neck, "neck_plates", 0.48F);
        grown.add(new Grown(head, 0.54F));
        grow(body, "shoulders", 0.62F);
        grow(body, "saddle", 0.66F);
        for (int side = 0; side < 2; side++)
        {
            String name = side == 0 ? "right" : "left";
            wings[side] = body.getChild(name + "_wing");
            outers[side] = wings[side].getChild(name + "_outer");
            legs[side] = body.getChild(name + "_leg");
            grow(wings[side], "spar", 0.25F);
            grow(outers[side], "spar", 0.3F);
            grown.add(new Grown(legs[side], 0.58F));
            grow(wings[side], "battens", 0.7F);
            grow(outers[side], "battens", 0.74F);
            grow(wings[side], "cloth", 0.8F);
            outerCloth[side] = outers[side].getChild("cloth");
            grown.add(new Grown(outerCloth[side], 0.9F));
        }
    }

    private void grow(ModelPart parent, String name, float from)
    {
        grown.add(new Grown(parent.getChild(name), from));
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, BODY_Y, 0));

        // The frame: a keel the length of it and three ribs, each a hoop of four bars, the side bars set between the top and bottom ones
        body.addOrReplaceChild("keel", CubeListBuilder.create().texOffs(104, 0).addBox(-1, -1, -14, 2, 2, 28), PartPose.ZERO);
        for (int rib = 0; rib < 3; rib++)
        {
            float z = -7 + rib * 7;
            body.addOrReplaceChild("rib_" + rib, CubeListBuilder.create()
                    .texOffs(72, 22).addBox(-6.5F, -5.5F, z - 0.5F, 13, 1, 1)
                    .texOffs(72, 22).addBox(-6.5F, 4.5F, z - 0.5F, 13, 1, 1)
                    .texOffs(100, 22).addBox(-6.45F, -4.5F, z - 0.45F, 1, 9, 1)
                    .texOffs(100, 22).mirror().addBox(5.45F, -4.5F, z - 0.45F, 1, 9, 1), PartPose.ZERO);
        }

        // The plating over it, the shoulders standing proud where the wings join, a saddle and a riveted ridge behind it
        body.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0).addBox(-7, -6, -11, 14, 12, 22), PartPose.ZERO);
        body.addOrReplaceChild("shoulders", CubeListBuilder.create()
                .texOffs(190, 36).addBox(-8, -6.5F, -8.5F, 3, 4, 6)
                .texOffs(190, 36).mirror().addBox(5, -6.5F, -8.5F, 3, 4, 6), PartPose.ZERO);
        body.addOrReplaceChild("saddle", CubeListBuilder.create()
                .texOffs(72, 0).addBox(-4, -6.95F, -2, 8, 1, 7)
                .texOffs(72, 8).addBox(-1.5F, -8, 6, 3, 3, 10), PartPose.ZERO);

        // The neck rises from the hull's front, its spar running on into the head
        var neck = body.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offset(0, -2.5F, -10));
        neck.addOrReplaceChild("neck_spar", CubeListBuilder.create().texOffs(224, 0).addBox(-1, -1, -12, 2, 2, 13), PartPose.ZERO);
        neck.addOrReplaceChild("neck_plates", CubeListBuilder.create().texOffs(188, 0).addBox(-3, -3, -11, 6, 6, 12), PartPose.ZERO);
        // The head a little deeper than the neck, so the two meet clear of a shared face, two iron fins swept back from its crown
        var head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 36).addBox(-4, -4.2F, -8, 8, 7, 9)
                .texOffs(62, 36).addBox(-3, -6, -1.5F, 1, 2, 5)
                .texOffs(62, 36).mirror().addBox(2, -6, -1.5F, 1, 2, 5), PartPose.offset(0, 0, -11));
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(34, 36).addBox(-3.5F, 0, -7.2F, 7, 2, 7), PartPose.offset(0, 2.8F, -0.5F));

        // Its tail in two lengths, each sunk into the one before it, a vane standing at the end
        var tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(74, 36).addBox(-3, -2.5F, -1, 6, 5, 11), PartPose.offset(0, -2, 11));
        var tailEnd = tail.addOrReplaceChild("tail_end", CubeListBuilder.create().texOffs(108, 36).addBox(-2, -2, -0.5F, 4, 4, 11),
                PartPose.offset(0, 0, 10));
        tailEnd.addOrReplaceChild("vane", CubeListBuilder.create().texOffs(138, 36).addBox(0, -3, 0, 0, 6, 7, ModelBoxes.RIGHT), PartPose.offset(0, -1, 8.5F));

        for (int side = 0; side < 2; side++)
        {
            boolean right = side == 0;
            String name = right ? "right" : "left";
            float sign = right ? 1 : -1;
            wing(body, name, sign, right);

            var leg = body.addOrReplaceChild(name + "_leg", CubeListBuilder.create().texOffs(152, 36).mirror(!right).addBox(-1.5F, -1, -1.5F, 3, 6, 3),
                    PartPose.offset(sign * 4, 5, 4));
            var shin = leg.addOrReplaceChild(name + "_shin", CubeListBuilder.create().texOffs(164, 36).mirror(!right).addBox(-1, 0, -1, 2, 5, 2),
                    PartPose.offset(0, 5, 0));
            shin.addOrReplaceChild(name + "_talons", CubeListBuilder.create().texOffs(172, 36).mirror(!right).addBox(-2, -0.5F, -3.5F, 4, 2, 5),
                    PartPose.offset(0, 5, 0));
        }
        return LayerDefinition.create(mesh, 256, 128);
    }

    /**
     * One wing: an inner spar from the shoulder and an outer one from the wrist, each carrying two battens back across its canvas, the canvas a single sheet
     * through the middle of its spar.
     */
    private static void wing(PartDefinition body, String name, float sign, boolean right)
    {
        var wing = body.addOrReplaceChild(name + "_wing", CubeListBuilder.create(), PartPose.offset(sign * 6.5F, -4, -6));
        wing.addOrReplaceChild("spar", CubeListBuilder.create().texOffs(0, 52).mirror(!right)
                .addBox(right ? 0 : -16, -1, -1, 16, 2, 2), PartPose.ZERO);
        wing.addOrReplaceChild("battens", CubeListBuilder.create()
                .texOffs(104, 52).mirror(!right).addBox(right ? 6.5F : -7.5F, -0.5F, 0.5F, 1, 1, 13)
                .texOffs(104, 52).mirror(!right).addBox(right ? 12.5F : -13.5F, -0.5F, 0.5F, 1, 1, 13), PartPose.ZERO);
        wing.addOrReplaceChild("cloth", CubeListBuilder.create().texOffs(0, 70).mirror(!right)
                .addBox(right ? 0 : -16, 0, 0, 16, 0, 14, ModelBoxes.TOP), PartPose.ZERO);

        var outer = wing.addOrReplaceChild(name + "_outer", CubeListBuilder.create(), PartPose.offset(sign * 16, 0, 0));
        outer.addOrReplaceChild("spar", CubeListBuilder.create().texOffs(48, 52).mirror(!right)
                .addBox(right ? -0.4F : -17.6F, -0.5F, -0.5F, 18, 1, 1), PartPose.ZERO);
        outer.addOrReplaceChild("battens", CubeListBuilder.create()
                .texOffs(134, 52).mirror(!right).addBox(right ? 5.5F : -6.5F, -0.45F, 0.4F, 1, 1, 15)
                .texOffs(168, 52).mirror(!right).addBox(right ? 11.5F : -12.5F, -0.45F, 0.4F, 1, 1, 12), PartPose.ZERO);
        outer.addOrReplaceChild("cloth", CubeListBuilder.create().texOffs(72, 70).mirror(!right)
                .addBox(right ? 0 : -18, 0, 0, 18, 0, 16, ModelBoxes.TOP), PartPose.ZERO);
    }

    @Override
    public void setupAnim(WyvernRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;
        var phase = state.phase;
        boolean folded = phase == Phase.ASSEMBLING;
        boolean wreck = phase == Phase.WRECK;

        for (var part : grown)
            part.part.visible = state.built >= part.from;

        body.xRot = folded || wreck ? 0 : state.xRot * Mth.DEG_TO_RAD;
        body.zRot = folded || wreck ? 0 : state.bank;
        neck.xRot = NECK_RISE;
        head.xRot = -NECK_RISE;
        jaw.xRot = state.jaw * JAW_DROP;
        tail.xRot = 0;
        tail.yRot = -state.bank * 0.5F + Mth.sin(age * 0.08F) * 0.06F;
        tailEnd.yRot = tail.yRot * 0.8F;

        boolean beating = phase == Phase.LAUNCH || phase == Phase.CARRY;
        for (int side = 0; side < 2; side++)
        {
            float sign = side == 0 ? 1 : -1;
            var wing = wings[side];
            var outer = outers[side];
            if (folded)
            {
                wing.yRot = -sign * FOLD_BACK;
                wing.zRot = -sign * FOLD_LIFT;
                outer.yRot = sign * FOLD_OUTER;
                outer.zRot = 0;
            }
            else if (phase == Phase.CRASH)
            {
                // Flailing as it falls, each wing on a beat of its own
                float flail = Mth.sin(age * FLAIL_RATE + side * 2.1F);
                wing.zRot = -sign * flail * 0.9F;
                wing.yRot = -sign * 0.3F * (1 + flail);
                outer.zRot = sign * (0.6F + 0.5F * Mth.sin(age * FLAIL_RATE * 1.7F + side));
                outer.yRot = -sign * 0.4F;
            }
            else if (wreck)
            {
                // The upper wing broken upward at its wrist, the lower one torn away under it: the roll lowers the right side, +x
                wing.visible = side == 1;
                wing.zRot = -sign * 0.4F;
                wing.yRot = -sign * 0.5F;
                outer.zRot = sign * 1.9F;
                outer.yRot = -sign * 0.6F;
            }
            else if (beating)
            {
                float beat = Mth.sin(age * BEAT_RATE + side * 0.05F);
                float lagged = Mth.sin(age * BEAT_RATE - BEAT_LAG);
                wing.zRot = -sign * beat * BEAT_SWING;
                wing.yRot = -sign * 0.1F;
                outer.zRot = -sign * lagged * BEAT_SWING * 0.6F;
                outer.yRot = 0;
            }
            else
            {
                float beat = Mth.sin(age * GLIDE_RATE);
                float lagged = Mth.sin(age * GLIDE_RATE - BEAT_LAG);
                float sweep = phase == Phase.DIVE ? 0.7F : 0;
                wing.zRot = -sign * (DIHEDRAL + beat * GLIDE_SWING);
                wing.yRot = -sign * sweep;
                outer.zRot = -sign * lagged * GLIDE_SWING * 0.7F;
                outer.yRot = -sign * sweep * 0.5F;
            }
            wing.visible = !wreck || side == 1;

            legs[side].xRot = switch (phase)
            {
                case DIVE -> TALONS_THROWN;
                case CARRY -> TALONS_HOLDING;
                case ASSEMBLING, WRECK -> 0;
                default -> TALONS_TUCKED;
            } - (folded || wreck || phase == Phase.DIVE || phase == Phase.CARRY ? 0 : body.xRot);
        }

        if (phase == Phase.CRASH)
        {
            body.zRot = CRASH_ROLL + Mth.sin(age * 0.3F) * 0.2F;
            body.xRot = CRASH_PITCH;
            neck.xRot = 0.2F;
            jaw.xRot = JAW_DROP * 0.6F;
        }
        else if (wreck)
        {
            body.zRot = WRECK_ROLL;
            body.y += WRECK_DROP;
            neck.xRot = 0.6F;
            neck.yRot = 0.3F;
            head.xRot = 0.3F;
            jaw.xRot = JAW_DROP * 0.5F;
            tail.yRot = 0.5F;
            tailEnd.yRot = -0.4F;
            for (var leg : legs)
                leg.xRot = -0.8F;
        }
    }
}
