package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;

import java.util.ArrayList;
import java.util.List;

/**
 * What the rites poured on a war's land raise out of it: the essence coming down in a thread, then flames, ice, rain, candles, a shroud or a rent, each only
 * where what was poured has come to. The land's own change of colour is in {@code war_land.fsh}.
 */
final class RiteFigures
{
    /** Further than this from the table, in blocks, only the land's colours tell. */
    private static final double SEEN_FROM     = 20;

    private static final float  POURED_FROM   = 46;
    private static final float  STRAND_STEP   = 1;
    private static final float  STRAND_WIDE   = 0.95F;
    private static final float  STRAND_APART  = 0.4F;
    private static final float  STRAND_TWIST  = 0.36F;
    private static final float  STRAND_TURNS  = 0.35F;
    private static final float  LANDS_WIDE    = 13;
    private static final float  LANDS_ALPHA   = 0.5F;

    private static final int    FLAME_FOOT    = 0xFFE08A;
    private static final int    FLAME_MIDDLE  = 0xFF9A34;
    private static final int    FLAME_TIP     = 0xE0501E;
    private static final int    FLAME_GLOW    = 0xFF7A28;
    private static final float  FLAMES_WOOD   = 0.55F;
    private static final float  FLAMES_HOUSE  = 0.34F;
    private static final float  FLAMES_OPEN   = 0.035F;
    private static final float  FLAMES_FRONT  = 0.4F;
    private static final int    SMOKE         = 0x2B2422;
    private static final float  SMOKE_ALPHA   = 0.32F;
    private static final int    SMOKE_PUFFS   = 7;
    private static final float  SMOKES        = 0.985F;
    private static final float  SMOKES_HOUSE  = 0.93F;

    private static final int    ICE_LOW       = 0x7FB8FF;
    private static final int    ICE_HIGH      = 0xF2FAFF;
    private static final int    ICE_GLOW      = 0x9CCBFF;
    private static final float  SPIKES_EDGE   = 0.55F;
    private static final float  SPIKES_WITHIN = 0.02F;
    private static final int    SNOW          = 0xF4FBFF;

    private static final int    RAIN_HEAD     = 0xE0344A;
    private static final int    RAIN_TAIL     = 0x9C1428;
    private static final float  RAINS         = 0.17F;
    private static final float  RAIN_FROM     = 17;
    private static final float  RAIN_FALLS    = 0.55F;
    private static final int    CLOUD         = 0x2A0A14;
    private static final float  CLOUD_ALPHA   = 0.42F;
    private static final float  CLOUD_THICK   = 0.5F;

    private static final int    WAX           = 0xF3E3B8;
    private static final int    CANDLE        = 0xFFE9A8;
    private static final int    CANDLE_GLOW   = 0xE8B04A;
    private static final int    MOTE          = 0xFFDC8A;
    private static final float  CANDLES       = 0.17F;

    private static final int    SHROUD_LOW    = 0x0A0614;
    private static final int    SHROUD_HIGH   = 0x2A1650;
    private static final int    SHROUD_STAR   = 0xD9C8FF;
    private static final float  SHROUD_STARS  = 0.978F;
    private static final int    EYES          = 0xE9C8FF;
    private static final float  EYES_APART    = 0.55F;

    private static final int    LIP           = 0xF6F0FF;
    private static final int    LIP_DEEP      = 0xB48CE6;
    private static final int    RENT_WALL     = 0x140C24;
    private static final int    RENT_GLOW     = 0xCDB6FF;
    private static final int    WALL_FADES    = 4;
    private static final float  CHUNKS        = 0.42F;
    private static final float  LIT_SHARDS    = 0.18F;
    private static final float  CHUNKS_WITHIN = 3;

    private static final int    MOTES         = 60;

    private final WarScene   scene;
    private final WarLand    land;
    private final WarBrush   brush;
    private final float      time;
    private final List<Seen> seen = new ArrayList<>();

    private record Seen(int territory, RiteLook look, RitePlot plot)
    {
    }

