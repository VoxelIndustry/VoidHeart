package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayUnitSpawner;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayUnit;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Makes a fort's sections grow with the party walking them, as dungeons and districts do: each newcomer to a section not yet secured calls one of
 * the waves it holds in reserve ({@link UnderwayParty}), and each machine of it stands up at its post once no player is near enough to see it come.
 * In a dark section it stands there asleep like the rest; in an alarmed or live one it comes out hunting.
 */
public final class UnderwayReinforcements
{
    private static final int TICK_INTERVAL = 20;

    private static final Map<UUID, UnderwaySecurity.Key> lastSection = new HashMap<>();

    private UnderwayReinforcements()
    {
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % TICK_INTERVAL != 0)
            return;
        var level = VoidDaedalus.level(server);
        var security = level == null ? null : UnderwaySecurity.of(level);
        if (security == null)
            return;

        var here = new java.util.HashSet<UUID>();
        for (var player : level.players())
        {
            here.add(player.getUUID());
            var key = sectionOf(level, player);
            if (key != null && !key.equals(lastSection.put(player.getUUID(), key)))
                security.arrive(level, key, player.getUUID());
        }
        // Whoever left the Daedalus is forgotten, so the map doesn't grow with every player who ever came; the party itself remembers them
        lastSection.keySet().retainAll(here);
        for (var entry : security.owed().entrySet())
            standUp(level, security, entry.getKey(), entry.getValue());
    }

    /** Stands up what a section's waves still owe, each at its post once nobody sees it. */
    private static void standUp(ServerLevel level, UnderwaySecurity security, UnderwaySecurity.Key key, Set<Integer> owed)
    {
        var district = key.district();
        var players = level.players().stream().filter(player -> !player.isSpectator() && DistrictPos.isInsideDistrict(player.getBlockX(), player.getBlockZ())
                && DistrictPos.at(player.getBlockX(), player.getBlockZ()).equals(district)).toList();
        if (players.isEmpty())
            return;

        var fort = UnderwayPlans.fort(level.getSeed(), district);
        var frame = fort.frame();
        for (int index : List.copyOf(owed))
        {
            var unit = fort.unit(index);
            if (unit == null)
            {
                security.withdraw(level, key, index);
                continue;
            }
            var post = new BlockPos(frame.x(unit.along(), unit.across()), unit.y(), frame.z(unit.along(), unit.across()));
            if (!level.isPositionEntityTicking(post))
                continue;
            // Something now stands where it was posted: the section holds one fewer
            if (!isClear(level, post, unit))
            {
                security.withdraw(level, key, index);
                continue;
            }
            if (DungeonReinforcements.isWatched(level, players, post))
                continue;
            if (UnderwayUnitSpawner.post(level, district, index) == null)
                security.withdraw(level, key, index);
            else
                security.stoodUp(key, index);
        }
    }

    private static boolean isClear(ServerLevel level, BlockPos post, UnderwayUnit unit)
    {
        if (!level.getBlockState(post).getCollisionShape(level, post).isEmpty())
            return false;
        var above = post.above();
        return !unit.kind().isTall() || level.getBlockState(above).getCollisionShape(level, above).isEmpty();
    }

    /** @return the section of a fort a player stands in, or null outside the Underway, in an atelier or as a spectator */
    static UnderwaySecurity.@Nullable Key sectionOf(ServerLevel level, ServerPlayer player)
    {
        if (player.isSpectator())
            return null;
        var key = UnderwaySecurity.Key.at(player.blockPosition());
        if (key == null || Ateliers.at(level.getSeed(), key.district()) != null)
            return null;
        return key;
    }

    public static void clear()
    {
        lastSection.clear();
    }
}
