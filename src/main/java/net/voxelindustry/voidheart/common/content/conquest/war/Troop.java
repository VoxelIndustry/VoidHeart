package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.Codec;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationStats;
import net.voxelindustry.voidheart.common.content.abomination.BuiltInForm;
import net.voxelindustry.voidheart.common.content.abomination.BuiltInPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.glebe.BuiltInAllele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One kind of fighter, a player's design or the world's own, measured alike so that either can meet any other.
 *
 * @param interval seconds between blows
 * @param width    room it takes in a line, a Small body being one wide
 * @param mend     share of its health it mends each second at rest
 */
public record Troop(String name, double health, double blow, double interval, double armour, double speed, int width, Harm harm, double physicalTaken,
                    double fireTaken, double magicTaken, double mend, double killMend, double biteMend, double spines, Set<Trait> traits)
{
    public static final Codec<Troop> CODEC = Codec.lazyInitialized(() -> WarCodec.TROOP);

    private static final Map<BuiltInPart, Trait> BY_PART = Map.ofEntries(
            Map.entry(BuiltInPart.HOOKED_LEGS, Trait.CLIMBS),
            Map.entry(BuiltInPart.FINS, Trait.SWIMS),
            Map.entry(BuiltInPart.WINGS, Trait.FLIES),
            Map.entry(BuiltInPart.SPIT, Trait.SPITS),
            Map.entry(BuiltInPart.EYES, Trait.SEES),
            Map.entry(BuiltInPart.EARS, Trait.HEARS),
            Map.entry(BuiltInPart.ARMS, Trait.BUILDS),
            Map.entry(BuiltInPart.POUCH, Trait.CARRIES),
            Map.entry(BuiltInPart.BELLOWS, Trait.DRAWS_BLOWS));

    public Troop
    {
        traits = Set.copyOf(traits);
    }

    public static Troop ofWorld(String name, double health, double blow, double interval, double armour, double speed, int width, Harm harm, Trait... traits)
    {
        return new Troop(name, health, blow, interval, armour, speed, width, harm, 1, 1, 1, WarBalance.NATIVE_MEND, 0, 0, 0, Set.of(traits));
    }

    public static Troop of(AbominationDesign design)
    {
        return of(design, Arms.NONE);
    }

    /** One that spits fights from behind the line, where a blade or a bow adds nothing to it. */
    public static Troop of(AbominationDesign design, Arms arms)
    {
        var stats = AbominationStats.of(design);
        var form = design.form().kind();
        var traits = EnumSet.noneOf(Trait.class);
        BY_PART.forEach((part, trait) ->
        {
            if (design.has(part))
                traits.add(trait);
        });
        if (design.has(BuiltInPart.HORNS))
            traits.addAll(Set.of(Trait.CHARGES, Trait.RAMS));
        if (design.has(OrganStop.VIGIL))
            traits.add(Trait.SEES);
        if (design.biped())
            traits.add(Trait.RAMS);
        boolean spits = traits.contains(Trait.SPITS), shoots = arms.shoots() && !spits;
        if (shoots)
            traits.add(Trait.SHOOTS);
        if (form == BuiltInForm.WRAITH)
            traits.add(Trait.PHASES);
        if (form == BuiltInForm.METAL)
            traits.add(Trait.MENDS_ONLY_AT_LANDING);
        if (form == BuiltInForm.METAL && !design.has(BuiltInPart.FINS) && !design.has(BuiltInPart.WINGS))
            traits.add(Trait.SINKS);
        if (stats.fireTaken() > 1)
            traits.add(Trait.BURNS_EASILY);
        if (design.graft() != null)
        {
            var temper = design.graft().expressed(Locus.TEMPER).kind();
            if (temper == BuiltInAllele.NOURISHING)
                traits.add(Trait.TENDS);
            else if (temper != BuiltInAllele.INERT)
                traits.add(Trait.BRIARS);
        }

        boolean wraith = form == BuiltInForm.WRAITH;
        return new Troop(design.size().getSerializedName() + "_" + design.form().getSerializedName(), stats.health(),
                shoots ? WarBalance.ARROW + stats.damage() * WarBalance.ARROW_STRENGTH : stats.damage() + (spits ? 0 : arms.addedBlow()),
                (spits ? 1 : arms.secondsBetweenBlows()) * (wraith ? AbominationBalance.WRAITH_INTERVAL : 1), stats.armor(), stats.speed(), width(design.size()), Harm.PHYSICAL,
                stats.physicalTaken() * (wraith ? WarBalance.PHASED_BLOWS : 1) * (arms.shielded() ? WarBalance.SHIELDED : 1),
                stats.fireTaken(), stats.magicTaken(), stats.regen(), stats.killMend(), stats.biteMend(), stats.spinesShare(), traits);
    }

    /** The room they take together. */
    public static int room(List<Troop> bodies)
    {
        return bodies.stream().mapToInt(Troop::width).sum();
    }

    public static int width(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 1;
            case MEDIUM -> 2;
            case LARGE -> 3;
        };
    }

    public boolean has(Trait trait)
    {
        return traits.contains(trait);
    }

    public double taken(Harm harm)
    {
        return switch (harm)
        {
            case PHYSICAL -> physicalTaken;
            case FIRE -> fireTaken;
            case MAGIC -> magicTaken;
        };
    }

    public boolean passesWalls()
    {
        return has(Trait.CLIMBS) || has(Trait.FLIES) || has(Trait.PHASES);
    }

    /** Whether it strikes from afar, keeping behind those who don't. */
    public boolean shoots()
    {
        return has(Trait.SPITS) || has(Trait.SHOOTS);
    }

    public boolean reachesFliers()
    {
        return shoots() || has(Trait.FLIES);
    }
}
