package net.voxelindustry.voidheart.client.render;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.rune.ComplexRender;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPayloads;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a rehearsal shows in the world besides the ghost of the rune: the blocks its target glyph would act on, outlined, and rings on the ground for how near
 * a creature must come to wake it and how far it acts, and each rune firing on a loop, drawn by {@link RehearsalFiring}. The screen's edges are shaded and a
 * line at the top says how to end it.
 */
public final class RehearsalRender
{
    private static final int   SEGMENTS       = 56;
    private static final float RING_WIDTH     = 0.03F;
    private static final float OUTLINE_WIDTH  = 0.025F;
    private static final double INFLATE       = 0.03;
    private static final double RING_LIFT     = 0.05;
    private static final int   WAKES_ALPHA    = 110;
    private static final int   ACTS_ALPHA     = 200;
    private static final int   REACHED_LOW    = 120;
    private static final int   REACHED_HIGH   = 230;
    private static final float PULSE_RATE     = 0.2F;
    // A deep violet, not black, so the bands still read over dark ground as well as over grass and sky
    private static final int   SHADE          = 0xC8140A20;
    private static final int   CAPTION_COLOR  = 0xFFE6DDF5;
    private static final int   HINT_COLOR     = 0xFFA899BC;
    private static final float SHADE_PART     = 0.18F;
    // The edge of each band is solid before it fades, or it melts into whatever the world shows behind it
    private static final float SHADE_SOLID    = 0.4F;
    private static final int   CAPTION_X      = 8;
    private static final int   CAPTION_LEAST  = 120;
    private static final int   CAPTION_CLEAR  = 64;

    private static boolean                       active;
    private static List<BlockPos>                reached = List.of();
    private static List<RuneRehearsals.Mark>     marks   = List.of();
    private static int                           reachedRgb = 0xFFFFFF;
    private static int                           secondsLeft;
    private static boolean                       aimed;
    private static boolean                       refused;
    private static List<RuneRehearsals.Fire>     fires   = List.of();
    private static @Nullable LaidComplex         ghost;
    private static long                          loopStart;
    private static int                           loop    = RuneRehearsals.LOOP_LEAST;

    private RehearsalRender()
    {
    }

    public static void receive(RuneRehearsals.Shown payload)
    {
        active = true;
        reached = payload.reached();
        marks = payload.marks();
        secondsLeft = payload.secondsLeft();
        aimed = payload.complex().isPresent();
        refused = payload.refused();
        reachedRgb = marks.isEmpty() ? 0xFFFFFF : marks.getFirst().rgb();
        // The same runes on the same face keep their loop going, since the server sends what is aimed at again now and then; anything else starts it over
        if (!payload.fires().equals(fires))
        {
            fires = payload.fires();
            var level = Minecraft.getInstance().level;
            loopStart = level == null ? 0 : level.getGameTime();
            loop = RuneRehearsals.loopTicks(fires);
        }
        if (payload.complex().isPresent())
        {
            ghost = payload.complex().get();
            ComplexRender.receive(new ComplexPayloads.Ghost(ghost, payload.refused()));
        }
        else
            forgetOwnGhost();
    }

    public static void receive(RuneRehearsals.End payload)
    {
        stop();
    }

    public static void stop()
    {
        if (active)
            forgetOwnGhost();
        active = false;
        reached = List.of();
        marks = List.of();
        fires = List.of();
    }

    /** Takes away the ghost the rehearsal put up, and no other: one a face rune or a complex being graved has put up since stays. */
    private static void forgetOwnGhost()
    {
        if (ghost != null)
            ComplexRender.forgetGhost(ghost);
        ghost = null;
    }

    public static boolean active()
    {
        return active;
    }

    /** What the last word from the server showed, for tests. */
    public static boolean aimed()
    {
        return aimed;
    }

    public static boolean refused()
    {
        return refused;
    }

    public static List<BlockPos> reached()
    {
        return reached;
    }

    public static List<RuneRehearsals.Mark> marks()
    {
        return marks;
    }

    public static List<RuneRehearsals.Fire> fires()
    {
        return fires;
    }

