package net.voxelindustry.voidheart.common.content.body.bearing;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** What keeps a creature on its feet until then: against somebody it saw strike its like, or nobody when it was only startled. */
record Grudge(@Nullable UUID against, long until)
{
    boolean holds(long now)
    {
        return now < until;
    }

    boolean holds(UUID player, long now)
    {
        return holds(now) && player.equals(against);
    }
}
