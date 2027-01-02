package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** How long a line that lacks nothing takes over squads, by running its own rules, for what a war is fought with. */
public final class LineTimes
{
    private static final BlockPos DRUM = BlockPos.ZERO;
    private static final int      APART = 4, SQUADS = 4;
    private static final Map<Asked, Double> KNOWN = new ConcurrentHashMap<>();

    /** All of a body that its time hangs on. */
    private record Kind(FrameSize size, int parts, boolean armed)
    {
    }

    private record Asked(List<Kind> squad, int arms)
    {
    }

    private LineTimes()
    {
    }

    /** The seconds from one squad to the next on a line with so many Grafting Arms, every other station once. */
    public static double seconds(List<AbominationDesign> squad, int arms)
    {
        var kinds = squad.stream().map(body -> new Kind(body.size(), body.parts().size(), body.biped())).toList();
        return KNOWN.computeIfAbsent(new Asked(kinds, arms), asked -> run(squad, arms));
    }

    private static double run(List<AbominationDesign> squad, int arms)
    {
        var stations = new ArrayList<>(List.of(Station.PRESS, Station.VAT));
        for (int arm = 0; arm < arms; arm++)
            stations.add(Station.ARMS);
        stations.add(Station.ARMOURY);
        stations.add(Station.KILN);
        var path = LinePath.walk(rails(stations), DRUM, Direction.EAST);
        var run = new LineRun();
        var fed = new Fed();
        int started = 0, beat = 0, first = 0;
        while (fed.fired < squad.size() * SQUADS)
        {
            run.beat(path, fed);
            if (run.start(path, squad.get(started % squad.size()), Stage.HOOKS) != null)
                started++;
            beat++;
            if (fed.fired <= squad.size())
                first = beat;
            if (beat > 100_000)
                throw new AssertionError("Only " + fed.fired + " came out of the line");
        }
        return (beat - first) / (double) (fed.fired - squad.size() - 1) * squad.size();
    }

    private static LinePath.Rails rails(List<Station> stations)
    {
        return new LinePath.Rails()
        {
            @Override
            public LinePath.Length at(BlockPos pos)
            {
                int place = pos.getX();
                if (place > stations.size() * APART)
                    return null;
                var station = place > 0 && place % APART == 0 ? stations.get(place / APART - 1) : null;
                return new LinePath.Length(Direction.EAST, Direction.WEST, station, station == null ? null : pos.below(3));
            }

            @Override
            public boolean isLoaded(BlockPos pos)
            {
                return true;
            }
        };
    }

    private static final class Fed implements LineRun.Works
    {
        int fired;

        @Override
        public boolean pays(LinePath.Stop stop, HungBody body)
        {
            return true;
        }

        @Override
        public HeldArms arm(LinePath.Stop armoury)
        {
            return HeldArms.NONE;
        }

        @Override
        public void fired(LinePath.Stop kiln, HungBody body)
        {
            fired++;
        }
    }
}
