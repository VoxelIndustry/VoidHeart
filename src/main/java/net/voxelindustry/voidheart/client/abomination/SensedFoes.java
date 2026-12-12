package net.voxelindustry.voidheart.client.abomination;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.InsightSight;
import net.voxelindustry.voidheart.common.content.abomination.CreatureSenses;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What the player's creatures sense, shown to them alone as a rose silhouette through walls, as Insight shows a wall-crosser. Each creature's foes stand
 * until it sends others, and fall away once it is no longer in the level.
 */
public final class SensedFoes
{
    public static final int   COLOR = 0xE8707E;
    public static final float ALPHA = 0.4F;

    public static final RenderStateDataKey<Float> KEY = RenderStateDataKey.create(() -> "voidheart:sensed_foe");

    private static final Map<Integer, Set<Integer>> BY_CREATURE = new HashMap<>();
    private static final Set<Integer>               SENSED      = new HashSet<>();

    private SensedFoes()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(CreatureSenses.Payload.TYPE, (payload, context) ->
        {
            if (payload.sensed().isEmpty())
                BY_CREATURE.remove(payload.creature());
            else
                BY_CREATURE.put(payload.creature(), Set.copyOf(payload.sensed()));
            rebuild();
        });
        ClientTickEvents.END_CLIENT_TICK.register(SensedFoes::tick);
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(SensedFoes::clear));
    }

    private static void tick(Minecraft minecraft)
    {
        if (BY_CREATURE.isEmpty() || minecraft.level == null || minecraft.level.getGameTime() % 20 != 0)
            return;
        if (BY_CREATURE.keySet().removeIf(id -> minecraft.level.getEntity(id) == null))
            rebuild();
    }

    private static void rebuild()
    {
        SENSED.clear();
        BY_CREATURE.values().forEach(SENSED::addAll);
    }

    private static void clear()
    {
        BY_CREATURE.clear();
        SENSED.clear();
    }

    /** The silhouette's strength for this creature, 0 when none of the player's creatures senses it. */
    public static float silhouette(LivingEntity entity)
    {
        if (SENSED.isEmpty() || !SENSED.contains(entity.getId()))
            return 0;
        return ALPHA * InsightSight.breath(entity);
    }

    /** For tests: whether one of the player's creatures senses this entity. */
    public static boolean senses(int entityId)
    {
        return SENSED.contains(entityId);
    }
}
