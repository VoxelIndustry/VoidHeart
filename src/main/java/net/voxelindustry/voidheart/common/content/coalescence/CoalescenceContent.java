package net.voxelindustry.voidheart.common.content.coalescence;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.EnumMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Startup registrar for coalescence: the Boundless Vessel, the Coalescing Plinth that keeps one standing under a pearl, and the six essences a ringed Collapsing Rubrum Pearl presses into matter onto one. Each coalesced
 * essence is the vessel's own item for that fill, so it places as the full vessel and the vessel breaks back into it.
 */
public final class CoalescenceContent
{
    /** The research that teaches the vessel, and through it the press. */
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "coalescence");

    public static Block BOUNDLESS_VESSEL;
    public static Block COALESCING_PLINTH;
    public static BlockEntityType<CoalescingPlinthTile> COALESCING_PLINTH_TILE;
    public static final Map<VesselFill, Item> COALESCED = new EnumMap<>(VesselFill.class);

    private CoalescenceContent()
    {
    }

    public static void register()
    {
        BOUNDLESS_VESSEL = VoidHeartBlocks.registerBlock("boundless_vessel", BoundlessVesselBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3F).requiresCorrectToolForDrops().sound(SoundType.LANTERN).noOcclusion()
                        .lightLevel(state -> state.getValue(BoundlessVesselBlock.FILL) == VesselFill.EMPTY ? 4 : 9),
                (block, properties) -> new BlockItem(block, properties.rarity(Rarity.RARE)));
        COALESCING_PLINTH = VoidHeartBlocks.registerBlock("coalescing_plinth", CoalescingPlinthBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3F, 6F).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_BRICKS), true);
        VoidHeartTiles.registerTile(COALESCING_PLINTH_TILE = FabricBlockEntityTypeBuilder.create(CoalescingPlinthTile::new, COALESCING_PLINTH).build(),
                "coalescing_plinth");
        for (var fill : VesselFill.values())
        {
            if (fill == VesselFill.EMPTY)
                continue;
            COALESCED.put(fill, VoidHeartItems.registerItem("coalesced_" + fill.getSerializedName(),
                    properties -> new CoalescedEssenceItem(BOUNDLESS_VESSEL, fill, properties.rarity(Rarity.EPIC))));
        }
    }

    public static Item coalesced(VesselFill fill)
    {
        return COALESCED.get(fill);
    }
}
