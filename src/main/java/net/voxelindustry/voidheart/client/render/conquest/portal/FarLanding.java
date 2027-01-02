package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

/**
 * The landing of a world as it is seen through a portal: level ground before it with the army's camp, hills rising beyond, a town on one of them, and the land
 * going on into its haze. The same for one world every time. Pure and unit tested.
 */
final class FarLanding
{
    /** Where the camp stands out: how far its stakes reach to the sides and ahead. */
    static final float CAMP_WIDE = 12, CAMP_DEEP = 13;
    /** Which of its stakes are left out for the way through. */
    private static final int STAKES = 27, GAP_FROM = 12, GAP_TO = 14;
    static final float[][]   BRAZIERS = { { -4.6F, -8 }, { 4.4F, -8 } };

    private static final int   LEVEL_TO = 16, HILLS_BY = 56, TOWN_ROUND = 15, TOWN_BLEND = 9, TRACK_WIDE = 2;
    private static final int   FARTHEST = 416, COARSE_FROM = 208, FINE = 4, COARSE = 8;
    private static final float CAMP_SHARE = 0.55F;

    final WorldSpec spec;
    final FarLand   land;
    final FarGrid   grid = new FarGrid();
    final int       townX, townZ, townFloor;

    private final FarNoise noise;
    private final int[]    mesh;

    /** @param half how far its portal opens to either side of its middle, and {@code tall} how high: only what can be seen through that is laid */
    FarLanding(WorldSpec spec, float half, float tall)
    {
        this(spec, half, tall, false);
    }

    /** All of it, whatever hides it while it lies flat. */
    static FarLanding whole(WorldSpec spec)
    {
        return new FarLanding(spec, 0, 0, true);
    }

    private FarLanding(WorldSpec spec, float half, float tall, boolean whole)
    {
        this.spec = spec;
        land = FarLand.of(spec.land());
        noise = new FarNoise(spec.seed());
        townX = Math.round((noise.grain(1, 1) < 0.5F ? -1 : 1) * (12 + noise.grain(2, 1) * 5));
        townZ = -Math.round(48 + noise.grain(3, 1) * 8);
        townFloor = Math.max(5, wild(townX, townZ));

        var laid = new FarMesh();
        ground();
        grow();
        var town = new FarTown(grid, noise, townX, townZ, townFloor);
        town.build(spec.people());
        camp(laid);
        grid.mesh(laid, whole);
        tufts(laid);
        beyond(laid);
        for (var smoke : town.smokes)
            smoke(laid, smoke[0], smoke[1], smoke[2], 0.9F, 7, FarMesh.SMOKE);
        mesh = laid.finished(whole ? null : new FarSight(half, tall, FARTHEST, this::drawn));
    }

    int[] mesh()
    {
        return mesh;
    }

    // Its ground ------------------------------------------------------------------------------------------------------

    private int wild(double x, double z)
    {
        double away = -z, rise = Math.clamp((away - LEVEL_TO) / (HILLS_BY - LEVEL_TO), 0, 1);
        double hills = noise.at(x * 0.045 + 3, z * 0.045) * 9 + noise.at(x * 0.11, z * 0.11 + 9) * 3;
        return (int) Math.floor((hills * rise + away * 0.05 * rise) * land.hills() - 0.5 * rise);
    }

    /** The lowest block over the ground there. */
    int height(double x, double z)
    {
        int height = wild(x, z);
        double fromTown = Math.hypot(x - townX, z - townZ);
        if (fromTown < TOWN_ROUND + TOWN_BLEND)
        {
            double wild = Math.clamp((fromTown - TOWN_ROUND) / TOWN_BLEND, 0, 1);
            height = (int) Math.floor(townFloor + (height - townFloor) * wild + 0.01);
        }
        // Nothing stands higher than the way up to the town between it and the portal
        double along = z / townZ, off = Math.abs(x - townX * along);
        if (along < 1 && off < 9)
            height = Math.min(height, (int) Math.floor(Math.max(0, townFloor * Math.clamp((along - 0.3) / 0.62, 0, 1)) + Math.max(0, off - 5) * 0.8));
        return height;
    }

