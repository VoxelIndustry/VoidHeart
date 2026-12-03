package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Red and fleshy motes swarming over infested ground. They drift there round every player who comes near, and fall on any player flying over it:
 * gliding, flying or hanging off the ground for a while. Those they bite and drag, so crossing infested land by air costs dear.
 */
public final class Swarm
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "swarm"));

    private static final int STEP      = 5;
    private static final int RED       = 0xA01828;
    private static final int FLESH     = 0xC0505A;
    // Clouds over the ground: one to each stretch this wide, wandering at this rate, of this many motes each step, spread this far round their middle
    private static final int    CLOUD_CELL   = 12;
    private static final double CLOUD_DRIFT  = 0.01;
    private static final int    CLOUD_MOTES  = 6;
    private static final double CLOUD_SPREAD = 0.7;
    private static final float  MOTE_SCALE   = 0.5F;
    // Motes closing on a flier: many and fine, since they pass close to the eye
    private static final int    ATTACKING    = 30;
    private static final float  ATTACK_SCALE = 0.3F;

    // How long each player has hung in the air off the ground
    private static final Map<UUID, Integer> AIRBORNE = new HashMap<>();

    private Swarm()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % STEP == 0)
                tick(level);
        });
    }

    private static void tick(ServerLevel level)
    {
        if (BreachState.get(level).isEmpty() && InfestationState.get(level).all().isEmpty())
        {
            AIRBORNE.clear();
            return;
        }
        for (var player : level.players())
        {
            int ground = infestedGround(level, player.blockPosition());
            if (ground == Integer.MIN_VALUE || player.isSpectator())
            {
                AIRBORNE.remove(player.getUUID());
                continue;
            }
            ambient(level, player, ground);
            if (player.isCreative() || !flying(player, ground))
                continue;
            attack(level, player);
        }
    }

    /**
     * The height of the infested ground under a spot, or MIN_VALUE if what lies under it isn't the breach's.
     */
    public static int infestedGround(ServerLevel level, BlockPos from)
    {
        var cursor = from.mutable();
        for (int down = 0; down < InvasionBalance.SWARM_LOOK_DOWN && cursor.getY() > level.getMinY(); down++)
        {
            BlockState state = level.getBlockState(cursor);
            if (!state.isAir() && !state.is(InvasionContent.BREACH_VEIN) && !state.is(InvasionContent.BREACH_PUSTULE))
                return FleshBlocks.isFlesh(state) || state.is(InvasionContent.BREACH_ACID) ? cursor.getY() : Integer.MIN_VALUE;
            cursor.move(0, -1, 0);
        }
        return Integer.MIN_VALUE;
    }

    /**
     * Gliding, flying, or off the ground some height for a while.
     */
    private static boolean flying(ServerPlayer player, int ground)
    {
        if (player.isFallFlying() || player.getAbilities().flying)
            return true;
        boolean high = !player.onGround() && player.getY() - ground > InvasionBalance.SWARM_HOVER_HEIGHT && !player.isInWater();
        int airborne = high ? AIRBORNE.getOrDefault(player.getUUID(), 0) + STEP : 0;
        AIRBORNE.put(player.getUUID(), airborne);
        return airborne >= InvasionBalance.SWARM_HOVER_TICKS;
    }

    /**
     * Clouds of motes over the infested ground, one to a stretch of it, each wandering slowly round its stretch, seen by the player alone.
     */
    private static void ambient(ServerLevel level, ServerPlayer player, int ground)
    {
        var random = level.getRandom();
        double time = level.getGameTime() * CLOUD_DRIFT;
        int cellX = Math.floorDiv(player.getBlockX(), CLOUD_CELL), cellZ = Math.floorDiv(player.getBlockZ(), CLOUD_CELL);
        for (int cx = cellX - 1; cx <= cellX + 1; cx++)
            for (int cz = cellZ - 1; cz <= cellZ + 1; cz++)
            {
                long seed = cx * 341873128712L + cz * 132897987541L;
                double phase = (seed >>> 16 & 0xFFFF) / 65536D * Math.PI * 2;
                double x = (cx + 0.5) * CLOUD_CELL + Math.cos(time + phase) * CLOUD_CELL * 0.35;
                double z = (cz + 0.5) * CLOUD_CELL + Math.sin(time * 1.3 + phase) * CLOUD_CELL * 0.35;
                double y = ground + 5 + (seed >>> 8 & 0x3) + Math.sin(time * 2 + phase) * 1.2;
                for (int i = 0; i < CLOUD_MOTES; i++)
                    level.sendParticles(player, new DustParticleOptions(random.nextBoolean() ? RED : FLESH, MOTE_SCALE), false, false,
                            x + random.nextGaussian() * CLOUD_SPREAD, y + random.nextGaussian() * CLOUD_SPREAD * 0.5, z + random.nextGaussian() * CLOUD_SPREAD,
                            0, random.nextDouble() - 0.5, (random.nextDouble() - 0.5) * 0.4, random.nextDouble() - 0.5, 0.08);
            }
    }

    private static void attack(ServerLevel level, ServerPlayer player)
    {
        var random = level.getRandom();
        var middle = player.position().add(0, player.getBbHeight() * 0.5, 0);
        for (int i = 0; i < ATTACKING; i++)
        {
            // Motes closing on the flier from all round
            double angle = random.nextDouble() * Math.PI * 2, rise = (random.nextDouble() - 0.5) * 2, out = 1.8 + random.nextDouble() * 1.8;
            double x = middle.x + Math.cos(angle) * out, y = middle.y + rise, z = middle.z + Math.sin(angle) * out;
            level.sendParticles(new DustParticleOptions(random.nextBoolean() ? RED : FLESH, ATTACK_SCALE), x, y, z, 0, middle.x - x, middle.y - y, middle.z - z, 0.2);
        }
        if (level.getGameTime() % InvasionBalance.SWARM_TICKS == 0)
            player.hurtServer(level, level.damageSources().source(DAMAGE), InvasionBalance.SWARM_DAMAGE);
        player.setDeltaMovement(player.getDeltaMovement().scale(InvasionBalance.SWARM_DRAG));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
}
