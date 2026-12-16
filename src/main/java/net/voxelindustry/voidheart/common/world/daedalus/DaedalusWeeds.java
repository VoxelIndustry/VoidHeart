package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * The wild growth of a district, sprouted once as it is written beside the fixtures its theme is known by: algae on the pool floor round a cistern's
 * intakes, dust moss round an archive's rolling stacks, verdigris on a gallery's collared columns, lichen round a warren's speaking horns and ferns on the
 * walls round a stairwell's swinging flights. The writhing has its own growth already. A patch clings to stone on one face, never takes a doorway or a
 * tread's headroom, and keeps out of the stacks' bays and the flights' wells, so nothing it does is ever in the way. Pure, so it is unit tested.
 */
public final class DaedalusWeeds
{
    /** The fixtures of a district its growth is gathered round, at the most. */
    static final int MOST_ANCHORS = 4;
    /** How many patches grow round one fixture, at the least and the most. */
    static final int LEAST_PATCHES = 3;
    static final int MOST_PATCHES = 6;
    /** Spots tried round one fixture before it settles for the patches it has. */
    private static final int ATTEMPTS = 80;
    private static final long SALT = 0x3EED_A1C0L;

    /**
     * @param face the side it clings to, numbered as vanilla's Direction numbers its 3D data values
     * @param wet  whether it grows under the water
     */
    public record Patch(int x, int y, int z, int face, boolean wet)
    {
    }

    /** Where growth is gathered round, how far out it reaches and on which faces it may cling. */
    private record Anchor(int x, int y, int z, int reach, int below, int above, boolean wet, boolean floorOnly)
    {
    }

    private DaedalusWeeds()
    {
    }

    /** The growth a theme's districts sprout, or null for the writhing, whose growth is its own. */
    public static @Nullable PlaceGrowth growthOf(DaedalusTheme theme)
    {
        return switch (theme)
        {
            case CISTERN -> PlaceGrowth.INTAKE_ALGAE;
            case ARCHIVE -> PlaceGrowth.DUST_MOSS;
            case GALLERY -> PlaceGrowth.VERDIGRIS;
            case WARREN -> PlaceGrowth.HORN_LICHEN;
            case STAIRWELL -> PlaceGrowth.WELL_FERN;
            case WRITHING -> null;
        };
    }

    public static List<Patch> of(DistrictPlan plan)
    {
        if (growthOf(plan.theme) == null)
            return List.of();
        var anchors = anchors(plan);
        if (anchors.isEmpty())
            return List.of();

        var kept = kept(plan);
        var canvases = new DaedalusAllicium.Canvases(plan);
        long state = DaedalusHash.mix(plan.worldSeed, plan.pos.x(), plan.pos.z(), SALT);
        // A hashed pick of the fixtures, taken in turn
        var picked = new ArrayList<Anchor>();
        var left = new ArrayList<>(anchors);
        while (!left.isEmpty() && picked.size() < MOST_ANCHORS)
        {
            state = DaedalusHash.mix(state);
            picked.add(left.remove(DaedalusHash.pick(state, left.size())));
        }

        var taken = new HashSet<Long>();
        var patches = new ArrayList<Patch>();
        for (var anchor : picked)
        {
            state = DaedalusHash.mix(state);
            int wanted = LEAST_PATCHES + DaedalusHash.pick(state, MOST_PATCHES - LEAST_PATCHES + 1);
            int grown = 0;
            for (int attempt = 0; attempt < ATTEMPTS && grown < wanted; attempt++)
            {
                state = DaedalusHash.mix(state);
                int x = anchor.x() - anchor.reach() + DaedalusHash.pick(state, anchor.reach() * 2 + 1);
                state = DaedalusHash.mix(state);
                int z = anchor.z() - anchor.reach() + DaedalusHash.pick(state, anchor.reach() * 2 + 1);
                state = DaedalusHash.mix(state);
                int y = anchor.y() - anchor.below() + DaedalusHash.pick(state, anchor.below() + anchor.above() + 1);
                if (taken.contains(key(x, y, z)) || inside(kept, x, y, z))
                    continue;
                state = DaedalusHash.mix(state);
                int face = face(canvases, anchor, x, y, z, state);
                if (face < 0)
                    continue;
                taken.add(key(x, y, z));
                patches.add(new Patch(x, y, z, face, anchor.wet()));
                grown++;
            }
        }
        return List.copyOf(patches);
    }

