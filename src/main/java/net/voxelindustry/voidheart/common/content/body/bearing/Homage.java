package net.voxelindustry.voidheart.common.content.body.bearing;

import java.util.UUID;

/** Whom a creature kneels to, when it last had them in sight, and until when it stays down at most. */
record Homage(UUID lord, long seen, long until)
{
    private static final int FORGETS = 20;

    boolean to(UUID player)
    {
        return lord.equals(player);
    }

    Homage seeing(long now)
    {
        return new Homage(lord, now, until);
    }

    boolean lasts(long now)
    {
        return now < until && now - seen <= FORGETS;
    }
}
