package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;

/**
 * Draws a {@link VoidFireBeam}: a white-hot core inside a wide violet flare, both flickering in width so that it reads as fire rather than a laser,
 * widening in as it starts and thinning out as it ends.
 */
public final class VoidFireBeamRender
{
    private static final Identifier BEAM = Identifier.withDefaultNamespace("textures/entity/beacon/beacon_beam.png");

    private static final int CORE_COLOR = 0xFFFBEFFF;
    private static final int FLARE_COLOR = 0x8A3DF0;
    private static final int FLARE_ALPHA = 170;
    private static final float CORE_RADIUS = 0.09F;
    private static final float FLARE_RADIUS = 0.3F;
    private static final float FLICKER = 0.18F;
    private static final float FLICKER_RATE = 2.3F;
    private static final float EASE_TICKS = 4;

    private VoidFireBeamRender()
    {
    }

    /**
     * @param beam  from where the beam leaves, which the pose stands at, to where it stops
     * @param ticks how long it has fired
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 beam, float ticks)
    {
        poseStack.pushPose();
        float length = BeamTube.alignTo(poseStack, beam);
        if (length > 0)
        {
            float rise = Mth.clamp(ticks / EASE_TICKS, 0, 1);
            float fall = Mth.clamp((VoidFireBeam.FIRE_TICKS - ticks) / EASE_TICKS, 0, 1);
            float width = Math.min(rise, fall) * (1 + Mth.sin(ticks * FLICKER_RATE) * FLICKER * 0.5F + Mth.sin(ticks * FLICKER_RATE * 2.7F) * FLICKER * 0.5F);
            float scroll = Mth.frac(-ticks * 0.3F);
            float spin = ticks * 0.4F;
            BeamTube.submitCoreAndFlare(poseStack, collector, BEAM, length, spin, scroll, CORE_COLOR, CORE_RADIUS * width, ARGB.color(FLARE_ALPHA, FLARE_COLOR),
                    FLARE_RADIUS * width);
        }
        poseStack.popPose();
    }
}
