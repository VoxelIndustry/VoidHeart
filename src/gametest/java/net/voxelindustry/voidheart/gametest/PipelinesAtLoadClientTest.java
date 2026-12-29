package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;

import java.util.Map;

import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;

/** Every pipeline of the mod's is compiled by a resource load, before anything has drawn it. */
public class PipelinesAtLoadClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        // Reloaded so that nothing an earlier test drew is in the cache
        var reload = context.computeOnClient(minecraft -> minecraft.reloadResourcePacks());
        context.waitFor(minecraft -> reload.isDone() && minecraft.gui.overlay() == null, 2400);

        var missing = context.computeOnClient(minecraft ->
        {
            var compiled = compiled();
            return VoidHeartPipelines.registered().stream().filter(pipeline -> !compiled.containsKey(pipeline)).map(pipeline -> pipeline.getLocation().toString()).toList();
        });
        int registered = VoidHeartPipelines.registered().size();
        expect(registered > 0, "no pipeline is registered");
        expect(missing.isEmpty(), missing.size() + " of " + registered + " pipelines were not compiled at load: " + missing);
        System.out.println("PIPELINES compiled at load: " + registered);
    }

    private static Map<?, ?> compiled()
    {
        try
        {
            var current = RenderSystem.class.getDeclaredField("currentPipelineCache");
            current.setAccessible(true);
            var cache = PipelineCache.class.getDeclaredField("cache");
            cache.setAccessible(true);
            return (Map<?, ?>) cache.get(current.get(null));
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("The game's pipeline cache moved", e);
        }
    }
}
