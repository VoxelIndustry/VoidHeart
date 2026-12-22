package net.voxelindustry.voidheart.client.palatine;

import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.palatine.PalatineHorizon;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;

/**
 * What lies round this client's player in the halls, worked out from the key off the game's thread and again each time they have moved far enough. Every
 * seeker shares one thread.
 */
final class PalatineSeeker<T>
{
    /** Works out what lies round a place on x and z. */
    @FunctionalInterface
    interface Finder<T>
    {
        List<T> near(long key, int x, int z, int reach);
    }

    private record Found<T>(long key, int x, int z, List<T> things)
    {
    }

    private static final ExecutorService THREAD = Executors.newSingleThreadExecutor(task ->
    {
        var thread = new Thread(task, "VoidHeart halls seeker");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private final String what;
    private final int reach;
    private final int moved;
    private final Finder<T> finder;
    private volatile @Nullable Found<T> found;
    private volatile boolean seeking;

    /**
     * @param reach how far round the player to look
     * @param moved how far they move before it is looked for again
     */
    PalatineSeeker(String what, int reach, int moved, Finder<T> finder)
    {
        this.what = what;
        this.reach = reach;
        this.moved = moved;
        this.finder = finder;
    }

    /** What was last found in these halls, nothing until it has been worked out. */
    List<T> found()
    {
        var last = found;
        return last != null && PalatineHorizon.known() && last.key() == PalatineHorizon.key() ? last.things() : List.of();
    }

    /** Looks again if the player stands in the halls and has moved far enough. */
    void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.level.dimension() != VoidPalatine.WORLD_KEY || !PalatineHorizon.known() || seeking)
            return;
        long key = PalatineHorizon.key();
        int x = player.getBlockX();
        int z = player.getBlockZ();
        var last = found;
        if (last != null && last.key() == key && Math.abs(last.x() - x) <= moved && Math.abs(last.z() - z) <= moved)
            return;
        seeking = true;
        THREAD.execute(() ->
        {
            try
            {
                found = new Found<>(key, x, z, List.copyOf(finder.near(key, x, z, reach)));
            }
            catch (RuntimeException e)
            {
                // Kept as none here, so a place that can't be worked out isn't tried again every tick
                found = new Found<>(key, x, z, List.of());
                VoidHeart.LOGGER.log(Level.SEVERE, "Could not find the " + what + " near " + x + " " + z, e);
            }
            finally
            {
                seeking = false;
            }
        });
    }
}
