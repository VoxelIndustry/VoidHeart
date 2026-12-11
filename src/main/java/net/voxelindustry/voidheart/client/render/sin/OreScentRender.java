package net.voxelindustry.voidheart.client.render.sin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteBalance;
import net.voxelindustry.voidheart.common.content.sin.appetite.OreScentPayload;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Ore scent: the ores a bite smelled behind its walls show through the stone as gold copies of their own texture, then fade.
 * <p>
 * Render type: {@link VoidHeartRenderTypes#radiantThrough} on the block atlas, additive with no depth test or write, so the copies show through the walls
 * and their overlapping faces add without sorting. Layering: nothing else shares these cubes, and each is drawn a hair larger than its block so it never
 * fights the block when the hole lays it bare. Cost: at most {@link AppetiteBalance#SCENT_MOST} cubes of six faces for eight seconds, the sprites looked up
 * once when the scent arrives.
 */
public final class OreScentRender
{
    private static final RenderType TYPE      = VoidHeartRenderTypes.radiantThrough(TextureAtlas.LOCATION_BLOCKS);
    private static final int        GOLD      = 0xFFD36B;
    private static final float      PEAK      = 0.55F;
    private static final int        RISE      = 10;
    private static final int        FALL      = 60;
    /** How far a cube stands out of its block. */
    private static final float      GROW      = 0.01F;
    private static final float      PULSE     = 0.15F;
    private static final float      PULSE_TICKS = 30;

    private record Scented(BlockPos pos, TextureAtlasSprite sprite)
    {
    }

    private record Scent(ClientLevel level, long startTick, List<Scented> ores)
    {
    }

    private static @Nullable Scent scent;

    private OreScentRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(OreScentPayload.TYPE, (payload, context) -> receive(payload));
        // A reload rebuilds the block atlas, so a live scent's sprites would point at the old one
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "ore_scent"),
                (ResourceManagerReloadListener) resources -> clear());
    }

    private static void receive(OreScentPayload payload)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;
        var models = minecraft.getModelManager().getBlockStateModelSet();
        var ores = new ArrayList<Scented>();
        for (int i = 0; i < payload.ores().size(); i++)
            ores.add(new Scented(payload.ores().get(i), models.getParticleMaterial(Block.stateById(payload.states().get(i))).sprite()));
        scent = new Scent(minecraft.level, minecraft.level.getGameTime(), List.copyOf(ores));
    }

    /** How many ores show now, for game tests. */
    public static int shown()
    {
        var current = scent;
        return current == null ? 0 : current.ores().size();
    }

    /** Where the ores showing now stand, for game tests. */
    public static List<BlockPos> shownAt()
    {
        var current = scent;
        return current == null ? List.of() : current.ores().stream().map(Scented::pos).toList();
    }

    public static void clear()
    {
        scent = null;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var current = scent;
        if (current == null)
            return;
        var levelState = context.levelState();
        float age = levelState.gameTime - current.startTick() + levelState.worldPartialTicks;
        if (current.level() != Minecraft.getInstance().level || age >= AppetiteBalance.SCENT_TICKS || age < -1)
        {
            scent = null;
            return;
        }

        float fade = Math.min(1, Math.max(0, age) / RISE) * Math.min(1, (AppetiteBalance.SCENT_TICKS - age) / FALL);
        float pulse = 1 - PULSE + PULSE * Mth.sin(age * Mth.TWO_PI / PULSE_TICKS);
        int color = ARGB.color(Math.round(255 * PEAK * fade * pulse), GOLD);
        var camera = levelState.cameraRenderState.pos;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (var ore : current.ores())
                cube(pose, buffer, (float) (ore.pos().getX() - camera.x), (float) (ore.pos().getY() - camera.y), (float) (ore.pos().getZ() - camera.z),
                        ore.sprite(), color);
        });
    }

    private static void cube(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, TextureAtlasSprite sprite, int color)
    {
        float x0 = x - GROW, y0 = y - GROW, z0 = z - GROW;
        float x1 = x + 1 + GROW, y1 = y + 1 + GROW, z1 = z + 1 + GROW;
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        for (var face : Direction.values())
        {
            switch (face)
            {
                case DOWN -> quad(pose, buffer, face, color, u0, u1, v0, v1, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
                case UP -> quad(pose, buffer, face, color, u0, u1, v0, v1, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
                case NORTH -> quad(pose, buffer, face, color, u0, u1, v0, v1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
                case SOUTH -> quad(pose, buffer, face, color, u0, u1, v0, v1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
                case WEST -> quad(pose, buffer, face, color, u0, u1, v0, v1, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
                case EAST -> quad(pose, buffer, face, color, u0, u1, v0, v1, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
            }
        }
    }

    /** Corners from the top left, going down then across, seen from outside. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Direction face, int color, float u0, float u1, float v0, float v1,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz)
    {
        vertex(pose, buffer, face, color, ax, ay, az, u0, v0);
        vertex(pose, buffer, face, color, bx, by, bz, u0, v1);
        vertex(pose, buffer, face, color, cx, cy, cz, u1, v1);
        vertex(pose, buffer, face, color, dx, dy, dz, u1, v0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Direction face, int color, float x, float y, float z, float u, float v)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, face.getStepX(), face.getStepY(), face.getStepZ());
    }
}