    /** The middle of the track so far out: straight on through the camp's gap, then winding a little up to the town. */
    double track(double z)
    {
        double along = Math.clamp((z + CAMP_DEEP + 2) / (townZ + 10 + CAMP_DEEP + 2), 0, 1);
        return townX * along * along * (3 - 2 * along) + Math.sin(along * Math.PI * 2) * 2.2;
    }

    private double offTrack(double x, double z)
    {
        return z < townZ + 10 ? 99 : Math.abs(x - track(z));
    }

    private FarStuff surface(int x, int z, int height)
    {
        double away = Math.hypot(x, z);
        if (offTrack(x, z) < TRACK_WIDE - 0.6 + noise.grain(x, z) * 0.9 && away > 3)
            return land.track();
        float patches = noise.at(x * 0.09 + 31, z * 0.09 + 17);
        return switch (spec.land())
        {
            case VOLCANIC -> patches > 0.74F && away > 8 ? FarStuff.MAGMA : noise.at(x * 0.2, z * 0.2 + 60) > 0.6F ? FarStuff.BASALT : FarStuff.BLACKSTONE;
            case DROWNED -> height <= 1 && patches > 0.56F && away > 7 ? FarStuff.WATER : noise.at(x * 0.16, z * 0.16 + 60) > 0.5F ? FarStuff.GRASS : FarStuff.MUD;
            case HIGHLAND -> patches > 0.6F || height > 17 + patches * 8 ? FarStuff.STONE : FarStuff.HIGH_GRASS;
            case FROZEN -> patches > 0.72F && height <= 6 && away > 7 ? FarStuff.ICE : FarStuff.SNOW;
            case ARID -> Math.floorMod(height, 7) >= 5 && height > 5 ? FarStuff.ORANGE_TERRACOTTA : patches > 0.62F ? FarStuff.RED_SAND : FarStuff.SAND;
            case VERDANT -> patches > 0.8F ? FarStuff.MOSS : FarStuff.GRASS;
        };
    }

    private void ground()
    {
        for (int z = -FarGrid.FAR; z < 0; z++)
            for (int x = -FarGrid.SIDE; x < FarGrid.SIDE; x++)
            {
                int height = height(x + 0.5, z + 0.5);
                grid.fill(x, FarGrid.LOW, z, x, height - 2, z, land.under());
                grid.set(x, height - 1, z, surface(x, z, height));
            }
    }

    // What grows on it ------------------------------------------------------------------------------------------------

    /** Whether nothing may grow there: in the camp, on the track or in the town, nor where it would hide them. */
    private boolean kept(double x, double z, double room)
    {
        double along = Math.clamp(z / townZ, 0, 1.15);
        return Math.hypot(x / CAMP_WIDE, z / CAMP_DEEP) < 1.35 || offTrack(x, z) < 2 + room || Math.hypot(x - townX, z - townZ) < TOWN_ROUND
                || Math.abs(x - townX * along) < 4.5 + room && -z < -townZ + 6;
    }

    private void grow()
    {
        int apart = land.growth() == FarLand.Growth.COLUMN || land.growth() == FarLand.Growth.CACTUS ? 6 : 7;
        for (int cellZ = -FarGrid.FAR / apart; cellZ < 0; cellZ++)
            for (int cellX = -FarGrid.SIDE / apart; cellX < FarGrid.SIDE / apart; cellX++)
            {
                int x = cellX * apart + Math.round(noise.grain(cellX, cellZ + 500) * (apart - 2)), z = cellZ * apart + Math.round(noise.grain(cellX, cellZ + 900) * (apart - 2));
                boolean wooded = noise.at(cellX * 0.35 + 5, cellZ * 0.35 + 5) * 0.6F + noise.grain(cellX, cellZ + 700) * 0.4F < land.grown();
                if (wooded && z < -3 && !kept(x + 0.5, z + 0.5, 3))
                    plant(x, height(x + 0.5, z + 0.5), z, noise.grain(x, z + 300));
            }
    }

