package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

/**
 * Tide-stride: a frame closed over Firmament leggings or boots wades the Shores' tide of nothing and the Ferryman's hall tide while that tide hasn't come
 * too far in, unhurt, undrawn and out of the Backwashes' reach, paying for each tick it stands in it, until it goes limp. With both pieces it wades a
 * tide rising or falling, with one only while it is less than half in; at high water the tide takes the frame as it takes anyone. The tide stands the
 * same height over the strand however far in it has come, so how far in it has come is what its height means here.
 */
public final class TideStride
{
    /** How far round a wearer a Ferryman's hall is looked for: past the hall's whole length, so its far end still finds the Ferryman at the throne. */
    private static final double HALL_NEAR = 64;

    private TideStride()
    {
    }

    /** Whether the player wades a tide in their frame right now: they stand in one, and it hasn't come in further than their pieces let them wade. */
    public static boolean wading(Player player)
    {
        // A limp frame has nothing left to wade on
        if (player.isSpectator() || ArmorWear.limp(player))
            return false;
        var under = UnderFrames.of(player);
        if (under.strideReach() <= 0)
            return false;
        float reach = reachOver(player);
        return !Float.isNaN(reach) && under.wades(reach);
    }

    /** How far in the tide the player stands in has come, coast's or hall's, 0 at low water and 1 at high, or NaN out of every tide. */
    public static float reachOver(Player player)
    {
        if (player.level().dimension() != VoidShores.WORLD_KEY)
            return Float.NaN;
        double time = ShoresClocks.tideTime(player.level());
        if (ShoresTide.inTide(time, player.getY(), player.getZ()))
            return ShoresTide.reach(time);
        for (var ferryman : player.level().getEntitiesOfClass(Ferryman.class, player.getBoundingBox().inflate(HALL_NEAR)))
            if (ferryman.inTide(player.getX(), player.getY(), player.getZ()))
                return ferryman.tideLevel();
        return Float.NaN;
    }
}
