package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.DataResult;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.Strength;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.content.conquest.war.Harm.FIRE;
import static net.voxelindustry.voidheart.common.content.conquest.war.Harm.MAGIC;
import static net.voxelindustry.voidheart.common.content.conquest.war.Harm.PHYSICAL;
import static net.voxelindustry.voidheart.common.content.conquest.war.Trait.*;

/**
 * The fighters each people raises, and how many stand where.
 */
final class Defenders
{
    static final Troop LEVY      = Troop.ofWorld("levy", 22, 5, 1, 4, 0.26, 1, PHYSICAL);
    static final Troop BOWMAN    = Troop.ofWorld("bowman", 18, 4, 1, 1, 0.26, 1, PHYSICAL, SPITS);
    static final Troop KNIGHT    = Troop.ofWorld("knight", 48, 11, 1, 12, 0.34, 2, PHYSICAL, CHARGES);
    static final Troop KING      = Troop.ofWorld("king", 1000, 32, 1, 14, 0.3, 4, PHYSICAL, CHARGES, STEADFAST, CLEAVES);
    static final Troop PACKBEAST = Troop.ofWorld("packbeast", 26, 7, 1, 0, 0.36, 1, PHYSICAL, AMBUSHES);
    static final Troop BRUTE     = Troop.ofWorld("brute", 90, 14, 1, 4, 0.28, 3, PHYSICAL, AMBUSHES);
    static final Troop ELDEST    = Troop.ofWorld("eldest", 1500, 30, 1, 6, 0.34, 6, PHYSICAL, AMBUSHES, STEADFAST, CLEAVES);
    static final Troop AUTOMATON = Troop.ofWorld("automaton", 40, 8, 1, 15, 0.22, 2, PHYSICAL, STEADFAST);
    static final Troop GUN       = Troop.ofWorld("gun", 30, 16, 2, 12, 0.2, 2, PHYSICAL, SPITS, STEADFAST);
    static final Troop ENGINE    = Troop.ofWorld("engine", 1400, 60, 2, 20, 0.2, 6, PHYSICAL, SPITS, STEADFAST, CLEAVES);
    static final Troop ACOLYTE   = Troop.ofWorld("acolyte", 22, 5, 1, 2, 0.26, 1, MAGIC);
    static final Troop TEMPLAR   = Troop.ofWorld("templar", 46, 9, 1, 9, 0.28, 2, PHYSICAL);
    static final Troop SAINT     = Troop.ofWorld("saint", 900, 20, 1, 6, 0.28, 2, MAGIC, SPITS, HEALS, STEADFAST);
    static final Troop GIANT     = Troop.ofWorld("giant", 230, 48, 2.5, 4, 0.27, 6, PHYSICAL, CLEAVES);
    static final Troop OLDEST    = Troop.ofWorld("oldest", 2200, 110, 2.5, 8, 0.27, 8, PHYSICAL, CLEAVES, STEADFAST);
    static final Troop FLIER     = Troop.ofWorld("flier", 24, 7, 1, 0, 0.4, 1, PHYSICAL, FLIES);
    static final Troop HEALER    = Troop.ofWorld("healer", 20, 2, 1, 1, 0.26, 1, MAGIC, HEALS);
    static final Troop FIREBRAND = Troop.ofWorld("firebrand", 20, 13, 2, 2, 0.27, 1, FIRE, SPITS);
    static final Troop SORCERER  = Troop.ofWorld("sorcerer", 18, 11, 2, 0, 0.26, 1, MAGIC, SPITS);

    private static final Map<String, Troop> NAMED = Stream.of(LEVY, BOWMAN, KNIGHT, KING, PACKBEAST, BRUTE, ELDEST, AUTOMATON, GUN, ENGINE, ACOLYTE, TEMPLAR, SAINT, GIANT, OLDEST,
            FLIER, HEALER, FIREBRAND, SORCERER).collect(Collectors.toMap(Troop::name, troop -> troop));

    private record Share(Troop troop, double bare, double settlement, double city, double capital, double host)
    {
        double at(Site site)
        {
            return switch (site)
            {
                case NONE -> bare;
                case SETTLEMENT -> settlement;
                case CITY -> city;
                case CAPITAL -> capital;
            };
        }
    }

