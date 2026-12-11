package net.voxelindustry.voidheart.common.content.atelier;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Kernacian Atelier's working parts, the Atelier Door, the tube gates and the astrolabe lock, which only come from the atelier, so have no
 * items and can't be broken; and its props.
 */
public final class AtelierContent
{
    public static Block ATELIER_DOOR;
    public static Block ATELIER_TUBE_GATE;
    public static Block ATELIER_LOCK;
    public static Block ATELIER_ORRERY;
    /** The pale flower Kernacien grew in the garden beside his study, which grows on soil anywhere. */
    public static Block ASPHODEL;

    public static BlockEntityType<TubeLatticeTile> TUBE_LATTICE_TILE;
    public static BlockEntityType<AtelierLockTile> ATELIER_LOCK_TILE;
    public static BlockEntityType<AtelierDrawnPropTile> ATELIER_DRAWN_PROP_TILE;
    public static BlockEntityType<AtelierOrreryTile> ATELIER_ORRERY_TILE;
    /** The lock's own hold on its chunk while it retries, apart from any force-load an operator keeps there. */
    public static final TicketType LOCK_TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, Identifier.fromNamespaceAndPath(MODID, "atelier_lock"),
            new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_PERSIST | TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    private static final Map<AtelierProp, Block> PROPS = new EnumMap<>(AtelierProp.class);

    private AtelierContent()
    {
    }

    public static void register()
    {
        ATELIER_DOOR = block("atelier_door", properties -> new TubeLatticeBlock(properties, TubeLattice.DOOR), lattice());
        ATELIER_TUBE_GATE = block("atelier_tube_gate", properties -> new TubeLatticeBlock(properties, TubeLattice.GATE), lattice());
        ATELIER_LOCK = block("atelier_lock", AtelierLockBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .sound(SoundType.COPPER)
                .pushReaction(PushReaction.IMMOVEABLE));

        ATELIER_ORRERY = block("atelier_orrery", AtelierOrreryBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .sound(SoundType.COPPER)
                .pushReaction(PushReaction.IMMOVEABLE));
        ASPHODEL = VoidHeartBlocks.registerBlock("asphodel", AsphodelBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .noCollision()
                .instabreak()
                .sound(SoundType.GRASS)
                .offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.POPPED), (block, properties) -> new LoreBlockItem(block, properties, MODID + ".asphodel.lore"), true);
        registerProps();

        VoidHeartTiles.registerTile(TUBE_LATTICE_TILE = FabricBlockEntityTypeBuilder.create(TubeLatticeTile::new, ATELIER_DOOR, ATELIER_TUBE_GATE).build(), "tube_lattice");
        VoidHeartTiles.registerTile(ATELIER_LOCK_TILE = FabricBlockEntityTypeBuilder.create(AtelierLockTile::new, ATELIER_LOCK).build(), "atelier_lock");
        VoidHeartTiles.registerTile(ATELIER_DRAWN_PROP_TILE, "atelier_drawn_prop");
        VoidHeartTiles.registerTile(ATELIER_ORRERY_TILE = FabricBlockEntityTypeBuilder.create(AtelierOrreryTile::new, ATELIER_ORRERY).build(), "atelier_orrery");
    }

    public static Block prop(AtelierProp prop)
    {
        return PROPS.get(prop);
    }

    /**
     * A prop in one block can be broken and carried off like the Underway's. One spanning several blocks, or one the atelier works by, is part of
     * the atelier: unbreakable, and with no item.
     */
    private static void registerProps()
    {
        var drawn = new ArrayList<Block>();
        for (var prop : AtelierProp.values())
        {
            var sound = switch (prop.sound())
            {
                case METAL -> SoundType.METAL;
                case WOOD -> SoundType.WOOD;
                case CLOTH -> SoundType.WOOL;
                case STONE -> SoundType.STONE;
                case GLASS -> SoundType.GLASS;
            };
            var properties = BlockBehaviour.Properties.of()
                    .mapColor(prop.sound() == AtelierProp.Sound.WOOD ? MapColor.COLOR_BROWN : MapColor.COLOR_YELLOW)
                    .sound(sound)
                    .noOcclusion()
                    .lightLevel(state -> state.hasProperty(AtelierPropBlock.LIT) && !state.getValue(AtelierPropBlock.LIT) ? 0 : prop.light())
                    .isValidSpawn((state, world, pos, type) -> false);
            Block block;
            if (prop.isSingle() && !prop.isFixed())
            {
                if (!VoidHeartBlocks.handHarvested(sound))
                    properties.requiresCorrectToolForDrops();
                block = VoidHeartBlocks.registerBlock(prop.id(), blockProperties -> AtelierPropBlock.create(blockProperties, prop),
                        properties.strength(1.5F, 6.0F).pushReaction(PushReaction.POPPED), true);
            }
            else
                block = block(prop.id(), blockProperties -> AtelierPropBlock.create(blockProperties, prop),
                        properties.strength(-1.0F, 3600000.0F).noLootTable().pushReaction(PushReaction.IMMOVEABLE));
            PROPS.put(prop, block);
            if (prop.drawn() != AtelierProp.Drawn.NONE)
                drawn.add(block);
        }
        ATELIER_DRAWN_PROP_TILE = FabricBlockEntityTypeBuilder.create(AtelierDrawnPropTile::new, drawn.toArray(Block[]::new)).build();
    }

    /** Steel that bars the way though light and sight pass between its tubes, which its master draws. */
    private static BlockBehaviour.Properties lattice()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .noOcclusion()
                .sound(SoundType.NETHERITE_BLOCK)
                .pushReaction(PushReaction.IMMOVEABLE)
                .isValidSpawn((state, world, pos, type) -> false)
                .isViewBlocking((state, world, pos, box) -> false)
                .isSuffocating((state, world, pos) -> false);
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.BLOCK, id, factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, id))));
    }
}
