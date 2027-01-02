package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Where soldiers fall in, the skulls that lead them and the marks they march by, registered once at startup. */
public final class MusterContent
{
    public static PerchBlock   PERCH;
    public static WaymarkBlock WAYMARK;

    public static BlockEntityType<PerchTile>           PERCH_TILE;
    public static EntityType<CommandingSkull>          COMMANDING_SKULL;
    public static ExtendedMenuType<PerchMenu, BlockPos> PERCH_MENU;

    private static final int MARK_LIGHT = 3;

    private MusterContent()
    {
    }

    public static void register()
    {
        PERCH = (PerchBlock) VoidHeartBlocks.registerBlock("skull_perch", PerchBlock::new, FactoryContent.properties(), true);
        WAYMARK = (WaymarkBlock) VoidHeartBlocks.registerBlock("waymark", WaymarkBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(0.6F, 6)
                .noOcclusion()
                .noCollision()
                .lightLevel(state -> state.getValue(WaymarkBlock.LIT) ? MARK_LIGHT : 0)
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.NETHERITE_BLOCK), WaymarkItem::new);
        VoidHeartTiles.registerTile(PERCH_TILE = FabricBlockEntityTypeBuilder.create(PerchTile::new, PERCH).build(), "skull_perch");
        var skull = Identifier.fromNamespaceAndPath(MODID, "commanding_skull");
        COMMANDING_SKULL = Registry.register(BuiltInRegistries.ENTITY_TYPE, skull, EntityType.Builder.<CommandingSkull>of(CommandingSkull::new, MobCategory.MISC)
                .sized(CommandingSkull.SIZE, CommandingSkull.SIZE)
                .clientTrackingRange(8)
                .updateInterval(2)
                .noLootTable()
                .noSave()
                .noSummon()
                .fireImmune()
                .build(ResourceKey.create(Registries.ENTITY_TYPE, skull)));
        PERCH_MENU = Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MODID, "conquest_perch"), new ExtendedMenuType<>(PerchMenu::new, BlockPos.STREAM_CODEC));
        PayloadTypeRegistry.clientboundPlay().register(PerchSight.TYPE, PerchSight.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RoadSight.TYPE, RoadSight.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PerchNamed.TYPE, PerchNamed.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PerchNamed.TYPE, PerchNamed::handle);
        ServerTickEvents.END_LEVEL_TICK.register(Musters::tick);
    }
}
