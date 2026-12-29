package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongFunction;
import java.util.function.LongUnaryOperator;

/**
 * The gardens of a level whose plants bow to a spot, and how far each patch of them has. One starts as a third lineage of it ripens showing Teeming and
 * takes its steps over ten minutes, every patch at moments of its own while nobody looks at it, or in sight once someone has for a minute. A garden no longer
 * so far along stands up again the same way.
 */
final class Leanings
{
    /** How many lineages showing Teeming a garden bows from on. */
    static final int  READY   = 3;
    /** How long each step takes to come round, in ticks: four of them make ten minutes. */
    static final long PACE    = 3000;
    /** How long a step waits for nobody to look, in ticks. */
    static final int  PATIENCE = 1200;
    /** The answer for a cell that is no place for the spot. */
    static final long NOWHERE = Long.MIN_VALUE;
    /** How many cells are tried for the spot, nearest the garden's middle first. */
    private static final int TRIED = 400;

    /** Whether anyone has a patch in view, given the lowest and highest block of what grows on it. */
    @FunctionalInterface
    interface Watch
    {
        boolean sees(long patch, int low, int high);
    }

    /**
     * A patch that took a step.
     *
     * @param unseen whether it did behind everybody's back
     */
    record Stepped(long patch, int low, int high, boolean unseen)
    {
    }

    private static final class Patch
    {
        int step, watched;
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;

        boolean grown()
        {
            return low <= high;
        }
    }

    private static final class Garden
    {
        final long                          spot;
        final Long2ObjectOpenHashMap<Patch> patches = new Long2ObjectOpenHashMap<>();
        long                                since;
        boolean                             ready;
        /** Kept where a review set it. Not saved. */
        boolean                             held;
        /** What of the glebe it is, as last looked over. Not saved. */
        @Nullable TeemingGarden             standing;

        Garden(long spot, long since, boolean ready)
        {
            this.spot = spot;
            this.since = since;
            this.ready = ready;
        }

        /** The step a patch should have come to. Each starts at a moment of its own within the first step's time. */
        int due(long patch, long now)
        {
            long late = Math.floorMod(Leaning.mixed(patch ^ spot), PACE);
            int taken = (int) Math.clamp(Math.floorDiv(now - since - late, PACE) + 1, 0, Leaning.STEPS);
            return ready ? taken : Leaning.STEPS - taken;
        }
    }

    private final List<Garden>    gardens = new ArrayList<>();
    /** The chunks whose patches changed since they were last told. */
    private final LongOpenHashSet stale   = new LongOpenHashSet();

    /** Takes in how a level's gardens stand now. The spot of one that starts to bow is asked of its cells, {@link #NOWHERE} for one that is no place for it. */
    void look(List<TeemingGarden> standing, LongUnaryOperator place, long now)
    {
        var gone = new ArrayList<>(gardens);
        for (var garden : gardens)
        {
            garden.standing = null;
            for (var patch : garden.patches.values())
            {
                patch.low = Integer.MAX_VALUE;
                patch.high = Integer.MIN_VALUE;
            }
        }
        for (var garden : standing)
        {
            boolean ready = garden.lineages().size() >= READY;
            var ground = new Long2ObjectOpenHashMap<int[]>();
            for (var planting : garden.plantings())
                for (long cell : planting.cells())
                {
                    int y = BlockPos.getY(cell);
                    var heights = ground.computeIfAbsent(Leaning.patch(cell), at -> new int[] { y, y });
                    heights[0] = Math.min(heights[0], y);
                    heights[1] = Math.max(heights[1], y);
                }
            var known = gone.stream().filter(one -> one.patches.keySet().longStream().anyMatch(ground::containsKey)).findFirst().orElse(null);
            if (known == null)
            {
                long spot = ready ? spot(garden, place) : NOWHERE;
                if (spot == NOWHERE)
                    continue;
                known = new Garden(spot, now, true);
                gardens.add(known);
            }
            gone.remove(known);
            known.standing = garden;
            turn(known, ready, now);
            for (var at : ground.long2ObjectEntrySet())
            {
                var patch = known.patches.computeIfAbsent(at.getLongKey(), key -> new Patch());
                patch.low = at.getValue()[0];
                patch.high = at.getValue()[1];
            }
        }
        for (var garden : gone)
            turn(garden, false, now);
        for (var garden : gardens)
            garden.patches.long2ObjectEntrySet().removeIf(at ->
            {
                if (!at.getValue().grown() && at.getValue().step > 0)
                    stale.add(chunk(at.getLongKey()));
                return !at.getValue().grown();
            });
        forget();
    }

