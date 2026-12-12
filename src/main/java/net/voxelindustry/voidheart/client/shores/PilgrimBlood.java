package net.voxelindustry.voidheart.client.shores;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.curse.OmenSplashParticle;
import net.voxelindustry.voidheart.client.curse.VigilDropParticle;
import net.voxelindustry.voidheart.client.model.VigilFigureModel;
import net.voxelindustry.voidheart.client.render.shores.PilgrimRender;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The black blood that drips off a pilgrim: slowly from under its hood and the hem of its robe while it waits, faster once it wakes, and from every rune it
 * has lost, so the more it is broken the more it bleeds.
 */
public final class PilgrimBlood
{
    /** Drops a tick from a pilgrim that sleeps, one awake and each rune it has lost. */
    private static final float DRIPS_ASLEEP   = 0.12F;
    private static final float DRIPS_AWAKE    = 0.35F;
    private static final float DRIPS_PER_RUNE = 0.14F;
    /** Of its drops, the share off its hood and, once it has broken any, off its broken runes; the rest fall off the hem of its robe. */
    private static final float SHARE_HOOD     = 0.25F;
    private static final float SHARE_RUNES    = 0.45F;
    private static final float SIZE_MIN       = 0.13F;
    private static final float SIZE_MAX       = 0.2F;
    /** How near to the player a pilgrim bleeds where it can be seen. */
    private static final double SEEN_WITHIN   = 64;
    private static final int    SCAN_BLOCKS   = 24;
    private static final int    MAX_PARTICLES = 400;

    private static final Identifier[] DROP_SPRITES = {
            Identifier.fromNamespaceAndPath(MODID, "curse_vigil_drop0"),
            Identifier.fromNamespaceAndPath(MODID, "curse_vigil_drop1"),
            Identifier.fromNamespaceAndPath(MODID, "curse_vigil_drop2")
    };
    private static final Identifier[] SPLASH_SPRITES = {
            Identifier.fromNamespaceAndPath(MODID, "curse_vigil_splash0"),
            Identifier.fromNamespaceAndPath(MODID, "curse_vigil_splash1")
    };

    private static final RandomSource   random = RandomSource.create();
    private static final List<Particle> blood  = new ArrayList<>();
    private static final Map<Integer, Float> due    = new HashMap<>();

    private PilgrimBlood()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        var player = minecraft.player;
        if (level == null || player == null || minecraft.isPaused())
        {
            blood.clear();
            due.clear();
            return;
        }
        blood.removeIf(particle -> !particle.isAlive());
        var near = level.getEntitiesOfClass(Pilgrim.class, new AABB(player.blockPosition()).inflate(SEEN_WITHIN), Pilgrim::isAlive);
        due.keySet().removeIf(id -> near.stream().noneMatch(pilgrim -> pilgrim.getId() == id));
        for (var pilgrim : near)
            bleed(minecraft, level, pilgrim);
    }

    private static void bleed(Minecraft minecraft, ClientLevel level, Pilgrim pilgrim)
    {
        int broken = pilgrim.broken();
        float rate = pilgrim.isAwake() ? DRIPS_AWAKE + DRIPS_PER_RUNE * broken : DRIPS_ASLEEP;
        float owed = due.getOrDefault(pilgrim.getId(), 0F) + rate;
        while (owed >= 1)
        {
            owed--;
            if (blood.size() >= MAX_PARTICLES)
                continue;
            float source = random.nextFloat();
            var at = new Vector3f();
            if (source < SHARE_HOOD)
            {
                VigilFigureModel.hoodFold(0, at);
                at.x += (random.nextFloat() - 0.5F) * 2 * VigilFigureModel.FOLD_HALF_WIDTH;
            }
            else if (source < SHARE_HOOD + SHARE_RUNES && broken > 0)
            {
                var slot = PilgrimRender.runeSlot(PilgrimRender.BREAK_ORDER[random.nextInt(broken)]);
                at.set(slot[0], slot[1] + PilgrimRender.RUNE_HALF, slot[2]);
            }
            else
                VigilFigureModel.stripEnd(random.nextInt(VigilFigureModel.stripCount()), at);
            drip(minecraft, level, toWorld(pilgrim, at));
        }
        due.put(pilgrim.getId(), owed);
    }

    /** Where a point of the figure is in the world, as {@link PilgrimRender} places it, leaving out its bob. */
    private static Vec3 toWorld(Pilgrim pilgrim, Vector3f inModel)
    {
        float radians = pilgrim.yBodyRot * Mth.DEG_TO_RAD;
        float cos = Mth.cos(radians);
        float sin = Mth.sin(radians);
        float blocks = PilgrimRender.SCALE / 16;
        return new Vec3(pilgrim.getX() + (inModel.x * cos + inModel.z * sin) * blocks,
                pilgrim.getY() + (VigilFigureModel.HEM_Y - inModel.y) * blocks,
                pilgrim.getZ() + (inModel.x * sin - inModel.z * cos) * blocks);
    }

    private static void drip(Minecraft minecraft, ClientLevel level, Vec3 from)
    {
        double surface = landingBelow(level, from.x, from.y, from.z);
        var atlas = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        var sprite = atlas.getSprite(DROP_SPRITES[random.nextInt(DROP_SPRITES.length)]);
        var drop = new VigilDropParticle(level, from.x, from.y, from.z, surface, Mth.lerp(random.nextFloat(), SIZE_MIN, SIZE_MAX), sprite, PilgrimBlood::land);
        minecraft.particleEngine.add(drop);
        blood.add(drop);
    }

    private static void land(ClientLevel level, double x, double surface, double z)
    {
        var minecraft = Minecraft.getInstance();
        var atlas = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        var splash = new OmenSplashParticle(level, x, surface, z, atlas.getSprite(SPLASH_SPRITES[random.nextInt(SPLASH_SPRITES.length)]));
        minecraft.particleEngine.add(splash);
        blood.add(splash);
    }

    /** The top of whatever a drop falling from there lands on, NaN when it is too far down to wait for. */
    private static double landingBelow(ClientLevel level, double x, double fromY, double z)
    {
        var cursor = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(fromY), Mth.floor(z));
        double insideX = x - cursor.getX();
        double insideZ = z - cursor.getZ();
        for (int i = 0; i < SCAN_BLOCKS; i++)
        {
            var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            double top = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y, insideX, insideZ);
            if (top > 0 && cursor.getY() + top <= fromY)
                return cursor.getY() + top;
            cursor.move(Direction.DOWN);
        }
        return Double.NaN;
    }
}
