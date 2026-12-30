package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.nbt.NbtOps;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class HarvestMiniatureTest
{
    private static final int VOXELS = HarvestMiniature.SIDE * HarvestMiniature.SIDE * HarvestMiniature.SIDE;

    private static final Map<DungeonBlueprint, DungeonPlan> PLANS = new ConcurrentHashMap<>();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static DungeonPlan plan(DungeonBlueprint blueprint)
    {
        return PLANS.computeIfAbsent(blueprint, DungeonPlan::generate);
    }

    static Stream<Arguments> dungeons()
    {
        return AnchorSiteTest.blueprints().stream().map(Arguments::of);
    }

    /** Enough stands to read as a dungeon, it goes at an even pace, and never fills the bubble as the rock round its rooms would. */
    @ParameterizedTest
    @MethodSource("dungeons")
    void everyDungeon_standsAndGoesEvenly(DungeonBlueprint blueprint)
    {
        var miniature = HarvestMiniature.of(plan(blueprint));
        var perRank = new int[HarvestMiniature.RANKS + 1];
        int standing = 0;
        for (int voxel = 0; voxel < VOXELS; voxel++)
        {
            int rank = miniature.rank(voxel);
            perRank[rank]++;
            if (rank == 0)
                continue;
            standing++;
        }
        assertThat(standing).isGreaterThan(HarvestMiniature.RANKS);
        assertThat(standing).isLessThan(VOXELS / 2);
        int most = 0;
        for (int rank = 1; rank <= HarvestMiniature.RANKS; rank++)
        {
            assertThat(perRank[rank]).as("voxels of rank %s", rank).isPositive();
            most = Math.max(most, perRank[rank]);
        }
        assertThat(most).isLessThanOrEqualTo(standing / HarvestMiniature.RANKS + 1);
    }

    /** What goes sooner in the haul goes sooner here, the entry room last. */
    @ParameterizedTest
    @MethodSource("dungeons")
    void voxels_goInTheOrderOfTheHaul(DungeonBlueprint blueprint)
    {
        var plan = plan(blueprint);
        var miniature = HarvestMiniature.of(plan);
        var tear = HaulTear.of(plan, AnchorSite.of(plan));
        int scale = blueprint.size().edge() / HarvestMiniature.SIDE;
        var latest = new int[HarvestMiniature.RANKS + 2];
        var earliest = new int[HarvestMiniature.RANKS + 2];
        java.util.Arrays.fill(earliest, Integer.MAX_VALUE);
        for (int voxel = 0; voxel < VOXELS; voxel++)
        {
            int rank = miniature.rank(voxel);
            if (rank == 0)
                continue;
            int time = tear.removalAt(HarvestMiniature.x(voxel) * scale + scale / 2, HarvestMiniature.y(voxel) * scale + scale / 2, HarvestMiniature.z(voxel) * scale + scale / 2);
            latest[rank] = Math.max(latest[rank], time);
            earliest[rank] = Math.min(earliest[rank], time);
        }
        for (int rank = 1; rank < HarvestMiniature.RANKS; rank++)
            assertThat(latest[rank]).as("rank %s", rank).isLessThanOrEqualTo(earliest[rank + 1]);
    }

    /** A voxel's material is kept in one byte. */
    @Test
    void materials_fitInAByte()
    {
        assertThat(net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.values().length).isLessThanOrEqualTo(0x100);
    }

    @Test
    void saving_keepsEveryVoxel()
    {
        var miniature = HarvestMiniature.of(DungeonPlan.generate(AnchorSiteTest.blueprints().getFirst()));
        var saved = HarvestMiniature.CODEC.encodeStart(NbtOps.INSTANCE, miniature).getOrThrow();
        assertThat(HarvestMiniature.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().matches(miniature)).isTrue();
        // Encoding again reads the same bytes, none left half read
        assertThat(HarvestMiniature.CODEC.encodeStart(NbtOps.INSTANCE, miniature).getOrThrow()).isEqualTo(saved);
    }
}
