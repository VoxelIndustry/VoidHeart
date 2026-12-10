package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Picks which of a district's mobs are elites, as dungeons do, at a share above the deepest bubbles'. The Daedalus' own mobs may be elites too.
 */
public final class DaedalusElites
{
    private DaedalusElites()
    {
    }

    /**
     * Flocks and growths are too slight to lead anything, the Dragoon and the wardens are already the district's keepers, and two blows are tuned to stop just
     * short of a full health bar: the Boulder's slam and the Stalking Wraith's rush, which harder blows would turn into a kill from full health.
     */
    public static boolean canBeElite(DaedalusMob mob)
    {
        return switch (mob)
        {
            case KERNACIAN_DRAGOON, INGROWN, CONDUCTOR, CRIER, DIVER, REGISTRAR, PENDULUM, MALIGNANT_BOULDER, STALKING_WRAITH, EYE_MAW, CRAB_SMALL, BARNACLE, BARNACLE_NEST -> false;
            default -> true;
        };
    }

    /**
     * A Legionary's copies would each bring a partner of their own, so a pair's half never splits. A Wraith Beast glides after its foe at a pace of
     * its own, which no movement speed hastens.
     */
    public static List<EliteAffix> affixes(DaedalusMob mob)
    {
        return Arrays.stream(EliteAffix.values())
                .filter(affix -> mob != DaedalusMob.LEGIONARY || affix != EliteAffix.SPLITTING)
                .filter(affix -> mob != DaedalusMob.WRAITH_BEAST || affix != EliteAffix.HASTENED)
                .toList();
    }

    /**
     * Turns some of the placements into elites, in place: the share of all the mobs among them, the fraction left over rounding up by chance.
     */
    static void assign(List<DaedalusMobPlan.Placement> placements, double share, SplittableRandom random)
    {
        var candidates = new ArrayList<Integer>();
        int mobs = 0;
        for (int index = 0; index < placements.size(); index++)
        {
            var mob = placements.get(index).mob();
            if (!mob.isMob())
                continue;
            mobs++;
            if (canBeElite(mob))
                candidates.add(index);
        }

        double wanted = share * mobs;
        int count = Math.min(candidates.size(), (int) wanted + (random.nextDouble() < wanted - (int) wanted ? 1 : 0));
        for (int picked = 0; picked < count; picked++)
        {
            int index = candidates.remove(random.nextInt(candidates.size()));
            var placement = placements.get(index);
            var affixes = affixes(placement.mob());
            placements.set(index, placement.asElite(affixes.get(random.nextInt(affixes.size()))));
        }
    }
}