    /** The fixtures of the district's theme growth gathers round. */
    private static List<Anchor> anchors(DistrictPlan plan)
    {
        var out = new ArrayList<Anchor>();
        switch (plan.theme)
        {
            // On the pool floor round each grate, under the water
            case CISTERN -> plan.intakes().forEach(intake -> out.add(new Anchor(intake.x(), intake.y() + 1, intake.z(), 2, 0, 0, true, true)));
            case ARCHIVE -> plan.stacks().forEach(bay ->
            {
                int[] zone = DaedalusStacks.zone(bay);
                int reach = Math.max(zone[2] - zone[0], zone[3] - zone[1]) / 2 + 3;
                out.add(new Anchor((zone[0] + zone[2]) / 2, bay.y(), (zone[1] + zone[3]) / 2, reach, 0, 2, false, false));
            });
            // On the faces of both columns, round the collars
            case GALLERY -> plan.arcs().forEach(arc ->
            {
                out.add(new Anchor(arc.x(), arc.y(), arc.z(), 2, 1, 2, false, false));
                out.add(new Anchor(arc.partnerX(), arc.y(), arc.partnerZ(), 2, 1, 2, false, false));
            });
            case WARREN -> plan.horns().forEach(horn -> out.add(new Anchor(horn.x(), horn.y(), horn.z(), 2, 1, 1, false, false)));
            case STAIRWELL -> plan.flights().forEach(flight ->
            {
                int half = flight.size() / 2;
                out.add(new Anchor(flight.wellX() + half, flight.groundY() + 1, flight.wellZ() + half, half + 3, 0, 3, false, false));
            });
            case WRITHING ->
            {
            }
        }
        return out;
    }

    /** Every box growth keeps out of, as {minX, minY, minZ, maxX, maxY, maxZ}: the stacks' bays, the flights' wells, and the mouth of each horn. */
    private static List<int[]> kept(DistrictPlan plan)
    {
        var out = new ArrayList<int[]>();
        for (var bay : plan.stacks())
        {
            int[] zone = DaedalusStacks.zone(bay);
            out.add(new int[] { zone[0], bay.y() - 1, zone[1], zone[2], bay.y() + DaedalusStacks.HEIGHT, zone[3] });
        }
        for (var flight : plan.flights())
            out.add(new int[] { flight.wellX(), flight.groundY(), flight.wellZ(), flight.wellX() + flight.size() - 1, flight.highY() + 4,
                    flight.wellZ() + flight.size() - 1 });
        for (var horn : plan.horns())
        {
            int x = horn.x() + Compass.dx(horn.facing()), z = horn.z() + Compass.dz(horn.facing());
            out.add(new int[] { x, horn.y(), z, x, horn.y(), z });
        }
        for (var drawer : plan.drawers())
            out.add(new int[] { drawer.x() - 1, drawer.y(), drawer.z() - 1, drawer.x() + 1, drawer.y(), drawer.z() + 1 });
        return out;
    }

    private static boolean inside(List<int[]> boxes, int x, int y, int z)
    {
        for (var box : boxes)
        {
            if (x >= box[0] && x <= box[3] && y >= box[1] && y <= box[4] && z >= box[2] && z <= box[5])
                return true;
        }
        return false;
    }

    private static final int[] FACE_DX = { 0, 0, 0, 0, -1, 1 };
    private static final int[] FACE_DY = { -1, 1, 0, 0, 0, 0 };
    private static final int[] FACE_DZ = { 0, 0, -1, 1, 0, 0 };

    /**
     * The face a patch at the spot clings to, or -1 if none fits: the spot must be open air, or water under it, with whole stone on that face, no
     * doorway beside it and no stair under it within a tread's headroom.
     */
    static int face(DaedalusAllicium.Canvases canvases, Anchor anchor, int x, int y, int z, long bits)
    {
        var here = canvases.get(x, y, z);
        if (here != (anchor.wet() ? DaedalusMaterial.WATER : DaedalusMaterial.AIR))
            return -1;
        for (int side = 0; side < Compass.COUNT; side++)
        {
            if (DaedalusAllicium.PASSAGE.contains(canvases.get(x + Compass.dx(side), y, z + Compass.dz(side))))
                return -1;
        }
        for (int below = 1; below <= 3; below++)
        {
            if (DaedalusAllicium.PASSAGE.contains(canvases.get(x, y - below, z)))
                return -1;
        }
        if (anchor.floorOnly())
            return DaedalusAllicium.SUPPORT.contains(canvases.get(x, y - 1, z)) ? 0 : -1;
        int start = DaedalusHash.pick(bits, 6);
        for (int turn = 0; turn < 6; turn++)
        {
            int face = (start + turn) % 6;
            if (DaedalusAllicium.SUPPORT.contains(canvases.get(x + FACE_DX[face], y + FACE_DY[face], z + FACE_DZ[face])))
                return face;
        }
        return -1;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (y & 0xFFF);
    }

    /** The patches lying in the chunk whose lowest corner this is. */
    public static List<Patch> inChunk(List<Patch> patches, int minX, int minZ)
    {
        var found = new ArrayList<Patch>();
        for (var patch : patches)
        {
            if (patch.x() >= minX && patch.x() < minX + 16 && patch.z() >= minZ && patch.z() < minZ + 16)
                found.add(patch);
        }
        return found;
    }
}
