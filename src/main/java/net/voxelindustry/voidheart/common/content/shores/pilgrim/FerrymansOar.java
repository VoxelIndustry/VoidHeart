package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

/**
 * The Ferryman's Oar, carried in the relic slot ({@link PilgrimRelics}): sprinting, its carrier strides over still water and over the tide of nothing,
 * the coast's and a Ferryman's hall's, as over a floor; slowing to a walk they sink into it. No current or tide draws them, sprinting or not, and a
 * Backwash can strike them but not hold them.
 * <p>
 * Water bears them through vanilla's own standing on fluids ({@code MixinLivingEntityOarStride}); a tide, which is no block, through a floor at its
 * surface added to the player's collisions on both sides ({@code MixinEntityOarTide}), so the server's own check of their moves finds them standing.
 */
public final class FerrymansOar
{
    /** How high over a still water block's foot its carrier stands: over the water's own top, so they aren't in it. */
    public static final VoxelShape WATER_FLOOR = Block.column(16, 0, 15);
    /** How deep under a tide's surface a sprinting carrier still climbs onto it, past the coast's 1.5 over the strand, and how hard it lifts them each tick. */
    public static final double CLIMB      = 2.5;
    public static final double LIFT       = 0.12;
    public static final double LIFT_MOST  = 0.42;
    /** How thick the floor at a tide's surface is, so a carrier falling onto it at speed still lands. */
    private static final double FLOOR_THICK = 0.6;
    /** How far a hall's Ferryman may hover from a carrier and its tide still bear them. */
    private static final double HALL_NEAR   = 48;
    /** Foam kicked up from the tide or spray from water, every so many ticks while striding. */
    public static final int     WAKE_EVERY  = 3;
    private static final int    FOAM        = 0xD4D8F4;

    private FerrymansOar()
    {
    }

    public static boolean carries(Player player)
    {
        return PilgrimRelics.carries(player, VoidHeartItems.FERRYMANS_OAR);
    }

    /** Whether a player strides over water and the tide now: carrying it, sprinting, on foot. */
    public static boolean strides(Player player)
    {
        return player.isSprinting() && !player.isSpectator() && !player.getAbilities().flying && !player.isPassenger() && carries(player);
    }

    /** Whether a fluid bears a player up: still water's top while they stride. */
    public static boolean bears(Player player, FluidState fluid)
    {
        return fluid.is(FluidTags.WATER) && strides(player);
    }

    /** Whether no tide nor current draws a player. */
    public static boolean undrawn(Player player)
    {
        return carries(player);
    }

    /**
     * The surface of the tide a striding player is over, coast's or hall's, or NaN if they aren't over one or don't stride.
     */
    public static double surfaceUnder(Player player)
    {
        if (player.level().dimension() != VoidShores.WORLD_KEY || !strides(player))
            return Double.NaN;
        double time = ShoresClocks.tideTime(player.level());
        // Over the coast's tide, as far out as its sheet lies, not on over the open sea
        if (ShoresTide.inTide(time, ShoresTide.SURFACE - 0.01, player.getZ()))
            return ShoresTide.SURFACE;
        for (var ferryman : player.level().getEntitiesOfClass(Ferryman.class, player.getBoundingBox().inflate(HALL_NEAR)))
        {
            var low = ferryman.hallLow();
            if (ferryman.inTide(player.getX(), low.getY(), player.getZ()))
                return low.getY() + FerrymanTide.DEPTH;
        }
        return Double.NaN;
    }

    /** A floor at the surface of the tide an entity moving through an area stands over, if it is a striding player at or over that surface. */
    public static @Nullable VoxelShape tideFloor(Entity entity, AABB area)
    {
        if (!(entity instanceof Player player))
            return null;
        double surface = surfaceUnder(player);
        if (Double.isNaN(surface) || player.getY() < surface - 1.0E-3)
            return null;
        return Shapes.create(area.minX - 1, surface - FLOOR_THICK, area.minZ - 1, area.maxX + 1, surface, area.maxZ + 1);
    }

    /**
     * On the client, lifts a player sprinting in a tide up onto its surface, and kicks up foam or spray behind them as they stride.
     */
    public static void tickClient(Player player)
    {
        double surface = surfaceUnder(player);
        if (!Double.isNaN(surface))
        {
            double under = surface - player.getY();
            if (under > 1.0E-3 && under < CLIMB)
            {
                var motion = player.getDeltaMovement();
                player.setDeltaMovement(motion.x, Math.max(motion.y, Math.min(LIFT_MOST, under * 0.5 + LIFT)), motion.z);
            }
            else if (under <= 1.0E-3 && player.onGround() && player.tickCount % WAKE_EVERY == 0)
                wake(player, true);
            return;
        }
        if (strides(player) && player.onGround() && player.tickCount % WAKE_EVERY == 0 && player.level().getFluidState(player.blockPosition()).is(FluidTags.WATER))
            wake(player, false);
    }

    private static void wake(Player player, boolean tide)
    {
        var random = player.getRandom();
        for (int i = 0; i < 2; i++)
        {
            double x = player.getX() + (random.nextDouble() - 0.5) * 0.6, z = player.getZ() + (random.nextDouble() - 0.5) * 0.6;
            if (tide)
                player.level().addParticle(new DustParticleOptions(FOAM, 0.9F), x, player.getY() + 0.05, z, 0, 0.02, 0);
            else
                player.level().addParticle(ParticleTypes.SPLASH, x, player.getY() + 0.05, z, 0, 0.05, 0);
        }
    }
}