    /** How far into its loop the firing is, in ticks, for tests that time a shot. */
    public static float loopTick()
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return 0;
        return loopTick(minecraft.level.getGameTime(), minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    private static float loopTick(long gameTime, float partial)
    {
        return GameClock.looping(gameTime - loopStart, partial, loop);
    }

    /** Leaving the world ends it on the client, whatever the server last said. */
    public static void tick(Minecraft minecraft)
    {
        if (active && minecraft.level == null)
            stop();
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        if (!active || reached.isEmpty() && marks.isEmpty() && fires.isEmpty())
            return;
        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float time = GameClock.looping(levelState.gameTime, levelState.worldPartialTicks);
        int pulse = Math.round(Mth.lerp(0.5F + 0.5F * Mth.sin(time * PULSE_RATE), REACHED_LOW, REACHED_HIGH));
        var blocks = List.copyOf(reached);
        var rings = List.copyOf(marks);
        var firing = List.copyOf(fires);
        float tick = loopTick(levelState.gameTime, levelState.worldPartialTicks);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW_THROUGH, (pose, buffer) ->
        {
            for (var pos : blocks)
            {
                // Each block flares white as its rune's form strikes it, then settles back to its pulse
                float flash = RehearsalFiring.flash(firing, pos, tick);
                int color = ARGB.color(Math.round(Mth.lerp(flash, pulse, 255)), ARGB.srgbLerp(flash, 0xFF000000 | reachedRgb, 0xFFFFFFFF));
                RelayLinkPreviewRender.outline(pose, buffer, new AABB(pos).inflate(INFLATE), camera, color, OUTLINE_WIDTH);
            }
            for (var mark : rings)
            {
                boolean wakes = mark.kind() == RuneRehearsals.WAKES;
                int color = ARGB.color(wakes ? WAKES_ALPHA : ACTS_ALPHA, mark.rgb());
                // Where a Touch, Bolt or Beam gathers items: a box, not a ring
                if (mark.kind() == RuneRehearsals.ROOM)
                {
                    var size = mark.size();
                    RelayLinkPreviewRender.outline(pose, buffer, AABB.ofSize(mark.centre(), size.x, size.y, size.z), camera, color, OUTLINE_WIDTH);
                    continue;
                }
                var centre = mark.centre().add(0, RING_LIFT, 0);
                for (int i = 0; i < SEGMENTS; i++)
                {
                    // Where a creature wakes it is drawn in dashes, where it acts in a whole line
                    if (wakes && (i & 1) == 1)
                        continue;
                    RelayLinkPreviewRender.ribbon(pose, buffer, around(centre, mark.radius(), i), around(centre, mark.radius(), i + 1), camera, RING_WIDTH, color);
                }
            }
        });
        if (!firing.isEmpty())
            RehearsalFiring.submit(context.poseStack(), context.submitNodeCollector(), firing, tick, camera, levelState.cameraRenderState.orientation);
    }

    private static Vec3 around(Vec3 centre, float radius, int segment)
    {
        double angle = segment * Math.PI * 2 / SEGMENTS;
        return centre.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    public static void extractHud(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        if (!active)
            return;
        var minecraft = Minecraft.getInstance();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int band = Math.round(height * SHADE_PART);
        int solid = Math.round(band * SHADE_SOLID);
        graphics.fill(0, 0, width, solid, SHADE);
        graphics.fillGradient(0, solid, width, band, SHADE, 0);
        graphics.fillGradient(0, height - band, width, height - solid, 0, SHADE);
        graphics.fill(0, height - solid, width, height, SHADE);

        var font = minecraft.font;
        var caption = Component.translatable(MODID + (aimed ? ".rune_rehearsal.aimed" : ".rune_rehearsal.aim"));
        var hint = Component.translatable(MODID + ".rune_rehearsal.hint", secondsLeft);
        // At the top left and wrapped short of the middle, since the top's middle is where block overlays such as Jade's name what is looked at
        int wrap = Math.max(CAPTION_LEAST, width / 2 - CAPTION_CLEAR);
        int y = 8;
        for (var line : font.split(caption, wrap))
        {
            graphics.text(font, line, CAPTION_X, y, CAPTION_COLOR, true);
            y += font.lineHeight;
        }
        y += 2;
        for (var line : font.split(hint, wrap))
        {
            graphics.text(font, line, CAPTION_X, y, HINT_COLOR, true);
            y += font.lineHeight;
        }
    }
}
