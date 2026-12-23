package net.voxelindustry.voidheart.client;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;
import net.voxelindustry.voidheart.mixin.client.KleinDimPostChainAccessor;
import net.voxelindustry.voidheart.mixin.client.KleinDimPostPassAccessor;
import org.lwjgl.system.MemoryStack;

import java.util.logging.Level;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Near a singing crystal the view swims: one pass over the finished frame, see {@code singing_blur.fsh}, that smears it in a slow circle and doubles
 * it faintly, as strongly as {@link SingingSway} says. It runs only while the song takes the player, and not under Iris.
 */
public final class SingingBlur
{
    private static final Identifier CHAIN = Identifier.fromNamespaceAndPath(MODID, "singing_blur");
    private static final String UNIFORMS = "SingingBlur";
    private static final int UNIFORM_SIZE = 16;

    private static boolean failed;
    private static float lastBlur;

    private SingingBlur()
    {
    }

    /** How blurred the last frame was, for game tests. */
    public static float lastBlur()
    {
        return lastBlur;
    }

    public static void apply(GameRenderer renderer, GraphicsResourceAllocator pool)
    {
        lastBlur = 0;
        var minecraft = Minecraft.getInstance();
        if (failed || minecraft.level == null || IrisCompat.useIris() || !SingingSway.isSwaying())
            return;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float blur = SingingSway.strength(partialTick);
        if (blur <= 0)
            return;

        try
        {
            var chain = minecraft.getShaderManager().getPostChain(CHAIN, LevelTargetBundle.MAIN_TARGETS);
            if (chain == null)
                return;
            float time = GameClock.looping(minecraft.level.getGameTime(), partialTick) / 20F;
            setUniforms(chain, blur, time);
            chain.process(renderer.mainRenderTarget(), pool);
            lastBlur = blur;
        }
        catch (RuntimeException e)
        {
            failed = true;
            VoidHeart.LOGGER.log(Level.WARNING, "Could not blur the view near a singing crystal", e);
        }
    }

    private static void setUniforms(PostChain chain, float blur, float time)
    {
        for (var pass : ((KleinDimPostChainAccessor) chain).voidheart$passes())
        {
            var uniforms = ((KleinDimPostPassAccessor) pass).voidheart$customUniforms();
            if (!uniforms.containsKey(UNIFORMS))
                continue;
            try (var stack = MemoryStack.stackPush())
            {
                var data = Std140Builder.onStack(stack, UNIFORM_SIZE).putVec4(blur, time, 0, 0).get();
                var old = uniforms.put(UNIFORMS, RenderSystem.getDevice().createBuffer(() -> "Singing blur", GpuBuffer.USAGE_UNIFORM, data));
                if (old != null)
                    old.close();
            }
        }
    }
}
