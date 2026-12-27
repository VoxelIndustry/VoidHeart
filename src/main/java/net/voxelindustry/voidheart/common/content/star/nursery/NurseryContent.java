package net.voxelindustry.voidheart.common.content.star.nursery;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Startup registrar for Astra Husbandry's nursery: its blocks, the tiles of its lance and sluices, and the seed a star is raised from.
 */
public final class NurseryContent
{
    /** Light the mouth gives over an empty void, over a seed and over a star. */
    private static final int[] MOUTH_LIGHT = { 0, 4, 13 };

    public static Block NURSERY_KERB;
    public static Block NURSERY_SLUICE;
    public static Block NURSERY_RIB;
    public static Block KINDLING_LANCE;
    /** The way into the star's void, laid in the rim while the nursery stands and never held as an item. */
    public static Block NURSERY_MOUTH;
    public static Item  STAR_SEED;

    public static BlockEntityType<KindlingLanceTile> KINDLING_LANCE_TILE;
    public static BlockEntityType<NurserySluiceTile> NURSERY_SLUICE_TILE;

    private NurseryContent()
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
        StarPayloads.register();
        NURSERY_KERB = VoidHeartBlocks.registerBlock("nursery_kerb", NurseryPartBlock.Kerb::new, stone(), true);
        NURSERY_SLUICE = VoidHeartBlocks.registerBlock("nursery_sluice", NurseryPartBlock.Sluice::new, stone()
                .lightLevel(state -> state.getValue(NurseryPartBlock.Sluice.SPOT) == 0 ? 0 : 4), true);
        NURSERY_RIB = VoidHeartBlocks.registerBlock("nursery_rib", NurseryPartBlock.Rib::new, stone(), true);
        KINDLING_LANCE = VoidHeartBlocks.registerBlock("kindling_lance", KindlingLanceBlock::new, stone().lightLevel(state -> 4), true);
        NURSERY_MOUTH = VoidHeartBlocks.registerBlock("nursery_mouth", NurseryMouthBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .noOcclusion()
                .randomTicks()
                .lightLevel(state -> MOUTH_LIGHT[state.getValue(NurseryMouthBlock.GLOW)])
                .sound(SoundType.GLASS), false);
        STAR_SEED = VoidHeartItems.registerItem("star_seed", properties -> new LoreItem(properties.stacksTo(1).fireResistant(), MODID + ".star_seed.lore"));

        VoidHeartTiles.registerTile(KINDLING_LANCE_TILE = FabricBlockEntityTypeBuilder.create(KindlingLanceTile::new, KINDLING_LANCE).build(), "kindling_lance");
        VoidHeartTiles.registerTile(NURSERY_SLUICE_TILE = FabricBlockEntityTypeBuilder.create(NurserySluiceTile::new, NURSERY_SLUICE).build(), "nursery_sluice");
    }

    /** The block of a kind. */
    public static Block block(NurseryLayout.Kind kind)
    {
        return switch (kind)
        {
            case KERB -> NURSERY_KERB;
            case SLUICE -> NURSERY_SLUICE;
            case RIB -> NURSERY_RIB;
        };
    }

    /** The metal a sin is fed as. */
    public static Item metal(Sin sin)
    {
        return switch (sin)
        {
            case PRIDE -> VoidHeartItems.ARROGANT_IRON_INGOT;
            case WRATH -> VoidHeartItems.SEETHING_STEEL_INGOT;
            case GLUTTONY -> VoidHeartItems.RAVENOUS_GOLD_INGOT;
            case SLOTH -> VoidHeartItems.LISTLESS_LEAD_INGOT;
            case GREED -> VoidHeartItems.COVETOUS_COPPER_INGOT;
        };
    }

    /** The sin a stack would feed a star, or null. */
    public static @Nullable Sin sinOf(ItemStack stack)
    {
        for (var sin : Sin.values())
        {
            if (stack.is(metal(sin)))
                return sin;
        }
        return null;
    }
}
