package net.voxelindustry.voidheart.client.screen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Lays out far more stress trees than {@link ResearchMapPlanTest} does and reports which rules each breaks, to see how the layout holds as trees grow.
 * Run with {@code RESEARCH_SWEEP=true}, the report goes to build/research-preview/sweep.txt. The largest trees take minutes.
 */
@EnabledIfEnvironmentVariable(named = "RESEARCH_SWEEP", matches = "true")
class ResearchMapSweep
{
    /** How many researches more, and how many trees of each. */
    private static final int[][] SIZES = { { 40, 200 }, { 140, 200 }, { 300, 40 } };

    @Test
    void sweep() throws IOException
    {
        var report = new StringBuilder();
        var plan = ResearchMapPlan.plan(ResearchTrees.shipped(), ResearchTrees.frame());
        report.append(String.format("shipped: %s %s%n", ResearchMapMeasure.hardFaults(plan, ResearchTrees.shipped()), ResearchMapMeasure.softFaults(plan)));
        for (var size : SIZES)
        {
            int broken = 0;
            int uneven = 0;
            long time = 0;
            for (long seed = 0; seed < size[1]; seed++)
            {
                var tree = ResearchTrees.sprawling(size[0], seed);
                long start = System.nanoTime();
                plan = ResearchMapPlan.plan(tree, ResearchTrees.frame());
                time += System.nanoTime() - start;
                var hard = ResearchMapMeasure.hardFaults(plan, tree);
                var soft = ResearchMapMeasure.softFaults(plan);
                broken += hard.isEmpty() ? 0 : 1;
                uneven += soft.isEmpty() ? 0 : 1;
                if (!hard.isEmpty() || !soft.isEmpty())
                    report.append(String.format("  +%d seed %d: %s %s%n", size[0], seed, hard, soft));
            }
            report.append(String.format("+%d researches: %d of %d break a rule, %d look uneven, %.0f ms a layout%n", size[0], broken, size[1], uneven,
                    time / 1e6 / size[1]));
        }
        var file = Path.of("build/research-preview/sweep.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.print(report);
    }
}
