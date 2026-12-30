package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The harvest's lift: an animal or a monster standing on harvested ground is taken up, drawn across to its breach's tentacle and up along it, helpless,
 * until it reaches the tentacle over the spire and is swallowed, its mass the breach's. Players, their abominations, the void's own creatures and bosses are
 * never taken.
 * Those being lifted are held only while running, and fall free if the server stops, their breach closes or its harvest halts.
 */
public final class HarvestLift
{
    // How often the harvested ground is looked over for something to take, how fast the lifted are drawn across and up, in blocks a tick, and how near
    // the tentacle, and how high over the spire, they are swallowed
    public static final int    LOOK_TICKS   = 20;
    public static final double ACROSS_SPEED = 0.12;
    public static final double RISE_SPEED   = 0.1;
    public static final double SWALLOW_NEAR = 3;
    public static final double SWALLOW_OVER = 6;

    // Those being lifted, by the breach lifting them
    private static final Map<UUID, Long> LIFTED = new HashMap<>();

    private HarvestLift()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD)
                tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LIFTED.clear());
        // Saved mid-lift, unloaded or with the server stopping, a creature comes back with no lift holding it: it falls free again. So does one
        // carried out of the overworld, where no lift reaches, whatever still names it
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
        {
            if (entity.entityTags().contains(LIFTED_TAG) && (level.dimension() != Level.OVERWORLD || !LIFTED.containsKey(entity.getUUID())))
                release(entity);
        });
    }

    // Marks a lifted creature on itself, saved with it, so one saved mid-lift is let go when it loads again
    private static final String LIFTED_TAG = "voidheart_lifted";

    private static void release(net.minecraft.world.entity.Entity entity)
    {
        entity.setNoGravity(false);
        entity.removeTag(LIFTED_TAG);
    }

    /**
     * Where a lifted creature is drawn, as its velocity: across toward the tentacle's line, faster the farther, and up while it is short of the swallow.
     *
     * @param toX     from it to the tentacle's line, across
     * @param toZ     the same, the other way
     * @param belowTop how far it stands under where it is swallowed
     */
    public static Vec3 pull(double toX, double toZ, double belowTop)
    {
        double across = Math.sqrt(toX * toX + toZ * toZ);
        double speed = Math.min(ACROSS_SPEED, across * 0.05);
        double vx = across > 1e-6 ? toX / across * speed : 0, vz = across > 1e-6 ? toZ / across * speed : 0;
        double vy = belowTop > 0 ? Math.min(RISE_SPEED, belowTop * 0.05 + 0.02) : 0;
        return new Vec3(vx, vy, vz);
    }

    private static boolean takes(Mob mob)
    {
        return mob.isAlive() && !(mob instanceof Abomination) && !BreachPustuleBlock.ofTheVoid(mob) && !mob.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS_BOSSES);
    }

    private static void tick(ServerLevel level)
    {
        var state = BreachState.get(level);
        if (state.isEmpty())
        {
            for (var lifted : LIFTED.keySet())
            {
                var entity = level.getEntity(lifted);
                if (entity != null)
                    release(entity);
            }
            LIFTED.clear();
            return;
        }
        if (level.getGameTime() % LOOK_TICKS == 0)
            for (var breach : state.all())
                if (breach.isHarvesting() && breach.harvestRadius() > 0)
                    look(level, breach);
        if (LIFTED.isEmpty())
            return;
        var gone = new java.util.ArrayList<UUID>();
        for (var entry : LIFTED.entrySet())
        {
            var entity = level.getEntity(entry.getKey());
            var breach = state.breach(entry.getValue());
            if (!(entity instanceof Mob mob) || !mob.isAlive() || breach == null || !breach.isHarvesting())
            {
                if (entity != null)
                    release(entity);
                gone.add(entry.getKey());
                continue;
            }
            lift(level, breach, mob, gone);
        }
        gone.forEach(LIFTED::remove);
    }

    private static void look(ServerLevel level, Breach breach)
    {
        double radius = breach.harvestRadius();
        var around = new AABB(breach.x() - radius, level.getMinY(), breach.z() - radius, breach.x() + radius + 1, level.getMaxY(), breach.z() + radius + 1);
        for (var mob : level.getEntitiesOfClass(Mob.class, around, HarvestLift::takes))
        {
            if (LIFTED.containsKey(mob.getUUID()) || !mob.onGround() || !level.getBlockState(mob.getOnPos()).is(InvasionContent.HARVESTED_GROUND))
                continue;
            if (BreachHarvest.harvesting(level, mob.getX(), mob.getZ(), true) != breach)
                continue;
            LIFTED.put(mob.getUUID(), breach.node());
            mob.setNoGravity(true);
            mob.addTag(LIFTED_TAG);
            mob.getNavigation().stop();
            level.playSound(null, mob.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.6F, 0.4F);
        }
    }

    private static void lift(ServerLevel level, Breach breach, Mob mob, java.util.List<UUID> gone)
    {
        double top = breach.core().getY() + SpirePlan.crownTop(BreachShapes.spire(breach)) + 1 + SWALLOW_OVER;
        double toX = breach.x() + 0.5 - mob.getX(), toZ = breach.z() + 0.5 - mob.getZ();
        double below = top - mob.getY();
        if (Math.sqrt(toX * toX + toZ * toZ) < SWALLOW_NEAR && below <= 0.5)
        {
            swallow(level, breach, mob);
            gone.add(mob.getUUID());
            return;
        }
        mob.setDeltaMovement(pull(toX, toZ, below));
        mob.needsSync = true;
        mob.fallDistance = 0;
        if (level.getGameTime() % 10 == 0)
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), mob.getX(), mob.getY(),
                    mob.getZ(), 3, mob.getBbWidth() * 0.3, 0.1, mob.getBbWidth() * 0.3, 0.02);
    }

    private static void swallow(ServerLevel level, Breach breach, Mob mob)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), mob.getX(),
                mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 30, mob.getBbWidth() * 0.4, mob.getBbHeight() * 0.4, mob.getBbWidth() * 0.4, 0.15);
        level.playSound(null, mob.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 2F, 0.4F);
        breach.addMass(mob.getMaxHealth() * InvasionBalance.ACID_LIFE_MASS);
        BreachState.get(level).changed();
        mob.discard();
    }

    /**
     * Whether a creature is being lifted, for tests.
     */
    public static boolean lifted(Mob mob)
    {
        return LIFTED.containsKey(mob.getUUID());
    }
}
