package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;

/** What the ground of each land is made of and what grows on it, as its landing is seen, with the colours of its sky. */
record FarLand(FarStuff ground, FarStuff under, FarStuff patch, FarStuff track, float hills, Growth growth, float grown, FarStuff[] tufts, float tufted, int haze, int zenith)
{
    enum Growth
    {
        OAK,
        SPRUCE,
        MANGROVE,
        COLUMN,
        CACTUS
    }

    private static final FarLand
            FROZEN = new FarLand(FarStuff.SNOW, FarStuff.DIRT, FarStuff.ICE, FarStuff.GRAVEL, 1.15F, Growth.SPRUCE, 0.5F, new FarStuff[] { FarStuff.FERN }, 0.02F, 0xC9DCEA, 0x5F9BD6),
            VOLCANIC = new FarLand(FarStuff.BLACKSTONE, FarStuff.BASALT, FarStuff.MAGMA, FarStuff.GRAVEL, 1.35F, Growth.COLUMN, 0.55F, new FarStuff[] { FarStuff.DEAD_BUSH }, 0.02F, 0xD8A070, 0x6E5A6E),
            DROWNED = new FarLand(FarStuff.MUD, FarStuff.MUD, FarStuff.WATER, FarStuff.MOSS, 0.55F, Growth.MANGROVE, 0.5F, new FarStuff[] { FarStuff.TUFT, FarStuff.FERN }, 0.12F, 0xB4CDC4, 0x5C9CB4),
            VERDANT = new FarLand(FarStuff.GRASS, FarStuff.DIRT, FarStuff.MOSS, FarStuff.TRACK, 1, Growth.OAK, 0.6F, new FarStuff[] { FarStuff.TUFT, FarStuff.TUFT, FarStuff.TUFT, FarStuff.POPPY }, 0.16F, 0x9EC7F2, 0x296BEB),
            HIGHLAND = new FarLand(FarStuff.HIGH_GRASS, FarStuff.STONE, FarStuff.STONE, FarStuff.GRAVEL, 1.9F, Growth.SPRUCE, 0.3F, new FarStuff[] { FarStuff.TUFT, FarStuff.FERN }, 0.1F, 0xB0CDEC, 0x3A78D8),
            ARID = new FarLand(FarStuff.SAND, FarStuff.TERRACOTTA, FarStuff.RED_SAND, FarStuff.GRAVEL, 0.9F, Growth.CACTUS, 0.3F, new FarStuff[] { FarStuff.DEAD_BUSH }, 0.025F, 0xEAD9B0, 0x4C92DC);

    static FarLand of(Land land)
    {
        return switch (land)
        {
            case FROZEN -> FROZEN;
            case VOLCANIC -> VOLCANIC;
            case DROWNED -> DROWNED;
            case VERDANT -> VERDANT;
            case HIGHLAND -> HIGHLAND;
            case ARID -> ARID;
        };
    }
}
