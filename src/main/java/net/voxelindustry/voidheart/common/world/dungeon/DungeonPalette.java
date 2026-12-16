package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.depths.StrandPlantBlock;
import net.voxelindustry.voidheart.common.content.foundry.FoundryContent;
import net.voxelindustry.voidheart.common.content.monastery.IconPanelBlock;
import net.voxelindustry.voidheart.common.content.monastery.MonasteryContent;
import net.voxelindustry.voidheart.common.content.geode.GeodeClusterBlock;
import net.voxelindustry.voidheart.common.content.geode.GeodeContent;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.common.content.geode.SingingCrystalBlock;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.content.rime.RimeIcicleBlock;
import net.voxelindustry.voidheart.common.content.glassed.CrabMoundBlock;
import net.voxelindustry.voidheart.common.content.glassed.ShadowedGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.ShadowedSandstoneBlock;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.content.theatre.PaintedCeilingBlock;
import net.voxelindustry.voidheart.common.content.palace.PalaceContent;
import net.voxelindustry.voidheart.common.content.cathedral.CathedralContent;
import net.voxelindustry.voidheart.common.content.forest.ForestContent;
import net.voxelindustry.voidheart.common.content.mycosis.MycosisContent;
import net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreProp;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * Which blocks make up each theme. A material with several blocks picks among them by position, so a wall mixes intact and cracked stone.
 */
public final class DungeonPalette
{
    private static final int METAL_REGION_BITS = 4;
    private static final int GROUND_REGION_BITS = 2;
    private static final int REEF_REGION_BITS = 3;
    private static final int DEPTHS_FILL_LIGHT_LEVEL = 11;
    private static final int OVERGROWN_ONE_IN = 7;
    private static final int GLASSED_FILL_LIGHT_LEVEL = 13;
    private static final int MONASTERY_FILL_LIGHT_LEVEL = 13;
    /** The pits are lamplit and dim: the fill light only keeps the halls from going black between lamps. */
    private static final int SALT_PITS_FILL_LIGHT_LEVEL = 8;
    // The geodes light the rooms, so the air between them stays dark
    private static final int GEODE_FILL_LIGHT_LEVEL = 9;
    /** Plain glass to each shadow smear in a street, so about one cell in seven carries one. */
    private static final int GLASS_PER_SMEAR = 6;
    private static final int FILL_LIGHT_LEVEL = 12;
    private static final int DARK_STONE_FILL_LIGHT_LEVEL = 15;
    /** The house is kept dark, so the stage's lamps and the limelights carry the light. */
    private static final int THEATRE_FILL_LIGHT_LEVEL = 8;
    /** Whole seats to each tipped and each broken one. */
    private static final int WHOLE_SEATS = 6;
    private static final int ORIENTATIONS = Direction.values().length * 2;
    private static final Map<DungeonTheme, DungeonPalette> PALETTES = new EnumMap<>(DungeonTheme.class);

    private static final Map<Block, DungeonMaterial> TEMPLATE_MATERIALS = new HashMap<>();

    private final BlockState[][][] options = new BlockState[DungeonMaterial.values().length][][];
    private final DungeonTheme theme;

