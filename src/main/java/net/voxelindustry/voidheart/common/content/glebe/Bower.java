package net.voxelindustry.voidheart.common.content.glebe;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a garden of three storeys round a Trellis does once it stands as one ({@link BowerSite}): its canopy's temper decides what, its stalks' yield for
 * whom, and its carpet's feed how fast. Over stalks that bear fruit it is for whoever rests on its floor, over stalks that bear sap for the athanors beside
 * it, which it gathers {@link BowerDew} for. A creeper on the stalks has it do what its own temper would over them as well. Pure, and unit tested.
 */
public enum Bower
{
    /** Corruption fades far faster from whoever rests there, and takes their food as it goes. */
    LENT(Allele.HUNGRY, Allele.FRUIT),
    /** Nothing the void left in whoever rests there strikes them. */
    POPPIED_REST(Allele.SOPORIFIC, Allele.FRUIT),
    /** Whoever rests there leaves with extra hearts, kept until they are struck off. */
    HARVEST_HOME(Allele.NOURISHING, Allele.FRUIT),
    /** A drink or an oil brewed beside it lasts longer, as with a Rubrum shard. */
    LONG_STEEPING(Allele.NOURISHING, Allele.SAP),
    /** A drink or an oil brewed beside it is stronger, as with an Azurium shard. */
    SHARP_STEEPING(Allele.THORNED, Allele.SAP);

    public final Allele temper;
    public final Allele yield;

    Bower(Allele temper, Allele yield)
    {
        this.temper = temper;
        this.yield = yield;
    }

    /** What a canopy, or a creeper, of that temper does over stalks of that yield, or null for a pairing that does nothing. */
    public static @Nullable Bower of(@Nullable Allele temper, @Nullable Allele yield)
    {
        for (var bower : values())
            if (bower.temper == temper && bower.yield == yield)
                return bower;
        return null;
    }

    /** Whether it is for whoever rests on its floor, rather than for the athanors beside it. */
    public boolean rests()
    {
        return yield == Allele.FRUIT;
    }

    /**
     * How fast one goes on its carpet's feed while that is met: plain on one the place gives for nothing, and faster on one that costs something, twice as
     * fast on what carrion or blood leaves.
     *
     * @param quickening how much further a Ley Grower brings a cell on where the floor lies, see {@link GlebeGround#quickening}
     */
    public static double pace(Allele feed, double quickening)
    {
        return switch (feed.kind())
        {
            case VOID -> 1 + GlebeBalance.VOID_QUICKENING;
            case BLOOD -> 1 + GlebeBalance.BLOOD_QUICKENING;
            case CARRION -> GlebeBalance.BOWER_CARRION_PACE;
            case LEY -> 1 + quickening;
            case null, default -> 1;
        };
    }

    /** The genes that make it: its canopy's temper, then its stalks' yield. */
    public List<Allele> genes()
    {
        return List.of(temper, yield);
    }

    public String id()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public String nameKey()
    {
        return MODID + ".glebe.bower." + id();
    }

    /** What the Herbal hints of it before it is found. */
    public String hintKey()
    {
        return nameKey() + ".hint";
    }

    /** What it does, in a line. */
    public String lineKey()
    {
        return nameKey() + ".line";
    }

    /** The bower saved under an id, or null for one no longer known. */
    public static @Nullable Bower byId(String id)
    {
        return Arrays.stream(values()).filter(bower -> bower.id().equals(id)).findFirst().orElse(null);
    }
}
