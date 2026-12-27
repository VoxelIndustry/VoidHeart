package net.voxelindustry.voidheart.common.world.atelier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;

/**
 * How the atelier wakes once its door is open, the same in every atelier: the Core's power runs in from the door, and lamps catch in the order
 * a walker would reach them, each stuttering before it holds, a few only on a second try. The star chart glows as the wave reaches it, the
 * orrery and the flywheel start turning, and the factory's manifolds hiss. The vault, the study and its garden stay dark until the Mess falls.
 */
public final class AtelierWaking
{
    /** How long the wave takes from the door to the farthest lamp. */
    public static final int WAVE_TICKS = 100;
    private static final int JITTER = 4;
    /** One lamp in this many catches only on a second try. */
    private static final int LATE_ONE_IN = 15;
    private static final int LATE_RETRY = 12;
    /** One lamp in this many stutters twice before it holds. */
    private static final int DOUBLE_STUTTER_ONE_IN = 3;
    private static final long SEED = 0x57414B45L;

    public enum Kind
    {
        LAMP,
        STAR,
        ORRERY,
        FLYWHEEL,
        HISS
    }

    /** Something that happens at a place of the plan as the wave passes: a lamp lit or put out, a star tile lit, a machine woken, a hiss. */
    public record Event(Kind kind, int x, int y, int z, boolean on)
    {
    }

    private static AtelierWaking instance;

    private final List<List<Event>> byTick = new ArrayList<>();
    /** Every place the wave leaves lit or woken, to make sure of once it has passed. */
    private final List<Event> settled = new ArrayList<>();
    /** The lamps of the vault, the study and its garden, lit only when the Mess falls. */
    private final List<Event> afterTheFight = new ArrayList<>();