    private void plant(int x, int y, int z, float draw)
    {
        if (grid.at(x, y - 1, z) == FarStuff.WATER && land.growth() != FarLand.Growth.MANGROVE)
            return;
        switch (land.growth())
        {
            case OAK -> crown(x, y, z, 4 + Math.round(draw * 2), FarStuff.OAK, FarStuff.OAK_LEAVES);
            case MANGROVE -> crown(x, y, z, 5 + Math.round(draw * 3), FarStuff.MANGROVE, FarStuff.MANGROVE_LEAVES);
            case SPRUCE -> cone(x, y, z, 7 + Math.round(draw * 5), spec.land() == net.voxelindustry.voidheart.common.content.conquest.world.Land.FROZEN);
            case COLUMN ->
            {
                for (int column = 0; column < 4; column++)
                {
                    int across = column % 2, back = column / 2, tall = 1 + Math.round(noise.grain(x + across, z + back) * (2 + draw * 7));
                    grid.fill(x + across, y - 2, z + back, x + across, y + tall - 1, z + back, FarStuff.BASALT);
                }
            }
            case CACTUS -> grid.fill(x, y, z, x, y + Math.round(draw * 2), z, FarStuff.CACTUS);
        }
    }

    private void crown(int x, int y, int z, int trunk, FarStuff log, FarStuff leaves)
    {
        for (int level = trunk - 2; level <= trunk + 1; level++)
        {
            int half = level < trunk ? 2 : 1;
            for (int across = -half; across <= half; across++)
                for (int back = -half; back <= half; back++)
                    if (Math.abs(across) < half || Math.abs(back) < half || noise.grain(x + across, z + back + level * 77) < 0.35F && level < trunk)
                        grid.set(x + across, y + level, z + back, leaves);
        }
        grid.fill(x, y, z, x, y + trunk - 1, z, log);
    }

    private void cone(int x, int y, int z, int tall, boolean snowed)
    {
        for (int level = 2; level <= tall; level++)
        {
            int under = tall - level, half = under == 0 ? 0 : Math.min(3, (under + 1) / 3 + (under % 2 == 0 ? 1 : 0));
            for (int across = -half; across <= half; across++)
                for (int back = -half; back <= half; back++)
                    if (Math.abs(across) + Math.abs(back) <= half + (half > 1 ? 1 : 0))
                        grid.set(x + across, y + level, z + back, snowed ? FarStuff.WHITE_LEAVES : FarStuff.SPRUCE_LEAVES);
        }
        grid.fill(x, y, z, x, y + tall - 2, z, FarStuff.SPRUCE);
    }

    private void tufts(FarMesh laid)
    {
        for (int z = -2; z > -46; z--)
            for (int x = -34; x < 34; x++)
            {
                float draw = noise.grain(x + 71, z + 1300);
                int y = height(x + 0.5, z + 0.5);
                var on = grid.at(x, y - 1, z);
                if (draw >= land.tufted() || on == land.track() || on == FarStuff.WATER || on == FarStuff.STONE || !grid.empty(x, y, z))
                    continue;
                var stuff = land.tufts()[(int) (noise.grain(x, z + 1700) * land.tufts().length)];
                float light = grid.lit(x + 0.5F, y + 0.4F, z + 0.5F) ? 1 : 0.6F;
                for (int blade = 0; blade < 2; blade++)
                {
                    float left = x + 0.15F, right = x + 0.85F, back = z + (blade == 0 ? 0.15F : 0.85F), front = z + (blade == 0 ? 0.85F : 0.15F);
                    laid.quad(new float[] { left, y, back, right, y, front, right, y + 1, front, left, y + 1, back }, new float[] { light, light, light, light },
                            stuff, FarMesh.LEANING, false, new float[] { 0, 1, 1, 0 });
                }
            }
    }

    // The camp --------------------------------------------------------------------------------------------------------

