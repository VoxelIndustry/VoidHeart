package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.VigilFigureModel;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The frame the sealed pilgrim hangs bound in. Boxes are laid out in pixels from the middle of the seat's top, x east, y up and z south toward the hall,
 * and turned into model space as an entity renderer flips it.
 */
public final class SealedApparatusModel
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "sealed_apparatus"), "main");

    /** How high the figure's hem hangs over the seat, in blocks. */
    public static final float HOVER = 0.6F;

    private static final float ARMREST_TOP = 32;
    private static final float UPRIGHT_X   = 48;
    private static final float BEAM_Y      = 90;
    /** The face of the throne's back the stays and rods are sunk into. */
    private static final float BACK_Z      = -24.5F;
    private static final float STAY_X      = 42;
    private static final float KNUCKLE_X   = 35;
    private static final float YOKE_Z      = -1.5F;
    private static final float PAD_X       = 6.7F;
    // Heights on the figure, in its own units down from its shoulders, that the clamps hold, before each piece is pulled off
    private static final float HOOD_TOP    = 10;
    private static final float HOOD_PAD    = 4.8F;
    private static final float CHEST_AT    = 5.5F;
    private static final float GIRDLE_AT   = 15;
    private static final float SKIRT_AT    = 25;
    private static final float HEM_BOTTOM  = 32.5F;
    private static final float CHEST_FOOT  = 10;
    private static final float SKIRT_FOOT  = 29;
    private static final float HEM_TOP     = 28.5F;
    /** Where across the figure and how far before or behind it the drops of black blood stilled in its gaps hang, and how long each is. */
    private static final float[][] DROPS = { { 1, 2.2F, 1 }, { -2.5F, 0.5F, 1.5F }, { 3, 3.2F, 1 }, { -1.5F, -3.3F, 1 } };

    private SealedApparatusModel()
    {
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var frame = CubeListBuilder.create();
        float head = VigilFigureModel.NECK_Y - VigilFigureModel.APART_HEAD;
        float yokeY = height(head - HOOD_TOP) + 2;
        float padY = height(head - HOOD_PAD);
        float chestY = height(CHEST_AT - VigilFigureModel.APART_CHEST);
        float girdleY = height(GIRDLE_AT) - 1;
        float skirtY = height(SKIRT_AT + VigilFigureModel.APART_SKIRT);
        float hemY = height(HEM_BOTTOM + VigilFigureModel.APART_HEM);

        box(frame, 14, 36, -6, 0.05F, -6, 6, 2, 6);
        box(frame, 66, 8, -3.5F, BEAM_Y - 2.5F, -2.5F, 3.5F, BEAM_Y + 2.5F, 2.5F);
        var forearm = new Vector3f();
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * UPRIGHT_X;
            box(frame, 64, 36, x - 4, ARMREST_TOP + 0.05F, -4, x + 4, ARMREST_TOP + 1, 4);
            box(frame, 0, 8, x - 1.5F, ARMREST_TOP + 1, -1.5F, x + 1.5F, BEAM_Y + 2, 1.5F);
            span(frame, 0, 0, x, side * 2, BEAM_Y - 1.3F, BEAM_Y + 1.3F, -1.3F, 1.3F);
            float stay = side * STAY_X;
            box(frame, 14, 8, stay - 1.1F, BEAM_Y - 1.1F, BACK_Z, stay + 1.1F, BEAM_Y + 1.1F, 0);

            figurePoint(VigilFigureModel.apartForearm(side, forearm));
            float cuffX = forearm.x;
            float armY = forearm.y;
            box(frame, 78, 80, cuffX - 2.5F, armY - 1.5F, forearm.z - 2.5F, cuffX + 2.5F, armY + 1.5F, forearm.z + 2.5F);
            span(frame, 0, 80, cuffX + side * 2, x, armY - 0.5F, armY + 0.5F, forearm.z - 0.5F, forearm.z + 0.5F);
            float knuckle = side * KNUCKLE_X;
            box(frame, 98, 36, knuckle - 1, armY - 1, forearm.z - 1, knuckle + 1, armY + 1, forearm.z + 1);

            float prong = side * PAD_X;
            box(frame, 106, 80, prong - 0.5F, padY, YOKE_Z - 0.5F, prong + 0.5F, yokeY - 0.75F, YOKE_Z + 0.5F);
            box(frame, 104, 96, prong - 1, padY - 1, YOKE_Z - 1, prong + 1, padY + 1, YOKE_Z + 1);

            box(frame, 0, 84, side * 3 - 0.5F, girdleY + 0.5F, BACK_Z, side * 3 + 0.5F, girdleY + 1.5F, -4);
            float girdle = side * 5.3F;
            float girdleOut = side * 6.25F;
            box(frame, 50, 86, Math.min(girdle, girdleOut), girdleY + 0.05F, -3.9F, Math.max(girdle, girdleOut), girdleY + 1.95F, 3.9F);
            box(frame, 0, 84, side * 2.5F - 0.5F, chestY - 0.5F, BACK_Z, side * 2.5F + 0.5F, chestY + 0.5F, -4.7F);
            box(frame, 0, 84, side * 2 - 0.5F, skirtY - 0.5F, BACK_Z, side * 2 + 0.5F, skirtY + 0.5F, -4);
            box(frame, 116, 96, side * 2 - 1.5F, skirtY - 1, -4.3F, side * 2 + 1.5F, skirtY + 1, -3.4F);
            box(frame, 100, 80, side * 3 - 0.5F, 1.5F, -0.5F, side * 3 + 0.5F, hemY + 1.5F, 0.5F);
        }
        box(frame, 112, 80, -0.5F, yokeY - 0.5F, YOKE_Z - 0.5F, 0.5F, BEAM_Y, YOKE_Z + 0.5F);
        box(frame, 70, 96, -7.5F, yokeY - 1.5F, YOKE_Z - 0.75F, 7.5F, yokeY, YOKE_Z + 0.75F);
        box(frame, 50, 80, -6.3F, girdleY, 3.4F, 6.3F, girdleY + 2, 4.4F);
        box(frame, 50, 80, -6.3F, girdleY, -4.4F, 6.3F, girdleY + 2, -3.4F);
        box(frame, 64, 48, -3.5F, chestY - 3, -5.2F, 3.5F, chestY + 3, -4.2F);
        float[] gaps = { gap(CHEST_FOOT - VigilFigureModel.APART_CHEST, CHEST_FOOT), (2 + hemY) / 2,
                gap(SKIRT_FOOT + VigilFigureModel.APART_SKIRT, HEM_TOP + VigilFigureModel.APART_HEM), gap(CHEST_FOOT - VigilFigureModel.APART_CHEST, CHEST_FOOT) };
        for (int i = 0; i < DROPS.length; i++)
        {
            float[] drop = DROPS[i];
            box(frame, 0, 112, drop[0] - 0.5F, gaps[i] - drop[2] / 2, drop[1] - 0.5F, drop[0] + 0.5F, gaps[i] + drop[2] / 2, drop[1] + 0.5F);
        }

        mesh.getRoot().addOrReplaceChild("frame", frame, PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Where a point of the figure, in its own model space, hangs in the frame's pixels. */
    public static Vector3f figurePoint(Vector3f point)
    {
        float scale = PilgrimRender.SCALE;
        return point.set(scale * point.x, 16 * HOVER + scale * (VigilFigureModel.HEM_Y - point.y), -scale * point.z);
    }

    /** How high over the seat, in pixels, a height on the figure hangs. */
    private static float height(float down)
    {
        return figurePoint(new Vector3f(0, down, 0)).y;
    }

    private static float gap(float above, float below)
    {
        return (height(above) + height(below)) / 2;
    }

    private static void span(CubeListBuilder builder, int u, int v, float x0, float x1, float y0, float y1, float z0, float z1)
    {
        box(builder, u, v, Math.min(x0, x1), y0, z0, Math.max(x0, x1), y1, z1);
    }

    private static void box(CubeListBuilder builder, int u, int v, float x0, float y0, float z0, float x1, float y1, float z1)
    {
        builder.texOffs(u, v).addBox(-x1, -y1, z0, x1 - x0, y1 - y0, z1 - z0);
    }
}
