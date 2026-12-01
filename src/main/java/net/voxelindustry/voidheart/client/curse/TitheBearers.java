package net.voxelindustry.voidheart.client.curse;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.curse.CursePayloads;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/**
 * Every player this client sees under the tithe, its own player included. Unlike the other curses, the people around the bearer see it too.
 */
public final class TitheBearers
{
    public static final double REACH_RANGE  = 12;
    public static final double LET_GO_RANGE = 15;

    private static final Map<Integer, TitheBearer> BEARERS = new HashMap<>();

    private TitheBearers()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(CursePayloads.Bear.TYPE, (payload, context) -> begin(payload.entityId(), payload.seed(), payload.age()));
        ClientPlayNetworking.registerGlobalReceiver(CursePayloads.Unbear.TYPE, (payload, context) -> end(payload.entityId()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(TitheBearers::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(TitheBearers::collectSubmits);
    }

    static void begin(int entityId, long seed, int age)
    {
        end(entityId);
        BEARERS.put(entityId, new TitheBearer(entityId, seed, age));
    }

    static void end(int entityId)
    {
        var bearer = BEARERS.remove(entityId);
        if (bearer != null)
            bearer.close();
    }

    public static void clear()
    {
        BEARERS.values().forEach(TitheBearer::close);
        BEARERS.clear();
    }

    public static @Nullable TitheBearer of(Entity entity)
    {
        return BEARERS.get(entity.getId());
    }

    public static boolean replacesShadowOf(Entity entity)
    {
        var bearer = BEARERS.get(entity.getId());
        return bearer != null && bearer.showing();
    }

    private static void tick(Minecraft minecraft)
    {
        if (BEARERS.isEmpty())
            return;
        if (minecraft.level == null)
        {
            clear();
            return;
        }
        if (minecraft.isPaused() || !minecraft.level.tickRateManager().runsNormally())
            return;

        var iterator = BEARERS.values().iterator();
        while (iterator.hasNext())
        {
            var bearer = iterator.next();
            if (!(minecraft.level.getEntity(bearer.entityId()) instanceof AbstractClientPlayer player) || bearer.isFinished())
            {
                bearer.close();
                iterator.remove();
                continue;
            }
            bearer.tick(minecraft, player, TitheTimeline.reaching(bearer.age() + 1) ? nearest(player, bearer) : null);
        }
    }

    /**
     * Whom the tithe reaches for: the nearest other player in range, or failing one, the nearest creature, passing over anyone already within its hand.
     */
    private static @Nullable Entity nearest(AbstractClientPlayer bearer, TitheBearer tithe)
    {
        var area = bearer.getBoundingBox().inflate(REACH_RANGE);
        var byDistance = Comparator.comparingDouble((Entity entity) -> entity.distanceToSqr(bearer));
        var candidates = bearer.level().getEntitiesOfClass(LivingEntity.class, area,
                entity -> reachable(bearer, entity) && entity.distanceToSqr(bearer) <= REACH_RANGE * REACH_RANGE && !tithe.withinHand(entity));
        var player = candidates.stream().filter(Player.class::isInstance).min(byDistance);
        if (player.isPresent())
            return player.get();
        return candidates.stream().min(byDistance).orElse(null);
    }

    static boolean reachable(AbstractClientPlayer bearer, Entity entity)
    {
        return entity != bearer && entity instanceof LivingEntity && entity.isAlive() && !entity.isRemoved() && !entity.isSpectator()
                && !(entity instanceof ArmorStand);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        if (BEARERS.isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        float partialTicks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (var bearer : BEARERS.values())
            bearer.submit(context.poseStack(), context.submitNodeCollector(), camera, partialTicks);
    }
}
