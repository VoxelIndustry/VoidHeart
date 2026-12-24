package net.voxelindustry.voidheart.client.render.palatine.wreck;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite.Pylon;

import static net.voxelindustry.voidheart.client.render.palatine.wreck.WreckShape.Material.*;
import static net.voxelindustry.voidheart.client.render.palatine.wreck.WreckShape.p;

/**
 * A disruption pylon's still parts and its rings, in blocks from the middle of its foot: three braced legs driven into the floor, a mast, and a fork that
 * holds its core between two prongs with the rings turning round it.
 */
final class PylonShape
{
    static final float CORE = Pylon.CORE + 0.5F;
    /** The rings round its core, each from its inner radius to its outer, the outermost first. */
    static final float[][] RINGS = { { 1.72F, 1.98F }, { 1.36F, 1.58F }, { 1.02F, 1.2F } };
    private static final float RING_HALF = 0.11F;
    private static final float PRONG = 2.3F, LEG = 0.19F;

    static final WreckShape BODY = WreckShape.of(PylonShape::body);
    static final WreckShape[] RING = new WreckShape[RINGS.length];

    static
    {
        for (int i = 0; i < RINGS.length; i++)
        {
            int ring = i;
            RING[i] = WreckShape.of(shape ->
            {
                float inner = RINGS[ring][0], outer = RINGS[ring][1];
                shape.ring(ring == 1 ? STEEL : BRASS, 16, inner, outer, RING_HALF);
                // Weights set round it unevenly, which is why it never turns true
                for (int weight = 0; weight < 3 + ring; weight++)
                {
                    float at = weight * 1.35F + ring * weight * weight * 0.4F;
                    shape.placed(turn -> turn.rotateY(at), part -> part.box(IRON, -0.17F, -0.19F, inner - 0.05F, 0.17F, 0.19F, outer + 0.07F));
                }
            });
        }
    }

    private PylonShape()
    {
    }

