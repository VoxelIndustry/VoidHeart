package net.voxelindustry.voidheart.common.content.rune.face;

import net.voxelindustry.voidheart.common.content.rune.Glyph;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Why a laid rune isn't acting, told in one line to whoever looks at it, apart from the game. With none of these, it only waits for its trigger.
 */
public enum RuneWait
{
    /** Some of its complex lies in a chunk that doesn't tick. */
    ASLEEP,
    /** A Tread rune nobody can step on, on a wall or a ceiling. */
    UPRIGHT,
    /** The end of a line, which only keeps what is carried to it. */
    END,
    /** The end of a line whose container has no room left. */
    FULL_HERE,
    /** A Void rune where the void doesn't reach. */
    VOID_FAR,
    /** A profane rune whose owner isn't there to bear it. */
    OWNER_AWAY,
    /** A rune paid in what it spends, with no container to spend from. */
    NO_CONTAINER,
    EMPTY_CONTAINER,
    /** Its complex holds too little of its element. */
    STARVED,
    /** The containers it carries to have no room. */
    FULL,
    /** Every place it carries to is keyed to something else. */
    REFUSED,
    /** No open space before the places a Void rune folds blocks to. */
    BLOCKED,
    NOTHING,
    NOTHING_KEYED,
    NOBODY,
    /** It acted a moment ago, so all is well with it. */
    RESTING,
    /** Its signal is already on, and only a rising one wakes it. */
    SIGNAL_HELD;

    public String key()
    {
        return MODID + ".rune_wait." + name().toLowerCase(Locale.ROOT);
    }

    /** Whether it holds the rune back whatever wakes it, so it is told before the rune has even tried. The rest are told only once a try found nothing. */
    public boolean standing()
    {
        return this == FULL || this == REFUSED || this == BLOCKED;
    }

    /**
     * The key of the line saying what a rune with nothing in its way waits for. One acting on creatures answers only one side of them, so it says which.
     *
     * @param onWorld whether it acts on blocks or items
     * @param gives   whether it helps rather than harms
     */
    public static String trigger(Glyph trigger, boolean onWorld, boolean gives)
    {
        var base = MODID + ".rune_wait.trigger.";
        return switch (trigger.kind())
        {
            case TREAD, APPROACH, GAZE, HARM -> base + trigger.id().getPath() + (onWorld ? "" : gives ? ".friend" : ".foe");
            case SIGNAL, TIDE, REST, CHANGE, TILTH, ANSWER, CONCORD -> base + trigger.id().getPath();
            case null, default -> base + "other";
        };
    }
}
