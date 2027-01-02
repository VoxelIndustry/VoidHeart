package net.voxelindustry.voidheart.client.render.conquest.last;

/** What the last hall is built of, each wearing one of the game's own blocks. The shader knows them by their order. */
enum HallStuff
{
    PALE("quartz_block_side", "quartz_block_top"),
    FLUTED("quartz_pillar_side", "quartz_pillar_top"),
    CARVED("chiseled_quartz_block", "chiseled_quartz_block_top"),
    DARK("polished_blackstone"),
    BRICK("polished_blackstone_bricks"),
    GOLD("gold_block"),
    VELVET("purple_wool"),
    /** Last, for one is told from the next by what its mark is over this. */
    GLOBE("purple_wool");

    static final HallStuff[] ALL = values();

    final String side, end;

    HallStuff(String side, String end)
    {
        this.side = side;
        this.end = end;
    }

    HallStuff(String all)
    {
        this(all, all);
    }
}
