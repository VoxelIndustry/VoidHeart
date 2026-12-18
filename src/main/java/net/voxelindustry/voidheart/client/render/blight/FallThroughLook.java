package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.blight.BlightBalance;
import net.voxelindustry.voidheart.common.content.blight.FallThrough;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Fall Through as it is seen, direction "dropped through": a flat disc of the hole's black opening under its thrower's feet and closing over where they
 * stood; on the thrower's own screen, black rising from below as they fall in, a few pale glints streaming up past them, then a ragged circle opening
 * from the middle on where they came out; and the broken ring the hole's burst runs out over the ground, see {@link #ring}. The hole's own shrinking is
 * {@link HoleLook}'s, cut short.
 * <p>
 * The screen begins as the click is sent, so the cut to the far side happens behind the black, and opens once the server's word has come or after a
 * while without it. The black is flat steps of ink, never a soft fade, and the circle and edge are stepped in pixel blocks.
 */
public final class FallThroughLook
{
    private static final RenderType BODY = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/hole_body.png"));
    private static final RenderType RIM  = VoidHeartRenderTypes.radiant(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/hole_rim.png"));
    private static final Identifier BAND = Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/fall_band.png");
    private static final RenderType RING_DARK = VoidHeartRenderTypes.tint(BAND);
    private static final RenderType RING_PALE = VoidHeartRenderTypes.radiant(BAND);

    /** Ticks after a refused fall before this client begins another on its own, so holding use doesn't keep beginning one. */
    private static final int   REFUSED_WAIT = 20;
    private static final int   INK          = 0x07050B;
    private static final int   PALE         = 0xD9C8FF;

    // Where its thrower fell from
    /** Across the disc at its widest, in blocks, and the ticks it takes to open and to close. */
    private static final float DISC_ACROSS  = 1.2F;
    private static final float DISC_OPEN    = 2;
    private static final float DISC_CLOSE   = 4;
    /** A tenth of a pixel over the ground it lies on. */
    private static final float DISC_LIFT    = 1F / 160;
    private static final float DISC_RIM_ALPHA = 0.85F;

    // The thrower's screen
    /** Ticks the black takes to rise, holds at least, and the circle takes to open. */
    private static final float RISE         = 2;
    private static final float HOLD         = 2;
    private static final float OPEN         = 4;
    /** Ticks past the rise and hold the black waits for the server's word before it opens anyway. */
    private static final int   WAIT_MOST    = 8;
    /** One pixel block, in GUI pixels: every edge and glint is stepped in these. */
    private static final int   PIXEL        = 2;
    /** How wide each column of the rising edge is, and how far one may stand above the rest, in GUI pixels. */
    private static final int   COLUMN       = 4;
    private static final int   EDGE_JAG     = 8;
    /** The thinner ink just above the rising edge: its height in GUI pixels and its alpha. */
    private static final int   EDGE_STEP    = 4;
    private static final float EDGE_STEP_ALPHA = 0.55F;
    private static final int   GLINTS       = 10;
    /** Ticks a glint takes to cross the screen, the quickest and slowest. */
    private static final float GLINT_FASTEST = 3;
    private static final float GLINT_SLOWEST = 6;
    private static final float GLINT_ALPHA  = 0.9F;
    /** The circle's rim, from the black inward: a bright step, then a faint one, each so many GUI pixels wide. */
    private static final int   RIM_BRIGHT   = 2;
    private static final int   RIM_FAINT    = 2;
    private static final float RIM_BRIGHT_ALPHA = 0.9F;
    private static final float RIM_FAINT_ALPHA  = 0.4F;
    /** How far a row of the circle's edge may stand in or out, in GUI pixels, once it is wide enough to bear it. */
    private static final int   OPEN_JAG     = 6;
    /** How many lobes the circle's edge tears in, and the rising front's width of one, in GUI pixels. */
    private static final int   OPEN_LOBES   = 14;
    private static final int   EDGE_LOBE    = 28;

    // The ring the burst leaves
    /** Its radius as it starts and at its widest, in blocks. */
    private static final float RING_FROM    = 0.3F;
    private static final float RING_TO      = 5;
    private static final int   RING_SEGMENTS = 48;
    /** The share of the ring missing, in runs of two segments. */
    private static final float RING_GAP     = 0.3F;
    /** The pale leading edge and the ink band behind it, in block pixels. */
    private static final float RING_EDGE    = 2F / 16;
    private static final float RING_BAND    = 4F / 16;
    private static final float RING_LIFT    = 1F / 160;
    /** The alpha steps it fades through, and the share of its run each one ends at. */
    private static final float[] RING_STEPS = { 1, 0.6F, 0.3F };
    private static final float[] RING_STEP_ENDS = { 0.5F, 0.8F, 1 };

    /** Where throwers fell from, seen by this client, with when it heard. */
    private static final List<Departure> DEPARTURES = new ArrayList<>();

    /** Ticks since this client's own fall began, or -1 while none is shown, and the tick the server's word came, or -1 before it. */
    private static int screenTicks = -1;
    private static int heardAt     = -1;
    private static int seed;
    private static int heard;
    /** An age the screen is held at for a test's capture, or -1 to show the live fall. */
    private static float heldAge = -1;
    /** Game time this client's last fall was refused at, before which it doesn't begin another on its own. */
    private static long refusedAt = Long.MIN_VALUE;

    private record Departure(Vec3 from, long heard)
    {
    }

    private FallThroughLook()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(FallThrough.Fell.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            var player = context.client().player;
            if (level == null)
                return;
            seen(payload.from());
            if (player != null && payload.thrower() == player.getId())
            {
                if (screenTicks < 0)
                    falling();
                heardAt = screenTicks;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(FallThrough.Refused.TYPE, (payload, context) -> refused(context.client().level));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
        {
            DEPARTURES.clear();
            screenTicks = -1;
            heldAge = -1;
            refusedAt = Long.MIN_VALUE;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            if (client.level == null)
            {
                DEPARTURES.clear();
                screenTicks = -1;
                return;
            }
            long now = client.level.getGameTime();
            DEPARTURES.removeIf(departure -> now - departure.heard() > DISC_OPEN + DISC_CLOSE + 1);
            if (screenTicks >= 0 && ++screenTicks > openAt() + OPEN)
                screenTicks = -1;
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(FallThroughLook::collectSubmits);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(MODID, "fall_through"), FallThroughLook::extract);
    }

    /** This client's player has asked to fall through: the black starts rising now, ahead of the server's word. */
    public static void falling()
    {
        screenTicks = 0;
        heardAt = -1;
        seed = (int) Util.getNanos();
    }

    /** The server found no room for this client's player in the hole: the fall it began stops, and it waits a moment before beginning another. */
    private static void refused(@Nullable ClientLevel level)
    {
        if (heardAt < 0)
            screenTicks = -1;
        if (level != null)
            refusedAt = level.getGameTime();
    }

    /** Whether this client may begin a fall before the server's word, not having been refused just now. */
    public static boolean mayFall(Level level)
    {
        long since = level.getGameTime() - refusedAt;
        return since < 0 || since >= REFUSED_WAIT;
    }

    /** Someone fell through from here: the ground opens and closes over where they stood. */
    public static void seen(Vec3 from)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        DEPARTURES.add(new Departure(from, level.getGameTime()));
        heard++;
    }

    /** How many falls this client has seen begin, for tests. */
    public static int heard()
    {
        return heard;
    }

    /** How far the circle has opened on this client's own fall, from 0 to 1, or 0 while it hasn't started, for tests. */
    public static float opening()
    {
        return screenTicks < 0 ? 0 : Mth.clamp((screenTicks - openAt()) / OPEN, 0, 1);
    }

    /** Holds the thrower's screen at an age of the last fall, ticks from its start, for a test to capture; -1 lets go. */
    public static void holdAt(float age)
    {
        heldAge = age;
    }

    /** The tick the last fall's circle started opening, for tests. */
    public static float openedAt()
    {
        return openAt();
    }

    /** Whether this client's own fall is on its screen, for tests. */
    public static boolean onScreen()
    {
        return screenTicks >= 0;
    }

    /**
     * The tick the circle starts opening: after the rise and hold, once the server has answered and the hole has burst, so what it held is already
     * thrown clear of the thrower, or after waiting long enough without.
     */
    private static float openAt()
    {
        if (heardAt < 0)
            return RISE + HOLD + WAIT_MOST;
        return Math.max(RISE + HOLD, heardAt + BlightBalance.FALL_THROUGH_COLLAPSE_TICKS + 1);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || DEPARTURES.isEmpty())
            return;
        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;
        var collector = context.submitNodeCollector();
        var poseStack = context.poseStack();
        for (var departure : DEPARTURES)
        {
            float age = level.getGameTime() - departure.heard() + partialTicks;
            float open = age < DISC_OPEN ? 1 - Mth.square(1 - age / DISC_OPEN) : 1 - (age - DISC_OPEN) / DISC_CLOSE;
            if (open <= 0.01F)
                continue;
            float half = DISC_ACROSS / 2 * open;
            var at = departure.from().add(0, DISC_LIFT, 0).subtract(camera);
            var along = new Vector3f(half, 0, 0);
            var across = new Vector3f(0, 0, half);
            collector.submitCustomGeometry(poseStack, BODY, (pose, buffer) -> HoleLook.quad(pose, buffer, at, along, across, 0xFFFFFFFF));
            collector.submitCustomGeometry(poseStack, RIM, (pose, buffer) -> HoleLook.quad(pose, buffer, at, along, across,
                    ARGB.color((int) (255 * DISC_RIM_ALPHA), PALE)));
        }
    }