    private DungeonPalette(DungeonTheme theme)
    {
        common();
        switch (theme)
        {
            case CATHEDRAL -> cathedral();
            case FOUNDRY -> foundry();
            case PALACE -> palace();
            case TEMPLE -> temple();
            case FOREST -> forest();
            case MYCOSIS -> mycosis();
            case DEPTHS -> depths();
            case RIME -> rime();
            case GLASSED -> glassed();
            case MONASTERY -> monastery();
            case SALT_PITS -> saltPits();
            case GEODE -> geode();
            case THEATRE -> theatre();
        }
        var growth = DungeonWeeds.growthOf(theme);
        if (growth != null)
        {
            var block = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.PLACE_GROWTHS.get(growth);
            // A cell points out of the stone, so the patch clings to the face the other way
            byFacing(DungeonMaterial.WILD_GROWTH, facing -> block.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(facing.getOpposite()), true));
        }
        if (options[PANEL.ordinal()] == null)
            options[PANEL.ordinal()] = options[WALL_TRIM.ordinal()];
        if (options[MONOLITH.ordinal()] == null)
            options[MONOLITH.ordinal()] = options[COLUMN.ordinal()];
        this.theme = theme;
    }

    public static synchronized DungeonPalette of(DungeonTheme theme)
    {
        return PALETTES.computeIfAbsent(theme, DungeonPalette::new);
    }

    /**
     * A block of one of the hand built pockets, in this theme's materials and keeping its shape. Void temples keep them as they were built.
     */
    public BlockState redraw(BlockState original, int x, int y, int z)
    {
        // Both themes are dry: the sea left the trench, and the heat dried the city's pools
        if ((theme == DungeonTheme.DEPTHS || theme == DungeonTheme.GLASSED) && !original.getFluidState().isEmpty())
            return original.hasProperty(BlockStateProperties.WATERLOGGED)
                   ? redraw(original.setValue(BlockStateProperties.WATERLOGGED, false), x, y, z)
                   : Blocks.AIR.defaultBlockState();

        var material = theme == DungeonTheme.TEMPLE ? null : templateMaterial(original.getBlock());
        if (material == null)
            return original;
        if (theme == DungeonTheme.DEPTHS && (material == WALL || material == PANEL) && Math.floorMod(x * 31 + y * 17 + z * 13, OVERGROWN_ONE_IN) == 0)
            material = CORAL_BLOCK;

        var variants = options[material.ordinal()];
        return variants[pick(material, variants.length, x, y, z)][0].getBlock().withPropertiesOf(original);
    }

    private static synchronized DungeonMaterial templateMaterial(Block block)
    {
        if (TEMPLATE_MATERIALS.isEmpty())
        {
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_BRICKS, WALL);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_POLISHED, PANEL);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_TILE_SMALL, FLOOR);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_TILE, FLOOR_TRIM);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_SLAB, SLAB);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_BRICKS_SLAB, SLAB);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_BRICKS_STAIRS, STAIRS);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_BRICKS_WALL, FENCE);
            TEMPLATE_MATERIALS.put(VoidHeartBlocks.VOIDSTONE_PILLAR, COLUMN);
            TEMPLATE_MATERIALS.put(Blocks.POLISHED_BLACKSTONE, PANEL);
            TEMPLATE_MATERIALS.put(Blocks.POLISHED_BLACKSTONE_BRICKS, WALL);
            TEMPLATE_MATERIALS.put(Blocks.CHISELED_POLISHED_BLACKSTONE, WALL_TRIM);
            TEMPLATE_MATERIALS.put(Blocks.POLISHED_BLACKSTONE_STAIRS, STAIRS);
            TEMPLATE_MATERIALS.put(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, STAIRS);
            TEMPLATE_MATERIALS.put(Blocks.POLISHED_BLACKSTONE_SLAB, SLAB);
            TEMPLATE_MATERIALS.put(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, SLAB);
            TEMPLATE_MATERIALS.put(Blocks.NETHER_BRICKS, WALL);
            TEMPLATE_MATERIALS.put(Blocks.CRACKED_NETHER_BRICKS, WALL);
            TEMPLATE_MATERIALS.put(Blocks.NETHER_WART_BLOCK, WALL_TRIM);
            TEMPLATE_MATERIALS.put(Blocks.SOUL_LANTERN, LANTERN);
        }
        return TEMPLATE_MATERIALS.get(block);
    }

    public BlockState window(int x, int y, int z)
    {
        var variants = options[WINDOW.ordinal()];
        return variants[pick(WINDOW, variants.length, x, y, z)][0];
    }

    /**
     * @param x y z world position, deciding which block a mixed material becomes
     */
    public BlockState state(short cell, int x, int y, int z)
    {
        var material = DungeonCell.material(cell);
        var variants = options[material.ordinal()];
        boolean flipped = DungeonCell.flipped(cell);
        int orientation = DungeonCell.facing(cell).ordinal() * 2 + (flipped ? 1 : 0);
        // A shadow's upper half takes its pose from the lower half under it
        int pickY = material == SHADOW && flipped ? y - 1 : y;
        var state = variants[pick(material, variants.length, x, pickY, z)][orientation];
        // A painted ceiling shows the piece of its picture its position calls for, so the picture runs on across the ceiling
        if (material == FRESCO && state.getBlock() instanceof PaintedCeilingBlock)
            return state.setValue(PaintedCeilingBlock.PART, PaintedCeilingBlock.partAt(x, z));
        return state;
    }

    private static int pick(DungeonMaterial material, int count, int x, int y, int z)
    {
        if (count == 1)
            return 0;

        int bits = regionBits(material);
        long hash = (x >> bits) * 73856093L ^ (y >> bits) * 19349663L ^ (z >> bits) * 83492791L;
        hash ^= hash >>> 13;
        return (int) Math.floorMod(hash * 0x5DEECE66DL >>> 16, count);
    }

    /**
     * How large the patches of one block are: a wall can be speckled, but ground and metal fittings read better in larger pieces.
     */
    private static int regionBits(DungeonMaterial material)
    {
        return switch (material)
        {
            case METAL_BLOCK, METAL_CUT, METAL_STAIRS, METAL_SLAB, METAL_WALL -> METAL_REGION_BITS;
            case ROCK_NATIVE, SOIL, SUBSOIL, LEAVES -> GROUND_REGION_BITS;
            case LOG -> METAL_REGION_BITS;
            case CORAL_BLOCK, CORAL_GROWTH -> REEF_REGION_BITS;
            default -> 0;
        };
    }

    /**
     * Each block counts once per repeat in the list, which is how a material favours one of its blocks.
     */
    private void set(DungeonMaterial material, Block... blocks)
    {
        var states = new ArrayList<BlockState>();
        for (var block : blocks)
            states.add(baseState(block));
        setStates(material, states);
    }

    private void setStates(DungeonMaterial material, List<BlockState> states)
    {
        var variants = new BlockState[states.size()][];
        for (int variant = 0; variant < variants.length; variant++)
        {
            variants[variant] = new BlockState[ORIENTATIONS];
            for (var facing : Direction.values())
            {
                variants[variant][facing.ordinal() * 2] = oriented(states.get(variant), facing, false);
                variants[variant][facing.ordinal() * 2 + 1] = oriented(states.get(variant), facing, true);
            }
        }
        options[material.ordinal()] = variants;
    }

    /**
     * Dyed and weathering blocks have no field of their own in this version.
     */
    private static Block vanilla(String name)
    {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(name))
                .orElseThrow(() -> new IllegalStateException("Unknown block " + name));
    }

    private static BlockState baseState(Block block)
    {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.LIT))
            state = state.setValue(BlockStateProperties.LIT, true);
        if (state.hasProperty(BlockStateProperties.PERSISTENT))
            state = state.setValue(BlockStateProperties.PERSISTENT, true);
        if (state.hasProperty(BlockStateProperties.BELL_ATTACHMENT))
            state = state.setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.CEILING);
        return state;
    }

    private static BlockState oriented(BlockState state, Direction facing, boolean flipped)
    {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && facing.getAxis().isHorizontal())
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        if (state.hasProperty(BlockStateProperties.FACING))
            state = state.setValue(BlockStateProperties.FACING, facing);
        if (state.hasProperty(BlockStateProperties.AXIS))
            state = state.setValue(BlockStateProperties.AXIS, facing.getAxis());
        if (state.hasProperty(BlockStateProperties.HALF))
            state = state.setValue(BlockStateProperties.HALF, flipped ? Half.TOP : Half.BOTTOM);
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE))
            state = state.setValue(BlockStateProperties.SLAB_TYPE, flipped ? SlabType.TOP : SlabType.BOTTOM);
        if (state.hasProperty(BlockStateProperties.HANGING))
            state = state.setValue(BlockStateProperties.HANGING, flipped);
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF))
            state = state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, flipped ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
        return state;
    }

    private void metals(Block[]... metals)
    {
        var blocks = new ArrayList<Block>();
        var cut = new ArrayList<Block>();
        var stairs = new ArrayList<Block>();
        var slabs = new ArrayList<Block>();
        var walls = new ArrayList<Block>();
        for (var metal : metals)
        {
            blocks.add(metal[0]);
            cut.add(metal[1]);
            stairs.add(metal[2]);
            slabs.add(metal[3]);
            walls.add(metal[4]);
        }
        set(METAL_BLOCK, blocks.toArray(Block[]::new));
        set(METAL_CUT, cut.toArray(Block[]::new));
        set(METAL_STAIRS, stairs.toArray(Block[]::new));
        set(METAL_SLAB, slabs.toArray(Block[]::new));
        set(METAL_WALL, walls.toArray(Block[]::new));
    }

    private static Block[] arrogantIron()
    {
        return new Block[] { VoidHeartBlocks.ARROGANT_IRON_BLOCK, VoidHeartBlocks.CUT_ARROGANT_IRON, VoidHeartBlocks.CUT_ARROGANT_IRON_STAIRS, VoidHeartBlocks.CUT_ARROGANT_IRON_SLAB, VoidHeartBlocks.CUT_ARROGANT_IRON_WALL };
    }

    private static Block[] ravenousGold()
    {
        return new Block[] { VoidHeartBlocks.RAVENOUS_GOLD_BLOCK, VoidHeartBlocks.CUT_RAVENOUS_GOLD, VoidHeartBlocks.CUT_RAVENOUS_GOLD_STAIRS, VoidHeartBlocks.CUT_RAVENOUS_GOLD_SLAB, VoidHeartBlocks.CUT_RAVENOUS_GOLD_WALL };
    }

    /** Wrath's colour where its steel would be too rich to leave standing. */
    private static Block[] redNetherBrick()
    {
        return new Block[] { Blocks.RED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_SLAB, Blocks.RED_NETHER_BRICK_WALL };
    }

    private static Block[] covetousCopper()
    {
        return new Block[] { VoidHeartBlocks.COVETOUS_COPPER_BLOCK, VoidHeartBlocks.CUT_COVETOUS_COPPER, VoidHeartBlocks.CUT_COVETOUS_COPPER_STAIRS, VoidHeartBlocks.CUT_COVETOUS_COPPER_SLAB, VoidHeartBlocks.CUT_COVETOUS_COPPER_WALL };
    }

    private static Block[] listlessLead()
    {
        return new Block[] { VoidHeartBlocks.LISTLESS_LEAD_BLOCK, VoidHeartBlocks.CUT_LISTLESS_LEAD, VoidHeartBlocks.CUT_LISTLESS_LEAD_STAIRS, VoidHeartBlocks.CUT_LISTLESS_LEAD_SLAB, VoidHeartBlocks.CUT_LISTLESS_LEAD_WALL };
    }

    /**
     * What every theme shares, and what most never need to change.
     */
    private void common()
    {
        set(UNSET, Blocks.AIR);
        set(TEMPLATE, Blocks.AIR);
        set(AIR, Blocks.AIR);
        set(POCKET_WALL, VoidHeartBlocks.POCKET_WALL);
        set(ROCK, VoidHeartBlocks.VOIDSTONE);
        set(ROCK_NATIVE, VoidHeartBlocks.VOIDSTONE);
        set(VEIN, VoidHeartBlocks.ELDRITCH_VOIDSTONE);
        set(VEIN_WRITHING, VoidHeartBlocks.VOIDSTONE_WRITHING);
        set(VEIN_BLOSSOM, VoidHeartBlocks.VOIDSTONE_WRITHING_BLOSSOM);
        set(VEIN_MAW, VoidHeartBlocks.VOIDSTONE_WRITHING_MAW);
        set(POOL_BED, VoidHeartBlocks.VOIDSTONE_POLISHED);
        set(NEST, VoidHeartBlocks.BARNACLE_NEST);
        set(TREANT, VoidHeartBlocks.DORMANT_TREANT);

        set(LANTERN, Blocks.LANTERN);
        set(CANDLE, Blocks.CANDLE);
        set(GLOW, Blocks.GLOWSTONE);
        set(CAMPFIRE, Blocks.CAMPFIRE);
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, FILL_LIGHT_LEVEL)));
        set(CHAIN, Blocks.IRON_CHAIN);
        set(FLUID, Blocks.WATER);

        set(SOIL, Blocks.GRASS_BLOCK);
        set(SUBSOIL, Blocks.DIRT);
        set(PLANKS, Blocks.OAK_PLANKS);
        set(FRAME, Blocks.OAK_LOG);
        set(ROOF_STAIRS, Blocks.SPRUCE_STAIRS);
        set(ROOF_SLAB, Blocks.SPRUCE_SLAB);
        set(WOOD_FENCE, Blocks.OAK_FENCE);
        set(DOOR, Blocks.OAK_DOOR);
        set(LOG, Blocks.OAK_LOG);
        set(LEAVES, Blocks.OAK_LEAVES);
        set(ROOTS, Blocks.MANGROVE_ROOTS);
        set(HANGING, Blocks.HANGING_ROOTS);
        set(PLANT, Blocks.SHORT_GRASS);
        set(TALL_PLANT, Blocks.TALL_GRASS);
        set(CAP, Blocks.RED_MUSHROOM_BLOCK);
        set(CAP_GLOW, Blocks.SHROOMLIGHT);
        set(CAP_GILL, Blocks.MAGMA_BLOCK);
        set(STEM, Blocks.MUSHROOM_STEM);

        set(BOOKSHELF, Blocks.BOOKSHELF);
        set(LECTERN, Blocks.LECTERN);
        set(FURNACE, Blocks.FURNACE);
        set(FORGE, Blocks.BLAST_FURNACE);
        set(ANVIL, Blocks.DAMAGED_ANVIL);
        set(CAULDRON, Blocks.CAULDRON);
        set(BARREL, Blocks.BARREL);
        set(HAY, Blocks.HAY_BLOCK);
        set(COBWEB, Blocks.COBWEB);
        set(BELL, Blocks.BELL);
        // Never a block that crafts or smelts back into a vanilla resource, or a ruin would be a mine of ingots
        set(PIPE, Blocks.POLISHED_DEEPSLATE);
        set(PIPE_THIN, Blocks.IRON_BARS);
        set(GRATE, Blocks.IRON_BARS);
        set(CHEST, Blocks.CHEST);
        set(CORAL_BLOCK, Blocks.AIR);
        set(CORAL_GROWTH, Blocks.AIR);
        set(GLOW_ALGAE, Blocks.AIR);
        set(WILD_GROWTH, Blocks.AIR);
        set(BARNACLE, Blocks.AIR);
        set(ANEMONE, Blocks.AIR);
        set(KELP, Blocks.AIR);
        set(KELP_TIP, Blocks.AIR);
        set(DRIFT_ALGAE, Blocks.AIR);
        set(DRIFT_ALGAE_TIP, Blocks.AIR);
        set(WHALE_BONE, Blocks.BONE_BLOCK);
        set(VENT_CHIMNEY, Blocks.AIR);
        set(SMOKER_VENT, Blocks.AIR);
        set(VOID_ICE, VoidHeartBlocks.VOIDSTONE);
        set(RIME_CRUST, Blocks.AIR);
        set(ICICLE_BASE, Blocks.AIR);
        set(ICICLE_MIDDLE, Blocks.AIR);
        set(ICICLE_TIP, Blocks.AIR);
        set(BREACH, Blocks.AIR);
        set(EFFIGY, Blocks.AIR);
        set(TILE, Blocks.AIR);
        set(TILE_CRAZED, Blocks.AIR);
        set(GLASS_FLOOR, Blocks.AIR);
        set(BRITTLE_GLASS, Blocks.AIR);
        set(SHADOW, Blocks.AIR);
        set(SAND, Blocks.AIR);
        set(SINKING_SAND, Blocks.AIR);
        set(SANDFALL, Blocks.AIR);
        set(CRAB_MOUND_SMALL, Blocks.AIR);
        set(CRAB_MOUND_MEDIUM, Blocks.AIR);
        set(CRUMBLE, VoidHeartBlocks.VOIDSTONE);
        set(NET, Blocks.AIR);
        set(GUST, Blocks.AIR);
        set(ICON, VoidHeartBlocks.VOIDSTONE_POLISHED);
        set(SALT_GLOW, VoidHeartBlocks.VOIDSTONE);
        set(RAIL, Blocks.AIR);
        set(RAIL_SLOPE, Blocks.AIR);
        set(TRIP_HOOK, Blocks.AIR);
        set(TRIPWIRE, Blocks.AIR);
        set(ORE_CART, Blocks.AIR);
        set(ROTTEN_TIMBER, Blocks.AIR);
        set(FIREDAMP_SEEP, VoidHeartBlocks.VOIDSTONE);
        set(LADDER, Blocks.LADDER);
        set(FIREDAMP_LAMP, Blocks.SOUL_LANTERN);
        for (var material : List.of(GEODE_RIND, CLUSTER_AZURIUM, CLUSTER_RUBRUM, CLUSTER_AZURIUM_HABITED, CLUSTER_RUBRUM_HABITED, RESONANT_AZURIUM, RESONANT_RUBRUM,
                SINGING_AZURIUM, SINGING_RUBRUM, SPIKES_AZURIUM, SPIKES_RUBRUM, CANOPY))
            set(material, Blocks.AIR);
        for (var material : new DungeonMaterial[] { VELVET, BOARDS, MARBLE, MARBLE_INLAY, FRESCO, STAGE_TRAP, STAGE_LIFT, LIFT_WINCH, CHANDELIER, LIMELIGHT, SEAT,
                ORGAN, ORGAN_PIPES, MUSIC_STAND, FOOTLIGHT, SCENERY_FLAT, TRUNK, ROPES, SANDBAG, ROPE_CLEAT, WINCH, DRESSING_TABLE, MIRROR, COSTUME_RACK,
                DRESS_FORM, CANDELABRA, SCONCE, LITTER })
            set(material, Blocks.AIR);
        for (var material : List.of(DROP_PRESS, PRESS_DIE, CONVEYOR, TRAP_TILE, PORTCULLIS_HOUSING, TRAPPED_CHEST, CENSER, BROKEN_LANCET, VOTIVE_RACK,
                BREATHING_VEIN, WATCHING_MONOLITH, PHASING_TILE, TIDE_SPRING, SNARE_ROOT, SPORE_PUFFBALL, EMBER_CARPET))
            set(material, Blocks.AIR);
        set(RETURN_RIFT, VoidHeartBlocks.ARMILLARY_RIFT);

        set(AZURIUM_SMALL, VoidHeartBlocks.SMALL_AZURIUM_BUNDLE);
        set(AZURIUM_MEDIUM, VoidHeartBlocks.MEDIUM_AZURIUM_BUNDLE);
        set(AZURIUM_LARGE, VoidHeartBlocks.LARGE_AZURIUM_BUNDLE);
        set(RUBRUM_SMALL, VoidHeartBlocks.SMALL_RUBRUM_BUNDLE);
        set(RUBRUM_MEDIUM, VoidHeartBlocks.MEDIUM_RUBRUM_BUNDLE);
        set(RUBRUM_LARGE, VoidHeartBlocks.LARGE_RUBRUM_BUNDLE);
        set(MEMORIAM_SMALL, VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE);
        set(MEMORIAM_MEDIUM, VoidHeartBlocks.MEDIUM_MEMORIAM_BUNDLE);
        set(MEMORIAM_LARGE, VoidHeartBlocks.LARGE_MEMORIAM_BUNDLE);
    }

    private void cathedral()
    {
        metals(arrogantIron());
        set(ROCK_NATIVE, Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF);
        set(WALL, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS);
        set(WALL_TRIM, Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_ANDESITE);
        set(PANEL, Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE);
        set(FLOOR, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES);
        set(FLOOR_TRIM, Blocks.DEEPSLATE_TILES);
        set(CEILING, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
        set(COLUMN, Blocks.POLISHED_ANDESITE);
        set(STAIRS, Blocks.STONE_BRICK_STAIRS);
        set(SLAB, Blocks.STONE_BRICK_SLAB);
        set(FENCE, Blocks.STONE_BRICK_WALL);
        set(WINDOW, vanilla("purple_stained_glass_pane"), vanilla("red_stained_glass_pane"), vanilla("blue_stained_glass_pane"), vanilla("yellow_stained_glass_pane"));
        set(RUNNER, vanilla("red_carpet"));
        set(CENSER, CathedralContent.CENSER);
        set(BROKEN_LANCET, CathedralContent.BROKEN_LANCET);
        set(VOTIVE_RACK, CathedralContent.VOTIVE_RACK);
    }

    private void foundry()
    {
        metals(covetousCopper());
        set(ROCK_NATIVE, Blocks.TUFF, Blocks.TUFF, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE);
        set(WALL, Blocks.TUFF_BRICKS, Blocks.TUFF_BRICKS, Blocks.POLISHED_TUFF, Blocks.BRICKS);
        set(WALL_TRIM, vanilla("waxed_exposed_cut_copper"), vanilla("waxed_cut_copper"));
        set(PANEL, Blocks.POLISHED_TUFF, Blocks.SMOOTH_BASALT);
        // Cast plates of basalt, not iron blocks, and cut copper rather than whole blocks: nothing here crafts back into ingots
        set(FLOOR, Blocks.SMOOTH_STONE, Blocks.SMOOTH_STONE, Blocks.POLISHED_TUFF, Blocks.SMOOTH_BASALT);
        set(FLOOR_TRIM, Blocks.CHISELED_TUFF, Blocks.SMOOTH_BASALT);
        set(CEILING, Blocks.SMOOTH_BASALT);
        set(COLUMN, vanilla("waxed_cut_copper"), vanilla("waxed_exposed_chiseled_copper"));
        set(STAIRS, Blocks.TUFF_BRICK_STAIRS);
        set(SLAB, Blocks.SMOOTH_STONE_SLAB);
        set(FENCE, Blocks.IRON_BARS);
        set(WINDOW, Blocks.IRON_BARS);
        set(RUNNER, vanilla("black_carpet"));
        set(GLOW, Blocks.OCHRE_FROGLIGHT);
        set(FLUID, Blocks.LAVA);
        set(POOL_BED, Blocks.SMOOTH_BASALT);
        set(PIPE, vanilla("waxed_cut_copper"), vanilla("waxed_exposed_cut_copper"), vanilla("waxed_weathered_cut_copper"));
        set(PIPE_THIN, vanilla("waxed_copper_grate"));
        set(DROP_PRESS, FoundryContent.DROP_PRESS);
        set(PRESS_DIE, FoundryContent.PRESS_DIE);
        set(CONVEYOR, FoundryContent.CONVEYOR);
    }

    private void palace()
    {
        metals(ravenousGold());
        set(ROCK_NATIVE, Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.TERRACOTTA);
        set(WALL, Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE);
        set(WALL_TRIM, Blocks.CHISELED_SANDSTONE, Blocks.CUT_RED_SANDSTONE);
        set(PANEL, Blocks.SMOOTH_RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE);
        set(FLOOR, Blocks.CUT_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE);
        set(FLOOR_TRIM, vanilla("cyan_terracotta"), vanilla("blue_terracotta"));
        set(CEILING, Blocks.SMOOTH_RED_SANDSTONE);
        set(COLUMN, Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_BLOCK);
        set(STAIRS, Blocks.SMOOTH_SANDSTONE_STAIRS);
        set(SLAB, Blocks.SMOOTH_SANDSTONE_SLAB);
        set(FENCE, Blocks.SANDSTONE_WALL);
        set(WINDOW, vanilla("orange_stained_glass_pane"), vanilla("yellow_stained_glass_pane"));
        set(RUNNER, vanilla("red_carpet"));
        set(GLOW, Blocks.SEA_LANTERN);
        set(POOL_BED, vanilla("cyan_terracotta"));
        set(PLANT, Blocks.POTTED_CACTUS);
        set(TRAP_TILE, PalaceContent.TRAP_TILE);
        set(PORTCULLIS_HOUSING, PalaceContent.PORTCULLIS_HOUSING);
        set(TRAPPED_CHEST, Blocks.TRAPPED_CHEST);
    }

    private void temple()
    {
        metals(listlessLead());
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, DARK_STONE_FILL_LIGHT_LEVEL)));
        setStates(MONOLITH, List.of(VoidHeartBlocks.VOID_MONOLITH.defaultBlockState().setValue(StateProperties.BROKEN, true)));
        set(ROCK_NATIVE, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BASALT);
        set(WALL, VoidHeartBlocks.VOIDSTONE_BRICKS, VoidHeartBlocks.VOIDSTONE_BRICKS, VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED);
        set(WALL_TRIM, VoidHeartBlocks.VOIDSTONE_TILE_SMALL);
        set(PANEL, VoidHeartBlocks.VOIDSTONE_POLISHED);
        set(FLOOR, VoidHeartBlocks.VOIDSTONE_POLISHED);
        set(FLOOR_TRIM, VoidHeartBlocks.VOIDSTONE_BRICKS);
        set(CEILING, VoidHeartBlocks.VOIDSTONE_BRICKS, VoidHeartBlocks.VOIDSTONE_POLISHED);
        set(COLUMN, VoidHeartBlocks.VOIDSTONE_PILLAR, VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR);
        set(STAIRS, VoidHeartBlocks.VOIDSTONE_BRICKS_STAIRS);
        set(SLAB, VoidHeartBlocks.VOIDSTONE_TILE_SMALL_SLAB);
        set(FENCE, VoidHeartBlocks.VOIDSTONE_BRICKS_WALL);
        set(WINDOW, Blocks.CRYING_OBSIDIAN, Blocks.TINTED_GLASS);
        set(RUNNER, vanilla("purple_carpet"));
        set(LANTERN, Blocks.SOUL_LANTERN);
        set(CANDLE, vanilla("purple_candle"));
        set(GLOW, Blocks.CRYING_OBSIDIAN);
        set(POOL_BED, VoidHeartBlocks.VOIDSTONE_BRICKS);
        set(BREATHING_VEIN, VoidTempleContent.BREATHING_VEIN);
        set(WATCHING_MONOLITH, VoidTempleContent.WATCHING_MONOLITH);
        set(PHASING_TILE, VoidTempleContent.PHASING_VOIDSTONE);
    }

    private void forest()
    {
        metals(covetousCopper());
        set(ROCK_NATIVE, Blocks.MUD);
        set(WALL, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE);
        set(PANEL, Blocks.MOSSY_COBBLESTONE);
        set(WALL_TRIM, Blocks.STRIPPED_DARK_OAK_WOOD, Blocks.MOSSY_STONE_BRICKS);
        set(FLOOR, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE);
        set(FLOOR_TRIM, Blocks.DARK_OAK_PLANKS, Blocks.PODZOL);
        set(CEILING, Blocks.PACKED_MUD, Blocks.MUDDY_MANGROVE_ROOTS);
        set(COLUMN, Blocks.DARK_OAK_LOG);
        set(STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS);
        set(SLAB, Blocks.MOSSY_COBBLESTONE_SLAB);
        set(FENCE, Blocks.DARK_OAK_FENCE);
        set(WINDOW, Blocks.DARK_OAK_FENCE);
        set(RUNNER, Blocks.MOSS_CARPET);
        set(SOIL, Blocks.MOSS_BLOCK);
        set(SUBSOIL, Blocks.MUD, Blocks.DIRT);
        set(PLANKS, Blocks.DARK_OAK_PLANKS);
        set(FRAME, Blocks.DARK_OAK_LOG);
        set(ROOF_STAIRS, Blocks.DARK_OAK_STAIRS);
        set(ROOF_SLAB, Blocks.DARK_OAK_SLAB);
        set(WOOD_FENCE, Blocks.DARK_OAK_FENCE);
        set(DOOR, Blocks.DARK_OAK_DOOR);
        set(LOG, Blocks.DARK_OAK_LOG);
        set(LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.PALE_OAK_LEAVES);
        set(HANGING, Blocks.HANGING_ROOTS);
        set(PLANT, Blocks.FERN, Blocks.SHORT_GRASS, Blocks.BROWN_MUSHROOM);
        set(TALL_PLANT, Blocks.LARGE_FERN, Blocks.TALL_GRASS);
        set(GLOW, Blocks.VERDANT_FROGLIGHT);
        set(POOL_BED, Blocks.MUD);
        set(TIDE_SPRING, ForestContent.TIDE_SPRING);
        set(SNARE_ROOT, ForestContent.SNARE_ROOT);
    }

    /**
     * Rock and life of a sea floor with the sea gone. Ruins that sank here are dark prismarine, and its lead has long since stopped caring.
     */
    private void depths()
    {
        metals(listlessLead());
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, DEPTHS_FILL_LIGHT_LEVEL)));
        set(ROCK, VoidHeartBlocks.ABYSSAL_ROCK);
        set(ROCK_NATIVE, VoidHeartBlocks.ABYSSAL_ROCK);
        set(WALL, Blocks.DARK_PRISMARINE, Blocks.DARK_PRISMARINE, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS);
        set(WALL_TRIM, Blocks.PRISMARINE_BRICKS);
        set(PANEL, Blocks.DARK_PRISMARINE);
        set(FLOOR, VoidHeartBlocks.ABYSSAL_SILT, VoidHeartBlocks.ABYSSAL_SILT, VoidHeartBlocks.ABYSSAL_SILT, VoidHeartBlocks.ABYSSAL_ROCK);
        set(FLOOR_TRIM, VoidHeartBlocks.ABYSSAL_ROCK, VoidHeartBlocks.ABYSSAL_SILT);
        set(CEILING, VoidHeartBlocks.ABYSSAL_ROCK);
        set(COLUMN, Blocks.DARK_PRISMARINE);
        set(STAIRS, VoidHeartBlocks.ABYSSAL_ROCK_STAIRS);
        set(SLAB, VoidHeartBlocks.ABYSSAL_ROCK_SLAB);
        set(FENCE, VoidHeartBlocks.ABYSSAL_ROCK_WALL);
        set(WINDOW, vanilla("cyan_stained_glass_pane"), vanilla("light_blue_stained_glass_pane"));
        set(RUNNER, vanilla("cyan_carpet"));
        set(LANTERN, Blocks.SOUL_LANTERN);
        set(CANDLE, vanilla("cyan_candle"));
        set(GLOW, Blocks.SEA_LANTERN);
        set(FLUID, Blocks.AIR);
        set(POOL_BED, VoidHeartBlocks.ABYSSAL_ROCK);
        set(TALL_PLANT, VoidHeartBlocks.GIANT_TUBE_WORMS);

        set(CORAL_BLOCK, VoidHeartBlocks.PALLID_CORAL_BLOCK, VoidHeartBlocks.VIOLET_CORAL_BLOCK, VoidHeartBlocks.LUMEN_CORAL_BLOCK);
        set(CORAL_GROWTH, VoidHeartBlocks.PALLID_CORAL, VoidHeartBlocks.VIOLET_CORAL, VoidHeartBlocks.LUMEN_CORAL);
        set(GLOW_ALGAE, VoidHeartBlocks.GLOW_ALGAE);
        set(BARNACLE, VoidHeartBlocks.BARNACLE_CRUST);
        set(ANEMONE, VoidHeartBlocks.STILL_ANEMONE);
        setStates(KELP, List.of(VoidHeartBlocks.STILL_KELP.defaultBlockState().setValue(StrandPlantBlock.TIP, false)));
        setStates(KELP_TIP, List.of(VoidHeartBlocks.STILL_KELP.defaultBlockState().setValue(StrandPlantBlock.TIP, true)));
        setStates(DRIFT_ALGAE, List.of(VoidHeartBlocks.DRIFT_ALGAE.defaultBlockState().setValue(StrandPlantBlock.TIP, false)));
        setStates(DRIFT_ALGAE_TIP, List.of(VoidHeartBlocks.DRIFT_ALGAE.defaultBlockState().setValue(StrandPlantBlock.TIP, true)));
        set(WHALE_BONE, Blocks.BONE_BLOCK);
        set(VENT_CHIMNEY, VoidHeartBlocks.SULFIDE_CRUST);
        set(SMOKER_VENT, VoidHeartBlocks.SMOKER_VENT);
    }

    /**
     * A border keep of grey ashlar frozen where it stood, its pools turned to black ice and its braziers burning cold. Pride held its gates.
     */
    private void rime()
    {
        metals(arrogantIron());
        set(ROCK, RimeContent.RIME_STONE);
        set(ROCK_NATIVE, RimeContent.RIME_STONE, RimeContent.RIME_STONE, Blocks.PACKED_ICE);
        set(WALL, RimeContent.RIME_STONE_BRICKS, RimeContent.RIME_STONE_BRICKS, RimeContent.RIME_STONE_BRICKS, RimeContent.CRACKED_RIME_STONE_BRICKS,
                RimeContent.FROSTED_RIME_STONE_BRICKS);
        set(WALL_TRIM, RimeContent.CHISELED_RIME_STONE, RimeContent.POLISHED_RIME_STONE);
        set(PANEL, RimeContent.POLISHED_RIME_STONE);
        set(FLOOR, RimeContent.RIME_FLAGSTONES, RimeContent.RIME_FLAGSTONES, RimeContent.RIME_FLAGSTONES, RimeContent.POLISHED_RIME_STONE);
        set(FLOOR_TRIM, RimeContent.RIME_STONE_BRICKS, RimeContent.CHISELED_RIME_STONE);
        set(CEILING, RimeContent.RIME_STONE_BRICKS, RimeContent.RIME_STONE);
        set(COLUMN, RimeContent.RIME_STONE_PILLAR);
        set(STAIRS, RimeContent.RIME_STONE_BRICKS_STAIRS);
        set(SLAB, RimeContent.RIME_STONE_BRICKS_SLAB);
        set(FENCE, RimeContent.RIME_STONE_BRICKS_WALL);
        set(WINDOW, vanilla("white_stained_glass_pane"), vanilla("light_blue_stained_glass_pane"), Blocks.IRON_BARS);
        set(RUNNER, vanilla("blue_carpet"));
        set(LANTERN, Blocks.SOUL_LANTERN);
        set(CANDLE, vanilla("light_blue_candle"));
        set(GLOW, Blocks.SEA_LANTERN);
        set(CAMPFIRE, Blocks.SOUL_CAMPFIRE);
        set(FLUID, RimeContent.VOID_ICE);
        set(POOL_BED, RimeContent.RIME_STONE);
        set(SOIL, Blocks.SNOW_BLOCK);
        set(SUBSOIL, RimeContent.RIME_STONE);
        set(PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS);
        set(FRAME, Blocks.DARK_OAK_LOG);
        set(ROOF_STAIRS, Blocks.DARK_OAK_STAIRS);
        set(ROOF_SLAB, Blocks.DARK_OAK_SLAB);
        set(WOOD_FENCE, Blocks.DARK_OAK_FENCE);
        set(DOOR, Blocks.DARK_OAK_DOOR);
        set(LOG, Blocks.DARK_OAK_LOG);
        set(LEAVES, Blocks.SPRUCE_LEAVES);
        // Nothing grows in the cold: where a theme plants something, rime lies instead
        set(PLANT, RimeContent.RIME_CRUST);
        set(TALL_PLANT, RimeContent.RIME_CRUST);
        set(VOID_ICE, RimeContent.VOID_ICE);
        set(RIME_CRUST, RimeContent.RIME_CRUST);
        setStates(ICICLE_BASE, List.of(icicle(RimeIcicleBlock.Segment.BASE)));
        setStates(ICICLE_MIDDLE, List.of(icicle(RimeIcicleBlock.Segment.MIDDLE)));
        setStates(ICICLE_TIP, List.of(icicle(RimeIcicleBlock.Segment.TIP)));
        set(BREACH, RimeContent.BREACH);
        set(EFFIGY, RimeContent.FROZEN_EFFIGY);
    }

    /**
     * Rock salt carved into halls, cut salt underfoot and spruce mine timber, lit by copper lamps that the salt around them glows back. The track, its
     * cart and its trip, the rotten scaffolding and the firedamp all come from here.
     */
    private void saltPits()
    {
        metals(covetousCopper());
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, SALT_PITS_FILL_LIGHT_LEVEL)));
        set(ROCK, SaltPitsContent.PIT_ROCK);
        set(ROCK_NATIVE, SaltPitsContent.ROCK_SALT, SaltPitsContent.ROCK_SALT, SaltPitsContent.PIT_ROCK);
        set(WALL, SaltPitsContent.ROCK_SALT);
        set(WALL_TRIM, SaltPitsContent.CARVED_SALT);
        set(PANEL, SaltPitsContent.CARVED_SALT);
        set(FLOOR, SaltPitsContent.CUT_SALT);
        set(FLOOR_TRIM, SaltPitsContent.SALT_BRICKS);
        set(CEILING, SaltPitsContent.ROCK_SALT);
        set(COLUMN, SaltPitsContent.SALT_PILLAR);
        set(MONOLITH, SaltPitsContent.SALT_PILLAR);
        set(STAIRS, SaltPitsContent.SALT_BRICK_STAIRS);
        set(SLAB, SaltPitsContent.SALT_BRICK_SLAB);
        set(FENCE, SaltPitsContent.SALT_BRICK_WALL);
        set(WINDOW, vanilla("waxed_exposed_copper_bars"));
        set(RUNNER, vanilla("brown_carpet"));
        set(LANTERN, vanilla("waxed_exposed_copper_lantern"));
        set(CHAIN, vanilla("waxed_exposed_copper_chain"));
        set(CANDLE, vanilla("white_candle"));
        set(GLOW, SaltPitsContent.SALT_GLOW);
        set(POOL_BED, SaltPitsContent.CUT_SALT);
        set(SOIL, SaltPitsContent.ROCK_SALT);
        set(SUBSOIL, SaltPitsContent.PIT_ROCK);
        set(PLANKS, Blocks.SPRUCE_PLANKS);
        set(FRAME, Blocks.SPRUCE_LOG);
        set(ROOF_STAIRS, Blocks.SPRUCE_STAIRS);
        set(ROOF_SLAB, Blocks.SPRUCE_SLAB);
        set(WOOD_FENCE, Blocks.SPRUCE_FENCE);
        set(DOOR, Blocks.SPRUCE_DOOR);
        set(LOG, Blocks.STRIPPED_SPRUCE_LOG);
        set(LEAVES, SaltPitsContent.CUT_SALT);
        // Nothing grows down the mine
        set(PLANT, Blocks.AIR);
        set(TALL_PLANT, Blocks.AIR);
        set(HANGING, Blocks.AIR);

        set(SALT_GLOW, SaltPitsContent.SALT_GLOW);
        byFacing(RAIL, facing -> Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
                facing.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH));
        byFacing(RAIL_SLOPE, facing -> Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, switch (facing)
        {
            case EAST -> RailShape.ASCENDING_EAST;
            case WEST -> RailShape.ASCENDING_WEST;
            case SOUTH -> RailShape.ASCENDING_SOUTH;
            default -> RailShape.ASCENDING_NORTH;
        }));
        byFacing(TRIP_HOOK, facing -> Blocks.TRIPWIRE_HOOK.defaultBlockState()
                .setValue(TripWireHookBlock.FACING, facing.getAxis().isHorizontal() ? facing : Direction.NORTH)
                .setValue(TripWireHookBlock.ATTACHED, true));
        // The wire runs along its facing's axis, between the two hooks
        byFacing(TRIPWIRE, facing -> Blocks.TRIPWIRE.defaultBlockState()
                .setValue(TripWireBlock.ATTACHED, true)
                .setValue(TripWireBlock.EAST, facing.getAxis() == Direction.Axis.X)
                .setValue(TripWireBlock.WEST, facing.getAxis() == Direction.Axis.X)
                .setValue(TripWireBlock.NORTH, facing.getAxis() == Direction.Axis.Z)
                .setValue(TripWireBlock.SOUTH, facing.getAxis() == Direction.Axis.Z));
        set(ORE_CART, SaltPitsContent.ORE_CART);
        set(ROTTEN_TIMBER, SaltPitsContent.ROTTEN_TIMBER);
        set(FIREDAMP_SEEP, SaltPitsContent.FIREDAMP_SEEP);
        set(LADDER, Blocks.LADDER);
        set(CHANDELIER, SaltPitsContent.SALT_CHANDELIER);
        set(FIREDAMP_LAMP, Blocks.SOUL_LANTERN);
    }

    /**
     * A material whose block takes another shape for each facing, beyond what {@link #oriented} sets.
     */
    private void byFacing(DungeonMaterial material, java.util.function.Function<Direction, BlockState> state)
    {
        var variants = new BlockState[1][ORIENTATIONS];
        for (var facing : Direction.values())
        {
            variants[0][facing.ordinal() * 2] = state.apply(facing);
            variants[0][facing.ordinal() * 2 + 1] = state.apply(facing);
        }
        options[material.ordinal()] = variants;
    }

    private static BlockState icicle(RimeIcicleBlock.Segment segment)
    {
        return RimeContent.ICICLE.defaultBlockState().setValue(RimeIcicleBlock.SEGMENT, segment);
    }

    /**
     * Sun sandstone, glazed tile and the glass the flash left. Shadows are a sixth of their wall's pose each, picked by position, so no two walls repeat.
     */
    private void glassed()
    {
        metals(ravenousGold());
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, GLASSED_FILL_LIGHT_LEVEL)));
        set(ROCK, VoidHeartBlocks.SUN_SANDSTONE);
        set(ROCK_NATIVE, VoidHeartBlocks.SUN_SANDSTONE, VoidHeartBlocks.SUN_SANDSTONE, VoidHeartBlocks.VOID_SAND);
        set(WALL, VoidHeartBlocks.SUN_SANDSTONE_BRICKS, VoidHeartBlocks.SUN_SANDSTONE_BRICKS, VoidHeartBlocks.SUN_SANDSTONE_BRICKS, VoidHeartBlocks.GLASSED_SANDSTONE);
        set(WALL_TRIM, VoidHeartBlocks.CUT_SUN_SANDSTONE, VoidHeartBlocks.CARVED_SUN_SANDSTONE);
        set(PANEL, VoidHeartBlocks.TURQUOISE_TILE);
        set(FLOOR, VoidHeartBlocks.SUN_SANDSTONE_BRICKS, VoidHeartBlocks.CUT_SUN_SANDSTONE, VoidHeartBlocks.GLASSED_SANDSTONE);
        set(FLOOR_TRIM, VoidHeartBlocks.LAPIS_TILE, VoidHeartBlocks.TURQUOISE_TILE);
        set(CEILING, VoidHeartBlocks.CUT_SUN_SANDSTONE);
        set(COLUMN, VoidHeartBlocks.CUT_SUN_SANDSTONE, VoidHeartBlocks.CARVED_SUN_SANDSTONE);
        set(STAIRS, VoidHeartBlocks.SUN_SANDSTONE_BRICK_STAIRS);
        set(SLAB, VoidHeartBlocks.SUN_SANDSTONE_BRICK_SLAB);
        set(FENCE, VoidHeartBlocks.SUN_SANDSTONE_WALL);
        set(WINDOW, VoidHeartBlocks.FUSED_GLASS);
        set(RUNNER, vanilla("orange_carpet"), vanilla("red_carpet"));
        set(LANTERN, Blocks.LANTERN);
        set(CANDLE, vanilla("orange_candle"));
        set(GLOW, Blocks.SHROOMLIGHT);
        // The pools ran dry in the heat
        set(FLUID, Blocks.AIR);
        set(POOL_BED, VoidHeartBlocks.TURQUOISE_TILE);
        set(PLANT, Blocks.DEAD_BUSH);
        set(TALL_PLANT, Blocks.DEAD_BUSH);
        set(LOG, VoidHeartBlocks.FUSED_GLASS);
        set(LEAVES, VoidHeartBlocks.FUSED_GLASS);

        set(TILE, VoidHeartBlocks.TURQUOISE_TILE, VoidHeartBlocks.TURQUOISE_TILE, VoidHeartBlocks.LAPIS_TILE);
        set(TILE_CRAZED, VoidHeartBlocks.TURQUOISE_TILE, VoidHeartBlocks.LAPIS_TILE, VoidHeartBlocks.SUN_SANDSTONE_BRICKS);
        var glass = new ArrayList<BlockState>();
        for (int i = 0; i < GLASS_PER_SMEAR; i++)
            glass.add(VoidHeartBlocks.FUSED_GLASS.defaultBlockState());
        for (int smear = 0; smear < ShadowedGlassBlock.SMEARS; smear++)
            glass.add(VoidHeartBlocks.SHADOWED_GLASS.defaultBlockState().setValue(ShadowedGlassBlock.SMEAR, smear));
        setStates(GLASS_FLOOR, glass);
        set(BRITTLE_GLASS, VoidHeartBlocks.BRITTLE_GLASS);
        var shadows = new ArrayList<BlockState>();
        for (int pose = 0; pose < ShadowedSandstoneBlock.POSES; pose++)
            shadows.add(VoidHeartBlocks.SHADOWED_SANDSTONE.defaultBlockState().setValue(ShadowedSandstoneBlock.POSE, pose));
        setStates(SHADOW, shadows);
        set(SAND, VoidHeartBlocks.VOID_SAND);
        set(SINKING_SAND, VoidHeartBlocks.SINKING_SAND);
        set(SANDFALL, VoidHeartBlocks.SANDFALL_SOURCE);
        setStates(CRAB_MOUND_SMALL, List.of(VoidHeartBlocks.CRAB_MOUND.defaultBlockState().setValue(CrabMoundBlock.SIZE, 0)));
        setStates(CRAB_MOUND_MEDIUM, List.of(VoidHeartBlocks.CRAB_MOUND.defaultBlockState().setValue(CrabMoundBlock.SIZE, 1)));
    }

    /**
     * Whitewashed walls and red tile on pillars of grey conglomerate, galleries of weathered timber hung over the drop. Sloth kept its lead.
     */
    private void monastery()
    {
        metals(listlessLead());
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, MONASTERY_FILL_LIGHT_LEVEL)));
        set(ROCK, MonasteryContent.PILLAR_ROCK);
        set(ROCK_NATIVE, MonasteryContent.PILLAR_ROCK, MonasteryContent.PILLAR_ROCK, Blocks.TUFF);
        // Stains and flaking stay rare, so a wall reads as one fresh coat with a few weathered patches
        var wash = new ArrayList<Block>(Collections.nCopies(10, MonasteryContent.WHITEWASH));
        wash.add(MonasteryContent.STAINED_WHITEWASH);
        wash.add(MonasteryContent.FLAKING_WHITEWASH);
        set(WALL, wash.toArray(Block[]::new));
        set(WALL_TRIM, MonasteryContent.PILLAR_ROCK, MonasteryContent.PILLAR_FLAGSTONES);
        set(PANEL, MonasteryContent.WHITEWASH);
        set(FLOOR, MonasteryContent.PILLAR_FLAGSTONES, MonasteryContent.PILLAR_FLAGSTONES, MonasteryContent.PILLAR_FLAGSTONES, MonasteryContent.PILLAR_ROCK);
        set(FLOOR_TRIM, MonasteryContent.PILLAR_ROCK);
        set(CEILING, MonasteryContent.GALLERY_PLANKS);
        set(COLUMN, MonasteryContent.GALLERY_BEAM);
        set(STAIRS, MonasteryContent.PILLAR_ROCK_STAIRS);
        set(SLAB, MonasteryContent.PILLAR_ROCK_SLAB);
        set(FENCE, MonasteryContent.GALLERY_FENCE);
        set(WINDOW, Blocks.GLASS_PANE, vanilla("brown_stained_glass_pane"));
        set(RUNNER, vanilla("red_carpet"));
        set(LANTERN, Blocks.LANTERN);
        set(CANDLE, vanilla("yellow_candle"), Blocks.CANDLE);
        set(GLOW, Blocks.SHROOMLIGHT);
        set(POOL_BED, MonasteryContent.PILLAR_ROCK);
        set(SOIL, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT);
        set(SUBSOIL, Blocks.DIRT, MonasteryContent.PILLAR_ROCK);
        set(PLANKS, MonasteryContent.GALLERY_PLANKS);
        set(FRAME, MonasteryContent.GALLERY_BEAM);
        set(LOG, MonasteryContent.GALLERY_BEAM);
        set(ROOF_STAIRS, MonasteryContent.ROOF_TILE_STAIRS);
        set(ROOF_SLAB, MonasteryContent.ROOF_TILE_SLAB);
        set(WOOD_FENCE, MonasteryContent.GALLERY_FENCE);
        set(DOOR, Blocks.SPRUCE_DOOR);
        set(LEAVES, Blocks.OAK_LEAVES);
        set(PLANT, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.DEAD_BUSH);
        set(TALL_PLANT, Blocks.TALL_GRASS);
        set(CRUMBLE, MonasteryContent.CRUMBLING_ROCK);
        set(NET, MonasteryContent.NETTING);
        set(GUST, MonasteryContent.BELL_YOKE);
        var icons = new ArrayList<BlockState>();
        for (int icon = 0; icon < IconPanelBlock.ICONS; icon++)
            icons.add(MonasteryContent.ICON_PANEL.defaultBlockState().setValue(IconPanelBlock.ICON, icon));
        setStates(ICON, icons);
    }

    /**
     * Pale limestone and green bronze, leaded glass and floral mosaic, split by geodes of azurium and rubrum. Wrath tore it open, and its gates are
     * red nether brick.
     */
    private void geode()
    {
        metals(redNetherBrick());
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, GEODE_FILL_LIGHT_LEVEL)));
        // The ground the crystal grew in keeps the layers of an overworld geode: tuff, then calcite and basalt toward the crystal
        set(ROCK, Blocks.TUFF);
        set(ROCK_NATIVE, Blocks.TUFF, Blocks.TUFF, Blocks.CALCITE, Blocks.SMOOTH_BASALT);
        set(WALL, GeodeContent.NOUVEAU_STONE_BRICKS, GeodeContent.NOUVEAU_STONE_BRICKS, GeodeContent.NOUVEAU_STONE_BRICKS, GeodeContent.NOUVEAU_STONE);
        set(WALL_TRIM, GeodeContent.CARVED_NOUVEAU_STONE);
        set(PANEL, GeodeContent.NOUVEAU_STONE, GeodeContent.MOSAIC_TILE);
        set(FLOOR, GeodeContent.MOSAIC_TILE, GeodeContent.MOSAIC_TILE, GeodeContent.MOSAIC_TILE, GeodeContent.BROKEN_MOSAIC_TILE);
        set(FLOOR_TRIM, GeodeContent.NOUVEAU_STONE, GeodeContent.NOUVEAU_STONE_BRICKS);
        set(CEILING, GeodeContent.NOUVEAU_STONE, GeodeContent.NOUVEAU_STONE_BRICKS);
        set(COLUMN, GeodeContent.NOUVEAU_STONE_PILLAR);
        set(STAIRS, GeodeContent.NOUVEAU_STONE_BRICK_STAIRS);
        set(SLAB, GeodeContent.NOUVEAU_STONE_BRICK_SLAB);
        set(FENCE, vanilla("waxed_oxidized_copper_bars"));
        set(WINDOW, GeodeContent.CANOPY_GLASS_PANE);
        set(RUNNER, vanilla("green_carpet"), vanilla("lime_carpet"));
        set(LANTERN, vanilla("waxed_oxidized_copper_lantern"));
        set(CHAIN, vanilla("waxed_oxidized_copper_chain"));
        set(CANDLE, vanilla("white_candle"));
        set(GLOW, Blocks.PEARLESCENT_FROGLIGHT);
        // The fountains dried as the crystal drank the ground
        set(FLUID, Blocks.AIR);
        set(POOL_BED, GeodeContent.MOSAIC_TILE);
        set(SOIL, Blocks.ROOTED_DIRT);
        set(SUBSOIL, Blocks.TUFF);
        set(PLANT, Blocks.DEAD_BUSH);
        set(TALL_PLANT, Blocks.DEAD_BUSH);
        set(FRAME, GeodeContent.GREEN_BRONZE);
        set(PIPE, GeodeContent.GREEN_BRONZE);
        set(PIPE_THIN, vanilla("waxed_oxidized_copper_bars"));
        set(GRATE, vanilla("waxed_oxidized_copper_bars"));
        set(CANOPY, GeodeContent.CANOPY_GLASS);

        set(GEODE_RIND, GeodeContent.GEODE_RIND);
        setStates(CLUSTER_AZURIUM, List.of(cluster(GeodeCrystal.AZURIUM, CrystalHabit.NONE)));
        setStates(CLUSTER_RUBRUM, List.of(cluster(GeodeCrystal.RUBRUM, CrystalHabit.NONE)));
        setStates(CLUSTER_AZURIUM_HABITED, GeodeCrystal.AZURIUM.foundHabits().stream().map(habit -> cluster(GeodeCrystal.AZURIUM, habit)).toList());
        setStates(CLUSTER_RUBRUM_HABITED, GeodeCrystal.RUBRUM.foundHabits().stream().map(habit -> cluster(GeodeCrystal.RUBRUM, habit)).toList());
        setStates(RESONANT_AZURIUM, List.of(GeodeContent.RESONANT_CRYSTAL.defaultBlockState().setValue(GeodeClusterBlock.CRYSTAL, GeodeCrystal.AZURIUM)));
        setStates(RESONANT_RUBRUM, List.of(GeodeContent.RESONANT_CRYSTAL.defaultBlockState().setValue(GeodeClusterBlock.CRYSTAL, GeodeCrystal.RUBRUM)));
        setStates(SINGING_AZURIUM, List.of(GeodeContent.SINGING_CRYSTAL.defaultBlockState().setValue(SingingCrystalBlock.CRYSTAL, GeodeCrystal.AZURIUM)));
        setStates(SINGING_RUBRUM, List.of(GeodeContent.SINGING_CRYSTAL.defaultBlockState().setValue(SingingCrystalBlock.CRYSTAL, GeodeCrystal.RUBRUM)));
        setStates(SPIKES_AZURIUM, List.of(GeodeContent.CRYSTAL_SPIKES.defaultBlockState().setValue(GeodeClusterBlock.CRYSTAL, GeodeCrystal.AZURIUM)));
        setStates(SPIKES_RUBRUM, List.of(GeodeContent.CRYSTAL_SPIKES.defaultBlockState().setValue(GeodeClusterBlock.CRYSTAL, GeodeCrystal.RUBRUM)));
    }

    private static BlockState cluster(GeodeCrystal crystal, CrystalHabit habit)
    {
        return GeodeContent.GEODE_CLUSTER.defaultBlockState().setValue(GeodeClusterBlock.CRYSTAL, crystal).setValue(GeodeClusterBlock.HABIT, habit);
    }

    /**
     * Cream and gilt plaster, crimson velvet and dark stage boards of an opera house, a marble foyer and a fly tower of pale timber. Its house is kept
     * dim, so the stage and its lamps carry the light. Gluttony gilded every rail.
     */
    private void theatre()
    {
        metals(ravenousGold());
        setStates(FILL_LIGHT, List.of(Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, THEATRE_FILL_LIGHT_LEVEL)));
        set(WALL, TheatreContent.THEATRE_PLASTER);
        set(WALL_TRIM, TheatreContent.GILT_CORNICE);
        set(PANEL, TheatreContent.PLASTER_PANEL);
        set(FLOOR, TheatreContent.STAGE_BOARDS);
        set(FLOOR_TRIM, TheatreContent.FLY_TIMBER);
        set(CEILING, TheatreContent.THEATRE_PLASTER, TheatreContent.THEATRE_PLASTER, TheatreContent.PLASTER_PANEL);
        set(COLUMN, TheatreContent.PLASTER_PILASTER);
        set(MONOLITH, TheatreContent.THEATRE_MARBLE);
        set(STAIRS, TheatreContent.THEATRE_MARBLE_STAIRS);
        set(SLAB, TheatreContent.THEATRE_MARBLE_SLAB);
        set(FENCE, TheatreContent.THEATRE_PLASTER_WALL);
        set(WINDOW, vanilla("red_stained_glass_pane"));
        set(RUNNER, vanilla("red_carpet"));
        set(CANDLE, vanilla("white_candle"));
        // No pools in a theatre: a dry marble basin where a theme would fill one
        set(FLUID, Blocks.AIR);
        set(POOL_BED, TheatreContent.THEATRE_MARBLE);
        set(PLANKS, TheatreContent.FLY_TIMBER);
        set(FRAME, TheatreContent.FLY_TIMBER_BEAM);
        set(LOG, TheatreContent.FLY_TIMBER_BEAM);
        set(ROOF_STAIRS, TheatreContent.STAGE_BOARD_STAIRS);
        set(ROOF_SLAB, TheatreContent.STAGE_BOARD_SLAB);
        set(WOOD_FENCE, Blocks.DARK_OAK_FENCE);
        set(DOOR, Blocks.DARK_OAK_DOOR);
        set(PLANT, TheatreContent.prop(TheatreProp.LITTER));
        set(TALL_PLANT, Blocks.AIR);
        set(LEAVES, TheatreContent.CRIMSON_VELVET);

        set(VELVET, TheatreContent.CRIMSON_VELVET);
        set(BOARDS, TheatreContent.STAGE_BOARDS);
        set(MARBLE, TheatreContent.THEATRE_MARBLE);
        set(MARBLE_INLAY, TheatreContent.MARBLE_INLAY);
        set(FRESCO, TheatreContent.PAINTED_CEILING);
        set(STAGE_TRAP, TheatreContent.STAGE_TRAP);
        set(STAGE_LIFT, TheatreContent.STAGE_LIFT);
        set(LIFT_WINCH, TheatreContent.LIFT_WINCH);
        set(CHANDELIER, TheatreContent.CHANDELIER);
        set(LIMELIGHT, TheatreContent.LIMELIGHT);
        var seats = new ArrayList<Block>();
        for (int i = 0; i < WHOLE_SEATS; i++)
            seats.add(TheatreContent.prop(TheatreProp.SEAT));
        seats.add(TheatreContent.prop(TheatreProp.SEAT_TIPPED));
        seats.add(TheatreContent.prop(TheatreProp.SEAT_BROKEN));
        set(SEAT, seats.toArray(Block[]::new));
        set(ORGAN, TheatreContent.prop(TheatreProp.ORGAN));
        set(ORGAN_PIPES, TheatreContent.prop(TheatreProp.ORGAN_PIPES));
        set(MUSIC_STAND, TheatreContent.prop(TheatreProp.MUSIC_STAND));
        set(FOOTLIGHT, TheatreContent.prop(TheatreProp.FOOTLIGHT));
        set(SCENERY_FLAT, TheatreContent.prop(TheatreProp.SCENERY_FLAT));
        set(TRUNK, TheatreContent.prop(TheatreProp.TRUNK));
        set(ROPES, TheatreContent.prop(TheatreProp.ROPES));
        set(SANDBAG, TheatreContent.prop(TheatreProp.SANDBAG));
        set(ROPE_CLEAT, TheatreContent.prop(TheatreProp.ROPE_CLEAT));
        set(WINCH, TheatreContent.prop(TheatreProp.WINCH));
        set(DRESSING_TABLE, TheatreContent.prop(TheatreProp.DRESSING_TABLE));
        set(MIRROR, TheatreContent.prop(TheatreProp.MIRROR));
        set(COSTUME_RACK, TheatreContent.prop(TheatreProp.COSTUME_RACK));
        set(DRESS_FORM, TheatreContent.prop(TheatreProp.DRESS_FORM));
        set(CANDELABRA, TheatreContent.prop(TheatreProp.CANDELABRA));
        set(SCONCE, TheatreContent.prop(TheatreProp.SCONCE));
        set(LITTER, TheatreContent.prop(TheatreProp.LITTER));
    }

    private void mycosis()
    {
        metals(redNetherBrick());
        set(ROCK_NATIVE, Blocks.NETHERRACK, Blocks.NETHERRACK, Blocks.BLACKSTONE);
        set(WALL, Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS);
        set(WALL_TRIM, Blocks.STRIPPED_DARK_OAK_WOOD, Blocks.STONE_BRICKS);
        set(PANEL, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS);
        set(FLOOR, Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.DIRT_PATH);
        set(FLOOR_TRIM, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.COBBLESTONE);
        set(CEILING, Blocks.NETHERRACK);
        set(COLUMN, Blocks.OAK_LOG);
        set(STAIRS, Blocks.COBBLESTONE_STAIRS);
        set(SLAB, Blocks.COBBLESTONE_SLAB);
        set(FENCE, Blocks.OAK_FENCE);
        set(WINDOW, Blocks.GLASS_PANE);
        set(RUNNER, vanilla("orange_carpet"));
        set(SOIL, Blocks.CRIMSON_NYLIUM, Blocks.WARPED_NYLIUM, Blocks.MYCELIUM);
        set(SUBSOIL, Blocks.NETHERRACK);
        set(PLANKS, Blocks.OAK_PLANKS, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS);
        set(PLANT, Blocks.CRIMSON_FUNGUS, Blocks.CRIMSON_ROOTS, Blocks.RED_MUSHROOM);
        set(CAP, Blocks.NETHER_WART_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.NETHER_WART_BLOCK);
        set(STEM, Blocks.CRIMSON_STEM);
        set(GLOW, Blocks.SHROOMLIGHT);
        set(FLUID, Blocks.LAVA);
        set(POOL_BED, Blocks.BLACKSTONE);
        set(SPORE_PUFFBALL, MycosisContent.SPORE_PUFFBALL);
        set(EMBER_CARPET, MycosisContent.EMBER_MYCELIUM);
    }
}
