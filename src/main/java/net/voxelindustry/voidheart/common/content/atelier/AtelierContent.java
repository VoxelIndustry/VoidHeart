package net.voxelindustry.voidheart.common.content.atelier;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Kernacian Atelier's working parts: the Atelier Door, the tube gates and the astrolabe lock. They only come from the atelier, so they have
 * no items, and none of them can be broken.
 */
public final class AtelierContent
{
    public static Block ATELIER_DOOR;
    public static Block ATELIER_TUBE_GATE;
    public static Block ATELIER_LOCK;

    public static BlockEntityType<TubeLatticeTile> TUBE_LATTICE_TILE;
    public static BlockEntityType<AtelierLockTile> ATELIER_LOCK_TILE;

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

        VoidHeartTiles.registerTile(TUBE_LATTICE_TILE = FabricBlockEntityTypeBuilder.create(TubeLatticeTile::new, ATELIER_DOOR, ATELIER_TUBE_GATE).build(), "tube_lattice");
        VoidHeartTiles.registerTile(ATELIER_LOCK_TILE = FabricBlockEntityTypeBuilder.create(AtelierLockTile::new, ATELIER_LOCK).build(), "atelier_lock");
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
