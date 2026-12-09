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
import net.voxelindustry.voidheart.client.render.state.UndertowRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A dark core in a ring of voidstone shards. At rest the shards drift loose in two bands; drawing breath they spin faster and close into one band over the
 * core, leaning in; breathing out they fly wide and lean out, and drift back as the breath runs out.
 * <p>
 * The ring turns half a circle more each breath than its own drift, a whole number of shard spacings, so a breath ends with the ring looking as it began.
 */
public class UndertowModel extends EntityModel<UndertowRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "undertow"), "main");

    public static final int SHARDS = 8;
    /** Where the core hangs, from the model's feet. */
    private static final float CORE_Y = 13.5F;
    private static final float CORE_BOB = 0.8F;
    private static final float CORE_BOB_RATE = 0.08F;
    /** How far out the shards orbit at rest, closed over the core and flung wide. */
    private static final float RADIUS_REST = 10;
    private static final float RADIUS_CLOSED = 4.7F;
    private static final float RADIUS_FLUNG = 15;
    /** How far apart the two bands of shards hang at rest and flung, and how they bob. */
    private static final float BAND_REST = 1.5F;
    private static final float BAND_FLUNG = 3.5F;
    private static final float SHARD_BOB = 1.0F;
    /** How fast the ring drifts, in radians a tick, and how far its breath turns it on top of that. */
    private static final float DRIFT = 0.05F;
    private static final float BREATH_TURN = Mth.PI;
    /** How much of the breath's turn falls in the in-breath. */
    private static final float TURN_IN_SHARE = 0.6F;
    /** How far the shards lean their tops in, closed, and out, flung: a positive tilt turns a shard's top toward the core. */
    private static final float LEAN_IN = 0.45F;
    private static final float LEAN_OUT = -0.5F;

    private final ModelPart core;
    private final ModelPart[] shards = new ModelPart[SHARDS];

    public UndertowModel(ModelPart root)
    {
        super(root);
        core = root.getChild("core");
        for (int i = 0; i < SHARDS; i++)
            shards[i] = root.getChild("shard_" + i);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -3, 6, 6, 6), PartPose.offset(0, CORE_Y, 0));
        for (int i = 0; i < SHARDS; i++)
        {
            // Two cuts of shard, alternating round the ring; each a slab with a point at either end, the points sunk a hair into the slab
            int v = i % 2 == 0 ? 16 : 26;
            float angle = i * Mth.TWO_PI / SHARDS;
            root.addOrReplaceChild("shard_" + i, CubeListBuilder.create()
                            .texOffs(0, v).addBox(-1.5F, -3, -1, 3, 6, 2)
                            .texOffs(12, v).addBox(-0.5F, -5, -0.5F, 1, 2, 1, ModelBoxes.proud(0, 1, 0))
                            .texOffs(16, v).addBox(-0.5F, 3, -0.5F, 1, 2, 1, ModelBoxes.proud(0, 1, 0)),
                    PartPose.offsetAndRotation(Mth.sin(angle) * RADIUS_REST, CORE_Y + (i % 2 == 0 ? -BAND_REST : BAND_REST), Mth.cos(angle) * RADIUS_REST,
                            0, angle, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override
    public void setupAnim(UndertowRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float p = state.progress;

        float radius;
        float band;
        float lean;
        float turn;
        float looseness;
        switch (state.phase)
        {
            case IN ->
            {
                float closing = ease(p * 1.4F);
                radius = Mth.lerp(closing, RADIUS_REST, RADIUS_CLOSED);
                band = Mth.lerp(closing, BAND_REST, 0);
                lean = LEAN_IN * closing;
                turn = BREATH_TURN * TURN_IN_SHARE * p * p;
                looseness = 1 - closing;
            }
            case OUT ->
            {
                float back = ease(p);
                radius = Mth.lerp(back, RADIUS_FLUNG, RADIUS_REST);
                band = Mth.lerp(back, BAND_FLUNG, BAND_REST);
                lean = LEAN_OUT * (1 - back);
                turn = BREATH_TURN * (TURN_IN_SHARE + (1 - TURN_IN_SHARE) * (1 - (1 - p) * (1 - p)));
                looseness = back;
            }
            default ->
            {
                radius = RADIUS_REST;
                band = BAND_REST;
                lean = 0;
                turn = BREATH_TURN;
                looseness = 1;
            }
        }

        float bob = Mth.sin(age * CORE_BOB_RATE) * CORE_BOB;
        core.y = CORE_Y + bob;
        core.yRot = age * DRIFT * 0.5F;
        core.xRot = Mth.sin(age * 0.03F) * 0.2F;

        float spin = age * DRIFT + turn;
        for (int i = 0; i < SHARDS; i++)
        {
            var shard = shards[i];
            float angle = spin + i * Mth.TWO_PI / SHARDS;
            float wobble = Mth.sin(age * 0.11F + i * 1.7F) * SHARD_BOB * looseness;
            shard.x = Mth.sin(angle) * radius;
            shard.z = Mth.cos(angle) * radius;
            shard.y = CORE_Y + bob + (i % 2 == 0 ? -band : band) + wobble;
            shard.yRot = angle;
            shard.xRot = lean;
            shard.zRot = Mth.sin(age * 0.07F + i) * 0.12F * looseness;
        }
    }
}
