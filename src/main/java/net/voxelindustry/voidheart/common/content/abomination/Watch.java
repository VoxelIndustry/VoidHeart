package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The watch: places research opens beside the one Medium place, for Medium guardians alone, so a maker can keep a base guarded on every side. Its bodies
 * stay out of the depths, where their jars won't open, and never take their maker's death.
 */
public final class Watch
{
    public static final Identifier STANDING_WATCH = Identifier.fromNamespaceAndPath(MODID, "standing_watch");
    public static final Identifier FULL_WATCH     = Identifier.fromNamespaceAndPath(MODID, "full_watch");

    private Watch()
    {
    }

    /** How many places of the watch a maker's research has opened, whether or not they are online. */
    public static int placesOf(MinecraftServer server, UUID maker)
    {
        int places = 0;
        for (var research : new Identifier[] { STANDING_WATCH, FULL_WATCH })
            if (Knowledge.hasCompleted(server, maker, research))
                places += AbominationBalance.WATCH_PLACES;
        return Math.min(places, RosterPlace.WATCH.size());
    }

    /** Whether this body stands in its maker's watch. */
    public static boolean holds(MinecraftServer server, @Nullable UUID maker, UUID body)
    {
        return maker != null && AbominationRoster.get(server).placeOf(maker, body).filter(RosterPlace::watch).isPresent();
    }

    /** Whether this body may not come out here: it stands in the watch, and this is one of the depths. */
    public static boolean barred(ServerLevel level, @Nullable UUID maker, UUID body)
    {
        return TravelAnchors.inDepths(level.dimension()) && holds(level.getServer(), maker, body);
    }
}
