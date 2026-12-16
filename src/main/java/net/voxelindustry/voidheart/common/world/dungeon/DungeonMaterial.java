package net.voxelindustry.voidheart.common.world.dungeon;

/**
 * What a cell of a dungeon is made of. Each theme's palette says which blocks that means.
 */
public enum DungeonMaterial
{
    UNSET,
    // Holds the space of a structure template, which is placed apart from the grid
    TEMPLATE,
    AIR,

    POCKET_WALL,
    ROCK,
    ROCK_NATIVE,
    VEIN,
    VEIN_WRITHING,
    VEIN_BLOSSOM,
    VEIN_MAW,

    WALL,
    WALL_TRIM,
    PANEL,
    MONOLITH(true),
    FLOOR,
    FLOOR_TRIM,
    CEILING,
    COLUMN,
    STAIRS(true),
    SLAB,
    FENCE(true),
    WINDOW(true),
    RUNNER,

    LANTERN,
    CANDLE,
    GLOW,
    // Invisible, as a lamp on every wall would read as too well kept
    FILL_LIGHT,
    CAMPFIRE,
    CHAIN,

    FLUID,
    POOL_BED,

    METAL_BLOCK,
    METAL_CUT,
    METAL_STAIRS(true),
    METAL_SLAB,
    METAL_WALL(true),

    SOIL,
    SUBSOIL,
    PLANKS,
    FRAME,
    ROOF_STAIRS(true),
    ROOF_SLAB,
    WOOD_FENCE(true),
    DOOR(true),

    LOG,
    LEAVES,
    ROOTS,
    HANGING,
    PLANT,
    TALL_PLANT,
    CAP,
    CAP_GLOW,
    CAP_GILL,
    STEM,

    BOOKSHELF,
    LECTERN,
    FURNACE,
    FORGE,
    ANVIL,
    CAULDRON,
    BARREL,
    HAY,
    COBWEB,
    BELL,
    PIPE,
    PIPE_THIN,
    GRATE(true),
    CHEST,
    NEST,
    // The foot of a trunk a Treant hides in
    TREANT,
    // Where players leave from, always within sight of where they arrive
    RETURN_RIFT,

    CORAL_BLOCK,
    CORAL_GROWTH,
    GLOW_ALGAE,
    BARNACLE,
    ANEMONE,
    KELP,
    KELP_TIP,
    DRIFT_ALGAE,
    DRIFT_ALGAE_TIP,
    WHALE_BONE,
    VENT_CHIMNEY,
    SMOKER_VENT,

    // The black ice holding a Rime Bastion's ruins together, and the rime lying on its ledges
    VOID_ICE,
    RIME_CRUST,
    // A Rime Bastion's hazards: an icicle's segments from the ceiling down, a draft breach in an arrow slit, and a mob frozen into the wall (flipped is its upper half)
    ICICLE_BASE,
    ICICLE_MIDDLE,
    ICICLE_TIP,
    BREACH,
    EFFIGY,
    // Glassed Wastes. Crystals must stay last, as their materials are counted from the first
    TILE,
    TILE_CRAZED,
    GLASS_FLOOR,
    BRITTLE_GLASS,
    // A burned shadow on a wall, facing the room, its upper half flipped
    SHADOW,
    SAND,
    SINKING_SAND,
    SANDFALL,
    CRAB_MOUND_SMALL,
    CRAB_MOUND_MEDIUM,
    // Windward Monastery: rock that gives way at a terrace's edge, nets slung under the edges, a bell frame's beam that keeps a terrace's wind, and painted icons
    CRUMBLE,
    NET,
    GUST,
    ICON,

