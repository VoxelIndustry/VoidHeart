package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/**
 * The warp scythe's active: every warp wraith its wielder keeps stoops on the foe they look at, the nearest first and the rest a few ticks apart, each
 * passing through it for a heavy blow and spent, while the foe is held still. See {@link HarvestWraith#stoop}.
 */
public final class Gathering
{
    /** How far the stain under the foe reaches past its sides, how fast it spreads, and how long it stays after the last wraith's turn comes. */
    private static final float STAIN_REACH  = 0.7F;
    private static final int   STAIN_GROW   = 4;
    private static final int   STAIN_LINGER = 20;
    /** How far toward its middle the foe's body is looked at, past the face nearest the aim. */
    private static final double SIGHT_INSET = 0.1;

    private Gathering()
    {
    }

    /** Calls the wielder's wraiths onto the foe they look at, unless there is none, or no wraith to call. */
    public static boolean call(ServerLevel level, ServerPlayer wielder)
    {
        var foe = lookedAt(level, wielder);
        if (foe == null)
            return false;
        var host = HarvestWraith.gatherable(level, wielder);
        if (host.isEmpty())
            return false;
        host.sort(Comparator.comparingDouble(wraith -> wraith.distanceToSqr(foe)));
        long now = level.getGameTime();
        for (var order = 0; order < host.size(); order++)
            host.get(order).stoop(foe, now + Harvest.stoopDelay(order));
        // The ink the hands rise out of round its feet, lasting about as long as the host takes to fall on it
        float radius = foe.getBbWidth() / 2 + STAIN_REACH;
        WraithStain.under(level, foe.position(), radius, STAIN_GROW, Harvest.stoopDelay(host.size() - 1) + STAIN_LINGER);
        level.playSound(null, wielder.getX(), wielder.getY(), wielder.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.4F, 0.4F);
        return true;
    }

    /** The nearest foe along the wielder's look within reach, short of the first block in the way, never one the blights spare. */
    static @Nullable LivingEntity lookedAt(ServerLevel level, ServerPlayer wielder)
    {
        var eye = wielder.getEyePosition();
        var end = eye.add(wielder.getLookAngle().scale(BlightBalance.GATHERING_REACH));
        var wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, wielder));
        if (wall.getType() != HitResult.Type.MISS)
            end = wall.getLocation();

        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(BlightBalance.GATHERING_AIM_SLACK + 1)))
        {
            if (ThrownBlightSpear.isSpared(living, wielder))
                continue;
            var hit = living.getBoundingBox().inflate(BlightBalance.GATHERING_AIM_SLACK).clip(eye, end);
            // The slack only forgives the aim: the foe itself must stand in sight, not just behind the block the look stops at
            if (hit.isEmpty() || !inSight(level, wielder, eye, living, hit.get()))
                continue;
            double distance = eye.distanceToSqr(hit.get());
            if (distance < best)
            {
                best = distance;
                nearest = living;
            }
        }
        return nearest;
    }

    /** Whether the foe's own body, where it is nearest the aim, is in sight of the eye. */
    private static boolean inSight(ServerLevel level, ServerPlayer wielder, Vec3 eye, LivingEntity foe, Vec3 aim)
    {
        var body = foe.getBoundingBox();
        // A little into the body, so a point on its face where it meets the floor isn't taken for the floor in the way
        var nearest = new Vec3(Mth.clamp(aim.x, body.minX, body.maxX), Mth.clamp(aim.y, body.minY, body.maxY), Mth.clamp(aim.z, body.minZ, body.maxZ))
                .lerp(body.getCenter(), SIGHT_INSET);
        return level.clip(new ClipContext(eye, nearest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, wielder)).getType() == HitResult.Type.MISS;
    }
}
