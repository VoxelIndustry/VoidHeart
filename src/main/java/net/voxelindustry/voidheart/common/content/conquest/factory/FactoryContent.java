package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The line of stations that makes soldiers from a score, registered once at startup. */
public final class FactoryContent
{
    public static HookRailBlock HOOK_RAIL;
    public static StationBlock  SCORE_DRUM;
    public static StationBlock  FRAME_PRESS;
    public static StationBlock  BLOOD_VAT;
    public static StationBlock  GRAFTING_ARMS;
    public static StationBlock  ARMOURY;
    public static StationBlock  QUICKENING_KILN;

    public static BlockEntityType<ScoreDrumTile> DRUM_TILE;
    public static BlockEntityType<StationTile>   PRESS_TILE;
    public static BlockEntityType<StationTile>   VAT_TILE;
    public static BlockEntityType<StationTile>   ARMS_TILE;
    public static BlockEntityType<ArmouryTile>   ARMOURY_TILE;
    public static BlockEntityType<KilnTile>      KILN_TILE;

    public static EntityType<Soldier> SOLDIER;

    public static ExtendedMenuType<LineMenu, BlockPos> LINE_MENU;

    private static final int KILN_LIGHT = 10;

    private FactoryContent()
    {
    }

    public static void register()
    {
        HOOK_RAIL = (HookRailBlock) VoidHeartBlocks.registerBlock("hook_rail", HookRailBlock::new, properties(), true);
        SCORE_DRUM = station("score_drum", Station.DRUM);
        FRAME_PRESS = station("frame_press", Station.PRESS);
        BLOOD_VAT = station("blood_vat", Station.VAT);
        GRAFTING_ARMS = station("grafting_arms", Station.ARMS);
        ARMOURY = station("armoury", Station.ARMOURY);
        QUICKENING_KILN = station("quickening_kiln", Station.KILN);
        VoidHeartTiles.registerTile(DRUM_TILE = FabricBlockEntityTypeBuilder.create(ScoreDrumTile::new, SCORE_DRUM).build(), "score_drum");
        VoidHeartTiles.registerTile(PRESS_TILE = FabricBlockEntityTypeBuilder.create((pos, state) -> new StationTile(PRESS_TILE, pos, state), FRAME_PRESS).build(), "frame_press");
        VoidHeartTiles.registerTile(VAT_TILE = FabricBlockEntityTypeBuilder.create((pos, state) -> new StationTile(VAT_TILE, pos, state), BLOOD_VAT).build(), "blood_vat");
        VoidHeartTiles.registerTile(ARMS_TILE = FabricBlockEntityTypeBuilder.create((pos, state) -> new StationTile(ARMS_TILE, pos, state), GRAFTING_ARMS).build(), "grafting_arms");
        VoidHeartTiles.registerTile(ARMOURY_TILE = FabricBlockEntityTypeBuilder.create(ArmouryTile::new, ARMOURY).build(), "armoury");
        VoidHeartTiles.registerTile(KILN_TILE = FabricBlockEntityTypeBuilder.create(KilnTile::new, QUICKENING_KILN).build(), "quickening_kiln");
        var soldier = Identifier.fromNamespaceAndPath(MODID, "conquest_soldier");
        SOLDIER = Registry.register(BuiltInRegistries.ENTITY_TYPE, soldier, EntityType.Builder.<Soldier>of(Soldier::new, MobCategory.MISC)
                .sized(1.1F, 1.1F)
                .clientTrackingRange(10)
                .updateInterval(2)
                .noLootTable()
                .build(ResourceKey.create(Registries.ENTITY_TYPE, soldier)));
        FabricDefaultAttributeRegistry.register(SOLDIER, Soldier.createAttributes());
        LINE_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "conquest_line"), new ExtendedMenuType<>(LineMenu::new, BlockPos.STREAM_CODEC));
        PayloadTypeRegistry.clientboundPlay().register(LineSight.TYPE, LineSight.STREAM_CODEC);
    }

    public static StationBlock block(Station station)
    {
        return switch (station)
        {
            case DRUM -> SCORE_DRUM;
            case PRESS -> FRAME_PRESS;
            case VAT -> BLOOD_VAT;
            case ARMS -> GRAFTING_ARMS;
            case ARMOURY -> ARMOURY;
            case KILN -> QUICKENING_KILN;
        };
    }

    private static StationBlock station(String name, Station station)
    {
        var properties = properties();
        if (station == Station.KILN)
            properties.lightLevel(state -> state.getValue(StationBlock.LIT) && ((StationBlock) state.getBlock()).isFoot(state) ? KILN_LIGHT : 0);
        return (StationBlock) VoidHeartBlocks.registerBlock(name, given -> new StationBlock(station, given), properties, true);
    }

    public static BlockBehaviour.Properties properties()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.5F, 12F)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.NETHERITE_BLOCK);
    }
}
