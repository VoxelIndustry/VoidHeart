package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * The watch: places research opens beside the one Medium place, for Medium guardians alone, so a maker can keep a base guarded on every side. Its bodies
 * stay out of the depths, where their jars won't open, and never take their maker's death.
 */
public final class Watch
{
    private Watch()
    {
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

    /** Whether a body holding this place, or about to, may not come out here. */
    public static boolean barred(ServerLevel level, RosterPlace place)
    {
        return place.watch() && TravelAnchors.inDepths(level.dimension());
    }
}
