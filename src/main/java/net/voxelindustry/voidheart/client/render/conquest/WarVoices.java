package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** What is heard over a table of what its war did between two tellings, each kind of it once. Pure and unit tested. */
final class WarVoices
{
    /** Seconds of a war past which nobody was there to hear it, at the pace of one a second. */
    static final int LATE = 30;

    enum Voice
    {
        TAKEN, LOST, FALLEN
    }

    record Heard(Voice voice, int territory)
    {
    }

    private WarVoices()
    {
    }

    static List<Heard> between(WarSight was, WarSight now, int pace)
    {
        var heard = new ArrayList<Heard>();
        if (now.second() - was.second() > LATE * Math.max(1, pace))
            return heard;
        int taken = WarSight.NOWHERE, lost = WarSight.NOWHERE;
        for (int territory = 0; territory < now.fields().size(); territory++)
        {
            boolean held = was.fields().get(territory).held(), holds = now.fields().get(territory).held();
            if (holds && !held)
                taken = territory;
            if (held && !holds)
                lost = territory;
        }
        if (taken != WarSight.NOWHERE)
            heard.add(new Heard(Voice.TAKEN, taken));
        if (lost != WarSight.NOWHERE)
            heard.add(new Heard(Voice.LOST, lost));
        var left = now.hosts().stream().map(WarSight.Host::id).collect(Collectors.toSet());
        was.hosts().stream().filter(host -> host.army() && !left.contains(host.id())).findFirst().ifPresent(host -> heard.add(new Heard(Voice.FALLEN, host.at())));
        return heard;
    }
}
