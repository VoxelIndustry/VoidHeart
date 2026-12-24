package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.HallInterior.Wound;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.Wreck.Kind;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite.Pylon;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.WALL;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * Lays out a {@link WreckSite} in a space left bare: in a court the {@link Titan} against a wall, two or three pylons round it, the tank before them and
 * the rest of the machines among them; in a hall one pylon with a tank or a Mess or two and a few Dragoons. Then the damage round them, all of it inside
 * the pylons' fields: craters that never go through a floor, bites out of the tiers' lips that leave the way along their walls, holes in the walls that
 * never go through. What stands takes its room, so flights keep clear of it; damage gives way to flights instead ({@link VolumePlan}). Pure.
 */
final class WreckGround
{
    /** How far in from the walls the machines keep, past the flights climbing them. */
    private static final int INSET = VolumePlan.FLIGHT_WIDTH + 3;
    private static final int TRIES = 80;
    /** How far apart the pylons stand, how far round the titan's middle, how far from one the machines lie and how far out it is damaged. */
    private static final int APART = 34, ROUND = 66, LIES = 38;
    private static final int REACHES = 42;
    private static final double THIRD_PYLON = 0.5, TANK = 0.4, WALKER = 1 / 3.0;
    /** How much of the tier along its wall a bite leaves, which its flights and whoever walks it keep to. */
    private static final int LEAVES = 7;
    private static final int TITAN_SLIDE = 8;
    /** The share of the piers standing in the fields that were snapped. */
    private static final double SNAPPED = 0.6;
    private static final long SALT = 0x77726543676E6421L;
    private static final long SNAP_SALT = 0x736E617050696572L;

    @FunctionalInterface
    interface Floor
    {
        boolean at(int x, int z);
    }

    private final HallInterior.Site site;
    private final Volume hall;
    private final HallInterior interior;
    private final PalatineRandom random;
    private final boolean stand;
    private final int floor;
    private final List<Pylon> pylons = new ArrayList<>();
    private final List<Wreck> wrecks = new ArrayList<>();
    private @Nullable Titan titan;

    private WreckGround(HallInterior.Site site, HallInterior.Kind kind)
    {
        this.site = site;
        hall = site.hall;
        interior = new HallInterior(kind, hall);
        random = new PalatineRandom(site.seed, SALT, hall.hash());
        stand = kind == HallInterior.Kind.STAND;
        floor = site.floorY;
    }

    static @Nullable HallInterior plan(HallInterior.Site site, HallInterior.Kind kind)
    {
        var ground = new WreckGround(site, kind);
        return ground.lay() ? ground.interior : null;
    }

    private boolean lay()
    {
        if (stand && !titan() || !pylons())
            return false;
        machines();
        CellPlan.Spot walker = null;
        if (random.chance(WALKER))
            walker = clearSpot("walker");
        long id = PalatineRandom.hash(site.seed, SALT, hall.hash(), 1);
        interior.wrecks = new WreckSite(id, stand, List.copyOf(pylons), List.copyOf(wrecks), titan, walker);
        var before = clearSpot(stand ? "stand" : "skirmish");
        if (before != null)
            interior.spots.add(before);
        damage();
        return true;
    }

    // What stands

    private boolean titan()
    {
        if (!Titan.fits(hall))
            return false;
        int first = random.nextInt(4);
        for (int slide = 0; slide <= Math.max(hall.x1() - hall.x0(), hall.z1() - hall.z0()) / 2; slide += TITAN_SLIDE)
        {
            for (int n = 0; n < 8; n++)
            {
                int wall = (first + n / 2) % 4;
                int axis = wall < 2 ? X : Z;
                int out = wall % 2 == 0 ? 1 : -1;
                int middle = (hall.across0(axis) + hall.across1(axis)) / 2 + (n % 2 == 0 ? slide : -slide);
                if (middle - Titan.HALF < hall.across0(axis) || middle + Titan.HALF > hall.across1(axis))
                    continue;
                var candidate = new Titan(axis, out > 0 ? hall.along0(axis) : hall.along1(axis), out, middle, floor);
                if (sits(candidate))
                {
                    titan = candidate;
                    interior.rooms.addAll(candidate.rooms());
                    var decks = site.tiers.values().stream().map(tier -> tier.y0() - floor).sorted().toList();
                    interior.ruins.addAll(candidate.boxes(decks, VolumePlan.RIM));
                    interior.spots.add(candidate.foot());
                    interior.spots.add(candidate.chamber());
                    return true;
                }
            }
        }
        return false;
    }

