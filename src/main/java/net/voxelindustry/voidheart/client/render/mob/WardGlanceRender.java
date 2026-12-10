package net.voxelindustry.voidheart.client.render.mob;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.mausoleum.FuneraryFlames;
import net.voxelindustry.voidheart.common.content.mob.WardGlancePayload;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A blow glancing off a warded elite: a small curved patch of shards lights up where the blow met the ward, holds a moment, then cracks apart, the
 * shards flying back toward the blow and falling as they shrink away. The last charge shatters wider, so the ward is seen to break.
 * <p>
 * Each shard is a pixel sprite in the colours of the elite's flame, dark-rimmed so it reads by day, drawn facing the viewer once in
 * {@link FuneraryFlames#TYPE}: cutout and full bright, writing depth, so shards that cross sort among themselves and with the mob. They shrink in whole
 * steps rather than fade. The patch follows the mob, since a dancer would leave it hanging in the air. Per frame: up to {@value #BROKEN_SHARDS} quads a
 * glance, a handful of glances at once.
 */
public final class WardGlanceRender
{
    private static final int    SHARDS        = 6;
    private static final int    BROKEN_SHARDS = 11;
    private static final float  PATCH_RADIUS  = 0.26F;
    private static final float  BROKEN_RADIUS = 0.42F;
    // How far over the body's box the patch stands, and how much more its middle bulges toward the blow, so it reads as a shell
    private static final float  LIFT          = 0.06F;
    private static final float  BULGE         = 0.1F;
    // Half a shard's side: three pixels of a block, then two, then one as it shrinks
    private static final float  SHARD_HALF    = 3 / 32F;
    private static final int[]  SHRINK_AT     = { 5, 7, 9 };
    private static final int    HOLD_TICKS    = 2;
    private static final int    LIFE_TICKS    = 9;
    private static final float  FLY_SPEED     = 0.07F;
    private static final float  BROKEN_SPEED  = 0.11F;
    // How much of a shard's flight is back toward the blow rather than out across the patch
    private static final float  FLY_OUTWARD   = 0.55F;
    private static final float  GRAVITY       = 0.014F;
    private static final int    SHAPES        = 3;

    /** The families whose flame has shard sprites; others take the generic ones. */
    private static final Set<DungeonMob.Family> PAINTED = Set.of(DungeonMob.Family.GENERIC, DungeonMob.Family.PEST, DungeonMob.Family.FALLEN,
            DungeonMob.Family.EYE, DungeonMob.Family.MARIONETTE, DungeonMob.Family.SENTINEL);

    private record Shard(Vec3 offset, Vec3 velocity, Identifier sprite)
    {
    }

    private static final class Glance
    {
        final int         entityId;
        final long        start;
        final Vec3        anchor;
        final List<Shard> shards = new ArrayList<>();
        @Nullable Vec3    lastBase;

        Glance(int entityId, long start, Vec3 anchor)
        {
            this.entityId = entityId;
            this.start = start;
            this.anchor = anchor;
        }
    }

    private static final List<Glance> GLANCES = new ArrayList<>();

    private WardGlanceRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(WardGlancePayload.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level != null && level.getEntity(payload.entityId()) instanceof Entity entity)
                GLANCES.add(glance(payload, entity, level.getGameTime()));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(WardGlanceRender::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client.level));
    }

    public static void clear()
    {
        GLANCES.clear();
    }

    /** How many glances are being drawn, for game tests. */
    public static int active()
    {
        return GLANCES.size();
    }

    private static Glance glance(WardGlancePayload payload, Entity entity, long now)
    {
        var random = new Random(payload.seed());
        var glance = new Glance(entity.getId(), now, payload.at().subtract(entity.position()));
        var outward = payload.outward();
        // Two directions across the patch, square to the way the blow came from
        var across = Math.abs(outward.y) > 0.9 ? new Vec3(1, 0, 0) : outward.cross(new Vec3(0, 1, 0)).normalize();
        var along = across.cross(outward).normalize();

        int count = payload.broken() ? BROKEN_SHARDS : SHARDS;
        float radius = payload.broken() ? BROKEN_RADIUS : PATCH_RADIUS;
        float speed = payload.broken() ? BROKEN_SPEED : FLY_SPEED;
        var family = EliteFlameRender.family(entity.getType());
        var name = (PAINTED.contains(family) ? family : DungeonMob.Family.GENERIC).name().toLowerCase(Locale.ROOT);
        for (int i = 0; i < count; i++)
        {
            // Spread round the patch with a little jitter, the first at its middle
            double angle = (i + random.nextDouble() * 0.6) / count * Math.PI * 2;
            double reach = i == 0 ? 0 : radius * (0.45 + random.nextDouble() * 0.55);
            double share = reach / radius;
            var flat = across.scale(Math.cos(angle) * reach).add(along.scale(Math.sin(angle) * reach));
            var offset = flat.add(outward.scale(LIFT + BULGE * (1 - share * share)));
            var spread = reach < 1.0E-3 ? Vec3.ZERO : flat.normalize();
            var velocity = spread.scale(1 - FLY_OUTWARD).add(outward.scale(FLY_OUTWARD)).normalize().scale(speed * (0.7 + random.nextDouble() * 0.6));
            var sprite = Identifier.fromNamespaceAndPath(MODID, "block/elite_ward_shard_" + name + "_" + random.nextInt(SHAPES));
            glance.shards.add(new Shard(offset, velocity, sprite));
        }
        return glance;
    }

    private static void tick(@Nullable ClientLevel level)
    {
        if (level == null)
        {
            GLANCES.clear();
            return;
        }
        long now = level.getGameTime();
        GLANCES.removeIf(glance -> now - glance.start >= LIFE_TICKS);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || GLANCES.isEmpty())
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;
        var rotation = minecraft.gameRenderer.mainCamera().rotation();
        var right = rotation.transform(new Vector3f(1, 0, 0));
        var up = rotation.transform(new Vector3f(0, 1, 0));

        var quads = new ArrayList<Quad>();
        for (var glance : GLANCES)
        {
            float age = level.getGameTime() - glance.start + partialTicks;
            if (age < 0 || age >= LIFE_TICKS)
                continue;
            // Follows the mob while it lives; once it is gone, the shards stay where it was last seen
            var entity = level.getEntity(glance.entityId);
            var base = entity != null ? entity.getPosition(partialTicks) : glance.lastBase;
            if (base == null)
                continue;
            glance.lastBase = base;
            float half = SHARD_HALF * sizeStep(age);
            float flight = Math.max(0, age - HOLD_TICKS);
            for (var shard : glance.shards)
            {
                var at = base.add(glance.anchor).add(shard.offset()).add(shard.velocity().scale(flight)).add(0, -GRAVITY * flight * flight / 2, 0);
                quads.add(new Quad(FuneraryFlames.sprite(shard.sprite()), (float) (at.x - camera.x), (float) (at.y - camera.y), (float) (at.z - camera.z), half));
            }
        }
        if (quads.isEmpty())
            return;

        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.setIdentity();
        context.submitNodeCollector().submitCustomGeometry(poseStack, FuneraryFlames.TYPE, (pose, buffer) ->
        {
            for (var quad : quads)
                FuneraryFlames.billboard(pose, buffer, quad.sprite(), quad.x(), quad.y(), quad.z(), right, up, quad.half(), quad.half());
        });
        poseStack.popPose();
    }

    /** Whole thirds of a shard's size, stepping down as it falls away. */
    private static float sizeStep(float age)
    {
        int steps = 3;
        for (int at : SHRINK_AT)
        {
            if (age >= at)
                steps--;
        }
        return steps / 3F;
    }

    private record Quad(net.minecraft.client.renderer.texture.TextureAtlasSprite sprite, float x, float y, float z, float half)
    {
    }
}
