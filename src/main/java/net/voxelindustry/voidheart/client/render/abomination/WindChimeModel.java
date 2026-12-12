package net.voxelindustry.voidheart.client.render.abomination;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.abomination.chime.ChimeVoice;

/**
 * A wind chime's ring and tubes, hung from the crook's tip: a short chain, a square ring of tin-lead braced across, five tubes of uneven length hung
 * under its bars and a clapper in the middle. The ring turns, struck tubes swing, and spun fast the tubes lean out.
 * <p>
 * Built with y down, as entity models are, its origin the crook's tip.
 */
public class WindChimeModel extends Model<WindChimeModel.State>
{
    public static final int SHEET = 32;

    /** Where each tube hangs, in pixels on the ring: under its bars, two on the south one, spaced unevenly. */
    static final float[][] HANGS = {{-3.5F, -1.5F}, {1, -3.5F}, {3.5F, 0.5F}, {-1.5F, 3.5F}, {2.5F, 3.5F}};
    /** Which tube hangs at each place, so neighbours are of uneven length. */
    static final int[]     ORDER = {0, 3, 1, 4, 2};

    private static final float CHAIN = 2;
    private static final float RING_Y = CHAIN + 0.5F;

    public static class State
    {
        public float   ringYaw;
        public float[] swing = new float[ChimeVoice.TUBES];
        public float   lean;
        public float   clapper;
    }

    private final ModelPart   ring;
    private final ModelPart[] tubes = new ModelPart[ChimeVoice.TUBES];
    private final ModelPart   clapper;

    public WindChimeModel()
    {
        super(layer().bakeRoot(), RenderTypes::entityCutout);
        ring = root.getChild("ring");
        for (int place = 0; place < HANGS.length; place++)
            tubes[ORDER[place]] = ring.getChild("tube" + place);
        clapper = ring.getChild("clapper");
    }

    private static LayerDefinition layer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("chain", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, 0, -0.5F, 1, CHAIN, 1), PartPose.ZERO);

        // The square ring and its cross: one bar across it, the other laid over the ring a pixel higher, so no two faces share a plane
        var ring = root.addOrReplaceChild("ring", CubeListBuilder.create()
                .texOffs(0, 4).addBox(-4, -0.5F, -4, 8, 1, 1)
                .texOffs(0, 6).addBox(-4, -0.5F, 3, 8, 1, 1)
                .texOffs(0, 8).addBox(-4, -0.5F, -3, 1, 1, 6)
                .texOffs(14, 8).addBox(3, -0.5F, -3, 1, 1, 6)
                .texOffs(0, 15).addBox(-3, -0.5F, -0.5F, 6, 1, 1)
                .texOffs(14, 15).addBox(-0.5F, -1.5F, -4, 1, 1, 8), PartPose.offset(0, RING_Y, 0));

        for (int place = 0; place < HANGS.length; place++)
        {
            int tube = ORDER[place];
            float length = ChimeVoice.length(tube);
            ring.addOrReplaceChild("tube" + place, CubeListBuilder.create()
                    .texOffs(28, 0).addBox(-0.25F, 0, -0.25F, 0.5F, 1, 0.5F)
                    .texOffs(0, 18).addBox(-1, 1, -1, 2, length, 2), PartPose.offset(HANGS[place][0], 0.5F, HANGS[place][1]));
        }
        ring.addOrReplaceChild("clapper", CubeListBuilder.create()
                .texOffs(28, 0).addBox(-0.25F, 0, -0.25F, 0.5F, 6, 0.5F)
                .texOffs(8, 24).addBox(-1.5F, 6, -1.5F, 3, 1, 3), PartPose.offset(0, 0.5F, 0));
        return LayerDefinition.create(mesh, SHEET, SHEET);
    }

    @Override
    public void setupAnim(State state)
    {
        super.setupAnim(state);
        ring.yRot = state.ringYaw;
        for (int place = 0; place < HANGS.length; place++)
        {
            var tube = tubes[ORDER[place]];
            float swing = state.swing[ORDER[place]];
            // Leaning out from the middle as the ring spins, and swinging across where struck
            float x = HANGS[place][0];
            float z = HANGS[place][1];
            float reach = Mth.sqrt(x * x + z * z);
            tube.xRot = -z / reach * state.lean + swing;
            tube.zRot = x / reach * state.lean + swing * 0.4F;
        }
        clapper.xRot = state.clapper;
        clapper.zRot = state.clapper * 0.6F;
    }
}
