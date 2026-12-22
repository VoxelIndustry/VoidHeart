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
import net.voxelindustry.voidheart.client.render.state.VergerRenderState;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A long plated body in a row of segments, each with two plates hinged along its back over a core lit from within and three pairs of small arms under it,
 * the last of them tapering to a tail, and a hooded head whose long mask is covered by its own fingers until it is roused. Modelled at half size, a pixel
 * to an eighth of a block, in a straight line; each segment is set where {@link VergerPose} lays it.
 */
public class VergerModel extends EntityModel<VergerRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "verger"), "main");

    public static final float SCALE = 2;
    private static final float PIXELS = 16 / SCALE;
    private static final float GROUND = 24;

    private static final int   SEGMENTS = VergerPose.SEGMENTS;
    private static final float LENGTH = 24;
    private static final int   ARMS = 3, FINGERS = 4;
    private static final float HEAD = 1.35F;
    private static final int   TAPER = 8;
    private static final float THINNEST = 0.3F;
    // How far the plates swing open, how the arms lean in, and how their stroke runs down the body
    private static final float SHUT = -0.24F, SWING = 1.25F;
    private static final float LEAN = 0.22F, STROKE = 0.45F, STROKE_RATE = 0.28F, STROKE_LAG = 0.7F;
    private static final float BREATH = 0.05F, BREATH_RATE = 0.06F, BREATH_LAG = 0.35F;
    // How far round its fingers go as they lie over its mask and as they are drawn off it
    private static final float CLOSED = 0.12F, OPEN = 1.75F;

    private final ModelPart     head;
    private final ModelPart[]   segments = new ModelPart[SEGMENTS];
    private final ModelPart[][] plates   = new ModelPart[SEGMENTS][2];
    private final ModelPart[][] arms     = new ModelPart[SEGMENTS][ARMS * 2];
    private final ModelPart[]   fingers  = new ModelPart[FINGERS * 2];

    public VergerModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        for (int i = 0; i < SEGMENTS; i++)
        {
            segments[i] = root.getChild("segment" + i);
            plates[i][0] = segments[i].getChild("left_plate");
            plates[i][1] = segments[i].getChild("right_plate");
            for (int arm = 0; arm < ARMS * 2; arm++)
                arms[i][arm] = segments[i].getChild("arm" + arm);
        }
        for (int finger = 0; finger < fingers.length; finger++)
            fingers[finger] = head.getChild("finger" + finger);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        head(root);
        for (int i = 0; i < SEGMENTS; i++)
            segment(root, i);
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void head(PartDefinition root)
    {
        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 60).addBox(-13, -15, -8, 26, 26, 20)
                .texOffs(92, 60).addBox(-9, -13, -11.5F, 18, 30, 3), PartPose.offset(0, 0, 0));
        // A fan of spines behind the hood
        for (int n = 0; n < 5; n++)
            head.addOrReplaceChild("spine" + n, CubeListBuilder.create()
                    .texOffs(180, 60).addBox(-1, -20, -1, 2, 20, 2), PartPose.offsetAndRotation((n - 2) * 5, -13, 8 - Math.abs(n - 2) * 0.7F, -0.55F, 0, (n - 2) * 0.32F));
        for (int finger = 0; finger < FINGERS * 2; finger++)
        {
            boolean left = finger < FINGERS;
            int n = finger % FINGERS;
            // Those of one hand lie between those of the other
            float y = -9 + n * 5.4F + (left ? 0 : 2.7F);
            head.addOrReplaceChild("finger" + finger, (left ? CubeListBuilder.create() : CubeListBuilder.create().mirror())
                            .texOffs(140, 60).addBox(left ? 0 : -15, -1, -1.5F, 15, 2, 2, new CubeDeformation(left ? 0 : 0.12F)),
                    PartPose.offsetAndRotation(left ? -14 : 14, y, -11.5F, 0, left ? CLOSED : -CLOSED, 0));
        }
    }

    private static void segment(PartDefinition root, int i)
    {
        // Every other one a little larger, so that no two run into each other in one plane
        var more = new CubeDeformation(i % 2 * 0.45F);
        var segment = root.addOrReplaceChild("segment" + i, CubeListBuilder.create()
                .texOffs(0, 0).addBox(-10, -8, -13, 20, 16, 26, more), PartPose.offset(0, 0, 12 + i * LENGTH));
        // Two blades swept back, the hind one the taller
        segment.addOrReplaceChild("fore_fin", CubeListBuilder.create()
                .texOffs(92, 31).addBox(-1, -9, 0, 2, 11, 5), PartPose.offsetAndRotation(0, -10, -9, -0.75F, 0, 0));
        segment.addOrReplaceChild("hind_fin", CubeListBuilder.create()
                .texOffs(108, 31).addBox(-1, -14, 0, 2, 16, 6), PartPose.offsetAndRotation(0, -10, 2, -0.75F, 0, 0));
        segment.addOrReplaceChild("left_plate", CubeListBuilder.create()
                .texOffs(92, 0).addBox(-16, -2.5F, -13.5F, 15.4F, 4, 27, more)
                .texOffs(178, 0).addBox(-15.7F, 2.7F, -13.2F, 4, 11, 26, more), PartPose.offsetAndRotation(0, -11, 0, 0, 0, SHUT));
        segment.addOrReplaceChild("right_plate", CubeListBuilder.create().mirror()
                .texOffs(92, 0).addBox(0.6F, -2.5F, -13.5F, 15.4F, 4, 27, more)
                .texOffs(178, 0).addBox(11.7F, 2.7F, -13.2F, 4, 11, 26, more), PartPose.offsetAndRotation(0, -11, 0, 0, 0, -SHUT));
        for (int arm = 0; arm < ARMS * 2; arm++)
        {
            boolean left = arm < ARMS;
            var part = segment.addOrReplaceChild("arm" + arm, CubeListBuilder.create()
                    .texOffs(128, 40).addBox(-1, 0, -1, 2, 13, 2), PartPose.offsetAndRotation(left ? -9 : 9, 6, (arm % ARMS - 1) * 8, 0, 0, left ? -LEAN : LEAN));
            part.addOrReplaceChild("hand", CubeListBuilder.create()
                    .texOffs(138, 40).addBox(-2, 0, -4, 4, 1, 5), PartPose.offsetAndRotation(0, 12.6F, 0, 0.1F, 0, left ? LEAN : -LEAN));
        }
    }

    @Override
    public void setupAnim(VergerRenderState state)
    {
        super.setupAnim(state);
        var pose = state.pose;
        set(head, pose.places[0], pose.turns[0]);
        head.xScale = HEAD;
        head.yScale = HEAD;
        head.zScale = HEAD;
        for (int finger = 0; finger < fingers.length; finger++)
        {
            float lag = Mth.clamp(state.bared * 1.6F - finger % FINGERS * 0.2F, 0, 1);
            float round = Mth.lerp(lag * lag * (3 - 2 * lag), CLOSED, OPEN);
            fingers[finger].yRot = finger < FINGERS ? round : -round;
        }
        for (int i = 0; i < SEGMENTS; i++)
        {
            var segment = segments[i];
            set(segment, pose.places[i + 1], pose.turns[i + 1]);
            float thin = Mth.lerp(Mth.clamp((float) (SEGMENTS - 1 - i) / TAPER, 0, 1), THINNEST, 1);
            segment.xScale = thin;
            segment.yScale = thin;
            float breath = (Mth.sin(state.ageInTicks * BREATH_RATE - i * BREATH_LAG) + 1) * BREATH;
            float open = SHUT + pose.open[i + 1] * SWING + breath;
            plates[i][0].zRot = open;
            plates[i][1].zRot = -open;
            for (int arm = 0; arm < ARMS * 2; arm++)
            {
                float along = i * ARMS + arm % ARMS + (arm < ARMS ? 0 : 1.5F);
                arms[i][arm].xRot = Mth.sin(state.ageInTicks * STROKE_RATE + along * STROKE_LAG) * STROKE;
            }
        }
    }

    private static void set(ModelPart part, Vector3f place, Vector3f turn)
    {
        part.x = place.x * PIXELS;
        part.y = GROUND - place.y * PIXELS;
        part.z = -place.z * PIXELS;
        part.xRot = turn.x;
        part.yRot = turn.y;
        part.zRot = turn.z;
    }
}
