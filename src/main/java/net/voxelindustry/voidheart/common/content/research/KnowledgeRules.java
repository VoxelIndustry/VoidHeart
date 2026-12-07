package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.Map;

/**
 * @param insightStep  share of the first insight's price each insight bought adds to the next, so prices climb in a straight line
 * @param loomCut      share of that step a Void Loom takes away
 * @param cogitants    how many Cogitants around a repository count at most
 * @param proxyStrain  strain each Meat Proxy bears
 * @param proxies      how many Meat Proxies around a repository count at most
 * @param proxyInsightsPerHour insights each counted Meat Proxy makes in an hour
 * @param resonancePerResearch share of a research's insight price each finished research of its constellation takes away
 * @param resonanceFloor share of its insight price a research never falls below
 * @param boundlessColumns how many boundless columns around a repository count at most
 * @param pace         how feeding recovers, what the Archive's engines grow with, and how momentum builds
 * @param columns      how many plain Knowledge Columns around a repository count at most, replacing what research allows; 0 leaves it to research
 */
public record KnowledgeRules(double baseRate, double baseCap, double insightBaseCost, double insightStep, double loomCut, int cogitants, int proxyStrain,
                             int proxies, double proxyInsightsPerHour, double resonancePerResearch, double resonanceFloor, int boundlessColumns, Pace pace,
                             int columns)
{
    /**
     * @param feedRecoveryMinutes   game minutes for something fed to recover one step of what it gives
     * @param varietyWindowMinutes  game minutes the different things fed count toward a Cogitant's variety
     * @param cogitantVarietyStep   share of a Cogitant's rate each different thing fed adds
     * @param cogitantVarietyMax    most variety adds, as a share of a Cogitant's rate
     * @param steadyPerResearch     share of all income Steady Mind adds per finished research
     * @param outsidePerDiscovery   share of all income Thought from Outside adds per discovery
     * @param momentumStepMinutes   game minutes of running for momentum to rise a step
     * @param momentumPerStep       share of progress speed each step adds
     * @param momentumSteps         most steps momentum reaches; an empty slot loses it as fast as it was built, so a research started soon after a
     *                              finish takes it up
     */
    public record Pace(double feedRecoveryMinutes, double varietyWindowMinutes, double cogitantVarietyStep, double cogitantVarietyMax, double steadyPerResearch,
                       double outsidePerDiscovery, double momentumStepMinutes, double momentumPerStep, int momentumSteps)
    {
        public static final Pace DEFAULT = new Pace(40, 360, 0.1, 2, 0.015, 0.01, 15, 0.1, 3);
    }

    public KnowledgeRules(double baseRate, double baseCap, double insightBaseCost, double insightStep)
    {
        this(baseRate, baseCap, insightBaseCost, insightStep, 0.25, 12, 10, 3, 1.5, 0.04, 0.5, 4, Pace.DEFAULT, 0);
    }

    /** The step between insight prices with that many cuts taken from it, each the Void Loom's share of it, so that two take twice as much. */
    public double insightStep(int cuts)
    {
        return insightStep * Math.max(0, 1 - loomCut * cuts);
    }

    /** How much knowledge each insight bought adds to the price of the next, with that many cuts taken. */
    public double insightIncrement(int cuts)
    {
        return insightBaseCost * insightStep(cuts);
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
        return insightBaseCost * (1 + insightStep(cuts) * bought);
    }

    /** What revealing a research costs, lowered by what is already finished in its constellation. */
    public int insightPrice(Research research, Collection<Identifier> completed, Map<Identifier, Research> tree)
    {
        return KnowledgeMath.resonantPrice(research.insightCost(), KnowledgeMath.finishedIn(research.constellation(), completed, tree), resonancePerResearch,
                resonanceFloor);
    }
}
