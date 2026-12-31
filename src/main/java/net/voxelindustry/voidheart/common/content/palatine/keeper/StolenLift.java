package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

/**
 * The lift a Nightjar takes from whoever it passes through, a third at a time, however they fly: a glider sinks quicker, wings and belts are weighed down,
 * a mount too, and with the last third gone nothing holds them up a while. It comes back whole on its own. Kept as an effect, whose strength is how many
 * thirds are gone, so both sides move them alike. The numbers are pure and unit tested.
 */
public final class StolenLift
{
    public static final int THIRDS = 3;
    /** How long it takes to come back after one pass, and after the one that takes the last of it. */
    public static final int KEPT_TICKS = 200;
    public static final int DROP_TICKS = 60;

    /** What a flyer is pulled down by each tick for each third gone: a third of what climbing gives them. */
    private static final double PULL = 0.05;
    /** The same for a mount in the air, which slows far less on its own. */
    private static final double MOUNT_PULL = 0.012;
    /** How much more of its weight a glider feels for each third gone. */
    private static final double WEIGHT = 0.4;

    private StolenLift()
    {
    }

    public static double pull(int taken)
    {
        return PULL * taken;
    }

    public static double mountPull(int taken)
    {
        return MOUNT_PULL * taken;
    }

    public static double weight(int taken)
    {
        return 1 + WEIGHT * taken;
    }

    /** How many thirds are gone after one more pass. With all of it gone, what comes back is whole. */
    public static int after(int taken)
    {
        return Math.min(THIRDS, taken + 1);
    }

    /** How many thirds of a flyer's lift are gone. */
    public static int taken(LivingEntity flyer)
    {
        var effect = flyer.getEffect(VoidHeartEffects.STOLEN_LIFT);
        return effect == null ? 0 : Math.min(THIRDS, effect.getAmplifier() + 1);
    }

    /** Whether nothing holds them up. */
    public static boolean dropped(LivingEntity flyer)
    {
        return taken(flyer) >= THIRDS;
    }

    /** Takes a third from a player and whatever carries them. */
    static void take(Player player)
    {
        int taken = after(taken(player));
        weigh(player, taken);
        if (player.getVehicle() instanceof LivingEntity mount)
        {
            // What it lost under another rider is still gone
            int carried = carried(taken, taken(mount));
            weigh(mount, carried);
            // An abomination folds its wings and falls with its rider, as a scorpion does; anything else that flies on its own shakes them off
            if (carried >= THIRDS && !fallsWithRider(mount))
                player.stopRiding();
        }
        if (taken >= THIRDS)
            ground(player);
    }

    /** How many thirds a mount has lost after a pass through it and a rider who has lost so many with it. */
    static int carried(int rider, int mount)
    {
        return Math.max(rider, after(mount));
    }

    /** Takes all of it at once from a player in the air. */
    public static void strip(Player player)
    {
        weigh(player, THIRDS);
        ground(player);
    }

    private static void weigh(LivingEntity flyer, int taken)
    {
        weigh(flyer, taken, taken >= THIRDS ? DROP_TICKS : KEPT_TICKS);
    }

    private static void weigh(LivingEntity flyer, int taken, int ticks)
    {
        // Taken off first, as a stronger one would otherwise give way to what was left of the weaker
        flyer.removeEffect(VoidHeartEffects.STOLEN_LIFT);
        flyer.addEffect(new MobEffectInstance(VoidHeartEffects.STOLEN_LIFT, ticks, taken - 1, false, false, true));
    }

    private static void ground(Player player)
    {
        player.removeEffect(MobEffects.LEVITATION);
        if (player.isFallFlying())
            player.stopFallFlying();
        var abilities = player.getAbilities();
        if (!abilities.flying)
            return;
        abilities.flying = false;
        player.onUpdateAbilities();
    }

    /** Whether what carries a player is flying with them, a wearer of the Void Armor with them on their shoulder included, or what that wearer rides. */
    static boolean airborne(Entity mount)
    {
        if (mount instanceof Player carrier && carrier.getVehicle() != null)
            return airborne(carrier.getVehicle());
        return (mount instanceof Player carrier ? carrier.getAbilities().flying : mount.isFlyingVehicle()) && !mount.onGround();
    }

    private static boolean fallsWithRider(LivingEntity mount)
    {
        return mount instanceof Abomination || mount instanceof KernacianScorpion;
    }

    /** Keeps a player whose lift is gone from taking off again, on another's wings either. */
    static void hold(ServerPlayer player)
    {
        // Nothing lifts a creature it was taken from either, whoever rides it
        if (player.getVehicle() instanceof Abomination carrier && dropped(carrier))
            carrier.removeEffect(MobEffects.LEVITATION);
        if (!dropped(player) || player.isCreative() || player.isSpectator())
            return;
        ground(player);
        if (!(player.getVehicle() instanceof LivingEntity mount) || dropped(mount) || !airborne(mount))
            return;
        if (fallsWithRider(mount))
            weigh(mount, THIRDS, player.getEffect(VoidHeartEffects.STOLEN_LIFT).getDuration());
        else
            player.stopRiding();
    }
}
