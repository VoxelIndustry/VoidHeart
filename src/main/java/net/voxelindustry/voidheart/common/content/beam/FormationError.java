package net.voxelindustry.voidheart.common.content.beam;

/**
 * Why a forge's build fails to form or run, each told apart so its player knows what to mend. {@link FormationFault} carries where.
 */
public enum FormationError
{
    NO_MONOLITH_AROUND,
    CONDUIT_BOTH_DIRECTION,
    /** No conduit runs out from under the forge's front or back. */
    NO_TRACK,
    /** A conduit of a track's line is missing. */
    CONDUIT_MISSING,
    /** A block of a pair, a conduit of its row or one of its columns, is missing. */
    TOO_FEW_MONOLITH,
    /** A new forge's column holds a monolith, which only an old one takes. */
    MONOLITH_IN_COLUMN,
    /** The track's pairs stand at the other frame's pitch. */
    WRONG_PITCH,
    /** Nothing ends the track, and nothing near where its end belongs looks meant for it. */
    TRACK_LEADS_NOWHERE,
    /** What ends the track stands past the slot after its last pair. */
    END_TOO_FAR,
    /** What ends the track stands short of the pair it reaches. */
    END_TOO_CLOSE,
    /** What should end the track stands beside its line. */
    END_BESIDE,
    END_TOO_HIGH,
    END_TOO_LOW,
    /** A collector meant to retune the track ends it, for want of the conduit under it. */
    COLLECTOR_OVER_GAP,
    /** A collector meant to end the track only retunes it, for the conduit running on under it. */
    COLLECTOR_OVER_CONDUIT,
    /** Every track of the build ends at a collector or a focus. */
    NO_ITEM_SOURCE,
    /** A pillar a craft under way takes from no longer ends a track. */
    PILLAR_LEFT,
    MULTIPLE_ITEM_SOURCES,
    INVALID_FOCUS_ORIENTATION,
    BEAM_LOOP,
    /** The recipe asks for more pairs than the build holds. */
    TOO_SHORT,
    MISSING_ASPECTS,
    NOT_ENOUGH_ESSENCE,
    RESEARCH_LOCKED;

    public String translationKey()
    {
        return "voidheart.beam.error." + name().toLowerCase();
    }
}
