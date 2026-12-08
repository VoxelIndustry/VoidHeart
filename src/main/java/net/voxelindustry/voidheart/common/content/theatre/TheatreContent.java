package net.voxelindustry.voidheart.common.content.theatre;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks of the Grand Theatre, an opera house the void took in pieces around its stage, and its hazards: falling chandeliers, stage traps over the
 * understage and limelights that show whoever they catch to every mob in the house.
 */
public final class TheatreContent
{
    public static Block THEATRE_PLASTER;
    public static Block THEATRE_PLASTER_STAIRS;
    public static Block THEATRE_PLASTER_SLAB;
    public static Block THEATRE_PLASTER_WALL;
    public static Block PLASTER_PANEL;
    public static Block GILT_CORNICE;
    public static Block PLASTER_PILASTER;
    public static Block PAINTED_CEILING;
    public static Block CRIMSON_VELVET;
    public static Block STAGE_BOARDS;
    public static Block STAGE_BOARD_STAIRS;
    public static Block STAGE_BOARD_SLAB;
    public static Block FLY_TIMBER;
    public static Block FLY_TIMBER_BEAM;
    public static Block THEATRE_MARBLE;
    public static Block THEATRE_MARBLE_STAIRS;
    public static Block THEATRE_MARBLE_SLAB;
    public static Block MARBLE_INLAY;

    public static Block STAGE_TRAP;
    public static Block STAGE_LIFT;
    public static Block LIFT_WINCH;
    public static Block CHANDELIER;
    public static Block LIMELIGHT;

    private static final Map<TheatreProp, Block> PROPS = new EnumMap<>(TheatreProp.class);

    public static BlockEntityType<ChandelierTile> CHANDELIER_TILE;
    public static BlockEntityType<LimelightTile> LIMELIGHT_TILE;
    public static BlockEntityType<LiftWinchBlock.Tile> LIFT_WINCH_TILE;

    public static EntityType<FallingChandelier> FALLING_CHANDELIER;

    public static SimpleParticleType DUST_PARTICLE;

    private TheatreContent()
    {
    }

    public static Block prop(TheatreProp prop)
    {
        return PROPS.get(prop);
    }

