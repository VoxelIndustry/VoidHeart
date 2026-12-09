package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Picks which of a dungeon's mobs are elites and the trait each carries. The deeper the dungeon, the larger their share.
 */
public final class DungeonElites
{
    private DungeonElites()
    {
    }

    /**
     * Flocks and growths are too slight to lead anything.
     */
    public static boolean canBeElite(DungeonMob mob)
    {
        // A head mob is one of its kind as it stands, never made more of
        return mob != DungeonMob.EYE_MAW && mob != DungeonMob.CRAB_SMALL && mob != DungeonMob.BARNACLE && mob != DungeonMob.FOREMAN && mob != DungeonMob.SENESCHAL
                && mob != DungeonMob.AUROCHS && mob != DungeonMob.PENITENT && mob != DungeonMob.SANDCLAD
                && mob != DungeonMob.PEACOCK && mob != DungeonMob.UNDERSTUDY && mob != DungeonMob.CANTOR
                && mob != DungeonMob.UNDERTOW && mob != DungeonMob.CAP_MOTHER && mob != DungeonMob.COLONY
                && mob != DungeonMob.LAMMERGEIER;
    }

    public static List<EliteAffix> affixes(DungeonMob mob)
    {
        // A large eye maw only looses its brood, so it has no blows of its own to drain or wither with
        boolean blows = mob != DungeonMob.LARGE_EYE_MAW;
        return Arrays.stream(EliteAffix.values()).filter(affix -> blows || !affix.needsBlows()).toList();
    }

    /**
     * How many of so many mobs are elites, the fraction left over rounding up by chance.
     */
    public static int count(int difficulty, int mobs, RandomSource random)
    {
        double wanted = DungeonBalance.ELITE_SHARE[difficulty - DungeonAddress.MIN_DIFFICULTY] * mobs;
        int whole = (int) wanted;
        return whole + (random.nextDouble() < wanted - whole ? 1 : 0);
    }

    /**
     * Turns some of the placements into elites, in place.
     */
    public static void assign(List<DungeonMobTable.Placement> placements, int difficulty, RandomSource random)
    {
        var candidates = new ArrayList<Integer>();
        for (int i = 0; i < placements.size(); i++)
        {
            if (canBeElite(placements.get(i).mob()))
                candidates.add(i);
        }

        int wanted = Math.min(candidates.size(), count(difficulty, placements.size(), random));
        for (int picked = 0; picked < wanted; picked++)
        {
            int index = candidates.remove(random.nextInt(candidates.size()));
            var placement = placements.get(index);
            var affixes = affixes(placement.mob());
            placements.set(index, placement.asElite(affixes.get(random.nextInt(affixes.size()))));
        }
    }
}