    private boolean sits(Titan candidate)
    {
        for (int[] room : candidate.rooms())
        {
            if (site.blocked(room[0], room[1], room[2], room[3], room[4], room[5]))
                return false;
        }
        int[] ground = candidate.ground();
        return whole(ground[0], ground[1], ground[2], ground[3]);
    }

    private boolean pylons()
    {
        int wanted = stand ? random.chance(THIRD_PYLON) ? 3 : 2 : 1;
        int least = stand ? 2 : 1;
        int middleX = hall.centreX(), middleZ = hall.centreZ();
        int reachX = (hall.x1() - hall.x0()) / 4, reachZ = (hall.z1() - hall.z0()) / 4;
        if (titan != null)
        {
            int[] heart = titan.centre();
            middleX = heart[0];
            middleZ = heart[2];
            reachX = reachZ = ROUND;
        }
        // The first of a stand's holds the chamber in the titan, so that whoever climbs there is safe from the halls
        for (int n = 0; n < 6 * TRIES && pylons.size() < wanted; n++)
        {
            int x = middleX + random.between(-reachX, reachX), z = middleZ + random.between(-reachZ, reachZ);
            boolean near = pylons.stream().anyMatch(pylon -> Math.hypot(pylon.x() - x, pylon.z() - z) < APART);
            int reach = Pylon.SPREAD + 1;
            int[] room = { x - reach, floor - 1, z - reach, x + reach, floor + Pylon.HIGH + 1, z + reach };
            if (near || !clear(room))
                continue;
            var pylon = new Pylon(x, floor, z);
            if (titan != null && pylons.isEmpty() && !shelters(pylon, titan))
                continue;
            pylons.add(pylon);
            interior.rooms.add(room);
            int side = random.chance(0.5) ? 1 : -1;
            interior.spots.add(new CellPlan.Spot(x + side * Pylon.SPREAD, floor, z, "pylon"));
        }
        return pylons.size() >= least;
    }

    private static boolean shelters(Pylon pylon, Titan titan)
    {
        var chamber = titan.chamber();
        int[] stash = titan.stash();
        return pylon.holds(chamber.x(), chamber.y(), chamber.z()) && pylon.holds(stash[0], stash[1], stash[2]);
    }

    private void machines()
    {
        if (stand)
        {
            fell(Kind.RAM);
            fell(Kind.BULWARK);
            fell(Kind.SAPPER);
            fell(Kind.BOMBARD);
        }
        else if (!random.chance(TANK) || !fell(Kind.RAM))
        {
            int first = random.nextInt(3), many = random.between(1, 2);
            for (int n = 0; n < many; n++)
                fell(Kind.values()[Kind.BULWARK.ordinal() + (first + n) % 3]);
        }
        int dragoons = stand ? random.between(5, 8) : random.between(2, 4);
        int pose = random.nextInt(5);
        for (int n = 0; n < dragoons; n++)
            fell(Kind.values()[(pose + n) % 5]);
    }

    /** Lays a machine by one of the pylons in turn, the tank facing out from it, if it finds room. */
    private boolean fell(Kind kind)
    {
        for (int n = 0; n < TRIES; n++)
        {
            var pylon = pylons.get(random.nextInt(pylons.size()));
            int dx = random.between(-LIES, LIES), dz = random.between(-LIES, LIES);
            int facing = random.nextInt(4);
            if (kind == Kind.RAM || kind == Kind.BULWARK)
                facing = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 3 : 1 : dz > 0 ? 0 : 2;
            if (dx * dx + dz * dz > LIES * LIES)
                continue;
            var wreck = new Wreck(kind, pylon.x() + dx, floor, pylon.z() + dz, facing);
            int[] room = wreck.room();
            if (!clear(room))
                continue;
            wrecks.add(wreck);
            interior.rooms.add(room);
            pit(wreck);
            if (kind == Kind.RAM)
                interior.spots.add(new CellPlan.Spot(wreck.worldX(RamHull.SILL - 1, 0), floor, wreck.worldZ(RamHull.SILL - 1, 0), "ram"));
            else
                interior.spots.add(new CellPlan.Spot(wreck.worldX(0, kind.aside + 1), floor, wreck.worldZ(0, kind.aside + 1), kind.mess() ? "mess" : "dragoon"));
            return true;
        }
        return false;
    }

