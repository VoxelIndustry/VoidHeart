package net.voxelindustry.voidheart.common.content.daedalus;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.daedalus.WallKnit;
import net.voxelindustry.voidheart.common.world.daedalus.WallPassage;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The mobs of a garrison the stone roused. Each hunts the digger who roused it for a while: it walks to them where it can, and where no way leads
 * it parts the stone toward them a block at a time ({@link WallPassage}), which knits again soon behind it. Whatever else stands in its way, short
 * of the unbreakable and anything kept, such as a strongbox, is broken and dropped. Never saved: a mob roused when the world closed forgets.
 */
public final class WallBurrowers
{
    /** How long a roused mob hunts its digger. */
    private static final int HUNT_TICKS = 1200;
    /** How often it looks again for a way to them on foot. */
    private static final int REACH_CHECK_TICKS = 20;
    /** How long it takes to part each block of stone. */
    private static final int PART_TICKS = 10;
    private static final double SPEED = 1.15;
    /** How far it must have gone since it last parted the stone to be still walking into the opening. */
    private static final double MOVING = 0.15;

    private static final Map<Mob, Burrow> BURROWS = new WeakHashMap<>();

    private static final class Burrow
    {
        final UUID quarry;
        long until;
        long nextReach;
        long nextPart;
        boolean reachable;
        Vec3 lastPos = Vec3.ZERO;

        Burrow(UUID quarry, long until)
        {
            this.quarry = quarry;
            this.until = until;
        }
    }

    private WallBurrowers()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == VoidDaedalus.WORLD_KEY && !BURROWS.isEmpty() && level.tickRateManager().runsNormally())
                tick(level);
        });
    }

    static void rouse(Mob mob, ServerPlayer quarry, long time)
    {
        BURROWS.put(mob, new Burrow(quarry.getUUID(), time + HUNT_TICKS));
        mob.setTarget(quarry);
    }

    /** Whether the stone roused this mob and it is still hunting. */
    public static boolean isRoused(Mob mob)
    {
        return BURROWS.containsKey(mob);
    }

    /** The player a roused mob hunts, if it is one. */
    public static @Nullable UUID quarryOf(Mob mob)
    {
        var burrow = BURROWS.get(mob);
        return burrow == null ? null : burrow.quarry;
    }

    private static void tick(ServerLevel level)
    {
        long time = level.getGameTime();
        var burrows = BURROWS.entrySet().iterator();
        while (burrows.hasNext())
        {
            var entry = burrows.next();
            var mob = entry.getKey();
            if (mob.level() != level)
                continue;
            var burrow = entry.getValue();
            var quarry = level.getPlayerByUUID(burrow.quarry) instanceof ServerPlayer player ? player : null;
            if (!mob.isAlive() || time > burrow.until || quarry == null || !quarry.isAlive() || quarry.isCreative() || quarry.isSpectator())
            {
                burrows.remove();
                continue;
            }
            if (mob.getTarget() != quarry)
                mob.setTarget(quarry);
            var navigation = mob.getNavigation();
            if (time >= burrow.nextReach)
            {
                burrow.nextReach = time + REACH_CHECK_TICKS;
                var path = navigation.createPath(quarry, 0);
                burrow.reachable = path != null && path.canReach();
                if (burrow.reachable)
                    navigation.moveTo(path, SPEED);
            }
            if (burrow.reachable || time < burrow.nextPart)
                continue;
            burrow.nextPart = time + PART_TICKS;
            boolean walking = !navigation.isDone() && mob.position().distanceToSqr(burrow.lastPos) > MOVING * MOVING;
            burrow.lastPos = mob.position();
            if (walking)
                continue;
            var feet = mob.blockPosition();
            var step = WallPassage.next(feet.getX(), feet.getY(), feet.getZ(), quarry.getBlockX(), quarry.getBlockY(), quarry.getBlockZ());
            if (step == null)
                continue;
            part(level, mob, feet, step);
            navigation.moveTo(feet.getX() + step.dx() + 0.5, feet.getY() + step.dy(), feet.getZ() + step.dz() + 0.5, SPEED);
        }
    }

    /** Opens the stone where the mob's body goes with this step, and over its head when it climbs. */
    private static void part(ServerLevel level, Mob mob, BlockPos feet, WallPassage.Step step)
    {
        int height = Mth.ceil(mob.getBbHeight());
        double half = mob.getBbWidth() / 2;
        double centreX = feet.getX() + 0.5;
        double centreZ = feet.getZ() + 0.5;
        int[] range = WallPassage.opened(step, height);
        boolean parted = false;
        var cursor = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(centreX - half + 1.0E-3); x <= Mth.floor(centreX + half - 1.0E-3); x++)
        {
            for (int z = Mth.floor(centreZ - half + 1.0E-3); z <= Mth.floor(centreZ + half - 1.0E-3); z++)
            {
                for (int up = range[0]; up <= range[1]; up++)
                    parted |= open(level, cursor.set(x + step.dx(), feet.getY() + up, z + step.dz()));
                if (WallPassage.opensHeadroom(step))
                    parted |= open(level, cursor.set(x, feet.getY() + height, z));
            }
        }
        if (parted)
        {
            var front = Vec3.atBottomCenterOf(feet).add(step.dx(), step.dy() + height / 2.0, step.dz());
            level.playSound(null, front.x, front.y, front.z, VoidHeartSounds.DAEDALUS_WALL_PART, SoundSource.HOSTILE, 1, 0.8F + level.getRandom().nextFloat() * 0.3F);
        }
    }

    private static boolean open(ServerLevel level, BlockPos.MutableBlockPos pos)
    {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.canBeReplaced() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0 || !WallKnit.withinBounds(pos.getY()))
            return false;
        var at = pos.immutable();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.05);
        if (state == KnittingWalls.planned(level, at))
            KnittingWalls.part(level, at);
        else
            level.destroyBlock(at, true);
        return true;
    }
}
