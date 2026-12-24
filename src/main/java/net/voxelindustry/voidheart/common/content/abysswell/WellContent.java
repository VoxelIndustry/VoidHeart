package net.voxelindustry.voidheart.common.content.abysswell;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Startup registrar for the Abyss Well: its blocks, the tiles of its heart and throat, and the gate back out of the halls it opens onto.
 */
public final class WellContent
{
    public static Block                           ABYSSAL_PANE;
    public static Block                           WELL_STAY;
    public static Block                           WELL_CASING;
    public static Block                           WELL_THROAT;
    public static Block                           WELL_HEART;
    public static BlockEntityType<WellHeartTile>  WELL_HEART_TILE;
    public static BlockEntityType<WellThroatTile> WELL_THROAT_TILE;
    public static EntityType<PalatineGate>        PALATINE_GATE;

    private WellContent()
    {
    }

    private static BlockBehaviour.Properties stone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(4F, 12.0F)
                .noOcclusion()
                .sound(SoundType.DEEPSLATE_TILES);
    }

    public static void register()
    {
        ABYSSAL_PANE = VoidHeartBlocks.registerBlock("abyssal_pane", WellPartBlock.Pane::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.HAT)
                .strength(1.5F, 12.0F)
                .noOcclusion()
                .lightLevel(state -> state.getValue(WellPartBlock.Pane.OPEN) ? 7 : 0)
                .sound(SoundType.GLASS), true);
        WELL_STAY = VoidHeartBlocks.registerBlock("well_stay", WellPartBlock.Stay::new, stone(), true);
        WELL_CASING = VoidHeartBlocks.registerBlock("well_casing", WellPartBlock.Casing::new, stone(), true);
        WELL_THROAT = VoidHeartBlocks.registerBlock("well_throat", WellPartBlock.Throat::new, stone()
                .lightLevel(state -> state.getValue(WellPartBlock.Throat.SPOT) == 0 ? 0 : 4), true);
        WELL_HEART = VoidHeartBlocks.registerBlock("well_heart", WellHeartBlock::new, stone(), true);

        VoidHeartTiles.registerTile(WELL_HEART_TILE = FabricBlockEntityTypeBuilder.create(WellHeartTile::new, WELL_HEART).build(), "well_heart");
        VoidHeartTiles.registerTile(WELL_THROAT_TILE = FabricBlockEntityTypeBuilder.create(WellThroatTile::new, WELL_THROAT).build(), "well_throat");

        var gate = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "palatine_gate"));
        PALATINE_GATE = Registry.register(BuiltInRegistries.ENTITY_TYPE, gate, EntityType.Builder.of(PalatineGate::new, MobCategory.MISC)
                .sized(0.1F, 0.1F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .fireImmune()
                .noSummon()
                .noLootTable()
                .build(gate));
    }

    /** The block of a kind. */
    public static Block block(WellLayout.Kind kind)
    {
        return switch (kind)
        {
            case PANE -> ABYSSAL_PANE;
            case STAY -> WELL_STAY;
            case CASING -> WELL_CASING;
            case THROAT -> WELL_THROAT;
        };
    }
}
