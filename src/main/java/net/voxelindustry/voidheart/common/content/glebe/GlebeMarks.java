package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.EnumMap;
import java.util.Map;

/**
 * What places remember of what befell the glebe on them, for the pressures that nothing standing there shows: feet crossing a cell, things lying or dying
 * on it, ripe cells cut away. A mark deepens each time, up to a depth, and fades evenly; it presses while it is deep enough. Pure, and never saved, as a
 * rhizome's lost roots aren't.
 */
final class GlebeMarks
{
    /**
     * @param enough how deep a mark presses from
     * @param most   how deep it gets
     * @param fades  the ticks one of its depth takes to fade
     */
    record Wear(double enough, double most, double fades)
    {
    }

    private record Mark(double depth, long since)
    {
        double at(long now, Wear wear)
        {
            return depth - Math.max(0, now - since) / wear.fades;
        }
    }

    static final Map<Pressure, Wear> WEAR = Map.of(
            Pressure.TREAD, new Wear(GlebeBalance.TREAD_ENOUGH, GlebeBalance.TREAD_MOST, GlebeBalance.TREAD_FADES),
            Pressure.LITTER, new Wear(GlebeBalance.LITTER_ENOUGH, GlebeBalance.LITTER_MOST, GlebeBalance.LITTER_FADES),
            Pressure.BLADE, new Wear(GlebeBalance.BLADE_ENOUGH, GlebeBalance.BLADE_MOST, GlebeBalance.BLADE_FADES));

    private final Map<Pressure, Long2ObjectOpenHashMap<Mark>> marks = new EnumMap<>(Pressure.class);

    /** Deepens a mark, true if it is this that has it press, so what rested beside it looks again. */
    boolean deepen(Pressure pressure, long position, double by, long now)
    {
        var wear = WEAR.get(pressure);
        var left = marks.computeIfAbsent(pressure, any -> new Long2ObjectOpenHashMap<>());
        var before = left.get(position);
        double depth = before == null ? 0 : Math.max(0, before.at(now, wear));
        double deeper = Math.min(wear.most, depth + by);
        left.put(position, new Mark(deeper, now));
        return depth < wear.enough && deeper >= wear.enough;
    }

    boolean presses(Pressure pressure, long position, long now)
    {
        var left = marks.get(pressure);
        var mark = left == null ? null : left.get(position);
        var wear = WEAR.get(pressure);
        return mark != null && mark.at(now, wear) >= wear.enough;
    }

    /** Forgets the marks faded away by now. */
    void fade(long now)
    {
        marks.forEach((pressure, left) -> left.values().removeIf(mark -> mark.at(now, WEAR.get(pressure)) <= 0));
    }

    int size()
    {
        return marks.values().stream().mapToInt(Long2ObjectOpenHashMap::size).sum();
    }
}
