package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.GameEventTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Carries the world's noises to the keepers of the palatine halls near enough to hear them, far past the 16 blocks vanilla's own listeners reach. Only
 * keepers ticking listen, so elsewhere it costs one lookup a noise.
 */
public final class KeeperHearing
{
    private static final Map<ServerLevel, Set<PalatineKeeper>> LISTENING = new WeakHashMap<>();

    private KeeperHearing()
    {
    }

    /** Lets go of a level's keepers as it unloads, since each of them holds on to the level itself. */
    static void register()
    {
        ServerLevelEvents.UNLOAD.register((server, level) -> LISTENING.remove(level));
    }

    static void listen(ServerLevel level, PalatineKeeper keeper)
    {
        LISTENING.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(keeper);
    }

    public static void noise(ServerLevel level, Holder<GameEvent> event, Vec3 at, GameEvent.Context context)
    {
        var keepers = LISTENING.get(level);
        if (keepers == null || keepers.isEmpty())
            return;
        var maker = context.sourceEntity();
        var noise = of(event, maker);
        if (noise.reach() <= 0)
            return;
        keepers.removeIf(keeper -> keeper.isRemoved() || keeper.level() != level);
        for (var keeper : new ArrayList<>(keepers))
        {
            if (keeper.isAlive() && level.isPositionEntityTicking(keeper.blockPosition()) && noise.carries(keeper.position().distanceToSqr(at)))
                keeper.hear(noise, at, maker);
        }
    }

    private static HallNoise of(Holder<GameEvent> event, @org.jspecify.annotations.Nullable Entity maker)
    {
        // What the void's own do is no news to a keeper, nor is anyone in creative or spectating; a thing thrown is heard whoever threw it
        var whose = maker instanceof KernacianScorpion ridden && ridden.getControllingPassenger() != null ? ridden.getControllingPassenger() : maker;
        if (whose instanceof Player player && (player.isCreative() || player.isSpectator()) || maker instanceof Enemy || maker instanceof KeeperPart
                || maker != null && maker.dampensVibrations())
            return HallNoise.HUSHED;
        if (maker != null && maker.isSteppingCarefully() && event.is(GameEventTags.IGNORE_VIBRATIONS_SNEAKING))
            return HallNoise.HUSHED;
        if (event.is(GameEvent.PROJECTILE_LAND.key()))
            return HallNoise.CLATTER;
        if (event.is(GameEvent.EXPLODE.key()) || event.is(GameEvent.LIGHTNING_STRIKE.key()))
            return HallNoise.BLAST;
        if (maker instanceof Projectile || !(maker instanceof LivingEntity))
            return HallNoise.HUSHED;
        // Eight feet set down one at a time are hardly heard until it runs
        if (maker instanceof KernacianScorpion scorpion && event.is(GameEvent.STEP.key()))
            return HallNoise.step(!scorpion.runs(), true);
        if (event.is(GameEvent.STEP.key()))
            return HallNoise.step(false, maker.isSprinting());
        if (event.is(GameEvent.HIT_GROUND.key()))
            return HallNoise.LANDING;
        if (event.is(GameEvent.BLOCK_DESTROY.key()))
            return HallNoise.BREAKING;
        if (event.is(GameEvent.BLOCK_PLACE.key()) || event.is(GameEvent.BLOCK_ACTIVATE.key()) || event.is(GameEvent.BLOCK_OPEN.key())
                || event.is(GameEvent.CONTAINER_OPEN.key()) || event.is(GameEvent.PROJECTILE_SHOOT.key()) || event.is(GameEvent.INSTRUMENT_PLAY.key()))
            return HallNoise.HAND;
        if (event.is(GameEvent.ENTITY_DAMAGE.key()))
            return HallNoise.BLOW;
        return HallNoise.HUSHED;
    }
}
