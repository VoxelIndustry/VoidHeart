package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.Map;

/**
 * @param loomCut      share of the growth of insight prices a Void Loom takes away
 * @param cogitants    how many Cogitants around a repository count at most
 * @param proxyStrain  strain each Meat Proxy bears
 * @param proxies      how many Meat Proxies around a repository count at most
 * @param proxyInsightsPerHour insights each counted Meat Proxy makes in an hour
 * @param resonancePerResearch share of a research's insight price each finished research of its constellation takes away
 * @param resonanceFloor share of its insight price a research never falls below
 * @param boundlessColumns how many boundless columns around a repository count at most
 */
public record KnowledgeRules(double baseRate, double baseCap, double insightBaseCost, double insightGrowth, double loomCut, int cogitants, int proxyStrain,
                             int proxies, double proxyInsightsPerHour, double resonancePerResearch, double resonanceFloor, int boundlessColumns)
{
    public KnowledgeRules(double baseRate, double baseCap, double insightBaseCost, double insightGrowth)
    {
        this(baseRate, baseCap, insightBaseCost, insightGrowth, 0.25, 12, 10, 3, 1.5, 0.04, 0.5, 4);
    }

    public double insightGrowth(boolean loom)
    {
        return insightGrowth(loom ? 1 : 0);
    }

    /** The growth of insight prices with that many cuts taken from it, each the Void Loom's share of it, so that two take twice as much. */
    public double insightGrowth(int cuts)
    {
        return 1 + (insightGrowth - 1) * Math.max(0, 1 - loomCut * cuts);
    }

    public double insightCost(int bought)
    {
        return insightCost(bought, 0);
    }

    public double insightCost(int bought, boolean loom)
    {
        return insightCost(bought, loom ? 1 : 0);
    }

    public double insightCost(int bought, int cuts)
    {
        return insightBaseCost * Math.pow(insightGrowth(cuts), bought);
    }

    /** What revealing a research costs, lowered by what is already finished in its constellation. */
    public int insightPrice(Research research, Collection<Identifier> completed, Map<Identifier, Research> tree)
    {
        return KnowledgeMath.resonantPrice(research.insightCost(), KnowledgeMath.finishedIn(research.constellation(), completed, tree), resonancePerResearch,
                resonanceFloor);
    }
}
