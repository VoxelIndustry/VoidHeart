package net.voxelindustry.voidheart.client.render;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.curse.OmenCurse;
import net.voxelindustry.voidheart.client.curse.RaptureCurse;
import net.voxelindustry.voidheart.client.curse.RaptureMass;
import net.voxelindustry.voidheart.client.render.door.DoorGuiseRender;
import net.voxelindustry.voidheart.client.render.energy.fissure.FissureRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.ley_taint.LeyTaintRenderTypes;
import net.voxelindustry.voidheart.client.render.invasion.BreachTearRender;
import net.voxelindustry.voidheart.client.render.invasion.KeepTearRender;
import net.voxelindustry.voidheart.client.render.invasion.SkyTentacleRender;
import net.voxelindustry.voidheart.client.render.oculus.OculusHologramPipeline;
import net.voxelindustry.voidheart.client.render.palatine.HorizonPipeline;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceRender;
import net.voxelindustry.voidheart.client.render.shores.TideRender;
import net.voxelindustry.voidheart.client.secondheart.HeartDissolve;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Has the game compile the mod's pipelines as it loads its resources. One it isn't told of is compiled the first time it is drawn, which stalls that
 * frame and, on Windows, can crash the JVM in the middle of play (JDK-8394484). The passes of the mod's post effects aren't covered: the game builds
 * those pipelines itself the first time an effect is asked for.
 */
public final class VoidHeartPipelines
{
    /** Every class holding a pipeline, loaded by {@link #init} so that all are registered before the first resource load. */
    private static final List<Class<?>> HOLDERS = List.of(
            VoidHeartRenderTypes.class,
            OmenCurse.class,
            RaptureCurse.class,
            RaptureMass.class,
            DoorGuiseRender.class,
            FissureRenderTypes.class,
            LeyTaintRenderTypes.class,
            BreachTearRender.class,
            KeepTearRender.class,
            SkyTentacleRender.class,
            OculusHologramPipeline.class,
            net.voxelindustry.voidheart.client.render.conquest.WarPipelines.class,
            net.voxelindustry.voidheart.client.render.conquest.portal.GatePipelines.class,
            net.voxelindustry.voidheart.client.render.conquest.last.HallPipelines.class,
            HorizonPipeline.class,
            PortalSurfaceRender.class,
            TideRender.class,
            HeartDissolve.class);

    private static final Map<Identifier, RenderPipeline> REGISTERED = new LinkedHashMap<>();

    private VoidHeartPipelines()
    {
    }

    public static void init()
    {
        for (var holder : HOLDERS)
        {
            try
            {
                Class.forName(holder.getName(), true, holder.getClassLoader());
            }
            catch (ClassNotFoundException e)
            {
                throw new IllegalStateException(e);
            }
        }
    }

    /**
     * Registered as optional: a shader that won't compile is logged and only throws once it is drawn, where a required one would fail the whole
     * resource load.
     */
    public static RenderPipeline register(RenderPipeline pipeline)
    {
        // The game keeps one pipeline per location, so a second would silently take the first's place
        if (REGISTERED.putIfAbsent(pipeline.getLocation(), pipeline) != null)
            throw new IllegalStateException("Two pipelines at " + pipeline.getLocation());
        return RenderPipelines.registerOptional(pipeline);
    }

    public static OitPipelineSet registerOit(OitPipelineSet pipelines)
    {
        register(pipelines.depthBoundsPipeline());
        register(pipelines.transmittancePipeline());
        register(pipelines.accumulatePipeline());
        return pipelines;
    }

    public static List<RenderPipeline> registered()
    {
        return List.copyOf(REGISTERED.values());
    }
}
