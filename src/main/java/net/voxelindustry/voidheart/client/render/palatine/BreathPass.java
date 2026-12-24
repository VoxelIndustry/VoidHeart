package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.palatine.PalatineBreathClient;
import net.voxelindustry.voidheart.client.palatine.PalatineFlaresClient;
import net.voxelindustry.voidheart.client.palatine.QuickeningDarkClient;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatineFlares;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;
import net.voxelindustry.voidheart.mixin.client.KleinDimPostChainAccessor;
import net.voxelindustry.voidheart.mixin.client.KleinDimPostPassAccessor;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.util.List;
import java.util.logging.Level;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The halls' breath on the loaded land: one pass over the drawn world before the hand, see {@code palatine_breath.fsh}, brightening the green lines of
 * light where a wave is passing or a flare runs out of a confluence or a fallen shard, and putting them out round a keeper ({@link KeeperShades}) and in the dark at the Seat's foot, found
 * from each pixel's depth. It runs only while any of them lies within the land's reach, never past where the land is wholly fogged,
 * where the horizon breathes in its own shader, and not at all under Iris, whose pipeline replaces vanilla's.
 */
public final class BreathPass
{
    private static final Identifier CHAIN    = Identifier.fromNamespaceAndPath(MODID, "palatine_breath");
    private static final String     UNIFORMS = "PalatineBreath";
    /** The flares' shape, then each one's place and fronts. */
    static final int                FLARES_SIZE  = 16 * (1 + 2 * PalatineFlaresClient.MOST);
    private static final int        UNIFORM_SIZE = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().get() + FLARES_SIZE + KeeperShades.SIZE;

    /** How much of the lines the dark at the Seat's foot puts out. */
    private static final float      LINES_LOST   = 0.88F;

    private static boolean failed;
    /** Where the land was wholly fogged last frame, spherically and cylindrically, as the horizon read it. */
    private static float sphericalEnd;
    private static float cylindricalEnd;
    private static boolean ran;
    private static boolean flaring;
    private static boolean shading;

    private BreathPass()
    {
    }

    /** Where the loaded land is wholly fogged this frame. */
    static void landReach(float spherical, float cylindrical)
    {
        sphericalEnd = spherical;
        cylindricalEnd = cylindrical;
    }

    /** Whether the pass ran on the last frame, for tests. */
    public static boolean ran()
    {
        return ran;
    }

    /** Whether a flare lay within the land's reach on the last frame, for tests. */
    public static boolean flaring()
    {
        return flaring;
    }

    /** Whether a keeper darkened the lines near it on the last frame, for tests. */
    public static boolean shading()
    {
        return shading;
    }

    public static void apply(GameRenderer renderer, GraphicsResourceAllocator pool)
    {
        ran = false;
        flaring = false;
        shading = false;
        var minecraft = Minecraft.getInstance();
        if (failed || minecraft.level == null || IrisCompat.useIris() || sphericalEnd <= 0)
            return;
        var camera = renderer.mainCamera();
        var position = camera.position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double phase = PalatineBreathClient.cameraPhase(position.x, position.z, partialTick);
        // No point of the land lies further along the waves' way than this
        float reach = Math.min(sphericalEnd, cylindricalEnd * (float) Math.sqrt(2));
        if (Double.isNaN(phase))
            return;
        var flares = PalatineFlaresClient.now(position.x, position.y, position.z, partialTick);
        flaring = PalatineFlaresClient.within(flares, reach);
        var shades = KeeperShades.near(minecraft.level, position, reach, partialTick);
        shading = !shades.isEmpty();
        float dark = QuickeningDarkClient.now(partialTick);
        if (dark <= 0 && !flaring && !shading && !PalatineBreath.glowsWithin(phase, reach / PalatineBreath.WAVELENGTH))
            return;

        try
        {
            var chain = minecraft.getShaderManager().getPostChain(CHAIN, LevelTargetBundle.MAIN_TARGETS);
            if (chain == null)
                return;
            var inverse = camera.getViewRotationProjectionMatrix(new Matrix4f()).invert();
            setUniforms(chain, inverse, travel(phase), dark * LINES_LOST, flares, shades);
            chain.process(renderer.mainRenderTarget(), pool);
            ran = true;
        }
        catch (RuntimeException e)
        {
            // Without it the land only keeps still, so it is given up for the session rather than tried again every frame
            failed = true;
            VoidHeart.LOGGER.log(Level.WARNING, "Could not draw the halls' breath on the land", e);
        }
    }

    /** The waves' way on x and z, one over their wavelength and the camera's phase, as the shaders take them. */
    static float[] travel(double phase)
    {
        var travel = PalatineBreath.travel(PalatineHorizon.key());
        return new float[] { (float) travel[0], (float) travel[1], (float) (1 / PalatineBreath.WAVELENGTH), (float) phase };
    }

    /** Writes the flares as {@code palatine_breath.glsl} takes them: their shape and how many there are, every place, then every one's fronts. */
    static void putFlares(Std140Builder builder, List<PalatineFlaresClient.Flare> flares)
    {
        builder.putVec4((float) PalatineFlares.LEAD, (float) PalatineFlares.TAIL, (float) PalatineFlares.WHOLE, flares.size());
        for (int n = 0; n < PalatineFlaresClient.MOST; n++)
        {
            if (n < flares.size())
                builder.putVec4(flares.get(n).x(), flares.get(n).y(), flares.get(n).z(), (float) PalatineFlares.REACH);
            else
                builder.putVec4(0, 0, 0, 0);
        }
        for (int n = 0; n < PalatineFlaresClient.MOST; n++)
        {
            var fronts = n < flares.size() ? flares.get(n).fronts() : null;
            if (fronts != null)
                builder.putVec4((float) fronts.first(), (float) fronts.firstStrength(), (float) fronts.second(), (float) fronts.secondStrength());
            else
                builder.putVec4(0, 0, 0, 0);
        }
    }

    private static void setUniforms(PostChain chain, Matrix4f inverse, float[] travel, float lost, List<PalatineFlaresClient.Flare> flares, List<KeeperShades.Shade> shades)
    {
        for (var pass : ((KleinDimPostChainAccessor) chain).voidheart$passes())
        {
            var uniforms = ((KleinDimPostPassAccessor) pass).voidheart$customUniforms();
            if (!uniforms.containsKey(UNIFORMS))
                continue;
            try (var stack = MemoryStack.stackPush())
            {
                var builder = Std140Builder.onStack(stack, UNIFORM_SIZE)
                        .putMat4f(inverse)
                        .putVec4(travel[0], travel[1], travel[2], travel[3])
                        .putVec4((float) PalatineBreath.SWELL, (float) PalatineBreath.EBB, PalatineBreath.LIFT, PalatineBreath.FLARE)
                        .putVec4(sphericalEnd, cylindricalEnd, lost, 0);
                putFlares(builder, flares);
                KeeperShades.put(builder, shades);
                var data = builder.get();
                var old = uniforms.put(UNIFORMS, RenderSystem.getDevice().createBuffer(() -> "Halls breath", GpuBuffer.USAGE_UNIFORM, data));
                if (old != null)
                    old.close();
            }
        }
    }
}
