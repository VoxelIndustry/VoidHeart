package net.voxelindustry.voidheart.client.render.stainedglass;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.client.render.PlacementPrediction;
import net.voxelindustry.voidheart.client.render.energy.BlockQuads;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock;
import org.jspecify.annotations.Nullable;

/**
 * While a stained glass window is held and aimed, the whole of it stands pale where a click would set it in, and nothing does where it has no room.
 * <p>
 * {@link RenderTypes#translucentMovingBlock()} with the window's own block models, as the other block ghosts. It is one flat sheet inside its own
 * blocks, so it shares no visible plane with the opening round it. The largest window is 35 blocks and about a hundred quads a frame, the quads cached
 * by state.
 */
public final class StainedGlassGhost
{
    private static final int GHOST_ALPHA = 150;

    private StainedGlassGhost()
    {
    }

    /** Where a click with the window in that hand would set it, by one of its blocks, or null when it would set nothing. */
    public static PlacementPrediction.@Nullable Placed predict(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        return isWindow(player.getItemInHand(hand)) ? PlacementPrediction.of(player, level, hand, hit) : null;
    }

    private static boolean isWindow(ItemStack stack)
    {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof StainedGlassBlock;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || player.isSpectator() || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return;
        var hand = PlacementPrediction.hand(player, StainedGlassGhost::isWindow);
        var placed = hand == null ? null : predict(player, level, hand, hit);
        if (placed == null)
            return;

        var state = placed.state();
        var block = (StainedGlassBlock) state.getBlock();
        var facing = state.getValue(StainedGlassBlock.FACING);
        var right = StainedGlassBlock.right(facing);
        var corner = block.corner(placed.pos(), state);
        var ghost = new QuadInstance();
        ghost.setColor(ARGB.color(GHOST_ALPHA, 255, 255, 255));
        ghost.setLightCoords(LightCoordsUtil.getLightCoords(level, placed.pos()));
        ghost.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        for (int tile = 0; tile < block.glass().tiles(); tile++)
        {
            var at = block.at(corner, right, tile);
            var quads = BlockQuads.of(block.state(facing, tile));
            poseStack.pushPose();
            poseStack.translate(at.getX() - camera.x, at.getY() - camera.y, at.getZ() - camera.z);
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
            {
                for (var quad : quads)
                    buffer.putBakedQuad(pose, quad, ghost);
            });
            poseStack.popPose();
        }
    }
}
