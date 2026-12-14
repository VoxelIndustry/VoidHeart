package net.voxelindustry.voidheart.common.content.creation;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Startup registrar for the strands of creation a World Trawler's harvest may give, the threads spun from them, what both become once spent, and the
 * Stasis Field that keeps them.
 */
public final class CreationContent
{
    /** The game tick a strand or thread goes inert. */
    public static DataComponentType<Long>             DECAYS_AT;
    public static Item                                STRAND_OF_CREATION;
    public static Item                                INERT_STRAND;
    public static Item                                CREATION_THREAD;
    public static Item                                INERT_THREAD;
    public static Block                               STASIS_FIELD;
    public static BlockEntityType<StasisFieldTile>    STASIS_FIELD_TILE;

    /** How often the hoards are looked over for spent strands, in ticks. */
    private static final int HOARD_SWEEP_TICKS = 200;

    private CreationContent()
    {
    }

    public static void register()
    {
        DECAYS_AT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "decays_at"),
                DataComponentType.<Long>builder()
                        .persistent(Codec.LONG)
                        .networkSynchronized(ByteBufCodecs.VAR_LONG)
                        .build());

        INERT_STRAND = VoidHeartItems.registerItem("inert_strand", properties -> new LoreItem(properties, MODID + ".inert_strand.lore"));
        INERT_THREAD = VoidHeartItems.registerItem("inert_thread", properties -> new LoreItem(properties, MODID + ".inert_thread.lore"));
        STRAND_OF_CREATION = VoidHeartItems.registerItem("strand_of_creation", properties -> new CreationStrandItem(
                properties.rarity(Rarity.EPIC).stacksTo(16), "strand_of_creation", CreationDecay.STRAND_TICKS, () -> INERT_STRAND, true));
        CREATION_THREAD = VoidHeartItems.registerItem("creation_thread", properties -> new CreationStrandItem(
                properties.rarity(Rarity.EPIC).stacksTo(16), "creation_thread", CreationDecay.THREAD_TICKS, () -> INERT_THREAD, false));

        STASIS_FIELD = VoidHeartBlocks.registerBlock("stasis_field", StasisFieldBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(3F, 6F)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> state.getValue(CovenantLook.LIT) ? 5 : 0)
                .sound(SoundType.STONE), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".stasis_field.lore"));
        VoidHeartTiles.registerTile(STASIS_FIELD_TILE = FabricBlockEntityTypeBuilder.create(StasisFieldTile::new, STASIS_FIELD).build(), "stasis_field");

        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % HOARD_SWEEP_TICKS == 0)
                sweepHoards(level);
        });
    }

    /**
     * Strands and threads a hoard keeps come undone there as anywhere: what is spent turns inert in place, its room already taken, and what came in
     * never stamped, such as a thread the works crafted straight into the hoard, is stamped as first seen.
     */
    private static void sweepHoards(ServerLevel level)
    {
        long now = level.getGameTime();
        PocketHoard.get(level.getServer()).forEachHoard(hoard ->
        {
            var settling = new ArrayList<ItemVariant>();
            for (var variant : hoard.kept().keySet())
            {
                if (!(variant.getItem() instanceof CreationStrandItem))
                    continue;
                var decaysAt = variant.toStack().get(DECAYS_AT);
                if (decaysAt == null || CreationDecay.spent(decaysAt, now))
                    settling.add(variant);
            }
            for (var variant : settling)
            {
                long count = hoard.extractKept(variant, Long.MAX_VALUE);
                if (count > 0)
                    hoard.restore(ItemVariant.of(CreationStrandItem.settle(variant.toStack(), now)), count);
            }
        });
    }
}
