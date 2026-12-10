package net.voxelindustry.voidheart.common.world.daedalus;

import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.common.world.daedalus.DaedalusMob.*;

/**
 * Which mobs live in each theme. The Daedalus' own mobs are the bulk everywhere, with the generics among them, each theme favouring some,
 * and about a quarter of every district comes from one older family that suits it, leaning to its stronger members.
 */
public final class DaedalusRoster
{
    public static final double FAMILY_SHARE = 0.25;
    private static final int FAVOURED = 3;

    private static final Map<DaedalusMob, Integer> CORE = weights(
            VOID_SKELETON, 4,
            VOID_GHOUL, 4,
            WRAITH, 4,
            WRAITH_SCARAB, 2,
            WRAITH_BEAST, 2,
            STALKING_WRAITH, 4,
            FALLEN_BISHOP, 4,
            MALIGNANT_BOULDER, 3,
            LEGIONARY, 4,
            CENTURION, 4);

    private final Map<DaedalusMob, Integer> core;
    private final Map<DaedalusMob, Integer> family;
    private final boolean nests;

    private DaedalusRoster(Map<DaedalusMob, Integer> family, boolean nests, DaedalusMob... favoured)
    {
        core = new EnumMap<>(CORE);
        for (var mob : favoured)
            core.computeIfPresent(mob, (key, weight) -> weight * FAVOURED);
        this.family = family;
        this.nests = nests;
    }

    public static DaedalusRoster of(DaedalusTheme theme)
    {
        return switch (theme)
        {
            case ARCHIVE -> new DaedalusRoster(weights(FALLEN_NOVICE, 4, FALLEN_ADEPT, 6, FALLEN_ELDER, 4), false, FALLEN_BISHOP, STALKING_WRAITH);
            case WARREN -> new DaedalusRoster(weights(CRAB_SMALL, 2, CRAB_MEDIUM, 6, CRAB_LARGE, 4), false, VOID_GHOUL, STALKING_WRAITH);
            case GALLERY -> new DaedalusRoster(weights(FALLEN_ADEPT, 1), false, LEGIONARY, CENTURION);
            case CISTERN -> new DaedalusRoster(weights(CRAB_SMALL, 2, CRAB_MEDIUM, 6, CRAB_LARGE, 4, BARNACLE, 4), true, MALIGNANT_BOULDER);
            case STAIRWELL -> new DaedalusRoster(weights(ARCANE_EYE, 1), false, LEGIONARY, MALIGNANT_BOULDER);
            // The Wraith Beast is a wraith too
            case WRITHING -> new DaedalusRoster(weights(BARNACLE, 4, EYE_MAW, 3), true, WRAITH, WRAITH_SCARAB, VOID_GHOUL, WRAITH_BEAST);
        };
    }

    public boolean hasNests()
    {
        return nests;
    }

    /**
     * @return whether any of its mobs keep to the open air, which a district then gives a share of its own
     */
    public boolean hasFlyers()
    {
        return family.keySet().stream().anyMatch(mob -> mob.placing == DaedalusMob.Placing.AIR) || core.keySet().stream().anyMatch(mob -> mob.placing == DaedalusMob.Placing.AIR);
    }

    public boolean holds(DaedalusMob mob)
    {
        return core.containsKey(mob) || family.containsKey(mob);
    }

    /**
     * @param familyShare how much of the district the family holds so far, which keeps it close to {@link #FAMILY_SHARE}
     */
    public DaedalusMob pick(SplittableRandom random, double familyShare)
    {
        return pick(familyShare < FAMILY_SHARE ? family : core, random);
    }

    /**
     * Picks among the mobs allowed only, from the family while it is short of its share and has any of them, otherwise from the core.
     *
     * @return null when neither has any
     */
    public @Nullable DaedalusMob pick(SplittableRandom random, double familyShare, Predicate<DaedalusMob> allowed)
    {
        var fromFamily = filtered(family, allowed);
        var fromCore = filtered(core, allowed);
        if (familyShare < FAMILY_SHARE && !fromFamily.isEmpty())
            return pick(fromFamily, random);
        if (!fromCore.isEmpty())
            return pick(fromCore, random);
        return fromFamily.isEmpty() ? null : pick(fromFamily, random);
    }

    private static Map<DaedalusMob, Integer> filtered(Map<DaedalusMob, Integer> weights, Predicate<DaedalusMob> allowed)
    {
        var kept = new EnumMap<DaedalusMob, Integer>(DaedalusMob.class);
        weights.forEach((mob, weight) ->
        {
            if (allowed.test(mob))
                kept.put(mob, weight);
        });
        return kept;
    }

    /**
     * @return whether its family only keeps to the open air, as the Stairwell's Arcane Eyes do, so it holds no garrison
     */
    public boolean familyOnlyFlies()
    {
        return family.keySet().stream().allMatch(mob -> mob.placing == DaedalusMob.Placing.AIR);
    }

    public boolean isFamily(DaedalusMob mob)
    {
        return family.containsKey(mob);
    }

    private static DaedalusMob pick(Map<DaedalusMob, Integer> weights, SplittableRandom random)
    {
        int roll = random.nextInt(weights.values().stream().mapToInt(Integer::intValue).sum());
        for (var entry : weights.entrySet())
        {
            roll -= entry.getValue();
            if (roll < 0)
                return entry.getKey();
        }
        throw new IllegalStateException("Empty roster");
    }

    private static Map<DaedalusMob, Integer> weights(Object... pairs)
    {
        var weights = new EnumMap<DaedalusMob, Integer>(DaedalusMob.class);
        for (int i = 0; i < pairs.length; i += 2)
            weights.put((DaedalusMob) pairs[i], (Integer) pairs[i + 1]);
        return weights;
    }
}
