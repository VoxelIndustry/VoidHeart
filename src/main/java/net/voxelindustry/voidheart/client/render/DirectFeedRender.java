package net.voxelindustry.voidheart.client.render;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.essence.DirectFeed;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.StrandSegments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * Beams from a collector or store straight into a machine it feeds with no relay between, drawn as a relay's are: grown from the source while essence
 * flows, run on into the machine once it stops.
 */
public final class DirectFeedRender
{
    /** Ticks a beam takes to reach the machine, as a relay's strands. */
    private static final int    GROW_TICKS    = 20;
    private static final double DRAW_DISTANCE = 96;

    private record Key(BlockPos source, BlockPos target)
    {
    }

    private static final class Strand
    {
        final StrandSegments segments = new StrandSegments(GROW_TICKS);
        EssenceType aspect;
        boolean     flowing;

        Strand(EssenceType aspect)
        {
            this.aspect = aspect;
        }
    }

    private static final Map<Key, Strand> STRANDS = new HashMap<>();
    private static ClientLevel lastLevel;

    private DirectFeedRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(DirectFeed.FlowsPayload.TYPE, (payload, context) -> receive(payload));
        ClientTickEvents.END_CLIENT_TICK.register(DirectFeedRender::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(DirectFeedRender::collectSubmits);
    }

    private static void receive(DirectFeed.FlowsPayload payload)
    {
        // The first flows of a new level can come before the tick notices the change, and must not be cleared by it
        forgetOtherLevel(Minecraft.getInstance());
        var flowing = new HashSet<Key>();
        for (var flow : payload.flows())
        {
            var key = new Key(flow.source(), flow.target());
            var aspect = EssenceRegistry.ESSENCE_REGISTRY.getValue(flow.aspect());
            var strand = STRANDS.computeIfAbsent(key, ignored -> new Strand(aspect));
            strand.aspect = aspect;
            strand.flowing = true;
            flowing.add(key);
        }
        STRANDS.forEach((key, strand) ->
        {
            if (!flowing.contains(key))
                strand.flowing = false;
        });
    }

    private static void tick(Minecraft minecraft)
    {
        forgetOtherLevel(minecraft);
        if (minecraft.level == null || minecraft.isPaused())
            return;

        STRANDS.values().removeIf(strand -> !strand.segments.tick(strand.flowing));
    }

    /**
     * What was drawn in another level, or before leaving the world, has nothing to do with this one.
     */
    private static void forgetOtherLevel(Minecraft minecraft)
    {
        if (minecraft.level != lastLevel)
        {
            STRANDS.clear();
            lastLevel = minecraft.level;
        }
    }

    /**
     * How many beams are drawn or fading now, for tests.
     */
    public static int strandCount()
    {
        return STRANDS.size();
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || STRANDS.isEmpty())
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;

        var beams = new ArrayList<RelayBeamRender.Beam>();
        STRANDS.forEach((key, strand) ->
        {
            var source = key.source();
            if (Vec3.atCenterOf(source).distanceToSqr(camera) > DRAW_DISTANCE * DRAW_DISTANCE || !level.isLoaded(source) || !level.isLoaded(key.target()))
                return;
            // Moved from the source's corner to the camera in double, so the beam holds still far from the world origin
            var offset = new Vec3(source.getX() - camera.x, source.getY() - camera.y, source.getZ() - camera.z);
            for (var segment : strand.segments.segments(partialTicks))
            {
                var local = RavenousRelayRender.toward(level, source, RavenousRelayRender.inset(level, source), key.target(), segment,
                        VoidBeamRender.aspectColor(strand.aspect), partialTicks);
                beams.add(new RelayBeamRender.Beam(local.source().add(offset), local.target().add(offset), local.tail(), local.head(), local.live(),
                        local.color(), local.intake()));
            }
        });
        if (beams.isEmpty())
            return;

        float time = GameClock.looping(level.getGameTime(), partialTicks);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.beaconBeam(VoidBeamRender.VEIL_TEXTURE, true), (pose, buffer) ->
        {
            for (var beam : beams)
                RelayBeamRender.render(pose, buffer, beam, time);
        });
    }
}
