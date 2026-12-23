package net.voxelindustry.voidheart.client.render.energy.grid;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.superfluid.SuperfluidRingRender;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.energy.grid.AzuriumPylonBlock;
import net.voxelindustry.voidheart.common.energy.grid.AzuriumPylonTile;
import net.voxelindustry.voidheart.common.energy.grid.PylonBundle;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridLedger;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.client.render.energy.FacingStrips.disc;
import static net.voxelindustry.voidheart.client.render.energy.FacingStrips.perpendicular;
import static net.voxelindustry.voidheart.client.render.energy.FacingStrips.lengths;
import static net.voxelindustry.voidheart.client.render.energy.FacingStrips.ribbon;
import static net.voxelindustry.voidheart.client.render.energy.FacingStrips.stretch;
import static net.voxelindustry.voidheart.client.render.energy.FacingStrips.strip;

/**
 * Draws the void grid: each bundle's glow as its pylon loads, the leaping arcs between pylons, and, on demand, a pylon's field as a dashed ring on the
 * ground with threads to what it feeds. A pylon at its cap spills sparks off its crystals and its glow stutters. Everything glows additively and writes no depth, except the ring, which is blended so it keeps its hue on bright ground.
 */
public final class VoidGridRender
{
    // Tones sampled from the azurium bundle textures: their lightest, and their middle blue
    private static final int AZURIUM_LIGHT = 0xCCFFF2;
    private static final int AZURIUM_MID   = 0x3D7ED9;
    // A Deep field reaching through a portal: a violet thread into the near portal, and a fainter ring around the far one
    private static final int   DEEP_LIGHT          = 0xBFA9E8;
    private static final int   DEEP_MID            = 0x7A4FD0;
    private static final int   DEEP_THREAD_ALPHA   = 90;
    private static final int   DEEP_PULSE_ALPHA    = 200;
    private static final float DEEP_PULSE_SPACING  = 1.6F;
    private static final float DEEP_RING_SHARE     = 0.7F;

    private static final double DRAW_DISTANCE       = 128;
    private static final double FIELD_SHOW_DISTANCE = 48;

    // Arcs
    private static final float CORE_HALF_WIDTH  = 0.035F;
    private static final float HALO_HALF_WIDTH  = 0.08F;
    private static final float CAP_WIDEN        = 1.5F;
    private static final int   CORE_ALPHA       = 200;
    private static final int   HALO_ALPHA       = 70;
    private static final float LEAP_WIDEN       = 1.4F;
    private static final int   LEAP_CORE_ALPHA  = 255;
    private static final int   LEAP_HALO_ALPHA  = 150;
    private static final float IDLE_HALF_WIDTH  = 0.02F;
    private static final int   IDLE_ALPHA       = 64;
    private static final float FORK_HALF_WIDTH  = 0.025F;
    private static final int   FORK_ALPHA       = 190;
    // An arc to or from an azurium lantern, which holds no bundle: a thinner, dimmer thread, its width and alphas scaled by these
    private static final float LANTERN_WIDTH    = 0.55F;
    private static final float LANTERN_ALPHA    = 0.5F;

    private static final double SOUND_DISTANCE        = 16;
    private static final float  SOUND_VOLUME          = 0.05F;
    private static final float  SOUND_VOLUME_AT_CAP   = 0.09F;
    private static final int    SOUND_COOLDOWN_TICKS  = 8;

    // Superfluid rings, as wide as a pearl's about a large bundle, narrower about smaller ones and a lantern
    private static final float RING_SCALE_SMALLEST = 0.6F;
    private static final float RING_SCALE_LANTERN  = 0.55F;

    // Bundle glow
    private static final float HALO_RADIUS     = 1.1F;
    private static final int   GLOW_HALO_ALPHA = 120;
    private static final float BRIGHT_RADIUS   = 0.34F;
    private static final int   BRIGHT_ALPHA    = 190;
    private static final float MIN_GLOW        = 0.02F;

    // Overload: sparks spilling off the crystals, and the glow stuttering
    private static final float SPARK_CORE_HALF_WIDTH = 0.018F;
    private static final float SPARK_HALO_HALF_WIDTH = 0.05F;
    private static final int   SPARK_CORE_ALPHA      = 230;
    private static final int   SPARK_HALO_ALPHA      = 110;
    private static final int   SPARK_FLASH           = 0xFFFFFF;
    private static final float SPARK_FLASH_TICKS     = 2;
    private static final float SPARK_FLASH_WIDEN     = 1.6F;
    /** What is left of the glow while it drops out. */
    private static final float DROPOUT_GLOW          = 0.2F;

