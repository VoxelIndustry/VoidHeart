package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.LammergeierRenderState;
import net.voxelindustry.voidheart.common.content.monastery.LammergeierFlight.Phase;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A bearded vulture about five blocks across the wings: a pale body, a rust-stained ruff, a dark beard under its hooked beak, long dark wings of three
 * joints with fingered tips, and a wedge-shaped tail. It soars with its wings flat and still, flaps hard as it climbs with a catch, sweeps them back to
 * dive with its talons thrown forward, and on the ground folds them along its sides and stoops to feed.
 */
public class LammergeierModel extends EntityModel<LammergeierRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "lammergeier"), "main");

    private static final float BODY_Y = 15;
    /** How far its wings sag and flex soaring, and how fast. */
    private static final float SOAR_DIHEDRAL = 0.08F;
    private static final float SOAR_FLEX = 0.05F;
    private static final float SOAR_RATE = 0.06F;
    /** Its wingbeat climbing with a catch or taking off. */
    private static final float FLAP_RATE = 0.55F;
    private static final float FLAP_SWING = 0.65F;
    private static final float FLAP_LAG = 0.8F;
    /** How far its wings sweep back in a dive. */
    private static final float DIVE_SWEEP = 1.1F;
    private static final float DIVE_TIP_SWEEP = 0.5F;
    /** Folded on the ground, each wing stands on its leading edge along a flank, pointing back, this far out from the shoulder's flying place. */
    private static final float FOLD_OUT = 1.0F;
    private static final float FOLD_TILT = 0.12F;
    private static final float PECK_RATE = 0.25F;

    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart[] inner = new ModelPart[2];
    private final ModelPart[] outer = new ModelPart[2];
    private final ModelPart[] tips = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];

    public LammergeierModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        tail = body.getChild("tail");
        for (int side = 0; side < 2; side++)
        {
            String name = side == 0 ? "right" : "left";
            inner[side] = body.getChild(name + "_wing");
            outer[side] = inner[side].getChild(name + "_outer");
            tips[side] = outer[side].getChild(name + "_tip");
            legs[side] = body.getChild(name + "_leg");
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -3.5F, -8, 8, 7, 16), PartPose.offset(0, BODY_Y, 0));

        // The ruff sinks into the body's front, the head into the ruff, the beak and beard into the head
        var neck = body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(48, 0).addBox(-3, -3, -3.5F, 6, 6, 4), PartPose.offset(0, -1, -8));
        var head = neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(68, 0).addBox(-2.5F, -2.5F, -4.5F, 5, 5, 5),
                PartPose.offset(0, -1.5F, -3.2F));
        head.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(88, 0).addBox(-1, -0.6F, -4, 2, 2, 4.2F), PartPose.offset(0, 0.4F, -4.4F));
        head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(100, 0).addBox(-1.1F, 0, -1, 2.2F, 2.4F, 1.1F), PartPose.offset(0, 1.6F, -6.2F));

        // A long diamond whose front half lies hidden in the rump, so it widens from the body and runs out to a point
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 46).addBox(-4.5F, -0.5F, -6.5F, 9, 1, 13), PartPose.offset(0, -1.6F, 8));

        for (int side = 0; side < 2; side++)
        {
            boolean right = side == 0;
            String name = right ? "right" : "left";
            float sign = right ? 1 : -1;
            // Each joint sinks a little into the one before it, and is a shade thinner, so no two faces meet in a plane
            var inner = body.addOrReplaceChild(name + "_wing", CubeListBuilder.create().texOffs(0, 35).mirror(!right)
                    .addBox(right ? 0 : -14, -0.5F, 0, 14, 1, 10), PartPose.offset(sign * 3.6F, -2.4F, -5));
            var outer = inner.addOrReplaceChild(name + "_outer", CubeListBuilder.create().texOffs(48, 24).mirror(!right)
                    .addBox(right ? -0.5F : -12.5F, -0.45F, 0, 13, 0.9F, 9), PartPose.offset(sign * 14, 0, 0.4F));
            outer.addOrReplaceChild(name + "_tip", CubeListBuilder.create().texOffs(48, 35).mirror(!right)
                    .addBox(right ? -0.5F : -9.5F, -0.4F, 0, 10, 0.8F, 7), PartPose.offset(sign * 12.5F, 0, 0.2F));

            var leg = body.addOrReplaceChild(name + "_leg", CubeListBuilder.create().texOffs(100, 6).mirror(!right).addBox(-1, -0.5F, -1, 2, 4, 2),
                    PartPose.offset(sign * 2, 3.2F, 2));
            leg.addOrReplaceChild(name + "_foot", CubeListBuilder.create().texOffs(108, 6).mirror(!right).addBox(-1.5F, 0, -2.5F, 3, 1, 3.2F),
                    PartPose.offset(0, 3.4F, 0));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(LammergeierRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;
        boolean grounded = state.phase == Phase.FEED && state.grounded;

        body.xRot = grounded ? 0 : state.xRot * Mth.DEG_TO_RAD;
        body.zRot = grounded ? 0 : state.bank;
        head.xRot = 0;
        neck.xRot = 0;
        tail.xRot = 0;

        for (int side = 0; side < 2; side++)
        {
            float sign = side == 0 ? 1 : -1;
            float innerZ, innerY, outerZ, outerY, tipY, tipZ;
            switch (state.phase)
            {
                case DIVE ->
                {
                    float sweep = state.diveSweep;
                    innerZ = -sign * 0.15F * sweep;
                    innerY = -sign * DIVE_SWEEP * sweep;
                    outerY = -sign * DIVE_TIP_SWEEP * sweep;
                    outerZ = 0;
                    tipY = -sign * 0.3F * sweep;
                    tipZ = 0;
                }
                case CARRY, RISE ->
                {
                    float beat = Mth.sin(age * FLAP_RATE);
                    float lagged = Mth.sin(age * FLAP_RATE - FLAP_LAG);
                    innerZ = -sign * beat * FLAP_SWING;
                    innerY = -sign * 0.15F;
                    outerZ = -sign * lagged * FLAP_SWING * 0.6F;
                    outerY = 0;
                    tipY = sign * 0.1F;
                    tipZ = -sign * lagged * 0.3F;
                }
                case FEED ->
                {
                    if (grounded)
                    {
                        // Folded: the inner joint turned to stand along the flank, pointing back, the outer joints tucked away under it
                        innerZ = -sign * FOLD_TILT;
                        innerY = -sign * Mth.HALF_PI;
                        outerZ = 0;
                        outerY = 0;
                        tipY = 0;
                        tipZ = 0;
                    }
                    else
                    {
                        float beat = Mth.sin(age * FLAP_RATE * 0.7F);
                        innerZ = -sign * (0.3F + beat * 0.35F);
                        innerY = -sign * 0.2F;
                        outerZ = -sign * beat * 0.3F;
                        outerY = 0;
                        tipY = 0;
                        tipZ = 0;
                    }
                }
                default ->
                {
                    float flex = Mth.sin(age * SOAR_RATE + side) * SOAR_FLEX;
                    innerZ = -sign * (SOAR_DIHEDRAL + flex);
                    innerY = 0;
                    outerZ = sign * SOAR_DIHEDRAL * 0.5F;
                    outerY = 0;
                    tipY = sign * 0.05F;
                    tipZ = sign * (0.1F + flex);
                }
            }
            inner[side].zRot = innerZ;
            inner[side].yRot = innerY;
            // Standing on its leading edge, its chord hanging down the flank and its lower edge leaning a little out
            inner[side].xRot = grounded ? -Mth.HALF_PI : 0;
            if (grounded)
                inner[side].x += sign * FOLD_OUT;
            outer[side].visible = !grounded;
            outer[side].zRot = outerZ;
            outer[side].yRot = outerY;
            tips[side].yRot = tipY;
            tips[side].zRot = tipZ;

            // Talons thrown forward in a dive and holding fast carrying, tucked back in flight, standing on the ground
            float legPitch = switch (state.phase)
            {
                case DIVE -> -1.1F * state.diveSweep;
                case CARRY -> -0.3F;
                case FEED -> grounded ? 0 : -0.5F;
                default -> 1.2F;
            };
            legs[side].xRot = legPitch - (grounded || state.phase == Phase.DIVE || state.phase == Phase.CARRY ? 0 : body.xRot);
        }

        if (grounded)
        {
            // Stooped over its meal, pecking now and then
            float peck = Math.max(0, Mth.sin(age * PECK_RATE)) * (state.pecking ? 1 : 0.3F);
            neck.xRot = 0.5F + peck * 0.6F;
            head.xRot = 0.2F + peck * 0.3F;
            tail.xRot = -0.25F;
        }
        else if (state.phase == Phase.DIVE)
            head.xRot = -0.2F;
        else
            tail.xRot = Mth.sin(age * SOAR_RATE * 0.7F) * 0.05F;
        tail.yRot = state.bank * -0.5F;
    }
}
