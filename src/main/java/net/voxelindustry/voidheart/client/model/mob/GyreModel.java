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
import net.voxelindustry.voidheart.client.render.state.GyreRenderState;
import net.voxelindustry.voidheart.common.content.trawler.visitation.GyreBrood;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A great eye hung in two rings of pale gold, one inside the other on crossed planes, each an octagon of eight beams with an eye set in every other one,
 * and a halo of six eggs turning over them. Nothing of it touches the ground: its middle hangs at half its height.
 * <p>
 * The rings tumble on axes of their own and spin in their planes, the inner the other way; the eggs circle and bob. While its thread is out the rings
 * spin faster, gathering a flare they spin up hard and draw in, then fly out on the burst, and a maw budding shudders it. Each burst of spin ends a whole
 * quarter turn on, where the rings look the same, so the spin never jumps when it settles back.
 * <p>
 * Neighbouring beams alternate in depth, so their broad faces never share a plane where they overlap at the corners, and each eye is sunk into a deep
 * beam but shallower than it. The inner ring stays inside the outer's reach however both turn.
 */
public class GyreModel extends EntityModel<GyreRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "gyre"), "main");

    /** Its middle, in model units under the feet line at 24: 0.8 of a block up. */
    private static final float CENTRE_Y = 24 - 12.8F;

    private static final int BEAMS = 8;
    private static final float OUTER_RADIUS = 11;
    private static final float OUTER_LENGTH = 10;
    private static final float INNER_RADIUS = 8;
    private static final float INNER_LENGTH = 7;
    private static final float BEAM_THICKNESS = 2;
    private static final float DEEP = 3;
    private static final float SHALLOW = 2;

    private static final int EGGS = 6;
    private static final float HALO_RADIUS = 6;
    private static final float HALO_Y = -17;

    private static final float BOB_RATE = 0.08F;
    private static final float BOB = 0.8F;
    private static final float OUTER_TUMBLE = 0.035F;
    private static final float OUTER_NOD_RATE = 0.02F;
    private static final float OUTER_NOD = 0.5F;
    private static final float OUTER_SPIN = 0.05F;
    private static final float INNER_TUMBLE = 0.045F;
    private static final float INNER_SPIN = 0.07F;
    private static final float HALO_TURN = 0.03F;
    private static final float EGG_BOB_RATE = 0.1F;
    private static final float EGG_BOB = 0.6F;

    /** Extra spin over a thread's hold, two quarter turns, and over a flare, a whole turn, both ending where the rings look the same. */
    private static final float THREAD_SPIN = Mth.PI;
    private static final float FLARE_SPIN = Mth.TWO_PI;
    private static final float FLARE_SETTLE = 6;
    /** The rings draw in to this as a flare gathers, and fly out to this on the burst, settling over the ticks after. */
    private static final float FLARE_DRAW_IN = 0.8F;
    private static final float FLARE_FLY_OUT = 1.3F;
    private static final float FLARE_AFTER = 10;
    private static final float BUD_TICKS = 20;
    private static final float BUD_SHUDDER = 0.6F;
    private static final float BUD_RATE = 2.5F;

    private final ModelPart body;
    private final ModelPart eye;
    private final ModelPart outer;
    private final ModelPart outerSpin;
    private final ModelPart inner;
    private final ModelPart innerSpin;
    private final ModelPart halo;
    private final ModelPart[] eggs = new ModelPart[EGGS];

    public GyreModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        eye = body.getChild("eye");
        outer = body.getChild("outer");
        outerSpin = outer.getChild("spin");
        inner = body.getChild("inner");
        innerSpin = inner.getChild("spin");
        halo = body.getChild("halo");
        for (int i = 0; i < EGGS; i++)
            eggs[i] = halo.getChild("egg_" + i);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, CENTRE_Y, 0));

        body.addOrReplaceChild("eye", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -3, 6, 6, 6), PartPose.ZERO);

        var outer = body.addOrReplaceChild("outer", CubeListBuilder.create(), PartPose.ZERO);
        ring(outer.addOrReplaceChild("spin", CubeListBuilder.create(), PartPose.ZERO), OUTER_RADIUS, OUTER_LENGTH, 12, 17, 28, 12, 3);
        // The inner ring stands across the outer one
        var inner = body.addOrReplaceChild("inner", CubeListBuilder.create(), PartPose.rotation(0, Mth.HALF_PI, 0));
        ring(inner.addOrReplaceChild("spin", CubeListBuilder.create(), PartPose.ZERO), INNER_RADIUS, INNER_LENGTH, 21, 26, 28, 17, 2);

        var halo = body.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offset(0, HALO_Y, 0));
        for (int i = 0; i < EGGS; i++)
        {
            float angle = i * Mth.TWO_PI / EGGS;
            halo.addOrReplaceChild("egg_" + i, CubeListBuilder.create().texOffs(28, 22).addBox(-1, -1.5F, -1, 2, 3, 2),
                    PartPose.offsetAndRotation(Mth.cos(angle) * HALO_RADIUS, 0, Mth.sin(angle) * HALO_RADIUS, 0, -angle, 0));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    /**
     * Eight beams round the ring's middle in its own plane, each turned to its place about the middle, deep and shallow by turns, with an eye on the
     * outer face of every deep one, looking out.
     *
     * @param deepV    the row of a deep beam's texture
     * @param shallowV the row of a shallow beam's
     * @param eyeU     where its eyes' texture lies
     * @param eyeWidth how wide an eye is along the beam
     */
    private static void ring(PartDefinition spin, float radius, float length, int deepV, int shallowV, int eyeU, int eyeV, int eyeWidth)
    {
        float outside = -radius - BEAM_THICKNESS / 2;
        for (int i = 0; i < BEAMS; i++)
        {
            boolean deep = i % 2 == 0;
            float depth = deep ? DEEP : SHALLOW;
            var beam = CubeListBuilder.create().texOffs(0, deep ? deepV : shallowV).addBox(-length / 2, outside, -depth / 2, length, BEAM_THICKNESS, depth);
            if (deep)
                beam.texOffs(eyeU, eyeV).addBox(-eyeWidth / 2F, outside - 1, -1, eyeWidth, 2, 2);
            spin.addOrReplaceChild("beam_" + i, beam, PartPose.rotation(0, 0, i * Mth.TWO_PI / BEAMS));
        }
    }

    @Override
    public void setupAnim(GyreRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks + state.seed * 13;

        body.y += Mth.sin(age * BOB_RATE) * BOB;
        eye.xRot = state.xRot * Mth.DEG_TO_RAD;
        eye.yRot = state.yRot * Mth.DEG_TO_RAD;

        float extra = 0;
        float scale = 1;
        if (state.threadAge >= 0)
            extra += THREAD_SPIN * smooth(state.threadAge / GyreBrood.THREAD_TICKS);
        if (state.flareAge >= 0)
        {
            float windup = GyreBrood.FLARE_WINDUP;
            extra += FLARE_SPIN * smooth(state.flareAge / (windup + FLARE_SETTLE));
            if (state.flareAge < windup)
                scale = Mth.lerp(smooth(state.flareAge / windup), 1, FLARE_DRAW_IN);
            else
                scale = Mth.lerp(smooth(Math.min(1, (state.flareAge - windup) / FLARE_AFTER)), FLARE_FLY_OUT, 1);
        }

        outer.yRot = age * OUTER_TUMBLE;
        outer.xRot = Mth.sin(age * OUTER_NOD_RATE) * OUTER_NOD;
        outerSpin.zRot = age * OUTER_SPIN + extra;
        inner.xRot = age * INNER_TUMBLE;
        innerSpin.zRot = -(age * INNER_SPIN + extra);
        outer.xScale = outer.yScale = outer.zScale = scale;
        inner.xScale = inner.yScale = inner.zScale = scale;

        halo.yRot = age * HALO_TURN;
        for (int i = 0; i < EGGS; i++)
            eggs[i].y += Mth.sin(age * EGG_BOB_RATE + i * 1.7F) * EGG_BOB;

        if (state.budAge >= 0)
        {
            float shudder = Math.max(0, 1 - state.budAge / BUD_TICKS) * BUD_SHUDDER;
            body.x += Mth.sin(state.budAge * BUD_RATE) * shudder;
            body.zRot += Mth.sin(state.budAge * BUD_RATE * 1.3F) * shudder * 0.1F;
        }
    }

    private static float smooth(float t)
    {
        float c = Mth.clamp(t, 0, 1);
        return c * c * (3 - 2 * c);
    }
}
