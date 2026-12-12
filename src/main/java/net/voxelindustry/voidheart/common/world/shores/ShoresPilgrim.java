package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;

/**
 * Who holds each dominion of the Shores: six pilgrims, their Precentor in the middle of the coast, and the sealed one at its east end. The ones not
 * yet raised keep working names until their own round settles them.
 */
public enum ShoresPilgrim implements StringRepresentable
{
    ALMONER,
    THURIFER,
    FERRYMAN,
    TALLYMAN,
    WEEPER,
    LAMPLIGHTER,
    PRECENTOR,
    SEALED;

    /** The six whose dominions the seed orders along the coast. */
    public static final List<ShoresPilgrim> SIX = List.of(ALMONER, THURIFER, FERRYMAN, TALLYMAN, WEEPER, LAMPLIGHTER);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
