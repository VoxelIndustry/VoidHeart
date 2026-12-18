package net.voxelindustry.voidheart.common.content.blight;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoublePredicate;

/**
 * The warp rapier's art: its wielder steps into the seam between places and out of it further along their look, through foes but never through blocks,
 * puncturing each foe they pass, and nothing reaches them for the few ticks they are in the seam.
 */
public final class Seamstep
{
    /** How far back from a block the wielder comes out, and the steps it backs off by until they fit. */
    private static final double MARGIN = 0.35;
    private static final double BACK   = 0.25;
    /** A step shorter than this is no step: facing a wall, the art is not spent. */
    private static final double SHORTEST = 1;
    /** How far the wielder may come out raised over where the look led, onto the floor or a step, and the rises tried. */
    private static final double MAX_LIFT  = 1.25;
    private static final double LIFT_STEP = 0.0625;

    /** Game time until which each wielder is out of reach. Not saved: it lasts a few ticks. */
    private static final Map<UUID, Long> UNTOUCHABLE = new HashMap<>();

    private Seamstep()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof Player player) || !isUntouchable(player));
        // A world left and another opened in the same game keeps none of it, since their clocks differ
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> UNTOUCHABLE.clear());
    }

    public static boolean isUntouchable(Player player)
    {
        var until = UNTOUCHABLE.get(player.getUUID());
        if (until == null)
            return false;
        long left = until - player.level().getGameTime();
        if (left > 0 && left <= BlightBalance.SEAMSTEP_UNTOUCHABLE_TICKS)
            return true;
        UNTOUCHABLE.remove(player.getUUID());
        return false;
    }

    /**
     * Steps a wielder through the seam along their look.
     *
     * @return whether they stepped
     */
    public static boolean step(ServerPlayer player)
    {
        var level = player.level();
        var look = player.getLookAngle();
        var feet = player.position();

        // The middle and the eye must both be clear, or the body would pass through what the eye passes over. What stands lower is stepped up onto.
        double clear = BlightBalance.SEAMSTEP_REACH;
        for (double height : new double[] { player.getBbHeight() * 0.5, player.getEyeHeight() })
        {
            var from = feet.add(0, height, 0);
            var hit = level.clip(new ClipContext(from, from.add(look.scale(BlightBalance.SEAMSTEP_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS)
                clear = Math.min(clear, hit.getLocation().distanceTo(from) - MARGIN);
        }

        // Looking a little down, the wielder comes out on the floor ahead rather than in it
        var box = player.getBoundingBox();
        double[] lift = { 0 };
        double length = farthest(clear, BlightBalance.SEAMSTEP_REACH, distance ->
        {
            for (double up = 0; up <= MAX_LIFT; up += LIFT_STEP)
            {
                if (level.noCollision(player, box.move(look.scale(distance)).move(0, up, 0)))
                {
                    lift[0] = up;
                    return true;
                }
            }
            return false;
        });
        if (length < SHORTEST)
            return false;

        var to = feet.add(look.scale(length)).add(0, lift[0], 0);
        var passed = passedThrough(level, player, box, look.scale(length));

        level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 0.5F);
        player.teleportTo(to.x, to.y, to.z);
        player.resetFallDistance();
        UNTOUCHABLE.put(player.getUUID(), level.getGameTime() + BlightBalance.SEAMSTEP_UNTOUCHABLE_TICKS);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.5F, 2);

        for (var foe : passed)
        {
            for (int i = 0; i < BlightBalance.SEAMSTEP_PUNCTURES; i++)
                RapierStrikes.puncture(level, foe, player.getUUID(), RapierStrikes.anySlit(foe.getRandom()), true);
        }
        return true;
    }

    /**
     * How far along the look the wielder comes out: as far as is clear, backing off until they fit.
     *
     * @param clear how far the way is free of blocks
     * @param fits  whether the wielder fits that far along
     * @return the distance, or 0 when they fit nowhere
     */
    public static double farthest(double clear, double reach, DoublePredicate fits)
    {
        for (double distance = Math.min(clear, reach); distance >= SHORTEST; distance -= BACK)
        {
            if (fits.test(distance))
                return distance;
        }
        return 0;
    }

    /** The foes whose boxes the wielder's sweep crosses on the way. */
    private static List<LivingEntity> passedThrough(ServerLevel level, Player player, AABB box, Vec3 path)
    {
        var swept = box.expandTowards(path).inflate(BlightBalance.SEAMSTEP_SWEEP);
        var from = box.getCenter();
        var to = from.add(path);
        double reach = box.getXsize() * 0.5 + BlightBalance.SEAMSTEP_SWEEP;
        return level.getEntitiesOfClass(LivingEntity.class, swept, living ->
        {
            if (ThrownBlightSpear.isSpared(living, player))
                return false;
            var around = living.getBoundingBox().inflate(reach);
            return around.contains(from) || around.clip(from, to).isPresent();
        });
    }
}