    /**
     * The broken ring the hole's burst runs out over the ground, flat, its pale edge leading and a band of ink behind it, fading in steps.
     *
     * @param ground the middle of the ground under the hole, from the pose's origin
     * @param age    ticks since the burst
     * @param seed   the same for one burst, so its gaps hold
     */
    public static void ring(PoseStack poseStack, SubmitNodeCollector collector, Vec3 ground, float age, int seed)
    {
        float t = age / BlightBalance.FALL_THROUGH_RING_TICKS;
        if (t >= 1)
            return;
        float step = RING_STEPS[RING_STEPS.length - 1];
        for (int i = 0; i < RING_STEP_ENDS.length; i++)
            if (t < RING_STEP_ENDS[i])
            {
                step = RING_STEPS[i];
                break;
            }
        float radius = Mth.lerp(1 - Mth.square(1 - t), RING_FROM, RING_TO);
        float alpha = step;
        collector.submitCustomGeometry(poseStack, RING_DARK, (pose, buffer) ->
                band(pose, buffer, ground, radius - RING_EDGE - RING_BAND, radius - RING_EDGE, seed, ARGB.color((int) (255 * alpha), INK)));
        collector.submitCustomGeometry(poseStack, RING_PALE, (pose, buffer) ->
                band(pose, buffer, ground, radius - RING_EDGE, radius, seed, ARGB.color((int) (255 * alpha), PALE)));
    }