    RiteFigures(WarScene scene, WarBrush brush, float time, float partial)
    {
        this.scene = scene;
        this.land = scene.ground.land();
        this.brush = brush;
        this.time = time;
        if (brush.away() >= SEEN_FROM)
            return;
        for (int territory = 0; territory < land.plan.size(); territory++)
        {
            var look = scene.look(territory, partial);
            if (look != null && (look.pouring() || look.spread() > 0))
                seen.add(new Seen(territory, look, scene.plot(territory)));
        }
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (seen.isEmpty())
            return;
        collector.submitCustomGeometry(poseStack, WarPipelines.FIGURES, (pose, buffer) -> seen.forEach(rite -> solid(pose, buffer,
                rite)));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) -> seen.forEach(rite ->
        {
            if (rite.look.aid() == Aid.FIERY)
                smoke(pose, buffer, rite);
            else if (rite.look.aid() == Aid.SUFFERING)
                cloud(pose, buffer, rite);
        }));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) -> seen.forEach(rite -> glow(pose,
                buffer, rite)));
    }

    private void solid(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        if (rite.look.pouring())
            thread(pose, buffer, rite);
        if (rite.look.spread() <= 0)
            return;
        switch (rite.look.aid())
        {
            case FIERY -> flames(pose, buffer, rite);
            case STILLNESS ->
            {
                ice(pose, buffer, rite);
                motes(pose, buffer, rite, SNOW, -0.035F, 11);
            }
            case SUFFERING -> rain(pose, buffer, rite);
            case OFFERING ->
            {
                candles(pose, buffer, rite);
                motes(pose, buffer, rite, MOTE, 0.05F, 13);
            }
            case VOID -> shroud(pose, buffer, rite);
            case CONTRAVOID -> rent(pose, buffer, rite);
        }
    }

    /** Two strands wound round one another, the second a deeper shade of the same essence. */
    private void thread(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        int colour = colour(rite.look.aid());
        int deeper = WarLand.shade(colour, 0.6);
        float foot = rite.plot.foot + POURED_FROM * rite.look.foot();
        float head = rite.plot.foot + POURED_FROM * rite.look.head();
        for (float up = foot; up < head; up += STRAND_STEP)
        {
            float tall = Math.min(STRAND_STEP, head - up);
            double angle = up * STRAND_TWIST + time * STRAND_TURNS;
            float sin = (float) Math.sin(angle);
            float cos = (float) Math.cos(angle);
            brush.box(pose, buffer, new WarShapes.Box(STRAND_APART, 0, 0, STRAND_WIDE, tall, STRAND_WIDE, colour, true), rite.plot.x, up, rite.plot.z, sin, cos,
                    1);
            brush.box(pose, buffer, new WarShapes.Box(-STRAND_APART, 0, 0, STRAND_WIDE, tall, STRAND_WIDE, deeper, true), rite.plot.x, up, rite.plot.z, sin, cos,
                    1);
        }
    }

    static int colour(Aid aid)
    {
        return aid.essence().colour();
    }

    private static float burns(RitePlot.Cell cell)
    {
        return cell.leafy() ? FLAMES_WOOD : cell.built() ? FLAMES_HOUSE : FLAMES_OPEN;
    }

    private void flames(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        var look = rite.look;
        for (var cell : rite.plot.cells)
        {
            boolean reached = cell.order() < look.grown();
            boolean front = look.grown() < 1 && cell.order() > look.grown() - 0.12F;
            if (!reached || cell.wet() || cell.own() >= Math.max(burns(cell), front ? FLAMES_FRONT : 0) * look.live())
                continue;
            float most = cell.leafy() || cell.built() ? 4.2F : 2.2F;
            float flicker = (float) WarLand.chance(cell.x(), (int) (time / 3 + cell.own() * 40), cell.z());
            float tall = 0.8F + most * (0.35F * (float) WarLand.chance(cell.x(), 32, cell.z()) + 0.5F * flicker);
            float x = cell.x() + 0.5F;
            float z = cell.z() + 0.5F;
            brush.box(pose, buffer, x, cell.crown(), z, 1, tall * 0.4F, FLAME_FOOT, true);
            brush.box(pose, buffer, x, cell.crown() + tall * 0.4F, z, 0.75F, tall * 0.35F, FLAME_MIDDLE, true);
            brush.box(pose, buffer, x + (flicker - 0.5F) * 0.4F, cell.crown() + tall * 0.75F, z, 0.45F, tall * 0.25F, FLAME_TIP, true);
        }
    }

    private void smoke(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        for (var cell : rite.plot.cells)
        {
            float draw = (float) WarLand.chance(cell.x(), 34, cell.z());
            if (cell.order() > rite.look.grown() || cell.wet() || draw < (cell.built() ? SMOKES_HOUSE : SMOKES))
                continue;
            for (int puff = 0; puff < SMOKE_PUFFS; puff++)
            {
                float risen = (puff + time * 0.045F + cell.own() * 5) % SMOKE_PUFFS;
                float side = 1.3F + risen * 0.3F;
                float alpha = SMOKE_ALPHA * (1 - risen / SMOKE_PUFFS) * Math.min(1, risen * 2) * rite.look.live();
                veiled(pose, buffer, cell.x() + 0.5F + risen * 0.55F, cell.crown() + 2.5F + risen * 1.7F, cell.z() + 0.5F - risen * 0.35F, side, SMOKE, alpha);
            }
        }
    }

    /** A cube seen through, its top and the two sides the light leaves it. */
    private void veiled(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float side, int rgb, float alpha)
    {
        float half = side / 2;
        var a = brush.at(x - half, y, z - half);
        var b = brush.at(x + half, y, z - half);
        var c = brush.at(x + half, y, z + half);
        var d = brush.at(x - half, y, z + half);
        var e = brush.at(x - half, y + side, z - half);
        var f = brush.at(x + half, y + side, z - half);
        var g = brush.at(x + half, y + side, z + half);
        var h = brush.at(x - half, y + side, z + half);
        int colour = GlowDraw.color(rgb, alpha);
        WarBrush.blended(pose, buffer, h, g, f, e, colour);
        WarBrush.blended(pose, buffer, d, c, g, h, colour);
        WarBrush.blended(pose, buffer, b, a, e, f, colour);
        WarBrush.blended(pose, buffer, a, d, h, e, colour);
        WarBrush.blended(pose, buffer, c, b, f, g, colour);
    }

    private static boolean spiked(RitePlot.Cell cell)
    {
        return !cell.built() && cell.own() < (cell.deep() == 1 ? SPIKES_EDGE : SPIKES_WITHIN);
    }

    private static float spike(RitePlot.Cell cell)
    {
        float draw = (float) WarLand.chance(cell.x(), 63, cell.z());
        return cell.deep() == 1 ? 1 + draw * draw * 3.4F : 2 + draw * 2.5F;
    }

    private void ice(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        for (var cell : rite.plot.cells)
        {
            float grown = rite.look.over(cell.order());
            if (grown <= 0 || !spiked(cell))
                continue;
            float tall = spike(cell) * grown;
            float x = cell.x() + 0.5F;
            float z = cell.z() + 0.5F;
            for (int step = 0; step < tall; step++)
            {
                float high = Math.min(1, tall - step);
                int rgb = WarLand.mix(ICE_LOW, ICE_HIGH, (step + high) / tall);
                brush.box(pose, buffer, x, cell.crown() + step, z, step + 1 >= tall ? 0.6F : 0.95F, high, rgb, false);
            }
        }
    }

    /** Specks adrift over the land, rising or sinking. */
    private void motes(PoseStack.Pose pose, VertexConsumer buffer, Seen rite, int rgb, float rise, float high)
    {
        var cells = rite.plot.cells;
        for (int mote = 0; mote < MOTES * rite.look.spread(); mote++)
        {
            var cell = cells.get((int) (WarLand.chance(mote, 71, rite.territory) * cells.size()));
            float phase = (float) WarLand.chance(mote, 72, rite.territory);
            float up = floorMod(phase * high + time * rise, high);
            float sway = (float) Math.sin(time * 0.05F + mote) * 0.8F;
            brush.cube(pose, buffer, cell.x() + phase + sway, cell.crown() + 1 + up, cell.z() + 0.5F + sway * 0.5F, 0.3F * Math.min(1, (high - up) / 2), rgb);
        }
    }

    private static float floorMod(float value, float by)
    {
        return value - by * (float) Math.floor(value / by);
    }

    private void rain(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        for (var cell : rite.plot.cells)
        {
            if (cell.own() >= RAINS || cell.order() > rite.look.spread())
                continue;
            float far = RAIN_FROM * (1 + (float) WarLand.chance(cell.x(), 90, cell.z()));
            float up = floorMod(cell.own() * 97 - time * RAIN_FALLS, far);
            if (up > RAIN_FROM)
                continue;
            float x = cell.x() + 0.5F;
            float z = cell.z() + 0.5F;
            brush.box(pose, buffer, x, cell.crown() + up, z, 0.32F, 0.6F, RAIN_HEAD, true);
            brush.box(pose, buffer, x, cell.crown() + up + 0.6F, z, 0.24F, 1.5F, RAIN_TAIL, true);
        }
    }

    /** What the rain falls from, thin enough to see whoever fights under it. */
    private void cloud(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        float over = rite.plot.foot + RAIN_FROM;
        for (var cell : rite.plot.cells)
        {
            float thick = ShoresNoise.smooth(cell.x() / 4.5F + time * 0.004F, cell.z() / 4.5F, 81);
            float grown = rite.look.over(cell.order());
            if (thick < CLOUD_THICK || grown <= 0)
                continue;
            float y = over + Math.round(thick * 5);
            WarBrush.blended(pose, buffer, brush.at(cell.x(), y, cell.z()), brush.at(cell.x(), y, cell.z() + 1), brush.at(cell.x() + 1, y, cell.z() + 1),
                    brush.at(cell.x() + 1, y, cell.z()), GlowDraw.color(CLOUD, CLOUD_ALPHA * grown));
        }
    }

    private static boolean candle(RitePlot.Cell cell)
    {
        return cell.open() && cell.own() < CANDLES;
    }

    private static float wax(RitePlot.Cell cell)
    {
        return 0.6F + (float) WarLand.chance(cell.x(), 22, cell.z()) * 1.5F;
    }

    private void candles(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        for (var cell : rite.plot.cells)
        {
            float grown = rite.look.over(cell.order());
            if (grown <= 0 || !candle(cell))
                continue;
            float tall = wax(cell) * grown;
            float x = cell.x() + 0.5F;
            float z = cell.z() + 0.5F;
            brush.box(pose, buffer, x, cell.ground(), z, 0.42F, tall, WAX, false);
            if (grown >= 1)
                brush.box(pose, buffer, x, cell.ground() + tall, z, 0.34F, 0.5F + 0.25F * (float) Math.sin(time * 0.4F + cell.own() * 200), CANDLE, true);
        }
    }

    /** How high a shroud lies over a cell, in whole cells: over whatever stands there, and swelling slowly. */
    private float veil(RiteLook look, RitePlot.Cell cell)
    {
        float grown = look.over(cell.order());
        if (grown <= 0)
            return 0;
        float swell = ShoresNoise.smooth(cell.x() / 3.2F + time * 0.004F, cell.z() / 3.2F, 85) * 0.7F
                + ShoresNoise.smooth(cell.x() / 1.4F, cell.z() / 1.4F, 86) * 0.3F;
        float deep = cell.deep() > 0 ? 3.2F + cell.deep() * 1.3F : 1.8F + cell.deep() * 0.7F;
        float high = Math.max(Math.min(9, deep) * (0.55F + 0.6F * swell), cell.deep() > 0 ? cell.crown() - cell.ground() + 1 : 0);
        return Math.round(high * grown);
    }

    private void shroud(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        var tops = new float[land.span * land.span];
        for (var cells : List.of(rite.plot.cells, rite.plot.beside))
            for (var cell : cells)
            {
                float high = veil(rite.look, cell);
                tops[land.cell(cell.x(), cell.z())] = high > 0 ? cell.ground() + high : 0;
            }
        for (var cells : List.of(rite.plot.cells, rite.plot.beside))
            for (var cell : cells)
            {
                float top = tops[land.cell(cell.x(), cell.z())];
                if (top <= 0)
                    continue;
                brush.roof(pose, buffer, cell.x(), cell.z(), top, dark(cell, (int) top, 1));
                for (int side = 0; side < 4; side++)
                {
                    int stepX = side == 0 ? 1 : side == 1 ? -1 : 0;
                    int stepZ = side == 2 ? 1 : side == 3 ? -1 : 0;
                    int next = land.top(cell.x() + stepX, cell.z() + stepZ) < 0 ? -1 : land.cell(cell.x() + stepX, cell.z() + stepZ);
                    float low = Math.max(cell.ground(), next < 0 ? 0 : tops[next]);
                    for (float y = low; y < top; y++)
                        brush.wall(pose, buffer, cell.x(), cell.z(), stepX, stepZ, y, Math.min(top, y + 1), dark(cell, (int) y, WarBrush.side(stepX, stepZ)));
                }
            }
        eyes(pose, buffer, tops);
    }

    private static int dark(RitePlot.Cell cell, int y, float light)
    {
        if (WarLand.chance(cell.x(), y + 7, cell.z()) > SHROUD_STARS)
            return SHROUD_STAR;
        double up = Math.clamp((y - cell.ground()) / 9.0, 0, 1) * (0.55 + 0.45 * WarLand.chance(cell.x(), 8, cell.z()));
        return WarLand.shade(WarLand.mix(SHROUD_LOW, SHROUD_HIGH, up), light);
    }

    /** All that shows of the army under it, a pair for each body, now and then shut. */
    private void eyes(PoseStack.Pose pose, VertexConsumer buffer, float[] tops)
    {
        for (var squad : scene.troops.squads())
            for (var body : squad)
            {
                int x = (int) body.x;
                int z = (int) body.z;
                float top = body.army && land.top(x, z) >= 0 ? tops[land.cell(x, z)] : 0;
                if (top <= 0 || floorMod(time + body.own * 700, 130) < 5)
                    continue;
                float asideX = (float) Math.cos(body.turn) * EYES_APART;
                float asideZ = (float) -Math.sin(body.turn) * EYES_APART;
                float side = 0.28F + 0.08F * body.size;
                brush.cube(pose, buffer, x + 0.5F + asideX, top, z + 0.5F + asideZ, side, EYES);
                brush.cube(pose, buffer, x + 0.5F - asideX, top, z + 0.5F - asideZ, side, EYES);
            }
    }

    private void rent(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        float open = rite.look.spread();
        for (var cell : rite.plot.cells)
        {
            float depth = land.rent(cell.x(), cell.z());
            boolean gapes = Rent.gapes(depth, open);
            if (gapes)
                walls(pose, buffer, cell, open);
            if (depth > -CHUNKS_WITHIN && cell.own() < CHUNKS * (gapes ? 1 : 0.45F))
                chunk(pose, buffer, cell, open);
        }
    }

    /** The torn sides of the ground round a cell that is gone, bright where they were just torn and dark under it. */
    private void walls(PoseStack.Pose pose, VertexConsumer buffer, RitePlot.Cell cell, float open)
    {
        int territory = land.plan.owner(cell.x(), cell.z());
        for (int side = 0; side < 4; side++)
        {
            int stepX = side == 0 ? 1 : side == 1 ? -1 : 0;
            int stepZ = side == 2 ? 1 : side == 3 ? -1 : 0;
            int x = cell.x() + stepX;
            int z = cell.z() + stepZ;
            int top = land.top(x, z);
            if (top < 0 || land.plan.owner(x, z) == territory && Rent.gapes(land.rent(x, z), open))
                continue;
            for (int y = top - 1; y >= 0; y--)
            {
                int under = top - 1 - y;
                int rgb = under == 0 ? LIP : WarLand.mix(LIP_DEEP, RENT_WALL, Math.min(1, under / (double) WALL_FADES));
                brush.wall(pose, buffer, x, z, -stepX, -stepZ, y, y + 1, WarLand.shade(rgb, 0.85 + 0.25 * WarLand.chance(x, y, z)));
            }
        }
    }

    /** A piece of the ground hanging over the rent it came out of, with its own turf still on it. */
    private void chunk(PoseStack.Pose pose, VertexConsumer buffer, RitePlot.Cell cell, float open)
    {
        float draw = (float) WarLand.chance(cell.x(), 65, cell.z());
        float high = 1 + 13 * (float) WarLand.chance(cell.x(), 66, cell.z()) * draw;
        float up = cell.ground() + (high + 0.5F * (float) Math.sin(time * 0.06F + draw * 40)) * open - 1;
        float turn = draw * 6 + time * 0.012F * (draw - 0.5F);
        float sin = (float) Math.sin(turn);
        float cos = (float) Math.cos(turn);
        float x = cell.x() + 0.5F;
        float z = cell.z() + 0.5F;
        if (WarLand.chance(cell.x(), 67, cell.z()) < LIT_SHARDS)
        {
            brush.box(pose, buffer, new WarShapes.Box(0, 0, 0, 0.45F, 0.45F, 0.45F, LIP, true), x, up, z, sin, cos, open);
            return;
        }
        float side = 0.5F + 1.1F * (1 - draw) * (float) WarLand.chance(cell.x(), 68, cell.z());
        int turf = land.voxels.rgb(cell.x(), cell.ground() - 1, cell.z());
        brush.box(pose, buffer, new WarShapes.Box(0, side * 0.6F, 0, side, side * 0.3F, side, turf, false), x, up, z, sin, cos, open);
        brush.box(pose, buffer, new WarShapes.Box(0, 0, 0, side * 0.85F, side * 0.6F, side * 0.85F, WarLand.mix(turf, 0x4A4048, 0.75), false), x, up, z, sin, cos,
                open);
    }

    private void glow(PoseStack.Pose pose, VertexConsumer buffer, Seen rite)
    {
        var look = rite.look;
        if (look.pouring())
        {
            float lands = look.foot() <= 0 ? 1 : 0.4F;
            brush.halo(pose, buffer, rite.plot.x, rite.plot.foot + POURED_FROM * look.foot() + 1, rite.plot.z, LANDS_WIDE, colour(look.aid()), LANDS_ALPHA * lands);
        }
        for (var at : rite.plot.cells)
        {
            float x = at.x() + 0.5F;
            float z = at.z() + 0.5F;
            float grown = look.over(at.order());
            switch (look.aid())
            {
                case FIERY ->
                {
                    if (at.order() < look.grown() && at.own() < burns(at) * 0.16F)
                        brush.halo(pose, buffer, x, at.crown() + 1.5F, z, 7, FLAME_GLOW, 0.17F * look.live()
                                * (0.85F + 0.15F * (float) Math.sin(time * 0.7F + at.own() * 300)));
                }
                case STILLNESS ->
                {
                    if (at.deep() == 1 && at.own() < SPIKES_EDGE * 0.12F)
                        brush.halo(pose, buffer, x, at.crown() + spike(at), z, 5, ICE_GLOW, 0.09F * grown);
                }
                case OFFERING ->
                {
                    if (candle(at) && at.own() < CANDLES * 0.35F)
                        brush.halo(pose, buffer, x, at.ground() + wax(at) + 0.3F, z, 3.4F, CANDLE_GLOW, 0.34F * grown);
                }
                case CONTRAVOID ->
                {
                    float depth = land.rent(at.x(), at.z());
                    if (depth <= 0 && depth > -1 && at.own() < 0.25F)
                        brush.halo(pose, buffer, x, at.ground(), z, 6, RENT_GLOW, 0.07F * look.spread());
                }
                case SUFFERING, VOID ->
                {
                }
            }
        }
    }
}