    private Defenders()
    {
    }

    static DataResult<Troop> named(String name)
    {
        var troop = NAMED.get(name);
        return troop == null ? DataResult.error(() -> "Nobody goes by " + name) : DataResult.success(troop);
    }

    private static List<Share> shares(WorldSpec spec)
    {
        var shares = new ArrayList<Share>(switch (spec.people())
        {
            case FEUDAL -> List.of(
                    new Share(LEVY, 10, 13, 18, 22, 11),
                    new Share(BOWMAN, 3, 5, 8, 10, 4),
                    new Share(KNIGHT, 0, 2, 5, 9, 4));
            case WILDS -> List.of(
                    new Share(PACKBEAST, 11, 17, 0, 21, 16),
                    new Share(BRUTE, 1, 4, 0, 8, 3));
            case MACHINES -> List.of(
                    new Share(AUTOMATON, 6.5, 9, 13, 16, 10),
                    new Share(GUN, 3, 5.5, 9, 12, 5.5));
            case HOLY -> List.of(
                    new Share(ACOLYTE, 7, 10, 13, 16, 9),
                    new Share(TEMPLAR, 3, 5, 8, 11, 6),
                    new Share(HEALER, 1, 2, 3, 4, 1));
            case GIANTS -> List.of(
                    new Share(GIANT, 1.8, 3.8, 0, 7, 3.6));
        });
        if (spec.has(Strength.FLIERS))
            shares.add(new Share(FLIER, 2, 4, 5, 6, 4));
        if (spec.has(Strength.HEALERS))
            shares.add(new Share(HEALER, 1, 2, 3, 4, 2));
        if (spec.has(Strength.FIRE))
            shares.add(new Share(FIREBRAND, 2, 3, 5, 6, 3));
        if (spec.has(Strength.SORCERY))
            shares.add(new Share(SORCERER, 2, 3, 5, 6, 3));
        return shares;
    }

    static List<Rank> garrison(WorldSpec spec, Site site, SplittableRandom random)
    {
        return raise(spec, random, share -> share.at(site));
    }

    static List<Rank> host(WorldSpec spec, SplittableRandom random)
    {
        return raise(spec, random, Share::host);
    }

    /** The champion and the few who walk with it. */
    static List<Rank> champion(WorldSpec spec)
    {
        return switch (spec.people())
        {
            case FEUDAL -> List.of(new Rank(KING, 1), new Rank(KNIGHT, 8));
            case WILDS -> List.of(new Rank(ELDEST, 1), new Rank(BRUTE, 3));
            case MACHINES -> List.of(new Rank(ENGINE, 1), new Rank(AUTOMATON, 6));
            case HOLY -> List.of(new Rank(SAINT, 1), new Rank(TEMPLAR, 8));
            case GIANTS -> List.of(new Rank(OLDEST, 1), new Rank(GIANT, 1));
        };
    }

    private static List<Rank> raise(WorldSpec spec, SplittableRandom random, ToDoubleFunction<Share> wanted)
    {
        double force = WarBalance.force(spec.size()) * (spec.has(Strength.GREAT_NUMBERS) ? 1.4 : 1);
        var ranks = new ArrayList<Rank>();
        for (var share : shares(spec))
        {
            double count = wanted.applyAsDouble(share) * force * (0.85 + 0.3 * random.nextDouble());
            int bodies = (int) count + (random.nextDouble() < count % 1 ? 1 : 0);
            if (bodies > 0)
                ranks.add(new Rank(share.troop, bodies));
        }
        if (ranks.isEmpty())
            ranks.add(new Rank(shares(spec).getFirst().troop, 1));
        return ranks;
    }

    static double walls(WorldSpec spec, Site site)
    {
        if (!spec.people().builds() || spec.people() == People.MACHINES && site == Site.SETTLEMENT)
            return 0;
        return WarBalance.walls(site) * (spec.has(Strength.HIGH_WALLS) ? 2.5 : 1);
    }
}
