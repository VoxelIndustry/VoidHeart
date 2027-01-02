package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The portal an army crosses, registered once at startup. */
public final class GateContent
{
    /** No blast opens a ring, and a pick takes a moment. */
    private static final float HARD = 4, BLAST = 1200;
    private static final int   GLINT = 4;

    public static ConquestFrameBlock FRAME;
    public static ConquestCoreBlock  CORE;
    public static ConquestVeilBlock  VEIL;

    public static BlockEntityType<ConquestCoreTile>    CORE_TILE;
    public static ExtendedMenuType<GateMenu, BlockPos> GATE_MENU;

    private GateContent()
    {
    }

    public static void register()
    {
        FRAME = (ConquestFrameBlock) VoidHeartBlocks.registerBlock("conquest_frame", ConquestFrameBlock::new, ring(), false);
        CORE = (ConquestCoreBlock) VoidHeartBlocks.registerBlock("conquest_core", ConquestCoreBlock::new, ring(),
                (block, properties) -> new ConquestCoreItem(block, properties.rarity(Rarity.EPIC)));
        VEIL = (ConquestVeilBlock) VoidHeartBlocks.registerBlock("conquest_veil", ConquestVeilBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.NONE)
                .strength(-1, 3_600_000)
                .noOcclusion()
                .noLootTable()
                .randomTicks()
                .lightLevel(state -> state.getValue(ConquestVeilBlock.LIGHT))
                .isValidSpawn((state, level, pos, type) -> false)
                .isSuffocating((state, level, pos) -> false)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.GLASS), false);
        VoidHeartTiles.registerTile(CORE_TILE = FabricBlockEntityTypeBuilder.create(ConquestCoreTile::new, CORE).build(), "conquest_core");
        GATE_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "conquest_gate"), new ExtendedMenuType<>(GateMenu::new, BlockPos.STREAM_CODEC));
        PayloadTypeRegistry.clientboundPlay().register(GateSight.TYPE, GateSight.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GatePayloads.Through.TYPE, GatePayloads.Through.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GatePayloads.Beside.TYPE, GatePayloads.Beside.STREAM_CODEC);
        PlayerBlockBreakEvents.BEFORE.register(Gates::mayBreak);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Gates.clear());
    }

    private static BlockBehaviour.Properties ring()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .requiresCorrectToolForDrops()
                .strength(HARD, BLAST)
                .lightLevel(state -> state.getValue(ConquestFrameBlock.LIT) ? GLINT : 0)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE);
    }
}
