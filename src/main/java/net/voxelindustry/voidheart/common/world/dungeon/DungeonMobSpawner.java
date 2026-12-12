package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.mob.CorruptedBarnacle;
import net.voxelindustry.voidheart.common.content.mob.CrawlerMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

/**
 * Creates the mobs a plan holds in one chunk, only once as that chunk generates, and the reinforcements newcomers bring
 * ({@link DungeonReinforcements}). Nothing else comes back, so a cleared dungeon stays cleared.
 */
public final class DungeonMobSpawner
{
    public static final String TRACKED_TAG = "voidheart_dungeon_mob";
    private static final int STAGES = CorruptedBarnacle.GROWN + 1;

    private DungeonMobSpawner()
    {
    }

    static void spawn(WorldGenLevel level, DungeonPlan plan, BlockPos origin, int minX, int minZ)
    {
        int skipped = 0;
        for (var placement : plan.mobs())
        {
            int x = origin.getX() + placement.x();
            int z = origin.getZ() + placement.z();
            if (x < minX || x >= minX + 16 || z < minZ || z >= minZ + 16)
                continue;

            var pos = new BlockPos(x, origin.getY() + placement.y(), z);
            if (placement.scanHeight() > 0)
                pos = findFloor(level, pos, placement.scanHeight(), placement.mob());
            if (pos == null || !isSafe(level, pos) || !spawnAt(level, placement, pos))
                skipped++;
        }
        if (skipped > 0)
        {
            var address = DungeonAddress.at(origin.getX(), origin.getZ());
            if (address != null)
                DungeonReinforcements.skippedAtGeneration(address, skipped);
        }
    }

    /**
     * Where a placement would take shape in a dungeon already standing, or null if there is no safe room for it.
     */
    static @Nullable BlockPos resolve(ServerLevelAccessor level, DungeonMobTable.Placement placement, BlockPos origin)
    {
        var pos = origin.offset(placement.x(), placement.y(), placement.z());
        if (placement.scanHeight() > 0)
            pos = findFloor(level, pos, placement.scanHeight(), placement.mob());
        else if (!hasRoom(level, pos, placement.mob()))
            return null;
        return pos != null && isSafe(level, pos) ? pos : null;
    }

    private static @Nullable BlockPos findFloor(ServerLevelAccessor level, BlockPos from, int height, DungeonMob mob)
    {
        var pos = new BlockPos.MutableBlockPos();
        for (int up = 0; up < height; up++)
        {
            pos.set(from.getX(), from.getY() + up, from.getZ());
            if (hasRoom(level, pos, mob) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && isSafe(level, pos))
                return pos.immutable();
        }
        return null;
    }

    private static boolean hasRoom(ServerLevelAccessor level, BlockPos pos, DungeonMob mob)
    {
        for (int up = 0; up < mob.height; up++)
        {
            for (int dz = -mob.halfWidth; dz <= mob.halfWidth; dz++)
            {
                for (int dx = -mob.halfWidth; dx <= mob.halfWidth; dx++)
                {
                    if (!level.getBlockState(pos.offset(dx, up, dz)).isAir())
                        return false;
                }
            }
        }
        return true;
    }

    /**
     * Prepared structures hold fire and magma the plan knows nothing of, and a mob left there would be dead before anyone came.
     */
    private static boolean isSafe(ServerLevelAccessor level, BlockPos pos)
    {
        var ground = level.getBlockState(pos.below());
        return !ground.is(Blocks.MAGMA_BLOCK) && !ground.is(BlockTags.CAMPFIRES) && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty();
    }

    /**
     * @return whether the mob took shape
     */
    static boolean spawnAt(ServerLevelAccessor level, DungeonMobTable.Placement placement, BlockPos pos)
    {
        var mob = create(level, placement.mob(), placement.surface(), placement.elite(), pos);
        if (mob == null)
            return false;
        // Counted when it dies, so that a party knows how much of the dungeon has fallen
        mob.addTag(TRACKED_TAG);
        level.addFreshEntityWithPassengers(mob);
        return true;
    }

