package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.star.KindlingBeam;
import net.voxelindustry.voidheart.common.content.star.StarIgnition;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A nursery's mouth as it is drawn this frame, from an eye placed from the middle of its glass, where the pose stands: in the world, on a research scene's
 * stage or in the star's own window.
 */
final class MouthView
{
    /** What the time is kept within, whole in every pace drawn. */
    private static final double DAY         = 24_000;
    /** How much of the light a flare throws a star throws by itself, and how bright of its colours that light is. */
    private static final float STEADY_LIGHT = 0.6F;
    private static final float LIGHT_SHADE  = 0.62F;

    private final StarMouthRender.Drawn           star;
    private final KindlingBeam                    beam;
    private final List<FeedingThreadRender.Drawn> threads;
    private final boolean open;
    private final double  time;
    private final float   eyeX;
    private final float   eyeY;
    private final float   eyeZ;
    private final float   climb;
    private final float   shines;
    private final float   heat;
    private final float   kindled;
    private final float   flareAge;
    private final int     flareSeed;

    /**
     * @param seen    what is shown of the star, followed up to this time
     * @param flareAge ticks since it last flared, negative for never
     * @param flareSeed what tells one flare from another
     */
    MouthView(StarMouthRender.Shown seen, @Nullable StarLook look, @Nullable UUID owner, double time, Vec3 eye, float flareAge, int flareSeed)
    {
        threads = seen.threads();
        beam = seen.beam();
        kindled = seen.kindled();
        heat = seen.heat();
        open = seen.open();
        this.time = time % DAY;
        eyeX = (float) eye.x;
        eyeY = (float) eye.y;
        eyeZ = (float) eye.z;
        this.flareAge = open && flareAge >= 0 ? flareAge : NurseryFxRender.FLARE_TICKS;
        this.flareSeed = flareSeed;
        float surge = Math.max(0, 1 - this.flareAge / NurseryFxRender.FLARE_TICKS);
        climb = seen.igniting() ? StarIgnition.climb(seen.sinceIgnited()) : 1;
        shines = Math.min(1, seen.shines() * STEADY_LIGHT + surge);
        star = StarMouthRender.Drawn.of(seen, look, owner, surge);
    }

    /**
     * What lies under the glass.
     *
     * @param halfX  how much of the glass is drawn to either side of its middle, in blocks
     * @param staged whether it is drawn in a picture of a screen, which has no eye of its own to see it from
     */
    void under(PoseStack poseStack, SubmitNodeCollector collector, float halfX, float halfZ, boolean staged)
    {
        if (staged)
            VoidHeartRenderTypes.stageStar(eyeX, eyeY, eyeZ);
        StarMouthRender.submit(poseStack, collector, star, halfX, halfZ, staged);
        FeedingThreadRender.submit(poseStack, collector, threads, star.across(), star.middle(), time, eyeX, eyeY, eyeZ, staged);
    }

    void under(PoseStack poseStack, SubmitNodeCollector collector, boolean staged)
    {
        under(poseStack, collector, NurseryLayout.MOUTH / 2F, NurseryLayout.MOUTH / 2F, staged);
    }

    /** What shows over the glass, and its light on the ring and ribs. */
    void over(PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (beam.stands())
            NurseryFxRender.beam(poseStack, collector, beam, kindled, time, eyeX, eyeZ);
        int color = StarColors.shade(LIGHT_SHADE, heat);
        // A seed's light is there as soon as it glows; a star's climbs as it opens
        NurseryFxRender.light(poseStack, collector, color, shines, open ? climb : 1);
        if (open)
            NurseryFxRender.motes(poseStack, collector, color, shines * climb, time, eyeX, eyeZ);
        if (flareAge < NurseryFxRender.FLARE_TICKS)
            NurseryFxRender.flare(poseStack, collector, heat, flareAge, flareSeed);
    }
}
