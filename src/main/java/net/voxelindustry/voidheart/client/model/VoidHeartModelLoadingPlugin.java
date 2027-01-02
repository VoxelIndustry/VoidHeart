package net.voxelindustry.voidheart.client.model;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.client.glebe.GlebeCellModel;
import net.voxelindustry.voidheart.client.glebe.GlebeSheets;
import net.voxelindustry.voidheart.client.lamp.VoidLampModel;
import net.voxelindustry.voidheart.client.model.conduit.ConduitBakedModel;
import net.voxelindustry.voidheart.client.model.conduit.ConduitSpriteManager;
import net.voxelindustry.voidheart.client.model.monolith.VoidMonolithBakedModel;
import net.voxelindustry.voidheart.client.model.monolith.VoidMonolithSpriteManager;
import net.voxelindustry.voidheart.client.model.portalframe.PortalFrameBakedModel;
import net.voxelindustry.voidheart.client.model.portalframe.PortalFrameCoreBakedModel;
import net.voxelindustry.voidheart.client.model.portalframe.PortalFrameVeinSpriteManager;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.Map;
import java.util.function.Function;

public class VoidHeartModelLoadingPlugin implements ModelLoadingPlugin
{
    private MaterialBaker spritesLoadedFrom;

    @Override
    public void initialize(Context pluginContext)
    {
        Map<Block, Function<BlockStateModel, BlockStateModel>> wrappers = Map.of(
                VoidHeartBlocks.PORTAL_FRAME, PortalFrameBakedModel::new,
                VoidHeartBlocks.PORTAL_FRAME_CORE, PortalFrameCoreBakedModel::new,
                VoidHeartBlocks.PORTAL_INTERIOR, net.voxelindustry.voidheart.client.model.portalframe.PortalInteriorBakedModel::new,
                net.voxelindustry.voidheart.common.content.conquest.portal.GateContent.VEIL, net.voxelindustry.voidheart.client.model.portalframe.PortalInteriorBakedModel::new,
                VoidHeartBlocks.VOID_MONOLITH, VoidMonolithBakedModel::new,
                VoidHeartBlocks.VOID_CONDUIT, ConduitBakedModel::new,
                VoidHeartBlocks.VOID_LAMP, VoidLampModel::new,
                net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures.VERDURE, net.voxelindustry.voidheart.client.render.overgrowth.VerdureModel::new
        );

        var glebe = java.util.Set.of(GlebeContent.GLEBE_CARPET, GlebeContent.GLEBE_STALK, GlebeContent.GLEBE_CREEPER, GlebeContent.GLEBE_CANOPY,
                GlebeContent.GLEBE_ROOT, GlebeContent.GLEBE_TRUNK, GlebeContent.HEDGE_CROSS);

        pluginContext.modifyBlockModelAfterBake().register((model, context) ->
        {
            // Any door a Void Key can link may be drawn as a void door
            if (net.voxelindustry.voidheart.client.render.door.DoorGuise.turns(context.state()))
                return new net.voxelindustry.voidheart.client.render.door.DoorGuiseModel(model);
            Function<BlockStateModel, BlockStateModel> wrapper = glebe.contains(context.state().getBlock()) ? GlebeCellModel::new
                    : wrappers.get(context.state().getBlock());
            if (wrapper == null)
                return model;

            loadSprites(context.baker().materials());
            return wrapper.apply(model);
        });

        var firstlight = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent.FIRSTLIGHT);
        pluginContext.modifyItemModelAfterBake().register((model, context) -> context.itemId().equals(firstlight) ? SelfLitItemModel.of(model, context) : model);
    }

    private synchronized void loadSprites(MaterialBaker materials)
    {
        if (spritesLoadedFrom == materials)
            return;

        VoidMonolithSpriteManager.loadSprites(materials);
        PortalFrameVeinSpriteManager.loadSprites(materials);
        ConduitSpriteManager.loadSprites(materials);
        GlebeSheets.loadSprites(materials);
        VoidLampModel.loadSprites(materials);
        net.voxelindustry.voidheart.client.render.overgrowth.VerdureModel.loadSprites(materials);
        spritesLoadedFrom = materials;
    }
}
