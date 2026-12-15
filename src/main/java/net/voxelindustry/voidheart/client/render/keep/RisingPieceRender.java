package net.voxelindustry.voidheart.client.render.keep;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlocks;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPiece;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepRising;
import net.voxelindustry.voidheart.common.invasion.keep.PieceRise;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws a keep's pieces surfacing, on every client the server told: its outline cracking in the ground with dust spurting from the cracks, then the
 * piece rising as one body out of the ground, soil sliding off its top and dust churning round its base, until the server's blocks take its place.
 * <p>
 * The body is opaque, drawn through the moving block render types so it writes depth like any block and the ground hides what hasn't surfaced; it is
 * lifted a hair while it rises so its faces never lie in the ground's. Its quads are tesselated once when it starts and replayed each frame, about
 * ten thousand for the keep itself; the cracks are one quad per cell of its outline.
 */
public final class RisingPieceRender
{
    /** How far the body is lifted while rising, so it never shares a plane with the ground it comes through. */
    private static final float  EMERGE_LIFT         = 0.004F;
    private static final float  CRACK_LIFT          = 0.002F;
    private static final int    CRACK_STAGES        = 10;
    /** How long it is drawn after landing at most, if the server's blocks are slow to show. */
    private static final int    LANDING_GRACE       = 60;
    private static final int    SAMPLES             = 12;
    private static final int    SPURT_EVERY         = 2;
    private static final int    SPURTS_MOST         = 6;
    private static final int    CHURN_MOST          = 14;
    private static final int    CLODS_MOST          = 8;
    private static final float  SOUND_VOLUME        = 3F;
    private static final float  GRIND_PITCH         = 0.45F;
    private static final float  LAND_PITCH          = 0.45F;
    private static final double CLOD_SPEED          = 0.12;

    private static final Map<Long, Rising> RISING = new HashMap<>();

