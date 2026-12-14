package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.door.RiftEntryBlock;
import net.voxelindustry.voidheart.common.content.door.RiftKeys;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/**
 * Shows the door a bound Rift Key would raise, where it would stand and which way it faces, teal where it fits and red where it has no room.
 */
public class RiftKeyPreviewRender
{
    private static final int FITS_COLOR  = ARGB.color(130, 150, 255, 235);
    private static final int BLOCKED_COLOR = ARGB.color(130, 255, 70, 70);
    private static final int FULL_BRIGHT = 15728880;

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || level.dimension().equals(VoidHeart.VOID_WORLD_KEY) || !holdsBoundKey(player))
            return;

        var facing = player.getDirection();
        var entry = minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? RiftKeys.aimedEntry(level, hit.getBlockPos(), hit.getDirection())
                : player.blockPosition().relative(facing);

        // An entry the key already has up there counts as free, as it collapses first
        var fits = RiftKeys.hasRoom(level, entry, null)
                || RiftKeys.isEntry(level, entry) && RiftKeys.hasRoom(level, entry, entry);
        var lower = RiftEntryBlock.lower(VoidHeartBlocks.RIFT_ENTRY, facing);
        var instance = new QuadInstance();
        instance.setColor(fits ? FITS_COLOR : BLOCKED_COLOR);
        instance.setLightCoords(FULL_BRIGHT);
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        var camera = context.levelState().cameraRenderState.pos;
        for (var half : DoubleBlockHalf.values())
        {
            var state = lower.setValue(DoorBlock.HALF, half);
            var pos = half == DoubleBlockHalf.LOWER ? entry : entry.above();
            var quads = ForgePreviewRender.quadsOf(state);
            var poseStack = context.poseStack();
            poseStack.pushPose();
            poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
            {
                for (var quad : quads)
                    buffer.putBakedQuad(pose, quad, instance);
            });
            poseStack.popPose();
        }
    }

    private static boolean holdsBoundKey(Player player)
    {
        for (var hand : InteractionHand.values())
        {
            var stack = player.getItemInHand(hand);
            if (stack.is(VoidHeartItems.RIFT_KEY) && stack.has(VoidHeartDataComponents.RIFT_KEY_LINK))
                return true;
        }
        return false;
    }
}
