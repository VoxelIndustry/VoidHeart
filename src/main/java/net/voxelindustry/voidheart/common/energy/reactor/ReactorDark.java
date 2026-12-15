package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumShade;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

import static net.voxelindustry.voidheart.common.energy.reactor.ReactorBalance.*;

/**
 * Allicium's aftermath: the dark spreading out of a failed fusion's wound. It is an allicium shade of its own, filed in the level's
 * {@link AlliciumShade.Sources} on both sides from the saved scar, wider than any bundle's and darkening the sky too, so monsters spawn in it at noon.
 * It spreads out over a minute and draws back over the last, a step at a time so the sections it reaches redraw in steps.
 */
public final class ReactorDark
{
    private static final Map<Level, Map<Integer, AlliciumShade.Source>> FILED = new WeakHashMap<>();

    private ReactorDark()
    {
    }

    /**
     * How far the scar's dark reaches at a tick, in blocks: none but for allicium, growing to its full reach by the essence's fill over
     * {@link ReactorBalance#ALLICIUM_DARK_SPREAD} and shrinking back as the aftermath ends, by whole steps.
     */
    public static int reachAt(ReactorScar scar, long tick)
    {
        if (scar.aftermath() != ReactorEssence.ALLICIUM || !scar.aftermathAt(tick))
            return 0;
        var full = ALLICIUM_DARK_MIN_REACH + (ALLICIUM_DARK_MAX_REACH - ALLICIUM_DARK_MIN_REACH) * Math.clamp(scar.essenceFill(), 0, 1);
        var elapsed = Math.max(0, tick - scar.start());
        var left = scar.aftermathTicks() - elapsed;
        var spread = Math.min(1, Math.min(elapsed, left) / (float) ALLICIUM_DARK_SPREAD);
        return (int) (full * spread / ALLICIUM_DARK_STEP) * ALLICIUM_DARK_STEP;
    }

    /** How far round the wound it is wholly dark at that reach. */
    public static int coreAt(int reach)
    {
        return Math.min(ALLICIUM_DARK_CORE, reach / 2);
    }

    /**
     * Files the scars' dark in the level's shade as it stands at the tick, filing again only what changed, and hands the sections each change reaches
     * to redraw.
     */
    public static void follow(Level level, List<ReactorScar> scars, long tick, @Nullable BiConsumer<Level, int[]> redraw)
    {
        if (!(level instanceof AlliciumShade.Holder holder))
            return;
        var filed = FILED.computeIfAbsent(level, key -> new HashMap<>());
        if (filed.isEmpty() && scars.stream().noneMatch(scar -> scar.aftermath() == ReactorEssence.ALLICIUM))
            return;
        var sources = holder.voidheart$alliciumSources();
        var wanted = new HashMap<Integer, AlliciumShade.Source>();
        for (var scar : scars)
        {
            var reach = reachAt(scar, tick);
            if (reach > 0)
                wanted.put(scar.id(), new AlliciumShade.Source(scar.x(), scar.y(), scar.z(), reach, coreAt(reach), true));
        }
        var iterator = filed.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            if (entry.getValue().equals(wanted.get(entry.getKey())))
            {
                wanted.remove(entry.getKey());
                continue;
            }
            touched(level, sources.remove(entry.getValue()), redraw);
            iterator.remove();
        }
        wanted.forEach((id, source) ->
        {
            touched(level, sources.add(source), redraw);
            filed.put(id, source);
        });
    }

    private static void touched(Level level, int @Nullable [] sections, @Nullable BiConsumer<Level, int[]> redraw)
    {
        if (sections != null && redraw != null)
            redraw.accept(level, sections);
    }
}
