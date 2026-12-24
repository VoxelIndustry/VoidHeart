package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Handmaiden's Mask, of the keeper whose hands come out of the walls. A foe its wearer strikes by hand with a wall close by is seized by
 * {@link StoneHands} out of it and held there a while. The stone then leaves that foe alone for a time, and never takes one too great to hold.
 */
public final class HandmaidensMask
{
    /** The hands at work for each wearer, and until when each foe is left alone. */
    private static final Map<UUID, List<StoneHands>> HANDS = new HashMap<>();
    private static final Map<UUID, Long>             RESTS = new HashMap<>();

    private HandmaidensMask()
    {
    }

    static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register(HandmaidensMask::onHurt);
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            HANDS.clear();
            RESTS.clear();
        });
    }

    private static void onHurt(LivingEntity foe, DamageSource source, float baseDamage, float damageTaken, boolean blocked)
    {
        if (blocked || damageTaken <= 0 || !foe.isAlive() || !KeeperMasks.byHand(source, foe) || !(source.getEntity() instanceof ServerPlayer wearer)
                || !KeeperMasks.wears(wearer, KeeperMask.HANDMAIDEN) || KeeperMasks.unmoved(foe))
            return;
        var level = wearer.level();
        long now = level.getGameTime();
        RESTS.values().removeIf(until -> until <= now);
        if (RESTS.containsKey(foe.getUUID()) || !KeeperMasks.mayStrike(level, wearer, foe, true))
            return;
        var hands = HANDS.computeIfAbsent(wearer.getUUID(), id -> new ArrayList<>());
        hands.removeIf(held -> !held.holds());
        if (hands.size() >= WallHands.MOST)
            return;
        var wall = wall(level, foe);
        if (wall == null)
            return;
        hands.add(StoneHands.reach(level, foe, wall.getLocation(), wall.getDirection()));
        RESTS.put(foe.getUUID(), now + WallHands.COMES + WallHands.CLOSES + WallHands.HOLDS + WallHands.RESTS);
    }

    /** The nearest whole wall to a foe's side. */
    static @Nullable BlockHitResult wall(ServerLevel level, LivingEntity foe)
    {
        var from = foe.position().add(0, foe.getBbHeight() * 0.55, 0);
        BlockHitResult nearest = null;
        for (var way : Direction.Plane.HORIZONTAL)
        {
            var hit = level.clip(new ClipContext(from, from.add(way.getUnitVec3().scale(foe.getBbWidth() / 2 + WallHands.REACH)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, foe));
            if (hit.getType() != HitResult.Type.BLOCK || hit.isInside() || hit.getDirection() != way.getOpposite()
                    || !level.getBlockState(hit.getBlockPos()).isFaceSturdy(level, hit.getBlockPos(), hit.getDirection()))
                continue;
            if (nearest == null || hit.getLocation().distanceToSqr(from) < nearest.getLocation().distanceToSqr(from))
                nearest = hit;
        }
        return nearest;
    }
}