    private static void turn(Garden garden, boolean ready, long now)
    {
        if (garden.ready == ready)
            return;
        garden.ready = ready;
        garden.since = now;
    }

    /** Forgets the gardens standing upright again. */
    private void forget()
    {
        gardens.removeIf(garden -> !garden.ready && garden.patches.values().stream().allMatch(patch -> patch.step == 0));
    }

    /** The place nearest the middle of what shows Teeming in a garden. */
    private static long spot(TeemingGarden garden, LongUnaryOperator place)
    {
        double x = 0, y = 0, z = 0;
        int count = 0;
        for (var planting : garden.teeming())
            for (long cell : planting.cells())
            {
                x += BlockPos.getX(cell);
                y += BlockPos.getY(cell);
                z += BlockPos.getZ(cell);
                count++;
            }
        double mx = x / count, my = y / count, mz = z / count;
        return garden.plantings().stream().flatMapToLong(planting -> java.util.Arrays.stream(planting.cells())).boxed()
                .sorted(java.util.Comparator.comparingDouble(cell ->
                {
                    double dx = BlockPos.getX(cell) - mx, dy = BlockPos.getY(cell) - my, dz = BlockPos.getZ(cell) - mz;
                    return dx * dx + dy * dy + dz * dz;
                }))
                .limit(TRIED).mapToLong(place::applyAsLong).filter(at -> at != NOWHERE).findFirst().orElse(NOWHERE);
    }

    /** Has every patch whose step has come round take it if nobody looks, or has long enough. */
    List<Stepped> advance(long now, int passed, Watch watch)
    {
        var stepped = new ArrayList<Stepped>();
        for (var garden : gardens)
        {
            if (garden.held)
                continue;
            for (var at : garden.patches.long2ObjectEntrySet())
            {
                var patch = at.getValue();
                if (!patch.grown())
                    continue;
                int due = garden.due(at.getLongKey(), now);
                if (garden.ready ? due <= patch.step : due >= patch.step)
                {
                    patch.watched = 0;
                    continue;
                }
                boolean seen = watch.sees(at.getLongKey(), patch.low, patch.high);
                if (seen)
                {
                    patch.watched += passed;
                    if (patch.watched < PATIENCE)
                        continue;
                }
                patch.watched = 0;
                // In sight it takes one at a time, however many it is behind
                patch.step = seen ? patch.step + (garden.ready ? 1 : -1) : due;
                stale.add(chunk(at.getLongKey()));
                stepped.add(new Stepped(at.getLongKey(), patch.low, patch.high, !seen));
            }
        }
        if (!stepped.isEmpty())
            forget();
        return stepped;
    }

    /** A garden that has bowed as far as it goes, and the spot it bows to. */
    record Bowed(long spot, TeemingGarden garden)
    {
    }

    /** Every garden of three lineages whose steps have all come round. */
    List<Bowed> bowed(long now)
    {
        return gardens.stream().filter(garden -> garden.ready && garden.standing != null && now - garden.since >= PACE * (Leaning.STEPS + 1))
                .map(garden -> new Bowed(garden.spot, garden.standing)).toList();
    }

    /** What of the glebe bows to a spot, or null where nothing does. */
    @Nullable TeemingGarden bowingTo(long spot)
    {
        return gardens.stream().filter(garden -> garden.spot == spot).map(garden -> garden.standing).findFirst().orElse(null);
    }

    // For review and game tests

    /** The spot of the bowing garden nearest a place, or null with none. */
    @Nullable Long nearest(long to)
    {
        var garden = nearestGarden(to);
        return garden == null ? null : garden.spot;
    }