    /** The hole a Sapper was cutting, or the one hands of stone pressed a Dragoon into. */
    private void pit(Wreck wreck)
    {
        if (wreck.kind() != Kind.SAPPER)
            return;
        int x = wreck.worldX(2, 0), z = wreck.worldZ(2, 0);
        interior.ruins.add(PlanBox.of(x - 2, floor - 1, z - 2, x + 2, floor - 1, z + 2, CRACKED, PlanBox.BREAK));
        interior.ruins.add(PlanBox.of(x - 1, floor - 2, z - 1, x + 1, floor - 1, z + 1, AIR, PlanBox.BREAK));
        interior.ruins.add(PlanBox.of(x - 1, floor - 3, z - 1, x + 1, floor - 3, z + 1, SCORCHED, PlanBox.BREAK));
    }

    /** Whether a machine may stand in a room: inside the flights along the walls, on whole floor, clear of every other space and of what stands already. */
    private boolean clear(int[] room)
    {
        return room[0] >= hall.x0() + INSET && room[3] <= hall.x1() - INSET && room[2] >= hall.z0() + INSET && room[5] <= hall.z1() - INSET
                && !site.blocked(room[0], room[1], room[2], room[3], room[4], room[5]) && !interior.takes(room[0], room[1], room[2], room[3], room[4], room[5])
                && whole(room[0], room[2], room[3], room[5]);
    }

