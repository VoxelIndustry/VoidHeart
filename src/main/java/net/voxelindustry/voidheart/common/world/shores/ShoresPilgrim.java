package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;

/**
 * Who holds each dominion of the Shores: six pilgrims, their Precentor in the middle of the coast, and the sealed one at its east end. These are working
 * names until each pilgrim's own round settles it.
 */
public enum ShoresPilgrim implements StringRepresentable
{
    ALMONER,
    CANTOR,
    FERRYMAN,
    TALLYMAN,
    WEEPER,
    LAMPLIGHTER,
    PRECENTOR,
    SEALED;

    /** The six whose dominions the seed orders along the coast. */
    public static final List<ShoresPilgrim> SIX = List.of(ALMONER, CANTOR, FERRYMAN, TALLYMAN, WEEPER, LAMPLIGHTER);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
