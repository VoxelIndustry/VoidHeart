package net.voxelindustry.voidheart.common.content.armillary;

import com.mojang.serialization.JavaOps;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ArmillaryDepthsTest
{
    private static final UUID OWNER = new UUID(1, 2);
    private static final UUID OTHER = new UUID(3, 4);

    @Test
    void reach_growsOnlyWithOpeningsAtEachDepthInTurn()
    {
        assertThat(ArmillaryDepths.reach(List.of(), 2)).isEqualTo(1);
        assertThat(ArmillaryDepths.reach(List.of(1, 0, 0, 0, 0), 2)).isEqualTo(1);
        assertThat(ArmillaryDepths.reach(List.of(2, 0, 0, 0, 0), 2)).isEqualTo(2);
        // Openings deeper down count for nothing while a shallower depth still lacks them
        assertThat(ArmillaryDepths.reach(List.of(2, 1, 9, 9, 9), 2)).isEqualTo(2);
        assertThat(ArmillaryDepths.reach(List.of(5, 2, 2, 2, 1), 2)).isEqualTo(5);
        assertThat(ArmillaryDepths.reach(List.of(2, 2, 2, 2, 2), 2)).isEqualTo(ArmillaryDepths.STRATA_REACH);
    }

    @Test
    void openings_areKeptPerPlayer()
    {
        var depths = new ArmillaryDepths();
        depths.opened(OWNER, 1);
        depths.opened(OWNER, 1);
        depths.opened(OWNER, 2);

        assertThat(depths.reachOf(OWNER, 2)).isEqualTo(2);
        assertThat(depths.reachOf(OWNER, 1)).isEqualTo(3);
        assertThat(depths.reachOf(OTHER, 2)).isEqualTo(1);

        depths.clear(OWNER);
        assertThat(depths.reachOf(OWNER, 2)).isEqualTo(1);
    }

    @Test
    void grantedReach_neverTakesOpeningsAway()
    {
        var depths = new ArmillaryDepths();
        for (int opening = 0; opening < 3; opening++)
            depths.opened(OWNER, 1);
        depths.grantReach(OWNER, 3, 2);
        assertThat(depths.reachOf(OWNER, 3)).isEqualTo(2);
        assertThat(depths.reachOf(OWNER, 2)).isEqualTo(3);

        depths.grantReach(OTHER, ArmillaryDepths.STRATA_REACH, 2);
        assertThat(depths.reachOf(OTHER, 2)).isEqualTo(ArmillaryDepths.STRATA_REACH);
    }

    @Test
    void openings_surviveASave()
    {
        var depths = new ArmillaryDepths();
        depths.opened(OWNER, 1);
        depths.opened(OWNER, 1);
        depths.opened(OWNER, 2);

        var saved = ArmillaryDepths.CODEC.encodeStart(JavaOps.INSTANCE, depths).getOrThrow();
        var loaded = ArmillaryDepths.CODEC.parse(JavaOps.INSTANCE, saved).getOrThrow();
        assertThat(loaded.reachOf(OWNER, 2)).isEqualTo(2);
        loaded.opened(OWNER, 2);
        assertThat(loaded.reachOf(OWNER, 2)).isEqualTo(3);
    }
}
