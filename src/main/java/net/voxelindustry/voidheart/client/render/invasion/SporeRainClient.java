package net.voxelindustry.voidheart.client.render.invasion;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.OvercastReach;
import net.voxelindustry.voidheart.common.invasion.SporeRain;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * The spore rain as this client sees it: under a calling breach's overcast, spores drift down round the player from a little above them, as thick as
 * the overcast hangs and heavier in the gusts ({@link SporeRain#gust}), and only where the sky is open over the column they fall into. A few dozen are
 * in view at once and never more than {@link #MAX_ALIVE}. The clumps the server drops are its own particles, sent as they fall.
 */
public final class SporeRainClient
{
    // How many spores a tick at its heaviest, how far round the player and how high over them they start, and the most alive at once
    private static final float SPAWN_PER_TICK = 3.5F;
    private static final int   SPREAD         = 22;
    private static final int   ABOVE_MIN      = 10;
    private static final int   ABOVE_MAX      = 18;
    private static final int   MAX_ALIVE      = 150;

    // The rain's own spores alive, each counted from its first tick, as the engine may refuse one when full
    static final Set<Particle> ALIVE = Collections.newSetFromMap(new IdentityHashMap<>());
    private static int         sent;
    private static @Nullable SpriteSet sprites;
    private static float carry;

    private SporeRainClient()
    {
    }

    public static void register()
    {
        ParticleProviderRegistry.getInstance().register(InvasionContent.SPORE, spriteSet ->
        {
            sprites = spriteSet;
            return (options, level, x, y, z, xAux, yAux, zAux, random) -> new SporeParticle(level, x, y, z, spriteSet);
        });
        ParticleProviderRegistry.getInstance().register(InvasionContent.SPORE_CLUMP,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new SporeClumpParticle(level, x, y, z, spriteSet));
        ClientTickEvents.END_CLIENT_TICK.register(SporeRainClient::tick);
    }

    /**
     * How many of the rain's own spores are alive, for tests.
     */
    public static int alive()
    {
        return ALIVE.size();
    }

    /**
     * How hard the rain falls where the player stands, from 0 to 1: the overcast's thickness, under a breach that calls, in its gust.
     */
    static float strength(Level level, double x, double z)
    {
        float strength = 0;
        for (var sky : BreachSkiesClient.skies())
        {
            if (!sky.stage().atLeast(HarvestStage.CALL) || sky.tearBeam() >= net.voxelindustry.voidheart.common.invasion.InvasionBalance.TEAR_CLOSE_TICKS)
                continue;
            double dx = x - sky.x() - 0.5, dz = z - sky.z() - 0.5;
            float under = OvercastReach.at(Math.sqrt(dx * dx + dz * dz));
            strength = Math.max(strength, under * SporeRain.gust(level.getGameTime(), Breach.seedOf(sky.node())));
        }
        return Math.min(strength, OvercastClient.thickness(0));
    }

    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null)
            ALIVE.clear();
        var player = minecraft.player;
        if (level == null || player == null || sprites == null || level.dimension() != Level.OVERWORLD || minecraft.isPaused())
            return;
        float strength = strength(level, player.getX(), player.getZ());
        if (strength <= 0)
        {
            carry = 0;
            return;
        }
        carry += SPAWN_PER_TICK * strength;
        var random = level.getRandom();
        // Those sent last tick and not yet counted are held to the bound too
        int room = MAX_ALIVE - ALIVE.size() - sent;
        sent = 0;
        while (carry >= 1 && room-- > 0)
        {
            carry--;
            double x = player.getX() + (random.nextDouble() * 2 - 1) * SPREAD, z = player.getZ() + (random.nextDouble() * 2 - 1) * SPREAD;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            double y = player.getY() + ABOVE_MIN + random.nextDouble() * (ABOVE_MAX - ABOVE_MIN);
            // Only out of open sky: never inside a roof or out of the ground
            if (y <= top || !level.canSeeSky(BlockPos.containing(x, y, z)))
                continue;
            var spore = new SporeParticle(level, x, y, z, sprites);
            spore.ofRain = true;
            minecraft.particleEngine.add(spore);
            sent++;
        }
        carry = Math.min(carry, 1);
    }
}