    // Field
    private static final int   FADE_IN_TICKS    = 5;
    private static final int   FADE_OUT_TICKS   = 10;
    private static final int   RING_ALPHA       = 128;
    private static final float RING_HALF_WIDTH  = 0.07F;
    private static final float RING_LIFT        = 0.03F;
    private static final float RING_STEP        = 0.25F;
    private static final float DASH_LENGTH      = 1;
    private static final float GAP_LENGTH       = 1;
    private static final int   RING_TURN_TICKS  = 1200;
    private static final int   RING_REBUILD_TICKS = 40;
    private static final float THREAD_HALF_WIDTH = 0.015F;
    private static final int   THREAD_ALPHA      = 55;
    private static final float PULSE_LENGTH      = 0.35F;
    private static final float PULSE_HALF_WIDTH  = 0.035F;
    private static final int   PULSE_ALPHA       = 170;
    private static final float PULSE_SPEED       = 0.25F;
    private static final float PULSE_TICKS_SLOW  = 40;
    private static final float PULSE_TICKS_FAST  = 5;

    private static final Map<Long, PylonArc>        ARCS   = new HashMap<>();
    private static final Map<BlockPos, FieldState>  FIELDS = new HashMap<>();
    private static final Map<Long, Long>            SOUND_COOLDOWNS = new HashMap<>();
    private static final Map<BlockPos, FieldState>  FAR_RINGS = new HashMap<>();
    private static final Map<BlockPos, PylonSpill>  SPILLS = new HashMap<>();

    private static final class FieldState
    {
        float fade;
        float previousFade;
        boolean shown;
        int radius;
        long builtAt = Long.MIN_VALUE;
        List<@Nullable Vec3> ring = List.of();

        float fade(float partialTicks)
        {
            return previousFade + (fade - previousFade) * partialTicks;
        }
    }

    private VoidGridRender()
    {
    }

    private static long arcKey(BlockPos low, BlockPos high)
    {
        return low.asLong() * 31 + high.asLong();
    }

    private static Map<BlockPos, AzuriumPylonTile> loadedPylons(Level level)
    {
        var byPos = new HashMap<BlockPos, AzuriumPylonTile>();
        AzuriumPylonTile.CLIENT_PYLONS.removeIf(pylon -> pylon.isRemoved() || pylon.getLevel() != level);
        for (var pylon : AzuriumPylonTile.CLIENT_PYLONS)
            byPos.put(pylon.getBlockPos(), pylon);
        return byPos;
    }

    public static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        var player = minecraft.player;
        if (level == null || player == null)
        {
            ARCS.clear();
            FIELDS.clear();
            FAR_RINGS.clear();
            SPILLS.clear();
            SOUND_COOLDOWNS.clear();
            AzuriumPylonTile.CLIENT_PYLONS.clear();
            PortalFrameCoreTile.CLIENT_CORES.clear();
            return;
        }

        // A frozen level holds its arcs still too
        if (!level.tickRateManager().runsNormally())
            return;

        long time = level.getGameTime();
        var pylons = loadedPylons(level);
        boolean holding = showsFields(player.getItemInHand(InteractionHand.MAIN_HAND)) || showsFields(player.getItemInHand(InteractionHand.OFF_HAND));
        var looked = lookedAtPylon(minecraft, level);

