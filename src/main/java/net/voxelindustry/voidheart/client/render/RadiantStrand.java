package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.client.render.energy.grid.FieldShellRender.Palette;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Closed strands of light in the divining rod's look, which show how far something reaches: a dark sheath blended under a halo and a core, swells of light
 * running round them and motes over them. Gathered for a frame, or for one picture of a research scene, then submitted once.
 */
public final class RadiantStrand
{
    /**
     * @param width       how many times wider than in the world it is drawn, for a picture seen from afar
     * @param mostMotes   how many motes it has at most, so that a large one drawn small isn't crowded with them
     */
    public record Scale(float width, int mostMotes)
    {
    }

    public static final Scale WORLD = new Scale(1, Integer.MAX_VALUE);

    /** The order its dark sheath is submitted in, under all that is added. */
    public static final int SHEATH_ORDER = -1;

    private static final Identifier CORE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/ley_sight_core.png");
    private static final Identifier HALO_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/ley_sight_halo.png");
    private static final Identifier MOTE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/ley_sight_mote.png");
    private static final RenderType CORE_TYPE    = VoidHeartRenderTypes.radiant(CORE_TEXTURE);
    private static final RenderType HALO_TYPE    = VoidHeartRenderTypes.radiant(HALO_TEXTURE);
    private static final RenderType MOTE_TYPE    = VoidHeartRenderTypes.radiant(MOTE_TEXTURE);
    private static final RenderType SHEATH_TYPE  = VoidHeartRenderTypes.tint(HALO_TEXTURE);

    /** Height between neighbouring points past which the strand breaks, over a cliff or a wall, instead of stretching up it. */
    private static final float RING_BREAK   = 2.5F;
    private static final int   CORE_TILE    = 4;
    public static final  float CORE_HALF    = 0.07F;
    private static final float CORE_ALPHA   = 0.95F;
    private static final float HALO_HALF    = 0.38F;
    private static final float HALO_ALPHA   = 0.55F;
    private static final float SHEATH_HALF  = 0.3F;
    private static final float SHEATH_ALPHA = 0.55F;
    /** Swells of light running round it, one to about this many blocks, and how much dimmer it is between two. */
    private static final float SWELL_BLOCKS = 12;
    private static final float SWELL_DIP    = 0.45F;
    private static final float SWELL_SPEED  = 0.06F;

    // Motes running round just over it, with short tails, each swaying on its own
    private static final float MOTE_SPACING = 2.6F;
    private static final float MOTE_JITTER  = 0.7F;
    private static final float MOTE_SPEED   = 0.05F;
    private static final float MOTE_TAIL    = 0.9F;
    private static final float MOTE_HALF    = 0.07F;
    private static final float MOTE_ALPHA   = 0.9F;
    private static final float MOTE_LIFT    = 0.15F;
    private static final float MOTE_SWAY    = 0.12F;
    private static final float MOTE_SWAY_SPEED = 0.07F;

    private final RadiantQuads sheath = new RadiantQuads();
    private final RadiantQuads halo   = new RadiantQuads();
    private final RadiantQuads core   = new RadiantQuads();
    private final RadiantQuads motes  = new RadiantQuads();

    private final @Nullable Vector3f toViewer;
    private final Scale              scale;

    /** @param toViewer the way to the viewer where there is no perspective, or null where points are given from the eye */
    public RadiantStrand(@Nullable Vector3f toViewer, Scale scale)
    {
        this.toViewer = toViewer;
        this.scale = scale;
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector)
    {
        sheath.submit(collector.order(SHEATH_ORDER), poseStack, SHEATH_TYPE);
        halo.submit(collector, poseStack, HALO_TYPE);
        core.submit(collector, poseStack, CORE_TYPE);
        motes.submit(collector, poseStack, MOTE_TYPE);
    }

