package net.voxelindustry.voidheart.common.content.kleinstar;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * What a Klein Star leaves on the blocks around its burst. Every face of a full block that the burst shone on stays lit for a while, and whatever living
 * comes near one is left Radiant again. Nothing is placed in the world and none of it is saved: the server only remembers where bursts happened, and each
 * client works out the same faces to draw from {@link #lit}.
 * <p>
 * What moves as it burns, as a Furious Sun Mouth's beam does, lights its faces through {@link #light} instead: each face is remembered once, however often it is
 * lit again, until a while after the last time.
 */
public final class RadiantCover
{
    // The ray to a face ends this far off it, so the face's own block does not stand in its way
    private static final double FACE_LIFT = 0.05;

    private record Cover(ResourceKey<Level> dimension, Vec3 center, double radius, long until)
    {
    }

    private static final List<Cover> COVERS = new ArrayList<>();

    /** Until when each face was last lit by something that moves, by its block, then by which way it faces. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, long[]>> SWEPT = new HashMap<>();

    private RadiantCover()
    {
    }

    public static void add(ServerLevel level, Vec3 center, double radius)
    {
        COVERS.add(new Cover(level.dimension(), center, radius, level.getServer().getTickCount() + KleinStarBalance.COVER_TICKS));
    }

    /** Lights the faces round a place, which something that moves shines on now, and tells everyone near enough to see them. */
    public static void light(ServerLevel level, Vec3 center, double radius)
    {
        long until = level.getServer().getTickCount() + KleinStarBalance.COVER_TICKS;
        var swept = SWEPT.computeIfAbsent(level.dimension(), dimension -> new HashMap<>());
        faces(level, center, radius, (pos, face) -> swept.computeIfAbsent(pos.immutable(), lit -> new long[Direction.values().length])[face.ordinal()] = until);
        var payload = new RadiantCoverPayload(center, (float) radius);
        PlayerLookup.around(level, center, KleinStarBalance.SEEN_RANGE).forEach(viewer -> ServerPlayNetworking.send(viewer, payload));
    }

    /** Every face lit from there, see {@link #lit}. The place handed over is only good while it is. */
    public static void faces(BlockGetter level, Vec3 center, double radius, BiConsumer<BlockPos, Direction> each)
    {
        int reach = Mth.ceil(radius);
        var middle = BlockPos.containing(center);
        for (var pos : BlockPos.betweenClosed(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach)))
        {
            if (!level.getBlockState(pos).isSolidRender())
                continue;
            for (var face : Direction.values())
                if (lit(level, pos, face, center, radius))
                    each.accept(pos, face);
        }
    }

    /** How many faces what moves has lit in a level and are still lit, for game tests. */
    public static int swept(ServerLevel level)
    {
        long now = level.getServer().getTickCount();
        return SWEPT.getOrDefault(level.dimension(), Map.of()).values().stream().mapToInt(untils -> (int) Arrays.stream(untils).filter(until -> until > now).count()).sum();
    }

    public static void clear()
    {
        COVERS.clear();
        SWEPT.clear();
    }

    public static void tickServer(MinecraftServer server)
    {
        if (COVERS.isEmpty() && SWEPT.isEmpty())
            return;
        long now = server.getTickCount();
        COVERS.removeIf(cover -> cover.until() <= now);
        // Each tick, as every client does, so what burns is what is drawn
        for (var dimension : List.copyOf(SWEPT.keySet()))
        {
            var level = server.getLevel(dimension);
            var swept = SWEPT.get(dimension);
            if (level != null)
                swept.entrySet().removeIf(block -> !stillLit(level, block.getKey(), block.getValue(), now));
            if (level == null || swept.isEmpty())
                SWEPT.remove(dimension);
        }
        if (now % KleinStarBalance.COVER_INTERVAL != 0)
            return;

        for (var cover : COVERS)
        {
            var level = server.getLevel(cover.dimension());
            if (level == null)
                continue;
            double reach = cover.radius() + KleinStarBalance.COVER_REACH;
            for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(cover.center(), reach * 2, reach * 2, reach * 2), LivingEntity::isAlive))
            {
                if (!living.isSpectator() && near(level, living.getBoundingBox(), cover.center(), cover.radius()))
                    living.addEffect(new MobEffectInstance(VoidHeartEffects.RADIANT, KleinStarBalance.RADIANT_TICKS));
            }
        }
        SWEPT.forEach((dimension, swept) -> burnBeside(server.getLevel(dimension), swept));
    }

    /** Puts out each of a block's faces whose time is up or that something now covers, for good. @return whether any is left */
    private static boolean stillLit(ServerLevel level, BlockPos pos, long[] untils, long now)
    {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).isSolidRender())
            return false;
        boolean any = false;
        for (var face : Direction.values())
        {
            if (untils[face.ordinal()] == 0)
                continue;
            // Never loading what lies beside it, over the edge of a chunk
            if (untils[face.ordinal()] > now && level.isLoaded(pos.relative(face)) && !level.getBlockState(pos.relative(face)).isSolidRender())
                any = true;
            else
                untils[face.ordinal()] = 0;
        }
        return any;
    }

    private static void burnBeside(ServerLevel level, Map<BlockPos, long[]> lit)
    {
        var burnt = new HashSet<LivingEntity>();
        lit.forEach((pos, untils) -> burnt.addAll(level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(KleinStarBalance.COVER_REACH),
                living -> living.isAlive() && !living.isSpectator() && beside(living.getBoundingBox(), pos, untils))));
        for (var living : burnt)
            living.addEffect(new MobEffectInstance(VoidHeartEffects.RADIANT, KleinStarBalance.RADIANT_TICKS));
    }

    /** Whether a body is within reach of any of a block's faces still lit. */
    static boolean beside(AABB body, BlockPos pos, long[] untils)
    {
        for (var face : Direction.values())
        {
            // The block, flattened onto that face
            var way = face.getUnitVec3i();
            var flat = new AABB(pos.getX() + Math.max(way.getX(), 0), pos.getY() + Math.max(way.getY(), 0), pos.getZ() + Math.max(way.getZ(), 0),
                    pos.getX() + 1 + Math.min(way.getX(), 0), pos.getY() + 1 + Math.min(way.getY(), 0), pos.getZ() + 1 + Math.min(way.getZ(), 0));
            if (untils[face.ordinal()] != 0 && flat.inflate(KleinStarBalance.COVER_REACH).intersects(body))
                return true;
        }
        return false;
    }

    /**
     * @return whether a body is close enough to a lit face to burn
     */
    public static boolean near(BlockGetter level, AABB body, Vec3 center, double radius)
    {
        var reach = body.inflate(KleinStarBalance.COVER_REACH);
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(reach.minX, reach.minY, reach.minZ), BlockPos.containing(reach.maxX, reach.maxY, reach.maxZ)))
        {
            if (!level.getBlockState(pos).isSolidRender())
                continue;
            for (var face : Direction.values())
                if (lit(level, pos, face, center, radius))
                    return true;
        }
        return false;
    }

    /**
     * @return whether a burst at the center lit this face: an open face of a full block within the blast, turned toward the burst with nothing between
     */
    public static boolean lit(BlockGetter level, BlockPos pos, Direction face, Vec3 center, double radius)
    {
        if (!level.getBlockState(pos).isSolidRender() || level.getBlockState(pos.relative(face)).isSolidRender())
            return false;

        var normal = Vec3.atLowerCornerOf(face.getUnitVec3i());
        var faceCenter = Vec3.atCenterOf(pos).add(normal.scale(0.5));
        var toBurst = center.subtract(faceCenter);
        if (toBurst.lengthSqr() > radius * radius || toBurst.dot(normal) <= 0)
            return false;

        var hit = level.clip(new ClipContext(center, faceCenter.add(normal.scale(FACE_LIFT)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }
}
