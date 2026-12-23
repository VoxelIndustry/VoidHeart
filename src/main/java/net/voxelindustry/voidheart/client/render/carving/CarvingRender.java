package net.voxelindustry.voidheart.client.render.carving;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.client.render.rune.FaceRuneTextures;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.carving.Carving;
import net.voxelindustry.voidheart.common.content.carving.CarvingFragmentItem;
import net.voxelindustry.voidheart.common.content.carving.CarvingFrame;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.carving.CarvingPattern;
import net.voxelindustry.voidheart.common.content.carving.CarvingPayloads;
import net.voxelindustry.voidheart.common.content.carving.CarvingPlacement;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the carvings laid on walls, and, while a fragment is held on one, the carving's bounds and the cell it would fill.
 * <p>
 * The laid fragments are one solid cutout quad per block, lit as the air in front of it, from a texture baked per set of laid fragments and kept until no
 * carving shows that set. Once whole, its grooves glow as the temple mosaic's cracks do: each groove pixel is a solid quad a little off the stone, its colour
 * drawn from the dark groove toward lit teal and its light raised by how much it glows ({@link CarvingGlow}), so nothing is added in light over the stone and
 * the lines read faint and uneven by day as by night. The preview is light: four flat ribbons for the bounds and the cell's ghost, lifted past the glow. Twelve
 * quads per carving, and once whole one more per lit groove pixel, under a thousand for the Daedalus; nine for the preview.
 */
public final class CarvingRender
{
    private static final float  LAID_LIFT       = 0.002F;
    private static final float  GLOW_LIFT       = 0.006F;
    private static final float  GHOST_LIFT      = 0.01F;
    private static final double DRAW_RANGE      = 128;
    /** The colour a groove reaches fully lit, from its own dark colour in the mural: ley teal for the Daedalus, the pilgrims' green for the Shores. */
    private static final int    GLOW_LIT        = 0x6BDBC0;
    private static final int    SHORES_LIT      = 0x4FC86A;
    private static final int    PREVIEW_RGB     = 0x86EEDB;
    private static final float  GHOST_LOW       = 0.45F;
    private static final float  GHOST_HIGH      = 0.85F;
    private static final float  GHOST_PERIOD    = 30;
    private static final int    BOUNDS_ALPHA    = 150;
    private static final float  BOUNDS_HALF     = 0.025F;

    private static List<Carving> carvings = List.of();
    /** The level the carvings were told for: ids are counted per level, so they only match those told before in the same one. */
    private static @Nullable Level carvingsOf;
    /** When each carving was seen to become whole, in client ticks, or {@link Long#MIN_VALUE} for one already whole when first seen. */
    private static final Map<Integer, Long> wholeSince = new HashMap<>();
    private static final Map<String, Identifier> laidTextures = new HashMap<>();
    private static final Map<String, Identifier> ghostTextures = new HashMap<>();
    private static final Map<CarvingKind, int[]> murals = new EnumMap<>(CarvingKind.class);
    private static final Map<CarvingKind, Lines> grooves = new EnumMap<>(CarvingKind.class);

    /**
     * What a whole carving lights: the pixels of its lines as indexes into its mural, how brightly each may glow from its alpha in the lines' mask, and the
     * heart the light runs out from.
     */
    private record Lines(int[] pixels, float[] weights, float heartU, float heartV)
    {
    }

    private CarvingRender()
    {
    }

    public static void register()
    {
        CarvingFragmentItem.carvingsOnClient = CarvingRender::carvings;
    }

    public static Collection<Carving> carvings()
    {
        return carvings;
    }

    public static void receive(CarvingPayloads.Laid payload)
    {
        var level = Minecraft.getInstance().level;
        long now = level == null ? 0 : level.getGameTime();
        var before = new HashMap<Integer, Carving>();
        if (level != carvingsOf)
            wholeSince.clear();
        else
            for (var carving : carvings)
                before.put(carving.id(), carving);
        carvingsOf = level;

        wholeSince.keySet().retainAll(payload.carvings().stream().map(Carving::id).toList());
        for (var carving : payload.carvings())
        {
            if (!carving.isComplete())
                wholeSince.remove(carving.id());
            else if (!wholeSince.containsKey(carving.id()))
            {
                var old = before.get(carving.id());
                wholeSince.put(carving.id(), old != null && !old.isComplete() ? now : Long.MIN_VALUE);
            }
        }
        carvings = List.copyOf(payload.carvings());

        // Pictures of fragment sets no carving shows any more are let go
        var shown = new HashSet<String>();
        for (var carving : carvings)
            shown.add(carving.fillKey());
        var textures = Minecraft.getInstance().getTextureManager();
        laidTextures.entrySet().removeIf(entry ->
        {
            if (shown.contains(entry.getKey()))
                return false;
            textures.release(entry.getValue());
            return true;
        });
    }

