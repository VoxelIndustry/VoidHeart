package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The valves of every docked tentacle: hung on its lowest reach at set heights over the spire, each on a side of its own, and held to it as it sways,
 * every tick. A valve not burst and gone is hung again; burst, the breach remembers it. With every valve burst the tentacle tears loose
 * ({@link #sever}): its lowest reach falls and rots by the spire, the rest draws back up into the tear, and the harvest halts until a new one has lowered
 * and docked, which starts after {@link InvasionBalance#REDESCENT_TICKS}.
 */
public final class TentacleValves
{
    // How high over the spire's crown each valve hangs
    public static final int[] HEIGHTS = { 5, 12, 19, 26 };
    private static final Direction[] SIDES = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    // How much of its length falls when it tears loose, from the crown up, and how often a block of it is dropped along that
    public static final int   TORN_LENGTH = 30;
    private static final float TORN_STEP  = 1.5F;

    // Each breach's valves hung now, by valve
    private static final Map<Long, UUID[]> HUNG = new HashMap<>();

    private TentacleValves()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD)
                tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HUNG.clear());
    }

    /**
     * Where a valve hangs, its middle, and the side of it the tentacle is on.
     */
    private record Hung(Vec3 at, Direction toward)
    {
    }

    /**
     * Where a valve hangs on a breach's tentacle at a time: beside its line at its height, out past its width toward its side. On one slumped loose it
     * lies on the ground to either side of it in turn.
     */
    private static Hung hung(ServerLevel level, Breach breach, int valve, double time)
    {
        long seed = Breach.seedOf(breach.node());
        float loose = breach.grip().looseness(time);
        double height = height(valve, whole(breach));
        var at = along(level, breach, height, time);
        var segments = TentacleShape.segments(seed);
        float s = (float) Math.clamp(1 - height / whole(breach), 0, 1);
        var segment = segments.get(Math.round(s * (segments.size() - 1)));
        var side = SIDES[valve % SIDES.length];
        double heading = TentacleSlump.heading(time, seed);
        int hand = valve % 2 == 0 ? 1 : -1;
        var out = new Vec3(side.getStepX(), 0, side.getStepZ()).scale(1 - loose).add(new Vec3(-Math.sin(heading), 0, Math.cos(heading)).scale(hand * loose));
        // Halfway round from one side to the other it may point nowhere
        out = out.lengthSqr() < 1e-4 ? new Vec3(side.getStepX(), 0, side.getStepZ()) : out.normalize();
        return new Hung(at.add(segment.offX(), 0, segment.offZ()).add(out.scale(segment.width() / 2 + 0.4)),
                Direction.getApproximateNearest(-out.x, 0, -out.z));
    }

    /**
     * How far over its tip a valve hangs on a tentacle so long: closer together on one too short for {@link #HEIGHTS}, so all come down with it.
     */
    static double height(int valve, double whole)
    {
        return HEIGHTS[valve] * TentacleSlump.kept(whole) / TentacleSlump.KEPT;
    }

    /**
     * Where a point so far over its tentacle's tip lies in the world.
     */
    private static Vec3 along(ServerLevel level, Breach breach, double up, double time)
    {
        var core = breach.core();
        // One docked close under the tear is shorter than what is asked of it
        var at = TentacleSlump.at(Math.min(up, whole(breach)), whole(breach), SpirePlan.crownTop(BreachShapes.spire(breach)) + 1, time, Breach.seedOf(breach.node()),
                breach.grip().looseness(time), TentacleSlump.ground(level, core.getX(), core.getY(), core.getZ()));
        return new Vec3(core.getX() + 0.5 + at[0], core.getY() + at[1], core.getZ() + 0.5 + at[2]);
    }

    /**
     * Its lowest reach has fallen to the ground: it lands with a slam.
     */
    static void slammed(ServerLevel level, Breach breach)
    {
        long now = level.getGameTime();
        for (int up = 0; up < TORN_LENGTH; up += 4)
        {
            var at = along(level, breach, up, now);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), at.x, at.y, at.z, 20, 1.5, 0.5,
                    1.5, 0.2);
        }
        var tip = BlockPos.containing(along(level, breach, 0, now));
        level.playSound(null, tip, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4F, 0.5F);
        level.playSound(null, tip, SoundEvents.SLIME_BLOCK_FALL, SoundSource.HOSTILE, 6F, 0.4F);
    }

    private static double whole(Breach breach)
    {
        return Math.max(1, InvasionBalance.SKY_TEAR_HEIGHT - 2 - (breach.core().getY() + SpirePlan.crownTop(BreachShapes.spire(breach)) + 1));
    }

    private static boolean hangs(Breach breach)
    {
        return breach.isFormed() && breach.isDocked() && !breach.isSevered();
    }

    /**
     * Whether a valve still hangs on a tentacle that holds it.
     */
    static boolean holds(ServerLevel level, TentacleValve valve)
    {
        var breach = BreachState.get(level).breach(valve.node());
        if (breach == null || !hangs(breach) || valve.valve() < 0 || (breach.valvesBurst() & 1 << valve.valve()) != 0)
            return false;
        var hung = HUNG.get(valve.node());
        return hung != null && valve.getUUID().equals(hung[valve.valve()]);
    }

    private static void tick(ServerLevel level)
    {
        var state = BreachState.get(level);
        if (state.isEmpty())
            return;
        long now = level.getGameTime();
        for (var breach : state.all())
        {
            if (!hangs(breach))
            {
                HUNG.remove(breach.node());
                continue;
            }
            var hung = HUNG.computeIfAbsent(breach.node(), node -> new UUID[HEIGHTS.length]);
            for (int valve = 0; valve < HEIGHTS.length; valve++)
            {
                if ((breach.valvesBurst() & 1 << valve) != 0)
                    continue;
                var place = hung(level, breach, valve, now);
                var at = place.at();
                if (!level.isLoaded(BlockPos.containing(at)))
                    continue;
                var entity = hung[valve] == null ? null : level.getEntity(hung[valve]);
                if (!(entity instanceof TentacleValve held) || !held.isAlive())
                {
                    var made = InvasionContent.TENTACLE_VALVE.create(level, EntitySpawnReason.EVENT);
                    if (made == null)
                        continue;
                    made.hang(breach.node(), valve, place.toward());
                    made.snapTo(at.x, at.y - made.getBbHeight() / 2, at.z, 0, 0);
                    level.addFreshEntity(made);
                    hung[valve] = made.getUUID();
                    continue;
                }
                held.setPos(at.x, at.y - held.getBbHeight() / 2, at.z);
                held.setDeltaMovement(Vec3.ZERO);
                held.clingToward(place.toward());
            }
        }
    }

    /**
     * A valve burst: the breach remembers it, and with the last the tentacle tears loose.
     */
    static void burst(ServerLevel level, TentacleValve valve)
    {
        var breach = BreachState.get(level).breach(valve.node());
        if (breach == null || !hangs(breach))
            return;
        breach.burstValve(valve.valve());
        BreachState.get(level).changed();
        var at = valve.position().add(0, valve.getBbHeight() / 2, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), at.x, at.y, at.z, 60, 1, 1, 1,
                0.3);
        level.sendParticles(InvasionContent.SPORE, true, false, at.x, at.y, at.z, 40, 1.5, 1, 1.5, 0);
        level.playSound(null, valve.blockPosition(), SoundEvents.SLIME_DEATH, SoundSource.HOSTILE, 4F, 0.3F);
        if (Integer.bitCount(breach.valvesBurst()) >= HEIGHTS.length)
            sever(level, breach);
    }

    /**
     * Tears its tentacle loose: its lowest reach falls by the spire, and the harvest halts.
     */
    public static void sever(ServerLevel level, Breach breach)
    {
        var hung = HUNG.remove(breach.node());
        if (hung != null)
            for (var uuid : hung)
                if (uuid != null && level.getEntity(uuid) instanceof TentacleValve held)
                    held.discard();
        double dockY = breach.core().getY() + SpirePlan.crownTop(BreachShapes.spire(breach)) + 1;
        // Where its lowest reach lay as it tore, over the spire or slumped on the ground
        var fallen = new ArrayList<Vec3>();
        for (float up = 0; up < TORN_LENGTH; up += TORN_STEP)
            fallen.add(along(level, breach, up, level.getGameTime()));
        breach.sever(level.getGameTime());
        BreachState.get(level).changed();
        BreachSkies.tick(level);
        BreachRewards.severed(level, breach);
        var random = level.getRandom();
        for (var lay : fallen)
        {
            var pos = BlockPos.containing(lay.x + (random.nextDouble() - 0.5) * 3, lay.y, lay.z + (random.nextDouble() - 0.5) * 3);
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir())
                continue;
            var falling = FallingBlockEntity.fall(level, pos, InvasionContent.SEVERED_TISSUE.defaultBlockState());
            falling.setDeltaMovement((random.nextDouble() - 0.5) * 0.8, 0, (random.nextDouble() - 0.5) * 0.8);
        }
        var torn = BlockPos.containing(breach.x(), dockY + 10, breach.z());
        level.playSound(null, torn, SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 16F, 0.4F);
        level.playSound(null, torn, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8F, 0.5F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), breach.x() + 0.5, dockY + 15,
                breach.z() + 0.5, 200, 4, 8, 4, 0.4);
    }
}
