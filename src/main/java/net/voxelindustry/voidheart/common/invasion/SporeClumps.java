package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The clumps a calling breach's spore rain drops: every few minutes each breach with room for another infestation ({@link SporeRain#cap}) picks a spot
 * of untainted, loaded land under its overcast and drops a clump of spores on it from high up, trailing spores as it falls; landing, it bursts into a
 * nexus gathering for that breach. Clumps falling are held here and not saved: one cut short by the server stopping simply never lands.
 */
public final class SporeClumps
{
    private record Falling(long node, int x, int ground, int z, long from)
    {
    }

    private static final List<Falling> FALLING = new ArrayList<>();

    private SporeClumps()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD)
                tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FALLING.clear());
    }

    /**
     * How many clumps are falling for a breach, which count toward its infestations.
     */
    public static int falling(long node)
    {
        int count = 0;
        for (var clump : FALLING)
            if (clump.node() == node)
                count++;
        return count;
    }

    private static void tick(ServerLevel level)
    {
        long now = level.getGameTime();
        var state = BreachState.get(level);
        if (!state.isEmpty())
            for (var breach : state.all())
                if (breach.isFormed() && breach.stage().atLeast(HarvestStage.CALL) && !breach.isTearClosed()
                        && Math.floorMod(now + Breach.seedOf(breach.node()), InvasionBalance.SPORE_CLUMP_TICKS) == 0
                        && Infestations.roomForSpreader(level, breach.node(), true))
                    drop(level, breach);
        if (FALLING.isEmpty())
            return;
        var landed = new ArrayList<Falling>();
        for (var clump : FALLING)
        {
            float t = (now - clump.from()) / (float) InvasionBalance.SPORE_FALL_TICKS;
            if (t >= 1)
            {
                landed.add(clump);
                continue;
            }
            // Slow at first, gathering speed as it nears the ground
            double y = clump.ground() + 1 + InvasionBalance.SPORE_FALL_HEIGHT * (1 - t * t);
            level.sendParticles(InvasionContent.SPORE_CLUMP, true, true, clump.x() + 0.5, y, clump.z() + 0.5, 1, 0.1, 0.1, 0.1, 0);
            level.sendParticles(InvasionContent.SPORE, true, false, clump.x() + 0.5, y + 0.5, clump.z() + 0.5, 3, 0.4, 0.3, 0.4, 0);
        }
        FALLING.removeAll(landed);
        for (var clump : landed)
            land(level, clump);
    }

    /**
     * Drops a clump for a breach on a spot of untainted, loaded land under its overcast, if it finds one.
     *
     * @return where it will land, or null if it found nowhere
     */
    public static @Nullable BlockPos drop(ServerLevel level, Breach breach)
    {
        var random = level.getRandom();
        double inner = BreachGrowth.reach(breach.ribs()) + 8;
        for (int tries = 0; tries < InvasionBalance.SPORE_SPOT_TRIES; tries++)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = inner + Math.sqrt(random.nextDouble()) * Math.max(1, InvasionBalance.OVERCAST_RADIUS - inner);
            int x = breach.x() + (int) Math.round(Math.cos(angle) * distance), z = breach.z() + (int) Math.round(Math.sin(angle) * distance);
            var spot = dropAt(level, breach, x, z);
            if (spot != null)
                return spot;
        }
        return null;
    }

    /**
     * Drops a clump for a breach over a column, if its land is untainted and loaded.
     */
    public static @Nullable BlockPos dropAt(ServerLevel level, Breach breach, int x, int z)
    {
        if (!level.isPositionEntityTicking(new BlockPos(x, level.getSeaLevel(), z)) || !Infestations.untainted(level, x + 0.5, z + 0.5))
            return null;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        FALLING.add(new Falling(breach.node(), x, ground, z, level.getGameTime()));
        return new BlockPos(x, ground, z);
    }

    private static void land(ServerLevel level, Falling clump)
    {
        var ground = new BlockPos(clump.x(), clump.ground(), clump.z());
        level.sendParticles(InvasionContent.SPORE, true, false, clump.x() + 0.5, clump.ground() + 1.2, clump.z() + 0.5, 40, 1.2, 0.4, 1.2, 0);
        level.playSound(null, ground, SoundEvents.SLIME_BLOCK_FALL, SoundSource.HOSTILE, 1.5F, 0.5F);
        var breach = BreachState.get(level).breach(clump.node());
        // Its breach closed while it fell, its land unloaded or was taken since: it only scatters
        if (breach == null || !breach.stage().atLeast(HarvestStage.CALL) || !level.isLoaded(ground) || !Infestations.untainted(level, clump.x() + 0.5, clump.z() + 0.5))
            return;
        // The ground it was dropped over may have been dug away or built on while it fell: it takes root on the column's ground as it is now
        int now = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, clump.x(), clump.z()) - 1;
        if (now < level.getMinY())
            return;
        Infestations.plant(level, new BlockPos(clump.x(), now, clump.z()), clump.node());
    }
}