    private static void band(PoseStack.Pose pose, VertexConsumer buffer, Vec3 ground, float inner, float outer, int seed, int color)
    {
        if (outer <= 0)
            return;
        inner = Math.max(0, inner);
        float x = (float) ground.x, y = (float) ground.y + RING_LIFT, z = (float) ground.z;
        for (int i = 0; i < RING_SEGMENTS; i++)
        {
            if (random(seed, i / 2) < RING_GAP)
                continue;
            float from = Mth.TWO_PI * i / RING_SEGMENTS;
            float to = Mth.TWO_PI * (i + 1) / RING_SEGMENTS;
            float c0 = Mth.cos(from), s0 = Mth.sin(from), c1 = Mth.cos(to), s1 = Mth.sin(to);
            vertex(pose, buffer, x + c0 * inner, y, z + s0 * inner, 0, 1, color);
            vertex(pose, buffer, x + c0 * outer, y, z + s0 * outer, 0, 0, color);
            vertex(pose, buffer, x + c1 * outer, y, z + s1 * outer, 1, 0, color);
            vertex(pose, buffer, x + c1 * inner, y, z + s1 * inner, 1, 1, color);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        if (screenTicks < 0 && heldAge < 0)
            return;
        float age = heldAge >= 0 ? heldAge : screenTicks + delta.getGameTimeDeltaPartialTick(false);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int ink = ARGB.opaque(INK);
        float openAt = openAt();

        if (age < RISE)
        {
            // Falling in: the ink rises from the bottom, quicker as it goes, each column's edge standing a little above or below the rest
            float risen = Mth.square(age / RISE);
            int edge = height - Math.round(risen * (height + EDGE_JAG + EDGE_STEP));
            int thin = ARGB.color((int) (255 * EDGE_STEP_ALPHA), INK);
            for (int column = 0; column * COLUMN < width; column++)
            {
                int lobesAcross = Math.max(1, width / EDGE_LOBE + 1);
                float wave = (lobes(Mth.TWO_PI * column * COLUMN / (EDGE_LOBE * lobesAcross), lobesAcross, 600) + 1) / 2;
                int top = snap(edge + Math.round(wave * EDGE_JAG) + (random(seed, column) < 0.25F ? PIXEL : 0));
                int left = column * COLUMN;
                int right = Math.min(width, left + COLUMN);
                if (top < height)
                    graphics.fill(left, Math.max(0, top), right, height, ink);
                if (top - EDGE_STEP < height && top > 0)
                    graphics.fill(left, Math.max(0, top - EDGE_STEP), right, Math.min(height, top), thin);
            }
            glints(graphics, age, width, height, edge);
            return;
        }
        if (age < openAt)
        {
            graphics.fill(0, 0, width, height, ink);
            glints(graphics, age, width, height, 0);
            return;
        }
        circle(graphics, Mth.clamp((age - openAt) / OPEN, 0, 1), width, height, ink);
    }

    /** A few pale glints streaming up past the falling thrower, only over the ink. */
    private static void glints(GuiGraphicsExtractor graphics, float age, int width, int height, int inkFrom)
    {
        int color = ARGB.color((int) (255 * GLINT_ALPHA), PALE);
        for (int i = 0; i < GLINTS; i++)
        {
            float crossing = Mth.lerp(random(seed, 100 + i), GLINT_FASTEST, GLINT_SLOWEST);
            float travelled = (age / crossing + random(seed, 200 + i)) % 1;
            int y = snap(Math.round(height * (1.2F - travelled * 1.4F)));
            int x = snap(Math.round(random(seed, 300 + i) * (width - PIXEL)));
            // A quicker glint is drawn as a short streak, a slower one as a speck
            int tall = crossing < (GLINT_FASTEST + GLINT_SLOWEST) / 2 ? PIXEL * 3 : PIXEL;
            if (y < inkFrom || y + tall > height || y < 0)
                continue;
            graphics.fill(x, y, x + PIXEL, y + tall, color);
        }
    }

    /** Coming out: the ink opens from the middle as a ragged circle, a bright step, then a faint one at its edge. */
    private static void circle(GuiGraphicsExtractor graphics, float t, int width, int height, int ink)
    {
        float centerX = width / 2F;
        float centerY = height / 2F;
        float most = (float) Math.sqrt(centerX * centerX + centerY * centerY) + RIM_BRIGHT + RIM_FAINT + OPEN_JAG;
        // Even, so the view comes back over the whole opening rather than all at its start
        float radius = most * t;
        float jag = OPEN_JAG * Math.min(1, radius / (OPEN_JAG * 4));
        int bright = ARGB.color((int) (255 * RIM_BRIGHT_ALPHA), PALE);
        int faint = ARGB.color((int) (255 * RIM_FAINT_ALPHA), PALE);
        for (int row = 0; row * PIXEL < height; row++)
        {
            int top = row * PIXEL;
            int bottom = Math.min(height, top + PIXEL);
            float dy = top + PIXEL / 2F - centerY;
            // Each side's edge wanders with the angle round the circle, so it tears in lobes rather than row by row
            float across = Math.max(0, halfWidth(radius, dy));
            int leftInk = 0, rightInk = width;
            for (int side = -1; side <= 1; side += 2)
            {
                float edge = radius + jag * lobes((float) Mth.atan2(dy, side * across), OPEN_LOBES, 500);
                float clear = halfWidth(edge, dy);
                float faintTo = halfWidth(edge + RIM_FAINT, dy);
                float brightTo = halfWidth(edge + RIM_FAINT + RIM_BRIGHT, dy);
                int inkTo = brightTo < 0 ? Math.round(centerX) : snap(Math.round(centerX + side * brightTo));
                if (side < 0)
                    leftInk = inkTo;
                else
                    rightInk = inkTo;
                band(graphics, top, bottom, centerX, side, brightTo, faintTo, bright);
                band(graphics, top, bottom, centerX, side, faintTo, clear, faint);
            }
            if (leftInk >= rightInk)
                graphics.fill(0, top, width, bottom, ink);
            else
            {
                if (leftInk > 0)
                    graphics.fill(0, top, leftInk, bottom, ink);
                if (rightInk < width)
                    graphics.fill(rightInk, top, width, bottom, ink);
            }
        }
    }

    /** Fills one side of a row between two half widths, out to the middle where the inner one misses the row. */
    private static void band(GuiGraphicsExtractor graphics, int top, int bottom, float centerX, int side, float outer, float inner, int color)
    {
        if (outer < 0)
            return;
        int from = snap(Math.round(centerX + side * outer));
        int to = inner < 0 ? Math.round(centerX) : snap(Math.round(centerX + side * inner));
        if (from != to)
            graphics.fill(Math.min(from, to), top, Math.max(from, to), bottom, color);
    }

    /** Smooth noise from -1 to 1 along a loop, in so many lobes: one value at each lobe, eased between. */
    private static float lobes(float angle, int count, int salt)
    {
        float at = (angle / Mth.TWO_PI % 1 + 1) % 1 * count;
        int lobe = (int) at;
        float f = at - lobe;
        float eased = f * f * (3 - 2 * f);
        return Mth.lerp(eased, random(seed, salt + lobe % count), random(seed, salt + (lobe + 1) % count)) * 2 - 1;
    }

    /** Half the width of a circle of this radius at this height from its middle, or -1 where the row misses it. */
    private static float halfWidth(float radius, float dy)
    {
        float squared = radius * radius - dy * dy;
        return radius <= 0 || squared <= 0 ? -1 : (float) Math.sqrt(squared);
    }

    private static int snap(int value)
    {
        return Math.floorDiv(value, PIXEL) * PIXEL;
    }

    private static float random(int seed, int salt)
    {
        int hash = seed * 0x9E3779B1 + salt * 0x85EBCA6B;
        hash ^= hash >>> 15;
        hash *= 0x2C1B3C6D;
        hash ^= hash >>> 12;
        return (hash & 0xFFFFFF) / (float) 0x1000000;
    }
}
