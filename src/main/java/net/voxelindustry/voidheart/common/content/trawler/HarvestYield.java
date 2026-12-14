package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;

/**
 * What a harvested bubble leaves in the trawler's hold, before the items of those who died in it: its knowledge as World Threads, its insights as
 * the insight items, deeper bubbles giving the larger ones, one World Kernel and the fragments of the Shores mosaic, more for larger bubbles. Pure, from
 * the bubble's depth and size alone, save the rare Strand of Creation, which {@link #strands} rolls for.
 */
public record HarvestYield(int threads, int ideas, int sparks, int breakthroughs, int kernels, int fragments)
{
    /** The insight items' ranges, as {@code InsightItem} reads them: an Idea about the Void, a Spark of Understanding, a Tainted Breakthrough. */
    public enum Insight
    {
        IDEA(1, 2, 1),
        SPARK(4, 6, 2),
        BREAKTHROUGH(10, 15, 4);

        public final int least;
        public final int most;
        /** The shallowest bubble that gives it. */
        public final int depth;

        Insight(int least, int most, int depth)
        {
            this.least = least;
            this.most = most;
            this.depth = depth;
        }

        public double mean()
        {
            return (least + most) / 2D;
        }
    }

    public static HarvestYield of(int depth, DungeonSize size)
    {
        double scale = TrawlBalance.harvestScale(size);
        int threads = (int) Math.round(TrawlBalance.harvestKnowledge(depth) * scale / TrawlBalance.THREAD_KNOWLEDGE);
        double left = Math.round(TrawlBalance.harvestInsights(depth) * scale);

        var counts = new int[Insight.values().length];
        var kinds = Insight.values();
        for (int kind = kinds.length - 1; kind >= 0; kind--)
        {
            var insight = kinds[kind];
            if (depth < insight.depth)
                continue;
            while (left >= insight.least)
            {
                counts[kind]++;
                left -= insight.mean();
            }
        }
        return new HarvestYield(threads, counts[Insight.IDEA.ordinal()], counts[Insight.SPARK.ordinal()], counts[Insight.BREAKTHROUGH.ordinal()], 1,
                TrawlBalance.harvestFragments(size));
    }

    /**
     * @param roll a uniform roll in [0, 1)
     * @return the Strands of Creation a harvest of a bubble this deep gives: one, by a chance growing with depth, else none
     */
    public static int strands(int depth, double roll)
    {
        return roll < TrawlBalance.strandChance(depth) ? 1 : 0;
    }

    /** @return the insights the items give on average */
    public double insights()
    {
        return ideas * Insight.IDEA.mean() + sparks * Insight.SPARK.mean() + breakthroughs * Insight.BREAKTHROUGH.mean();
    }

    /** @return the knowledge the threads hold */
    public int knowledge()
    {
        return threads * TrawlBalance.THREAD_KNOWLEDGE;
    }
}
