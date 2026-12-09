package net.voxelindustry.voidheart.common.content.voidtemple;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * The Void Temple's hazards, where the void breaks the rules the other themes keep: veins that breathe and lift, monoliths that watch, and masonry that
 * comes and goes.
 */
public final class VoidTempleContent
{
    public static Block BREATHING_VEIN;
    public static Block WATCHING_MONOLITH;
    public static Block PHASING_VOIDSTONE;

    public static BlockEntityType<BreathingVeinTile> BREATHING_VEIN_TILE;
    public static BlockEntityType<WatchingMonolithTile> WATCHING_MONOLITH_TILE;
    public static BlockEntityType<PhasingVoidstoneTile> PHASING_VOIDSTONE_TILE;

    private VoidTempleContent()
    {
    }

    public static void register()
    {
        VoidTempleSounds.register();

        BREATHING_VEIN = VoidHeartBlocks.registerBlock("breathing_vein", BreathingVeinBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.SCULK)
                .strength(3.0F, 6.0F)
                .lightLevel(state -> 3)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        WATCHING_MONOLITH = VoidHeartBlocks.registerBlock("watching_monolith", WatchingMonolithBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(3.0F, 6.0F)
                .lightLevel(state -> 4)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        PHASING_VOIDSTONE = VoidHeartBlocks.registerBlock("phasing_voidstone", PhasingVoidstoneBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.AMETHYST)
                .strength(2.0F, 6.0F)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .pushReaction(PushReaction.IMMOVEABLE), true);

        VoidHeartTiles.registerTile(BREATHING_VEIN_TILE = FabricBlockEntityTypeBuilder.create(BreathingVeinTile::new, BREATHING_VEIN).build(), "breathing_vein");
        VoidHeartTiles.registerTile(WATCHING_MONOLITH_TILE = FabricBlockEntityTypeBuilder.create(WatchingMonolithTile::new, WATCHING_MONOLITH).build(), "watching_monolith");
        VoidHeartTiles.registerTile(PHASING_VOIDSTONE_TILE = FabricBlockEntityTypeBuilder.create(PhasingVoidstoneTile::new, PHASING_VOIDSTONE).build(), "phasing_voidstone");
    }
}
