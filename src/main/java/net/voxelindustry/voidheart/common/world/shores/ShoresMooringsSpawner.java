package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMob;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobSpawner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;

/**
 * Stands the creatures each moored world brought with it, once, as the chunk they stand in first generates ({@link ShoresMooring#stands()}): a dungeon's
 * or a district's own roster, or the overworld's monsters and the farmstead's beasts. Kept, but tied to no dungeon or district.
 */
public final class ShoresMooringsSpawner
{
    private ShoresMooringsSpawner()
    {
    }

    static void spawn(WorldGenRegion region)
    {
        var chunk = region.getCenter();
        int dominion = VoidShores.dominionAt(chunk.getMiddleBlockX());
        if (dominion < 0)
            return;
        var plan = ShoresPlan.of(region.getSeed());
        for (var mooring : plan.moorings(dominion).moorings())
        {
            for (var stand : mooring.stands())
            {
                if (stand.x() >> 4 != chunk.x() || stand.z() >> 4 != chunk.z())
                    continue;
                var pos = new BlockPos(stand.x(), stand.y(), stand.z());
                if (stand.kind() == ShoresWreck.Kind.DUNGEON)
                {
                    DungeonMobSpawner.summon(region, DungeonMob.values()[stand.mob()], null, pos);
                    continue;
                }
                var type = stand.kind() == ShoresWreck.Kind.DAEDALUS ? DaedalusMobSpawner.type(DaedalusMob.values()[stand.mob()])
                                                                    : beast(ShoresMooring.Beast.values()[stand.mob()]);
                var mob = type.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
                if (mob == null)
                    continue;
                mob.snapTo(stand.x() + 0.5, stand.y(), stand.z() + 0.5, stand.yaw(), 0);
                mob.setYHeadRot(stand.yaw());
                mob.setYBodyRot(stand.yaw());
                mob.setPersistenceRequired();
                mob.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                region.addFreshEntityWithPassengers(mob);
            }
        }
    }

    /** The vanilla creature a moored piece of the overworld brought. */
    public static EntityType<? extends Mob> beast(ShoresMooring.Beast beast)
    {
        return switch (beast)
        {
            case ZOMBIE -> EntityTypes.ZOMBIE;
            case SKELETON -> EntityTypes.SKELETON;
            case SPIDER -> EntityTypes.SPIDER;
            case CREEPER -> EntityTypes.CREEPER;
            case COW -> EntityTypes.COW;
            case SHEEP -> EntityTypes.SHEEP;
            case PIG -> EntityTypes.PIG;
            case CHICKEN -> EntityTypes.CHICKEN;
        };
    }
}