    /**
     * Adds a strand through points evenly spaced round a loop, the last joined to the first, broken where one is null.
     *
     * @param bright how much of its light shows at each point
     * @param around how long the loop is, in blocks
     * @param seed   what scatters its motes
     */
    public void closed(@Nullable Vector3f[] points, float[] bright, Palette palette, float around, long seed, float time)
    {
        int count = points.length;
        int swells = Math.max(1, Math.round(around / SWELL_BLOCKS));
        float swellTurn = time * SWELL_SPEED / around * swells;

        var sides = new Vector3f[count];
        for (int i = 0; i < count; i++)
        {
            if (points[i] == null)
                continue;
            // Past a break the next point may lie up a cliff, and would twist the strand's end toward it
            int before = Math.floorMod(i - 1, count), after = (i + 1) % count;
            sides[i] = facingSide(points[broken(points, before, i) ? i : before], points[broken(points, i, after) ? i : after], points[i]);
        }

        float width = scale.width();
        for (int i = 0; i < count; i++)
        {
            int next = (i + 1) % count;
            if (broken(points, i, next))
                continue;
            float swellA = swell((float) i / count * swells - swellTurn), swellB = swell((float) (i + 1) / count * swells - swellTurn);
            var from = points[i];
            var to = points[next];
            sheath.ribbon(from, to, sides[i], sides[next], SHEATH_HALF * width, SHEATH_HALF * width, 0, 1,
                    GlowDraw.color(palette.sheath(), SHEATH_ALPHA * bright[i]), GlowDraw.color(palette.sheath(), SHEATH_ALPHA * bright[next]));
            halo.ribbon(from, to, sides[i], sides[next], HALO_HALF * width, HALO_HALF * width, 0, 1,
                    GlowDraw.color(palette.halo(), HALO_ALPHA * bright[i] * swellA), GlowDraw.color(palette.halo(), HALO_ALPHA * bright[next] * swellB));
            float u = (float) (i % CORE_TILE) / CORE_TILE;
            core.ribbon(from, to, sides[i], sides[next], CORE_HALF * width, CORE_HALF * width, u, u + 1F / CORE_TILE,
                    GlowDraw.color(palette.core(), CORE_ALPHA * bright[i] * swellA), GlowDraw.color(palette.core(), CORE_ALPHA * bright[next] * swellB));
        }

        int moteCount = Math.clamp(Math.round(around / MOTE_SPACING), 1, scale.mostMotes());
        for (int mote = 0; mote < moteCount; mote++)
        {
            float head = (mote + GlowDraw.hash(seed, mote, 1) * MOTE_JITTER) * around / moteCount + time * MOTE_SPEED;
            float phase = GlowDraw.hash(seed, mote, 2) * Mth.TWO_PI + time * MOTE_SWAY_SPEED;
            var front = onRing(points, bright, head / around);
            var back = onRing(points, bright, (head - MOTE_TAIL * width) / around);
            if (front == null || back == null || Math.abs(front.at().y - back.at().y) > RING_BREAK)
                continue;
            float lift = (MOTE_LIFT + MOTE_SWAY * Mth.sin(phase)) * width;
            front.at().y += lift;
            back.at().y += lift;
            var side = facingSide(back.at(), front.at(), front.at());
            motes.ribbon(back.at(), front.at(), side, side, MOTE_HALF * width, MOTE_HALF * width, 0, 1,
                    GlowDraw.color(palette.core(), MOTE_ALPHA * back.bright()), GlowDraw.color(palette.core(), MOTE_ALPHA * front.bright()));
        }
    }

    private static float swell(float turns)
    {
        return 1 - SWELL_DIP * (0.5F + 0.5F * Mth.cos(turns * Mth.TWO_PI));
    }

    private static boolean broken(@Nullable Vector3f[] points, int from, int to)
    {
        return points[from] == null || points[to] == null || Math.abs(points[from].y - points[to].y) > RING_BREAK;
    }

    private record OnRing(Vector3f at, float bright)
    {
    }

    /** The place some turns round the ring, or null where the strand is broken there. */
    private static @Nullable OnRing onRing(@Nullable Vector3f[] points, float[] bright, float turns)
    {
        float index = (turns - Mth.floor(turns)) * points.length;
        int from = Math.min((int) index, points.length - 1);
        int to = (from + 1) % points.length;
        if (broken(points, from, to))
            return null;
        float along = index - from;
        return new OnRing(new Vector3f(points[from]).lerp(points[to], along), Mth.lerp(along, bright[from], bright[to]));
    }

    private Vector3f facingSide(Vector3f before, Vector3f after, Vector3f at)
    {
        var side = new Vector3f(after).sub(before);
        if (toViewer == null)
            side.cross(-at.x, -at.y, -at.z);
        else
            side.cross(toViewer);
        return side.lengthSquared() < 1.0E-8F ? new Vector3f(1, 0, 0) : side.normalize();
    }
}