    // Salt Pits: salt lit by the lamp beside it, the mine's track and the trip across it, a loaded cart waiting at the top of a slope (facing the way it
    // runs), rotten scaffolding, the hidden source of a firedamp pocket, ladders, the salt chandeliers and the lamps burning blue over firedamp
    SALT_GLOW,
    RAIL,
    RAIL_SLOPE,
    TRIP_HOOK,
    TRIPWIRE,
    ORE_CART,
    ROTTEN_TIMBER,
    FIREDAMP_SEEP,
    LADDER,
    FIREDAMP_LAMP,
    // Geode Reliquary: the geodes' shell and the crystal lining it, which mines for shards; habited clusters carry a found habit
    GEODE_RIND,
    CLUSTER_AZURIUM,
    CLUSTER_RUBRUM,
    CLUSTER_AZURIUM_HABITED,
    CLUSTER_RUBRUM_HABITED,
    // Its hazards: lone resonant points that shatter in a chain, singing crystals two tall (flipped is the upper half), and floors of spikes
    RESONANT_AZURIUM,
    RESONANT_RUBRUM,
    SINGING_AZURIUM,
    SINGING_RUBRUM,
    SPIKES_AZURIUM,
    SPIKES_RUBRUM,
    // Leaded glass laid flat over an arcade or a conservatory
    CANOPY,

    // The Grand Theatre: its velvet, boards, marble and painted ceiling
    VELVET,
    BOARDS,
    MARBLE,
    MARBLE_INLAY,
    FRESCO,
    // Its hazards: a trap in the stage, the understage lift and the winch that raises it, a chandelier's hub and a limelight on its stand
    STAGE_TRAP,
    STAGE_LIFT,
    LIFT_WINCH,
    CHANDELIER,
    LIMELIGHT,
    // What its company left, each a box-built prop turned to its facing
    SEAT,
    ORGAN,
    ORGAN_PIPES,
    MUSIC_STAND,
    FOOTLIGHT,
    SCENERY_FLAT,
    TRUNK,
    ROPES,
    SANDBAG,
    ROPE_CLEAT,
    WINCH,
    DRESSING_TABLE,
    MIRROR,
    COSTUME_RACK,
    DRESS_FORM,
    CANDELABRA,
    SCONCE,
    LITTER,

    // The Foundry's machines: a drop press's housing hung in the ceiling, the die it beats on set in the floor, and a belt facing the way it runs
    DROP_PRESS,
    PRESS_DIE,
    CONVEYOR,
    // Palace: a seamed floor tile that springs its room's gates, a gate's housing over a doorway (facing the way through it), and a coffer that tells on its thief
    TRAP_TILE,
    PORTCULLIS_HOUSING,
    TRAPPED_CHEST,
    // Cathedral: a censer's anchor set in a vault (facing the way it swings), a lancet broken through (facing into the room), and a rack of votive candles
    CENSER,
    BROKEN_LANCET,
    VOTIVE_RACK,
    // Void Temple: a vein in the floor that breathes and lifts, a colonnade monolith with an eye in the face it turns to the room, and walkway masonry that
    // comes and goes
    BREATHING_VEIN,
    WATCHING_MONOLITH,
    PHASING_TILE,
    // Corrupted Forest: a spring under a toxic pool that floods it out now and then, and a snare root hanging from a crown
    TIDE_SPRING,
    SNARE_ROOT,
    // Mycosis Hell: a puffball that bursts into a cloud of spores, and floor of ember-veined mycelium that catches and creeps
    SPORE_PUFFBALL,
    EMBER_CARPET,
    // The wild growth of a theme with no flora of its own, a patch clinging to stone, each theme's palette giving its own
    WILD_GROWTH,

    AZURIUM_SMALL,
    AZURIUM_MEDIUM,
    AZURIUM_LARGE,
    RUBRUM_SMALL,
    RUBRUM_MEDIUM,
    RUBRUM_LARGE,
    MEMORIAM_SMALL,
    MEMORIAM_MEDIUM,
    MEMORIAM_LARGE;

    private final boolean connects;

    DungeonMaterial()
    {
        this(false);
    }

    DungeonMaterial(boolean connects)
    {
        this.connects = connects;
    }

    // Its shape depends on its neighbours, which only a post-processing pass can settle across chunks
    public boolean connects()
    {
        return connects;
    }

    public boolean isPassable()
    {
        return switch (this)
        {
            case UNSET, AIR, FILL_LIGHT, FLUID, RUNNER, CANDLE, LANTERN, CHAIN, PLANT, TALL_PLANT, HANGING, COBWEB, RETURN_RIFT,
                 CORAL_GROWTH, GLOW_ALGAE, BARNACLE, ANEMONE, KELP, KELP_TIP, DRIFT_ALGAE, DRIFT_ALGAE_TIP, RIME_CRUST, CRAB_MOUND_SMALL, CRAB_MOUND_MEDIUM,
                 RAIL, RAIL_SLOPE, TRIP_HOOK, TRIPWIRE, LADDER, FIREDAMP_LAMP,
                 SPIKES_AZURIUM, SPIKES_RUBRUM,
                 LITTER, SNARE_ROOT, WILD_GROWTH -> true;
            default -> false;
        };
    }

