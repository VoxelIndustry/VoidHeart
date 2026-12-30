package net.voxelindustry.voidheart.client.render.energy.ley;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.energy.grid.FieldShellRender;
import net.voxelindustry.voidheart.common.energy.ley.LeyGrowerTile;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneBalance;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneContent;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneTile;
import net.voxelindustry.voidheart.common.energy.ley.LeyWardTile;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * What ley blocks reach, shown on demand as a pylon's field is, by {@link FieldShellRender}, in ley teal: a ward's sphere while holding a ward or a standing
 * stone or looking at the ward, a grower's square while holding a grower or looking at it, and the sphere in which each connected stone feeds machines while
 * holding any of the three. Each finds its ground every couple of seconds.
 */
final class LeyRings
{
    private static final float FADE_IN       = 1 / 5F;
    private static final float FADE_OUT      = 1 / 10F;
    private static final int   GROUND_TICKS  = 40;
    private static final float GROWER_SIDE   = 2 * LeyStoneBalance.GROWER_RADIUS + 1;

    private enum Kind
    {
        WARD, GROWER, STONE
    }

    private record Key(BlockPos pos, Kind kind)
    {
    }

    private static final class Ring
    {
        float   alpha;
        /** How far it stands out whole from the others of its kind it overlaps, as the one looked at does. */
        float   focus;
        boolean wanted;
        @Nullable List<@Nullable Vec3> points;
        long    groundAt;
    }

    private static final Map<Key, Ring> RINGS = new HashMap<>();

    private LeyRings()
    {
    }

    static void clear()
    {
        RINGS.clear();
    }

    static void tick(Minecraft minecraft, long time)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null)
        {
            RINGS.clear();
            return;
        }

        boolean ward = holds(minecraft, LeyStoneContent.LEY_WARD.asItem());
        boolean stone = holds(minecraft, LeyStoneContent.LEY_STONE.asItem());
        boolean grower = holds(minecraft, LeyStoneContent.LEY_GROWER.asItem());
        var looked = minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;

        var wanted = new HashSet<Key>();
        for (var tile : LeyWardTile.CLIENT_LOADED)
        {
            if (ward || stone || tile.getBlockPos().equals(looked))
                wanted.add(new Key(tile.getBlockPos(), Kind.WARD));
        }
        for (var tile : LeyGrowerTile.CLIENT_LOADED)
        {
            if (grower || tile.getBlockPos().equals(looked))
                wanted.add(new Key(tile.getBlockPos(), Kind.GROWER));
        }
        if (ward || stone || grower)
        {
            for (var tile : LeyStoneTile.CLIENT_LOADED)
            {
                if (tile.isConnected())
                    wanted.add(new Key(tile.getBlockPos(), Kind.STONE));
            }
        }

        wanted.forEach(key -> RINGS.computeIfAbsent(key, k -> new Ring()));
        RINGS.forEach((key, ring) ->
        {
            ring.wanted = wanted.contains(key);
            ring.alpha = Mth.clamp(ring.alpha + (ring.wanted ? FADE_IN : -FADE_OUT), 0, 1);
            ring.focus = Mth.clamp(ring.focus + (key.pos().equals(looked) ? FADE_IN : -FADE_OUT), 0, 1);
            if (ring.alpha > 0 && (ring.points == null || time - ring.groundAt >= GROUND_TICKS))
            {
                ring.points = ground(minecraft.level, key);
                ring.groundAt = time;
            }
        });
        RINGS.values().removeIf(ring -> !ring.wanted && ring.alpha <= 0);
    }

    private static boolean holds(Minecraft minecraft, Item item)
    {
        return minecraft.player.getMainHandItem().is(item) || minecraft.player.getOffhandItem().is(item);
    }

    private static List<@Nullable Vec3> ground(Level level, Key key)
    {
        var center = Vec3.atCenterOf(key.pos());
        return switch (key.kind())
        {
            case WARD -> FieldShellRender.buildRing(level, center, LeyStoneBalance.WARD_RADIUS, LeyGround::stands);
            case STONE -> FieldShellRender.buildRing(level, center, LeyStoneBalance.STONE_SUPPLY_RADIUS, LeyGround::stands);
            case GROWER -> square(level, key.pos());
        };
    }

    /**
     * The edge of the square a grower tends, on the ground, starting each side at its corner.
     */
    private static List<@Nullable Vec3> square(Level level, BlockPos pos)
    {
        int steps = Math.round(GROWER_SIDE / FieldShellRender.RING_STEP);
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5;
        double half = GROWER_SIDE / 2;
        int reference = pos.getY();
        var points = new ArrayList<@Nullable Vec3>(steps * 4);
        for (int i = 0; i < steps * 4; i++)
        {
            double along = i % steps * FieldShellRender.RING_STEP - half;
            double x = cx + switch (i / steps)
            {
                case 0 -> along;
                case 1 -> half;
                case 2 -> -along;
                default -> -half;
            };
            double z = cz + switch (i / steps)
            {
                case 0 -> -half;
                case 1 -> along;
                case 2 -> half;
                default -> -along;
            };
            double y = LeyGround.surface(level, x, z, reference);
            points.add(Double.isNaN(y) ? null : new Vec3(x, y + FieldShellRender.RING_LIFT, z));
            if (!Double.isNaN(y))
                reference = Mth.floor(y);
        }
        return points;
    }

    /**
     * Each kind apart, so that wards dim one another where they overlap but never hide the stones inside them.
     */
    static void submit(LevelRenderContext context, Vec3 camera, float time)
    {
        for (var kind : Kind.values())
        {
            var shown = new ArrayList<FieldShellRender.Shown>();
            RINGS.forEach((key, ring) ->
            {
                if (key.kind() == kind && ring.points != null && ring.alpha > 0)
                    shown.add(shown(key, ring, ring.points));
            });
            FieldShellRender.submit(context, shown, camera, time);
        }
    }

    private static FieldShellRender.Shown shown(Key key, Ring ring, List<@Nullable Vec3> points)
    {
        var center = Vec3.atCenterOf(key.pos());
        return switch (key.kind())
        {
            case WARD -> new FieldShellRender.Shown(center, LeyStoneBalance.WARD_RADIUS, points, Vec3.ZERO, ring.alpha, ring.focus, FieldShellRender.LEY, true);
            case STONE -> new FieldShellRender.Shown(center, LeyStoneBalance.STONE_SUPPLY_RADIUS, points, Vec3.ZERO, ring.alpha, ring.focus, FieldShellRender.LEY, true);
            case GROWER -> new FieldShellRender.Shown(center, GROWER_SIDE / 2, 1, GROWER_SIDE * 4, points, Vec3.ZERO, ring.alpha, 1, FieldShellRender.LEY, false);
        };
    }
}
