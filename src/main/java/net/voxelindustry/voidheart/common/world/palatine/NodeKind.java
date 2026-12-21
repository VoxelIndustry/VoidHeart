package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.util.StringRepresentable;

/**
 * What stands at a node. A nave is a crossing where the lanes pass over, under and through each other; a well is a shaft from the abyss to the dark above, where every lane meeting it is joined to every other by its terraces and flights; a Carceri is one vault the lanes end in, crossed by stairs and bridges between its piers at every height; a Hypostyle is a hall the lanes end in, a forest of columns through decks stepping between them; an Audience, the rarest, is the largest hall of all, tiered round its walls and empty but for a seat.
 */
public enum NodeKind implements StringRepresentable
{
    NAVE("nave"),
    WELL("well"),
    CARCERI("carceri"),
    HYPOSTYLE("hypostyle"),
    AUDIENCE("audience");

    private static final double WELL_SHARE = 0.31;
    private static final double CARCERI_SHARE = 0.16;
    private static final double HYPOSTYLE_SHARE = 0.16;
    private static final double AUDIENCE_SHARE = 0.04;
    private static final long SALT = 0x6E6F64654B696E64L;

    private final String name;

    NodeKind(String name)
    {
        this.name = name;
    }

    /** From the position alone, since the biome source never sees the seed; layouts still use it. */
    public static NodeKind at(NodePos pos)
    {
        long hash = PalatineRandom.hash(SALT, pos.i(), pos.j());
        double roll = PalatineRandom.unit(hash);
        if (roll < WELL_SHARE)
            return WELL;
        if (roll < WELL_SHARE + CARCERI_SHARE)
            return CARCERI;
        if (roll < WELL_SHARE + CARCERI_SHARE + HYPOSTYLE_SHARE)
            return HYPOSTYLE;
        return roll < WELL_SHARE + CARCERI_SHARE + HYPOSTYLE_SHARE + AUDIENCE_SHARE ? AUDIENCE : NAVE;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }
}
