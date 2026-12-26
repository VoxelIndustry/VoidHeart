package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.abomination.BloodClots;
import net.voxelindustry.voidheart.common.content.research.Discoveries;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a harvest's fighters take from it: everyone near when its tentacle is severed, and again when its sky tear is beamed shut, makes a discovery of
 * it, and the tear's closing gives each who knows Ichor their Gilded Clots, as a great fall does.
 */
public final class BreachRewards
{
    public static final Identifier SEVERED_TENTACLE = Identifier.fromNamespaceAndPath(MODID, "severed_tentacle");
    public static final Identifier CLOSED_SKY_TEAR  = Identifier.fromNamespaceAndPath(MODID, "closed_sky_tear");

    private BreachRewards()
    {
    }

    static void severed(ServerLevel level, Breach breach)
    {
        for (var player : fighters(level, breach))
            Discoveries.visit(player, SEVERED_TENTACLE);
    }

    public static void tearClosed(ServerLevel level, Breach breach)
    {
        for (var player : fighters(level, breach))
        {
            Discoveries.visit(player, CLOSED_SKY_TEAR);
            BloodClots.gild(player);
        }
    }

    /** Its suture has drawn shut. */
    static void closed(ServerLevel level, Breach breach)
    {
        Milestone.BREACH_CLOSED.reach(fighters(level, breach));
    }

    /** The players about the breach, as far out as its opening is heard. */
    private static List<ServerPlayer> fighters(ServerLevel level, Breach breach)
    {
        double reach = InvasionBalance.OPENED_WARN_RADIUS;
        var fighters = new ArrayList<ServerPlayer>();
        for (var player : level.players())
        {
            double dx = player.getX() - breach.x() - 0.5, dz = player.getZ() - breach.z() - 0.5;
            if (!player.isSpectator() && dx * dx + dz * dz <= reach * reach)
                fighters.add(player);
        }
        return fighters;
    }
}