    private boolean whole(int x0, int z0, int x1, int z1)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                if (!site.floorAt(hall, x, z))
                    return false;
            }
        }
        return true;
    }

    /** A clear stretch of floor in the fields, five wide, which keeps its room. */
    private CellPlan.@Nullable Spot clearSpot(String kind)
    {
        for (int n = 0; n < TRIES; n++)
        {
            var pylon = pylons.get(random.nextInt(pylons.size()));
            int x = pylon.x() + random.between(-20, 20), z = pylon.z() + random.between(-20, 20);
            int[] room = { x - 2, floor - 1, z - 2, x + 2, floor + 4, z + 2 };
            if (!clear(room))
                continue;
            interior.rooms.add(room);
            return new CellPlan.Spot(x, floor, z, kind);
        }
        return null;
    }

    // What is broken

    /**
     * Craters and holes are tried until enough find room, more than are wanted since flights drop some of them ({@link VolumePlan}); burns lie flat, under
     * whatever stands on them.
     */
    private void damage()
    {
        int burns = stand ? random.between(14, 20) : random.between(6, 9);
        for (int n = 0; n < burns; n++)
        {
            var pylon = pylons.get(random.nextInt(pylons.size()));
            burn(pylon.x() + random.between(-REACHES, REACHES), pylon.z() + random.between(-REACHES, REACHES), random.nextInt(180) * Math.PI / 180, random.between(10, 34),
                    random.between(1, 2));
        }
        int craters = stand ? random.between(22, 28) : random.between(9, 12);
        for (int n = 0, laid = 0; n < 12 * TRIES && laid < craters; n++)
        {
            var pylon = pylons.get(random.nextInt(pylons.size()));
            // The wide ones first, while there is room, then small ones between them
            int radius = laid < craters / 3 && n < 4 * TRIES ? random.between(5, stand ? 9 : 7) : random.between(2, 4);
            if (crater(pylon.x() + random.between(-REACHES, REACHES), pylon.z() + random.between(-REACHES, REACHES), radius))
                laid++;
        }
        for (var tier : site.tiers.values().stream().sorted(Comparator.comparingInt(Volume::y0)).toList())
        {
            int bites = stand ? 12 : 6;
            for (int n = 0, laid = 0; n < 2 * TRIES && laid < bites; n++)
            {
                if (bite(tier, random.nextInt(4), random.nextInt(1 << 16), random.between(2, 7), random.between(3, VolumePlan.RIM - LEAVES)))
                    laid++;
            }
        }
        int holes = stand ? 26 : 12;
        for (int n = 0, laid = 0; n < 4 * TRIES && laid < holes; n++)
        {
            if (hole(random.nextInt(4), random.nextInt(1 << 16), random.between(4, 44), random.between(2, 6)))
                laid++;
        }
    }

    /** What a beam burnt along the floor, a ragged line cracked down its middle and scorched to either side. */
    private void burn(int x, int z, double turn, int length, int half)
    {
        double dx = Math.cos(turn), dz = Math.sin(turn);
        int reach = length / 2 + half + 2;
        for (int bx = x - reach; bx <= x + reach; bx++)
        {
            for (int bz = z - reach; bz <= z + reach; bz++)
            {
                double along = (bx - x) * dx + (bz - z) * dz, aside = Math.abs((bz - z) * dx - (bx - x) * dz);
                double grain = PalatineRandom.unit(PalatineRandom.hash(site.seed, SALT, bx, bz, 7));
                double wide = half * (1.1 - Math.abs(along) / length) + grain * 1.4 - 0.7;
                if (Math.abs(along) > length / 2.0 + grain * 3 || aside > wide || !held(bx, floor - 1, bz) || !site.floorAt(hall, bx, bz))
                    continue;
                interior.ruins.add(PlanBox.of(bx, floor - 1, bz, bx, floor - 1, bz, aside < 0.6 ? CRACKED : SCORCHED, PlanBox.BREAK));
            }
        }
    }

    /** A crater two deep in its middle, its ring cracked and burnt, broken stone lying round it. */
    private boolean crater(int x, int z, int radius)
    {
        int[] room = { x - radius - 1, floor - DECK, z - radius - 1, x + radius + 1, floor + 2, z + radius + 1 };
        if (!held(x, floor, z) || room[0] < hall.x0() || room[3] > hall.x1() || room[2] < hall.z0() || room[5] > hall.z1()
                || site.blocked(room[0], room[1], room[2], room[3], room[4], room[5]) || interior.takes(room[0], room[1], room[2], room[3], room[4], room[5])
                || !whole(room[0], room[2], room[3], room[5]))
            return false;
        var boxes = new ArrayList<PlanBox>();
        for (int dx = -radius - 1; dx <= radius + 1; dx++)
        {
            for (int dz = -radius - 1; dz <= radius + 1; dz++)
            {
                double grain = PalatineRandom.unit(PalatineRandom.hash(site.seed, SALT, x + dx, z + dz));
                double out = (Math.hypot(dx, dz) + grain * 1.6 - 0.8) / radius;
                int bx = x + dx, bz = z + dz;
                if (out < 0.5 && radius > 3)
                {
                    boxes.add(PlanBox.of(bx, floor - 2, bz, bx, floor - 1, bz, AIR, PlanBox.BREAK));
                    boxes.add(PlanBox.of(bx, floor - 3, bz, bx, floor - 3, bz, SCORCHED, PlanBox.BREAK));
                }
                else if (out < 0.8)
                {
                    boxes.add(PlanBox.of(bx, floor - 1, bz, bx, floor - 1, bz, AIR, PlanBox.BREAK));
                    boxes.add(PlanBox.of(bx, floor - 2, bz, bx, floor - 2, bz, grain < 0.5 ? SCORCHED : CRACKED, PlanBox.BREAK));
                }
                else if (out < 1.1 + grain * 0.2)
                {
                    boxes.add(PlanBox.of(bx, floor - 1, bz, bx, floor - 1, bz, grain < 0.35 ? SCORCHED : CRACKED, PlanBox.BREAK));
                    if (grain > 0.8)
                        boxes.add(PlanBox.of(bx, floor, bz, bx, floor, bz, CRACKED, PlanBox.LITTER));
                }
            }
        }
        return wound(room, boxes);
    }

    /** A bite out of a tier's lip, wider at the lip, cracked round, never nearer its wall than {@link #LEAVES}. */
    private boolean bite(Volume tier, int wall, int roll, int half, int deep)
    {
        int axis = wall < 2 ? Z : X;
        int a0 = hall.along0(axis) + VolumePlan.RIM, a1 = hall.along1(axis) - VolumePlan.RIM;
        if (a1 - a0 < 4 * half)
            return false;
        int at = a0 + half + 1 + roll % (a1 - a0 - 2 * half - 1);
        int inward = wall % 2 == 0 ? 1 : -1;
        int lip = (inward > 0 ? hall.across0(axis) : hall.across1(axis)) + inward * (VolumePlan.RIM - 1);
        int top = tier.y0() - 1;
        // The tiers' own spot stands halfway along their low wall across z
        if (axis == X && wall % 2 == 0 && Math.abs(at - (hall.along0(axis) + hall.along1(axis)) / 2) < half + 5)
            return false;
        var room = VolumePlan.slab(axis, at - half - 1, top - DECK, lip, at + half + 1, top + 3, lip - inward * deep, AIR, PlanBox.SET);
        if (!held(room.minX(), top, room.minZ()) || !held(room.maxX(), top, room.maxZ()))
            return false;
        int[] box = { room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ() };
        if (site.blocked(box[0], box[1], box[2], box[3], box[4], box[5]) || interior.takes(box[0], box[1], box[2], box[3], box[4], box[5]))
            return false;
        var boxes = new ArrayList<PlanBox>();
        for (int d = -half - 1; d <= half + 1; d++)
        {
            for (int layer = 0; layer < DECK; layer++)
            {
                double grain = PalatineRandom.unit(PalatineRandom.hash(site.seed, SNAP_SALT, at + d, top - layer, lip));
                double round = 1 - (double) (d * d) / ((half + 1) * (half + 1));
                int cut = (int) Math.floor(deep * Math.sqrt(Math.max(0, round)) + grain * 1.8 - 0.9 - layer * 0.7);
                if (cut > 0)
                    boxes.add(VolumePlan.slab(axis, at + d, top - layer, lip, at + d, top - layer, lip - inward * (Math.min(cut, deep) - 1), AIR, PlanBox.BREAK));
                int edge = lip - inward * Math.min(Math.max(cut, 0), deep - 1);
                boxes.add(VolumePlan.slab(axis, at + d, top - layer, edge, at + d, top - layer, edge, grain < 0.3 ? SCORCHED : CRACKED, PlanBox.BREAK));
            }
        }
        return wound(box, boxes);
    }

    /** A hole beaten into a wall, never half through it, with the stone round it burnt. */
    private boolean hole(int wall, int roll, int up, int radius)
    {
        int axis = wall < 2 ? Z : X;
        int a0 = hall.along0(axis) + radius + 4, a1 = hall.along1(axis) - radius - 4;
        int at = a0 + roll % (a1 - a0);
        int into = wall % 2 == 0 ? -1 : 1;
        int face = into < 0 ? hall.across0(axis) - 1 : hall.across1(axis) + 1;
        int y = floor + up;
        var room = VolumePlan.slab(axis, at - radius - 2, y - radius - 2, face, at + radius + 2, y + radius + 2, face + into * (WALL - 1), AIR, PlanBox.SET);
        int[] box = { room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ() };
        int[] beside = axis == X ? new int[] { at, y, face } : new int[] { face, y, at };
        if (!held(beside[0], beside[1], beside[2]) || y + radius + 2 > hall.y1() || y - radius - 2 < floor
                || site.meetsBeyond(box[0], box[1], box[2], box[3], box[4], box[5]) || interior.takes(box[0], box[1], box[2], box[3], box[4], box[5]))
            return false;
        var boxes = new ArrayList<PlanBox>();
        for (int d = -radius - 2; d <= radius + 2; d++)
        {
            for (int h = -radius - 2; h <= radius + 2; h++)
            {
                double grain = PalatineRandom.unit(PalatineRandom.hash(site.seed, SNAP_SALT, at + d, y + h, face));
                double out = (Math.hypot(d, h) + grain * 1.8 - 0.9) / radius;
                if (out > 1.5)
                    continue;
                int deep = out < 0.55 ? 2 : out < 0.95 ? 1 : 0;
                if (deep > 0)
                    boxes.add(VolumePlan.slab(axis, at + d, y + h, face, at + d, y + h, face + into * (deep - 1), AIR, PlanBox.BREAK));
                boxes.add(VolumePlan.slab(axis, at + d, y + h, face + into * deep, at + d, y + h, face + into * deep, out > 1.1 || grain < 0.4 ? SCORCHED : CRACKED,
                        deep > 0 ? PlanBox.BREAK : PlanBox.DRESS_STONE));
            }
        }
        return wound(box, boxes);
    }

    /** Adds a wound unless any of it lies past the fields, where the halls would knit it. */
    private boolean wound(int[] room, List<PlanBox> boxes)
    {
        for (var box : boxes)
        {
            for (int x = box.minX(); x <= box.maxX(); x++)
            {
                for (int y = box.minY(); y <= box.maxY(); y++)
                {
                    for (int z = box.minZ(); z <= box.maxZ(); z++)
                    {
                        if (!held(x, y, z))
                            return false;
                    }
                }
            }
        }
        interior.wounds.add(new Wound(room, boxes));
        return true;
    }

    private boolean held(int x, int y, int z)
    {
        for (var pylon : pylons)
        {
            if (pylon.holds(x, y, z))
                return true;
        }
        return false;
    }

    /**
     * What snaps a pier standing on a site's floor, or null for one that held: a ragged gap in it, its broken ends cracked, and what fell of it round its
     * foot.
     */
    static @Nullable Wound snap(long seed, int x, int z, int foot, int top, int half, Floor floor)
    {
        var random = new PalatineRandom(seed, SNAP_SALT, x, z);
        if (top - foot < 24 || !random.chance(SNAPPED))
            return null;
        int out = half + 4;
        for (int cx = x - out; cx <= x + out; cx++)
        {
            for (int cz = z - out; cz <= z + out; cz++)
            {
                if (!floor.at(cx, cz))
                    return null;
            }
        }
        int low = foot + random.between(3, 9);
        int high = Math.min(low + random.between(7, 16), top - 8);
        var boxes = new ArrayList<PlanBox>();
        // As wide as whatever dresses the pier
        int reach = half + 2;
        for (int cx = x - reach; cx <= x + reach; cx++)
        {
            for (int cz = z - reach; cz <= z + reach; cz++)
            {
                int stump = low + (int) (PalatineRandom.hash(seed, SNAP_SALT, cx, cz, 0) & 3) + (cx - x) / 2;
                int hangs = high - (int) (PalatineRandom.hash(seed, SNAP_SALT, cx, cz, 1) & 3) + (cz - z) / 2;
                boxes.add(PlanBox.of(cx, stump, cz, cx, hangs, cz, AIR, PlanBox.BREAK));
                boxes.add(PlanBox.of(cx, stump - 1, cz, cx, stump - 1, cz, CRACKED, PlanBox.BREAK));
                boxes.add(PlanBox.of(cx, hangs + 1, cz, cx, hangs + 1, cz, CRACKED, PlanBox.BREAK));
            }
        }
        for (int cx = x - out; cx <= x + out; cx++)
        {
            for (int cz = z - out; cz <= z + out; cz++)
            {
                double grain = PalatineRandom.unit(PalatineRandom.hash(seed, SNAP_SALT, cx, cz, 2));
                double far = Math.max(Math.abs(cx - x), Math.abs(cz - z)) - half;
                int heap = (int) Math.floor(grain * (3.4 - far * 0.6));
                if (heap > 0)
                    boxes.add(PlanBox.of(cx, foot, cz, cx, foot + heap - 1, cz, grain > 0.8 ? STONE : CRACKED, PlanBox.LITTER));
            }
        }
        return new Wound(new int[] { x - out, foot - 1, z - out, x + out, high + 2, z + out }, boxes);
    }
}
