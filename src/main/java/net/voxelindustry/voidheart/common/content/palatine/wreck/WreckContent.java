package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.voxelindustry.voidheart.common.content.palatine.ModuleBlock;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the Kernacian machines stopped in the palatine halls are made of and left there: the riveted plate, girders, grilles and dead lenses the giant one is
 * built of.
 */
public final class WreckContent
{
    public static Block PLATE;
    public static Block PLATE_TORN;
    public static Block PLATE_STAIRS;
    public static Block GIRDER;
    public static Block GRILLE;
    public static Block LENS;
    /** The felled machines and the pylons they set, each drawn whole by one block and given a body by the rest, and the strongbox in the greatest one. */
    public static Block WRECK;
    public static Block WRECK_BODY;
    public static Block PYLON;
    public static Block CASKET;
    public static BlockEntityType<WreckTile> WRECK_TILE;
    public static BlockEntityType<DisruptionPylonTile> PYLON_TILE;
    /** What a pylon's core is once it is out, and the small wards made round one. */
    public static Item DISRUPTION_CORE;
    public static Item DISRUPTION_SPIKE;
    public static EntityType<DisruptionSpike> SPIKE_ENTITY;

    private static final int PYLON_LIGHT = 7;

    private WreckContent()
    {
    }

    public static void register()
    {
        PLATE = VoidHeartBlocks.registerBlock("kernacian_plate", ModuleBlock.Plated::new, iron(MapColor.COLOR_GRAY), true);
        PLATE_TORN = VoidHeartBlocks.registerBlock("kernacian_plate_torn", Block::new, iron(MapColor.COLOR_BLACK), true);
        PLATE_STAIRS = VoidHeartBlocks.registerBlock("kernacian_plate_stairs", properties -> new CustomStairsBlock(PLATE.defaultBlockState(), properties),
                iron(MapColor.COLOR_GRAY), true);
        GIRDER = VoidHeartBlocks.registerBlock("kernacian_girder", RotatedPillarBlock::new, iron(MapColor.COLOR_BLACK), true);
        GRILLE = VoidHeartBlocks.registerBlock("kernacian_grille", Block::new, iron(MapColor.COLOR_BROWN), true);
        LENS = VoidHeartBlocks.registerBlock("kernacian_lens", Block::new, iron(MapColor.COLOR_PURPLE).sound(SoundType.GLASS), true);

        WRECK = VoidHeartBlocks.registerBlock("kernacian_wreck", WreckBlock::new, fixed(), false);
        WRECK_BODY = VoidHeartBlocks.registerBlock("kernacian_wreck_body", WreckBodyBlock::new, fixed()
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> false).isRedstoneConductor((state, level, pos) -> false), false);
        PYLON = VoidHeartBlocks.registerBlock("disruption_pylon", DisruptionPylonBlock::new, fixed()
                .lightLevel(state -> state.getValue(DisruptionPylonBlock.RUNNING) ? PYLON_LIGHT : 0), false);
        CASKET = VoidHeartBlocks.registerBlock("kernacian_casket", KernacianCasketBlock::new, fixed(), false);
        VoidHeartTiles.registerTile(WRECK_TILE = FabricBlockEntityTypeBuilder.create(WreckTile::new, WRECK).build(), "kernacian_wreck");
        VoidHeartTiles.registerTile(PYLON_TILE = FabricBlockEntityTypeBuilder.create(DisruptionPylonTile::new, PYLON).build(), "disruption_pylon");
        DisruptionFields.register();
        WreckSync.register();
        WreckMending.register();
    }

    public static void registerItems()
    {
        DISRUPTION_CORE = VoidHeartItems.registerItem("disruption_core", properties -> new LoreItem(properties.rarity(Rarity.RARE), "voidheart.disruption_core.lore"));
        DISRUPTION_SPIKE = VoidHeartItems.registerItem("disruption_spike", properties -> new DisruptionSpikeItem(properties.stacksTo(16).rarity(Rarity.UNCOMMON)));
        var spike = Identifier.fromNamespaceAndPath(MODID, "disruption_spike");
        SPIKE_ENTITY = Registry.register(BuiltInRegistries.ENTITY_TYPE, spike, EntityType.Builder.<DisruptionSpike>of(DisruptionSpike::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(6)
                .updateInterval(10)
                .noSave()
                .build(ResourceKey.create(Registries.ENTITY_TYPE, spike)));
        DispenserBlock.registerProjectileBehavior(DISRUPTION_SPIKE);
    }

    /** What the machines left standing, which nothing breaks: only the halls take it back. */
    private static BlockBehaviour.Properties fixed()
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

    static BlockBehaviour.Properties iron(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .requiresCorrectToolForDrops()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(5.0F, 12.0F);
    }
}