    public boolean isOpen()
    {
        return this == UNSET || this == AIR || this == FILL_LIGHT;
    }

    public boolean isAnchor()
    {
        return switch (this)
        {
            case ROCK, ROCK_NATIVE, VEIN, VEIN_WRITHING, BREATHING_VEIN, EMBER_CARPET, WALL, PANEL, FLOOR, CEILING, WALL_TRIM, COLUMN, SOIL, SUBSOIL, POOL_BED, CORAL_BLOCK, WHALE_BONE, VENT_CHIMNEY, VOID_ICE,
                 TILE, TILE_CRAZED, GLASS_FLOOR, SAND, ICON, SALT_GLOW, FIREDAMP_SEEP, GEODE_RIND, VELVET, BOARDS, MARBLE, MARBLE_INLAY, FRESCO -> true;
            default -> false;
        };
    }

    public boolean isCube()
    {
        return switch (this)
        {
            case STAIRS, SLAB, FENCE, WINDOW, RUNNER, LANTERN, CANDLE, FILL_LIGHT, CAMPFIRE, CHAIN, METAL_STAIRS, METAL_SLAB, METAL_WALL, ROOF_STAIRS, ROOF_SLAB,
                 WOOD_FENCE, DOOR, HANGING, PLANT, TALL_PLANT, LECTERN, ANVIL, CAULDRON, COBWEB, BELL, PIPE_THIN, GRATE, CHEST, TRAPPED_CHEST, NEST, FLUID,
                 CORAL_GROWTH, GLOW_ALGAE, BARNACLE, ANEMONE, KELP, KELP_TIP, DRIFT_ALGAE, DRIFT_ALGAE_TIP, RIME_CRUST, CRAB_MOUND_SMALL, CRAB_MOUND_MEDIUM,
                 ICICLE_BASE, ICICLE_MIDDLE, ICICLE_TIP, EFFIGY, NET, GUST,
                 RAIL, RAIL_SLOPE, TRIP_HOOK, TRIPWIRE, ORE_CART, LADDER, FIREDAMP_LAMP,
                 CLUSTER_AZURIUM, CLUSTER_RUBRUM, CLUSTER_AZURIUM_HABITED, CLUSTER_RUBRUM_HABITED, RESONANT_AZURIUM, RESONANT_RUBRUM, SINGING_AZURIUM, SINGING_RUBRUM,
                 SPIKES_AZURIUM, SPIKES_RUBRUM,
                 LIFT_WINCH, CHANDELIER, LIMELIGHT, SEAT, ORGAN, ORGAN_PIPES, MUSIC_STAND, FOOTLIGHT, SCENERY_FLAT, TRUNK, ROPES, SANDBAG, ROPE_CLEAT, WINCH,
                 DRESSING_TABLE, MIRROR, COSTUME_RACK, DRESS_FORM, CANDELABRA, SCONCE, LITTER, BROKEN_LANCET, VOTIVE_RACK, SNARE_ROOT, SPORE_PUFFBALL, WILD_GROWTH,
                 AZURIUM_SMALL, AZURIUM_MEDIUM, AZURIUM_LARGE, RUBRUM_SMALL, RUBRUM_MEDIUM, RUBRUM_LARGE, MEMORIAM_SMALL, MEMORIAM_MEDIUM, MEMORIAM_LARGE -> false;
            default -> true;
        };
    }

    public boolean isCrystal()
    {
        return ordinal() >= AZURIUM_SMALL.ordinal();
    }

    public static DungeonMaterial crystal(DungeonCrystal crystal, int size)
    {
        return values()[AZURIUM_SMALL.ordinal() + crystal.ordinal() * 3 + size];
    }

    public DungeonCrystal crystalKind()
    {
        return DungeonCrystal.values()[(ordinal() - AZURIUM_SMALL.ordinal()) / 3];
    }
}
