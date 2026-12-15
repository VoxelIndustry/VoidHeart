package net.voxelindustry.voidheart.client.render.keep;

import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlocks;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPiece;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.ApostleBalance;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.HallUnmaking;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.KeepApostles;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the Apostle's hall coming apart, on every client the server told: dust sifting from over a slab, a screen or a flight for a second, then the
 * thing turning about its hinge as one body, in stutters with a grinding at each, and landing with a clang where the server's blocks take its place.
 * <p>
 * The body is the side it leaves, tesselated once as a rising piece is and replayed through the moving block render types each frame, turned rigidly
 * about the unit's pivot; the server has already cleared that side, so nothing is drawn twice. A few hundred quads at most.
 */
public final class HallFoldRender
{
    // How the turn goes: shares of its time and of its angle at each stop, and how long a stop holds; the last leg falls faster
    private static final float[] LEG_ENDS   = { 0.3F, 0.4F, 0.68F, 0.76F, 1 };
    private static final float[] LEG_ANGLES = { 0.28F, 0.28F, 0.62F, 0.62F, 1 };
    /** How long it is drawn after landing at most, if the server's blocks are slow to show. */
    private static final int     LANDING_GRACE = 40;
    private static final int     SIFT_EVERY    = 2;
    private static final int     SIFT_MOST     = 5;
    private static final int     CEILING_REACH = 6;
    private static final int     SAMPLES       = 6;
    private static final float   SOUND_VOLUME  = 2F;
    private static final float   GRIND_PITCH   = 0.5F;
    private static final float   LAND_PITCH    = 0.5F;

    private static final Map<Long, Fold> FOLDS = new HashMap<>();

