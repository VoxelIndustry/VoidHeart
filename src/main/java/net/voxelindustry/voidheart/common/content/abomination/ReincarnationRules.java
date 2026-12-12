package net.voxelindustry.voidheart.common.content.abomination;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

/**
 * Impure Reincarnation's pure rules: which of a dying player's creatures takes their death, and what they stand up with.
 */
public final class ReincarnationRules
{
    /** How far a creature may stand from its player and still take their death. */
    public static final double REACH = 20;
    /** The share of their health a player stands up with. */
    public static final float HEALTH_SHARE = 0.5F;
    /** Ticks a player who stood up out of a creature can't be hurt, so the blow that killed them doesn't land again at once. */
    public static final int GRACE_TICKS = 60;

    private ReincarnationRules()
    {
    }

    /**
     * @param id       the creature, as the caller knows it
     * @param size     its frame's size
     * @param distance how far it stands from the dying player
     * @param answers  whether it answers to them: they made it, or it is lent to them
     */
    public record Candidate<T>(T id, FrameSize size, double distance, boolean answers)
    {
    }

    /** Whether a creature can take its player's death: a Medium or Large body of theirs, within reach. */
    public static boolean takes(Candidate<?> candidate)
    {
        return candidate.answers() && candidate.size() != FrameSize.SMALL && candidate.distance() <= REACH;
    }

    /** The nearest creature that can take the death, if any. */
    public static <T> Optional<T> pick(Collection<Candidate<T>> candidates)
    {
        return candidates.stream().filter(ReincarnationRules::takes).min(Comparator.comparingDouble(Candidate::distance)).map(Candidate::id);
    }
}