        for (var pylon : pylons.values())
        {
            var pos = pylon.getBlockPos();
            var bundle = pylon.bundle();
            // A lantern holds no field to show, nor a pylon a redstone signal holds out of the grid
            boolean shown = bundle.radius() > 0 && !AzuriumPylonBlock.disabled(pylon.getBlockState())
                    && (pos.equals(looked) || holding && player.position().distanceToSqr(Vec3.atCenterOf(pos)) < FIELD_SHOW_DISTANCE * FIELD_SHOW_DISTANCE);
            var field = shown ? FIELDS.computeIfAbsent(pos, key -> new FieldState()) : FIELDS.get(pos);
            if (field != null)
            {
                field.shown = shown;
                field.previousFade = field.fade;
                field.fade = shown ? Math.min(1, field.fade + 1F / FADE_IN_TICKS) : Math.max(0, field.fade - 1F / FADE_OUT_TICKS);
                if (field.fade > 0 && (field.radius != bundle.radius() || time - field.builtAt >= RING_REBUILD_TICKS))
                {
                    field.radius = bundle.radius();
                    field.builtAt = time;
                    field.ring = buildRing(level, pylon.bundlePos(), bundle.radius());
                }
            }

            // Ticked before an emptied pylon is passed over, so its last sparks still finish and it is forgotten
            boolean overloaded = bundle != PylonBundle.NONE && VoidGridLedger.saturated(pylon.throughput(), pylon.cap());
            var spill = overloaded ? SPILLS.computeIfAbsent(pos.immutable(), key -> new PylonSpill(key.asLong())) : SPILLS.get(pos);
            if (spill != null)
                spill.tick(overloaded);

            if (bundle == PylonBundle.NONE)
                continue;

            for (var flow : pylon.arcs())
            {
                if (flow.pos().asLong() <= pos.asLong())
                    continue;
                var other = pylons.get(flow.pos());
                if (other == null || other.bundle() == PylonBundle.NONE)
                    continue;

                long key = arcKey(pos, flow.pos());
                var arc = ARCS.computeIfAbsent(key, PylonArc::new);
                arc.seenAt = time;
                float load = arcLoad(flow.rate(), pylon, other);
                var from = pylon.tip();
                var to = other.tip();
                if (arc.tick(from.distanceTo(to), load))
                    crackle(minecraft, level, key, from.lerp(to, 0.5), load, time);
            }
        }