    /**
     * A mob of a dungeon's roster called up by something other than the dungeon's own plan, which its party never counts toward it being cleared.
     *
     * @return the mob, already in the world, or null if it could not take shape
     */
    public static @Nullable Mob summon(ServerLevelAccessor level, DungeonMob kind, @Nullable EliteAffix elite, BlockPos pos)
    {
        var mob = create(level, kind, Direction.UP, elite, pos);
        if (mob != null)
            level.addFreshEntityWithPassengers(mob);
        return mob;
    }

    /**
     * Whether a mob of that kind has room to take shape here, out of fire and fluid.
     */
    public static boolean canStand(ServerLevelAccessor level, BlockPos pos, DungeonMob kind)
    {
        return hasRoom(level, pos, kind) && isSafe(level, pos);
    }

    private static @Nullable Mob create(ServerLevelAccessor level, DungeonMob kind, Direction surface, @Nullable EliteAffix elite, BlockPos pos)
    {
        var mob = type(kind).create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null)
            return null;

        // A sentinel stands facing the way its plan turned it, which is into its room
        float yaw = kind == DungeonMob.SENTINEL_STATUE && surface.getAxis().isHorizontal()
                    ? surface.toYRot()
                    : Math.floorMod(pos.getX() * 31 + pos.getZ() * 17, 360);
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        if (mob instanceof CorruptedBarnacle barnacle)
            barnacle.setStage(Math.floorMod(pos.getX() + pos.getY() + pos.getZ(), STAGES));
        if (mob instanceof CrawlerMonster crawler)
            crawler.settleOn(pos, surface);

        mob.setPersistenceRequired();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        if (elite != null)
            EliteMobs.make(mob, elite);
        return mob;
    }

    public static EntityType<? extends Mob> type(DungeonMob mob)
    {
        return switch (mob)
        {
            case VOID_SKELETON -> VoidHeartEntities.VOID_SKELETON;
            case VOID_GHOUL -> VoidHeartEntities.VOID_GHOUL;
            case WRAITH -> VoidHeartEntities.WRAITH;
            case WRAITH_SCARAB -> VoidHeartEntities.WRAITH_SCARAB;
            case WRAITH_BEAST -> VoidHeartEntities.WRAITH_BEAST;
            case CRAB_SMALL -> VoidHeartEntities.CORRUPTED_CRAB_SMALL;
            case CRAB_MEDIUM -> VoidHeartEntities.CORRUPTED_CRAB_MEDIUM;
            case CRAB_LARGE -> VoidHeartEntities.CORRUPTED_CRAB_LARGE;
            case BARNACLE -> VoidHeartEntities.CORRUPTED_BARNACLE;
            case FALLEN_NOVICE -> VoidHeartEntities.FALLEN_NOVICE;
            case FALLEN_ADEPT -> VoidHeartEntities.FALLEN_ADEPT;
            case FALLEN_ELDER -> VoidHeartEntities.FALLEN_ELDER;
            case EYE_MAW -> VoidHeartEntities.EYE_MAW;
            case ARCANE_EYE -> VoidHeartEntities.ARCANE_EYE;
            case LARGE_EYE_MAW -> VoidHeartEntities.LARGE_EYE_MAW;
            case MARIONETTE_SOLDIER -> VoidHeartEntities.MARIONETTE_SOLDIER;
            case MARIONETTE_DANCER -> VoidHeartEntities.MARIONETTE_DANCER;
            case MARIONETTE_JESTER -> VoidHeartEntities.MARIONETTE_JESTER;
            case SENTINEL_STATUE -> VoidHeartEntities.SENTINEL_STATUE;
            case FOREMAN -> VoidHeartEntities.FOREMAN;
            case SENESCHAL -> VoidHeartEntities.SENESCHAL;
            case AUROCHS -> VoidHeartEntities.AUROCHS;
            case PENITENT -> VoidHeartEntities.PENITENT;
            case SANDCLAD -> VoidHeartEntities.SANDCLAD;
            case PEACOCK -> VoidHeartEntities.PEACOCK;
            case UNDERSTUDY -> VoidHeartEntities.UNDERSTUDY;
            case CANTOR -> VoidHeartEntities.CANTOR;
            case UNDERTOW -> VoidHeartEntities.UNDERTOW;
            case LAMMERGEIER -> VoidHeartEntities.LAMMERGEIER;
            case CAP_MOTHER -> VoidHeartEntities.CAP_MOTHER;
            case COLONY -> VoidHeartEntities.COLONY_BELL;
        };
    }
}
