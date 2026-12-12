package net.voxelindustry.voidheart.common.content.underway;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayGun;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The steam of a burst main, filling a slab of the room before it for a few seconds. It scalds whoever stands in it through any armour, and the fort's lenses see nothing in it nor through it: a
 * machine in it, or watching someone through it, is blind a while and loses whoever it watched, and a gun loses its aim.
 */
public final class SteamClouds
{
    /** Scalding steam: armour does not stop it. */
    public static final ResourceKey<DamageType> SCALDING = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "scalding_steam"));

    /** How far into the room the steam may reach from its wall, below its main and above. */
    private static final int REACH = 12;
    private static final int DROP = 6;
    private static final int RISE = 1;
    private static final int PUFF_EVERY = 2;
    private static final int PUFFS = 10;
    private static final int BLIND_EVERY = 5;
    private static final int HISS_EVERY = 30;
    /** How far off a lens may watch someone through the steam. */
    private static final double LENS_RANGE = 48;
    /** The last ticks of a cloud, over which it thins. */
    private static final int THINNING = 30;

    private record Cloud(List<BlockPos> cells, Set<BlockPos> filled, AABB box, Vec3 vent, Direction out, long until)
    {
    }

    private static final Map<ServerLevel, List<Cloud>> CLOUDS = new WeakHashMap<>();
    private static final Map<Entity, Long> BLIND = new WeakHashMap<>();

    private SteamClouds()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(SteamClouds::tick);
    }

    /** A main bursts: its steam jets out and fills the room before it, a slab {@link UnderwayBalance#STEAM_DEPTH} deep along the main. */
    static void burst(ServerLevel level, BlockPos main, Direction facing)
    {
        var along = facing.getClockWise();
        var cells = new ArrayList<BlockPos>();
        for (var cell : SteamSlab.fill((a, o, u) -> isOpen(level, place(main, along, facing, a, o, u)), UnderwayBalance.STEAM_DEPTH, REACH, DROP, RISE))
            cells.add(place(main, along, facing, cell[0], cell[1], cell[2]));
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var cell : cells)
        {
            minX = Math.min(minX, cell.getX());
            minY = Math.min(minY, cell.getY());
            minZ = Math.min(minZ, cell.getZ());
            maxX = Math.max(maxX, cell.getX());
            maxY = Math.max(maxY, cell.getY());
            maxZ = Math.max(maxZ, cell.getZ());
        }
        var vent = Vec3.atCenterOf(main).add(0, 0.25, 0);
        var cloud = new Cloud(cells, new HashSet<>(cells), new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1), vent, facing,
                level.getGameTime() + UnderwayBalance.STEAM_TICKS);
        CLOUDS.computeIfAbsent(level, key -> new ArrayList<>()).add(cloud);

        // It tears out across the room, then down
        var random = level.getRandom();
        for (int jet = 0; jet < 28; jet++)
        {
            double speed = 0.25 + random.nextDouble() * 0.35;
            double spread = (random.nextDouble() - 0.5) * 0.5;
            level.sendParticles(ParticleTypes.CLOUD, vent.x, vent.y, vent.z, 0, facing.getStepX() * speed + along.getStepX() * spread, -random.nextDouble() * 0.15,
                    facing.getStepZ() * speed + along.getStepZ() * spread, 1.0);
        }
        level.playSound(null, main, VoidHeartSounds.UNDERWAY_MAIN_BURST, SoundSource.BLOCKS, 1.6F, 1.0F);
        level.playSound(null, main, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.6F);
        blind(level, cloud);
    }

    private static BlockPos place(BlockPos main, Direction along, Direction out, int a, int o, int u)
    {
        return main.relative(along, a).relative(out, o).above(u);
    }

    /** @return whether steam fills a block: anything a body could stand in, but a shut door */
    private static boolean isOpen(ServerLevel level, BlockPos pos)
    {
        if (!level.isLoaded(pos))
            return false;
        var state = level.getBlockState(pos);
        return !state.isCollisionShapeFullBlock(level, pos) && !(state.getBlock() instanceof DoorBlock);
    }

    /** @return whether a lens sees nothing for now */
    public static boolean isBlind(Entity lens)
    {
        var until = BLIND.get(lens);
        return until != null && until > lens.level().getGameTime();
    }

    /** @return whether steam stands anywhere on a line, or at either end of it */
    public static boolean hides(ServerLevel level, Vec3 from, Vec3 to)
    {
        var clouds = CLOUDS.get(level);
        if (clouds == null)
            return false;
        for (var cloud : clouds)
        {
            if (cloud.box.contains(from) || cloud.box.contains(to) || cloud.box.clip(from, to).isPresent())
                return true;
        }
        return false;
    }

    /** @return whether steam fills the block at a point */
    public static boolean isIn(ServerLevel level, Vec3 point)
    {
        var clouds = CLOUDS.get(level);
        if (clouds == null)
            return false;
        var pos = BlockPos.containing(point);
        for (var cloud : clouds)
        {
            if (cloud.filled.contains(pos))
                return true;
        }
        return false;
    }

    private static void tick(ServerLevel level)
    {
        var clouds = CLOUDS.get(level);
        if (clouds == null || clouds.isEmpty())
            return;
        long time = level.getGameTime();
        clouds.removeIf(cloud -> time >= cloud.until);
        for (var cloud : List.copyOf(clouds))
        {
            long left = cloud.until - time;
            if (time % PUFF_EVERY == 0)
                puff(level, cloud, left);
            if (time % UnderwayBalance.STEAM_SCALD_EVERY == 0)
                scald(level, cloud);
            if (time % BLIND_EVERY == 0)
                blind(level, cloud);
            if (left % HISS_EVERY == 0 && left > THINNING)
                level.playSound(null, BlockPos.containing(cloud.box.getCenter()), VoidHeartSounds.UNDERWAY_STEAM, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
    }

    /** Keeps the slab full of steam, thinning over its last moments, with a jet still leaving the main. */
    private static void puff(ServerLevel level, Cloud cloud, long left)
    {
        var random = level.getRandom();
        int puffs = left >= THINNING ? PUFFS : (int) Math.ceil(PUFFS * left / (double) THINNING);
        for (int puff = 0; puff < puffs; puff++)
        {
            var cell = cloud.cells.get(random.nextInt(cloud.cells.size()));
            level.sendParticles(ParticleTypes.CLOUD, cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.01);
            if (random.nextInt(3) == 0)
                level.sendParticles(ParticleTypes.WHITE_SMOKE, cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5, 2, 0.4, 0.4, 0.4, 0.005);
        }
        if (left >= THINNING)
            level.sendParticles(ParticleTypes.CLOUD, cloud.vent.x, cloud.vent.y, cloud.vent.z, 0, cloud.out.getStepX() * 0.3, -0.05, cloud.out.getStepZ() * 0.3, 1.0);
    }

    /** Scalds whoever stands in the steam, but the machines that run on it. */
    private static void scald(ServerLevel level, Cloud cloud)
    {
        var source = level.damageSources().source(SCALDING);
        for (var body : level.getEntitiesOfClass(LivingEntity.class, cloud.box, UnderwayBlasts::canBeHurt))
        {
            if (isLens(body) || !cloud.filled.contains(body.blockPosition()) && !cloud.filled.contains(BlockPos.containing(body.getEyePosition())))
                continue;
            body.hurtServer(level, source, UnderwayBalance.STEAM_SCALD);
        }
    }

    /** Blinds every lens in the steam, or watching someone through it. */
    private static void blind(ServerLevel level, Cloud cloud)
    {
        long until = level.getGameTime() + UnderwayBalance.STEAM_BLIND_TICKS;
        for (var lens : level.getEntitiesOfClass(Mob.class, cloud.box.inflate(LENS_RANGE), SteamClouds::isLens))
        {
            var eye = lens.getEyePosition();
            var watched = watched(lens);
            if (!cloud.box.contains(eye) && (watched == null || cloud.box.clip(eye, watched).isEmpty() && !cloud.box.contains(watched)))
                continue;
            BLIND.put(lens, until);
            lens.setTarget(null);
            if (lens instanceof UnderwayGun gun)
                gun.loseAim(level);
        }
    }

    private static boolean isLens(Entity entity)
    {
        return entity instanceof SecurityMob || entity instanceof MountedUnit;
    }

    /** @return what a lens has its eye on: the one it goes after, or where a gun aims */
    private static @Nullable Vec3 watched(Mob lens)
    {
        if (lens.getTarget() != null)
            return lens.getTarget().getEyePosition();
        if (lens instanceof UnderwayGun gun && (gun.phase() == UnderwayGun.Phase.AIMING || gun.phase() == UnderwayGun.Phase.FIRING))
            return gun.aim();
        return null;
    }

    /** Clears the steam from a level and the sight back into every lens, for review. */
    public static void clear(ServerLevel level)
    {
        CLOUDS.remove(level);
        BLIND.keySet().removeIf(lens -> lens.level() == level);
    }

    /** @return the bounds of every cloud hanging in a level, for review */
    public static List<AABB> bounds(ServerLevel level)
    {
        var clouds = CLOUDS.get(level);
        return clouds == null ? List.of() : clouds.stream().map(Cloud::box).toList();
    }

    /** @return how many clouds hang in a level, for review */
    public static int count(ServerLevel level)
    {
        var clouds = CLOUDS.get(level);
        return clouds == null ? 0 : clouds.size();
    }
}
