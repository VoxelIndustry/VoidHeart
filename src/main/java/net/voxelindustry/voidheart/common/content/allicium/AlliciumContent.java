package net.voxelindustry.voidheart.common.content.allicium;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Allicium, the crystal that draws the void in: found only as bundles in the Daedalus's districts and the Shores' tombs, coming away only as shards, and grown by nothing.
 * It is no {@link net.voxelindustry.voidheart.common.content.crystal.CrystalKind}, so no cradle, habit or binding recipe ever reaches it.
 */
public final class AlliciumContent
{
    public static Item  ALLICIUM_SHARD;
    public static Block SMALL_ALLICIUM_BUNDLE;
    public static Block MEDIUM_ALLICIUM_BUNDLE;
    public static Block LARGE_ALLICIUM_BUNDLE;

    public static BlockEntityType<AlliciumBundleTile> ALLICIUM_BUNDLE_TILE;

    /** The research that teaches lighting a reactor's fusion with allicium. */
    public static final net.minecraft.resources.Identifier RESEARCH = net.minecraft.resources.Identifier.fromNamespaceAndPath(MODID, "allicium_fusion");

    private AlliciumContent()
    {
    }

    public static void register()
    {
        ALLICIUM_SHARD = VoidHeartItems.registerItem("allicium_shard", properties -> new LoreItem(properties, MODID + ".allicium_shard.lore"));
        SMALL_ALLICIUM_BUNDLE = bundle(BundleSize.SMALL, SoundType.SMALL_AMETHYST_BUD, 6, 8);
        MEDIUM_ALLICIUM_BUNDLE = bundle(BundleSize.MEDIUM, SoundType.MEDIUM_AMETHYST_BUD, 10, 12);
        LARGE_ALLICIUM_BUNDLE = bundle(BundleSize.LARGE, SoundType.AMETHYST_CLUSTER, 15, 12);

        VoidHeartTiles.registerTile(ALLICIUM_BUNDLE_TILE = FabricBlockEntityTypeBuilder.create(AlliciumBundleTile::new, SMALL_ALLICIUM_BUNDLE,
                MEDIUM_ALLICIUM_BUNDLE, LARGE_ALLICIUM_BUNDLE).build(), "allicium_bundle");
    }

    /** Gives no light and needs no tool, as amethyst does, though a pickaxe takes it fastest. */
    private static Block bundle(BundleSize size, SoundType sound, float height, float width)
    {
        return VoidHeartBlocks.registerBlock(size.name().toLowerCase(java.util.Locale.ROOT) + "_allicium_bundle",
                properties -> new AlliciumBundleBlock(size, height, width, properties), BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE)
                        .forceSolidOn()
                        .noOcclusion()
                        .strength(1.5F)
                        .pushReaction(PushReaction.POPPED)
                        .sound(sound), true);
    }

    public static List<Block> bundles()
    {
        return List.of(SMALL_ALLICIUM_BUNDLE, MEDIUM_ALLICIUM_BUNDLE, LARGE_ALLICIUM_BUNDLE);
    }

    public static Block bundle(BundleSize size)
    {
        return switch (size)
        {
            case SMALL -> SMALL_ALLICIUM_BUNDLE;
            case MEDIUM -> MEDIUM_ALLICIUM_BUNDLE;
            case LARGE -> LARGE_ALLICIUM_BUNDLE;
        };
    }
}
