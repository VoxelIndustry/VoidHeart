package net.voxelindustry.voidheart.client.render.conquest.portal;

/** What a landing seen through a portal is made of, each by the block textures it shows and how it takes being steeped. */
enum FarStuff
{
    GRASS("grass_block_top", 0x7FB856, "grass_block_side", -1, Kind.GROUND),
    HIGH_GRASS("grass_block_top", 0x8AB068, "grass_block_side", -1, Kind.GROUND),
    DIRT("dirt", Kind.GROUND),
    TRACK("coarse_dirt", Kind.GROUND),
    GRAVEL("gravel", Kind.GROUND),
    STONE("stone", Kind.GROUND),
    SNOW("snow", Kind.GROUND),
    ICE("packed_ice", Kind.GROUND),
    MUD("mud", Kind.GROUND),
    MOSS("moss_block", Kind.GROUND),
    BLACKSTONE("blackstone", Kind.GROUND),
    BASALT("basalt_top", -1, "basalt_side", -1, Kind.GROUND),
    MAGMA("magma", Kind.GLOW),
    SAND("sand", Kind.GROUND),
    RED_SAND("red_sand", Kind.GROUND),
    TERRACOTTA("terracotta", Kind.GROUND),
    ORANGE_TERRACOTTA("orange_terracotta", Kind.GROUND),
    WATER("water_still", 0x4C7FC4, "water_still", 0x4C7FC4, Kind.GROUND),

    OAK("oak_log", Kind.WOOD),
    SPRUCE("spruce_log", Kind.WOOD),
    MANGROVE("mangrove_log", Kind.WOOD),
    CACTUS("cactus_top", -1, "cactus_side", -1, Kind.WOOD),
    OAK_LEAVES("oak_leaves", 0x6BA63C, "oak_leaves", 0x6BA63C, Kind.LEAF),
    SPRUCE_LEAVES("spruce_leaves", 0x5C8A5E, "spruce_leaves", 0x5C8A5E, Kind.LEAF),
    WHITE_LEAVES("snow", -1, "spruce_leaves", 0x7FA28A, Kind.LEAF),
    MANGROVE_LEAVES("mangrove_leaves", 0x7FA83A, "mangrove_leaves", 0x7FA83A, Kind.LEAF),
    TUFT("short_grass", 0x83BC58, "short_grass", 0x83BC58, Kind.LEAF),
    FERN("fern", 0x6FA052, "fern", 0x6FA052, Kind.LEAF),
    POPPY("poppy", Kind.LEAF),
    DEAD_BUSH("dead_bush", Kind.LEAF),

    PLASTER("white_terracotta", 0xFFF4E6, "white_terracotta", 0xFFF4E6, Kind.BUILT),
    BEAM("dark_oak_planks", Kind.BUILT),
    BRICK("stone_bricks", Kind.BUILT),
    TILE("bricks", 0xFFC8B0, "bricks", 0xFFC8B0, Kind.BUILT),
    PLANK("spruce_planks", Kind.BUILT),
    THATCH("hay_block_side", Kind.BUILT),
    SLAB("smooth_stone", Kind.BUILT),
    COPPER("cut_copper", Kind.BUILT),
    IRON("iron_block", Kind.BUILT),
    QUARTZ("quartz_block_bottom", -1, "quartz_block_side", -1, Kind.BUILT),
    GOLD("gold_block", Kind.BUILT),
    DEEPSLATE("deepslate_tiles", 0xD8D8E8, "deepslate_tiles", 0xD8D8E8, Kind.BUILT),
    COBBLE("cobblestone", Kind.BUILT),
    WINDOW("gray_concrete", Kind.WINDOW),

    STAKE("polished_blackstone", 0xB8A8C8, "polished_blackstone", 0xB8A8C8, Kind.CAMP),
    TIP("bone_block_side", 0xE8DCC4, "bone_block_side", 0xE8DCC4, Kind.CAMP),
    PUFF("white_terracotta", Kind.PUFF);

    /** How it takes being steeped. Numbered as the shader knows them, by their order. */
    enum Kind
    {
        /** Turns, with veins lit in it. */
        GROUND,
        /** Is gone once steeped. */
        LEAF,
        WOOD,
        BUILT,
        /** Dark by day, lit as the night comes on, put out once steeped. */
        WINDOW,
        /** Lit from within until steeped. */
        GLOW,
        /** The army's own, risen out of steeped ground. */
        CAMP,
        /** Smoke, or a flame, always moving. */
        PUFF
    }

    final String top;
    final String side;
    final int    topTint;
    final int    sideTint;
    final Kind   kind;

    FarStuff(String texture, Kind kind)
    {
        this(texture, -1, texture, -1, kind);
    }

    FarStuff(String top, int topTint, String side, int sideTint, Kind kind)
    {
        this.top = top;
        this.side = side;
        this.topTint = topTint & 0xFFFFFF;
        this.sideTint = sideTint & 0xFFFFFF;
        this.kind = kind;
    }

    private static final FarStuff[] ALL = values();

    /** Which stuff a byte of a grid stands for, 0 for none. */
    static FarStuff of(byte cell)
    {
        return ALL[cell - 1];
    }

    byte cell()
    {
        return (byte) (ordinal() + 1);
    }
}
