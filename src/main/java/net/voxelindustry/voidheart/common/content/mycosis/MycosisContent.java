package net.voxelindustry.voidheart.common.content.mycosis;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Mycosis Hell's hazards, which burn without fire blocks so the village's houses stand: puffballs that burst into spore clouds, and carpets of ember
 * mycelium that catch and creep.
 */
public final class MycosisContent
{
    public static final ResourceKey<DamageType> SPORE_FLASH = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "spore_flash"));

    public static Block SPORE_PUFFBALL;
    public static Block EMBER_MYCELIUM;

    public static BlockEntityType<SporePuffballTile> SPORE_PUFFBALL_TILE;

    private MycosisContent()
    {
    }

    public static void register()
    {
        MycosisSounds.register();

        SPORE_PUFFBALL = VoidHeartBlocks.registerBlock("spore_puffball", SporePuffballBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_WHITE)
                .sound(SoundType.FUNGUS)
                .instabreak()
                .noCollision()
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.POPPED), true);
        EMBER_MYCELIUM = VoidHeartBlocks.registerBlock("ember_mycelium", EmberMyceliumBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.NETHER)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.NYLIUM)
                .strength(0.6F)
                .lightLevel(EmberMyceliumBlock::light)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);

        VoidHeartTiles.registerTile(SPORE_PUFFBALL_TILE = FabricBlockEntityTypeBuilder.create(SporePuffballTile::new, SPORE_PUFFBALL).build(), "spore_puffball");
    }
}
