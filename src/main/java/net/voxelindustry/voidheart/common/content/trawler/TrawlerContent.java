package net.voxelindustry.voidheart.common.content.trawler;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Startup registrar for the World Trawler: its cage, crown, anchor and screen, and what its harvests give.
 */
public final class TrawlerContent
{
    public static Block                                       TRAWL_COLLAR;
    public static Block                                       TRAWL_RIB;
    public static Block                                       TRAWLER_CROWN;
    public static BlockEntityType<TrawlerCrownTile>           TRAWLER_CROWN_TILE;
    public static ExtendedMenuType<TrawlerMenu, BlockPos>     TRAWLER_MENU;
    public static Item                                        TRAWL_ANCHOR;
    public static DataComponentType<AnchorCharge>             ANCHOR_CHARGE;
    public static EntityType<TrawlAnchorEntity>               SET_ANCHOR;
    public static Item                                        WORLD_THREAD;
    public static Item                                        WORLD_KERNEL;

    private TrawlerContent()
    {
    }

    private static BlockBehaviour.Properties stone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.5F, 6.0F)
                .noOcclusion()
                .sound(SoundType.STONE);
    }

    public static void register()
    {
        ANCHOR_CHARGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "anchor_charge"),
                DataComponentType.<AnchorCharge>builder()
                        .persistent(AnchorCharge.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(AnchorCharge.CODEC))
                        .build());

        TRAWL_COLLAR = VoidHeartBlocks.registerBlock("trawl_collar", properties -> new TrawlPartBlock(properties, TrawlerLayout.Kind.COLLAR), stone(), true);
        TRAWL_RIB = VoidHeartBlocks.registerBlock("trawl_rib", properties -> new TrawlPartBlock(properties, TrawlerLayout.Kind.RIB), stone(), true);
        TRAWLER_CROWN = VoidHeartBlocks.registerBlock("trawler_crown", TrawlerCrownBlock::new, stone()
                .lightLevel(state -> state.getValue(TrawlerCrownBlock.FORMED) ? 4 : 0), true);

        VoidHeartTiles.registerTile(TRAWLER_CROWN_TILE = FabricBlockEntityTypeBuilder.create(TrawlerCrownTile::new, TRAWLER_CROWN).build(), "trawler_crown");

        TRAWLER_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "trawler"),
                new ExtendedMenuType<>(TrawlerMenu::new, BlockPos.STREAM_CODEC));

        TRAWL_ANCHOR = VoidHeartItems.registerItem("trawl_anchor", properties -> new TrawlAnchorItem(properties.stacksTo(1).rarity(Rarity.RARE)));
        WORLD_THREAD = VoidHeartItems.registerItem("world_thread", properties -> new WorldThreadItem(properties.rarity(Rarity.UNCOMMON)));
        WORLD_KERNEL = VoidHeartItems.registerItem("world_kernel", properties -> new LoreItem(properties.rarity(Rarity.EPIC), "voidheart.world_kernel.lore"));
        TrawlPayloads.register();
        net.voxelindustry.voidheart.common.content.trawler.visitation.Visitations.register();

        var setAnchor = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "set_trawl_anchor"));
        SET_ANCHOR = Registry.register(BuiltInRegistries.ENTITY_TYPE, setAnchor, EntityType.Builder.of(TrawlAnchorEntity::new, MobCategory.MISC)
                .sized(TrawlAnchorEntity.WIDTH, TrawlAnchorEntity.HEIGHT)
                .clientTrackingRange(10)
                .updateInterval(2)
                .fireImmune()
                .noLootTable()
                .build(setAnchor));
        FabricDefaultAttributeRegistry.register(SET_ANCHOR, TrawlAnchorEntity.createAttributes());
    }
}
