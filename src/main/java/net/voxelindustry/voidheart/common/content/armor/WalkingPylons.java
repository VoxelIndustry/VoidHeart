package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Worn frames with their walking pylon on, each a pylon field of {@value ArmorBalance#WALKING_PYLON_RADIUS} blocks around its wearer that moves with them.
 * Levitation Belts fly in it and machines run in it as in a standing pylon's, and all they draw comes out of the frame's charge. Only consulted after the
 * standing fields, so a machine in a pylon's field never takes from a passing frame, and never by a frame's base, so one frame can't charge another.
 */
public final class WalkingPylons
{
    private WalkingPylons()
    {
    }

    /** Whether this player's frame is a field right now: closed around them, its pylon switched on and not cut. */
    public static boolean on(Player player)
    {
        var worn = ArmorWear.worn(player);
        return worn != null && worn.phase() == WornArmor.Phase.WORN && ArmorWear.load(player).walkingPylon();
    }

    /** The middle of the field: the middle of the frame. */
    public static Vec3 center(Player player)
    {
        return player.position().add(0, player.getBbHeight() / 2, 0);
    }

    public static boolean covers(Player player, BlockPos pos)
    {
        int radius = ArmorBalance.WALKING_PYLON_RADIUS;
        return center(player).distanceToSqr(Vec3.atCenterOf(pos)) <= radius * radius;
    }

    /** The wearers whose field covers pos and who feed that drawer, nearest first. A player draws only from their own covenant's frames. */
    private static List<ServerPlayer> covering(ServerLevel level, BlockPos pos, @org.jspecify.annotations.Nullable Player drawer)
    {
        var covering = new ArrayList<ServerPlayer>();
        for (var player : level.players())
            if (on(player) && covers(player, pos) && (drawer == null || net.voxelindustry.voidheart.common.content.covenant.Allies.allied(player, drawer.getUUID())))
                covering.add(player);
        covering.sort(Comparator.comparingDouble(player -> center(player).distanceToSqr(Vec3.atCenterOf(pos))));
        return covering;
    }

    public static long available(ServerLevel level, BlockPos pos, @org.jspecify.annotations.Nullable Player drawer)
    {
        long available = 0;
        for (var player : covering(level, pos, drawer))
            available += ArmorWear.charge(player);
        return available;
    }

    /** Takes up to amount from the frames whose field covers pos and feed the drawer, the nearest first, and returns what was taken. */
    public static long draw(ServerLevel level, BlockPos pos, long amount, @org.jspecify.annotations.Nullable Player drawer)
    {
        long taken = 0;
        for (var player : covering(level, pos, drawer))
        {
            if (taken >= amount)
                break;
            taken += ArmorWear.draw(player, amount - taken);
        }
        return taken;
    }
}
