package net.voxelindustry.voidheart.client.shadowflesh;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowRules;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Draws whoever is a cloud of Shadow Flesh, in place of their body: a dense head of smoke that keeps up with them, drawn out behind it as it runs, and the
 * trail it leaves hanging on its way. Their own eyes, inside it, see wisps rushing past at the edges of the view and keep the middle clear.
 */
public final class ShadowCloud
{
    /** Whether the entity drawn is a cloud, whose body is left out. */
    public static final RenderStateDataKey<Boolean> KEY = RenderStateDataKey.create(() -> "voidheart:shadow_flesh");

    /** The share of the cloud's speed the view widens with. */
    private static final double SEEN_SHARE = 0.25;

    private static final double VISIBLE_RANGE = 96;
    private static final int    BODY_PUFFS    = 7;
    private static final int    TRAIL_PUFFS   = 7;
    private static final int    WISPS         = 2;
    /** Puffs thrown at once where a body comes apart or together. */
    private static final int    BURST_PUFFS   = 18;
    private static final double BURST_SPEED   = 0.12;
    /** How far out from the middle the cloud's puffs lie. */
    private static final double RADIUS        = 0.5;
    /** How high the cloud stands in its own eyes, below which it hides nothing they look at. */
    private static final double OWN_HEIGHT    = 0.5;
    /** The share of the cloud's way that its trail keeps. */
    private static final double TRAIL_CARRY   = 0.22;
    private static final double WISP_CARRY    = 0.3;

    private static SpriteSet sprites;
    /** Whoever was a cloud last tick, by entity id. */
    private static Set<Integer> clouds = new HashSet<>();
    /** The rush last begun for each cloud, by entity id, so that one still fading is taken up again rather than doubled. */
    private static final Map<Integer, ShadowRushSound> RUSHES = new HashMap<>();

    private ShadowCloud()
    {
    }

    public static void register()
    {
        ParticleProviderRegistry.getInstance().register(VoidHeart.SHADOW_SMOKE_PARTICLE, spriteSet ->
        {
            sprites = spriteSet;
            return (options, level, x, y, z, xAux, yAux, zAux, random) ->
                    ShadowSmokeParticle.trail(level, new Vec3(x, y, z), new Vec3(xAux, yAux, zAux), spriteSet.get(random));
        });
        ClientTickEvents.END_CLIENT_TICK.register(ShadowCloud::tick);
    }

    /** The speed a player's view widens with, given their real one. */
    public static double seenSpeed(Player player, double speed)
    {
        var instance = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (instance == null || instance.getModifier(ShadowFlesh.SPEED_ID) == null)
            return speed;
        return speed / (1 + ShadowRules.SPEED) * (1 + ShadowRules.SPEED * SEEN_SHARE);
    }

    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null)
        {
            clouds.clear();
            RUSHES.clear();
            return;
        }
        if (minecraft.isPaused() || sprites == null || !level.tickRateManager().runsNormally())
            return;

        var camera = minecraft.gameRenderer.mainCamera().position();
        var now = new HashSet<Integer>();
        for (var player : level.players())
        {
            boolean cloud = ShadowFlesh.isCloud(player);
            boolean was = clouds.contains(player.getId());
            if (cloud)
                now.add(player.getId());
            // Whoever is unseen stays so, smoke and all
            if (!cloud && !was || player.isInvisible() || player.position().distanceTo(camera) > VISIBLE_RANGE)
                continue;

            boolean own = player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
            var moved = player.position().subtract(player.xo, player.yo, player.zo);
            if (cloud != was)
                burst(minecraft, player, moved, own);
            if (!cloud)
                continue;
            // Asked each tick, since a cloud may first be seen long after it formed, or be another body after a portal
            var rush = RUSHES.get(player.getId());
            if (rush == null || !rush.follows(player))
                RUSHES.put(player.getId(), ShadowRushSound.play(minecraft, player));
            drift(minecraft, player, moved, own);
        }
        clouds = now;
        RUSHES.values().removeIf(ShadowRushSound::isStopped);
    }

    private static void drift(Minecraft minecraft, Player player, Vec3 moved, boolean own)
    {
        var random = player.getRandom();
        double height = own ? OWN_HEIGHT : player.getBbHeight();
        for (int i = 0; i < BODY_PUFFS; i++)
            minecraft.particleEngine.add(ShadowSmokeParticle.body(player, within(random, height), sprites.get(random)));
        for (int i = 0; i < TRAIL_PUFFS; i++)
        {
            // Spread along the tick's way, so the trail has no beads at a run
            var at = player.position().subtract(moved.scale(random.nextDouble())).add(within(random, height));
            minecraft.particleEngine.add(ShadowSmokeParticle.trail(minecraft.level, at, moved.scale(TRAIL_CARRY), sprites.get(random)));
        }
        if (own)
            rush(minecraft, player, moved, random);
    }

    /** Wisps torn off ahead of the cloud's own eyes and passed by, off the middle of the view. */
    private static void rush(Minecraft minecraft, Player player, Vec3 moved, RandomSource random)
    {
        if (moved.horizontalDistance() < 0.1)
            return;
        var ahead = moved.normalize();
        var side = new Vec3(-ahead.z, 0, ahead.x).normalize();
        for (int i = 0; i < WISPS; i++)
        {
            double angle = random.nextDouble() * Math.TAU;
            double out = 1.3 + random.nextDouble() * 0.8;
            var at = player.getEyePosition().add(ahead.scale(2.5 + random.nextDouble() * 1.5)).add(side.scale(Math.cos(angle) * out)).add(0, Math.sin(angle) * out * 0.8, 0);
            minecraft.particleEngine.add(ShadowSmokeParticle.wisp(minecraft.level, at, moved.scale(WISP_CARRY), sprites.get(random)));
        }
    }

    private static void burst(Minecraft minecraft, Player player, Vec3 moved, boolean own)
    {
        var random = player.getRandom();
        double height = own ? OWN_HEIGHT : player.getBbHeight();
        for (int i = 0; i < BURST_PUFFS; i++)
        {
            var offset = within(random, height);
            var out = new Vec3(offset.x, 0, offset.z).scale(BURST_SPEED / RADIUS);
            minecraft.particleEngine.add(ShadowSmokeParticle.trail(minecraft.level, player.position().add(offset), out.add(moved.scale(TRAIL_CARRY)), sprites.get(random)));
        }
    }

    /** Somewhere in an upright body of this height, fuller at its middle than its ends. */
    private static Vec3 within(RandomSource random, double height)
    {
        double share = random.nextDouble();
        double out = RADIUS * Math.sqrt(random.nextDouble()) * (0.55 + 0.45 * Math.sin(share * Math.PI));
        double angle = random.nextDouble() * Math.TAU;
        return new Vec3(Math.cos(angle) * out, 0.15 + share * (height - 0.25), Math.sin(angle) * out);
    }
}
