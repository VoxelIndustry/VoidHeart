package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Runes: the Graving Table, the slates and ink it works with, and the Rune Staff, registered once at startup.
 */
public final class RuneContent
{
    public static Block GRAVING_TABLE;

    public static BlockEntityType<GravingTableTile> GRAVING_TABLE_TILE;

    public static ExtendedMenuType<GravingMenu, BlockPos> GRAVING_MENU;

    public static Item LESSER_SLATE;
    public static Item GREATER_SLATE;
    public static Item SUPREME_SLATE;
    public static Item GRAVING_INK;
    public static Item RUNE_STAFF;

    private RuneContent()
    {
    }

    public static void register()
    {
        GRAVING_TABLE = VoidHeartBlocks.registerBlock("graving_table", GravingTableBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6F)
                .sound(SoundType.STONE), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".graving_table.lore"));
        VoidHeartTiles.registerTile(GRAVING_TABLE_TILE = FabricBlockEntityTypeBuilder.create(GravingTableTile::new, GRAVING_TABLE).build(), "graving_table");

        LESSER_SLATE = VoidHeartItems.registerItem("lesser_slate", properties -> new RuneSlateItem(properties, SlateSize.LESSER));
        GREATER_SLATE = VoidHeartItems.registerItem("greater_slate", properties -> new RuneSlateItem(properties.rarity(Rarity.UNCOMMON), SlateSize.GREATER));
        SUPREME_SLATE = VoidHeartItems.registerItem("supreme_slate", properties -> new RuneSlateItem(properties.rarity(Rarity.RARE), SlateSize.SUPREME));
        GRAVING_INK = VoidHeartItems.registerItem("graving_ink", properties -> new LoreItem(properties, MODID + ".graving_ink.lore"));
        RUNE_STAFF = VoidHeartItems.registerItem("rune_staff", RuneStaffItem::new);

        GRAVING_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "graving_table"),
                new ExtendedMenuType<>(GravingMenu::new, BlockPos.STREAM_CODEC));
    }

    public static Item slate(SlateSize size)
    {
        return switch (size)
        {
            case LESSER -> LESSER_SLATE;
            case GREATER -> GREATER_SLATE;
            case SUPREME -> SUPREME_SLATE;
        };
    }
}
