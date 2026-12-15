package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.trawler.AnchorWaves;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonElites;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobTable;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * The waves Suffering's aftermath disgorges from a scar: {@link ReactorBalance#SCAR_WAVES} of them, two minutes apart from the failure, each of one
 * armillary theme's mobs at a depth set by the Suffering held, with as many elites as that depth gives, and never a head mob. The theme follows from
 * the scar, so a reload draws the same. Pure, so it is unit tested.
 */
public final class ScarWaves
{
    private ScarWaves()
    {
    }

    /**
     * @return how many waves should have come by that tick, none for a scar that burned anything but Suffering
     */
    public static int due(ReactorScar scar, long tick)
    {
        if (scar.aftermath() != ReactorEssence.SUFFERING || !scar.aftermathAt(tick))
            return 0;
        var elapsed = Math.max(0, tick - scar.start());
        return (int) Math.min(ReactorBalance.SCAR_WAVES, 1 + elapsed / ReactorBalance.SCAR_WAVE_INTERVAL);
    }

    public static DungeonTheme theme(ReactorScar scar)
    {
        var themes = DungeonTheme.values();
        return themes[Math.floorMod(RandomSource.create(seed(scar)).nextInt(), themes.length)];
    }

    public static int depth(ReactorScar scar)
    {
        return Math.round(ReactorBalance.SCAR_WAVE_MIN_DEPTH + (ReactorBalance.SCAR_WAVE_MAX_DEPTH - ReactorBalance.SCAR_WAVE_MIN_DEPTH) * scar.essenceFill());
    }

    public static int size(ReactorScar scar)
    {
        return Math.round(ReactorBalance.SCAR_WAVE_MIN_SIZE + (ReactorBalance.SCAR_WAVE_MAX_SIZE - ReactorBalance.SCAR_WAVE_MIN_SIZE) * scar.essenceFill());
    }

    /**
     * The mobs of one wave, a flock counting one for each of its members.
     */
    public static List<AnchorWaves.Arrival> compose(ReactorScar scar, RandomSource random)
    {
        var depth = depth(scar);
        var roster = DungeonMobTable.roster(theme(scar), depth).stream().filter(AnchorWaves::canCome).toList();
        var placements = new ArrayList<DungeonMobTable.Placement>();
        int size = size(scar);
        while (placements.size() < size && !roster.isEmpty())
        {
            var mob = DungeonMobTable.pick(roster, random);
            int group = Math.min(Math.max(1, mob.groupSize), size - placements.size());
            for (int member = 0; member < group; member++)
                placements.add(new DungeonMobTable.Placement(mob, 0, 0, 0, Direction.UP, 0, null));
        }
        DungeonElites.assign(placements, depth, random);
        return placements.stream().map(placement -> new AnchorWaves.Arrival(placement.mob(), placement.elite())).toList();
    }

    private static long seed(ReactorScar scar)
    {
        return scar.start() * 31 + scar.x() * 961L + scar.y() * 29_791L + scar.z();
    }
}
