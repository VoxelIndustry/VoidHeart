package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The last way in for a mob sent at something shut away behind what nothing breaks: down through the ground, and up again beside it. */
public final class Resurfacing
{
    private static final int    TRIES  = 48;
    private static final double NEAR   = 1;
    private static final double SPREAD = 6;
    private static final int    CLIMB  = 2;

    private Resurfacing()
    {
    }

    /** @return a free spot near an objective, with nothing between them, or null if none was found this time */
    public static @Nullable Vec3 spot(ServerLevel level, Mob mob, Entity objective)
    {
        var random = level.getRandom();
        double nearest = (objective.getBbWidth() + mob.getBbWidth()) / 2 + NEAR;
        var goal = objective.getBoundingBox().getCenter();
        for (int attempt = 0; attempt < TRIES; attempt++)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = nearest + random.nextDouble() * SPREAD;
            int up = random.nextInt(CLIMB * 2 + 1) - CLIMB;
            var feet = BlockPos.containing(objective.getX() + Math.cos(angle) * distance, objective.getY() + up, objective.getZ() + Math.sin(angle) * distance);
            if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP) || !level.getFluidState(feet).isEmpty())
                continue;
            var spot = Vec3.atBottomCenterOf(feet);
            if (!level.noCollision(mob, mob.getDimensions(mob.getPose()).makeBoundingBox(spot)) || mob instanceof VoidMonster monster && !monster.mayGoTo(spot))
                continue;
            var eye = spot.add(0, mob.getEyeHeight(), 0);
            if (level.clip(new ClipContext(eye, goal, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS)
                return spot;
        }
        return null;
    }

    /** Sinks a mob away and brings it up beside an objective. @return whether it found somewhere to come up */
    static boolean resurface(ServerLevel level, Mob mob, Entity objective)
    {
        var spot = spot(level, mob, objective);
        if (spot == null)
            return false;
        show(level, mob);
        if (mob instanceof CrawlerMonster crawler)
            crawler.letGo();
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        mob.teleportTo(spot.x, spot.y, spot.z);
        show(level, mob);
        return true;
    }

    /** Souls rise where a mob sinks into the ground or comes out of it. */
    public static void show(ServerLevel level, Mob mob)
    {
        level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY() + 0.2, mob.getZ(), 8, 0.35, 0.4, 0.35, 0.03);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 0.35F, 1.4F + level.getRandom().nextFloat() * 0.2F);
    }
}
