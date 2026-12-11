package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What every blast and stray bullet in the Underway sets off: a shell, a Sapper, a volatile heart or a cook-off, and the bolts its guns miss with. Each tells the fort's hazards here, so they answer every
 * cause alike.
 */
public final class UnderwayBlasts
{
    /** A cell case going up: an explosion, which blast protection and armour soften. */
    public static final ResourceKey<DamageType> COOK_OFF = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "cook_off"));

    private UnderwayBlasts()
    {
    }

    /** A blast: every armed case in its reach with nothing solid between starts its whole tell, every main under pressure ruptures, and every held surge door bursts. */
    public static void blast(ServerLevel level, Vec3 at, double radius)
    {
        reach(level, at, radius, false);
    }

    /** A case going up: the cases in its reach start as far along their tell as they lie close, so the chain runs on along the racks. */
    static void cookOff(ServerLevel level, Vec3 at)
    {
        reach(level, at, UnderwayBalance.COOK_REACH, true);
    }

    /** A bullet stopped against a block: a case cooks, a main under pressure ruptures. */
    public static void shot(ServerLevel level, BlockPos pos)
    {
        if (!UnderwayCellBlock.cook(level, pos, 1))
            UnderwayMainBlock.rupture(level, pos);
    }

    /** @return whether a burst may hurt a body: anyone living but a player in creative or watching */
    static boolean canBeHurt(LivingEntity body)
    {
        return body.isAlive() && !(body instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    private static void reach(ServerLevel level, Vec3 at, double radius, boolean chain)
    {
        int around = (int) Math.ceil(radius);
        var middle = BlockPos.containing(at);
        var pos = new BlockPos.MutableBlockPos();
        for (int dy = -around; dy <= around; dy++)
        {
            for (int dx = -around; dx <= around; dx++)
            {
                for (int dz = -around; dz <= around; dz++)
                {
                    pos.setWithOffset(middle, dx, dy, dz);
                    var centre = Vec3.atCenterOf(pos);
                    double distance = centre.distanceTo(at);
                    if (distance > radius || !level.isLoaded(pos))
                        continue;
                    var block = level.getBlockState(pos).getBlock();
                    if (!(block instanceof UnderwayCellBlock) && !(block instanceof UnderwayMainBlock) && !(block instanceof UnderwaySurgeDoorBlock) || !isReached(level, at, pos))
                        continue;
                    if (block instanceof UnderwaySurgeDoorBlock)
                        UnderwaySurgeDoorBlock.burst(level, pos.immutable());
                    else if (block instanceof UnderwayMainBlock)
                        UnderwayMainBlock.rupture(level, pos.immutable());
                    else
                        UnderwayCellBlock.cook(level, pos.immutable(), chain ? CookOff.chainStage(distance) : 1);
                }
            }
        }
    }

    /** @return whether nothing but the target itself, a case, a main or a surge door stands between a blast and it */
    private static boolean isReached(ServerLevel level, Vec3 at, BlockPos target)
    {
        var hit = level.clip(new ClipContext(at, Vec3.atCenterOf(target), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target) || level.getBlockState(hit.getBlockPos()).getBlock() instanceof UnderwayCellBlock
                || level.getBlockState(hit.getBlockPos()).getBlock() instanceof UnderwayMainBlock || level.getBlockState(hit.getBlockPos()).getBlock() instanceof UnderwaySurgeDoorBlock;
    }
}
