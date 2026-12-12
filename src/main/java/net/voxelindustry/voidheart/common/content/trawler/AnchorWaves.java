package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonElites;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobTable;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The waves a set anchor draws from its bubble: when they come, how many mobs each brings and which. They are the bubble's own roster, with as many
 * elites as its depth gives its own mobs, and the theme's head mob comes with the last. Pure, so it is unit tested.
 */
public final class AnchorWaves
{
    /** A mob a wave brings, an elite when it carries a trait. */
    public record Arrival(DungeonMob mob, @Nullable EliteAffix elite)
    {
    }

    private AnchorWaves()
    {
    }

    /** @return how many waves should have come once an anchor at that depth has charged for that many ticks */
    public static int due(int charge, int depth)
    {
        if (charge < TrawlBalance.WAVE_FIRST_TICKS)
            return 0;
        int last = TrawlBalance.setChargeTicks(depth) - 1;
        return 1 + (Math.min(charge, last) - TrawlBalance.WAVE_FIRST_TICKS) / TrawlBalance.WAVE_INTERVAL_TICKS;
    }

    /** @return how many waves an anchor at that depth draws in all */
    public static int count(int depth)
    {
        return due(TrawlBalance.setChargeTicks(depth) - 1, depth);
    }

    /** @return how many mobs that wave brings against that many players standing by, the first wave being 0: one more for each past the first */
    public static int size(int wave, int defenders)
    {
        return TrawlBalance.WAVE_SIZE + wave / TrawlBalance.WAVE_GROWTH_EVERY + Math.max(0, defenders - 1);
    }

    /** @return the theme's head mob, or null for a theme whose head waits hidden where it is rather than coming to a call */
    public static @Nullable DungeonMob headMob(DungeonTheme theme)
    {
        return switch (theme)
        {
            case CATHEDRAL -> DungeonMob.CANTOR;
            case FOUNDRY -> DungeonMob.FOREMAN;
            case PALACE -> DungeonMob.SENESCHAL;
            case TEMPLE -> DungeonMob.UNDERTOW;
            case FOREST -> null;
            case MYCOSIS -> DungeonMob.CAP_MOTHER;
            case DEPTHS -> DungeonMob.COLONY;
            case RIME -> DungeonMob.AUROCHS;
            case GLASSED -> DungeonMob.SANDCLAD;
            case SALT_PITS -> DungeonMob.PENITENT;
            case GEODE -> DungeonMob.PEACOCK;
            case THEATRE -> DungeonMob.UNDERSTUDY;
            case MONASTERY -> DungeonMob.LAMMERGEIER;
        };
    }

    /**
     * Barnacles hold to their rock and statues to their plinths, so neither can be sent anywhere.
     */
    public static boolean canCome(DungeonMob mob)
    {
        return mob.weight > 0 && mob != DungeonMob.BARNACLE && mob != DungeonMob.SENTINEL_STATUE;
    }

    /**
     * @param depth the bubble's depth, which sets its roster and its share of elites
     * @return the mobs of that wave, a flock counting one for each of its members, with the head mob on top in the last
     */
    public static List<Arrival> compose(DungeonTheme theme, int depth, int wave, int defenders, RandomSource random)
    {
        var roster = DungeonMobTable.roster(theme, depth).stream().filter(AnchorWaves::canCome).toList();
        var placements = new ArrayList<DungeonMobTable.Placement>();
        int size = size(wave, defenders);
        while (placements.size() < size && !roster.isEmpty())
        {
            var mob = DungeonMobTable.pick(roster, random);
            int group = Math.min(mob.groupSize, size - placements.size());
            for (int member = 0; member < group; member++)
                placements.add(new DungeonMobTable.Placement(mob, 0, 0, 0, Direction.UP, 0));
        }
        DungeonElites.assign(placements, depth, random);

        var arrivals = new ArrayList<Arrival>();
        placements.forEach(placement -> arrivals.add(new Arrival(placement.mob(), placement.elite())));
        var head = headMob(theme);
        if (head != null && wave == count(depth) - 1)
            arrivals.add(new Arrival(head, null));
        return arrivals;
    }
}