    private void camp(FarMesh laid)
    {
        for (int stake = 0; stake < STAKES; stake++)
        {
            if (stake >= GAP_FROM && stake <= GAP_TO)
                continue;
            double angle = Math.PI * (stake + 0.5) / STAKES;
            float x = (float) (Math.cos(angle) * CAMP_WIDE) + (noise.grain(stake, 60) - 0.5F) * 0.5F, z = (float) (-Math.sin(angle) * CAMP_DEEP) + (noise.grain(stake, 61) - 0.5F) * 0.5F;
            if (z > -1)
                continue;
            float tall = 2.6F + noise.grain(stake, 62) * 1.1F, y = height(x, z), rise = 1.5F + noise.grain(stake, 63) * 2;
            box(laid, x, y - 0.2F, z, 0.22F, tall, FarStuff.STAKE, rise);
            box(laid, x, y - 0.2F + tall, z, 0.14F, 0.55F, FarStuff.TIP, rise);
        }
        for (var brazier : BRAZIERS)
        {
            float x = brazier[0], z = brazier[1], y = height(x, z);
            box(laid, x, y, z, 0.14F, 0.85F, FarStuff.STAKE, 1);
            box(laid, x, y + 0.85F, z, 0.42F, 0.32F, FarStuff.STAKE, 1);
            for (int flame = 0; flame < 7; flame++)
                laid.puff(x + (noise.grain(flame, 81) - 0.5F) * 0.5F, y + 1.15F, z + (noise.grain(flame, 82) - 0.5F) * 0.5F, CAMP_SHARE, flame / 7F + noise.grain(flame, 83) * 0.1F, FarMesh.FLAME);
            smoke(laid, x, y + 1.8F, z, 0.26F, 6, FarMesh.WISP);
        }
    }

    private static void smoke(FarMesh laid, float x, float y, float z, float size, int puffs, int moves)
    {
        for (int puff = 0; puff < puffs; puff++)
            laid.puff(x, y, z, size, (float) puff / puffs, moves);
    }

    /** An upright box of the camp's, with how far past it the ground must be steeped for it to have risen. */
    private static void box(FarMesh laid, float x, float y, float z, float half, float tall, FarStuff stuff, float rise)
    {
        float[] own = { rise, rise, rise, rise };
        float left = x - half, right = x + half, back = z - half, front = z + half, top = y + tall;
        laid.quad(new float[] { left, top, front, right, top, front, right, top, back, left, top, back }, even(1), stuff, FarMesh.LEVEL, false, own);
        laid.quad(new float[] { left, y, front, right, y, front, right, top, front, left, top, front }, even(0.86F), stuff, FarMesh.TOWARD, false, own);
        laid.quad(new float[] { right, y, front, right, y, back, right, top, back, right, top, front }, even(0.45F), stuff, FarMesh.ACROSS, false, own);
        laid.quad(new float[] { left, y, back, left, y, front, left, top, front, left, top, back }, even(0.7F), stuff, FarMesh.ACROSS, true, own);
    }

    private static float[] even(float light)
    {
        return new float[] { light, light, light, light };
    }

    // The land beyond -------------------------------------------------------------------------------------------------

    /** The hills past the blocks, in steps that grow with how far off they lie. */
    private void beyond(FarMesh laid)
    {
        band(laid, 0, COARSE_FROM, FINE);
        band(laid, COARSE_FROM, FARTHEST, COARSE);
    }

    /** The ground as it is laid, block by block near the portal and in the hills' steps past that. */
    int drawn(int x, int z)
    {
        if (x >= -FarGrid.SIDE && x < FarGrid.SIDE && z >= -FarGrid.FAR)
            return height(x + 0.5, z + 0.5);
        int step = Math.max(Math.abs(x + 0.5), -z - 0.5) < COARSE_FROM ? FINE : COARSE;
        return height(Math.floorDiv(x, step) * step + step / 2.0, Math.floorDiv(z, step) * step + step / 2.0);
    }

