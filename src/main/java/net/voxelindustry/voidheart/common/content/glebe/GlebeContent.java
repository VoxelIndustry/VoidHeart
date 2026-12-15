package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Startup registrar for the Glebe: its cells, the weeds strains are cut from, the sickle, scions and the Trellis, and the clock glebes grow on. */
public final class GlebeContent
{
    /** Ground a glebe grows on without a Trellis: natural soil and stone, never built materials. */
    public static final TagKey<Block> GLEBE_GROUND = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "glebe_ground"));

    public static DataComponentType<Genome> GENOME;
    public static Block                     GLEBE_CARPET;
    public static Block                     VOID_WEED;
    public static Block                     TRELLIS;
    public static Item                      SCION;
    public static Item                      SICKLE;

    private GlebeContent()
    {
    }

    public static void register()
    {
        GENOME = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "genome"),
                DataComponentType.<Genome>builder()
                        .persistent(GlebeCodecs.GENOME)
                        .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(GlebeCodecs.GENOME))
                        .build());

        GLEBE_CARPET = registerBare("glebe_carpet", GlebeCellBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.MOSS_CARPET));
        VOID_WEED = registerBare("void_weed", VoidWeedBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .replaceable()
                .noLootTable()
                .offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.GRASS));
        TRELLIS = VoidHeartBlocks.registerBlock("trellis", TrellisBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(0.5F)
                .noOcclusion()
                .ignitedByLava()
                .sound(SoundType.BAMBOO_WOOD), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".trellis.lore"));

        SCION = VoidHeartItems.registerItem("scion", properties -> new ScionItem(properties.component(GENOME, WildStock.PLAIN)));
        SICKLE = VoidHeartItems.registerItem("sickle", properties -> new SickleItem(properties.durability(250), MODID + ".sickle.lore"));

        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (GlebeState.growsIn(level))
                GlebeState.get(level).tick(level);
            WeedSprouting.tick(level);
        });
    }

    /** A block set only by the world, with no item. */
    private static Block registerBare(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties)
    {
        var identifier = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.BLOCK, identifier, factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, identifier))));
    }

    public static BlockState cellState(Genome genome, Glebe.Stage stage)
    {
        return GLEBE_CARPET.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage.ordinal());
    }

    public static boolean isCell(BlockState state)
    {
        return state.is(GLEBE_CARPET);
    }
}
