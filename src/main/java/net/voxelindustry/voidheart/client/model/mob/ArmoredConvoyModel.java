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
import net.voxelindustry.voidheart.client.render.state.ArmoredConvoyRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One segment of the Armored Convoy, drawn at twice a mob's scale so eight model units make a block, its feet at y 0 and its front toward -z. The head
 * is a locomotive crushed in: a boiler whose smokebox has caved into a face, one headlamp for an eye and its cowcatcher grown into a jaw of teeth. Each
 * car is a plated hull with its plates torn and peeled and flesh bulging out of the gaps. Every segment walks on four legs set on its diagonals: two
 * iron pistons and two long jointed limbs of flesh ending in claws.
 * <p>
 * Its pieces fly in from the tunnel's walls as it assembles, by offsets the renderer works out; its legs unfold after and its flesh grows last.
 */
public class ArmoredConvoyModel extends EntityModel<ArmoredConvoyRenderState.Segment>
{
    public static final ModelLayerLocation HEAD = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "armored_convoy"), "head");
    public static final ModelLayerLocation CAR  = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "armored_convoy"), "car");

    /** Model units in a block: it is drawn at twice a mob's scale. */
    public static final float UNITS = 8;

    private static final String[] HEAD_PIECES  = { "frame", "cab", "boiler", "smokebox", "jaw", "stack", "lamp" };
    private static final String[] CAR_PIECES   = { "frame", "hull", "roof", "coupler_front", "coupler_back", "torn_plate", "peeled_plate" };
    private static final String[] HEAD_FLESH   = { "flesh_boiler", "flesh_brow", "flesh_cab" };
    private static final String[] CAR_FLESH    = { "flesh_side", "flesh_roof", "flesh_seam" };

    // Legs on the diagonals, front then back, the piston legs on one diagonal and the flesh limbs on the other
    private static final float HIP_ACROSS = 12;
    private static final float HIP_ALONG  = 10;
    private static final float PISTON_HIP = -14;
    private static final float LIMB_HIP   = -15;
    private static final float PISTON_SPLAY = 0.55F;
    private static final float LIMB_RISE    = -0.45F;
    private static final float LIMB_ELBOW   = 0.6F;
    /** Folded, a leg points up inside its hull. */
    private static final float PISTON_FOLDED = 2.9F;
    private static final float LIMB_FOLDED   = -1.9F;
    private static final float ELBOW_FOLDED  = 2.6F;

    /** Each segment's step trails the one before it by this much of a stride, so a ripple runs down the body. */
    private static final float RIPPLE      = 1.1F;
    private static final float WALK_RATE   = 0.35F;
    private static final float PISTON_SWING = 0.4F;
    /** How far a piston's rod draws up into its cylinder as its foot comes off the ground, in units. */
    private static final float PISTON_DRAW = 3;
    private static final float LIMB_SWING  = 0.45F;
    /** How far a limb rises as it steps, in radians. */
    private static final float LIMB_RISE_STEP = -0.35F;
    private static final float SWAY        = 0.035F;
    private static final float BOB         = 0.6F;
    private static final float BREATH_RATE = 0.08F;
    private static final float BREATH      = 0.07F;
    private static final float JAW_REST    = 0.15F;
    private static final float JAW_OPEN    = 0.75F;

    private final ModelPart[] pieces;
    private final ModelPart[] flesh;
    private final ModelPart[] legs = new ModelPart[4];
    private final ModelPart[] lowers = new ModelPart[4];
    private final ModelPart   jaw;

    public ArmoredConvoyModel(ModelPart root, boolean head)
    {
        super(root);
        var pieceNames = head ? HEAD_PIECES : CAR_PIECES;
        pieces = new ModelPart[pieceNames.length];
        for (int i = 0; i < pieces.length; i++)
            pieces[i] = root.getChild(pieceNames[i]);
        var fleshNames = head ? HEAD_FLESH : CAR_FLESH;
        flesh = new ModelPart[fleshNames.length];
        for (int i = 0; i < flesh.length; i++)
            flesh[i] = root.getChild(fleshNames[i]);
        for (int leg = 0; leg < 4; leg++)
        {
            legs[leg] = root.getChild("leg" + leg);
            lowers[leg] = legs[leg].getChild("lower");
        }
        jaw = head ? root.getChild("jaw") : null;
    }

    public static LayerDefinition createHeadLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        frame(root);
        root.addOrReplaceChild("cab", CubeListBuilder.create()
                .texOffs(0, 70).addBox(-12, -31, 1, 24, 20, 14)
                .texOffs(240, 0).addBox(-2, -14, 14.5F, 4, 4, 3), PartPose.ZERO);
        root.addOrReplaceChild("boiler", CubeListBuilder.create().texOffs(0, 36).addBox(-10, -27, -14, 20, 16, 16), PartPose.ZERO);
        var smokebox = CubeListBuilder.create().texOffs(76, 77).addBox(-11, -28, -17, 22, 18, 4);
        // Its door torn away, the rim left round the socket its lamp stares out of, broken at the lower right
        smokebox.texOffs(204, 52).addBox(-7, -27, -18.5F, 14, 2, 2)
                .texOffs(204, 52).addBox(-7, -15, -18.5F, 14, 2, 2)
                .texOffs(224, 30).addBox(-7, -25.5F, -18.5F, 2, 11, 2, ModelBoxes.proud(-1, 0, -1))
                .texOffs(224, 30).addBox(5, -25.5F, -18.5F, 2, 6, 2, ModelBoxes.proud(-1, 0, -1));
        // Its upper teeth hang from the caved-in smokebox's lip
        for (float x : new float[] { -9.5F, -6, -2.5F, 1, 4.5F, 8 })
            smokebox.texOffs(230, 0).addBox(x, -10.5F, -16.8F, 2, 4, 2);
        root.addOrReplaceChild("smokebox", smokebox, PartPose.ZERO);
        var jaw = CubeListBuilder.create().texOffs(0, 105).addBox(-11, 0, -6, 22, 6, 5);
        for (float x : new float[] { -8.5F, -4.5F, -0.5F, 3.5F, 7.5F })
            jaw.texOffs(230, 0).addBox(x, -3.5F, -5.5F, 2, 4, 2);
        root.addOrReplaceChild("jaw", jaw, PartPose.offsetAndRotation(0, -10, -16, JAW_REST, 0, 0));
        root.addOrReplaceChild("stack", CubeListBuilder.create().texOffs(96, 36).addBox(-2, -8, -2, 4, 9, 4), PartPose.offsetAndRotation(0, -27, -8, -0.35F, 0, 0.12F));
        root.addOrReplaceChild("lamp", CubeListBuilder.create().texOffs(76, 36).addBox(-3, -23, -18, 6, 6, 4), PartPose.ZERO);

        root.addOrReplaceChild("flesh_boiler", CubeListBuilder.create().texOffs(120, 105).addBox(-2.5F, -4.5F, -6, 5, 9, 12), PartPose.offset(10.5F, -19, -6));
        root.addOrReplaceChild("flesh_brow", CubeListBuilder.create().texOffs(76, 50).addBox(-4, -1.5F, -1.5F, 8, 3, 3), PartPose.offset(0, -22.5F, -17.5F));
        root.addOrReplaceChild("flesh_cab", CubeListBuilder.create().texOffs(154, 105).addBox(-4, -2, -4, 8, 4, 8), PartPose.offset(-7, -31, 8));
        legs(root);
        return LayerDefinition.create(mesh, 256, 128);
    }

    public static LayerDefinition createCarLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        frame(root);
        root.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(116, 0).addBox(-12, -27, -15, 24, 16, 30), PartPose.ZERO);
        root.addOrReplaceChild("roof", CubeListBuilder.create().texOffs(0, 0).addBox(-13, -29, -16, 26, 3, 32), PartPose.ZERO);
        root.addOrReplaceChild("coupler_front", CubeListBuilder.create().texOffs(240, 0).addBox(-2, -14, -17.5F, 4, 4, 3), PartPose.ZERO);
        root.addOrReplaceChild("coupler_back", CubeListBuilder.create().texOffs(240, 0).addBox(-2, -14, 14.5F, 4, 4, 3), PartPose.ZERO);
        // A side plate torn loose and hanging out from its top rivets, and a roof plate peeled up at the back
        root.addOrReplaceChild("torn_plate", CubeListBuilder.create().texOffs(128, 77).addBox(0, 0, 0, 1, 10, 12), PartPose.offsetAndRotation(12.2F, -26, -6, 0, 0, -0.5F));
        root.addOrReplaceChild("peeled_plate", CubeListBuilder.create().texOffs(154, 77).addBox(0, -1, 0, 12, 1, 10), PartPose.offsetAndRotation(-6, -28.5F, 6, 0.6F, 0, 0));

        root.addOrReplaceChild("flesh_side", CubeListBuilder.create().texOffs(200, 77).addBox(-2, -4, -6, 4, 8, 12), PartPose.offset(-12.5F, -18, -2));
        root.addOrReplaceChild("flesh_roof", CubeListBuilder.create().texOffs(54, 105).addBox(-6, -2.5F, -5, 12, 4, 10), PartPose.offset(0.3F, -29, 10.8F));
        root.addOrReplaceChild("flesh_seam", CubeListBuilder.create().texOffs(98, 105).addBox(-1.5F, -3, -4, 3, 6, 8), PartPose.offset(12, -21, -1));
        legs(root);
        return LayerDefinition.create(mesh, 256, 128);
    }

    private static void frame(PartDefinition root)
    {
        root.addOrReplaceChild("frame", CubeListBuilder.create().texOffs(116, 46).addBox(-9, -12, -13, 18, 4, 26), PartPose.ZERO);
    }

    /** Legs 0 and 3 are pistons, front on one side and back on the other; 1 and 2 are limbs of flesh. */
    private static void legs(PartDefinition root)
    {
        for (int leg = 0; leg < 4; leg++)
        {
            float side = (leg & 1) == 0 ? 1 : -1;
            boolean mirror = side < 0;
            float along = leg < 2 ? -HIP_ALONG : HIP_ALONG;
            if (leg == 0 || leg == 3)
            {
                var part = root.addOrReplaceChild("leg" + leg, CubeListBuilder.create().mirror(mirror).texOffs(234, 8).addBox(-2, 0, -2, 4, 10, 4),
                        PartPose.offsetAndRotation(side * HIP_ACROSS, PISTON_HIP, along, 0, 0, -side * PISTON_SPLAY));
                part.addOrReplaceChild("lower", CubeListBuilder.create().mirror(mirror)
                                .texOffs(224, 8).addBox(-1, -1, -1, 2, 8, 2)
                                .texOffs(224, 23).addBox(-2.5F, 6.4F, -2.5F, 5, 2, 5),
                        PartPose.offsetAndRotation(0, 9, 0, 0, 0, side * PISTON_SPLAY));
            }
            else
            {
                var part = root.addOrReplaceChild("leg" + leg, CubeListBuilder.create().mirror(mirror).texOffs(204, 46)
                                .addBox(mirror ? -10 : 0, -1.5F, -1.5F, 10, 3, 3),
                        PartPose.offsetAndRotation(side * HIP_ACROSS, LIMB_HIP, along, 0, 0, side * LIMB_RISE));
                part.addOrReplaceChild("lower", CubeListBuilder.create().mirror(mirror)
                                .texOffs(244, 23).addBox(-1.5F, -0.5F, -1.5F, 3, 16, 3, ModelBoxes.SUNK)
                                .texOffs(224, 0).addBox(-2, 15, -2.5F, 1, 4, 1)
                                .texOffs(224, 0).addBox(1, 15, -2.5F, 1, 4, 1)
                                .texOffs(224, 0).addBox(-0.5F, 15, 1.5F, 1, 4, 1),
                        PartPose.offsetAndRotation(side * 9.5F, 0, 0, 0, 0, side * (LIMB_ELBOW - LIMB_RISE)));
            }
        }
    }

    @Override
    public void setupAnim(ArmoredConvoyRenderState.Segment state)
    {
        super.setupAnim(state);
        for (int i = 0; i < pieces.length; i++)
        {
            var piece = pieces[i];
            piece.visible = state.pieceShown[i];
            piece.x += state.pieceX[i];
            piece.y += state.pieceY[i];
            piece.z += state.pieceZ[i];
            piece.xRot += state.pieceSpin[i];
            piece.yRot += state.pieceSpin[i] * 0.7F;
        }

        float grown = state.flesh;
        for (int i = 0; i < flesh.length; i++)
        {
            float breath = 1 + Mth.sin(state.ageInTicks * BREATH_RATE + i * 2.1F + state.index) * BREATH;
            flesh[i].visible = grown > 0;
            flesh[i].xScale = flesh[i].yScale = flesh[i].zScale = grown * breath;
        }

        float speed = state.walkSpeed;
        float stride = state.walk * WALK_RATE - state.index * RIPPLE;
        root().zRot = Mth.sin(stride * 0.5F) * SWAY * speed;
        root().y -= Math.abs(Mth.sin(stride)) * BOB * speed;
        float unfolded = state.legs;
        for (int leg = 0; leg < 4; leg++)
        {
            var part = legs[leg];
            var lower = lowers[leg];
            part.visible = unfolded > 0;
            float size = Math.min(1, unfolded * 3);
            part.xScale = part.yScale = part.zScale = size;
            float side = (leg & 1) == 0 ? 1 : -1;
            // Diagonal pairs step together, trotting
            float phase = stride + (leg == 0 || leg == 3 ? 0 : Mth.PI);
            float swing = Mth.sin(phase) * speed;
            float lift = Math.max(0, Mth.cos(phase)) * speed;
            if (leg == 0 || leg == 3)
            {
                part.zRot = Mth.lerp(unfolded, side * PISTON_FOLDED, part.zRot);
                part.xRot += swing * PISTON_SWING;
                lower.y -= lift * PISTON_DRAW;
            }
            else
            {
                part.zRot = Mth.lerp(unfolded, side * LIMB_FOLDED, part.zRot) + side * lift * LIMB_RISE_STEP;
                part.yRot += side * swing * LIMB_SWING;
                lower.zRot = Mth.lerp(unfolded, side * ELBOW_FOLDED, lower.zRot);
            }
        }
        if (jaw != null)
            jaw.xRot += state.bite * JAW_OPEN;
    }
}