    public static void clear()
    {
        // Told of leaving from the network thread, while what is drawn may only be touched on the render thread
        var minecraft = Minecraft.getInstance();
        minecraft.execute(() ->
        {
            carvings = List.of();
            carvingsOf = null;
            wholeSince.clear();
            laidTextures.values().forEach(minecraft.getTextureManager()::release);
            laidTextures.clear();
            // Read again on the next world, in case the resource packs changed the pictures
            murals.clear();
            grooves.clear();
        });
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || carvings.isEmpty())
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        // In double, so the glow still moves smoothly once the game time is past what a float holds to the tick
        double time = GameClock.exact(levelState.gameTime, levelState.worldPartialTicks);
        var collector = context.submitNodeCollector();
        var poseStack = context.poseStack();

        for (var carving : carvings)
        {
            var frame = carving.frame();
            if (!frame.centre().closerThan(camera, DRAW_RANGE))
                continue;

            var texture = laidTexture(carving);
            if (texture == null)
                continue;
            int[] lights = new int[frame.blocksWide() * frame.blocksTall()];
            for (int row = 0; row < frame.blocksTall(); row++)
                for (int column = 0; column < frame.blocksWide(); column++)
                    lights[row * frame.blocksWide() + column] = LightCoordsUtil.getLightCoords(level, frame.block(column, row).relative(frame.facing()));
            var normal = new Vector3f(frame.facing().getStepX(), 0, frame.facing().getStepZ());
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture), (pose, buffer) ->
                    panel(pose, buffer, frame, camera, LAID_LIFT, lights, normal, 0xFFFFFFFF));

            if (carving.isComplete())
            {
                long whole = wholeSince.getOrDefault(carving.id(), Long.MIN_VALUE);
                float since = whole == Long.MIN_VALUE ? Float.POSITIVE_INFINITY : level.getGameTime() - whole + levelState.worldPartialTicks;
                var groove = lines(carving.kind());
                var mural = mural(carving.kind());
                if (groove != null && mural != null)
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(FaceRuneTextures.white()), (pose, buffer) ->
                            glow(pose, buffer, carving, mural, groove, lights, normal, camera, time, since));
            }
        }

        preview(context, minecraft.player, minecraft.hitResult, camera, time);
    }

    /** Each groove pixel of a whole carving, drawn from its dark colour toward its lit colour and lighting itself as much. */
    private static void glow(PoseStack.Pose pose, VertexConsumer buffer, Carving carving, int[] mural, Lines groove, int[] lights, Vector3f normal, Vec3 camera,
            double time, float since)
    {
        var frame = carving.frame();
        var kind = carving.kind();
        int width = kind.pattern().width();
        int pixels = CarvingPattern.PIXELS;
        var look = kind == CarvingKind.SHORES ? CarvingGlow.EYES : CarvingGlow.LINES;
        int lit = kind == CarvingKind.SHORES ? SHORES_LIT : GLOW_LIT;
        long seed = carving.id() * 0x9E3779B97F4A7C15L;
        for (int i = 0; i < groove.pixels().length; i++)
        {
            int pixel = groove.pixels()[i];
            int u = pixel % width;
            int v = pixel / width;
            float amount = groove.weights()[i] * CarvingGlow.amount(u, v, groove.heartU(), groove.heartV(), time, since, seed, look);
            if (amount <= 0)
                continue;
            int colour = 0xFF000000 | lerpColour(mural[pixel] & 0xFFFFFF, lit, amount);
            int light = glowing(lights[v / pixels * frame.blocksWide() + u / pixels], amount);
            vertex(pose, buffer, frame.at(u, v, GLOW_LIFT), camera, 0, 0, colour, light, normal);
            vertex(pose, buffer, frame.at(u, v + 1, GLOW_LIFT), camera, 0, 1, colour, light, normal);
            vertex(pose, buffer, frame.at(u + 1, v + 1, GLOW_LIFT), camera, 1, 1, colour, light, normal);
            vertex(pose, buffer, frame.at(u + 1, v, GLOW_LIFT), camera, 1, 0, colour, light, normal);
        }
    }

    /** Light raised to its own as much as it glows, as the mosaic's veins light themselves. */
    private static int glowing(int light, float amount)
    {
        int own = Math.round(Mth.clamp(amount, 0, 1) * 15);
        return LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), own), Math.max(LightCoordsUtil.sky(light), own));
    }

    private static int lerpColour(int from, int to, float t)
    {
        return Math.round(Mth.lerp(t, from >> 16 & 0xFF, to >> 16 & 0xFF)) << 16 | Math.round(Mth.lerp(t, from >> 8 & 0xFF, to >> 8 & 0xFF)) << 8
                | Math.round(Mth.lerp(t, from & 0xFF, to & 0xFF));
    }

    private static void preview(LevelRenderContext context, @Nullable Player player, @Nullable HitResult hit, Vec3 camera, double time)
    {
        if (player == null || !(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK)
            return;
        var kind = heldKind(player);
        if (kind == null)
            return;
        var target = CarvingPlacement.target(kind, carvings, block.getBlockPos(), block.getDirection(), block.getLocation());
        if (!(target instanceof CarvingPlacement.Fill fill))
            return;

        var frame = fill.carving().frame();
        var collector = context.submitNodeCollector();
        var poseStack = context.poseStack();
        float pulse = Mth.lerp(0.5F + 0.5F * (float) Math.sin(time * Mth.TWO_PI / GHOST_PERIOD), GHOST_LOW, GHOST_HIGH);
        int ghost = ARGB.color(Mth.floor(255 * pulse), PREVIEW_RGB);
        var normal = new Vector3f(frame.facing().getStepX(), 0, frame.facing().getStepZ());
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.radiant(ghostTexture(kind, fill.cell())), (pose, buffer) ->
                panel(pose, buffer, frame, camera, GHOST_LIFT, null, normal, ghost));

        int bounds = ARGB.color(BOUNDS_ALPHA, PREVIEW_RGB);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) -> bounds(pose, buffer, frame, camera, bounds));
    }

    private static @Nullable CarvingKind heldKind(Player player)
    {
        for (var hand : InteractionHand.values())
            if (player.getItemInHand(hand).getItem() instanceof CarvingFragmentItem fragment)
                return fragment.kind();
        return null;
    }

    /** The panel as one quad per block, each with its own part of the texture, and its own light when one is given. */
    private static void panel(PoseStack.Pose pose, VertexConsumer buffer, CarvingFrame frame, Vec3 camera, float lift, int @Nullable [] lights, Vector3f normal, int color)
    {
        int wide = frame.blocksWide();
        int tall = frame.blocksTall();
        int pixels = CarvingPattern.PIXELS;
        for (int row = 0; row < tall; row++)
        {
            for (int column = 0; column < wide; column++)
            {
                int light = lights == null ? LightCoordsUtil.FULL_BRIGHT : lights[row * wide + column];
                float u0 = column / (float) wide, u1 = (column + 1) / (float) wide;
                float v0 = row / (float) tall, v1 = (row + 1) / (float) tall;
                vertex(pose, buffer, frame.at(column * pixels, row * pixels, lift), camera, u0, v0, color, light, normal);
                vertex(pose, buffer, frame.at(column * pixels, (row + 1) * pixels, lift), camera, u0, v1, color, light, normal);
                vertex(pose, buffer, frame.at((column + 1) * pixels, (row + 1) * pixels, lift), camera, u1, v1, color, light, normal);
                vertex(pose, buffer, frame.at((column + 1) * pixels, row * pixels, lift), camera, u1, v0, color, light, normal);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 camera, float u, float v, int color, int light, Vector3f normal)
    {
        var relative = GlowDraw.relative(at.x, at.y, at.z, camera);
        buffer.addVertex(pose, relative.x, relative.y, relative.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }

    /** The carving's bounds, as four ribbons lying flat on the wall. */
    private static void bounds(PoseStack.Pose pose, VertexConsumer buffer, CarvingFrame frame, Vec3 camera, int color)
    {
        double width = frame.blocksWide() * CarvingPattern.PIXELS;
        double height = frame.blocksTall() * CarvingPattern.PIXELS;
        var topLeft = frame.at(0, 0, GHOST_LIFT);
        var topRight = frame.at(width, 0, GHOST_LIFT);
        var bottomLeft = frame.at(0, height, GHOST_LIFT);
        var bottomRight = frame.at(width, height, GHOST_LIFT);
        var up = new Vector3f(0, 1, 0);
        var right = new Vector3f(frame.right().getStepX(), 0, frame.right().getStepZ());
        ribbon(pose, buffer, topLeft, topRight, camera, up, color);
        ribbon(pose, buffer, bottomLeft, bottomRight, camera, up, color);
        ribbon(pose, buffer, topLeft, bottomLeft, camera, right, color);
        ribbon(pose, buffer, topRight, bottomRight, camera, right, color);
    }

    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, Vec3 camera, Vector3f side, int color)
    {
        GlowDraw.ribbon(pose, buffer, GlowDraw.relative(from.x, from.y, from.z, camera), GlowDraw.relative(to.x, to.y, to.z, camera), side, BOUNDS_HALF, color);
    }

    private static Identifier linesOf(CarvingKind kind)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/carving/" + kind.getSerializedName() + "_lines.png");
    }

    private static Identifier muralOf(CarvingKind kind)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/carving/" + kind.getSerializedName() + ".png");
    }

    private static int @Nullable [] mural(CarvingKind kind)
    {
        var known = murals.get(kind);
        if (known != null)
            return known;
        var pixels = read(muralOf(kind), kind.pattern());
        if (pixels != null)
            murals.put(kind, pixels);
        return pixels;
    }

    /**
     * The pixels of a kind's lines. The light runs out from the heart of the Daedalus's maze, and from the brightest of the Shores mosaic's eyes, the
     * chained throne's.
     */
    private static @Nullable Lines lines(CarvingKind kind)
    {
        var known = grooves.get(kind);
        if (known != null)
            return known;
        var mask = read(linesOf(kind), kind.pattern());
        if (mask == null)
            return null;
        int width = kind.pattern().width();
        var found = java.util.stream.IntStream.range(0, mask.length).filter(pixel -> ARGB.alpha(mask[pixel]) > 0).toArray();
        var weights = new float[found.length];
        int brightest = 0;
        for (int i = 0; i < found.length; i++)
        {
            int alpha = ARGB.alpha(mask[found[i]]);
            weights[i] = alpha / 255F;
            brightest = Math.max(brightest, alpha);
        }
        float heartU = 24;
        float heartV = 38;
        if (kind != CarvingKind.DAEDALUS)
        {
            float sumU = 0;
            float sumV = 0;
            int count = 0;
            for (int pixel : found)
            {
                if (ARGB.alpha(mask[pixel]) < brightest)
                    continue;
                sumU += pixel % width + 0.5F;
                sumV += pixel / width + 0.5F;
                count++;
            }
            heartU = sumU / count;
            heartV = sumV / count;
        }
        var lines = new Lines(found, weights, heartU, heartV);
        grooves.put(kind, lines);
        return lines;
    }

    private static int @Nullable [] read(Identifier texture, CarvingPattern pattern)
    {
        var resource = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty())
            return null;
        try (var stream = resource.get().open(); var image = NativeImage.read(stream))
        {
            var pixels = new int[pattern.width() * pattern.height()];
            for (int v = 0; v < pattern.height(); v++)
                for (int u = 0; u < pattern.width(); u++)
                    pixels[v * pattern.width() + u] = image.getPixel(u * image.getWidth() / pattern.width(), v * image.getHeight() / pattern.height());
            return pixels;
        } catch (IOException e)
        {
            return null;
        }
    }

    private static @Nullable Identifier laidTexture(Carving carving)
    {
        var key = carving.fillKey();
        var known = laidTextures.get(key);
        if (known != null)
            return known;
        var mural = mural(carving.kind());
        if (mural == null)
            return null;
        var pattern = carving.kind().pattern();
        var id = upload("dynamic/carving/" + key, pattern, CarvingImage.laid(mural, pattern, carving.filled()));
        laidTextures.put(key, id);
        return id;
    }

    private static Identifier ghostTexture(CarvingKind kind, int cell)
    {
        var key = kind.getSerializedName() + "_ghost_" + cell;
        return ghostTextures.computeIfAbsent(key, k -> upload("dynamic/carving/" + k, kind.pattern(), CarvingImage.ghost(kind.pattern(), cell)));
    }

    private static Identifier upload(String path, CarvingPattern pattern, int[] pixels)
    {
        var image = new NativeImage(pattern.width(), pattern.height(), true);
        for (int v = 0; v < pattern.height(); v++)
            for (int u = 0; u < pattern.width(); u++)
                image.setPixel(u, v, pixels[v * pattern.width() + u]);
        var id = Identifier.fromNamespaceAndPath(MODID, path);
        var texture = new DynamicTexture(() -> "Carving", image);
        texture.upload();
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return id;
    }
}
