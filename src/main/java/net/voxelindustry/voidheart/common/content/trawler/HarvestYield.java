package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VisitationBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What a harvested bubble leaves in the trawler's hold, before the items of those who died in it: its knowledge as World Threads, its insights as
 * the insight items, deeper bubbles giving the larger ones, one World Kernel and the fragments of the Shores mosaic, more for larger bubbles. Pure, from
 * the bubble's depth and size alone, save the rare Strand of Creation, which {@link #strands} rolls for, and now and then a scion of the bubble's
 * flora, which {@link #scion} picks.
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
        return of(depth, size, false);
    }

    /**
     * @param visited whether the head of the visitation at its anchor was slain, which swells its knowledge and insights by
     *                {@link VisitationBalance#HARVEST_SHARE}
     */
    public static HarvestYield of(int depth, DungeonSize size, boolean visited)
    {
        double scale = TrawlBalance.harvestScale(size);
        double knowledge = TrawlBalance.harvestKnowledge(depth) * scale * (visited ? 1 + VisitationBalance.HARVEST_SHARE : 1);
        int threads = (int) Math.round(knowledge / TrawlBalance.THREAD_KNOWLEDGE);

        var counts = new int[Insight.values().length];
        double insights = TrawlBalance.harvestInsights(depth) * scale;
        deal(counts, depth, Math.round(insights));
        // Dealt apart, so the share always comes as at least one more item rather than vanishing in the rounding of the whole
        if (visited)
            deal(counts, depth, Math.max(Insight.IDEA.least, Math.round(insights * VisitationBalance.HARVEST_SHARE)));
        return new HarvestYield(threads, counts[Insight.IDEA.ordinal()], counts[Insight.SPARK.ordinal()], counts[Insight.BREAKTHROUGH.ordinal()], 1,
                TrawlBalance.harvestFragments(size));
    }

    /** Deals that many insights out as items, the largest the depth gives first. */
    private static void deal(int[] counts, int depth, double left)
    {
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
    }

    /**
     * @param roll a uniform roll in [0, 1)
     * @return the Strands of Creation a harvest of a bubble this deep gives: one, by a chance growing with depth, else none
     */
    public static int strands(int depth, double roll)
    {
        return roll < TrawlBalance.strandChance(depth) ? 1 : 0;
    }

    /**
     * @return the warp shards a harvest of a bubble this deep gives one who has read the last folio: one, by a chance growing with depth, else none
     */
    public static int warpShards(int depth, double roll)
    {
        return roll < TrawlBalance.warpShardChance(depth) ? 1 : 0;
    }

    /** The wild growth each theme's bubbles hold, whose scion a harvest may give. */
    public static List<WildStock.Source> flora(DungeonTheme theme)
    {
        return switch (theme)
        {
            case FOREST -> List.of(WildStock.Source.SNARE_ROOT);
            case MYCOSIS -> List.of(WildStock.Source.EMBER_MYCELIUM, WildStock.Source.SPORE_PUFFBALL);
            case DEPTHS -> List.of(WildStock.Source.STILL_KELP, WildStock.Source.DRIFT_ALGAE, WildStock.Source.STILL_ANEMONE, WildStock.Source.TUBE_WORMS,
                    WildStock.Source.GLOW_ALGAE, WildStock.Source.LUMEN_CORAL);
            case CATHEDRAL -> List.of(WildStock.Source.NAVE_IVY);
            case FOUNDRY -> List.of(WildStock.Source.CLINKER_MOSS);
            case PALACE -> List.of(WildStock.Source.GILT_CLOVER);
            case TEMPLE -> List.of(WildStock.Source.CENSER_WEED);
            case RIME -> List.of(WildStock.Source.RIME_LICHEN);
            case GLASSED -> List.of(WildStock.Source.CINDER_RUSH);
            case SALT_PITS -> List.of(WildStock.Source.BRINE_WORT);
            case GEODE -> List.of(WildStock.Source.GEODE_MOSS);
            case THEATRE -> List.of(WildStock.Source.CURTAIN_VINE);
            case MONASTERY -> List.of(WildStock.Source.CLOISTER_BALM);
        };
    }

    /**
     * @param roll a uniform roll in [0, 1)
     * @return the flora a harvest of a bubble of this theme gives a scion of, by {@link TrawlBalance#FLORA_SCION_CHANCE}, the roll also picking which;
     * null for none
     */
    public static WildStock.@Nullable Source scion(DungeonTheme theme, double roll)
    {
        var flora = flora(theme);
        if (flora.isEmpty() || roll >= TrawlBalance.FLORA_SCION_CHANCE)
            return null;
        return flora.get(Math.min(flora.size() - 1, (int) (roll / TrawlBalance.FLORA_SCION_CHANCE * flora.size())));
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
