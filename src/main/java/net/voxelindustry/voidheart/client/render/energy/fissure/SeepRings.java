package net.voxelindustry.voidheart.client.render.energy.fissure;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.energy.grid.FieldShellRender;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBlock;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureContent;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * How far a seep reaches, shown on demand as a pylon's field is, by {@link FieldShellRender}, in fissure violet: while holding Contravoid, a ward, a standing
 * stone or a Fissure Seed, or looking at the fissure. Each finds its ground every couple of seconds, or sooner while the seep spreads.
 */
final class SeepRings
{
    private static final float  FADE_IN      = 1 / 5F;
    private static final float  FADE_OUT     = 1 / 10F;
    private static final int    GROUND_TICKS = 40;
    private static final float  RESAMPLE_AT  = 0.5F;

    private static final class Ring
    {
        float   alpha;
        /** How far it stands out whole from the others it overlaps, as the one looked at does. */
        float   focus;
        boolean wanted;
        float   radius;
        float   sampledRadius;
        @Nullable List<@Nullable Vec3> points;
        long    groundAt;
    }

    private static final Map<BlockPos, Ring> RINGS = new HashMap<>();

    private SeepRings()
    {
    }

    static void clear()
    {
        RINGS.clear();
    }

    static void tick(Minecraft minecraft, long time)
    {
        var player = minecraft.player;
        boolean holding = shows(player.getMainHandItem()) || shows(player.getOffhandItem());
        var looked = minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;

        var wanted = new HashSet<BlockPos>();
        for (var tile : VoidFissureTile.CLIENT_LOADED)
        {
            if (tile.getLevel() != minecraft.level || tile.isRemoved() || !(holding || tile.getBlockPos().equals(looked)))
                continue;
            wanted.add(tile.getBlockPos());
            var ring = RINGS.computeIfAbsent(tile.getBlockPos(), pos -> new Ring());
            ring.radius = tile.seepRadius(time);
        }

        RINGS.forEach((pos, ring) ->
        {
            ring.wanted = wanted.contains(pos);
            ring.alpha = Mth.clamp(ring.alpha + (ring.wanted ? FADE_IN : -FADE_OUT), 0, 1);
            ring.focus = Mth.clamp(ring.focus + (pos.equals(looked) ? FADE_IN : -FADE_OUT), 0, 1);
            if (ring.alpha > 0 && ring.radius > 0.5F
                    && (ring.points == null || time - ring.groundAt >= GROUND_TICKS || Math.abs(ring.radius - ring.sampledRadius) > RESAMPLE_AT))
            {
                ring.points = FieldShellRender.buildRing(minecraft.level, Vec3.atCenterOf(pos), ring.radius, state -> state.getBlock() instanceof VoidFissureBlock);
                ring.sampledRadius = ring.radius;
                ring.groundAt = time;
            }
        });
        RINGS.values().removeIf(ring -> !ring.wanted && ring.alpha <= 0);
    }

    private static boolean shows(ItemStack stack)
    {
        if (stack.is(VoidFissureContent.FISSURE_SEED) || stack.is(LeyStoneContent.LEY_WARD.asItem()) || stack.is(LeyStoneContent.LEY_STONE.asItem()))
            return true;
        var storage = stack.get(VoidHeartDataComponents.ESSENCE_STORAGE);
        if (storage != null && storage.type() == EssenceRegistry.CONTRAVOID && storage.amount() > 0)
            return true;
        var matrix = stack.get(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE);
        if (matrix != null)
        {
            for (int i = 0; i < matrix.storageCount(); i++)
            {
                if (matrix.types()[i] == EssenceRegistry.CONTRAVOID && matrix.amounts()[i] > 0)
                    return true;
            }
        }
        return false;
    }

    static void submit(LevelRenderContext context, Vec3 camera, float time)
    {
        var shown = new ArrayList<FieldShellRender.Shown>();
        RINGS.forEach((pos, ring) ->
        {
            if (ring.points != null && ring.alpha > 0)
                shown.add(shown(pos, ring, ring.points));
        });
        FieldShellRender.submit(context, shown, camera, time);
    }

    /**
     * Its currents and motes are paced by the whole block it is spreading to, since one paced by its true radius would leap each time that changed.
     */
    private static FieldShellRender.Shown shown(BlockPos pos, Ring ring, List<@Nullable Vec3> points)
    {
        float whole = Mth.ceil(ring.sampledRadius);
        return new FieldShellRender.Shown(Vec3.atCenterOf(pos), whole, ring.sampledRadius / whole, Mth.TWO_PI * whole, points, Vec3.ZERO, ring.alpha, ring.focus,
                FieldShellRender.SEEP, true);
    }
}
