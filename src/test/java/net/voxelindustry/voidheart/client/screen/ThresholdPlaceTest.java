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