    private @Nullable Garden nearestGarden(long to)
    {
        return gardens.stream().min(java.util.Comparator.comparingDouble(garden -> BlockPos.of(garden.spot).distSqr(BlockPos.of(to)))).orElse(null);
    }

    /** Has every patch of the garden nearest a place bow so many steps and stay there. */
    void hold(long near, int step)
    {
        var garden = nearestGarden(near);
        if (garden == null)
            return;
        garden.held = true;
        for (var at : garden.patches.long2ObjectEntrySet())
        {
            at.getValue().step = step;
            stale.add(chunk(at.getLongKey()));
        }
    }

    /** Lets the garden nearest a place go on from upright, its clock started so long ago. */
    void free(long near, long now, long ago)
    {
        hold(near, 0);
        var garden = nearestGarden(near);
        if (garden == null)
            return;
        garden.held = false;
        garden.since = now - ago;
    }

    // What clients are told

    private static long chunk(long patch)
    {
        return net.minecraft.world.level.ChunkPos.pack(Leaning.patchX(patch) >> 1, Leaning.patchZ(patch) >> 1);
    }

    /** A chunk that loads knows nothing yet. */
    void loaded(long chunk)
    {
        if (shown(chunk) != null)
            stale.add(chunk);
    }

    /** What the patches of a chunk do, or null where nothing bows. */
    @Nullable LeaningPatches shown(long chunk)
    {
        if (gardens.isEmpty())
            return null;
        var patches = new LeaningPatches.Patch[LeaningPatches.COUNT];
        boolean any = false;
        for (int i = 0; i < patches.length; i++)
        {
            patches[i] = LeaningPatches.STILL;
            int x = net.minecraft.world.level.ChunkPos.getX(chunk) * 2 + i % 2, z = net.minecraft.world.level.ChunkPos.getZ(chunk) * 2 + i / 2;
            long at = Leaning.patch(x * Leaning.PATCH, z * Leaning.PATCH);
            for (var garden : gardens)
            {
                var patch = garden.patches.get(at);
                if (patch == null || patch.step == 0)
                    continue;
                patches[i] = new LeaningPatches.Patch(patch.step, garden.spot);
                any = true;
                break;
            }
        }
        return any ? new LeaningPatches(List.of(patches)) : null;
    }

    /** Hands over each chunk whose patches changed since it was last told. */
    void tell(LongFunction<net.minecraft.world.level.chunk.@Nullable LevelChunk> loaded)
    {
        if (stale.isEmpty())
            return;
        for (long at : stale)
        {
            var chunk = loaded.apply(at);
            if (chunk != null)
                chunk.setAttached(LeaningPatches.Attached.SHOWN, shown(at));
        }
        stale.clear();
    }

    // Saving

    record Saved(long spot, long since, boolean ready, List<Long> patches, List<Integer> steps)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("spot").forGetter(Saved::spot),
                Codec.LONG.fieldOf("since").forGetter(Saved::since),
                Codec.BOOL.optionalFieldOf("ready", true).forGetter(Saved::ready),
                Codec.LONG.listOf().optionalFieldOf("patches", List.of()).forGetter(Saved::patches),
                Codec.INT.listOf().optionalFieldOf("steps", List.of()).forGetter(Saved::steps)
        ).apply(instance, Saved::new));
    }

    List<Saved> save()
    {
        return gardens.stream().map(garden ->
        {
            var at = garden.patches.keySet().longStream().sorted().boxed().toList();
            var steps = at.stream().map(patch -> garden.patches.get((long) patch).step).toList();
            return new Saved(garden.spot, garden.since, garden.ready, at, steps);
        }).toList();
    }

    void restore(List<Saved> saved)
    {
        for (var one : saved)
        {
            var garden = new Garden(one.spot, one.since, one.ready);
            for (int i = 0; i < Math.min(one.patches.size(), one.steps.size()); i++)
            {
                var patch = new Patch();
                patch.step = Math.clamp(one.steps.get(i), 0, Leaning.STEPS);
                garden.patches.put((long) one.patches.get(i), patch);
                stale.add(chunk(one.patches.get(i)));
            }
            gardens.add(garden);
        }
    }
}
