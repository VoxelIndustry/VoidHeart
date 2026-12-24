package net.voxelindustry.voidheart.client.render.invasion;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.curse.RaptureMass;
import net.voxelindustry.voidheart.client.curse.sky.CurseSkyUniform;
import net.voxelindustry.voidheart.client.curse.sky.SkyFrame;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachSkies;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The rift a calling breach opens over its region: the rapture's tear, the same mass of meat and bone forcing its way through, the painted gullet behind
 * it and the eye far down it ({@link RaptureMass}), placed high over the breach rather than overhead, so it is seen from all round. It opens over two
 * minutes from when this client sees the call, and stands whole for a breach already calling when the client first hears of it. Drawn in the sky pass
 * ({@code MixinSkyRendererCurse}) like the curse's, behind everything in the world and so past the reach of its fog. One mass a calling breach, built
 * once from its seed off the render thread.
 */
public final class SkyTearRender
{
    // Its height over the world, a little over forty blocks above the overworld's clouds
    public static final float HEIGHT     = net.voxelindustry.voidheart.common.invasion.InvasionBalance.SKY_TEAR_HEIGHT;
    // How far across the rapture's sheet reaches at its widest, in blocks: the tear opens in its middle
    public static final float SHEET_HALF = 80;
    // How long it takes to open, in ticks
    public static final int OPEN_TICKS = 2 * 60 * 20;
    // How much wider it has torn than the curse's at first, its pupil and the eye's size, as the curse's uniforms take them
    private static final float WIDEN      = 0.05F;
    private static final float PUPIL      = 0.36F;
    private static final float EYE_SIZE   = 0.14F;
    // How far it opens before the eye shows, and in how many steps it comes out of the dark
    private static final float EYE_FROM   = 0.76F;
    private static final float EYE_STEPS  = 5;
    private static final float WRITHE_STEP_TICKS = 3;
    // The rapture's sheet lies this high over its camera, as in its shaders, and reaches this far across it as a share of that
    private static final float SHEET_HEIGHT = 40;
    private static final float SHEET_EXTENT = 1.44F;

    private static final CurseSkyUniform.Writer SKY    = new CurseSkyUniform.Writer("Breach sky UBO");
    private static final RaptureMass.Uniforms   MASSES = new RaptureMass.Uniforms("Breach sky tear UBO");

    // When this client saw each breach start calling, or none for one calling before it knew
    private static final Map<Long, Long>        CALLED_AT = new HashMap<>();
    private static final long                   BEFORE    = Long.MIN_VALUE;
    private static final Set<Long>              BELOW     = new HashSet<>();
    private static final Map<Long, RaptureMass> MASS      = new HashMap<>();
    private static ClientLevel                  seen;

    private record Drawn(RaptureMass mass, GpuBufferSlice uniform)
    {
    }

    private static final List<Drawn> DRAWN = new ArrayList<>();
    private static GpuBufferSlice    sky;

    private SkyTearRender()
    {
    }

    /**
     * How many calling breaches' tears were drawn last frame, for tests.
     */
    public static int drawn()
    {
        return DRAWN.size();
    }

    /**
     * Lets go of the tears' meshes and the level once the client leaves its world, rather than when the sky next draws.
     */
    public static void register()
    {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            forget();
            seen = null;
        }));
    }

    /**
     * Works out this frame's tears and writes their uniforms. Called at the start of the sky pass, with no render pass open.
     */
    public static void prepareSky(SkyRenderState state)
    {
        DRAWN.clear();
        sky = null;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level != seen)
        {
            forget();
            seen = level;
        }
        if (level == null || level.dimension() != Level.OVERWORLD)
            return;

        float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double now = GameClock.exact(level.getGameTime(), partialTicks);
        float time = GameClock.looping(level.getGameTime(), partialTicks);
        var present = new HashSet<Long>();
        var calling = new ArrayList<BreachSkies.Sky>();
        var opens = new ArrayList<Float>();
        for (var breach : BreachSkiesClient.skies())
        {
            present.add(breach.node());
            if (!breach.stage().atLeast(HarvestStage.CALL))
            {
                BELOW.add(breach.node());
                CALLED_AT.remove(breach.node());
                continue;
            }
            long calledAt = CALLED_AT.computeIfAbsent(breach.node(), node -> BELOW.contains(node) ? level.getGameTime() : BEFORE);
            float open = calledAt == BEFORE ? 1 : Mth.clamp((float) ((now - calledAt) / OPEN_TICKS), 0, 1);
            // A cannon's beam draws it shut as it takes it
            float closing = Mth.clamp(breach.tearBeam() / (float) net.voxelindustry.voidheart.common.invasion.InvasionBalance.TEAR_CLOSE_TICKS, 0, 1);
            if (closing >= 1)
                continue;
            calling.add(breach);
            opens.add(open * open * (3 - 2 * open) * (1 - closing));
        }
        CALLED_AT.keySet().retainAll(present);
        BELOW.retainAll(present);
        MASS.entrySet().removeIf(entry ->
        {
            boolean gone = calling.stream().noneMatch(breach -> breach.node() == entry.getKey());
            if (gone)
                entry.getValue().close();
            return gone;
        });
        if (calling.isEmpty())
            return;

        var frame = SkyFrame.of(state, partialTicks);
        sky = SKY.write(frame, time / 20, new Vector4f(), new Vector4f());
        MASSES.beginFrame();
        var camera = minecraft.gameRenderer.mainCamera().position();
        float steps = Mth.floor(time / WRITHE_STEP_TICKS) * WRITHE_STEP_TICKS / 20;
        for (int index = 0; index < calling.size(); index++)
        {
            var breach = calling.get(index);
            float open = opens.get(index);
            var mass = MASS.computeIfAbsent(breach.node(), node -> new RaptureMass(Breach.seedOf(node)));
            if (!mass.upload())
                continue;
            float reveal = Mth.ceil(Mth.clamp((open - EYE_FROM) / (1 - EYE_FROM), 0, 1) * EYE_STEPS) / EYE_STEPS;
            // From the rapture's sheet over the camera to high over the breach, turned its own way
            var place = new Matrix4f()
                    .translate((float) (breach.x() + 0.5 - camera.x), (float) (HEIGHT - camera.y), (float) (breach.z() + 0.5 - camera.z))
                    .scale(SHEET_HALF / (SHEET_EXTENT * SHEET_HEIGHT))
                    .rotateY((float) Math.toRadians(Breach.yawOf(breach.node())))
                    .translate(0, -SHEET_HEIGHT, 0);
            DRAWN.add(new Drawn(mass, MASSES.write(new Vector4f(open, 0, WIDEN, steps), new Vector4f(open, PUPIL, EYE_SIZE, reveal), place)));
        }
    }

    /**
     * Draws this frame's tears, in the sky pass after the sun, moon and stars.
     */
    public static void drawSky(RenderPass renderPass)
    {
        if (sky == null)
            return;
        for (var drawn : DRAWN)
            drawn.mass().draw(renderPass, sky, drawn.uniform());
    }

    private static void forget()
    {
        CALLED_AT.clear();
        BELOW.clear();
        MASS.values().forEach(RaptureMass::close);
        MASS.clear();
        DRAWN.clear();
        sky = null;
    }
}
