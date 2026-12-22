package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** What stands over the eye has to find room above it on the shipped map and on the maps that grow from the frozen tree, touching nothing laid there. */
class ThresholdPlaceTest
{
    private static final Identifier THRESHOLD = Identifier.fromNamespaceAndPath("voidheart", "rubicon");

    @Test
    void threshold_findsFreeRoomAboveTheEye()
    {
        var frame = ResearchTrees.frame();
        for (var tree : List.of(ResearchTrees.shipped(), ResearchTrees.grown(), ResearchTrees.crowded(), ResearchTrees.withAddons()))
        {
            var plan = ResearchMapPlan.plan(tree, frame);
            var spot = ThresholdPlace.place(List.of(THRESHOLD), plan, frame).get(THRESHOLD);
            assertThat(spot.y()).as("above the eye").isLessThan((int) -frame.eyeHalfHeight());
            assertThat(Math.abs(spot.x())).as("near straight above").isLessThanOrEqualTo(ThresholdPlace.SEARCH_ACROSS);
            assertThat(ThresholdPlace.free(spot, plan, frame, List.of())).as("clear of the plan").isTrue();
        }
    }

    @Test
    void thresholds_neverStandOnEachOthersRoots()
    {
        var frame = ResearchTrees.frame();
        var thresholds = List.of(THRESHOLD, Identifier.fromNamespaceAndPath("addon", "second"), Identifier.fromNamespaceAndPath("addon", "third"));
        double reach = frame.nodeSize() / 2D + ResearchMapPlan.GAP;
        for (var tree : List.of(ResearchTrees.shipped(), ResearchTrees.grown(), ResearchTrees.crowded(), ResearchTrees.withAddons()))
        {
            var placed = ThresholdPlace.place(thresholds, ResearchMapPlan.plan(tree, frame), frame);
            for (var threshold : thresholds)
            {
                var root = ThresholdPlace.root(threshold, placed.get(threshold), frame);
                for (var other : thresholds)
                {
                    if (other.equals(threshold))
                        continue;
                    var spot = placed.get(other);
                    for (int i = 0; i + 1 < root.xs().length; i++)
                        assertThat(ThresholdPlace.distanceToSegment(spot.x(), spot.y(), root.xs()[i], root.ys()[i], root.xs()[i + 1], root.ys()[i + 1]))
                                .as("%s from the root of %s in %s", other, threshold, placed).isGreaterThanOrEqualTo(reach);
                }
            }
        }
    }

    @Test
    void root_runsFromTheRimToTheThreshold()
    {
        var frame = ResearchTrees.frame();
        var spot = new ResearchMapPlan.Spot(6, -60);
        var root = ThresholdPlace.root(THRESHOLD, spot, frame);
        assertThat(root.parent()).isNull();
        assertThat(root.xs()).hasSize(ResearchMapPlan.LINK_PIECES + 1);
        double rim = Math.hypot(root.xs()[0] / frame.eyeHalfWidth(), root.ys()[0] / frame.eyeHalfHeight());
        assertThat(rim).isCloseTo(1, org.assertj.core.data.Offset.offset(1E-3));
        assertThat(root.xs()[ResearchMapPlan.LINK_PIECES]).isEqualTo(6);
        assertThat(root.ys()[ResearchMapPlan.LINK_PIECES]).isEqualTo(-60);
    }
}
