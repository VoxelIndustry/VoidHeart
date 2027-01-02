package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.lens.DominionTable;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads.Front;
import net.voxelindustry.voidheart.common.content.conquest.war.Past;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The wars one table can be turned to, as its client was told of them, each a small globe from the first time somebody leans over it. */
final class FrontScene implements AutoCloseable
{
    private static final float COMING_TICKS = 12;

    private final Map<Long, AdriftGlobe> globes = new HashMap<>();
    private       List<Front>            fronts = List.of();
    private       int                    mark;
    private       long                   shown  = DominionTable.DRIFT;
    private       boolean                room;
    private       boolean                yours;

    int mark()
    {
        return mark;
    }

    /** The war it is turned to. */
    long shown()
    {
        return shown;
    }

    /** Whether it can be turned to the worlds adrift. */
    boolean room()
    {
        return room;
    }

    boolean yours()
    {
        return yours;
    }

    List<Front> fronts()
    {
        return fronts;
    }

    void hear(FrontPayloads.Shown told)
    {
        mark = told.mark();
        shown = told.shown();
        room = told.room();
        yours = told.yours();
        fronts = told.fronts();
        globes.entrySet().removeIf(entry ->
        {
            boolean over = fronts.stream().noneMatch(front -> front.war() == entry.getKey());
            if (over)
                entry.getValue().close();
            return over;
        });
    }

    /** The war on for a world adrift, by its number, or null with none. */
    @Nullable Front on(int number)
    {
        return fronts.stream().filter(front -> front.number() == number && front.outcome() != War.Outcome.LOST).findFirst().orElse(null);
    }

    /** @param leaned whether somebody leans over its table */
    void tick(boolean leaned, long pointed)
    {
        if (leaned && fronts.size() > 1)
            for (var front : fronts)
                globes.computeIfAbsent(front.war(), war -> new AdriftGlobe(0, new Adrift.Drifting(front.number(), front.spec(), Past.NONE), COMING_TICKS)).steep(front.steeped());
        globes.forEach((war, globe) -> globe.tick(war == pointed));
    }

    @Nullable AdriftGlobe globe(long war)
    {
        return globes.get(war);
    }

    @Override
    public void close()
    {
        globes.values().forEach(AdriftGlobe::close);
        globes.clear();
    }
}