    private AtelierWaking(AtelierPlan plan)
    {
        int[] distance = walk(plan);
        int farthest = 1;
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                    if (isLamp(plan, x, y, z) && !outside(z) && !afterTheFight(x, y, z))
                        farthest = Math.max(farthest, distance[index(x, y, z)]);

        var random = new Random(SEED);
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    if (isLamp(plan, x, y, z))
                        lamp(plan, distance, farthest, random, x, y, z);
                    else if (plan.material(x, y, z) == AtelierMaterial.STAR_FLOOR)
                        at(tick(distance[index(x, y + 1, z)], farthest) + random.nextInt(JITTER), new Event(Kind.STAR, x, y, z, true));
                    else
                        machine(plan, distance, farthest, x, y, z);
                }
            }
        }
        // Lit wherever one still hangs: an event finding no lamp at its place does nothing
        for (int[] lamp : plan.takenLamps())
            afterTheFight.add(new Event(Kind.LAMP, lamp[0], lamp[1], lamp[2], true));
        at(tick(distance[index(CENTRE_X, CROWN_Y, CENTRE_Z)], farthest), new Event(Kind.ORRERY, CENTRE_X, ORRERY_Y, CENTRE_Z, true));
        while (!byTick.isEmpty() && byTick.getLast().isEmpty())
            byTick.removeLast();
    }

    public static synchronized AtelierWaking get()
    {
        if (instance == null)
            instance = new AtelierWaking(AtelierPlan.get());
        return instance;
    }

    /** @return what happens a number of ticks after the wave starts */
    public List<Event> at(int tick)
    {
        return tick >= 0 && tick < byTick.size() ? Collections.unmodifiableList(byTick.get(tick)) : List.of();
    }

    /** @return how many ticks after it starts the wave has passed everywhere */
    public int duration()
    {
        return byTick.size();
    }

    public List<Event> settled()
    {
        return Collections.unmodifiableList(settled);
    }

    public List<Event> afterTheFight()
    {
        return Collections.unmodifiableList(afterTheFight);
    }

    /** @return whether a lamp stands outside the door, lit before anything wakes so the lock can be seen */
    public static boolean outside(int z)
    {
        return z > DOOR_Z;
    }

    /**
     * @return whether a place lies over the vault or in the garden beside the study, so stays dark until the fight is won. The garden counts
     * only from its floor up, as the Assembly Bay lies under it.
     */
    public static boolean afterTheFight(int x, int y, int z)
    {
        var plan = AtelierPlan.get();
        var vault = plan.room(AtelierRoomKind.VAULT);
        var garden = plan.room(AtelierRoomKind.GARDEN);
        return x >= vault.x0() && x <= vault.x1() && z >= vault.z0() && z <= vault.z1()
               || y > garden.floorY() && x >= garden.x0() && x <= garden.x1() && z >= garden.z0() && z <= garden.z1();
    }

    private void lamp(AtelierPlan plan, int[] distance, int farthest, Random random, int x, int y, int z)
    {
        // A lamp spanning two blocks catches as one, timed from its foot
        if (AtelierPlan.propPiece(plan.prop(x, y, z)) > 0)
            return;
        if (outside(z))
            return;
        var prop = AtelierProp.of(AtelierPlan.propOrdinal(plan.prop(x, y, z)));
        if (afterTheFight(x, y, z))
        {
            for (int up = 0; up < prop.height(); up++)
                afterTheFight.add(new Event(Kind.LAMP, x, y + up, z, true));
            return;
        }
        int catches = tick(distance[index(x, y, z)], farthest) + random.nextInt(JITTER);
        boolean late = random.nextInt(LATE_ONE_IN) == 0;
        boolean twice = random.nextInt(DOUBLE_STUTTER_ONE_IN) == 0;
        for (int up = 0; up < prop.height(); up++)
        {
            int at = y + up;
            at(catches, new Event(Kind.LAMP, x, at, z, true));
            at(catches + 1, new Event(Kind.LAMP, x, at, z, false));
            if (late)
            {
                at(catches + 1 + LATE_RETRY, new Event(Kind.LAMP, x, at, z, true));
                continue;
            }
            at(catches + 2, new Event(Kind.LAMP, x, at, z, true));
            if (twice)
            {
                at(catches + 3, new Event(Kind.LAMP, x, at, z, false));
                at(catches + 5, new Event(Kind.LAMP, x, at, z, true));
            }
        }
    }

    private void machine(AtelierPlan plan, int[] distance, int farthest, int x, int y, int z)
    {
        int placed = plan.prop(x, y, z);
        if (placed == NO_PROP || AtelierPlan.isUnderwayProp(placed) || AtelierPlan.propPiece(placed) != 0)
            return;
        var prop = AtelierProp.of(AtelierPlan.propOrdinal(placed));
        int tick = tick(distance[index(x, y, z)], farthest);
        if (prop.drawn() == AtelierProp.Drawn.FLYWHEEL)
            at(tick, new Event(Kind.FLYWHEEL, x, y, z, true));
        else if (prop == AtelierProp.STEAM_MANIFOLD || prop == AtelierProp.GREAT_BOILER)
            at(tick, new Event(Kind.HISS, x, y, z, true));
    }

    private void at(int tick, Event event)
    {
        while (byTick.size() <= tick)
            byTick.add(new ArrayList<>());
        byTick.get(tick).add(event);
        if (event.on() && event.kind() != Kind.HISS)
        {
            settled.removeIf(known -> known.x() == event.x() && known.y() == event.y() && known.z() == event.z());
            settled.add(event);
        }
    }

    private static boolean isLamp(AtelierPlan plan, int x, int y, int z)
    {
        int placed = plan.prop(x, y, z);
        return placed != NO_PROP && !AtelierPlan.isUnderwayProp(placed) && AtelierProp.of(AtelierPlan.propOrdinal(placed)).isLamp();
    }

    private static int tick(int distance, int farthest)
    {
        return Math.round((float) Math.min(distance, farthest) / farthest * WAVE_TICKS);
    }

    /** @return how many blocks of open air each place is from the inside of the door, through the props as light would go */
    private static int[] walk(AtelierPlan plan)
    {
        int[] distance = new int[WIDTH * LENGTH * HEIGHT];
        java.util.Arrays.fill(distance, Integer.MAX_VALUE);
        int[] queue = new int[WIDTH * LENGTH * HEIGHT];
        int head = 0, tail = 0;
        int start = index(CENTRE_X, DOOR_Y0, DOOR_Z - 1);
        distance[start] = 0;
        queue[tail++] = start;
        int[][] steps = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
        while (head < tail)
        {
            int at = queue[head++];
            int x = at % WIDTH, z = at / WIDTH % LENGTH, y = at / (WIDTH * LENGTH);
            for (int[] step : steps)
            {
                int nx = x + step[0], ny = y + step[1], nz = z + step[2];
                if (!inside(nx, ny, nz) || nz >= DOOR_Z)
                    continue;
                var material = plan.material(nx, ny, nz);
                if (material != AtelierMaterial.AIR && material != AtelierMaterial.TUBE_GATE)
                    continue;
                int next = index(nx, ny, nz);
                if (distance[next] != Integer.MAX_VALUE)
                    continue;
                distance[next] = distance[at] + 1;
                queue[tail++] = next;
            }
        }
        return distance;
    }

    private static int index(int x, int y, int z)
    {
        return (y * LENGTH + z) * WIDTH + x;
    }
}
