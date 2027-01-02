package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * What hangs on a line and how it goes on, one beat of the drum at a time. A body goes on by a length of rail a beat, stops in the first station that has
 * something to do to it and can do it, unless the next one could as well and stands empty, and goes on once that is done and there is room. Pure and unit
 * tested.
 */
public final class LineRun
{
    public interface Works extends LinePath.Fittings
    {
        /** Whether a station has what the next beat of its work on a body takes, which it is then paid. */
        boolean pays(LinePath.Stop stop, HungBody body);

        /** What an Armoury done with a body has put in its hands, which it then no longer has. */
        HeldArms arm(LinePath.Stop armoury);

        /** Whether anything may be carried into a station, with nothing hanging in it. */
        default boolean takes(LinePath.Stop stop)
        {
            return true;
        }

        /** A body the kiln has finished. */
        void fired(LinePath.Stop kiln, HungBody body);
    }

    private final List<HungBody> bodies = new ArrayList<>();
    private       int            next;
    private       long           beats;
    private       boolean        running;

    public List<HungBody> bodies()
    {
        return List.copyOf(bodies);
    }

    public @Nullable HungBody at(BlockPos cell)
    {
        for (var body : bodies)
            if (body.at().equals(cell))
                return body;
        return null;
    }

    public long beats()
    {
        return beats;
    }

    public boolean running()
    {
        return running;
    }

    public void restore(List<HungBody> hung, long beats, boolean running)
    {
        bodies.clear();
        bodies.addAll(hung);
        next = hung.stream().mapToInt(HungBody::number).max().orElse(-1) + 1;
        this.beats = beats;
        this.running = running;
    }

    /** Brings hooks out of the drum for a body, if there is room for them. */
    public @Nullable HungBody start(LinePath path, AbominationDesign design, HungBody.Stage stage)
    {
        if (path.cells().size() < 2)
            return null;
        var hooks = new HungBody(next, design, stage, 0, path.cells().get(1), path.cells().getFirst(), 0);
        if (!clear(path, hooks, 1))
            return null;
        next++;
        bodies.add(hooks);
        return hooks;
    }

    /** Drops what hangs where there is no rail any more. */
    public boolean dropUnhung(Predicate<HungBody> hangs)
    {
        return bodies.removeIf(body -> !hangs.test(body));
    }

    /** @return whether anything went on */
    public boolean beat(LinePath path, Works works)
    {
        bodies.sort(Comparator.comparingInt((HungBody body) -> path.place(body.at())).reversed());
        boolean went = false;
        for (var body : List.copyOf(bodies))
        {
            var after = path.place(body.at()) < 0 ? body.still() : goOn(path, body, works);
            if (after == null)
                bodies.remove(body);
            else
                bodies.set(bodies.indexOf(body), after);
            went |= after == null || after.moved() || after.worked() != body.worked() || after.needs() != body.needs() || after.parts() != body.parts();
        }
        if (went)
            beats++;
        running = went;
        return went;
    }

    /** The body as the beat leaves it, or null once the kiln has finished it. */
    private @Nullable HungBody goOn(LinePath path, HungBody body, Works works)
    {
        int place = path.place(body.at());
        var stop = path.stopAt(place);
        boolean needed = stop != null && body.wants(stop.station());
        if (needed && !LinePath.fits(stop, body, works) && path.unmet(body, place + 1, works) != null)
            return body.still();
        if (needed && LinePath.fits(stop, body, works) && !(body.worked() == 0 && another(path, stop, body, works)))
        {
            if (!works.pays(stop, body))
                return body.still();
            var worked = body.workedOn();
            if (worked.worked() < stop.station().beats())
                return worked;
            if (stop.station() == Station.ARMOURY)
                return worked.armed(works.arm(stop));
            if (stop.station() != Station.KILN)
                return worked.done(stop.station());
            works.fired(stop, body);
            return null;
        }
        var into = path.stopAt(place + 1);
        if (place + 1 >= path.cells().size() || !clear(path, body, place + 1) || into != null && !works.takes(into))
            return body.still();
        return body.to(path.cells().get(place + 1));
    }

    /** Whether the next station could take this one's work, the body come out no less finished for it, and nothing hangs in it or on the way there. */
    private boolean another(LinePath path, LinePath.Stop stop, HungBody body, Works works)
    {
        var other = path.another(stop);
        return other != null && LinePath.fits(other, body, works) && sameEnd(path.unmet(body, stop.cell(), works), path.unmet(body, other.cell(), works))
                && bodies.stream().noneMatch(hung ->
        {
            int place = path.place(hung.at());
            return hung.number() != body.number() && place > stop.cell() && place <= other.cell();
        });
    }

    private static boolean sameEnd(@Nullable HungBody one, @Nullable HungBody other)
    {
        return other == null || one != null && one.needs() == other.needs() && one.parts() == other.parts();
    }

    private boolean clear(LinePath path, HungBody body, int place)
    {
        for (var hung : bodies)
        {
            int there = path.place(hung.at());
            if (hung.number() != body.number() && there >= place && there - place < Math.max(hung.room(), body.room()))
                return false;
        }
        return true;
    }
}
