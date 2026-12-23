package net.voxelindustry.voidheart.common.content.shores;

import net.voxelindustry.voidheart.common.content.shores.window.TideWindowBlock;
import net.voxelindustry.voidheart.common.content.shores.window.TideWindowTile;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.SealedApparatusBlock;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.SealedApparatusTile;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusBlock;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusTile;
import net.voxelindustry.voidheart.common.world.shores.FelledMess;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * The blocks of the Shores' coast: bone sand on the strand, the black glass the surf leaves where it licks it, the ash soil inland and the dark violet rock
 * of the cliffs and of the land's underside, from {@code .claude/tools/shores_textures.lua}; and the pale stone the pilgrims build their ways and citadels of,
 * from {@code .claude/tools/shores_citadel.lua}; and the pools of black blood the Weeping leaves, from {@code .claude/tools/shores_weeping.lua}; and the
 * canvas of the sealed dominion's camp, from {@code .claude/tools/shores_camp.lua}.
 */
public final class ShoresContent
{
    public static Block BONE_SAND;
    public static Block BLACK_GLASS;
    public static Block TIDE_GLASS;
    public static Block ASH_SOIL;
    /** The packed ash of a drove road, trodden by the coffles. */
    public static Block TRODDEN_ASH;
    public static Block SHORE_ROCK;

    public static Block PALE_ASHLAR;
    public static Block PALE_ASHLAR_STAIRS;
    public static Block BLED_ASHLAR;
    public static Block RUNE_CUT_ASHLAR;
    public static Block PALE_FLAGSTONE;
    public static Block PALE_NICHE;
    public static Block PALE_RELIEF;

    // The same stone as a citadel is built of, which nothing breaks: a throne hall is entered by its gate
    public static Block CITADEL_ASHLAR;
    public static Block CITADEL_ASHLAR_STAIRS;
    public static Block CITADEL_BLED_ASHLAR;
    public static Block CITADEL_RUNE_ASHLAR;
    public static Block CITADEL_FLAGSTONE;
    public static Block CITADEL_NICHE;
    /** Dark glass in a throne hall's lancets, letting the low sun through and nobody. */
    public static Block CITADEL_GLASS;
    /** Cracked where a hulk was driven into the sealed throne's walls. */
    public static Block CITADEL_CRACKED_ASHLAR;

    // What the Weeping leaves on open ground, drying once it stops
    public static Block BLACK_BLOOD_POOL;
    public static Block BLOOD_VEIL;
    public static Block PRECENTOR_GRILLE;
    public static Block SEALED_APPARATUS;
    // The automatons felled about the sealed throne: those on the floors, and the heavier ones driven into the walls
    public static Block FELLED_MESS;
    public static Block FELLED_HULK;
    public static BlockEntityType<FelledMessTile> FELLED_MESS_TILE;
    public static MooringChainBlock MOORING_CHAIN;
    public static Block TIDE_GLASS_PANE;
    public static BlockEntityType<TideWindowTile> TIDE_WINDOW_TILE;
    public static BlockEntityType<SealedApparatusTile> SEALED_APPARATUS_TILE;
    // Where the Unraised lie in the cliff tombs, their gear about them
    public static Block PALE_SARCOPHAGUS;
    public static BlockEntityType<PaleSarcophagusTile> PALE_SARCOPHAGUS_TILE;

    // The pilgrims' marks on their dominions' open land: the Weeper's menhirs round their tarns, and the urn every mark keeps
    public static Block WEEPING_MENHIR;
    public static Block TARN_CRUST;
    public static Block BARQUE_OAR;
    public static Block LAMP_POST;
    public static Block AVENUE_LAMP;
    public static Block TALLY_STELA;
    public static Block LEDGER_STONE;
    public static Block ALMS_TABLE;
    public static Block ALMS_BOWL;
    public static Block HUNG_CENSER;
    public static Block GREAT_BELL;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.shores.mark.GreatBellTile> GREAT_BELL_TILE;
    public static Block BELL_ROPE;
    public static Block PALE_URN;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile> PALE_URN_TILE;

