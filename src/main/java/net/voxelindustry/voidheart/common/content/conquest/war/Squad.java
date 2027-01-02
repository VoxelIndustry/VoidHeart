package net.voxelindustry.voidheart.common.content.conquest.war;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A squad of the army's, which has a doctrine, or a host or garrison of the world's, which has none.
 */
final class Squad
{
    static final int NOWHERE = -1;

    final int                id;
    final int                score;
    final @Nullable Doctrine doctrine;
    final List<Rank>         ranks;
    final double[]           woes = new double[Undoing.values().length];
    final boolean            posted;
    boolean                  champion;

    int     at;
    int     from;
    int     bound   = NOWHERE;
    double  onTheWay;
    double  crossing;
    int     dest;
    int     aim     = NOWHERE;
    int     shunned = NOWHERE;
    int     waited;
    int     rested;
    boolean broken;
    boolean slipping;
    /** Whether it set out from under a veil, so that whoever it falls on is taken unawares. */
    boolean unseen;

    Squad(int id, int score, @Nullable Doctrine doctrine, List<Rank> ranks, int at, boolean posted)
    {
        this.id = id;
        this.score = score;
        this.doctrine = doctrine;
        this.ranks = new ArrayList<>(ranks);
        this.posted = posted;
        this.at = at;
        this.from = at;
        this.dest = at;
    }

    boolean army()
    {
        return doctrine != null;
    }

    /** Whether it was led out by a greater skull than usual, so that it fights a rank deeper. */
    boolean greater()
    {
        return army() && mustered() > WarBalance.SQUAD_MOST;
    }

    boolean marching()
    {
        return bound != NOWHERE;
    }

    int count()
    {
        int count = 0;
        for (var rank : ranks)
            count += rank.count();
        return count;
    }

    int mustered()
    {
        int mustered = 0;
        for (var rank : ranks)
            mustered += rank.mustered;
        return mustered;
    }

    boolean has(Trait trait)
    {
        for (var rank : ranks)
            if (rank.pool > 0 && rank.troop.has(trait))
                return true;
        return false;
    }

    boolean every(Trait trait)
    {
        for (var rank : ranks)
            if (rank.pool > 0 && !rank.troop.has(trait))
                return false;
        return true;
    }

    boolean passesWalls()
    {
        for (var rank : ranks)
            if (rank.pool > 0 && !rank.troop.passesWalls())
                return false;
        return true;
    }

    double health()
    {
        double health = 0;
        for (var rank : ranks)
            health += rank.pool;
        return health;
    }

    double wounds()
    {
        double wounds = 0;
        for (var rank : ranks)
            wounds += rank.wounds();
        return wounds;
    }

    /** Lanchester's square law read backwards, so that two like squads together count for twice one of them. */
    double strength()
    {
        double health = 0;
        double blows = 0;
        for (var rank : ranks)
        {
            health += rank.pool * (1 + rank.troop.armour() * WarBalance.ARMOUR_WORTH);
            double blow = rank.troop.blow() * (rank.troop.harm() == Harm.MAGIC ? WarBalance.MAGIC_WORTH : 1) + (rank.troop.has(Trait.HEALS) ? WarBalance.HEALER_WORTH : 0);
            blows += rank.count() * blow / rank.troop.interval();
        }
        return Math.sqrt(health * blows);
    }

    Undoing worstWoe()
    {
        int worst = 0;
        for (int woe = 1; woe < woes.length; woe++)
            if (woes[woe] > woes[worst])
                worst = woe;
        return Undoing.values()[worst];
    }
}
