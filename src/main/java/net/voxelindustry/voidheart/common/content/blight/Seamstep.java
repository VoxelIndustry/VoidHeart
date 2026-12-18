package net.voxelindustry.voidheart.common.content.blight;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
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
    /** The steps it backs off by until the wielder fits. */
    private static final double BACK   = 0.25;
    /** How far apart along the look the body is tried on its way, less than its width so nothing thin slips between two tries. */
    private static final double SWEEP_STEP = 0.25;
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
        var box = player.getBoundingBox();

        // The whole body is tried along the look, raised onto a floor or a step where it must be, as where it comes out, so it never passes through a block,
        // even one off the middle of its way, nor through a gap narrower than itself
        var route = new ArrayList<Placed>();
        route.add(new Placed(0, box));
        double clear = 0;
        for (double distance = SWEEP_STEP; distance <= BlightBalance.SEAMSTEP_REACH; distance += SWEEP_STEP)
        {
            var body = fitted(level, player, box.move(look.scale(distance)));
            if (body == null)
                break;
            route.add(new Placed(distance, body));
            clear = distance;
        }

        double length = farthest(clear, BlightBalance.SEAMSTEP_REACH, distance -> fitted(level, player, box.move(look.scale(distance))) != null);
        if (length < SHORTEST)
            return false;

        var landing = fitted(level, player, box.move(look.scale(length)));
        var to = new Vec3(feet.x + look.x * length, landing.minY, feet.z + look.z * length);
        var passed = passedThrough(level, player, route.stream().filter(placed -> placed.distance() <= length).map(Placed::body).toList());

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

    /** The body somewhere on its way, this far along the look. */
    private record Placed(double distance, AABB body)
    {
    }

    /** The body raised the least that lets it fit there, or null where no rise up to {@link #MAX_LIFT} does. */
    private static @Nullable AABB fitted(ServerLevel level, Player player, AABB body)
    {
        for (double up = 0; up <= MAX_LIFT; up += LIFT_STEP)
        {
            var raised = body.move(0, up, 0);
            if (level.noCollision(player, raised))
                return raised;
        }
        return null;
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

    /** The foes the wielder's body crosses where it was tried on its way, a little wider than it but no taller, so foes at its feet or head count. */
    private static List<LivingEntity> passedThrough(ServerLevel level, Player player, List<AABB> route)
    {
        double sweep = BlightBalance.SEAMSTEP_SWEEP;
        var swept = route.stream().reduce(AABB::minmax).orElseThrow().inflate(sweep, 0, sweep);
        return level.getEntitiesOfClass(LivingEntity.class, swept, living -> !ThrownBlightSpear.isSpared(living, player)
                && route.stream().anyMatch(body -> body.inflate(sweep, 0, sweep).intersects(living.getBoundingBox())));
    }
}
