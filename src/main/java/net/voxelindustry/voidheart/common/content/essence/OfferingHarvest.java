package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import net.voxelindustry.voidheart.mixin.ExperienceOrbAccessor;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * Offering essence, experience given up. A collector attuned to it with a bottle o' enchanting or an Experience Skull drinks the experience orbs that
 * come near it, whole or not at all, and draws from the Experience Skulls in its reach, nearest first.
 */
public final class OfferingHarvest
{
    /**
     * Ticks between a collector's drinks.
     */
    public static final int DRAW_TICKS = 20;

    /**
     * How far from a collector orbs are drunk and skulls drawn from, as far as the altar once reached for skulls.
     */
    public static final int RANGE = 4;

    /**
     * Offering an experience point is worth. Guess.
     */
    public static final int PER_POINT = 5;

    /**
     * Offering asked where an experience point was asked before, by rites, the Mending Altar and the heart cradle: twice what a point gives, so each costs
     * twice the experience it did.
     */
    public static final int PRICE_PER_POINT = 2 * PER_POINT;

    /**
     * Experience points a collector draws from skulls each time it drinks. Guess.
     */
    public static final int SKULL_POINTS_PER_DRAW = 20;

    private OfferingHarvest()
    {
    }

    /**
     * @return Offering this many experience points give
     */
    public static long essenceOf(long points)
    {
        return points * PER_POINT;
    }

    /**
     * @return Offering asked in place of this many experience points
     */
    public static long priceOf(long points)
    {
        return points * PRICE_PER_POINT;
    }

    /**
     * @return whole experience points that fit in this much room
     */
    public static int pointsFitting(int space)
    {
        return Math.max(0, space / PER_POINT);
    }

    public static void tick(ServerLevel level, RavenousCollectorTile collector)
    {
        var pos = collector.getBlockPos();
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), DRAW_TICKS) != 0)
            return;

        boolean drank = drinkOrbs(level, collector);
        drawFromSkulls(level, collector);
        if (drank)
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 0.7F);
    }

    /**
     * Drinks the orbs in reach that fit whole, a merged orb with all it stands for.
     */
    private static boolean drinkOrbs(ServerLevel level, RavenousCollectorTile collector)
    {
        var pos = collector.getBlockPos();
        boolean drank = false;
        for (var orb : level.getEntitiesOfClass(ExperienceOrb.class, new AABB(pos).inflate(RANGE)))
        {
            if (orb.isRemoved())
                continue;
            long essence = essenceOf((long) orb.getValue() * ((ExperienceOrbAccessor) orb).voidheart$count());
            if (essence <= 0 || essence > collector.storage().spaceLeft())
                continue;
            collector.draw(EssenceRegistry.OFFERING, (int) essence, orb.blockPosition());
            orb.discard();
            drank = true;
        }
        return drank;
    }

    /**
     * Draws up to {@link #SKULL_POINTS_PER_DRAW} points from the skulls in reach, nearest first, as much as fits whole.
     */
    private static void drawFromSkulls(ServerLevel level, RavenousCollectorTile collector)
    {
        int budget = Math.min(SKULL_POINTS_PER_DRAW, pointsFitting(collector.storage().spaceLeft()));
        if (budget <= 0)
            return;

        var pos = collector.getBlockPos();
        var skulls = new ArrayList<ExperienceSkullTile>();
        RelayNetwork.forEachTileInRange(level, pos, RANGE, tile ->
        {
            if (tile instanceof ExperienceSkullTile skull && skull.getExperience() > 0)
                skulls.add(skull);
        });
        var center = Vec3.atCenterOf(pos);
        skulls.sort(Comparator.comparingDouble(skull -> Vec3.atCenterOf(skull.getBlockPos()).distanceToSqr(center)));

        for (var skull : skulls)
        {
            if (budget <= 0)
                break;
            int points = Math.min(budget, skull.getExperience());
            int drawn = collector.draw(EssenceRegistry.OFFERING, (int) essenceOf(points), skull.getBlockPos());
            int taken = drawn / PER_POINT;
            skull.setExperience(skull.getExperience() - taken);
            skull.setChanged();
            budget -= taken;
        }
    }
}
