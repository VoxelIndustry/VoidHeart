package net.voxelindustry.voidheart.client.render;

import net.voxelindustry.voidheart.client.render.star.FeedingThread;
import net.voxelindustry.voidheart.client.render.star.FeedingThread.Girth;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout.Kind;
import net.voxelindustry.voidheart.common.content.star.nursery.SluiceFlow;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class FeedingThreadTest
{
    private static final float[] RADII = { 0.75F, 1, 1.35F, 1.73F };

    @Test
    void itRunsFromUnderItsOwnSluiceToTheStarInOnePiece()
    {
        var corners = new HashSet<Integer>();
        for (var placed : NurseryLayout.parts())
        {
            if (placed.part().kind() != Kind.SLUICE)
                continue;
            var at = placed.offset();
            int corner = NurseryLayout.corner(at.getX(), at.getZ());
            corners.add(corner);
            for (float radius : RADII)
            for (int width = 1; width <= SluiceFlow.WIDEST; width++)
            {
                var girth = Girth.of(width);
                float middle = -0.7F - radius;
                for (int time = 0; time < 80; time += 7)
                {
                    var beads = FeedingThread.growing(FeedingThread.GROWS).beads(corner, radius, middle, time, girth);
                    var first = beads.getFirst();
                    assertThat(first.x() * at.getX()).isPositive();
                    assertThat(first.z() * at.getZ()).isPositive();
                    assertThat(Math.hypot(first.x(), first.z())).isBetween(36.0, 44.0);
                    assertThat(beads).allSatisfy(bead ->
                    {
                        assertThat(bead.y() + bead.side()).as("under the glass").isNegative();
                        assertThat(away(bead, middle)).as("clear of the star").isGreaterThan(radius * FeedingThread.PIXELS - 3);
                    });
                    // Each strand's cubes touch the ones before them
                    for (int bead = 1; bead < beads.size(); bead++)
                    {
                        var before = beads.get(bead - 1);
                        var now = beads.get(bead);
                        if (bead > beads.size() - 17 || now.x() * now.x() + now.z() * now.z() > 36 * 36)
                            continue;
                        assertThat(Math.max(Math.abs(now.x() - before.x()), Math.max(Math.abs(now.y() - before.y()), Math.abs(now.z() - before.z())))).isLessThanOrEqualTo(2);
                    }
                    assertThat(beads).as("more of it once it has landed").hasSizeGreaterThan(new FeedingThread(0, 0.999F).beads(corner, radius, middle, time, girth).size() + 3);
                }
            }
        }
        assertThat(corners).containsExactlyInAnyOrder(0, 1, 2, 3);
    }

    @Test
    void itGrowsOutOfTheSluiceAndLetsGoFromIt()
    {
        assertThat(FeedingThread.growing(0).stands()).isFalse();
        var half = FeedingThread.growing(FeedingThread.GROWS / 2.0);
        assertThat(half).isEqualTo(new FeedingThread(0, 0.5F));
        assertThat(half.beads(0, 1, -1.7F, 0, Girth.of(2))).allMatch(bead -> away(bead, -1.7F) > 1.1 * FeedingThread.PIXELS);
        assertThat(FeedingThread.lettingGo(FeedingThread.LETS_GO / 2.0, 1)).isEqualTo(new FeedingThread(0.5F, 1));
        assertThat(FeedingThread.lettingGo(FeedingThread.LETS_GO, 1).stands()).isFalse();
        // Cut before it reached the star, it never does
        assertThat(FeedingThread.lettingGo(FeedingThread.LETS_GO / 2.0, 0.4F).stands()).isFalse();
    }

    @Test
    void theMoreIsPouredTheThickerItRunsFromTheSluiceDown()
    {
        var whole = FeedingThread.growing(FeedingThread.GROWS);
        double thinner = 0;
        for (int width = 1; width <= SluiceFlow.WIDEST; width++)
        {
            double filled = filled(whole, Girth.of(width));
            assertThat(filled).as("width " + width).isGreaterThan(thinner * 1.3);
            thinner = filled;
        }
        // Half run down, a change has its sluice's half at the new width and the star's at the old
        var changing = Girth.changing(1, SluiceFlow.WIDEST, FeedingThread.GROWS / 2.0);
        assertThat(changing.changing()).isTrue();
        var upper = new FeedingThread(0, 0.49F);
        var lower = new FeedingThread(0.51F, 1);
        assertThat(upper.beads(0, 1, -1.7F, 0, changing)).isEqualTo(upper.beads(0, 1, -1.7F, 0, Girth.of(SluiceFlow.WIDEST)));
        assertThat(lower.beads(0, 1, -1.7F, 0, changing)).isEqualTo(lower.beads(0, 1, -1.7F, 0, Girth.of(1)));
        assertThat(Girth.changing(1, 3, FeedingThread.GROWS).changing()).isFalse();
    }

    private static double filled(FeedingThread thread, Girth girth)
    {
        return thread.beads(0, 1, -1.7F, 0, girth).stream().mapToDouble(bead -> bead.side() * bead.side()).sum();
    }

    private static double away(FeedingThread.Bead bead, float middle)
    {
        double half = bead.side() / 2.0;
        double x = bead.x() + half, y = bead.y() + half - middle * FeedingThread.PIXELS, z = bead.z() + half;
        return Math.sqrt(x * x + y * y + z * z);
    }
}