    public static void register()
    {
        TheatreSounds.register();

        THEATRE_PLASTER = plaster("theatre_plaster", Block::new);
        THEATRE_PLASTER_STAIRS = VoidHeartBlocks.registerBlock("theatre_plaster_stairs",
                properties -> new CustomStairsBlock(THEATRE_PLASTER.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(THEATRE_PLASTER), true);
        THEATRE_PLASTER_SLAB = VoidHeartBlocks.registerBlock("theatre_plaster_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(THEATRE_PLASTER), true);
        THEATRE_PLASTER_WALL = VoidHeartBlocks.registerBlock("theatre_plaster_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(THEATRE_PLASTER), true);
        PLASTER_PANEL = plaster("plaster_panel", Block::new);
        GILT_CORNICE = plaster("gilt_cornice", Block::new);
        PLASTER_PILASTER = plaster("plaster_pilaster", RotatedPillarBlock::new);
        PAINTED_CEILING = plaster("painted_ceiling", PaintedCeilingBlock::new);

        CRIMSON_VELVET = VoidHeartBlocks.registerBlock("crimson_velvet", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_STEM)
                .instrument(NoteBlockInstrument.GUITAR)
                .sound(SoundType.WOOL)
                .strength(0.8F)
                .ignitedByLava(), true);

        STAGE_BOARDS = timber("stage_boards", Block::new, MapColor.COLOR_BROWN);
        STAGE_BOARD_STAIRS = VoidHeartBlocks.registerBlock("stage_board_stairs",
                properties -> new CustomStairsBlock(STAGE_BOARDS.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(STAGE_BOARDS), true);
        STAGE_BOARD_SLAB = VoidHeartBlocks.registerBlock("stage_board_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(STAGE_BOARDS), true);
        FLY_TIMBER = timber("fly_timber", Block::new, MapColor.WOOD);
        FLY_TIMBER_BEAM = timber("fly_timber_beam", RotatedPillarBlock::new, MapColor.WOOD);

        THEATRE_MARBLE = marble("theatre_marble", Block::new, MapColor.QUARTZ);
        THEATRE_MARBLE_STAIRS = VoidHeartBlocks.registerBlock("theatre_marble_stairs",
                properties -> new CustomStairsBlock(THEATRE_MARBLE.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(THEATRE_MARBLE), true);
        THEATRE_MARBLE_SLAB = VoidHeartBlocks.registerBlock("theatre_marble_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(THEATRE_MARBLE), true);
        MARBLE_INLAY = marble("marble_inlay", Block::new, MapColor.COLOR_RED);

        STAGE_TRAP = VoidHeartBlocks.registerBlock("stage_trap", StageTrapBlock::new, BlockBehaviour.Properties.ofFullCopy(STAGE_BOARDS)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        STAGE_LIFT = VoidHeartBlocks.registerBlock("stage_lift", StageLiftBlock::new, BlockBehaviour.Properties.ofFullCopy(STAGE_BOARDS)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        LIFT_WINCH = VoidHeartBlocks.registerBlock("lift_winch", LiftWinchBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .sound(SoundType.WOOD)
                .strength(2.0F, 6.0F)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE), true);
        CHANDELIER = VoidHeartBlocks.registerBlock("chandelier", ChandelierBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .sound(SoundType.CHAIN)
                .strength(1.0F, 3.0F)
                .noOcclusion()
                .lightLevel(state -> 13)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .pushReaction(PushReaction.POPPED), true);
        LIMELIGHT = VoidHeartBlocks.registerBlock("limelight", LimelightBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .sound(SoundType.LANTERN)
                .strength(0.8F, 3.0F)
                .noOcclusion()
                .lightLevel(state -> 11)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .pushReaction(PushReaction.POPPED), true);

        for (var prop : TheatreProp.values())
        {
            var sound = switch (prop.sound())
            {
                case METAL -> SoundType.LANTERN;
                case WOOD -> SoundType.WOOD;
                case CLOTH -> SoundType.WOOL;
                case STONE -> SoundType.STONE;
                case GLASS -> SoundType.GLASS;
            };
            var properties = BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(0.8F, 3.0F)
                    .sound(sound)
                    .noOcclusion()
                    .lightLevel(state -> prop.light())
                    .pushReaction(PushReaction.POPPED);
            PROPS.put(prop, VoidHeartBlocks.registerBlock(prop.id(), blockProperties -> new TheatrePropBlock(blockProperties, prop), properties, true));
        }

        VoidHeartTiles.registerTile(CHANDELIER_TILE = FabricBlockEntityTypeBuilder.create(ChandelierTile::new, CHANDELIER).build(), "chandelier");
        VoidHeartTiles.registerTile(LIMELIGHT_TILE = FabricBlockEntityTypeBuilder.create(LimelightTile::new, LIMELIGHT).build(), "limelight");
        VoidHeartTiles.registerTile(LIFT_WINCH_TILE = FabricBlockEntityTypeBuilder.create(LiftWinchBlock.Tile::new, LIFT_WINCH).build(), "lift_winch");

        var chandelierKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "falling_chandelier"));
        FALLING_CHANDELIER = Registry.register(BuiltInRegistries.ENTITY_TYPE, chandelierKey,
                EntityType.Builder.<FallingChandelier>of(FallingChandelier::new, MobCategory.MISC)
                        .sized(2.5F, 2)
                        .clientTrackingRange(10)
                        .updateInterval(1)
                        .fireImmune()
                        .noSave()
                        .noSummon()
                        .noLootTable()
                        .build(chandelierKey));

        DUST_PARTICLE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, "theatre_dust"), FabricParticleTypes.simple(false));
    }

    private static Block plaster(String name, Function<BlockBehaviour.Properties, Block> factory)
    {
        return VoidHeartBlocks.registerBlock(name, factory, BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.CALCITE)
                .strength(1.2F, 6.0F), true);
    }

    private static Block marble(String name, Function<BlockBehaviour.Properties, Block> factory, MapColor color)
    {
        return VoidHeartBlocks.registerBlock(name, factory, BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(1.5F, 6.0F), true);
    }

    private static Block timber(String name, Function<BlockBehaviour.Properties, Block> factory, MapColor color)
    {
        return VoidHeartBlocks.registerBlock(name, factory, BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASS)
                .sound(SoundType.WOOD)
                .strength(2.0F, 3.0F)
                .ignitedByLava(), true);
    }
}
