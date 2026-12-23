package net.voxelindustry.voidheart.client.render.rune;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.screen.FaceRuneImage;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.complex.GravingSpread;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexFiring;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPayloads;
import net.voxelindustry.voidheart.common.content.rune.complex.EdgeTracks;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.LinePath;
import net.voxelindustry.voidheart.common.content.rune.complex.NodeSquare;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.common.content.rune.complex.PieceOutline;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Rune complexes in the world, graved into the faces they lie on as the Graving Table's screen graves a slate: each glyph a sunk piece carved with its
 * characters, edged by a slim rim along which a glint travels, with sparkles catching on its strokes now and then. Between the runes run their edges, on the
 * straight, square-bent tracks of {@link EdgeTracks}: a narrow band of Celtic knotwork, two cords plaited over and under between two hairline rails
 * ({@code .claude/tools/rune_knot.lua}) with a knot of its own at each square bend, square at both ends against a glyph's rim, shading from the first rune's element to the second's and drifting
 * slowly toward the rune it feeds. When the complex fires, its
 * glyphs light in the order {@link ComplexFiring} works out, their strokes in full colour and their rims flaring, each message running down its edge as a
 * glowing stretch of the plait to light the glyph it reaches. A ghost shows the same, wavering, red where it was refused.
 * <p>
 * The paintings and the knotwork are {@link VoidHeartRenderTypes#tint} layers: blended, so they keep their colour by day, full bright so they glow at night,
 * and never writing depth, so nothing fights. Glints, sparkles and flares are {@link VoidHeartRenderTypes#radiant}, added over them. Each sits a hair off
 * its face. Per frame a rune is one quad plus a few for its glints, and an edge about a hundred quads a block; paintings are cached in
 * {@link FaceRuneTextures}.
 */
public final class ComplexRender
{
    /** Complexes farther than this from the camera aren't drawn. */
    private static final double RANGE = 80;
    /** A pixel of the paintings, in blocks. */
    private static final float  PIXEL = 1F / FaceRuneImage.PIXELS;

    private static final float RUNE_LIFT    = 0.0020F;
    private static final float KNOT_LIFT    = 0.0025F;
    private static final float GLINT_LIFT   = 0.0035F;

    // The rim's glint goes round once a period, lighting this share of the rim, as on the screen
    private static final float GLINT_PERIOD = 52;
    private static final float GLINT_SHARE  = 0.09F;
    private static final float GLINT_HALF   = 0.4F * PIXEL;
    private static final float GLINT_ALPHA  = 0.9F;
    private static final float GLINT_WHITEN = 0.6F;
    // Sparkles on the strokes: each rune may light one every step, for one step
    private static final float SPARKLE_STEP   = 2;
    private static final float SPARKLE_CHANCE = 0.3F;
    private static final float SPARKLE_ARM    = 2.5F * PIXEL;
    private static final float SPARKLE_HALF   = 0.5F * PIXEL;
    private static final float SPARKLE_ALPHA  = 0.95F;

    // Lines: the glyphs' rims, the border round each rune and the edges' rails, drawn as geometry at least a screen pixel wide so they stay straight
    private static final float LINE_LIFT     = 0.0024F;
    private static final float RIM_HALF      = 0.25F * PIXEL;
    private static final int   RIM_ALPHA     = 0xD0;
    private static final float RIM_WHITEN    = 0.3F;
    private static final float OUTLINE_HALF  = 0.25F * PIXEL;
    private static final int   OUTLINE_ALPHA = 0xC0;
    private static final float OUTLINE_WHITEN = 0.2F;
    private static final float RAIL_HALF     = 0.5F * PIXEL;
    private static final float RAIL_ALPHA    = 0.85F;
    private static final float RAIL_WHITEN   = 0.55F;
    /** A line is never drawn thinner than this share of a screen pixel, or it breaks up as it shrinks with distance. */
    private static final float LINE_MIN_PIXELS = 1.1F;

    // Edges: a two-cord plait between two rails, all one repeating texture laid along the track
    private static final Identifier KNOT_TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/misc/rune_knot.png");
    /** Where a link bends square: a knot entered by its left side and left by its bottom, its rails along the outer two. */
    private static final Identifier CORNER_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/rune_knot_corner.png");
    /** Blocks one tile of the plait spans along the track: its sixteen pixels at the runes' sixty-four a block. */
    private static final float  KNOT_TILE     = 16 * PIXEL;
    private static final float  KNOT_SPEED    = 0.01F;
    private static final float  KNOT_ALPHA    = 0.95F;
    /** Share of white mixed into the edge's colour, so the cords read light against their dark ground. */
    private static final float  KNOT_WHITEN   = 0.25F;
    /** The longest piece an edge is drawn in. */
    private static final double PIECE         = 0.06;
    /** How far from a square bend the track is first cut, more than the channel's half width. */
    private static final double BEND_CLEAR    = EdgeTracks.CHANNEL_HALF * 1.5;
    // A glyph lighting as its complex fires: up quickly, held, then fading, its strokes in full colour and its rims flaring
    private static final float LIGHT_RISE   = 3;
    private static final float LIGHT_HOLD   = 10;
    private static final float LIGHT_FADE   = 30;
    private static final float LIT_ALPHA    = 0.95F;
    private static final float LIT_LIFT     = 0.0028F;
    private static final float FLARE_HALF   = 0.6F * PIXEL;
    private static final float FLARE_ALPHA  = 0.85F;
    /** A firing glyph's rims flare in its own colour, only a little whitened. */
    private static final float FLARE_WHITEN = 0.45F;
    // A soft halo of its colour round a lit glyph, so it reads as lit by day too
    private static final Identifier HALO_SPRITE = Identifier.fromNamespaceAndPath(MODID, "rune_halo");
    private static final float HALO_SCALE   = 1.5F;
    private static final float HALO_ALPHA   = 0.55F;
    private static final float HALO_LIFT    = 0.0026F;
    // A message running along an edge: a bright stretch of the plait, brightest at its head
    private static final float MESSAGE_LENGTH = 0.6F;
    private static final float MESSAGE_ALPHA  = 1;
    private static final float MESSAGE_LIFT   = 0.0032F;
    /** An edge whose runes have no element shades from and to this. */
    private static final int   EDGE_RGB       = 0x8A5CFF;

    // A keyed rune's item, in the far corner of its square
    private static final float  KEY_SCALE = 0.28F;
    private static final double KEY_INSET = 0.2;
    private static final double KEY_LIFT  = 0.01;

    // Ghosts
    private static final int   GHOST_TICKS       = 200;
    private static final int   GHOST_FADE        = 30;
    private static final float GHOST_ALPHA       = 0.85F;
    private static final float GHOST_WAVER       = 0.2F;
    private static final float GHOST_WAVER_SPEED = 0.25F;
    private static final int   REFUSED_RGB       = 0xFF5A4A;
    /** A refused ghost glows red under each rune, wider than the rune, so it still reads on stone in daylight. */
    private static final float REFUSED_GLOW_SCALE = 1.6F;
    private static final float REFUSED_GLOW_ALPHA = 0.7F;
    // A rune too spent to answer: sunk into its stone, its rims never glinting
    private static final int   DARK_RGB          = 0x241F2E;
    private static final float DARK_ALPHA        = 0.8F;
    private static final int   BLOOD_RGB         = 0x2A0E14;
    private static final float BLOOD_SOAK        = 0.82F;
    private static final int   BLOOD_SHEEN_RGB   = 0x8A1E30;
    private static final float TINT_WEIGHT       = 0.65F;
    // A rune just graved spreads as ink before it lights (GravingSpread): its painting cut into this many pieces a block while it spreads, the ink's
    // colour, and the glow of its front
    private static final int   SPREAD_PIECES     = 8;
    private static final int   INK_RGB           = 0x1A1420;
    private static final float SPREAD_FRONT_ALPHA = 0.9F;
    private static final float SPREAD_FRONT_LIFT = 0.0029F;
    /** Ticks a chunk must have been here before a complex new in it counts as just graved rather than sent with the chunk. */
    private static final int   GRAVED_AFTER_LOAD = 10;

    /** The complexes homed in each chunk the client has, by packed chunk, all of them together in {@link #laid}. */
    private static final Map<Long, List<LaidComplex>> BY_CHUNK = new HashMap<>();
    private static @Nullable ClientLevel seen;
    /** When each complex just graved appeared, while it spreads; complexes sent with their chunk show at once. */
    private static final Map<Integer, Long> SPREADING = new HashMap<>();
    /** When each chunk the client has came, so a complex new in it can be told from one sent with it. */
    private static final Map<Long, Long> CHUNK_CAME = new HashMap<>();
    private static List<LaidComplex> laid = List.of();
    private static Set<Integer>      dark = Set.of();
    private static Set<Integer>      inked = Set.of();
    /** Complexes firing now, by id, each node's firing with the tick it started at, oldest first. */
    private static final Map<Integer, List<Firing>> FIRINGS = new HashMap<>();
    /** Each complex's edge tracks, worked out once for the complex as it was sent. */
    private static final Map<LaidComplex, List<@Nullable List<LinePath.Point>>> TRACKS = new IdentityHashMap<>();
    private static @Nullable Shown ghost;

    private record Shown(LaidComplex complex, boolean refused, long since)
    {
    }

    private record Firing(LaidComplex complex, ComplexFiring firing, long since)
    {
    }

    private ComplexRender()
    {
    }

    /**
     * Complex ids start over in each level, so whatever was shown or firing is let go when the client changes level or leaves.
     */
    public static void register()
    {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> clear());
        // Disconnecting may be heard off the client thread, so the clearing waits for it
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ComplexRender::clear));
        EssenceReceivers.installClient(ComplexRender::fronts);
    }

    /**
     * Where the runes sent to the client take essence, for a relay's link preview: the block in front of each rune of every complex, as the server feeds
     * them. The client doesn't know which complexes run on charge, so it takes them all.
     */
    private static List<BlockPos> fronts(BlockPos origin, int range)
    {
        var found = new ArrayList<BlockPos>();
        var centre = Vec3.atCenterOf(origin);
        for (var complex : laid)
            for (var node : complex.nodes())
            {
                var face = node.faces().getFirst();
                var front = face.block().relative(face.facing());
                if (Vec3.atCenterOf(front).distanceTo(centre) <= range && !found.contains(front))
                    found.add(front);
            }
        return found;
    }

    private static void clear()
    {
        seen = null;
        BY_CHUNK.clear();
        SPREADING.clear();
        CHUNK_CAME.clear();
        laid = List.of();
        dark = Set.of();
        inked = Set.of();
        FIRINGS.clear();
        TRACKS.clear();
        ghost = null;
    }

    public static void receive(ComplexPayloads.Laid payload)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        follow(level);
        // Sent again with the chunk itself, so an update for a chunk not here yet can wait for it
        if (!level.getChunkSource().hasChunk(ChunkPos.getX(payload.chunk()), ChunkPos.getZ(payload.chunk())))
            return;
        var before = BY_CHUNK.getOrDefault(payload.chunk(), List.of()).stream().map(LaidComplex::id).collect(java.util.stream.Collectors.toSet());
        var came = CHUNK_CAME.get(payload.chunk());
        boolean graved = came != null && level.getGameTime() - came >= GRAVED_AFTER_LOAD;
        for (var complex : payload.complexes())
            if (graved && !before.contains(complex.id()))
                SPREADING.put(complex.id(), level.getGameTime());
        if (payload.complexes().isEmpty())
            BY_CHUNK.remove(payload.chunk());
        else
            BY_CHUNK.put(payload.chunk(), List.copyOf(payload.complexes()));
        relist();
    }

    /** The complexes this client knows of, from the chunks it has. */
    public static List<LaidComplex> shown()
    {
        return laid;
    }

    /** Forgets the complexes homed in a chunk the client let go. */
    public static void chunkUnloaded(ClientLevel level, long chunk)
    {
        follow(level);
        CHUNK_CAME.remove(chunk);
        if (BY_CHUNK.remove(chunk) != null)
            relist();
    }

    /** Notes when a chunk came, so complexes sent with it show at once while those graved later spread. */
    public static void chunkLoaded(ClientLevel level, long chunk)
    {
        follow(level);
        CHUNK_CAME.put(chunk, level.getGameTime());
    }

    /** Starts afresh in a new level, whose chunks bring their own complexes. */
    private static void follow(ClientLevel level)
    {
        if (seen == level)
            return;
        seen = level;
        BY_CHUNK.clear();
        SPREADING.clear();
        CHUNK_CAME.clear();
        relist();
    }

    private static void relist()
    {
        var all = new ArrayList<LaidComplex>();
        BY_CHUNK.values().forEach(all::addAll);
        laid = List.copyOf(all);
        TRACKS.clear();
        var current = new HashMap<Integer, LaidComplex>();
        for (var complex : laid)
            current.put(complex.id(), complex);
        // A firing outlives a resend only while its complex is sent unchanged, since it was worked out on that complex's nodes and edges
        FIRINGS.entrySet().removeIf(entry ->
        {
            var complex = current.get(entry.getKey());
            entry.getValue().removeIf(firing -> !firing.complex().equals(complex));
            return entry.getValue().isEmpty();
        });
        SPREADING.keySet().removeIf(id -> !current.containsKey(id));
    }

    public static void receive(ComplexPayloads.Look payload)
    {
        dark = Set.copyOf(payload.dark());
        inked = Set.copyOf(payload.inked());
    }

    public static void receive(ComplexPayloads.Fire payload)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        for (var complex : laid)
            if (complex.id() == payload.complex() && payload.node() < complex.nodes().size())
            {
                var firing = ComplexFiring.of(complex, TRACKS.computeIfAbsent(complex, EdgeTracks::of), payload.node(), payload.entry(), payload.onward());
                FIRINGS.computeIfAbsent(complex.id(), id -> new ArrayList<>()).add(new Firing(complex, firing, level.getGameTime()));
            }
    }

    public static void receive(ComplexPayloads.Ghost payload)
    {
        var level = Minecraft.getInstance().level;
        if (ghost != null)
            TRACKS.remove(ghost.complex());
        ghost = level == null ? null : new Shown(payload.complex(), payload.refused(), level.getGameTime());
    }

    /**
     * Takes the ghost away at once, as when a rehearsal ends or looks at nothing, but only while it is still the one that was shown: a ghost a face rune or a
     * complex being graved has put up since stays.
     */
    public static void forgetGhost(LaidComplex shown)
    {
        if (ghost == null || ghost.complex() != shown)
            return;
        TRACKS.remove(ghost.complex());
        ghost = null;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;
        follow(minecraft.level);
        if (laid.isEmpty() && ghost == null)
            return;
        var levelState = context.levelState();
        float time = GameClock.looping(levelState.gameTime, levelState.worldPartialTicks);
        var camera = levelState.cameraRenderState.pos;
        var collector = context.submitNodeCollector();
        var poseStack = context.poseStack();

        var frame = new Frame(collector, poseStack, camera, time);
        for (var firings : FIRINGS.values())
            firings.removeIf(firing -> levelState.gameTime - firing.since() > firing.firing().end() + LIGHT_RISE + LIGHT_HOLD + LIGHT_FADE + 20
                    || levelState.gameTime < firing.since() - 20);
        FIRINGS.values().removeIf(List::isEmpty);
        for (var complex : laid)
            if (near(complex, camera))
            {
                var firings = FIRINGS.get(complex.id());
                boolean spent = dark.contains(complex.id());
                ComplexFiring firing = null;
                float age = 0;
                if (firings != null)
                {
                    long first = firings.getFirst().since();
                    age = levelState.gameTime - first + levelState.worldPartialTicks;
                    if (firings.size() == 1)
                        firing = firings.getFirst().firing();
                    else
                    {
                        var starts = new float[firings.size()];
                        for (int i = 0; i < starts.length; i++)
                            starts[i] = firings.get(i).since() - first;
                        firing = ComplexFiring.merge(firings.stream().map(Firing::firing).toList(), starts, age);
                    }
                }
                int tint = spent ? DARK_RGB : inked.contains(complex.id()) ? BLOOD_RGB : -1;
                frame.draw(complex, spent ? DARK_ALPHA : 1, tint, firing, age, spent, spread(complex, levelState.gameTime, levelState.worldPartialTicks));
            }

        var shown = ghost;
        if (shown != null)
        {
            float age = levelState.gameTime - shown.since() + levelState.worldPartialTicks;
            if (age > GHOST_TICKS || age < -20)
            {
                TRACKS.remove(shown.complex());
                ghost = null;
            }
            else
            {
                float alpha = GHOST_ALPHA * (1 - GHOST_WAVER + GHOST_WAVER * Mth.sin(time * GHOST_WAVER_SPEED)) * Math.min(1, (GHOST_TICKS - age) / GHOST_FADE);
                frame.draw(shown.complex(), alpha, shown.refused() ? REFUSED_RGB : -1, null, 0, false, null);
                if (shown.refused())
                    frame.glow(shown.complex(), alpha * REFUSED_GLOW_ALPHA, REFUSED_RGB);
            }
        }
        var items = minecraft.getItemModelResolver();
        for (var complex : laid)
            if (near(complex, camera))
                keys(complex, collector, poseStack, camera, minecraft.level, items);
        frame.submit();
    }

    /**
     * Draws the complexes of a research scene, whose pose already stands in the scene's blocks, just as the world draws laid ones: the scene's ghosts
     * waver as a tablet's do, a complex being laid spreads, and each act it is shown making lights it.
     */
    public static void submitStaged(PoseStack poseStack, SubmitNodeCollector collector, List<SceneFrame.ShownComplex> shown, float time)
    {
        if (shown.isEmpty())
            return;
        var minecraft = Minecraft.getInstance();
        var frame = new Frame(collector, poseStack, Vec3.ZERO, time, 0);
        for (var staged : shown)
        {
            var complex = staged.complex();
            ComplexFiring firing = null;
            float age = 0;
            if (!staged.firings().isEmpty())
            {
                var tracks = TRACKS.computeIfAbsent(complex, EdgeTracks::of);
                var acts = staged.firings();
                age = (float) acts.stream().mapToDouble(SceneFrame.ShownFiring::age).max().orElse(0);
                var each = acts.stream().map(act -> ComplexFiring.of(complex, tracks, act.node(), -1, true)).toList();
                if (each.size() == 1)
                    firing = each.getFirst();
                else
                {
                    var starts = new float[each.size()];
                    for (int i = 0; i < starts.length; i++)
                        starts[i] = age - acts.get(i).age();
                    firing = ComplexFiring.merge(each, starts, age);
                }
            }
            frame.draw(complex, staged.alpha(), -1, firing, age, false, staged.spread());
            if (!staged.ghost() && staged.spread() == null)
                keys(complex, collector, poseStack, Vec3.ZERO, minecraft.level, minecraft.getItemModelResolver());
        }
        frame.submit();
    }

    /**
     * The item each keyed rune is keyed to, small and flat in the far corner of its square so the glyphs stay clear.
     */
    private static void keys(LaidComplex complex, SubmitNodeCollector collector, PoseStack poseStack, Vec3 camera, ClientLevel level, ItemModelResolver items)
    {
        for (var node : complex.nodes())
        {
            var key = node.key();
            if (key == null)
                continue;
            var item = BuiltInRegistries.ITEM.getValue(key);
            if (item == Items.AIR)
                continue;
            var square = NodeSquare.of(node);
            var facing = square.normal();
            double reach = node.span() - KEY_INSET;
            var at = square.corner().add(square.across().add(square.down()).scale(reach)).add(vector(facing, KEY_LIFT));
            var shown = new ItemStackRenderState();
            items.updateForTopItem(shown, new ItemStack(item), ItemDisplayContext.FIXED, level, null, key.hashCode());
            poseStack.pushPose();
            poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            // The item lies in its own plane facing south; turned to face out of the rune's face
            poseStack.rotate(facing.getRotation());
            poseStack.rotateDegrees(Axis.XP, -90);
            poseStack.scale(KEY_SCALE, KEY_SCALE, KEY_SCALE);
            shown.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    /**
     * How far each rune of a complex just graved has spread, or null once it has. The tick it is done, it lights as a firing does, from its first rune on.
     */
    private static float @Nullable [] spread(LaidComplex complex, long gameTime, float partialTicks)
    {
        var since = SPREADING.get(complex.id());
        if (since == null)
            return null;
        float age = gameTime - since + partialTicks;
        if (age >= GravingSpread.done(complex.nodes().size()))
        {
            SPREADING.remove(complex.id());
            var firing = ComplexFiring.of(complex, TRACKS.computeIfAbsent(complex, EdgeTracks::of), 0, -1, true);
            FIRINGS.computeIfAbsent(complex.id(), id -> new ArrayList<>()).add(new Firing(complex, firing, gameTime));
            return null;
        }
        var progress = new float[complex.nodes().size()];
        for (int node = 0; node < progress.length; node++)
            progress[node] = GravingSpread.progress(node, Math.max(0, age));
        return progress;
    }

    private static boolean near(LaidComplex complex, Vec3 camera)
    {
        return !complex.nodes().isEmpty() && Vec3.atCenterOf(complex.nodes().getFirst().faces().getFirst().block()).distanceToSqr(camera) < RANGE * RANGE;
    }

    /** The colour a rune lends its edges: its element's, or the plain edge colour. */
    private static int rgb(Rune rune)
    {
        return rune.single(GlyphRole.ELEMENT).map(GravingScreen::rgb).orElse(EDGE_RGB);
    }

    private static TextureAtlasSprite haloSprite()
    {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(HALO_SPRITE);
    }

    private static int litTint(int tint)
    {
        return tint == BLOOD_RGB ? -1 : tint;
    }

    private static int tinted(int rgb, int tint)
    {
        return tint < 0 ? rgb : ARGB.srgbLerp(tint == BLOOD_RGB ? BLOOD_SOAK : TINT_WEIGHT, 0xFF000000 | rgb, 0xFF000000 | tint) & 0xFFFFFF;
    }

    private static int hash(int a, int b)
    {
        int hash = a * 73856093 ^ b * 19349663;
        hash ^= hash >>> 13;
        hash *= 0x5bd1e995;
        hash ^= hash >>> 15;
        return hash;
    }

    private static final class Frame
    {
        final Quads lines          = new Quads();
        final Quads knots          = new Quads();
        final Quads corners        = new Quads();
        final Quads messages       = new Quads();
        final Quads halos          = new Quads();
        final Quads messageCorners = new Quads();
        final Quads light = new Quads();

        private final SubmitNodeCollector collector;
        private final PoseStack           poseStack;
        private final Vec3                camera;
        private final float               time;

        /** Blocks a screen pixel spans at one block from the camera. */
        private final float pixelAngle;

        Frame(SubmitNodeCollector collector, PoseStack poseStack, Vec3 camera, float time)
        {
            this(collector, poseStack, camera, time, worldPixelAngle());
        }

        /**
         * @param pixelAngle blocks a screen pixel spans at one block from the camera, 0 where nothing is far enough away to thin out, as in a scene
         */
        Frame(SubmitNodeCollector collector, PoseStack poseStack, Vec3 camera, float time, float pixelAngle)
        {
            this.pixelAngle = pixelAngle;
            this.collector = collector;
            this.poseStack = poseStack;
            this.camera = camera;
            this.time = time;
        }

        private static float worldPixelAngle()
        {
            var minecraft = Minecraft.getInstance();
            return (float) (2 * Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2) / Math.max(1, minecraft.getWindow().getHeight()));
        }

        /** Hands everything gathered over to the collector, each kind under its own texture. */
        void submit()
        {
            knots.submit(collector, poseStack, VoidHeartRenderTypes.tint(KNOT_TEXTURE));
            lines.submit(collector, poseStack, VoidHeartRenderTypes.tint(FaceRuneTextures.softLine()));
            corners.submit(collector, poseStack, VoidHeartRenderTypes.tint(CORNER_TEXTURE));
            light.submit(collector, poseStack, VoidHeartRenderTypes.radiant(FaceRuneTextures.white()));
            messages.submit(collector, poseStack, VoidHeartRenderTypes.radiant(KNOT_TEXTURE));
            halos.submit(collector, poseStack, VoidHeartRenderTypes.radiant(TextureAtlas.LOCATION_PARTICLES));
            messageCorners.submit(collector, poseStack, VoidHeartRenderTypes.radiant(CORNER_TEXTURE));
        }

        /**
         * @param firing how the complex is firing, if it is
         * @param age    ticks since it started firing
         */
        /**
         * @param spread how far each rune has spread since it was graved, or null once all have
         */
        void draw(LaidComplex complex, float alpha, int tint, @Nullable ComplexFiring firing, float age, boolean spent, float @Nullable [] spread)
        {
            var squares = complex.nodes().stream().map(NodeSquare::of).toList();
            var tracks = TRACKS.computeIfAbsent(complex, EdgeTracks::of);
            for (int index = 0; index < complex.lines().size(); index++)
            {
                var line = complex.lines().get(index);
                if (line.from() < 0 || line.to() < 0)
                    continue;
                // An edge is drawn in as the runes it joins finish spreading
                float shown = spread == null ? 1 : Math.min(spread[line.from()], spread[line.to()]);
                if (shown <= 0)
                    continue;
                edge(complex, line, tracks.get(index), alpha * shown * shown, spread == null ? tint : INK_RGB,
                        firing == null || Float.isNaN(firing.sent()[index]) ? Float.NaN : (age - firing.sent()[index]) * ComplexFiring.MESSAGE_SPEED);
            }
            for (int node = 0; node < complex.nodes().size(); node++)
            {
                int seed = complex.id() * 131 + node;
                if (spread != null)
                    spreading(complex.nodes().get(node), squares.get(node), seed, alpha, spread[node]);
                else
                    rune(complex.nodes().get(node), squares.get(node), seed, alpha, tint, firing == null ? null : firing.glyphs()[node], age, spent);
            }
        }

        /**
         * A rune still spreading: its painting in ink, cut into pieces each as inked as the spread has reached, with the spreading front glowing in its
         * element's colour. Its rims and glints come once it has spread and lit.
         */
        private void spreading(LaidComplex.Node node, NodeSquare square, int seed, float alpha, float progress)
        {
            if (progress <= 0)
                return;
            var graved = FaceRuneTextures.of(node.rune(), node.span());
            int span = node.span();
            double pad = FaceRuneImage.PAD / (double) (FaceRuneImage.PIXELS * FaceRuneImage.FINE);
            double whole = span + 2 * pad;
            int pieces = SPREAD_PIECES * span;
            var origin = square.corner().subtract(square.across().scale(pad)).subtract(square.down().scale(pad));
            var lift = vector(square.normal(), RUNE_LIFT);
            var frontLift = vector(square.normal(), SPREAD_FRONT_LIFT);
            int elementRgb = rgb(node.rune());
            var inked = new ArrayList<Vector3f[]>();
            var colors = new IntArrayList();
            var uvs = new FloatArrayList();
            for (int i = 0; i < pieces; i++)
                for (int j = 0; j < pieces; j++)
                {
                    float u0 = i / (float) pieces, v0 = j / (float) pieces, u1 = (i + 1) / (float) pieces, v1 = (j + 1) / (float) pieces;
                    float ink = GravingSpread.inked((u0 + u1) / 2, (v0 + v1) / 2, progress, seed);
                    if (ink <= 0)
                        continue;
                    var a = origin.add(square.across().scale(u0 * whole)).add(square.down().scale(v0 * whole));
                    var b = origin.add(square.across().scale(u0 * whole)).add(square.down().scale(v1 * whole));
                    var c = origin.add(square.across().scale(u1 * whole)).add(square.down().scale(v1 * whole));
                    var d = origin.add(square.across().scale(u1 * whole)).add(square.down().scale(v0 * whole));
                    inked.add(new Vector3f[] { relative(a.add(lift)), relative(b.add(lift)), relative(c.add(lift)), relative(d.add(lift)) });
                    colors.add(ARGB.color(Mth.floor(255 * alpha * ink), tinted(0xFFFFFF, INK_RGB)));
                    uvs.add(u0);
                    uvs.add(v0);
                    uvs.add(u1);
                    uvs.add(v1);
                    float glow = GravingSpread.front(ink);
                    if (glow > 0)
                    {
                        var side = relative(square.down(), Vec3.ZERO);
                        var start = relative(a.add(square.down().scale((v1 - v0) * whole / 2)).add(frontLift));
                        var end = relative(d.add(square.down().scale((v1 - v0) * whole / 2)).add(frontLift));
                        float half = (float) ((v1 - v0) * whole / 2);
                        int color = ARGB.color(Mth.floor(255 * SPREAD_FRONT_ALPHA * glow * alpha), elementRgb);
                        light.strip(start, end, side, side, half, half, color, color);
                    }
                }
            if (inked.isEmpty())
                return;
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.tint(graved.texture()), (pose, buffer) ->
            {
                for (int q = 0; q < inked.size(); q++)
                {
                    var quad = inked.get(q);
                    int shade = colors.getInt(q);
                    float u0 = uvs.getFloat(q * 4), v0 = uvs.getFloat(q * 4 + 1), u1 = uvs.getFloat(q * 4 + 2), v1 = uvs.getFloat(q * 4 + 3);
                    vertex(pose, buffer, quad[0], u0, v0, shade);
                    vertex(pose, buffer, quad[1], u0, v1, shade);
                    vertex(pose, buffer, quad[2], u1, v1, shade);
                    vertex(pose, buffer, quad[3], u1, v0, shade);
                }
            });
        }

        /** A soft glow of one colour under each rune of a complex, as a halo behind a lit glyph. */
        void glow(LaidComplex complex, float alpha, int rgb)
        {
            for (var node : complex.nodes())
            {
                var square = NodeSquare.of(node);
                double middle = node.rune().slate().grid() / 2.0;
                float extent = (float) (node.span() * REFUSED_GLOW_SCALE / 2);
                halos.sprite(relative(square.at(middle, middle).add(vector(square.normal(), HALO_LIFT))), relative(square.across(), Vec3.ZERO),
                        relative(square.down(), Vec3.ZERO), extent, haloSprite(), ARGB.color(Mth.floor(255 * alpha), rgb));
            }
        }

        /** How brightly a glyph that lit at {@code at} shows {@code age} ticks into the firing. */
        private static float lit(float at, float age)
        {
            if (Float.isNaN(at) || age < at)
                return 0;
            float t = age - at;
            if (t < LIGHT_RISE)
                return t / LIGHT_RISE;
            if (t < LIGHT_RISE + LIGHT_HOLD)
                return 1;
            return Math.max(0, 1 - (t - LIGHT_RISE - LIGHT_HOLD) / LIGHT_FADE);
        }

        private void rune(LaidComplex.Node node, NodeSquare square, int seed, float alpha, int tint, float @Nullable [] litAt, float age, boolean spent)
        {
            var graved = FaceRuneTextures.of(node.rune(), node.span());
            int span = node.span();
            // The painting reaches a little past the rune's faces, for its outer border
            double pad = FaceRuneImage.PAD / (double) (FaceRuneImage.PIXELS * FaceRuneImage.FINE);
            var corner = relative(square.corner().add(vector(square.normal(), RUNE_LIFT)).subtract(square.across().scale(pad)).subtract(square.down().scale(pad)));
            var across = relative(square.across().scale(span + 2 * pad), Vec3.ZERO);
            var down = relative(square.down().scale(span + 2 * pad), Vec3.ZERO);
            int color = ARGB.color(Mth.floor(255 * alpha), tint < 0 ? 0xFFFFFF : tinted(0xFFFFFF, tint));
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.tint(graved.texture()), (pose, buffer) ->
            {
                vertex(pose, buffer, corner, 0, 0, color);
                vertex(pose, buffer, new Vector3f(corner).add(down), 0, 1, color);
                vertex(pose, buffer, new Vector3f(corner).add(across).add(down), 1, 1, color);
                vertex(pose, buffer, new Vector3f(corner).add(across), 1, 0, color);
            });

            var normal = vector(square.normal());
            var rims = graved.rims();
            for (var rim : rims)
                loop(square, rim.loop(), RIM_HALF, ARGB.color(Mth.floor(RIM_ALPHA * alpha), tinted(ARGB.srgbLerp(RIM_WHITEN, 0xFF000000 | rim.rgb(), 0xFFFFFFFF) & 0xFFFFFF, tint)));
            int outline = ARGB.color(Mth.floor(OUTLINE_ALPHA * alpha), tinted(ARGB.srgbLerp(OUTLINE_WHITEN, 0xFF000000 | graved.outlineRgb(), 0xFFFFFFFF) & 0xFFFFFF, tint));
            for (var loop : graved.outline())
                loop(square, loop, OUTLINE_HALF, outline);
            for (int g = 0; g < rims.size(); g++)
            {
                var rim = rims.get(g);
                // The glint, a short bright stretch going round the rim
                float phase = ((time + rim.seed()) % GLINT_PERIOD) / GLINT_PERIOD;
                double head = phase * rim.length();
                double half = GLINT_SHARE * rim.length() / 2;
                if (!spent)
                    rimStrip(square, rim, head - half, head + half, normal, GLINT_HALF, GLINT_ALPHA * alpha, tint == BLOOD_RGB ? BLOOD_SHEEN_RGB : tint, true, GLINT_WHITEN);
                float flare = litAt == null ? 0 : lit(litAt[g], age);
                if (flare > 0)
                    rimStrip(square, rim, 0, rim.length(), normal, FLARE_HALF, FLARE_ALPHA * flare * alpha, litTint(tint), false, FLARE_WHITEN);
            }

            // Glyphs lit by a firing: their cells of the lit painting, added over the rune
            if (litAt != null)
            {
                var placements = node.rune().placements();
                var cells = new ArrayList<Vector3f[]>();
                var colors = new IntArrayList();
                var uvs = new FloatArrayList();
                double whole = span + 2 * pad;
                for (int g = 0; g < placements.size() && g < litAt.length; g++)
                {
                    float shine = lit(litAt[g], age);
                    if (shine <= 0)
                        continue;
                    var middle = EdgeTracks.middle(placements.get(g).cells());
                    var shape = placements.get(g).shape();
                    float extent = (float) (Math.max(shape.width(), shape.height()) * NodeSquare.CELL * HALO_SCALE / 2);
                    int haloRgb = tinted(GravingScreen.rgb(placements.get(g).glyph()), litTint(tint));
                    halos.sprite(relative(square.at(middle.x(), middle.y()).add(vector(square.normal(), HALO_LIFT))), relative(square.across(), Vec3.ZERO),
                            relative(square.down(), Vec3.ZERO), extent, haloSprite(), ARGB.color(Mth.floor(255 * HALO_ALPHA * shine * alpha), haloRgb));
                    for (var cell : placements.get(g).cells())
                    {
                        var lift = vector(square.normal(), LIT_LIFT);
                        cells.add(new Vector3f[] { relative(square.at(cell.x(), cell.y()).add(lift)), relative(square.at(cell.x(), cell.y() + 1).add(lift)),
                                relative(square.at(cell.x() + 1, cell.y() + 1).add(lift)), relative(square.at(cell.x() + 1, cell.y()).add(lift)) });
                        colors.add(ARGB.color(Mth.floor(255 * LIT_ALPHA * shine * alpha), 0xFFFFFF));
                        double margin = square.margin();
                        uvs.add((float) ((pad + margin + cell.x() * NodeSquare.CELL) / whole));
                        uvs.add((float) ((pad + margin + cell.y() * NodeSquare.CELL) / whole));
                        uvs.add((float) ((pad + margin + (cell.x() + 1) * NodeSquare.CELL) / whole));
                        uvs.add((float) ((pad + margin + (cell.y() + 1) * NodeSquare.CELL) / whole));
                    }
                }
                if (!cells.isEmpty())
                    collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.radiant(graved.lit()), (pose, buffer) ->
                    {
                        for (int c = 0; c < cells.size(); c++)
                        {
                            var quad = cells.get(c);
                            int shade = colors.getInt(c);
                            float u0 = uvs.getFloat(c * 4), v0 = uvs.getFloat(c * 4 + 1), u1 = uvs.getFloat(c * 4 + 2), v1 = uvs.getFloat(c * 4 + 3);
                            vertex(pose, buffer, quad[0], u0, v0, shade);
                            vertex(pose, buffer, quad[1], u0, v1, shade);
                            vertex(pose, buffer, quad[2], u1, v1, shade);
                            vertex(pose, buffer, quad[3], u1, v0, shade);
                        }
                    });
            }

            // A sparkle catching on a stroke
            var strokes = graved.strokes();
            int step = Mth.floor(time / SPARKLE_STEP);
            int roll = hash(seed, step);
            if (!spent && !strokes.isEmpty() && (roll & 0xFFFF) < SPARKLE_CHANCE * 0x10000)
            {
                var stroke = strokes.get(Math.floorMod(roll >>> 16, strokes.size()));
                double u = (stroke.x() - FaceRuneImage.PAD) / (double) (FaceRuneImage.PIXELS * FaceRuneImage.FINE);
                double v = (stroke.y() - FaceRuneImage.PAD) / (double) (FaceRuneImage.PIXELS * FaceRuneImage.FINE);
                var at = relative(square.corner().add(square.across().scale(u)).add(square.down().scale(v)).add(vector(square.normal(), GLINT_LIFT)));
                int sparkle = ARGB.color(Mth.floor(255 * SPARKLE_ALPHA * alpha), tinted(ARGB.srgbLerp(0.7F, 0xFF000000 | stroke.rgb(), 0xFFFFFFFF) & 0xFFFFFF, tint));
                var a = relative(square.across(), Vec3.ZERO);
                var d = relative(square.down(), Vec3.ZERO);
                light.cross(at, a, d, SPARKLE_ARM, SPARKLE_HALF, sparkle);
            }
        }

        /** A closed loop on a rune's slate, in cells, as a line. */
        private void loop(NodeSquare square, List<PieceOutline.Point> loop, float half, int color)
        {
            var lift = vector(square.normal(), LINE_LIFT);
            var normal = vector(square.normal());
            for (int i = 0; i < loop.size(); i++)
            {
                var a = loop.get(i);
                var b = loop.get((i + 1) % loop.size());
                line(relative(square.at(a.x(), a.y()).add(lift)), relative(square.at(b.x(), b.y()).add(lift)), normal, half, color, color, true);
            }
        }

        /**
         * A straight line lying on a face, at least {@link #LINE_MIN_PIXELS} of a screen pixel wide wherever it is. With {@code closing} it runs past each
         * end by its half width, so lines meeting square at a corner close it.
         */
        private void line(Vector3f start, Vector3f end, Vector3f normal, float half, int startColor, int endColor, boolean closing)
        {
            var direction = new Vector3f(end).sub(start);
            if (direction.lengthSquared() < 1e-12F)
                return;
            direction.normalize();
            var side = new Vector3f(normal).cross(direction).normalize();
            // Drawn twice as wide with soft edges: the opaque middle is the line, the fading edges blend it into what lies behind
            float startHalf = Math.max(half, start.length() * pixelAngle * LINE_MIN_PIXELS / 2) / (float) FaceRuneTextures.SOFT_CORE;
            float endHalf = Math.max(half, end.length() * pixelAngle * LINE_MIN_PIXELS / 2) / (float) FaceRuneTextures.SOFT_CORE;
            float startRun = closing ? startHalf * (float) FaceRuneTextures.SOFT_CORE : 0;
            float endRun = closing ? endHalf * (float) FaceRuneTextures.SOFT_CORE : 0;
            lines.across(new Vector3f(direction).mul(-startRun).add(start), new Vector3f(direction).mul(endRun).add(end), side, startHalf, endHalf, startColor,
                    endColor);
        }

        /** Lights the rim from one distance round it to another, brightest in the middle when {@code peaked}. */
        private void rimStrip(NodeSquare square, FaceRuneTextures.Rim rim, double from, double to, Vector3f normal, float half, float alpha, int tint, boolean peaked,
                              float whiten)
        {
            int pieces = Math.max(2, (int) Math.ceil((to - from) * 8));
            int rgb = tinted(ARGB.srgbLerp(whiten, 0xFF000000 | rim.rgb(), 0xFFFFFFFF) & 0xFFFFFF, tint);
            for (int i = 0; i < pieces; i++)
            {
                double s0 = from + (to - from) * i / pieces;
                double s1 = from + (to - from) * (i + 1) / pieces;
                var p0 = PieceOutline.along(rim.loop(), s0);
                var p1 = PieceOutline.along(rim.loop(), s1);
                // Round a corner and the straight line between the ends falls short of the way travelled round the rim
                if (p0.distance(p1) < (s1 - s0) * 0.99 - 1e-6)
                {
                    // Cut the piece at the corner it rounds, so the strip keeps to the rim
                    var corner = corner(rim.loop(), s0, s1);
                    if (corner != null)
                    {
                        segment(square, p0, corner, normal, half, glint(s0, from, to, peaked) * alpha, rgb);
                        segment(square, corner, p1, normal, half, glint(s1, from, to, peaked) * alpha, rgb);
                        continue;
                    }
                }
                segment(square, p0, p1, normal, half, glint((s0 + s1) / 2, from, to, peaked) * alpha, rgb);
            }
        }

        private static float glint(double s, double from, double to, boolean peaked)
        {
            if (!peaked)
                return 1;
            double middle = (from + to) / 2;
            return (float) Math.max(0, 1 - Math.abs(s - middle) / ((to - from) / 2));
        }

        private static PieceOutline.@Nullable Point corner(List<PieceOutline.Point> loop, double s0, double s1)
        {
            double total = PieceOutline.length(loop);
            double at = 0;
            for (var point : loop)
            {
                for (double lap = -total; lap <= total; lap += total)
                    if (at + lap > s0 && at + lap < s1)
                        return point;
                at += point.distance(loop.get((loop.indexOf(point) + 1) % loop.size()));
            }
            return null;
        }

        private void segment(NodeSquare square, PieceOutline.Point a, PieceOutline.Point b, Vector3f normal, float half, float alpha, int rgb)
        {
            if (alpha <= 0.004F)
                return;
            var start = relative(square.at(a.x(), a.y()).add(square.normal().getUnitVec3().scale(GLINT_LIFT)));
            var end = relative(square.at(b.x(), b.y()).add(square.normal().getUnitVec3().scale(GLINT_LIFT)));
            var side = new Vector3f(normal).cross(new Vector3f(end).sub(start));
            if (side.lengthSquared() < 1e-12F)
                return;
            side.normalize();
            // Run a little past each end, so pieces meet at corners without a notch
            var along = new Vector3f(end).sub(start).normalize().mul(half);
            int color = ARGB.color(Mth.floor(255 * Math.min(1, alpha)), rgb);
            light.strip(new Vector3f(start).sub(along), new Vector3f(end).add(along), side, side, half, half, color, color);
        }

        /**
         * One edge: a plait from the rim of the rune it leaves to the rim of the rune it feeds.
         *
         * @param message how far along its track the head of a message from the firing has run, or NaN if none has left
         */
        private void edge(LaidComplex complex, LaidComplex.Line line, @Nullable List<LinePath.Point> course, float alpha, int tint, float message)
        {
            if (course == null || course.size() < 2)
                return;
            course = pieces(course);
            var from = complex.nodes().get(line.from());
            var to = complex.nodes().get(line.to());

            int n = course.size();
            var points = new Vector3f[n];
            var normals = new Vector3f[n];
            var along = new float[n];
            for (int i = 0; i < n; i++)
            {
                points[i] = relative(course.get(i).at());
                normals[i] = vector(course.get(i).normal());
                along[i] = i == 0 ? 0 : along[i - 1] + points[i].distance(points[i - 1]);
            }
            float length = along[n - 1];
            // Where the track bends square on a face, the plait stops a channel's half width short on both sides and a corner knot fills the square between
            var bent = new boolean[n];
            for (int i = 0; i < n; i++)
                bent[i] = bends(course, i);
            float half = (float) EdgeTracks.CHANNEL_HALF;

            int fromRgb = tinted(rgb(from.rune()), tint);
            int toRgb = tinted(rgb(to.rune()), tint);

            // The plait along each straight piece, square at both ends against each rim and drifting toward the rune it feeds
            float drift = time * KNOT_SPEED;
            for (int i = 0; i < n - 1; i++)
            {
                var direction = new Vector3f(points[i + 1]).sub(points[i]);
                if (direction.lengthSquared() < 1e-10F)
                    continue;
                direction.normalize();
                var normal = normals[i + 1];
                var side = new Vector3f(normal).cross(direction).normalize();
                var lift = new Vector3f(normal).mul(KNOT_LIFT);
                float s0 = along[i] + (bent[i] ? half : 0);
                float s1 = along[i + 1] - (bent[i + 1] ? half : 0);
                var start = new Vector3f(direction).mul(bent[i] ? half : 0).add(points[i]).add(lift);
                var end = new Vector3f(direction).mul(bent[i + 1] ? -half : 0).add(points[i + 1]).add(lift);
                knots.ribbon(start, end, side, side, half, (s0 - drift) / KNOT_TILE, (s1 - drift) / KNOT_TILE,
                        edgeColor(s0, length, fromRgb, toRgb, KNOT_ALPHA * alpha), edgeColor(s1, length, fromRgb, toRgb, KNOT_ALPHA * alpha));
            }
            for (int i = 1; i < n - 1; i++)
            {
                if (!bent[i])
                    continue;
                var in = new Vector3f(points[i]).sub(points[i - 1]).normalize();
                var out = new Vector3f(points[i + 1]).sub(points[i]).normalize();
                var lift = new Vector3f(normals[i]).mul(KNOT_LIFT);
                corners.corner(new Vector3f(points[i]).add(lift), in, out, half, edgeColor(along[i], length, fromRgb, toRgb, KNOT_ALPHA * alpha));
            }

            // The rails either side of the plait, mitred round its square bends
            for (int rail = -1; rail <= 1; rail += 2)
            {
                float offset = rail * (half - RAIL_HALF);
                Vector3f previous = null;
                for (int i = 0; i < n; i++)
                {
                    var point = railPoint(points, normals, i, offset).add(new Vector3f(normals[i]).mul(LINE_LIFT));
                    if (previous != null && previous.distanceSquared(point) > 1e-10F)
                    {
                        var normal = normals[i];
                        line(previous, point, normal, RAIL_HALF, railColor(along[i - 1], length, fromRgb, toRgb, alpha), railColor(along[i], length, fromRgb, toRgb, alpha),
                                false);
                    }
                    previous = point;
                }
            }

            // A message running down the edge: the plait glowing over a short stretch behind its head
            if (Float.isNaN(message) || message < 0 || message - MESSAGE_LENGTH > length)
                return;
            float tail = message - MESSAGE_LENGTH;
            for (int i = 0; i < n - 1; i++)
            {
                var direction = new Vector3f(points[i + 1]).sub(points[i]);
                if (direction.lengthSquared() < 1e-10F)
                    continue;
                direction.normalize();
                float s0 = Math.max(along[i] + (bent[i] ? half : 0), tail);
                float s1 = Math.min(along[i + 1] - (bent[i + 1] ? half : 0), message);
                if (s1 <= s0)
                    continue;
                var normal = normals[i + 1];
                var side = new Vector3f(normal).cross(direction).normalize();
                var lift = new Vector3f(normal).mul(MESSAGE_LIFT);
                var start = new Vector3f(direction).mul(s0 - along[i]).add(points[i]).add(lift);
                var end = new Vector3f(direction).mul(s1 - along[i]).add(points[i]).add(lift);
                messages.ribbon(start, end, side, side, half, (s0 - drift) / KNOT_TILE, (s1 - drift) / KNOT_TILE,
                        messageColor(s0, tail, length, fromRgb, toRgb, alpha), messageColor(s1, tail, length, fromRgb, toRgb, alpha));
            }
            for (int i = 1; i < n - 1; i++)
                if (bent[i] && along[i] >= tail && along[i] <= message)
                {
                    var in = new Vector3f(points[i]).sub(points[i - 1]).normalize();
                    var out = new Vector3f(points[i + 1]).sub(points[i]).normalize();
                    messageCorners.corner(new Vector3f(points[i]).add(new Vector3f(normals[i]).mul(MESSAGE_LIFT)), in, out, half,
                            messageColor(along[i], tail, length, fromRgb, toRgb, alpha));
                }
        }

        /** A rail's point beside a track's point, mitred where the track bends square on its face. */
        private static Vector3f railPoint(Vector3f[] points, Vector3f[] normals, int i, float offset)
        {
            int n = points.length;
            Vector3f before = null;
            for (int j = i; j > 0 && before == null; j--)
                if (points[j - 1].distanceSquared(points[i]) > 1e-10F)
                    before = new Vector3f(normals[i]).cross(new Vector3f(points[i]).sub(points[j - 1])).normalize();
            Vector3f after = null;
            for (int j = i; j < n - 1 && after == null; j++)
                if (points[j + 1].distanceSquared(points[i]) > 1e-10F)
                    after = new Vector3f(normals[i]).cross(new Vector3f(points[j + 1]).sub(points[i])).normalize();
            boolean folds = i > 0 && i < n - 1 && (!normals[i - 1].equals(normals[i]) || !normals[i + 1].equals(normals[i]));
            Vector3f side;
            if (before == null || folds && !normals[Math.max(0, i - 1)].equals(normals[i]))
                side = after;
            else if (after == null || folds)
                side = before;
            else if (before.dot(after) < 0.999F)
                side = new Vector3f(before).add(after).div(1 + before.dot(after));
            else
                side = after;
            return side == null ? new Vector3f(points[i]) : new Vector3f(side).mul(offset).add(points[i]);
        }

        private static int railColor(float s, float length, int fromRgb, int toRgb, float alpha)
        {
            int rgb = ARGB.srgbLerp(length <= 0 ? 0 : s / length, 0xFF000000 | fromRgb, 0xFF000000 | toRgb);
            return ARGB.color(Mth.floor(255 * RAIL_ALPHA * alpha), ARGB.srgbLerp(RAIL_WHITEN, rgb, 0xFFFFFFFF) & 0xFFFFFF);
        }

        /** A message's colour: the edge's own, whitened, brightest at its head. */
        private static int messageColor(float s, float tail, float length, int fromRgb, int toRgb, float alpha)
        {
            float shine = Mth.clamp((s - tail) / MESSAGE_LENGTH, 0, 1);
            int rgb = ARGB.srgbLerp(length <= 0 ? 0 : s / length, 0xFF000000 | fromRgb, 0xFF000000 | toRgb);
            rgb = ARGB.srgbLerp(0.4F * shine, rgb, 0xFFFFFFFF);
            return ARGB.color(Mth.floor(255 * MESSAGE_ALPHA * shine * alpha), rgb & 0xFFFFFF);
        }

        /**
         * The track cut into short pieces, so its colour and swell change smoothly along long straight runs. Pieces keep clear of square bends
         * by more than the channel's half width, where the corner knot takes over.
         */
        private static List<LinePath.Point> pieces(List<LinePath.Point> course)
        {
            var cut = new ArrayList<LinePath.Point>();
            cut.add(course.getFirst());
            for (int i = 1; i < course.size(); i++)
            {
                var a = course.get(i - 1);
                var b = course.get(i);
                double length = a.at().distanceTo(b.at());
                double startClear = bends(course, i - 1) ? BEND_CLEAR : 0;
                double endClear = bends(course, i) ? BEND_CLEAR : 0;
                if (length > startClear + endClear)
                {
                    double usable = length - startClear - endClear;
                    int count = Math.max(1, (int) Math.ceil(usable / PIECE));
                    for (int p = startClear > 0 ? 0 : 1; p <= count; p++)
                    {
                        double at = startClear + usable * p / count;
                        if (at > 1e-6 && at < length - 1e-6)
                            cut.add(new LinePath.Point(a.at().lerp(b.at(), at / length), b.normal()));
                    }
                }
                cut.add(b);
            }
            return cut;
        }

        /** Whether the track turns square at a point, on the same face. */
        private static boolean bends(List<LinePath.Point> course, int i)
        {
            Vec3 before = null;
            for (int j = i; j > 0 && before == null; j--)
                if (course.get(j - 1).normal() == course.get(i).normal() && course.get(j - 1).at().distanceToSqr(course.get(i).at()) > 1e-12)
                    before = course.get(i).at().subtract(course.get(j - 1).at()).normalize();
            Vec3 after = null;
            for (int j = i; j < course.size() - 1 && after == null; j++)
                if (course.get(j + 1).normal() == course.get(i).normal() && course.get(j + 1).at().distanceToSqr(course.get(i).at()) > 1e-12)
                    after = course.get(j + 1).at().subtract(course.get(i).at()).normalize();
            return before != null && after != null && before.dot(after) < 0.999;
        }

        /** The colour along an edge, shading from one rune's to the other's and whitening where the swell passes. */
        private static int edgeColor(float s, float length, int fromRgb, int toRgb, float alpha)
        {
            int rgb = ARGB.srgbLerp(length <= 0 ? 0 : s / length, 0xFF000000 | fromRgb, 0xFF000000 | toRgb);
            rgb = ARGB.srgbLerp(KNOT_WHITEN, rgb, 0xFFFFFFFF);
            return ARGB.color(Mth.floor(255 * Math.min(1, alpha)), rgb & 0xFFFFFF);
        }

        private Vector3f relative(Vec3 point)
        {
            return relative(point, camera);
        }

        private static Vector3f relative(Vec3 point, Vec3 origin)
        {
            return new Vector3f((float) (point.x - origin.x), (float) (point.y - origin.y), (float) (point.z - origin.z));
        }
    }

    private static Vector3f vector(Direction direction)
    {
        return new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    private static Vec3 vector(Direction direction, double scale)
    {
        return new Vec3(direction.getStepX() * scale, direction.getStepY() * scale, direction.getStepZ() * scale);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color)
    {
        buffer.addVertex(pose, at.x, at.y, at.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    /**
     * Quads gathered while collecting and written out later in the frame, when the geometry is built.
     */
    private static final class Quads
    {
        private final FloatArrayList vertices = new FloatArrayList();
        private final IntArrayList   colors   = new IntArrayList();

        /** A piece of a strip, each end as wide as the pieces beside it. Its texture is sampled at its middle. */
        void strip(Vector3f start, Vector3f end, Vector3f startSide, Vector3f endSide, float startHalf, float endHalf, int startColor, int endColor)
        {
            vertex(start.x - startSide.x * startHalf, start.y - startSide.y * startHalf, start.z - startSide.z * startHalf, 0.5F, 0.5F, startColor);
            vertex(start.x + startSide.x * startHalf, start.y + startSide.y * startHalf, start.z + startSide.z * startHalf, 0.5F, 0.5F, startColor);
            vertex(end.x + endSide.x * endHalf, end.y + endSide.y * endHalf, end.z + endSide.z * endHalf, 0.5F, 0.5F, endColor);
            vertex(end.x - endSide.x * endHalf, end.y - endSide.y * endHalf, end.z - endSide.z * endHalf, 0.5F, 0.5F, endColor);
        }

        /** A piece of a strip with its texture laid along it from {@code u0} to {@code u1} and across it from one side to the other. */
        void ribbon(Vector3f start, Vector3f end, Vector3f startSide, Vector3f endSide, float half, float u0, float u1, int startColor, int endColor)
        {
            vertex(start.x - startSide.x * half, start.y - startSide.y * half, start.z - startSide.z * half, u0, 1, startColor);
            vertex(start.x + startSide.x * half, start.y + startSide.y * half, start.z + startSide.z * half, u0, 0, startColor);
            vertex(end.x + endSide.x * half, end.y + endSide.y * half, end.z + endSide.z * half, u1, 0, endColor);
            vertex(end.x - endSide.x * half, end.y - endSide.y * half, end.z - endSide.z * half, u1, 1, endColor);
        }

        /** A piece of a line, its texture laid across it from one side to the other, the same all along. */
        void across(Vector3f start, Vector3f end, Vector3f side, float startHalf, float endHalf, int startColor, int endColor)
        {
            vertex(start.x - side.x * startHalf, start.y - side.y * startHalf, start.z - side.z * startHalf, 0, 0.5F, startColor);
            vertex(start.x + side.x * startHalf, start.y + side.y * startHalf, start.z + side.z * startHalf, 1, 0.5F, startColor);
            vertex(end.x + side.x * endHalf, end.y + side.y * endHalf, end.z + side.z * endHalf, 1, 0.5F, endColor);
            vertex(end.x - side.x * endHalf, end.y - side.y * endHalf, end.z - side.z * endHalf, 0, 0.5F, endColor);
        }

        /** A square centred on a bend, its texture entered by its left side from {@code in} and left by its bottom along {@code out}. */
        void corner(Vector3f centre, Vector3f in, Vector3f out, float half, int color)
        {
            var u = new Vector3f(in).mul(half);
            var v = new Vector3f(out).mul(half);
            vertex(centre.x - u.x - v.x, centre.y - u.y - v.y, centre.z - u.z - v.z, 0, 0, color);
            vertex(centre.x - u.x + v.x, centre.y - u.y + v.y, centre.z - u.z + v.z, 0, 1, color);
            vertex(centre.x + u.x + v.x, centre.y + u.y + v.y, centre.z + u.z + v.z, 1, 1, color);
            vertex(centre.x + u.x - v.x, centre.y + u.y - v.y, centre.z + u.z - v.z, 1, 0, color);
        }

        /** A sprite of the particle atlas lying flat in a plane, centred on a point. */
        void sprite(Vector3f centre, Vector3f across, Vector3f down, float half, TextureAtlasSprite sprite, int color)
        {
            var a = new Vector3f(across).mul(half);
            var d = new Vector3f(down).mul(half);
            vertex(centre.x - a.x - d.x, centre.y - a.y - d.y, centre.z - a.z - d.z, sprite.getU0(), sprite.getV0(), color);
            vertex(centre.x - a.x + d.x, centre.y - a.y + d.y, centre.z - a.z + d.z, sprite.getU0(), sprite.getV1(), color);
            vertex(centre.x + a.x + d.x, centre.y + a.y + d.y, centre.z + a.z + d.z, sprite.getU1(), sprite.getV1(), color);
            vertex(centre.x + a.x - d.x, centre.y + a.y - d.y, centre.z + a.z - d.z, sprite.getU1(), sprite.getV0(), color);
        }

        /** A sparkle: two thin bars crossed. */
        void cross(Vector3f centre, Vector3f across, Vector3f down, float arm, float half, int color)
        {
            var a = new Vector3f(across).mul(arm);
            var d = new Vector3f(down).mul(arm);
            strip(new Vector3f(centre).sub(a), new Vector3f(centre).add(a), down, down, half, half, color, color);
            strip(new Vector3f(centre).sub(d), new Vector3f(centre).add(d), across, across, half, half, color, color);
        }

        private void vertex(float x, float y, float z, float u, float v, int color)
        {
            vertices.add(x);
            vertices.add(y);
            vertices.add(z);
            vertices.add(u);
            vertices.add(v);
            colors.add(color);
        }

        void submit(SubmitNodeCollector collector, PoseStack poseStack, RenderType type)
        {
            if (!colors.isEmpty())
                collector.submitCustomGeometry(poseStack, type, this::emit);
        }

        private void emit(PoseStack.Pose pose, VertexConsumer buffer)
        {
            for (int i = 0; i < colors.size(); i++)
            {
                int at = i * 5;
                buffer.addVertex(pose, vertices.getFloat(at), vertices.getFloat(at + 1), vertices.getFloat(at + 2))
                        .setColor(colors.getInt(i))
                        .setUv(vertices.getFloat(at + 3), vertices.getFloat(at + 4))
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightCoordsUtil.FULL_BRIGHT)
                        .setNormal(pose, 0, 1, 0);
            }
        }
    }
}
