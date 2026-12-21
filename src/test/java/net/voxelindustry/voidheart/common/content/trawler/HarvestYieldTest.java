package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.content.trawler.visitation.VisitationBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HarvestYieldTest
{
    @Test
    void threads_holdTheDepthsKnowledge_scaledBySize()
    {
        assertThat(HarvestYield.of(1, DungeonSize.SMALL).knowledge()).isEqualTo(2_000);
        assertThat(HarvestYield.of(5, DungeonSize.SMALL).knowledge()).isEqualTo(10_000);
        assertThat(HarvestYield.of(1, DungeonSize.MEDIUM).knowledge()).isEqualTo(2_500);
        assertThat(HarvestYield.of(5, DungeonSize.LARGE).knowledge()).isEqualTo(15_000);
    }

    @Test
    void insights_comeCloseToTheDepthsShare()
    {
        int[] expected = { 4, 6, 9, 12, 16 };
        for (var size : DungeonSize.values())
        {
            for (int depth = 1; depth <= TrawlBalance.MAX_DEPTH; depth++)
            {
                double target = Math.round(expected[depth - 1] * TrawlBalance.harvestScale(size));
                assertThat(HarvestYield.of(depth, size).insights()).as("depth %s %s", depth, size).isCloseTo(target, within(2.5));
            }
        }
    }

    @Test
    void deeperBubbles_giveTheLargerInsights()
    {
        var shallow = HarvestYield.of(1, DungeonSize.SMALL);
        assertThat(shallow.sparks()).isZero();
        assertThat(shallow.breakthroughs()).isZero();
        assertThat(shallow.ideas()).isPositive();

        assertThat(HarvestYield.of(2, DungeonSize.SMALL).sparks()).isPositive();
        assertThat(HarvestYield.of(3, DungeonSize.SMALL).breakthroughs()).isZero();
        assertThat(HarvestYield.of(4, DungeonSize.SMALL).breakthroughs()).isPositive();
        assertThat(HarvestYield.of(5, DungeonSize.LARGE).breakthroughs()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void everyHarvest_givesOneKernel()
    {
        for (var size : DungeonSize.values())
            assertThat(HarvestYield.of(3, size).kernels()).isEqualTo(1);
    }

    @Test
    void largerBubbles_giveMoreMosaicFragments()
    {
        assertThat(HarvestYield.of(1, DungeonSize.SMALL).fragments()).isEqualTo(1);
        assertThat(HarvestYield.of(3, DungeonSize.MEDIUM).fragments()).isEqualTo(2);
        assertThat(HarvestYield.of(5, DungeonSize.LARGE).fragments()).isEqualTo(4);
    }

    @Test
    void aStrandOfCreationIsRareAndLikelierDeeper()
    {
        for (int depth = 1; depth < TrawlBalance.MAX_DEPTH; depth++)
            assertThat(TrawlBalance.strandChance(depth + 1)).isGreaterThan(TrawlBalance.strandChance(depth));
        assertThat(TrawlBalance.strandChance(TrawlBalance.MAX_DEPTH)).isLessThan(0.5);
        assertThat(HarvestYield.strands(1, 0.99)).isZero();
        assertThat(HarvestYield.strands(1, 0)).isEqualTo(1);
        assertThat(HarvestYield.strands(5, TrawlBalance.strandChance(5) - 0.01)).isEqualTo(1);
    }

    @Test
    void aBubbleWithFloraNowAndThenGivesAScionOfEachOfIt()
    {
        var picked = new HashSet<WildStock.Source>();
        for (int step = 0; step < 1000; step++)
            picked.add(HarvestYield.scion(DungeonTheme.DEPTHS, step / 1000D));
        assertThat(picked).containsAll(HarvestYield.flora(DungeonTheme.DEPTHS));
        assertThat(picked.contains(null)).isTrue();
        assertThat(HarvestYield.scion(DungeonTheme.FOREST, TrawlBalance.FLORA_SCION_CHANCE))
                .isNull();
        assertThat(HarvestYield.scion(DungeonTheme.FOREST, 0))
                .isEqualTo(WildStock.Source.SNARE_ROOT);
    }

    @Test
    void warpShards_givenARoll_thenOneByAChanceGrowingWithDepth()
    {
        assertThat(HarvestYield.warpShards(1, 0.99)).isZero();
        assertThat(HarvestYield.warpShards(1, 0)).isEqualTo(1);
        assertThat(HarvestYield.warpShards(5, TrawlBalance.warpShardChance(5) - 0.01)).isEqualTo(1);
        for (int depth = 2; depth <= TrawlBalance.MAX_DEPTH; depth++)
            assertThat(TrawlBalance.warpShardChance(depth)).isGreaterThan(TrawlBalance.warpShardChance(depth - 1));
    }

    @Test
    void aSlainVisitationHead_swellsKnowledgeAndInsights_butNotTheKernelOrFragments()
    {
        for (var size : DungeonSize.values())
        {
            for (int depth = 1; depth <= TrawlBalance.MAX_DEPTH; depth++)
            {
                var plain = HarvestYield.of(depth, size);
                var visited = HarvestYield.of(depth, size, true);
                assertThat(visited.knowledge()).as("depth %s %s", depth, size)
                        .isCloseTo((int) (plain.knowledge() * (1 + VisitationBalance.HARVEST_SHARE)), within(TrawlBalance.THREAD_KNOWLEDGE));
                assertThat(visited.insights()).as("depth %s %s", depth, size).isGreaterThan(plain.insights());
                assertThat(visited.kernels()).isEqualTo(plain.kernels());
                assertThat(visited.fragments()).isEqualTo(plain.fragments());
            }
        }
    }
}
