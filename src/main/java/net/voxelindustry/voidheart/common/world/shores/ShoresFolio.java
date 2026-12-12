package net.voxelindustry.voidheart.common.world.shores;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The folios the atelier's maker left on the Shores, each lying in one place for every player to take once: three in his camp, his notes on each
 * pilgrim in a chest of a wreck on that pilgrim's strand, and the last two on the sealed throne's dais. A player's record keeps one bit per folio by its
 * order, so new ones go at the end. Pure.
 */
public enum ShoresFolio implements StringRepresentable
{
    STUDY(null),
    WORKSHOP(null),
    SIGHTING(null),
    WEEPER(ShoresPilgrim.WEEPER),
    FERRYMAN(ShoresPilgrim.FERRYMAN),
    LAMPLIGHTER(ShoresPilgrim.LAMPLIGHTER),
    TALLYMAN(ShoresPilgrim.TALLYMAN),
    ALMONER(ShoresPilgrim.ALMONER),
    THURIFER(ShoresPilgrim.THURIFER),
    PRECENTOR(ShoresPilgrim.PRECENTOR),
    TEST(null),
    BREAKING(null);

    public static final Codec<ShoresFolio> CODEC = StringRepresentable.fromEnum(ShoresFolio::values);

    private static final ShoresFolio[] CAMP = { STUDY, WORKSHOP, SIGHTING };
    private static final ShoresFolio[] HALL = { TEST, BREAKING };

    private final @Nullable ShoresPilgrim pilgrim;

    ShoresFolio(@Nullable ShoresPilgrim pilgrim)
    {
        this.pilgrim = pilgrim;
    }

    /** The pilgrim a wreck's folio is about, or null for one in the camp or the hall. */
    public @Nullable ShoresPilgrim pilgrim()
    {
        return pilgrim;
    }

    /** The folio about a pilgrim, or null for the sealed one, which has none of its own. */
    public static @Nullable ShoresFolio of(ShoresPilgrim pilgrim)
    {
        for (var folio : values())
        {
            if (folio.pilgrim == pilgrim)
                return folio;
        }
        return null;
    }

    public String leaf()
    {
        return MODID + ".leaf.folio." + getSerializedName();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The folio whose holder is the block at a place, or null. */
    public static @Nullable ShoresFolio at(ShoresPlan plan, int x, int y, int z)
    {
        int dominion = ShoresTerrain.dominionNear(x);
        if (dominion != ShoresLanding.SEALED)
        {
            int[] chest = plan.wrecks(dominion).folioChest();
            return chest != null && chest[0] == x && chest[1] == y && chest[2] == z ? of(plan.pilgrim(dominion)) : null;
        }
        int camp = plan.camp(dominion).folioAt(x, y, z);
        if (camp >= 0)
            return CAMP[camp];
        var hall = plan.citadel(dominion).folios();
        for (int index = 0; index < hall.size(); index++)
        {
            int[] lectern = hall.get(index);
            if (lectern[0] == x && lectern[1] == y && lectern[2] == z)
                return HALL[index];
        }
        return null;
    }

    /** Where it lies, the world x, y and z of its holder's first block, or null where its pilgrim's strand has no chest to hold it. */
    public int @Nullable [] site(ShoresPlan plan)
    {
        if (pilgrim != null)
            return plan.wrecks(plan.dominionOf(pilgrim)).folioChest();
        for (int index = 0; index < CAMP.length; index++)
        {
            if (CAMP[index] == this)
                return plan.camp(ShoresLanding.SEALED).folios().get(index);
        }
        return plan.citadel(ShoresLanding.SEALED).folios().get(this == TEST ? 0 : 1);
    }
}
