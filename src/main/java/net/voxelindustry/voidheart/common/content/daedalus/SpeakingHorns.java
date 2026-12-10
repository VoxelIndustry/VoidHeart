package net.voxelindustry.voidheart.common.content.daedalus;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.world.daedalus.HornNetwork;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The speaking horns loaded in each level, and the creatures they called. A noise is taken up by the nearest horn that hears it and carried by
 * {@link HornNetwork}; a blow landing near one is heard here, as no game event tells it apart from other harm. A called creature makes for where the noise
 * was made until it gets there, finds something to fight or gives up.
 */
public final class SpeakingHorns
{
    private static final double CALL_SPEED = 1.15;
    /** How near the noise a called creature stops making for it. */
    private static final double ARRIVED = 2.5;
    private static final int CALL_CHECK_TICKS = 10;
    /** How often a called creature is set on its way again, in case something else took over its steps. */
    private static final int CALL_RENEW_TICKS = 40;

    private static final Map<ServerLevel, Set<BlockPos>> HORNS = new WeakHashMap<>();
    private static final Map<Mob, Call> CALLS = new WeakHashMap<>();

    private record Call(Vec3 to, long until)
    {
    }

    private SpeakingHorns()
    {
    }

    public static void register()
    {
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((tile, level) ->
        {
            if (tile instanceof SpeakingHornTile)
                HORNS.computeIfAbsent(level, key -> new HashSet<>()).add(tile.getBlockPos().immutable());
        });
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((tile, level) ->
        {
            if (tile instanceof SpeakingHornTile)
            {
                var horns = HORNS.get(level);
                if (horns != null)
                    horns.remove(tile.getBlockPos());
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) ->
        {
            if (source.getEntity() != null && entity.level() instanceof ServerLevel level)
                hear(level, entity.position());
        });
        ServerTickEvents.END_LEVEL_TICK.register(SpeakingHorns::tickCalls);
    }

    /**
     * Hands a noise made here to the nearest horn that hears it, which carries it to every horn within reach unless it sounded a moment ago.
     *
     * @return whether a horn took it up
     */
    public static boolean hear(ServerLevel level, Vec3 noise)
    {
        var horns = HORNS.get(level);
        if (horns == null || horns.isEmpty())
            return false;
        var hearer = HornNetwork.hearer(horns, noise);
        if (hearer == null)
            return false;
        long time = level.getGameTime();
        if (!(level.getBlockEntity(hearer) instanceof SpeakingHornTile heard) || heard.isQuiet(time))
            return false;
        for (var carried : HornNetwork.carried(hearer, horns).entrySet())
        {
            if (level.getBlockEntity(carried.getKey()) instanceof SpeakingHornTile horn && (horn == heard || !horn.isQuiet(time)))
                horn.carry(noise, time + carried.getValue(), time);
        }
        return true;
    }

    /** Makes the horn sound at once, as if it heard a noise in front of its mouth: for review. */
    public static void sound(ServerLevel level, BlockPos pos)
    {
        if (!(level.getBlockEntity(pos) instanceof SpeakingHornTile horn))
            return;
        var horns = HORNS.get(level);
        if (horns != null)
            for (var other : HornNetwork.carried(pos, horns).keySet())
                if (level.getBlockEntity(other) instanceof SpeakingHornTile near)
                    near.hush();
        horn.hush();
        var facing = horn.getBlockState().getValue(SpeakingHornBlock.FACING);
        hear(level, Vec3.atCenterOf(pos).relative(facing, 2));
    }

    /** The horns loaded in the level. */
    public static Set<BlockPos> loaded(ServerLevel level)
    {
        return HORNS.getOrDefault(level, Set.of());
    }

    /** Calls the creatures near a sounding horn that aren't already fighting to where the noise was made. */
    static void call(ServerLevel level, BlockPos horn, Vec3 noise, long time)
    {
        for (var mob : level.getEntitiesOfClass(Mob.class, new AABB(horn).inflate(HornNetwork.CALL_RADIUS),
                mob -> mob instanceof Enemy && mob.isAlive() && !mob.isNoAi() && mob.getTarget() == null))
        {
            CALLS.put(mob, new Call(noise, time + HornNetwork.CALL_TICKS));
            mob.getNavigation().moveTo(noise.x, noise.y, noise.z, CALL_SPEED);
        }
    }

    /** Whether a horn called the creature and it is still on its way. */
    public static boolean isCalled(Mob mob)
    {
        return CALLS.containsKey(mob);
    }

    private static void tickCalls(ServerLevel level)
    {
        long time = level.getGameTime();
        if (CALLS.isEmpty() || time % CALL_CHECK_TICKS != 0)
            return;
        var calls = CALLS.entrySet().iterator();
        while (calls.hasNext())
        {
            var entry = calls.next();
            var mob = entry.getKey();
            if (mob.level() != level)
                continue;
            var call = entry.getValue();
            if (!mob.isAlive() || time > call.until() || mob.getTarget() != null || mob.position().distanceToSqr(call.to()) < ARRIVED * ARRIVED)
            {
                calls.remove();
                continue;
            }
            if (mob.getNavigation().isDone() || time % CALL_RENEW_TICKS == 0)
                mob.getNavigation().moveTo(call.to().x, call.to().y, call.to().z, CALL_SPEED);
        }
    }
}