    private RisingPieceRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(KeepRising.Payload.TYPE, (payload, context) -> receive(payload));
        ClientTickEvents.END_CLIENT_TICK.register(RisingPieceRender::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(RisingPieceRender::collectSubmits);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(RISING::clear));
    }

    static void receive(KeepRising.Payload payload)
    {
        var pieces = payload.plan().pieces();
        if (payload.piece() < 0 || payload.piece() >= pieces.size())
            return;
        long key = (long) payload.x() << 40 ^ (long) payload.z() << 12 ^ payload.piece();
        var existing = RISING.get(key);
        if (existing != null && existing.start == payload.start())
            return;
        // The server rises one piece of a keep at a time, so one of its pieces still short of landing was replaced and never lands
        RISING.values().removeIf(other -> other.origin.getX() == payload.x() && other.origin.getZ() == payload.z()
                && other.piece.index() != payload.piece() && payload.start() - other.start < other.rise.landsAt());
        var piece = pieces.get(payload.piece());
        RISING.put(key, new Rising(new BlockPos(payload.x(), payload.base(), payload.z()), payload.seed(), piece, payload.start()));
    }

    /** How many pieces this client is drawing rising, for tests. */
    public static int risingCount()
    {
        return RISING.size();
    }

    /** How many ticks the named piece has been rising on this client, or -1 if it isn't, for tests. */
    public static float ticksInto(String piece)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return -1;
        for (var rising : RISING.values())
        {
            if (rising.piece.name().equals(piece))
                return level.getGameTime() - rising.start;
        }
        return -1;
    }

    /** How many quads the rising pieces hold, for tests. */
    public static int meshQuads()
    {
        int quads = 0;
        for (var rising : RISING.values())
            quads += rising.mesh == null ? 0 : rising.mesh.quads();
        return quads;
    }

    private static void tick(Minecraft client)
    {
        var level = client.level;
        if (level == null)
        {
            RISING.clear();
            return;
        }
        long now = level.getGameTime();
        var iterator = RISING.values().iterator();
        while (iterator.hasNext())
        {
            var rising = iterator.next();
            float ticks = now - rising.start;
            if (ticks > rising.rise.endsAt() + LANDING_GRACE)
            {
                iterator.remove();
                continue;
            }
            if (!rising.blocksShown && ticks >= rising.rise.landsAt() && (blocksShown(level, rising) || ticks > rising.rise.landsAt() + LANDING_GRACE))
                rising.blocksShown = true;
            effects(level, rising, (int) ticks);
        }
    }

    /** Whether the server's blocks have come in where the piece's own stand, judged on a few of them. */
    private static boolean blocksShown(ClientLevel level, Rising rising)
    {
        for (int at = 0; at < rising.samples.size(); at++)
        {
            if (level.getBlockState(rising.samples.get(at)).getBlock() != rising.expected.get(at).getBlock())
                return false;
        }
        return true;
    }

    // Dust, soil and sound

    private static void effects(ClientLevel level, Rising rising, int ticks)
    {
        var rise = rising.rise;
        var random = level.getRandom();
        var phase = rise.phase(ticks);
        if (ticks == rising.lastEffects)
            return;
        rising.lastEffects = ticks;

        if (ticks == 0)
            sound(level, rising, SoundEvents.DEEPSLATE_BREAK, 0.5F);
        if (phase == PieceRise.Phase.CRACKING)
        {
            if (ticks % SPURT_EVERY == 0)
                dust(level, rising, random, Math.min(SPURTS_MOST, rising.outline.size() / 8 + 1), 0.08);
            if (ticks % 10 == 5)
                sound(level, rising, SoundEvents.GRAVEL_BREAK, 0.6F);
            return;
        }
        if (phase == PieceRise.Phase.RISING && !rise.sinks())
        {
            dust(level, rising, random, Math.min(CHURN_MOST, rising.outline.size() / 6 + 2), 0.04);
            int block = (int) Math.ceil(rise.below(ticks));
            if (block != rising.lastBlock && !rise.stuttering(ticks))
            {
                rising.lastBlock = block;
                sound(level, rising, SoundEvents.GRINDSTONE_USE, GRIND_PITCH + random.nextFloat() * 0.1F);
            }
            if (rise.shedding(ticks))
                clods(level, rising, random, rise.below(ticks));
        }
        if (ticks == rise.landsAt())
        {
            sound(level, rising, SoundEvents.ANVIL_LAND, LAND_PITCH);
            sound(level, rising, SoundEvents.DEEPSLATE_PLACE, 0.5F);
            dust(level, rising, random, Math.min(CHURN_MOST * 3, rising.outline.size()), 0.12);
        }
        if (phase == PieceRise.Phase.SETTLING)
        {
            float left = 1 - (ticks - rise.landsAt()) / (float) PieceRise.SETTLE;
            if (random.nextFloat() < left)
                dust(level, rising, random, Math.max(1, (int) (CHURN_MOST * left / 2)), 0.02);
        }
        var lamps = rising.piece.lamps();
        for (int lamp = 0; lamp < lamps.length; lamp++)
        {
            if (rise.lampLitAt(lamp) == ticks)
            {
                var at = rising.origin.offset(KeepPlan.x(lamps[lamp]), KeepPlan.y(lamps[lamp]), KeepPlan.z(lamps[lamp]));
                level.playLocalSound(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.HOSTILE, 1, 0.7F, false);
            }
        }
    }

    /** The height of the top of what a piece comes through at a column: the land, or the keep's floor for a piece inside it. */
    private static int ground(ClientLevel level, Rising rising, int x, int z)
    {
        if (rising.piece.inside())
            return rising.origin.getY() + rising.piece.ground();
        return level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
    }

    private static void sound(ClientLevel level, Rising rising, net.minecraft.sounds.SoundEvent sound, float pitch)
    {
        level.playLocalSound(rising.centreX, rising.groundY + 1, rising.centreZ, sound, SoundSource.HOSTILE, SOUND_VOLUME, pitch, false);
    }

    /** Dust thrown up from cells of the outline, block grit of the ground there and a puff. */
    private static void dust(ClientLevel level, Rising rising, RandomSource random, int count, double speed)
    {
        if (rising.outline.isEmpty())
            return;
        for (int each = 0; each < count; each++)
        {
            long cell = rising.outline.getLong(random.nextInt(rising.outline.size()));
            int x = rising.origin.getX() + (int) (cell >> 32);
            int z = rising.origin.getZ() + (int) cell;
            int top = ground(level, rising, x, z);
            var ground = level.getBlockState(new BlockPos(x, top - 1, z));
            double px = x + random.nextDouble();
            double pz = z + random.nextDouble();
            if (!ground.isAir())
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), px, top + 0.1, pz, 0, speed * 2, 0);
            if (random.nextInt(3) == 0)
                level.addParticle(ParticleTypes.DUST_PLUME, px, top + 0.2, pz, (random.nextDouble() - 0.5) * speed, speed, (random.nextDouble() - 0.5) * speed);
        }
    }

    /** Soil sliding off the piece's top as it breaks the surface. */
    private static void clods(ClientLevel level, Rising rising, RandomSource random, float below)
    {
        if (rising.tops.isEmpty())
            return;
        for (int each = 0; each < Math.min(CLODS_MOST, rising.tops.size() / 4 + 1); each++)
        {
            long cell = rising.tops.getLong(random.nextInt(rising.tops.size()));
            int dx = (int) (cell >> 32);
            int dz = (int) cell;
            int x = rising.origin.getX() + dx;
            int z = rising.origin.getZ() + dz;
            int top = ground(level, rising, x, z);
            var ground = level.getBlockState(new BlockPos(x, top - 1, z));
            if (ground.isAir())
                continue;
            double y = rising.origin.getY() + rising.piece.top() + 1 - below;
            double outX = x + 0.5 - rising.centreX;
            double outZ = z + 0.5 - rising.centreZ;
            double length = Math.max(1, Math.sqrt(outX * outX + outZ * outZ));
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), x + random.nextDouble(), y + 0.1, z + random.nextDouble(),
                    outX / length * CLOD_SPEED, 0.05, outZ / length * CLOD_SPEED);
        }
    }

    // Drawing

    private static void collectSubmits(LevelRenderContext context)
    {
        if (RISING.isEmpty())
            return;
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = level.getGameTime();
        for (var rising : RISING.values())
        {
            float ticks = now - rising.start + partial;
            var rise = rising.rise;
            if (ticks < 0)
                continue;
            if (ticks < rise.landsAt())
                cracks(context, level, rising, ticks);
            if (rise.sinks() || ticks < PieceRise.CRACK || rising.blocksShown)
                continue;
            if (rising.mesh == null)
                rising.mesh = RisingPieceMesh.build(level, rising.origin, rising.piece);
            var mesh = rising.mesh;

            poseStack.pushPose();
            poseStack.translate(rising.origin.getX() - camera.x, rising.origin.getY() - camera.y, rising.origin.getZ() - camera.z);
            float tilt = rise.tilt(ticks);
            if (tilt != 0)
            {
                double pivotX = rising.centreX - rising.origin.getX();
                double pivotZ = rising.centreZ - rising.origin.getZ();
                poseStack.translate(pivotX, 0, pivotZ);
                double yaw = Math.toRadians(rise.tiltYaw());
                poseStack.rotate(Axis.of(new org.joml.Vector3f((float) Math.cos(yaw), 0, (float) Math.sin(yaw))).rotationDegrees(tilt));
                poseStack.translate(-pivotX, 0, -pivotZ);
            }
            float lift = ticks < rise.risenAt() ? EMERGE_LIFT : 0;
            poseStack.translate(0, lift - rise.below(ticks), 0);
            if (!mesh.solid.isEmpty())
                collector.submitCustomGeometry(poseStack, RenderTypes.solidMovingBlock(), (pose, buffer) -> mesh.replay(mesh.solid, pose, buffer));
            if (!mesh.cutout.isEmpty())
                collector.submitCustomGeometry(poseStack, RenderTypes.cutoutMovingBlock(), (pose, buffer) -> mesh.replay(mesh.cutout, pose, buffer));
            poseStack.popPose();
        }
    }

    /** Destroy-stage cracks over the ground along the outline, deepening through the cracking and staying while it rises. */
    private static void cracks(LevelRenderContext context, ClientLevel level, Rising rising, float ticks)
    {
        var cells = rising.rise.sinks() ? rising.footprint : rising.outline;
        if (cells.isEmpty())
            return;
        int stage = Math.clamp((int) (rising.rise.cracked(ticks) * CRACK_STAGES), 0, CRACK_STAGES - 1);
        RenderType type = ModelBakery.DESTROY_TYPES.get(stage);
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(rising.origin.getX() - camera.x, -camera.y, rising.origin.getZ() - camera.z);
        context.submitNodeCollector().submitCustomGeometry(poseStack, type, (pose, buffer) ->
        {
            for (int at = 0; at < cells.size(); at++)
            {
                long cell = cells.getLong(at);
                int dx = (int) (cell >> 32);
                int dz = (int) cell;
                int top = ground(level, rising, rising.origin.getX() + dx, rising.origin.getZ() + dz);
                crackQuad(pose, buffer, dx, top + CRACK_LIFT, dz);
            }
        });
        poseStack.popPose();
    }

    private static void crackQuad(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z)
    {
        int light = LightCoordsUtil.FULL_BRIGHT;
        vertex(pose, buffer, x, y, z, 0, 0, light);
        vertex(pose, buffer, x, y, z + 1, 0, 1, light);
        vertex(pose, buffer, x + 1, y, z + 1, 1, 1, light);
        vertex(pose, buffer, x + 1, y, z, 1, 0, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light)
    {
        buffer.addVertex(pose, x, y, z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** One piece surfacing on this client. */
    private static final class Rising
    {
        final BlockPos     origin;
        final KeepPiece    piece;
        final long         start;
        final PieceRise    rise;
        /** Columns the piece stands on, packed as dx in the high half and dz in the low. */
        final LongArrayList footprint = new LongArrayList();
        /** Columns of its footprint with a neighbour outside it. */
        final LongArrayList outline   = new LongArrayList();
        /** Columns where its top shows, which shed soil. */
        final LongArrayList tops      = new LongArrayList();
        final List<BlockPos> samples  = new ArrayList<>();
        final List<BlockState> expected = new ArrayList<>();
        final double       centreX;
        final double       centreZ;
        final int          groundY;
        @Nullable RisingPieceMesh mesh;
        boolean blocksShown;
        int     lastBlock = Integer.MIN_VALUE;
        int     lastEffects = Integer.MIN_VALUE;

        Rising(BlockPos origin, long seed, KeepPiece piece, long start)
        {
            this.origin = origin;
            this.piece = piece;
            this.start = start;
            rise = new PieceRise(seed, piece);
            groundY = origin.getY() + piece.ground() - 1;

            var columns = new LongOpenHashSet();
            var topColumns = new LongOpenHashSet();
            double sumX = 0, sumZ = 0;
            int stride = Math.max(1, piece.size() / (SAMPLES * 4));
            for (int at = 0; at < piece.size(); at++)
            {
                var block = KeepBlock.of(piece.codes()[at]);
                boolean built = block != KeepBlock.AIR && block != KeepBlock.FOUNDATION;
                boolean shown = piece.sinks() ? block != KeepBlock.FOUNDATION : built && piece.y(at) >= -1;
                if (!shown)
                    continue;
                long column = (long) piece.x(at) << 32 | piece.z(at) & 0xFFFFFFFFL;
                if (columns.add(column))
                {
                    sumX += piece.x(at);
                    sumZ += piece.z(at);
                }
                if (built && piece.y(at) == piece.top())
                    topColumns.add(column);
                if (built && at % stride == 0 && samples.size() < SAMPLES)
                {
                    var pos = origin.offset(piece.x(at), piece.y(at), piece.z(at));
                    samples.add(pos);
                    expected.add(KeepBlocks.state(piece.codes()[at]));
                }
            }
            footprint.addAll(columns);
            tops.addAll(topColumns);
            for (long column : columns)
            {
                int dx = (int) (column >> 32);
                int dz = (int) column;
                if (!columns.contains((long) (dx + 1) << 32 | dz & 0xFFFFFFFFL) || !columns.contains((long) (dx - 1) << 32 | dz & 0xFFFFFFFFL)
                        || !columns.contains((long) dx << 32 | dz + 1 & 0xFFFFFFFFL) || !columns.contains((long) dx << 32 | dz - 1 & 0xFFFFFFFFL))
                    outline.add(column);
            }
            int count = Math.max(1, columns.size());
            centreX = origin.getX() + sumX / count + 0.5;
            centreZ = origin.getZ() + sumZ / count + 0.5;
        }
    }
}
