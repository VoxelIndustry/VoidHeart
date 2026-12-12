package net.voxelindustry.voidheart.common.content.abomination.labour;

import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What a labourer does next, from the work its ring offers. It empties itself at its depot once it can carry no more. With grasping arms it keeps its
 * furnaces next: their output first, so they never stop full, then their input and fuel; then it reaps, fells and plants back. Loose items come last, and
 * what it carries goes to the depot once nothing else is left to do. Among chores of one kind it takes the nearest. Without a depot it only reaps, fells
 * and plants back what it carries.
 */
public final class LabourPlan
{
    public enum Chore
    {
        /** Empty what it carries into the depot. */
        DEPOSIT,
        /** Take a furnace's output. */
        COLLECT,
        /** Take what an offer needs from the depot, after emptying itself there. */
        FETCH,
        /** Top up a furnace's input or fuel from what it carries. */
        FEED,
        REAP,
        FELL,
        /** Set a sapling on a stump it felled. */
        PLANT,
        PICK_UP,
        IDLE
    }

    /**
     * One piece of work in reach.
     *
     * @param chore    COLLECT, FEED, REAP, FELL, PLANT or PICK_UP
     * @param id       which one, for the labourer to find again
     * @param distance how far it stands
     * @param carried  for FEED and PLANT, whether it already carries what is needed
     * @param stocked  for FEED and PLANT, whether its depot holds what is needed
     * @param fits     for COLLECT and PICK_UP, whether what it would take fits in what it carries
     */
    public record Offer(Chore chore, int id, double distance, boolean carried, boolean stocked, boolean fits)
    {
        public static Offer of(Chore chore, int id, double distance)
        {
            return new Offer(chore, id, distance, false, false, true);
        }
    }

    /**
     * @param carrying whether it carries anything
     * @param full     whether it can take nothing more on this trip
     * @param depot    whether its chime has a depot that still takes its load
     * @param arms     whether it has grasping arms to reap, fell and plant with
     */
    public record Situation(boolean carrying, boolean full, boolean depot, boolean arms, List<Offer> offers)
    {
    }

    /** The chore to do, and which offer it serves; none for DEPOSIT and IDLE. */
    public record Choice(Chore chore, int id)
    {
        public static final Choice DEPOSIT = new Choice(Chore.DEPOSIT, -1);
        public static final Choice IDLE    = new Choice(Chore.IDLE, -1);
    }

    private LabourPlan()
    {
    }

    public static Choice choose(Situation situation)
    {
        boolean canDeposit = situation.depot() && situation.carrying();
        if (situation.full() && canDeposit)
            return Choice.DEPOSIT;

        if (situation.depot() && situation.arms())
        {
            var collect = nearest(situation, Chore.COLLECT);
            if (collect.isPresent())
            {
                var fitting = nearest(situation, Chore.COLLECT, Offer::fits);
                if (fitting.isPresent())
                    return new Choice(Chore.COLLECT, fitting.get().id());
                if (canDeposit)
                    return Choice.DEPOSIT;
            }

            var feed = supply(situation, Chore.FEED);
            if (feed != null)
                return feed;
        }

        if (situation.arms() && !situation.full())
        {
            var reap = nearest(situation, Chore.REAP);
            if (reap.isPresent())
                return new Choice(Chore.REAP, reap.get().id());
            var fell = nearest(situation, Chore.FELL);
            if (fell.isPresent())
                return new Choice(Chore.FELL, fell.get().id());
        }
        if (situation.arms())
        {
            var plant = supply(situation, Chore.PLANT);
            if (plant != null)
                return plant;
        }

        if (situation.depot())
        {
            var pickUp = nearest(situation, Chore.PICK_UP);
            if (pickUp.isPresent())
            {
                var fitting = nearest(situation, Chore.PICK_UP, Offer::fits);
                if (fitting.isPresent())
                    return new Choice(Chore.PICK_UP, fitting.get().id());
            }
        }

        return canDeposit ? Choice.DEPOSIT : Choice.IDLE;
    }

    /** A chore needing something from the depot: done from what it carries if it can, else fetched first, nearest offer first in both cases. */
    private static @Nullable Choice supply(Situation situation, Chore chore)
    {
        var ready = nearest(situation, chore, Offer::carried);
        if (ready.isPresent())
            return new Choice(chore, ready.get().id());
        if (!situation.depot())
            return null;
        var stocked = nearest(situation, chore, Offer::stocked);
        return stocked.map(offer -> new Choice(Chore.FETCH, offer.id())).orElse(null);
    }

    private static Optional<Offer> nearest(Situation situation, Chore chore)
    {
        return nearest(situation, chore, offer -> true);
    }

    private static Optional<Offer> nearest(Situation situation, Chore chore, java.util.function.Predicate<Offer> filter)
    {
        return situation.offers().stream().filter(offer -> offer.chore() == chore && filter.test(offer)).min(Comparator.comparingDouble(Offer::distance));
    }
}