    private void band(FarMesh laid, int from, int to, int step)
    {
        for (int z = -step; z >= -to; z -= step)
            for (int x = -to; x < to; x += step)
            {
                boolean near = x >= -FarGrid.SIDE && x < FarGrid.SIDE && z >= -FarGrid.FAR;
                if (near || Math.max(Math.abs(x + step / 2F), -z - step / 2F) < from)
                    continue;
                int y = height(x + step / 2.0, z + step / 2.0);
                var stuff = surface(x, z, y);
                float light = 0.86F + noise.grain(x, z) * 0.1F;
                laid.quad(new float[] { x, y, z + step, x + step, y, z + step, x + step, y, z, x, y, z }, even(light), stuff, FarMesh.LEVEL, false, new float[4]);
                cliff(laid, x, y, z, step, stuff);
                boolean wooded = noise.grain(x, z + 41) < land.grown() * 0.5F * step / 4;
                if (wooded && land.growth() != FarLand.Growth.CACTUS && stuff != FarStuff.WATER)
                    grove(laid, x, y, z, step);
            }
    }

    private void cliff(FarMesh laid, int x, int y, int z, int step, FarStuff stuff)
    {
        int front = lowest(x, z + step, step, true) - 1;
        if (front < y)
            laid.quad(new float[] { x, front, z + step, x + step, front, z + step, x + step, y, z + step, x, y, z + step }, even(0.8F), stuff, FarMesh.TOWARD, false, new float[4]);
        if (x < FarGrid.OPENS)
            flank(laid, x, y, z, step, stuff, true);
        if (x + step > -FarGrid.OPENS)
            flank(laid, x, y, z, step, stuff, false);
    }

    private void flank(FarMesh laid, int x, int y, int z, int step, FarStuff stuff, boolean left)
    {
        int side = lowest(left ? x + step : x - 1, z, step, false) - 1, at = left ? x + step : x;
        if (side < y)
            laid.quad(left ? new float[] { at, side, z + step, at, side, z, at, y, z, at, y, z + step } : new float[] { at, side, z, at, side, z + step, at, y, z + step, at, y, z },
                    even(left ? 0.5F : 0.68F), stuff, FarMesh.ACROSS, !left, new float[4]);
    }

    /** The lowest ground along an edge, however fine the steps are beyond it. */
    private int lowest(int x, int z, int step, boolean across)
    {
        int lowest = Integer.MAX_VALUE;
        for (int along = 0; along <= step; along += 2)
            lowest = Math.min(lowest, Math.min(height(across ? x + along : x, across ? z : z + along), height(across ? x + along : x + (x < 0 ? step / 2.0 : -step / 2.0), across ? z + step / 2.0 : z + along)));
        return lowest;
    }

    /** Trees too far off to be told apart: a lump of their leaves. */
    private void grove(FarMesh laid, int x, int y, int z, int step)
    {
        var stuff = switch (land.growth())
        {
            case OAK -> FarStuff.OAK_LEAVES;
            case MANGROVE -> FarStuff.MANGROVE_LEAVES;
            case SPRUCE -> spec.land() == net.voxelindustry.voidheart.common.content.conquest.world.Land.FROZEN ? FarStuff.WHITE_LEAVES : FarStuff.SPRUCE_LEAVES;
            default -> FarStuff.BASALT;
        };
        float half = step * (0.35F + noise.grain(x, z + 43) * 0.2F), tall = step * 0.5F + 2 + noise.grain(x, z + 47) * 4;
        float left = x + step / 2F - half, right = left + half * 2, back = z + step / 2F - half, front = back + half * 2, low = y + (stuff == FarStuff.BASALT ? 0 : 1), top = low + tall;
        laid.quad(new float[] { left, top, front, right, top, front, right, top, back, left, top, back }, even(0.95F), stuff, FarMesh.LEVEL, false, new float[4]);
        laid.quad(new float[] { left, low, front, right, low, front, right, top, front, left, top, front }, even(0.75F), stuff, FarMesh.TOWARD, false, new float[4]);
        if (x < 0)
            laid.quad(new float[] { right, low, front, right, low, back, right, top, back, right, top, front }, even(0.5F), stuff, FarMesh.ACROSS, false, new float[4]);
        else
            laid.quad(new float[] { left, low, back, left, low, front, left, top, front, left, top, back }, even(0.66F), stuff, FarMesh.ACROSS, true, new float[4]);
    }
}