    private HallFoldRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(KeepApostles.Payload.TYPE, (payload, context) -> receive(payload));
        ClientTickEvents.END_CLIENT_TICK.register(HallFoldRender::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(HallFoldRender::collectSubmits);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(FOLDS::clear));
    }

    static void receive(KeepApostles.Payload payload)
    {
        var units = payload.hall().units();
        if (payload.unit() < 0 || payload.unit() >= units.size())
            return;
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        long key = (long) payload.x() << 40 ^ (long) payload.z() << 12 ^ payload.unit();
        FOLDS.put(key, new Fold(level, new BlockPos(payload.x(), payload.base(), payload.z()), units.get(payload.unit()), payload.back(), payload.start()));
    }

    /** How many units this client is drawing coming apart or back, for tests. */
    public static int foldingCount()
    {
        return FOLDS.size();
    }

    /**
     * How far through its angle a unit stands a share of the way through its turn: three legs with a stop between each, the last falling like a slab
     * let go.
     */
    static float turned(float share)
    {
        share = Mth.clamp(share, 0, 1);
        float from = 0, angle = 0;
        for (int leg = 0; leg < LEG_ENDS.length; leg++)
        {
            if (share <= LEG_ENDS[leg])
            {
                float within = (share - from) / (LEG_ENDS[leg] - from);
                float eased = leg == LEG_ENDS.length - 1 ? within * within : Mth.sin(within * Mth.HALF_PI);
                return Mth.lerp(eased, angle, LEG_ANGLES[leg]);
            }
            from = LEG_ENDS[leg];
            angle = LEG_ANGLES[leg];
        }
        return 1;
    }

    /** Whether a unit is moving a share of the way through its turn, or held at a stop. */
    private static boolean moving(float share)
    {
        for (int leg = 0; leg < LEG_ENDS.length; leg++)
        {
            if (share <= LEG_ENDS[leg])
                return leg == 0 || LEG_ANGLES[leg] != LEG_ANGLES[leg - 1];
        }
        return false;
    }

    private static void tick(Minecraft client)
    {
        var level = client.level;
        if (level == null)
        {
            FOLDS.clear();
            return;
        }
        long now = level.getGameTime();
        var iterator = FOLDS.values().iterator();
        while (iterator.hasNext())
        {
            var fold = iterator.next();
            // A fold belongs to the level it was told in: going through a portal or rejoining leaves it behind
            if (fold.level != level)
            {
                iterator.remove();
                continue;
            }
            int ticks = (int) (now - fold.start);
            int landsAt = ApostleBalance.FOLD_DUST + ApostleBalance.FOLD_TURN;
            if (ticks > landsAt + LANDING_GRACE)
            {
                iterator.remove();
                continue;
            }
            if (!fold.landed && ticks >= landsAt && fold.landingShown(level))
                fold.landed = true;
            effects(level, fold, ticks);
        }
    }

    private static void effects(ClientLevel level, Fold fold, int ticks)
    {
        if (ticks == fold.lastEffects)
            return;
        fold.lastEffects = ticks;
        var random = level.getRandom();
        int turnAt = ApostleBalance.FOLD_DUST;
        int landsAt = turnAt + ApostleBalance.FOLD_TURN;
        if (ticks == 0)
            sound(level, fold, SoundEvents.GRAVEL_BREAK, 0.5F, 0.6F);
        if (ticks < turnAt && ticks % SIFT_EVERY == 0)
            sift(level, fold, random, Math.min(SIFT_MOST, fold.cells.size() / 3 + 1));
        if (ticks >= turnAt && ticks < landsAt)
        {
            float share = (ticks - turnAt) / (float) ApostleBalance.FOLD_TURN;
            boolean moving = moving(share);
            if (moving && !fold.wasMoving)
                sound(level, fold, SoundEvents.GRINDSTONE_USE, GRIND_PITCH + random.nextFloat() * 0.1F, 1);
            if (!moving && fold.wasMoving)
                sound(level, fold, SoundEvents.DEEPSLATE_PLACE, 0.6F, 0.6F);
            fold.wasMoving = moving;
            if (random.nextInt(3) == 0)
                sift(level, fold, random, 1);
        }
        if (ticks == landsAt)
        {
            sound(level, fold, SoundEvents.ANVIL_LAND, LAND_PITCH, 0.8F);
            sound(level, fold, SoundEvents.DEEPSLATE_PLACE, 0.5F, 1);
            for (int each = 0; each < Math.min(16, fold.cells.size()); each++)
            {
                var cell = fold.landing.get(random.nextInt(fold.landing.size()));
                level.addParticle(ParticleTypes.DUST_PLUME, cell.getX() + random.nextDouble(), cell.getY() + random.nextDouble(), cell.getZ() + random.nextDouble(),
                        (random.nextDouble() - 0.5) * 0.06, 0.03, (random.nextDouble() - 0.5) * 0.06);
            }
        }
    }

    /** Dust falling from whatever stands over the body's cells: the ceiling over a slab or a screen, the flight over a flight. */
    private static void sift(ClientLevel level, Fold fold, RandomSource random, int count)
    {
        if (fold.cells.isEmpty())
            return;
        var pos = new BlockPos.MutableBlockPos();
        for (int each = 0; each < count; each++)
        {
            var cell = fold.cells.get(random.nextInt(fold.cells.size()));
            BlockState over = null;
            for (int up = 1; up <= CEILING_REACH; up++)
            {
                pos.set(cell.getX(), cell.getY() + up, cell.getZ());
                var state = level.getBlockState(pos);
                if (!state.isAir())
                {
                    over = state;
                    break;
                }
            }
            if (over == null)
                continue;
            level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, over), pos.getX() + random.nextDouble(), pos.getY() - 0.05,
                    pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }

    private static void sound(ClientLevel level, Fold fold, SoundEvent sound, float pitch, float volume)
    {
        level.playLocalSound(fold.centre.x, fold.centre.y, fold.centre.z, sound, SoundSource.HOSTILE, SOUND_VOLUME * volume, pitch, false);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        if (FOLDS.isEmpty())
            return;
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = level.getGameTime();
        for (var fold : FOLDS.values())
        {
            if (fold.level != level)
                continue;
            float ticks = now - fold.start + partial;
            if (ticks < ApostleBalance.FOLD_DUST || fold.landed || fold.piece == null)
                continue;
            if (fold.mesh == null)
                fold.mesh = RisingPieceMesh.build(level, fold.origin, fold.piece);
            var mesh = fold.mesh;
            var unit = fold.unit;
            float share = (ticks - ApostleBalance.FOLD_DUST) / ApostleBalance.FOLD_TURN;
            float angle = unit.degrees() * turned(share) * (fold.back ? -1 : 1);

            poseStack.pushPose();
            poseStack.translate(fold.origin.getX() - camera.x, fold.origin.getY() - camera.y, fold.origin.getZ() - camera.z);
            var pivot = unit.pivot();
            var axis = unit.axis();
            poseStack.translate(pivot[0], pivot[1], pivot[2]);
            poseStack.rotate(Axis.of(new Vector3f((float) axis[0], (float) axis[1], (float) axis[2])).rotationDegrees(angle));
            poseStack.translate(-pivot[0], -pivot[1], -pivot[2]);
            if (!mesh.solid.isEmpty())
                collector.submitCustomGeometry(poseStack, RenderTypes.solidMovingBlock(), (pose, buffer) -> mesh.replay(mesh.solid, pose, buffer));
            if (!mesh.cutout.isEmpty())
                collector.submitCustomGeometry(poseStack, RenderTypes.cutoutMovingBlock(), (pose, buffer) -> mesh.replay(mesh.cutout, pose, buffer));
            poseStack.popPose();
        }
    }

    /** One unit of a hall coming apart, or back, on this client. */
    private static final class Fold
    {
        final ClientLevel       level;
        final BlockPos          origin;
        final HallUnmaking.Unit unit;
        final boolean           back;
        final long              start;
        /** The side it leaves, as a piece to tesselate, or null if nothing of it moves. */
        final @Nullable KeepPiece piece;
        /** Where the side it leaves stands, for dust. */
        final List<BlockPos>    cells   = new ArrayList<>();
        /** Where the side it lands on stands, and what stands there, to see the server's blocks come in. */
        final List<BlockPos>    landing = new ArrayList<>();
        final List<BlockState>  expected = new ArrayList<>();
        final Vec3              centre;
        @Nullable RisingPieceMesh mesh;
        boolean landed;
        boolean wasMoving;
        int     lastEffects = Integer.MIN_VALUE;

        Fold(ClientLevel level, BlockPos origin, HallUnmaking.Unit unit, boolean back, long start)
        {
            this.level = level;
            this.origin = origin;
            this.unit = unit;
            this.back = back;
            this.start = start;

            int[] leaving = unit.body(back);
            int[] codes = back ? unit.to() : unit.from();
            int[] places = new int[leaving.length];
            int[] bodyCodes = new int[leaving.length];
            int bottom = Integer.MAX_VALUE, top = Integer.MIN_VALUE;
            double sumX = 0, sumY = 0, sumZ = 0;
            for (int i = 0; i < leaving.length; i++)
            {
                int at = leaving[i];
                places[i] = unit.places()[at];
                bodyCodes[i] = codes[at];
                int y = KeepPlan.y(places[i]);
                bottom = Math.min(bottom, y);
                top = Math.max(top, y);
                var cell = origin.offset(KeepPlan.x(places[i]), y, KeepPlan.z(places[i]));
                cells.add(cell);
                sumX += cell.getX() + 0.5;
                sumY += cell.getY() + 0.5;
                sumZ += cell.getZ() + 0.5;
            }
            piece = leaving.length == 0 ? null : new KeepPiece(-1, "hall_fold", KeepStage.CITY, false, places, bodyCodes, new int[0], bottom, top);
            int count = Math.max(1, leaving.length);
            centre = new Vec3(sumX / count, sumY / count, sumZ / count);

            int[] arriving = unit.body(!back);
            int[] landCodes = back ? unit.from() : unit.to();
            int stride = Math.max(1, arriving.length / SAMPLES);
            for (int i = 0; i < arriving.length; i++)
            {
                int at = arriving[i];
                int place = unit.places()[at];
                var cell = origin.offset(KeepPlan.x(place), KeepPlan.y(place), KeepPlan.z(place));
                landing.add(cell);
                if (i % stride == 0 && expected.size() < SAMPLES && KeepBlock.of(landCodes[at]) != KeepBlock.AIR)
                    expected.add(KeepBlocks.state(landCodes[at]));
                else if (i % stride == 0 && expected.size() < SAMPLES)
                    expected.add(null);
            }
            if (landing.isEmpty())
                landing.add(origin.offset((int) Math.floor(centre.x) - origin.getX(), (int) Math.floor(centre.y) - origin.getY(), (int) Math.floor(centre.z) - origin.getZ()));
        }

        /** Whether the server's blocks have come in where it lands, judged on a few of them. */
        boolean landingShown(ClientLevel level)
        {
            int stride = Math.max(1, landing.size() / SAMPLES);
            for (int i = 0, sample = 0; i < landing.size() && sample < expected.size(); i += stride, sample++)
            {
                var want = expected.get(sample);
                if (want != null && level.getBlockState(landing.get(i)).getBlock() != want.getBlock())
                    return false;
            }
            return true;
        }
    }
}
