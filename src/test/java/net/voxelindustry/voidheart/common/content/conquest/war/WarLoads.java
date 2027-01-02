package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;

import java.util.Arrays;
import java.util.function.Consumer;

/** Times wars fought by as many as their worlds have room for. */
public final class WarLoads
{
    private static final int MOST_SECONDS = 4 * 3600;
    private static final int SEEN_EVERY   = 300;
    private static final int POUR         = 1200;

    private WarLoads()
    {
    }

    /** The nanoseconds each second of a war took, which is shown every five minutes out of what is timed. */
    public static long[] wage(WorldSize size, int seed, Consumer<War> seen)
    {
        var worlds = ConquestSweep.worlds(size, 1);
        var army = Army.made().stream().filter(made -> made.name().equals("combined")).findFirst().orElseThrow();
        var troops = army.scores().stream().map(Army.Score::troops).toList();
        var war = new War(worlds.get(seed % worlds.size()), seed, POUR);
        var steps = new long[MOST_SECONDS];
        int next = 0;
        while (war.second() < MOST_SECONDS && war.outcome() == War.Outcome.FOUGHT)
        {
            int score = next % troops.size();
            if (war.land(troops.get(score), army.scores().get(score).doctrine(), score))
                next++;
            int second = war.second();
            long from = System.nanoTime();
            war.step();
            steps[second] = System.nanoTime() - from;
            if (second % SEEN_EVERY == 0)
                seen.accept(war);
        }
        return Arrays.copyOf(steps, war.second());
    }
}