    private static void body(WreckShape shape)
    {
        float collar = (float) Pylon.COLLAR;
        for (int[] foot : Pylon.FEET)
        {
            float far = (float) Math.hypot(foot[0], foot[1]), wayX = foot[0] / far, wayZ = foot[1] / far;
            var top = p(wayX * 0.55F, collar, wayZ * 0.55F);
            var knee = p(wayX * (far * 0.62F + 0.2F), 2.75F, wayZ * (far * 0.62F + 0.2F));
            var heel = p(foot[0], 0.1F, foot[1]);
            shape.bar(IRON, top, knee, LEG + 0.05F);
            shape.bar(IRON, knee, heel, LEG);
            shape.bar(BRASS, p(top.x * 1.5F, collar - 0.6F, top.z * 1.5F), p(knee.x * 0.98F, 3, knee.z * 0.98F), LEG + 0.09F);
            shape.bar(STEEL, p(0, 2.1F, 0), p(knee.x, knee.y - 0.1F, knee.z), 0.1F);
            shape.bar(CABLE, p(wayX * 0.4F, 1.2F, wayZ * 0.4F), p(foot[0] * 0.86F, 0.28F, foot[1] * 0.86F), 0.07F);
            // Its knee, and the claw it is driven in by
            float yaw = (float) Math.atan2(wayX, wayZ);
            shape.placed(turn -> turn.translate(knee).rotateY(yaw), part -> part.box(BRASS, -0.36F, -0.3F, -0.3F, 0.36F, 0.3F, 0.3F));
            shape.placed(turn -> turn.translate(heel.x, 0, heel.z).rotateY(yaw), part ->
            {
                part.box(IRON, -0.45F, 0, -0.5F, 0.45F, 0.24F, 0.45F);
                part.box(PEWTER, -0.3F, 0.24F, -0.32F, 0.3F, 0.5F, 0.3F);
                for (int claw = -1; claw <= 1; claw++)
                {
                    float turned = claw * 0.7F;
                    part.placed(turn -> turn.rotateY(turned).translate(0, 0.16F, 0.4F).rotateX(0.4F), nail -> nail.box(STEEL, -0.1F, -0.08F, 0, 0.1F, 0.08F, 0.62F));
                }
            });
        }
        shape.drum(IRON, IRON, 8, 0, 0.35F, 0.95F, 0.85F);
        shape.drum(PEWTER, PEWTER, 8, 0.35F, 1.7F, 0.66F, 0.6F);
        shape.drum(BRASS, BRASS, 8, 0.75F, 0.95F, 0.74F, 0.74F);
        shape.drum(BRASS, BRASS, 8, 1.55F, 1.8F, 0.7F, 0.62F);
        shape.drum(FRAME, FRAME, 8, 1.8F, collar - 0.4F, 0.33F, 0.3F);
        for (int band = 0; band < 3; band++)
        {
            float y = 2.4F + band * 0.85F;
            shape.drum(BRASS, BRASS, 8, y, y + 0.16F, 0.42F, 0.42F);
        }
        shape.drum(IRON, IRON, 8, collar - 0.4F, collar + 0.1F, 0.8F, 0.74F);
        shape.drum(BRASS, BRASS, 8, collar + 0.1F, collar + 0.28F, 0.62F, 0.5F);
        // The fork: two prongs out from the collar, up past the rings and in again to the crown over them
        for (int side = -1; side <= 1; side += 2)
        {
            var root = p(side * 0.4F, collar - 0.1F, 0);
            var low = p(side * PRONG * 0.82F, collar + 0.35F, 0);
            var out = p(side * PRONG, CORE, 0);
            var high = p(side * PRONG * 0.72F, CORE + 1.75F, 0);
            var crown = p(side * 0.25F, CORE + 2.5F, 0);
            shape.bar(IRON, root, low, 0.2F);
            shape.bar(IRON, low, out, 0.17F);
            shape.bar(IRON, out, high, 0.15F);
            shape.bar(IRON, high, crown, 0.13F);
            shape.box(BRASS, Math.min(side * (PRONG - 0.26F), side * (PRONG + 0.26F)), CORE - 0.34F, -0.3F, Math.max(side * (PRONG - 0.26F), side * (PRONG + 0.26F)), CORE + 0.34F, 0.3F);
            float lean = side * 0.4F;
            shape.placed(turn -> turn.translate(low).rotateZ(lean), part -> part.box(BRASS, -0.27F, -0.27F, -0.27F, 0.27F, 0.27F, 0.27F));
        }
        shape.drum(BRASS, BRASS, 8, CORE + 2.3F, CORE + 2.75F, 0.42F, 0.36F);
        shape.drum(IRON, IRON, 6, CORE + 2.75F, Pylon.HIGH, 0.2F, 0.05F);
        shape.placed(turn -> turn.translate(0, CORE + 3.4F, 0), part -> part.ring(BRASS, 8, 0.36F, 0.46F, 0.05F));
    }

    /** How far its rings stand turned, each by its own share and none evenly. */
    static float angle(int ring, double turn)
    {
        double own = turn * (ring == 0 ? 0.55 : ring == 1 ? -0.83 : 1.31) + ring * 40;
        return (float) Math.toRadians(own + 11 * Math.sin(Math.toRadians(own * 0.73)));
    }

    /** How they are hung, one inside the other. */
    static void hang(com.mojang.blaze3d.vertex.PoseStack poseStack, double turn, int ring)
    {
        poseStack.rotate(com.mojang.math.Axis.XP.rotation(Mth.HALF_PI * 0.72F + 0.2F * Mth.sin((float) Math.toRadians(turn * 0.31))));
        for (int i = 0; i <= ring; i++)
            poseStack.rotate((i % 2 == 0 ? com.mojang.math.Axis.ZP : com.mojang.math.Axis.XP).rotation(angle(i, turn)));
    }
}