        tickFarRings(level, player, time);
        ARCS.values().removeIf(arc -> arc.seenAt != time);
        FIELDS.values().removeIf(field -> !field.shown && field.fade <= 0);
        SPILLS.entrySet().removeIf(entry -> entry.getValue().spent() && !overloaded(pylons.get(entry.getKey())) || !pylons.containsKey(entry.getKey()));
        SOUND_COOLDOWNS.values().removeIf(until -> until < time);
    }

    /**
     * Rings around the portals a Deep field reaches out of, shown to anyone near enough to stand in them.
     */
    private static void tickFarRings(Level level, net.minecraft.world.entity.player.Player player, long time)
    {
        PortalFrameCoreTile.CLIENT_CORES.removeIf(core -> core.isRemoved() || core.getLevel() != level);
        for (var core : PortalFrameCoreTile.CLIENT_CORES)
        {
            var pos = core.getBlockPos();
            int radius = (int) core.getDeepReach();
            boolean shown = radius > 0 && player.position().distanceToSqr(Vec3.atCenterOf(pos)) < Math.pow(radius + FIELD_SHOW_DISTANCE, 2);
            var ring = shown ? FAR_RINGS.computeIfAbsent(pos.immutable(), key -> new FieldState()) : FAR_RINGS.get(pos);
            if (ring == null)
                continue;
            ring.shown = shown;
            ring.previousFade = ring.fade;
            ring.fade = shown ? Math.min(1, ring.fade + 1F / FADE_IN_TICKS) : Math.max(0, ring.fade - 1F / FADE_OUT_TICKS);
            if (ring.fade > 0 && radius > 0 && (ring.radius != radius || time - ring.builtAt >= RING_REBUILD_TICKS))
            {
                ring.radius = radius;
                ring.builtAt = time;
                ring.ring = buildRing(level, pos, radius);
            }
        }
        FAR_RINGS.entrySet().removeIf(entry -> !entry.getValue().shown && entry.getValue().fade <= 0
                || PortalFrameCoreTile.CLIENT_CORES.stream().noneMatch(core -> core.getBlockPos().equals(entry.getKey())));
    }

    /**
     * What the pylon at pos spills on this client, if it is or was lately at its cap.
     */
    public static @Nullable PylonSpill spillAt(BlockPos pos)
    {
        return SPILLS.get(pos);
    }

    private static boolean overloaded(@Nullable AzuriumPylonTile pylon)
    {
        return pylon != null && VoidGridLedger.saturated(pylon.throughput(), pylon.cap());
    }

    private static boolean showsFields(ItemStack stack)
    {
        return stack.is(VoidGridContent.AZURIUM_PYLON.asItem()) || PylonBundle.ofBlock(Block.byItem(stack.getItem())) != PylonBundle.NONE;
    }

    private static @Nullable BlockPos lookedAtPylon(Minecraft minecraft, Level level)
    {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        var pos = hit.getBlockPos();
        if (level.getBlockState(pos).is(VoidGridContent.AZURIUM_PYLON))
            return pos;
        return PylonBundle.holder(level, pos);
    }

    private static float arcLoad(long rate, AzuriumPylonTile a, AzuriumPylonTile b)
    {
        long cap = Math.min(a.cap(), b.cap());
        return cap <= 0 ? 0 : Math.min(1, Math.abs(rate) / (float) cap);
    }

    private static void crackle(Minecraft minecraft, Level level, long key, Vec3 at, float load, long time)
    {
        var player = minecraft.player;
        if (player == null || player.position().distanceToSqr(at) > SOUND_DISTANCE * SOUND_DISTANCE || SOUND_COOLDOWNS.getOrDefault(key, Long.MIN_VALUE) > time)
            return;
        SOUND_COOLDOWNS.put(key, time + SOUND_COOLDOWN_TICKS);
        float volume = load >= PylonArc.AT_CAP ? SOUND_VOLUME_AT_CAP : SOUND_VOLUME;
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, SoundSource.BLOCKS, volume, 1.5F + level.getRandom().nextFloat() * 0.4F, false);
    }

    //////////
    // DRAW //
    //////////

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || AzuriumPylonTile.CLIENT_PYLONS.isEmpty() && FAR_RINGS.isEmpty())
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;
        float time = GameClock.looping(levelState.gameTime, partialTicks);

        var visible = new ArrayList<AzuriumPylonTile>();
        var byPos = new HashMap<BlockPos, AzuriumPylonTile>();
        for (var pylon : AzuriumPylonTile.CLIENT_PYLONS)
        {
            if (pylon.isRemoved() || pylon.getLevel() != level)
                continue;
            byPos.put(pylon.getBlockPos(), pylon);
            if (Vec3.atCenterOf(pylon.getBlockPos()).distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE)
                visible.add(pylon);
        }
        if (visible.isEmpty() && FAR_RINGS.isEmpty())
            return;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var pylon : visible)
            {
                var bundle = pylon.bundle();
                if (bundle == PylonBundle.NONE)
                    continue;
                drawGlow(pose, buffer, pylon, bundle, camera, partialTicks);
                drawSpill(pose, buffer, pylon, camera, partialTicks);
                drawArcs(pose, buffer, pylon, bundle, byPos, camera, partialTicks);

                var field = FIELDS.get(pylon.getBlockPos());
                if (field != null && field.fade(partialTicks) > 0)
                    drawThreads(pose, buffer, pylon, bundle, field.fade(partialTicks), camera, time);
                drawDeepThreads(pose, buffer, pylon, camera, time);
            }
        });

        for (var pylon : visible)
            if (pylon.rings() > 0)
                submitRings(context, pylon, camera, GameClock.exact(levelState.gameTime, partialTicks));

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (var pylon : visible)
            {
                var field = FIELDS.get(pylon.getBlockPos());
                if (field != null && field.fade(partialTicks) > 0 && !field.ring.isEmpty())
                    drawRing(pose, buffer, pylon.bundlePos(), field, field.fade(partialTicks), camera, time, AZURIUM_MID);
            }
            FAR_RINGS.forEach((core, ring) ->
            {
                if (ring.fade(partialTicks) > 0 && !ring.ring.isEmpty())
                    drawRing(pose, buffer, core, ring, ring.fade(partialTicks) * DEEP_RING_SHARE, camera, time, DEEP_MID);
            });
        });
    }

    /**
     * The superfluid rings a pylon or lantern wears, wound about its bundle as about a pearl, closed, and narrower about a smaller bundle.
     */
    private static void submitRings(LevelRenderContext context, AzuriumPylonTile pylon, Vec3 camera, double time)
    {
        var pos = pylon.getBlockPos();
        var origin = Vec3.atLowerCornerOf(pos);
        var center = pylon.bundleCenter().subtract(origin).toVector3f();
        var eye = camera.subtract(origin).toVector3f();
        var bundle = pylon.bundle();
        float scale = bundle == PylonBundle.LANTERN ? RING_SCALE_LANTERN : RING_SCALE_SMALLEST + (1 - RING_SCALE_SMALLEST) * bundle.height() / 15F;

        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(origin.x - camera.x, origin.y - camera.y, origin.z - camera.z);
        SuperfluidRingRender.submit(new SuperfluidRingRender.Input(pos.asLong(), time, center, eye,
                pylon.rings() * (double) SuperfluidBalance.RING_UNITS, 0, null, -1, scale), poseStack, context.submitNodeCollector());
        poseStack.popPose();
    }

    /**
     * Plain when idle; at cap a bright core over the crystals and a soft halo around them.
     */
    private static void drawGlow(PoseStack.Pose pose, VertexConsumer buffer, AzuriumPylonTile pylon, PylonBundle bundle, Vec3 camera, float partialTicks)
    {
        float glow = pylon.glow(partialTicks);
        var spill = SPILLS.get(pylon.getBlockPos());
        if (spill != null && spill.droppedOut())
            glow *= DROPOUT_GLOW;
        if (glow < MIN_GLOW)
            return;
        var center = relative(pylon.bundleCenter(), camera);
        float size = bundle.height() / 15F;
        disc(pose, buffer, center, HALO_RADIUS * (0.6F + 0.4F * size) * (0.7F + 0.3F * glow), ARGB.color((int) (GLOW_HALO_ALPHA * glow), AZURIUM_MID));
        disc(pose, buffer, center, BRIGHT_RADIUS * (0.6F + 0.4F * size), ARGB.color((int) (BRIGHT_ALPHA * glow), AZURIUM_LIGHT));
    }

    /**
     * Each spark as a short jagged trail along the last few ticks of its fall, brightest at its head, white as it leaves and fading out.
     */
    private static void drawSpill(PoseStack.Pose pose, VertexConsumer buffer, AzuriumPylonTile pylon, Vec3 camera, float partialTicks)
    {
        var spill = SPILLS.get(pylon.getBlockPos());
        if (spill == null || spill.sparks().isEmpty())
            return;
        var tip = relative(pylon.tip(), camera);
        int count = PylonSpill.JOINTS + 1;
        var points = new Vector3f[count];
        var halo = new int[count];
        var core = new int[count];
        for (var spark : spill.sparks())
        {
            float head = spark.age(partialTicks);
            float tail = Math.max(0, head - PylonSpill.TRAIL_TICKS);
            float fade = spark.fade(partialTicks);
            boolean flash = head < SPARK_FLASH_TICKS;
            int light = flash ? SPARK_FLASH : AZURIUM_LIGHT;
            float widen = flash ? SPARK_FLASH_WIDEN : 1;

            var direction = spark.at(head).sub(spark.at(tail));
            var side = perpendicular(direction.lengthSquared() > 1.0E-6F ? direction : new Vector3f(0, 1, 0));
            var up = new Vector3f(direction).cross(side);
            if (up.lengthSquared() > 1.0E-6F)
                up.normalize();
            for (int i = 0; i < count; i++)
            {
                float t = i / (float) (count - 1);
                var point = spark.at(tail + (head - tail) * t).add(tip);
                if (i > 0 && i < count - 1)
                {
                    float across = spark.jag()[(i - 1) * 2];
                    float lift = spark.jag()[(i - 1) * 2 + 1];
                    point.add(side.x * across + up.x * lift, side.y * across + up.y * lift, side.z * across + up.z * lift);
                }
                points[i] = point;
                halo[i] = ARGB.color((int) (SPARK_HALO_ALPHA * fade * t), AZURIUM_MID);
                core[i] = ARGB.color((int) (SPARK_CORE_ALPHA * fade * t), light);
            }
            strip(pose, buffer, new Vector3f(), points, count, SPARK_HALO_HALF_WIDTH * widen, halo);
            strip(pose, buffer, new Vector3f(), points, count, SPARK_CORE_HALF_WIDTH * widen, core);
        }
    }

    private static void drawArcs(PoseStack.Pose pose, VertexConsumer buffer, AzuriumPylonTile pylon, PylonBundle bundle, Map<BlockPos, AzuriumPylonTile> byPos,
                                 Vec3 camera, float partialTicks)
    {
        var pos = pylon.getBlockPos();
        var eye = new Vector3f();
        for (var flow : pylon.arcs())
        {
            if (flow.pos().asLong() <= pos.asLong())
                continue;
            var other = byPos.get(flow.pos());
            if (other == null || other.bundle() == PylonBundle.NONE)
                continue;
            var arc = ARCS.get(arcKey(pos, flow.pos()));
            if (arc == null || arc.joints() == 0)
                continue;

            // An arc to or from a lantern is a thinner, dimmer thread than one between two bundles
            boolean lantern = bundle == PylonBundle.LANTERN || other.bundle() == PylonBundle.LANTERN;
            float thin = lantern ? LANTERN_WIDTH : 1;
            float dim = lantern ? LANTERN_ALPHA : 1;

            var from = relative(pylon.tip(), camera);
            var to = relative(other.tip(), camera);
            float load = arcLoad(flow.rate(), pylon, other);
            if (load <= 0)
            {
                ribbon(pose, buffer, from, to, IDLE_HALF_WIDTH * thin, ARGB.color((int) (IDLE_ALPHA * dim), AZURIUM_LIGHT));
                continue;
            }

            var points = jagged(from, to, arc);
            float widen = (load >= PylonArc.AT_CAP ? CAP_WIDEN : 1) * thin;
            strip(pose, buffer, eye, points, HALO_HALF_WIDTH * widen, ARGB.color((int) (HALO_ALPHA * dim), AZURIUM_MID));
            strip(pose, buffer, eye, points, CORE_HALF_WIDTH * widen, ARGB.color((int) (CORE_ALPHA * dim), AZURIUM_LIGHT));

            // Leaps run from the giving pylon: this one when the flow toward the other is positive
            boolean forward = flow.rate() > 0;
            var lengths = lengths(points);
            float length = lengths[lengths.length - 1];
            for (var leap : arc.leaps)
            {
                float head = leap.progress(partialTicks) * (length + PylonArc.LEAP_LENGTH);
                float start = forward ? head - PylonArc.LEAP_LENGTH : length - head;
                stretch(pose, buffer, eye, points, lengths, start, start + PylonArc.LEAP_LENGTH,
                        HALO_HALF_WIDTH * widen * LEAP_WIDEN, AZURIUM_MID, LEAP_HALO_ALPHA * dim);
                stretch(pose, buffer, eye, points, lengths, start, start + PylonArc.LEAP_LENGTH,
                        CORE_HALF_WIDTH * widen * LEAP_WIDEN, AZURIUM_LIGHT, LEAP_CORE_ALPHA * dim);
            }

            for (var fork : arc.forks)
                drawFork(pose, buffer, points, fork, thin, dim);
        }
    }

    private static Vector3f[] jagged(Vector3f from, Vector3f to, PylonArc arc)
    {
        int segments = arc.joints();
        var direction = new Vector3f(to).sub(from);
        var side = perpendicular(direction);
        var up = new Vector3f(direction).cross(side).normalize();
        var points = new Vector3f[segments + 1];
        for (int i = 0; i <= segments; i++)
        {
            var point = new Vector3f(from).lerp(to, i / (float) segments);
            if (i > 0 && i < segments)
            {
                point.add(side.x * arc.offsets[i * 2], side.y * arc.offsets[i * 2], side.z * arc.offsets[i * 2]);
                point.add(up.x * arc.offsets[i * 2 + 1], up.y * arc.offsets[i * 2 + 1], up.z * arc.offsets[i * 2 + 1]);
            }
            points[i] = point;
        }
        return points;
    }

    private static void drawFork(PoseStack.Pose pose, VertexConsumer buffer, Vector3f[] points, PylonArc.Fork fork, float thin, float dim)
    {
        int joint = Math.min(fork.joint(), points.length - 2);
        var origin = points[joint];
        var along = new Vector3f(points[joint + 1]).sub(origin).normalize();
        var side = perpendicular(along);
        var up = new Vector3f(along).cross(side).normalize();
        var direction = new Vector3f(along).mul(fork.along())
                .add(new Vector3f(side).mul(fork.side()))
                .add(new Vector3f(up).mul(fork.up()))
                .normalize();
        var crossSide = perpendicular(direction);

        int joints = fork.jag().length / 2;
        var branch = new Vector3f[joints + 1];
        var colors = new int[joints + 1];
        branch[0] = origin;
        colors[0] = ARGB.color((int) (FORK_ALPHA * dim), AZURIUM_LIGHT);
        for (int i = 1; i <= joints; i++)
        {
            float t = i / (float) joints;
            var next = new Vector3f(origin).add(new Vector3f(direction).mul(fork.length() * t));
            if (i < joints)
                next.add(new Vector3f(crossSide).mul(fork.jag()[i * 2])).add(new Vector3f(up).mul(fork.jag()[i * 2 + 1]));
            branch[i] = next;
            colors[i] = ARGB.color((int) (FORK_ALPHA * dim * (1 - t * 0.6F)), AZURIUM_LIGHT);
        }
        strip(pose, buffer, new Vector3f(), branch, branch.length, FORK_HALF_WIDTH * thin, colors);
    }

    /**
     * A thin thread from the bundle to each machine fed, with pulses running toward it, more often the more it draws.
     */
    private static void drawThreads(PoseStack.Pose pose, VertexConsumer buffer, AzuriumPylonTile pylon, PylonBundle bundle, float fade, Vec3 camera, float time)
    {
        var from = relative(pylon.bundleCenter(), camera);
        for (var fed : pylon.fed())
        {
            var to = relative(Vec3.atCenterOf(fed.pos()), camera);
            float length = from.distance(to);
            if (length < 0.1F)
                continue;
            ribbon(pose, buffer, from, to, THREAD_HALF_WIDTH, ARGB.color((int) (THREAD_ALPHA * fade), AZURIUM_LIGHT));

            float share = Math.min(1, fed.rate() / (float) Math.max(1, pylon.cap()));
            float spacing = PULSE_SPEED * (PULSE_TICKS_SLOW + (PULSE_TICKS_FAST - PULSE_TICKS_SLOW) * share);
            float phase = (time * PULSE_SPEED + (fed.pos().hashCode() & 0xFF)) % spacing;
            for (float head = phase; head < length + PULSE_LENGTH; head += spacing)
            {
                float start = Math.max(0, head - PULSE_LENGTH) / length;
                float end = Math.min(length, head) / length;
                if (end <= start)
                    continue;
                ribbon(pose, buffer, new Vector3f(from).lerp(to, start), new Vector3f(from).lerp(to, end), PULSE_HALF_WIDTH,
                        ARGB.color((int) (PULSE_ALPHA * fade), AZURIUM_LIGHT));
            }
        }
    }

    /**
     * Dashes lying on the ground where the field's edge meets it, drifting slowly around.
     */
    /**
     * A Deep field's violet thread from its bundle into each portal it reaches through, with pulses running into the portal.
     */
    private static void drawDeepThreads(PoseStack.Pose pose, VertexConsumer buffer, AzuriumPylonTile pylon, Vec3 camera, float time)
    {
        if (pylon.deepReaches().isEmpty())
            return;
        var from = relative(pylon.bundleCenter(), camera);
        for (var middle : pylon.deepReaches())
        {
            var to = relative(middle, camera);
            float length = from.distance(to);
            if (length < 0.1F)
                continue;
            ribbon(pose, buffer, from, to, THREAD_HALF_WIDTH, ARGB.color(DEEP_THREAD_ALPHA, DEEP_LIGHT));
            float phase = (time * PULSE_SPEED) % DEEP_PULSE_SPACING;
            for (float head = phase; head < length + PULSE_LENGTH; head += DEEP_PULSE_SPACING)
            {
                float start = Math.max(0, head - PULSE_LENGTH) / length;
                float end = Math.min(length, head) / length;
                if (end > start)
                    ribbon(pose, buffer, new Vector3f(from).lerp(to, start), new Vector3f(from).lerp(to, end), PULSE_HALF_WIDTH,
                            ARGB.color(DEEP_PULSE_ALPHA, DEEP_MID));
            }
        }
    }

    private static void drawRing(PoseStack.Pose pose, VertexConsumer buffer, BlockPos bundle, FieldState field, float fade, Vec3 camera, float time, int rgb)
    {
        drawRing(pose, buffer, field.ring, bundle.getX() + 0.5, bundle.getZ() + 0.5, Vec3.ZERO, field.radius, fade, camera, time, rgb);
    }

    /**
     * A field's dashed ring, built around cx and cz, drawn moved by {@code shift}, as a walking pylon's follows its wearer between rebuilds. Into
     * {@link VoidHeartRenderTypes#MARKER}.
     */
    public static void drawRing(PoseStack.Pose pose, VertexConsumer buffer, List<@Nullable Vec3> ring, double cx, double cz, Vec3 shift, int radius, float fade,
                                Vec3 camera, float time, int rgb)
    {
        int count = ring.size();
        float circumference = (float) (Math.PI * 2 * radius);
        float drift = time / RING_TURN_TICKS * circumference;
        int color = ARGB.color((int) (RING_ALPHA * fade), rgb);
        var eye = camera.subtract(shift);

        for (int i = 0; i < count; i++)
        {
            var a = ring.get(i);
            var b = ring.get((i + 1) % count);
            if (a == null || b == null)
                continue;
            float along = (i + 0.5F) / count * circumference + drift;
            if (along % (DASH_LENGTH + GAP_LENGTH) >= DASH_LENGTH)
                continue;

            var sideA = radial(a, cx, cz);
            var sideB = radial(b, cx, cz);
            var ra = relative(a, eye);
            var rb = relative(b, eye);
            buffer.addVertex(pose, ra.x - sideA.x, ra.y, ra.z - sideA.z).setColor(color);
            buffer.addVertex(pose, ra.x + sideA.x, ra.y, ra.z + sideA.z).setColor(color);
            buffer.addVertex(pose, rb.x + sideB.x, rb.y, rb.z + sideB.z).setColor(color);
            buffer.addVertex(pose, rb.x - sideB.x, rb.y, rb.z - sideB.z).setColor(color);
        }
    }

    private static Vector3f radial(Vec3 point, double cx, double cz)
    {
        var side = new Vector3f((float) (point.x - cx), 0, (float) (point.z - cz));
        return side.lengthSquared() < 1.0E-6F ? new Vector3f(RING_HALF_WIDTH, 0, 0) : side.normalize().mul(RING_HALF_WIDTH);
    }

    /**
     * Where the sphere of the field meets the ground, one point every quarter block around it; null where no ground is near.
     */
    private static List<@Nullable Vec3> buildRing(Level level, BlockPos bundle, int radius)
    {
        return buildRing(level, Vec3.atCenterOf(bundle), radius);
    }

    /** As {@link #buildRing(Level, BlockPos, int)}, around any point, such as a walking pylon's wearer. */
    public static List<@Nullable Vec3> buildRing(Level level, Vec3 center, int radius)
    {
        double cx = center.x;
        double cy = center.y;
        double cz = center.z;
        int steps = Math.max(16, (int) Math.ceil(Math.PI * 2 * radius / RING_STEP));
        var ring = new ArrayList<@Nullable Vec3>(steps);
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < steps; i++)
        {
            double angle = Math.PI * 2 * i / steps;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double reach = radius;
            double ground = Double.NaN;
            for (int pass = 0; pass < 3; pass++)
            {
                ground = groundAt(level, cursor, cx + cos * reach, cz + sin * reach, cy, radius);
                if (Double.isNaN(ground))
                    break;
                double dy = ground - cy;
                reach = Math.sqrt(Math.max(0, (double) radius * radius - dy * dy));
            }
            ring.add(Double.isNaN(ground) ? null : new Vec3(cx + cos * reach, ground + RING_LIFT, cz + sin * reach));
        }
        return ring;
    }

    /**
     * The top of the ground under a column: down from the bundle's height when there is air, up out of a hill when there isn't.
     */
    private static double groundAt(Level level, BlockPos.MutableBlockPos cursor, double x, double z, double cy, int radius)
    {
        int startY = (int) Math.floor(cy);
        cursor.set(x, startY, z);
        if (!level.isLoaded(cursor))
            return Double.NaN;
        if (solid(level, cursor))
        {
            for (int up = 1; up <= radius; up++)
            {
                cursor.setY(startY + up);
                if (!solid(level, cursor))
                    return startY + up;
            }
            return Double.NaN;
        }
        for (int down = 1; down <= radius; down++)
        {
            cursor.setY(startY - down);
            if (solid(level, cursor))
                return cursor.getY() + level.getBlockState(cursor).getCollisionShape(level, cursor).max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    private static boolean solid(Level level, BlockPos pos)
    {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    ////////////
    // SHAPES //
    ////////////

    /**
     * Camera relative position, subtracted in double so it stays precise far from the world origin.
     */
    private static Vector3f relative(Vec3 position, Vec3 camera)
    {
        return new Vector3f((float) (position.x - camera.x), (float) (position.y - camera.y), (float) (position.z - camera.z));
    }

}