    // What the tide of nothing leaves on the strand as it falls, taken back by the next
    public static Block FLOTSAM;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTile> FLOTSAM_TILE;
    public static Block TOLL_BOX;
    // The atelier's maker's survey from the sealed dominion's landing to his camp
    public static Block SURVEY_CAIRN;
    public static Block SURVEY_STAKE;
    // The transport wrecked in the sealed dominion: its hull, whole and burnt
    public static Block TRANSPORT_HULL;
    public static Block TRANSPORT_HULL_STAIRS;
    public static Block SCORCHED_TRANSPORT_HULL;

    // What stands on each muster kiln's hearth, where captives are made Taken
    public static Block KILN_CRUCIBLE;

    // The Lamplighter's lamps in its hall, snuffed and kindled in its fight
    public static Block NAVE_LAMP;
    public static Block TALLY_STONE;
    public static Block COIN_DRIFT;

    public static Block FIELD_CANVAS;
    public static Block FIELD_CANVAS_STAIRS;
    public static Block FIELD_CANVAS_SLAB;

    /** The light a rune panel's lit lines give the hall around them. */
    public static final int RUNE_LIGHT = 7;
    /** How much a pool of black blood slows whoever wades through it, a little less than soul sand. */
    public static final float BLACK_BLOOD_SLOWING = 0.5F;
    /** A kiln's crucible is tough, a pickaxe's work of seconds even at its best, and shrugs off all but the greatest blasts. */
    public static final float KILN_HARDNESS = 30F;
    public static final float KILN_BLAST    = 600F;

    private ShoresContent()
    {
    }

