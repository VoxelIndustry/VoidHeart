package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LinePath;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineRun;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A straight line that lacks nothing, run by its own rules as a scene is written, so that a scene can show any of its beats. Pure and unit tested. */
public final class StagedLine
{
    /** How far apart its stations stand, a length of rail or two between them. */
    static final int APART = 5;

    private final BlockPos             drum;
    private final Direction            front;
    private final List<Station>        stations;
    private final LinePath             path;
    private final AbominationDesign    design;
    private final List<HeldArms>       given;
    private final List<List<HungBody>> beats = new ArrayList<>();
    private final List<Integer>        fired = new ArrayList<>();
    private       int                  armed;

    /** @param given what its Armoury's rack holds, given out in turn */
    StagedLine(BlockPos drum, Direction front, List<Station> stations, AbominationDesign design, List<HeldArms> given, int beats)
    {
        this.drum = drum;
        this.front = front;
        this.stations = List.copyOf(stations);
        this.design = design;
        this.given = List.copyOf(given);
        path = LinePath.walk(new Rails(), drum.relative(along()).above(StationGeometry.RAIL_ROW), along());

        var run = new LineRun();
        run.start(path, design, HungBody.Stage.HOOKS);
        this.beats.add(run.bodies());
        for (int beat = 1; beat <= beats; beat++)
        {
            run.beat(path, new Works(beat));
            run.start(path, design, HungBody.Stage.HOOKS);
            this.beats.add(run.bodies());
        }
    }

    private final class Rails implements LinePath.Rails
    {
        @Override
        public LinePath.@Nullable Length at(BlockPos pos)
        {
            int along = pos.get(along().getAxis()) * along().getAxisDirection().getStep() - drum.get(along().getAxis()) * along().getAxisDirection().getStep();
            if (along < 1 || along > stations.size() * APART + 1)
                return null;
            var station = along % APART == 0 ? stations.get(along / APART - 1) : null;
            return new LinePath.Length(along(), along().getOpposite(), station, station == null ? null : foot(along / APART - 1));
        }

        @Override
        public boolean isLoaded(BlockPos pos)
        {
            return true;
        }
    }

    private final class Works implements LineRun.Works
    {
        private final int beat;

        private Works(int beat)
        {
            this.beat = beat;
        }

        @Override
        public boolean pays(LinePath.Stop stop, HungBody body)
        {
            return true;
        }

        @Override
        public HeldArms arm(LinePath.Stop armoury)
        {
            return armed < given.size() ? given.get(armed++) : HeldArms.NONE;
        }

        @Override
        public void fired(LinePath.Stop kiln, HungBody body)
        {
            fired.add(beat);
        }
    }

    public Direction along()
    {
        return StationGeometry.along(front);
    }

    public BlockPos drum()
    {
        return drum;
    }

    public Direction front()
    {
        return front;
    }

    public List<Station> stations()
    {
        return stations;
    }

    public AbominationDesign design()
    {
        return design;
    }

    public LinePath path()
    {
        return path;
    }

    public BlockPos foot(int station)
    {
        return drum.relative(along(), (station + 1) * APART);
    }

    /** What hangs on it once its drum has struck so many beats. */
    public List<HungBody> after(int beat)
    {
        return beats.get(Math.clamp(beat, 0, last()));
    }

    public int last()
    {
        return beats.size() - 1;
    }

    public List<HeldArms> given()
    {
        return given;
    }

    /** How many bodies its Armoury has armed by a beat. */
    public int armed(int beat)
    {
        return (int) after(beat).stream().filter(body -> body.arms() != null).count() + (int) fired.stream().filter(at -> at <= beat).count();
    }

    /** The last beat by then on which its kiln let a body out, or -1. */
    public int lastFired(int beat)
    {
        return fired.stream().filter(at -> at <= beat).reduce(-1, (before, at) -> at);
    }

    /** The beat on which the first body comes into a station. */
    int comesInto(int station)
    {
        int cell = (station + 1) * APART - 1;
        for (int beat = 0; beat <= last(); beat++)
            if (!fired(beat) && path.place(first(beat).at()) >= cell)
                return beat;
        return last();
    }

    /** The beat on which the first body is done with a station, as it goes on or comes out of the kiln. */
    int doneWith(int station)
    {
        int cell = (station + 1) * APART - 1;
        for (int beat = comesInto(station); beat <= last(); beat++)
            if (fired(beat) || path.place(first(beat).at()) > cell)
                return beat;
        return last();
    }

    private boolean fired(int beat)
    {
        return lastFired(beat) >= 0;
    }

    private HungBody first(int beat)
    {
        return after(beat).stream().filter(body -> body.number() == 0).findFirst().orElseThrow();
    }
}
