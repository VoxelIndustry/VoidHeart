package net.voxelindustry.voidheart.common.content.underway;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Whom a hub's Marshal has marked for its section, and when it last saw them. It marks a player by signalling them, and the mark passes at once to
 * whoever strikes it, so one player of a party can draw the section on purpose. It holds while the Marshal sees them and fades once it has not for
 * {@link SecurityBalance#MARSHAL_MARK_FADE} ticks. Pure, so its rules are unit tested.
 *
 * @param marked whom it marked, or null
 * @param seenAt the game tick it last saw them, or was struck by them
 */
public record MarshalMark(@Nullable UUID marked, long seenAt)
{
    public static final MarshalMark NONE = new MarshalMark(null, 0);

    /** @return whether the mark still holds at that tick */
    public boolean holds(long now)
    {
        return marked != null && now - seenAt <= SecurityBalance.MARSHAL_MARK_FADE;
    }

    /** @return the mark at that tick: none once it has faded */
    public MarshalMark at(long now)
    {
        return holds(now) ? this : NONE;
    }

    /** @return the mark on whom it signalled, whoever it was on before */
    public MarshalMark signalled(UUID player, long now)
    {
        return new MarshalMark(player, now);
    }

    /** @return the mark passed to whoever struck it */
    public MarshalMark struck(UUID player, long now)
    {
        return new MarshalMark(player, now);
    }

    /** @return the mark kept up, when it sees whom it marked; seeing anyone else changes nothing */
    public MarshalMark seen(UUID player, long now)
    {
        return holds(now) && player.equals(marked) ? new MarshalMark(player, now) : at(now);
    }

    /**
     * @param health    its health
     * @param maxHealth its health at full
     * @param called    whether it called its section's reserve already
     * @return whether it calls the reserve now: once, when its health first falls to half
     */
    public static boolean callsReserve(float health, float maxHealth, boolean called)
    {
        return !called && health > 0 && health <= maxHealth * SecurityBalance.MARSHAL_RESERVE_AT;
    }
}
