package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.research.KnowledgeMath;
import net.voxelindustry.voidheart.mixin.client.BlockItemPlacementInvoker;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * While a knowledge column is held and aimed, a pale column stands in the quarter a click would fill. It is found by the placement code the click
 * itself runs, so it agrees with the click wherever the block aimed at lets the click through to the item, and it stands on the ground as a new
 * column does before a repository lifts it.
 * <p>
 * {@link RenderTypes#translucentMovingBlock()} with the column's own sprite, like the altar's pillar ghosts: one convex box with its back faces
 * culled, so it never overlaps itself. It is set in a hair from its quarter, so it shares no plane with a neighbor standing on the ground. Six quads a
 * frame.
 */
public final class KnowledgeColumnGhost
{
    private static final int        GHOST_ALPHA = 150;
    private static final float      HALF_WIDTH  = 4 / 16F - 1 / 512F;
    private static final float      INSET_Y     = 1 / 512F;
    private static final Identifier SPRITE      = Identifier.fromNamespaceAndPath(MODID, "block/knowledge_column");

    // As KnowledgeColumnRender, in the 32x32 texture: four 8x16 sides in a row, then the 8x8 top and bottom under them
    private static final float SIDE_WIDTH  = 8 / 32F;
    private static final float SIDE_HEIGHT = 16 / 32F;
    private static final float CAP_SIZE    = 8 / 32F;

    public record Placement(BlockPos pos, int quarter)
    {
    }

    private KnowledgeColumnGhost()
    {
    }

    /**
     * Where a click with the column in that hand would put it, or null when it would place nothing.
     */
    public static @Nullable Placement predict(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        var stack = player.getItemInHand(hand);
        if (!isColumn(stack) || takesClick(player, level, hit.getBlockPos()))
            return null;
        if (!player.mayBuild() && !stack.canPlaceOnBlockInAdventureMode(new BlockInWorld(level, hit.getBlockPos(), false)))
            return null;

        var item = (BlockItem) stack.getItem();
        var context = item.updatePlacementContext(new BlockPlaceContext(player, hand, stack, hit));
        if (context == null || !context.canPlace())
            return null;
        var invoker = (BlockItemPlacementInvoker) item;
        var state = invoker.voidheart$getPlacementState(context);
        if (state == null || !invoker.voidheart$canPlace(context, state))
            return null;

        var pos = context.getClickedPos().immutable();
        var existing = level.getBlockState(pos);
        int added = KnowledgeColumnBlock.maskOf(state) & ~(existing.getBlock() instanceof KnowledgeColumnBlock ? KnowledgeColumnBlock.maskOf(existing) : 0);
        return added == 0 ? null : new Placement(pos, Integer.numberOfTrailingZeros(added));
    }

    /**
     * Whether the block aimed at takes the click before the column could be placed, as a repository, a chest or a crafting table do. Unless the
     * player sneaks, the block is asked first, and asking it here could change it, so blocks with an entity or a menu are taken to answer.
     */
    private static boolean takesClick(Player player, Level level, BlockPos pos)
    {
        if (player.isSecondaryUseActive())
            return false;
        var state = level.getBlockState(pos);
        return !(state.getBlock() instanceof KnowledgeColumnBlock) && (state.hasBlockEntity() || state.getMenuProvider(level, pos) != null);
    }

    private static boolean isColumn(ItemStack stack)
    {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof KnowledgeColumnBlock;
    }

    /** The hand a click would place a column from: the main one, or the other while the main one is empty. */
    private static @Nullable InteractionHand columnHand(Player player)
    {
        if (isColumn(player.getMainHandItem()))
            return InteractionHand.MAIN_HAND;
        if (player.getMainHandItem().isEmpty() && isColumn(player.getOffhandItem()))
            return InteractionHand.OFF_HAND;
        return null;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || player.isSpectator() || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return;

        var hand = columnHand(player);
        var placement = hand == null ? null : predict(player, level, hand, hit);
        if (placement == null)
            return;

        var sprite = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(SPRITE);
        int light = LightCoordsUtil.getLightCoords(level, placement.pos());
        int color = ARGB.color(GHOST_ALPHA, 255, 255, 255);

        var camera = context.levelState().cameraRenderState.pos;
        var pos = placement.pos();
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(pos.getX() + KnowledgeMath.columnCenterX(placement.quarter()) - camera.x, pos.getY() - camera.y,
                pos.getZ() + KnowledgeMath.columnCenterZ(placement.quarter()) - camera.z);
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(),
                (pose, buffer) -> column(pose, buffer, sprite, light, color));
        poseStack.popPose();
    }

    /** Wound as {@link KnowledgeColumnRender}'s columns, counter-clockwise seen from outside, centered on the origin. */
    private static void column(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int color)
    {
        float x0 = -HALF_WIDTH, x1 = HALF_WIDTH, z0 = -HALF_WIDTH, z1 = HALF_WIDTH;
        float y0 = INSET_Y, y1 = 1 - INSET_Y;
        side(pose, buffer, sprite, light, color, 0, x1, y0, z0, x0, y1, z0, 0, -1);
        side(pose, buffer, sprite, light, color, 1, x1, y0, z1, x1, y1, z0, 1, 0);
        side(pose, buffer, sprite, light, color, 2, x0, y0, z1, x1, y1, z1, 0, 1);
        side(pose, buffer, sprite, light, color, 3, x0, y0, z0, x0, y1, z1, -1, 0);

        float v = SIDE_HEIGHT;
        vertex(pose, buffer, sprite, light, color, x0, y1, z0, 0, v, 0, 1, 0);
        vertex(pose, buffer, sprite, light, color, x0, y1, z1, 0, v + CAP_SIZE, 0, 1, 0);
        vertex(pose, buffer, sprite, light, color, x1, y1, z1, CAP_SIZE, v + CAP_SIZE, 0, 1, 0);
        vertex(pose, buffer, sprite, light, color, x1, y1, z0, CAP_SIZE, v, 0, 1, 0);

        vertex(pose, buffer, sprite, light, color, x0, y0, z1, CAP_SIZE, v, 0, -1, 0);
        vertex(pose, buffer, sprite, light, color, x0, y0, z0, CAP_SIZE, v + CAP_SIZE, 0, -1, 0);
        vertex(pose, buffer, sprite, light, color, x1, y0, z0, CAP_SIZE * 2, v + CAP_SIZE, 0, -1, 0);
        vertex(pose, buffer, sprite, light, color, x1, y0, z1, CAP_SIZE * 2, v, 0, -1, 0);
    }

    private static void side(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int color, int index,
                             float leftX, float bottom, float leftZ, float rightX, float top, float rightZ, int normalX, int normalZ)
    {
        float u0 = index * SIDE_WIDTH;
        float u1 = u0 + SIDE_WIDTH;
        vertex(pose, buffer, sprite, light, color, leftX, top, leftZ, u0, 0, normalX, 0, normalZ);
        vertex(pose, buffer, sprite, light, color, leftX, bottom, leftZ, u0, SIDE_HEIGHT, normalX, 0, normalZ);
        vertex(pose, buffer, sprite, light, color, rightX, bottom, rightZ, u1, SIDE_HEIGHT, normalX, 0, normalZ);
        vertex(pose, buffer, sprite, light, color, rightX, top, rightZ, u1, 0, normalX, 0, normalZ);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int color,
                               float x, float y, float z, float u, float v, int normalX, int normalY, int normalZ)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(sprite.getU(u), sprite.getV(v))
                .setLight(light)
                .setNormal(pose, normalX, normalY, normalZ);
    }
}