    public static void register()
    {
        BONE_SAND = VoidHeartBlocks.registerBlock("bone_sand", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .instrument(NoteBlockInstrument.SNARE)
                .sound(SoundType.SAND)
                .strength(0.5F), true);
        // Glass breaks to any tool and drops by hand, as the mod's other glass does, but a pickaxe takes it fastest
        BLACK_GLASS = VoidHeartBlocks.registerBlock("black_glass", BlackGlassBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.9F)
                .randomTicks(), true);
        TIDE_GLASS = VoidHeartBlocks.registerBlock("tide_glass", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.9F), true);
        TIDE_GLASS_PANE = VoidHeartBlocks.registerBlock("tide_glass_pane", TideWindowBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.3F)
                .noOcclusion(), true);
        VoidHeartTiles.registerTile(TIDE_WINDOW_TILE = FabricBlockEntityTypeBuilder.create(TideWindowTile::new, TIDE_GLASS_PANE).build(), "tide_glass_pane");
        ASH_SOIL = VoidHeartBlocks.registerBlock("ash_soil", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.GRAVEL)
                .strength(0.6F), true);
        TRODDEN_ASH = VoidHeartBlocks.registerBlock("trodden_ash", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.GRAVEL)
                .strength(0.6F), true);
        SHORE_ROCK = VoidHeartBlocks.registerBlock("shore_rock", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.TUFF)
                .strength(1.5F, 6.0F), true);

        PALE_ASHLAR = VoidHeartBlocks.registerBlock("pale_ashlar", CoursedBlock::new, paleStone(), true);
        PALE_ASHLAR_STAIRS = VoidHeartBlocks.registerBlock("pale_ashlar_stairs",
                properties -> new CustomStairsBlock(PALE_ASHLAR.defaultBlockState(), properties), paleStone(), true);
        BLED_ASHLAR = VoidHeartBlocks.registerBlock("bled_ashlar", BledAshlarBlock::new, paleStone(), true);
        RUNE_CUT_ASHLAR = VoidHeartBlocks.registerBlock("rune_cut_ashlar", Block::new, paleStone().lightLevel(state -> RUNE_LIGHT), true);
        PALE_FLAGSTONE = VoidHeartBlocks.registerBlock("pale_flagstone", Block::new, paleStone(), true);
        PALE_NICHE = VoidHeartBlocks.registerBlock("pale_niche", PaleNicheBlock::new, paleStone(), true);
        PALE_RELIEF = VoidHeartBlocks.registerBlock("pale_relief", PaleReliefBlock::new, paleStone(), false);

        CITADEL_ASHLAR = VoidHeartBlocks.registerBlock("citadel_ashlar", CoursedBlock::new, citadelStone(), false);
        CITADEL_ASHLAR_STAIRS = VoidHeartBlocks.registerBlock("citadel_ashlar_stairs",
                properties -> new CustomStairsBlock(CITADEL_ASHLAR.defaultBlockState(), properties), citadelStone(), false);
        CITADEL_BLED_ASHLAR = VoidHeartBlocks.registerBlock("citadel_bled_ashlar", BledAshlarBlock::new, citadelStone(), false);
        CITADEL_RUNE_ASHLAR = VoidHeartBlocks.registerBlock("citadel_rune_ashlar", Block::new, citadelStone().lightLevel(state -> RUNE_LIGHT), false);
        CITADEL_FLAGSTONE = VoidHeartBlocks.registerBlock("citadel_flagstone", Block::new, citadelStone(), false);
        CITADEL_NICHE = VoidHeartBlocks.registerBlock("citadel_niche", PaleNicheBlock::new, citadelStone(), false);
        CITADEL_GLASS = VoidHeartBlocks.registerBlock("citadel_glass", TransparentBlock::new, citadelStone()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false), false);
        CITADEL_CRACKED_ASHLAR = VoidHeartBlocks.registerBlock("citadel_cracked_ashlar", ImpactAshlarBlock::new, citadelStone(), false);

        BLACK_BLOOD_POOL = VoidHeartBlocks.registerBlock("black_blood_pool", BlackBloodPoolBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .sound(SoundType.HONEY_BLOCK)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .replaceable()
                .speedFactor(BLACK_BLOOD_SLOWING)
                .noLootTable()
                .pushReaction(PushReaction.POPPED), false);

        BLOOD_VEIL = VoidHeartBlocks.registerBlock("blood_veil", net.voxelindustry.voidheart.common.content.shores.pilgrim.BloodVeilBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .sound(SoundType.HONEY_BLOCK)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);

        PRECENTOR_GRILLE = VoidHeartBlocks.registerBlock("precentor_grille", net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorGrilleBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.STONE)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);

        SEALED_APPARATUS = VoidHeartBlocks.registerBlock("sealed_apparatus", SealedApparatusBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .sound(SoundType.NETHERITE_BLOCK)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);
        VoidHeartTiles.registerTile(SEALED_APPARATUS_TILE = FabricBlockEntityTypeBuilder.create(SealedApparatusTile::new, SEALED_APPARATUS).build(),
                "sealed_apparatus");

        FELLED_MESS = VoidHeartBlocks.registerBlock("felled_mess", properties -> new FelledMessBlock(properties, FelledMess.Pose.KNEELING), felledMess(), false);
        FELLED_HULK = VoidHeartBlocks.registerBlock("felled_hulk", properties -> new FelledMessBlock(properties, FelledMess.Pose.HUNG), felledMess(), false);
        VoidHeartTiles.registerTile(FELLED_MESS_TILE = FabricBlockEntityTypeBuilder.create(FelledMessTile::new, FELLED_MESS, FELLED_HULK).build(), "felled_mess");

        PALE_SARCOPHAGUS = VoidHeartBlocks.registerBlock("pale_sarcophagus", PaleSarcophagusBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.CALCITE)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);
        VoidHeartTiles.registerTile(PALE_SARCOPHAGUS_TILE = FabricBlockEntityTypeBuilder.create(PaleSarcophagusTile::new, PALE_SARCOPHAGUS).build(), "pale_sarcophagus");

        MOORING_CHAIN = (MooringChainBlock) VoidHeartBlocks.registerBlock("mooring_chain", MooringChainBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .sound(SoundType.NETHERITE_BLOCK)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .forceSolidOn()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);

        KILN_CRUCIBLE = VoidHeartBlocks.registerBlock("kiln_crucible", net.voxelindustry.voidheart.common.content.shores.army.KilnCrucibleBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.TERRACOTTA_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.DEEPSLATE)
                        .strength(KILN_HARDNESS, KILN_BLAST)
                        .lightLevel(state -> net.voxelindustry.voidheart.common.content.shores.army.KilnCrucibleBlock.LIGHT)
                        .noOcclusion()
                        .pushReaction(PushReaction.IMMOVEABLE), true);
        registerLamps();
        registerDrifts();
        registerCanvas();
        registerMarks();
    }

    /**
     * The marks: the menhirs, oars, lamp-posts, stelae, ledger stones and alms tables can be quarried as the way's stone is, the crust dug as ash is,
     * and nothing breaks an urn, an avenue's lamp, an alms bowl, a censer or a great bell and its rope.
     */
    private static void registerMarks()
    {
        WEEPING_MENHIR = VoidHeartBlocks.registerBlock("weeping_menhir", net.voxelindustry.voidheart.common.content.shores.mark.WeepingMenhirBlock::new,
                paleStone(), true);
        TARN_CRUST = VoidHeartBlocks.registerBlock("tarn_crust", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .sound(SoundType.MUD)
                .strength(0.6F), true);
        BARQUE_OAR = VoidHeartBlocks.registerBlock("barque_oar", net.voxelindustry.voidheart.common.content.shores.mark.BarqueOarBlock::new,
                paleStone().noOcclusion(), true);
        LAMP_POST = VoidHeartBlocks.registerBlock("lamp_post", net.voxelindustry.voidheart.common.content.shores.mark.LampPostBlock::new,
                paleStone().noOcclusion(), true);
        TALLY_STELA = VoidHeartBlocks.registerBlock("tally_stela", net.voxelindustry.voidheart.common.content.shores.mark.TallyStelaBlock::new,
                paleStone().noOcclusion(), true);
        LEDGER_STONE = VoidHeartBlocks.registerBlock("ledger_stone", net.voxelindustry.voidheart.common.content.shores.mark.LedgerStoneBlock::new,
                paleStone(), true);
        AVENUE_LAMP = VoidHeartBlocks.registerBlock("avenue_lamp", net.voxelindustry.voidheart.common.content.shores.mark.AvenueLampBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .sound(SoundType.LANTERN)
                        .strength(-1, 3600000)
                        .lightLevel(net.voxelindustry.voidheart.common.content.shores.mark.AvenueLampBlock::light)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
        ALMS_TABLE = VoidHeartBlocks.registerBlock("alms_table", net.voxelindustry.voidheart.common.content.shores.mark.AlmsTableBlock::new,
                paleStone().noOcclusion(), true);
        ALMS_BOWL = VoidHeartBlocks.registerBlock("alms_bowl", net.voxelindustry.voidheart.common.content.shores.mark.AlmsBowlBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.DECORATED_POT)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
        HUNG_CENSER = VoidHeartBlocks.registerBlock("hung_censer", net.voxelindustry.voidheart.common.content.shores.mark.HungCenserBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.DECORATED_POT)
                        .strength(-1, 3600000)
                        .lightLevel(state -> net.voxelindustry.voidheart.common.content.shores.mark.HungCenserBlock.LIGHT)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
        GREAT_BELL = VoidHeartBlocks.registerBlock("great_bell", net.voxelindustry.voidheart.common.content.shores.mark.GreatBellBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.TERRACOTTA_BROWN)
                        .sound(SoundType.ANVIL)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
        VoidHeartTiles.registerTile(GREAT_BELL_TILE = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.shores.mark.GreatBellTile::new,
                GREAT_BELL).build(), "great_bell");
        BELL_ROPE = VoidHeartBlocks.registerBlock("bell_rope", net.voxelindustry.voidheart.common.content.shores.mark.BellRopeBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .sound(SoundType.WOOL)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noCollision()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
        PALE_URN = VoidHeartBlocks.registerBlock("pale_urn", net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.DECORATED_POT)
                        .strength(-1, 3600000)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);
        VoidHeartTiles.registerTile(PALE_URN_TILE = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile::new,
                PALE_URN).build(), "pale_urn");
        // Soaked wood, steel and cloth, broken by hand; it spills what it holds and leaves nothing of itself
        FLOTSAM = VoidHeartBlocks.registerBlock("flotsam", net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .sound(SoundType.WOOD)
                        .strength(0.8F)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.POPPED), false);
        VoidHeartTiles.registerTile(FLOTSAM_TILE = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTile::new,
                FLOTSAM).build(), "flotsam");
        TOLL_BOX = VoidHeartBlocks.registerBlock("toll_box", net.voxelindustry.voidheart.common.content.shores.hold.TollBoxBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.STONE)
                        .strength(-1, 3600000)
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);
    }

    /** The camp's tents: cloth, so it drops by hand. */
    private static void registerCanvas()
    {
        FIELD_CANVAS = VoidHeartBlocks.registerBlock("field_canvas", Block::new, canvas(), true);
        FIELD_CANVAS_STAIRS = VoidHeartBlocks.registerBlock("field_canvas_stairs",
                properties -> new CustomStairsBlock(FIELD_CANVAS.defaultBlockState(), properties), canvas(), true);
        FIELD_CANVAS_SLAB = VoidHeartBlocks.registerBlock("field_canvas_slab", SlabBlock::new, canvas(), true);
        TRANSPORT_HULL = VoidHeartBlocks.registerBlock("transport_hull", Block::new, hull(), true);
        TRANSPORT_HULL_STAIRS = VoidHeartBlocks.registerBlock("transport_hull_stairs",
                properties -> new CustomStairsBlock(TRANSPORT_HULL.defaultBlockState(), properties), hull(), true);
        SCORCHED_TRANSPORT_HULL = VoidHeartBlocks.registerBlock("scorched_transport_hull", Block::new, hull(), true);
        // The survey's marks: a cairn of piled stones to a pickaxe, a wooden stake by hand
        SURVEY_CAIRN = VoidHeartBlocks.registerBlock("survey_cairn", net.voxelindustry.voidheart.common.content.shores.survey.SurveyCairnBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F)
                        .noOcclusion()
                        .pushReaction(PushReaction.POPPED), true);
        SURVEY_STAKE = VoidHeartBlocks.registerBlock("survey_stake", net.voxelindustry.voidheart.common.content.shores.survey.SurveyStakeBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BROWN)
                        .instrument(NoteBlockInstrument.BASS)
                        .sound(SoundType.WOOD)
                        .strength(0.5F)
                        .noOcclusion()
                        .ignitedByLava()
                        .pushReaction(PushReaction.POPPED), true);
    }

    private static BlockBehaviour.Properties hull()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .requiresCorrectToolForDrops()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(5, 1200);
    }

    private static BlockBehaviour.Properties canvas()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_LIGHT_GRAY)
                .instrument(NoteBlockInstrument.GUITAR)
                .sound(SoundType.WOOL)
                .strength(0.8F)
                .ignitedByLava();
    }

    private static void registerDrifts()
    {
        COIN_DRIFT = VoidHeartBlocks.registerBlock("coin_drift", net.voxelindustry.voidheart.common.content.shores.pilgrim.CoinDriftBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.GOLD)
                        .sound(net.voxelindustry.voidheart.common.content.shores.pilgrim.CoinDriftBlock.CLINKING)
                        .strength(-1, 3600000)
                        .speedFactor(net.voxelindustry.voidheart.common.content.shores.pilgrim.CoinDriftBlock.SLOWING)
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), false);
    }

    private static void registerLamps()
    {
        NAVE_LAMP = VoidHeartBlocks.registerBlock("nave_lamp", net.voxelindustry.voidheart.common.content.shores.pilgrim.NaveLampBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GREEN)
                        .sound(SoundType.LANTERN)
                        .strength(-1, 3600000)
                        .lightLevel(net.voxelindustry.voidheart.common.content.shores.pilgrim.NaveLampBlock::light)
                        .noOcclusion()
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
        TALLY_STONE = VoidHeartBlocks.registerBlock("tally_stone", net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyStoneBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.QUARTZ)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.STONE)
                        .strength(-1, 3600000)
                        .lightLevel(net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyStoneBlock::light)
                        .noLootTable()
                        .isValidSpawn((state, level, pos, type) -> false)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
    }

    private static BlockBehaviour.Properties citadelStone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(SoundType.CALCITE)
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE);
    }

    private static BlockBehaviour.Properties felledMess()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(-1, 3600000)
                .noOcclusion()
                .noLootTable()
                .isValidSpawn((state, level, pos, type) -> false)
                .pushReaction(PushReaction.IMMOVEABLE);
    }

    private static BlockBehaviour.Properties paleStone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.CALCITE)
                .strength(3.0F, 9.0F);
    }
}
