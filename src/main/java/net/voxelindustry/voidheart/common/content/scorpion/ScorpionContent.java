package net.voxelindustry.voidheart.common.content.scorpion;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The Kernacian Scorpion, registered once at startup. */
public final class ScorpionContent
{
    public static EntityType<KernacianScorpion> SCORPION;

    public static Block                             DOCK;
    public static BlockEntityType<ScorpionDockTile> DOCK_TILE;
    public static FoldedScorpionItem                FOLDED_SCORPION;
    /** Its empty shell, which the altar raises one from. */
    public static Item                              SCORPION_CHASSIS;
    public static DataComponentType<FoldedScorpion> FOLDED;

    private ScorpionContent()
    {
    }

    /** Its dock and the item it folds into. */
    public static void register()
    {
        FOLDED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "folded_scorpion"),
                DataComponentType.<FoldedScorpion>builder().persistent(FoldedScorpion.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(FoldedScorpion.CODEC)).build());

        DOCK = VoidHeartBlocks.registerBlock("scorpion_dock", ScorpionDockBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.5F, 1200F)
                .noOcclusion()
                .lightLevel(state -> state.getValue(ScorpionDockBlock.LIT) ? 5 : 0)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.NETHERITE_BLOCK), true);
        VoidHeartTiles.registerTile(DOCK_TILE = FabricBlockEntityTypeBuilder.create(ScorpionDockTile::new, DOCK).build(), "scorpion_dock");

        SCORPION_CHASSIS = VoidHeartItems.registerItem("scorpion_chassis", Item::new);
        FOLDED_SCORPION = VoidHeartItems.registerItem("folded_scorpion", FoldedScorpionItem::new);
        VoidHeartItems.addCreativeVariant(FOLDED_SCORPION, () -> FoldedScorpionItem.holding(null, null, ScorpionBalance.CAPACITY));
    }

    public static void registerEntities()
    {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "kernacian_scorpion"));
        SCORPION = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<KernacianScorpion>of(KernacianScorpion::new, MobCategory.MISC)
                .sized(ScorpionBalance.WIDTH, ScorpionBalance.HEIGHT)
                .clientTrackingRange(12)
                .updateInterval(1)
                .fireImmune()
                .noLootTable()
                .build(key));
        FabricDefaultAttributeRegistry.register(SCORPION, KernacianScorpion.createAttributes());
        ScorpionPayloads.register();
        // It takes for its riders whatever somebody or something strikes them with
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity.getVehicle() instanceof KernacianScorpion scorpion)
                || !scorpion.shield(source, amount));
    }
}
