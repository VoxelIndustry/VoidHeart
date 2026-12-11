package net.voxelindustry.voidheart.common.content.underway;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The water of a burst surge door: its bay empties through the doorway as a wall of water crosses the gallery and runs along it, the way {@link SurgeRun} works out. Whatever stands in its path is
 * swept along with it and thrown against what stops it. The gallery then holds a film of water that drains away toward where the surge ran, and the bay drips. The water is laid as still blocks
 * that never flow, so the surge runs the same way every time and leaves no water behind.
 */
public final class SurgeWaves
{
    /** Being thrown by a surge against what stopped it: armour softens it. */
    public static final ResourceKey<DamageType> SURGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "underway_surge"));

    /** The widest gallery a surge crosses. */
    private static final int MAX_WIDTH = 8;
    /** The most blocks of water a held bay gives up, and how far from its door they may lie. */
    private static final int MAX_HELD = 4096;
    private static final int HELD_REACH = 24;
    /** How long a bay takes to empty through its doorway. */
    private static final int EMPTY_TICKS = 12;
    /** The level of the water left lying in the gallery: a thin film, and a little deeper just behind the front. */
    private static final int FILM = 6;
    private static final int WAKE = 3;
    /** How many slices behind the front the wall of water slopes down to its film. */
    private static final int SLOPE = 3;
    private static final int SPRAY_EVERY = 2;
    private static final int RUSH_EVERY = 10;
    private static final int DRAIN_SOUND_EVERY = 50;
    private static final int DRIP_EVERY = 3;
    /** How fast a body is carried, a little faster than the front so it stays with it, and how hard it is lifted off the floor. */
    private static final double CARRY = UnderwayBalance.SURGE_SPEED + 0.15;
    private static final double LIFT = 0.04;
    private static final double THROW = 0.5;
    private static final double THROW_LIFT = 0.15;

    /** A body pushed this many times in a row that got less than this far along was stopped by something on the way, and is dashed against it. */
    private static final int STUCK_PUSHES = 5;
    private static final double STUCK_PROGRESS = 1.0;
    private static final double REBOUND = 0.2;
    /** How long after its front stops the water still brings on what it carries. */
    private static final int STRAGGLE_TICKS = 60;

    private static final Map<ServerLevel, List<Surge>> SURGES = new WeakHashMap<>();

    /** A body the water carries, and how far along it was when the pushes it is counting began. */
    private static final class Ride
    {
        double mark;
        int pushes;
        int pushedAt = -2;
    }

    private SurgeWaves()
    {
    }

    private static final class Surge
    {
        final BlockPos origin;
        final Direction out;
        final Direction along;
        final SurgeRun.Run run;
        final List<List<BlockPos>> slices = new ArrayList<>();
        final List<List<Integer>> heights = new ArrayList<>();
        final List<BlockPos> held;
        final int ceiling;
        final Set<BlockPos> wet = new HashSet<>();
        /** What it flooded that stands in its way, dried when the film settles. */
        final Set<BlockPos> logged = new HashSet<>();
        final Map<Entity, Ride> carried = new HashMap<>();
        /** What it has dashed already, never taken up again. */
        final Set<Entity> dashed = new HashSet<>();
        final AABB box;
        int age;
        int emptied;
        int settledTo = -1;
        int stoppedAt = -1;
        int drained;

        Surge(BlockPos origin, Direction out, Direction along, SurgeRun.Run run, List<BlockPos> held)
        {
            this.origin = origin;
            this.out = out;
            this.along = along;
            this.run = run;
            this.held = held;
            AABB bounds = new AABB(origin);
            for (var slice : run.slices())
            {
                var places = new ArrayList<BlockPos>();
                var ups = new ArrayList<Integer>();
                for (var cell : slice.cells())
                {
                    var pos = at(cell[0], cell[1], cell[2]);
                    places.add(pos);
                    ups.add(cell[2]);
                    bounds = bounds.minmax(new AABB(pos));
                }
                slices.add(places);
                heights.add(ups);
            }
            box = bounds.inflate(1);
            ceiling = held.isEmpty() ? origin.getY() : held.getFirst().getY();
        }

        BlockPos at(int a, int o, int u)
        {
            return origin.relative(along, a).relative(out, o).above(u);
        }

        /** @return the slice the front stands in */
        int front()
        {
            return Math.min((int) (age * UnderwayBalance.SURGE_SPEED), run.last() + SLOPE);
        }

        boolean isStopped()
        {
            return stoppedAt >= 0;
        }
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(SurgeWaves::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> server.getAllLevels().forEach(SurgeWaves::clear));
    }

    /**
     * A door bursts: its bay's water runs out through the doorway and along the gallery.
     *
     * @param origin the sill of the door's leaf its surge sweeps away from
     * @param out    the way the door faced, out into its gallery
     * @param along  the way along the gallery the surge runs
     */
    static void release(ServerLevel level, BlockPos origin, Direction out, Direction along)
    {
        var run = SurgeRun.of((a, o, u) -> isOpen(level, origin.relative(along, a).relative(out, o).above(u)), UnderwayBalance.SURGE_HEIGHT, UnderwayBalance.SURGE_REACH, MAX_WIDTH);
        var surge = new Surge(origin, out, along, run, held(level, origin, out, along));
        SURGES.computeIfAbsent(level, key -> new ArrayList<>()).add(surge);
        var door = Vec3.atCenterOf(origin.relative(along)).add(0, 0.5, 0);
        level.playSound(null, door.x, door.y, door.z, VoidHeartSounds.UNDERWAY_SURGE, SoundSource.BLOCKS, 2.0F, 0.8F);
        level.sendParticles(ParticleTypes.SPLASH, door.x, door.y, door.z, 60, 0.6, 0.8, 0.6, 0.4);
        level.sendParticles(ParticleTypes.CLOUD, door.x, door.y, door.z, 12, 0.5, 0.6, 0.5, 0.05);
    }

    /** @return the bay's water behind a door, top first */
    private static List<BlockPos> held(ServerLevel level, BlockPos origin, Direction out, Direction along)
    {
        var found = new HashSet<BlockPos>();
        var open = new ArrayDeque<BlockPos>();
        for (int leaf = 0; leaf < SurgeRun.LEAVES; leaf++)
        {
            for (int up = 0; up < UnderwayBalance.SURGE_HEIGHT; up++)
            {
                var start = origin.relative(along, leaf).relative(out, -1).above(up);
                if (isWater(level.getBlockState(start)) && found.add(start))
                    open.add(start);
            }
        }
        var middle = origin.relative(out, -1);
        while (!open.isEmpty() && found.size() < MAX_HELD)
        {
            var at = open.poll();
            for (var direction : Direction.values())
            {
                var next = at.relative(direction);
                // Never back out through the doorway, nor far from it
                if (next.distManhattan(middle) > HELD_REACH || isAhead(next, origin, out) || !level.isLoaded(next) || !isWater(level.getBlockState(next)) || !found.add(next))
                    continue;
                open.add(next);
            }
        }
        var held = new ArrayList<>(found);
        held.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
        return held;
    }

    /** @return whether a place lies in the doorway's plane or out in the gallery */
    private static boolean isAhead(BlockPos pos, BlockPos origin, Direction out)
    {
        return (pos.getX() - origin.getX()) * out.getStepX() + (pos.getZ() - origin.getZ()) * out.getStepZ() >= 0;
    }

    /** @return whether a block is water, still or flowing, as the surge lays it */
    private static boolean isWater(BlockState state)
    {
        return state.is(Blocks.WATER);
    }

    private static boolean canLog(BlockState state)
    {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) && !state.getValue(BlockStateProperties.WATERLOGGED);
    }

    private static void unlog(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED))
            level.setBlock(pos, state.setValue(BlockStateProperties.WATERLOGGED, false), UnderwaySurgeDoorBlock.STILL);
    }

    /** @return whether water may stand there: no wall, no door, nothing that fills its block */
    private static boolean isOpen(ServerLevel level, BlockPos pos)
    {
        if (!level.isLoaded(pos))
            return false;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof UnderwaySurgeDoorBlock)
            return false;
        return state.isAir() || isWater(state) || !state.isCollisionShapeFullBlock(level, pos);
    }

    private static void tick(ServerLevel level)
    {
        var surges = SURGES.get(level);
        // A frozen game holds its water where it stands
        if (surges == null || surges.isEmpty() || !level.tickRateManager().runsNormally())
            return;
        surges.removeIf(surge ->
        {
            surge.age++;
            empty(level, surge);
            run(level, surge);
            sweep(level, surge);
            if (surge.isStopped())
                drain(level, surge);
            boolean done = surge.isStopped() && surge.age - surge.stoppedAt >= UnderwayBalance.SURGE_AFTER_TICKS;
            if (done)
                dry(level, surge);
            return done;
        });
    }

    /** Empties the bay through its doorway, from its vault down. */
    private static void empty(ServerLevel level, Surge surge)
    {
        if (surge.emptied >= surge.held.size())
            return;
        int until = Math.min(surge.held.size(), surge.age * Math.ceilDiv(surge.held.size(), EMPTY_TICKS));
        for (; surge.emptied < until; surge.emptied++)
        {
            var pos = surge.held.get(surge.emptied);
            if (isWater(level.getBlockState(pos)))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), UnderwaySurgeDoorBlock.STILL);
        }
    }

    /** Moves the front on: a wall of water at it, sloping down behind it to a film over the floor. */
    private static void run(ServerLevel level, Surge surge)
    {
        // Once the last slice has settled to its film, only the draining changes the water
        if (surge.settledTo >= surge.run.last())
            return;
        int front = surge.front();
        for (int slice = Math.max(0, surge.settledTo + 1 - SLOPE); slice <= Math.min(front, surge.run.last()); slice++)
        {
            int depth = front - slice;
            var places = surge.slices.get(slice);
            var ups = surge.heights.get(slice);
            for (int cell = 0; cell < places.size(); cell++)
                wet(level, surge, places.get(cell), water(depth, ups.get(cell)));
        }
        surge.settledTo = Math.max(surge.settledTo, front - SLOPE);
        if (!surge.isStopped() && front >= surge.run.last())
            stop(level, surge);
        if (!surge.isStopped() && surge.age % SPRAY_EVERY == 0 && front <= surge.run.last())
            spray(level, surge, front);
        if (!surge.isStopped() && surge.age % RUSH_EVERY == 0)
        {
            var at = middle(surge, Math.min(front, surge.run.last()));
            level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.UNDERWAY_SURGE, SoundSource.BLOCKS, 1.2F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
    }

    /** @return the water a place of a slice holds, that far behind the front and that far up, or null for none */
    private static BlockState water(int depth, int up)
    {
        if (depth <= 0)
            return Blocks.WATER.defaultBlockState();
        if (depth < SLOPE)
        {
            if (up < UnderwayBalance.SURGE_HEIGHT - depth)
                return up == 0 ? Blocks.WATER.defaultBlockState() : Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, WAKE);
            return null;
        }
        return up == 0 ? Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, FILM) : null;
    }

    private static void wet(ServerLevel level, Surge surge, BlockPos pos, BlockState water)
    {
        var state = level.getBlockState(pos);
        // A rail or anything else that can stand in water is flooded while the wall and its wake pass, and dry again under the film
        if (surge.logged.contains(pos) || !surge.wet.contains(pos) && canLog(state))
        {
            boolean deep = water != null && water.getFluidState().isSource();
            if (deep && surge.logged.add(pos))
                level.setBlock(pos, state.setValue(BlockStateProperties.WATERLOGGED, true), UnderwaySurgeDoorBlock.STILL);
            else if (!deep && surge.logged.remove(pos))
                unlog(level, pos);
            return;
        }
        if (water == null)
        {
            if (surge.wet.remove(pos) && isWater(level.getBlockState(pos)))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), UnderwaySurgeDoorBlock.STILL);
            return;
        }
        if (surge.wet.contains(pos) ? isWater(state) : state.isAir())
        {
            level.setBlock(pos, water, UnderwaySurgeDoorBlock.STILL);
            surge.wet.add(pos);
        }
    }

    /**
     * Carries along whatever the front has reached, until something stops it: the end of the water's run, or whatever it is pinned against on the way, a prop or a pillar. There
     * it is dashed.
     */
    private static void sweep(ServerLevel level, Surge surge)
    {
        int front = surge.front();
        if (!surge.isStopped())
        {
            for (var body : level.getEntities((Entity) null, surge.box, SurgeWaves::canBeSwept))
            {
                int slice = sliceOf(surge, body.position());
                double up = body.getY() - surge.origin.getY();
                if (slice >= 0 && slice <= front && up > -0.6 && up < UnderwayBalance.SURGE_HEIGHT && !surge.dashed.contains(body))
                    surge.carried.putIfAbsent(body, new Ride());
            }
        }
        else if (surge.age - surge.stoppedAt > STRAGGLE_TICKS)
        {
            // What the water never brought to its end is left in the shallows
            surge.carried.clear();
            return;
        }
        // How far along the water has reached: the far side of its front slice, or the door while it still crosses the gallery
        double reached = alongOfSlice(surge, Math.min(front, surge.run.last())) + 0.5;
        double end = alongOfSlice(surge, surge.run.last());
        surge.carried.entrySet().removeIf(entry ->
        {
            var body = entry.getKey();
            if (!body.isAlive() || body.level() != level)
                return true;
            double along = alongOf(surge, body.position());
            if (surge.isStopped() && along >= end - 0.5)
            {
                dash(level, surge, body, THROW);
                return true;
            }
            // What the water carries rides its front and never runs ahead of it
            if (along > reached)
                return false;
            var ride = entry.getValue();
            if (ride.pushedAt != surge.age - 1)
            {
                ride.mark = along;
                ride.pushes = 0;
            }
            ride.pushedAt = surge.age;
            if (++ride.pushes > STUCK_PUSHES)
            {
                if (along - ride.mark < STUCK_PROGRESS)
                {
                    dash(level, surge, body, -REBOUND);
                    return true;
                }
                ride.mark = along;
                ride.pushes = 1;
            }
            int slice = sliceOf(surge, body.position());
            boolean sweeping = slice < 0 || surge.run.slices().get(slice).sweeps();
            // Before the door the water bursts out and already turns along the gallery, so nothing is held against its far wall
            double x = surge.along.getStepX() + (sweeping ? 0 : surge.out.getStepX());
            double z = surge.along.getStepZ() + (sweeping ? 0 : surge.out.getStepZ());
            double scale = CARRY / Math.sqrt(x * x + z * z);
            body.setDeltaMovement(x * scale, LIFT, z * scale);
            sendMotion(body);
            body.resetFallDistance();
            return false;
        });
    }

    /** Dashes a body against what stopped it, hurting it, and lets it go: thrown on along the gallery, or rebounding from what it struck. */
    private static void dash(ServerLevel level, Surge surge, Entity body, double throwAlong)
    {
        surge.dashed.add(body);
        if (body instanceof LivingEntity living && UnderwayBlasts.canBeHurt(living))
            living.hurtServer(level, level.damageSources().source(SURGE), UnderwayBalance.SURGE_DAMAGE);
        body.setDeltaMovement(surge.along.getStepX() * throwAlong, THROW_LIFT, surge.along.getStepZ() * throwAlong);
        sendMotion(body);
        level.playSound(null, body.getX(), body.getY(), body.getZ(), VoidHeartSounds.UNDERWAY_SURGE_CRASH, SoundSource.BLOCKS, 0.7F, 1.1F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.SPLASH, body.getX(), body.getY() + body.getBbHeight() / 2, body.getZ(), 16, 0.3, 0.4, 0.3, 0.2);
    }

    /** The front reaches the end of its run: the water crashes against what stops it, and lies there. */
    private static void stop(ServerLevel level, Surge surge)
    {
        surge.stoppedAt = surge.age;
        var end = middle(surge, surge.run.last());
        level.playSound(null, end.x, end.y, end.z, VoidHeartSounds.UNDERWAY_SURGE_CRASH, SoundSource.BLOCKS, 1.6F, 0.8F);
        level.sendParticles(ParticleTypes.SPLASH, end.x, end.y + 0.5, end.z, 50, 1.0, 0.8, 1.0, 0.3);
    }

    /**
     * Tells what the water moves of its new motion. A player moves themselves, so their client is sent it at once, and the end of the tick's own sync is dropped, which would carry
     * the motion after a tick of the water's drag.
     */
    private static void sendMotion(Entity body)
    {
        if (body instanceof ServerPlayer player)
        {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.syncVelocity = false;
        }
        else
            body.needsSync = true;
    }

    /** The film drains away from the doorway toward where the surge ran, while the bay drips. */
    private static void drain(ServerLevel level, Surge surge)
    {
        int since = surge.age - surge.stoppedAt;
        int half = UnderwayBalance.SURGE_AFTER_TICKS / 2;
        if (since > half)
        {
            int until = Math.min(surge.slices.size(), (int) Math.ceil((since - half) / (double) half * surge.slices.size()));
            for (; surge.drained < until; surge.drained++)
            {
                for (var pos : surge.slices.get(surge.drained))
                    wet(level, surge, pos, null);
            }
        }
        if (since % DRAIN_SOUND_EVERY == 0)
        {
            var end = middle(surge, surge.run.last());
            level.playSound(null, end.x, end.y, end.z, VoidHeartSounds.UNDERWAY_SURGE_DRAIN, SoundSource.BLOCKS, 0.6F, 0.8F + level.getRandom().nextFloat() * 0.2F);
        }
        if (since % DRIP_EVERY == 0 && !surge.held.isEmpty())
        {
            // From the bay's vault, where its water stood
            var under = surge.held.get(level.getRandom().nextInt(surge.held.size()));
            level.sendParticles(ParticleTypes.DRIPPING_WATER, under.getX() + level.getRandom().nextDouble(), surge.ceiling + 0.95, under.getZ() + level.getRandom().nextDouble(), 1, 0, 0, 0, 0);
        }
    }

    /** Takes away every block of water the surge laid, and what is left of its bay's. */
    private static void dry(ServerLevel level, Surge surge)
    {
        for (var pos : surge.wet)
        {
            if (isWater(level.getBlockState(pos)))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), UnderwaySurgeDoorBlock.STILL);
        }
        surge.wet.clear();
        surge.logged.forEach(pos -> unlog(level, pos));
        surge.logged.clear();
        for (; surge.emptied < surge.held.size(); surge.emptied++)
        {
            var pos = surge.held.get(surge.emptied);
            if (isWater(level.getBlockState(pos)))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), UnderwaySurgeDoorBlock.STILL);
        }
    }

    private static void spray(ServerLevel level, Surge surge, int front)
    {
        var at = middle(surge, front);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.8, at.z, 14, 0.8, 0.6, 0.8, 0.25);
        level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + 1.2, at.z, 6, 0.8, 0.5, 0.8, 0.05);
    }

    /** @return the middle of a slice's floor */
    private static Vec3 middle(Surge surge, int slice)
    {
        var places = surge.slices.get(slice);
        if (places.isEmpty())
            return Vec3.atBottomCenterOf(surge.origin);
        double x = 0;
        double z = 0;
        for (var pos : places)
        {
            x += pos.getX() + 0.5;
            z += pos.getZ() + 0.5;
        }
        return new Vec3(x / places.size(), surge.origin.getY(), z / places.size());
    }

    /** @return how far along its gallery from the door's first leaf a slice lies: the door for those crossing the gallery */
    private static double alongOfSlice(Surge surge, int slice)
    {
        return slice <= surge.run.width() ? SurgeRun.LEAVES - 1 : slice - surge.run.width() - 1 + SurgeRun.LEAVES;
    }

    /** @return how far along its gallery from the door's first leaf a point lies */
    private static double alongOf(Surge surge, Vec3 point)
    {
        return (point.x - (surge.origin.getX() + 0.5)) * surge.along.getStepX() + (point.z - (surge.origin.getZ() + 0.5)) * surge.along.getStepZ();
    }

    /** @return the slice of the surge a point lies in, or -1 */
    private static int sliceOf(Surge surge, Vec3 point)
    {
        double dx = point.x - (surge.origin.getX() + 0.5);
        double dz = point.z - (surge.origin.getZ() + 0.5);
        int a = (int) Math.round(dx * surge.along.getStepX() + dz * surge.along.getStepZ());
        int o = (int) Math.round(dx * surge.out.getStepX() + dz * surge.out.getStepZ());
        return surge.run.sliceAt(a, o);
    }

    private static boolean canBeSwept(Entity entity)
    {
        if (entity.isSpectator() || entity.isPassenger() || entity instanceof MountedUnit)
            return false;
        if (entity instanceof Player player && player.getAbilities().flying)
            return false;
        return entity instanceof LivingEntity || entity instanceof ItemEntity;
    }

    /** Ends every surge of a level at once, taking its water away. */
    public static void clear(ServerLevel level)
    {
        var surges = SURGES.remove(level);
        if (surges != null)
            surges.forEach(surge -> dry(level, surge));
    }

    /** @return how many surges are running or draining in a level */
    public static int count(ServerLevel level)
    {
        var surges = SURGES.get(level);
        return surges == null ? 0 : surges.size();
    }

    /** @return whether every surge of a level has reached the end of its run and let go of all it carried */
    public static boolean isSpent(ServerLevel level)
    {
        var surges = SURGES.get(level);
        return surges == null || surges.stream().allMatch(surge -> surge.isStopped() && surge.carried.isEmpty());
    }

    /** @return the slices of the newest surge of a level, each a list of the places it fills, for review */
    public static List<List<BlockPos>> slices(ServerLevel level)
    {
        var surges = SURGES.get(level);
        return surges == null || surges.isEmpty() ? List.of() : surges.getLast().slices;
    }

    /** @return the slice the front of the newest surge of a level stands in, or -1 when none runs */
    public static int front(ServerLevel level)
    {
        var surges = SURGES.get(level);
        return surges == null || surges.isEmpty() ? -1 : surges.getLast().front();
    }

    /** @return how far out from its door the gallery of the newest surge of a level reaches */
    public static int width(ServerLevel level)
    {
        var surges = SURGES.get(level);
        return surges == null || surges.isEmpty() ? 0 : surges.getLast().run.width();
    }

    /** @return whether the newest surge of a level was stopped by a wall, rather than running out of reach */
    public static boolean isBlocked(ServerLevel level)
    {
        var surges = SURGES.get(level);
        return surges != null && !surges.isEmpty() && surges.getLast().run.blocked();
    }
}
