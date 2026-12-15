package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Every glebe of one level and the rules they grow by, pure so the preview and tests run them without a game.
 * <p>
 * A scion planted founds a planting and a lineage. A planting carries one genome; its cells ripen while fed and spread onto neighbouring ground, or jump to
 * it for spores and rhizomes, crowding slowing those with few open sides. Every planting of a lineage, its sports included, shares the reach of the scion
 * that founded it, so a lineage stops at that many cells and rests. Where two lineages meet, the attacker's rivalry against the defender's, less for a ripe
 * defender and more for a starved one, decides the odds of taking a cell, so young borders move and ripe ones settle. A Drifting or Wild planting
 * now and then throws a sport, a new planting of its lineage with one gene changed, which takes over the cells of its own lineage it beats.
 * <p>
 * Only active cells cost work: unripe cells, and ripe ones with an open side. A settled glebe costs nothing until {@link #wake} is called near it.
 */
public final class Glebe
{
    public enum Stage
    {
        SPROUT,
        GROWN,
        RIPE;

        static Stage of(int age)
        {
            if (age >= GlebeBalance.RIPE_STEPS)
                return RIPE;
            return age >= GlebeBalance.GROWN_STEPS ? GROWN : SPROUT;
        }
    }

    /** A block the glebe changed: now held by a planting at a stage, or emptied when {@code planting} is {@link #NONE}. */
    public record Change(long position, int planting, @Nullable Stage stage)
    {
    }

    public static final int NONE = -1;

    private static final long NOWHERE = Long.MAX_VALUE;

    private static final int[][] FLAT  = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
    private static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 }, { 0, -1, 0 } };

    private static final int[] FOLLOWS_GROUND = { 0, 1, -1 };
    private static final int[] LEVEL          = { 0 };
    private static final int[] JUMPS          = { 0, 1, -1, 2, -2 };

    public static final class Cell
    {
        private int planting;
        private int age;

        private Cell(int planting)
        {
            this.planting = planting;
        }

        public int planting()
        {
            return planting;
        }

        public Stage stage()
        {
            return Stage.of(age);
        }

        public int age()
        {
            return age;
        }
    }

    public static final class Planting
    {
        private final int             id;
        private final int             lineage;
        private final Genome          genome;
        private final LongOpenHashSet cells  = new LongOpenHashSet();
        private final LongOpenHashSet active = new LongOpenHashSet();
        private       int             seenLoss;

        private Planting(int id, int lineage, Genome genome)
        {
            this.id = id;
            this.lineage = lineage;
            this.genome = genome;
        }

        public int id()
        {
            return id;
        }

        public int lineage()
        {
            return lineage;
        }

        public Genome genome()
        {
            return genome;
        }

        public int size()
        {
            return cells.size();
        }

        /** Cells a step must look at. */
        public int cost()
        {
            return active.size();
        }

        public long[] cells()
        {
            var sorted = cells.toLongArray();
            Arrays.sort(sorted);
            return sorted;
        }
    }

    public static final class Lineage
    {
        private final int id;
        private final int reach;
        private       int count;
        /** Counts the times this lineage fell back under its reach, so its plantings look over their whole ground again. */
        private       int losses;

        private Lineage(int id, int reach)
        {
            this.id = id;
            this.reach = reach;
        }

        public int id()
        {
            return id;
        }

        public int reach()
        {
            return reach;
        }

        public int count()
        {
            return count;
        }

        private boolean full()
        {
            return count >= reach;
        }
    }

    private final Long2ObjectOpenHashMap<Cell>    cells     = new Long2ObjectOpenHashMap<>();
    private final Int2ObjectMap<Planting>         plantings = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<Lineage>          lineages  = new Int2ObjectLinkedOpenHashMap<>();
    private       int                             nextPlanting;
    private       int                             nextLineage;

    /** Plants a scion, founding a lineage with the scion's own reach. */
    public Planting plant(Genome genome, long position)
    {
        return plant(genome, position, genome.reach());
    }

    /** Plants a strain whose lineage holds a reach of its own, as a breach's flesh does. */
    public Planting plant(Genome genome, long position, int reach)
    {
        if (cells.containsKey(position))
            throw new IllegalStateException("A cell already stands at " + BlockPos.of(position));
        var lineage = new Lineage(nextLineage++, reach);
        lineages.put(lineage.id, lineage);
        var planting = new Planting(nextPlanting++, lineage.id, genome);
        plantings.put(planting.id, planting);
        claim(position, planting, lineage);
        return planting;
    }

    public boolean isEmpty()
    {
        return plantings.isEmpty();
    }

    public int nextPlanting()
    {
        return nextPlanting;
    }

    public int nextLineage()
    {
        return nextLineage;
    }

    /**
     * Rebuilds a saved glebe: its lineages, then its plantings, then their cells. Cells that clash or name a planting not restored are dropped, as are
     * plantings left without cells, so a stale save can't leave the glebe inconsistent.
     */
    public static Glebe restore(int nextPlanting, int nextLineage, List<SavedLineage> lineages, List<SavedPlanting> plantings, List<SavedCell> cells)
    {
        var glebe = new Glebe();
        for (var saved : lineages)
            glebe.lineages.putIfAbsent(saved.id(), new Lineage(saved.id(), Math.max(1, saved.reach())));
        for (var saved : plantings)
        {
            if (glebe.lineages.containsKey(saved.lineage()))
                glebe.plantings.putIfAbsent(saved.id(), new Planting(saved.id(), saved.lineage(), saved.genome()));
        }
        for (var saved : cells)
        {
            var planting = glebe.plantings.get(saved.planting());
            if (planting == null || glebe.cells.containsKey(saved.position()))
                continue;
            var cell = new Cell(planting.id);
            cell.age = Math.clamp(saved.age(), 0, GlebeBalance.RIPE_STEPS);
            glebe.cells.put(saved.position(), cell);
            planting.cells.add(saved.position());
            planting.active.add(saved.position());
            glebe.lineages.get(planting.lineage).count++;
        }
        for (var planting : List.copyOf(glebe.plantings.values()))
            glebe.dropIfEmpty(planting);
        glebe.lineages.values().removeIf(lineage -> lineage.count <= 0);
        int highestPlanting = glebe.plantings.keySet().intStream().max().orElse(-1);
        int highestLineage = glebe.lineages.keySet().intStream().max().orElse(-1);
        glebe.nextPlanting = Math.max(nextPlanting, highestPlanting + 1);
        glebe.nextLineage = Math.max(nextLineage, highestLineage + 1);
        return glebe;
    }

    public record SavedLineage(int id, int reach)
    {
    }

    public record SavedPlanting(int id, int lineage, Genome genome)
    {
    }

    public record SavedCell(long position, int planting, int age)
    {
    }

    public List<SavedLineage> savedLineages()
    {
        return lineages.values().stream().map(lineage -> new SavedLineage(lineage.id, lineage.reach)).toList();
    }

    public List<SavedPlanting> savedPlantings()
    {
        return plantings.values().stream().map(planting -> new SavedPlanting(planting.id, planting.lineage, planting.genome)).toList();
    }

    public List<SavedCell> savedCells()
    {
        var saved = new ArrayList<SavedCell>(cells.size());
        for (var entry : cells.long2ObjectEntrySet())
            saved.add(new SavedCell(entry.getLongKey(), entry.getValue().planting, entry.getValue().age));
        return saved;
    }

    public @Nullable Cell cell(long position)
    {
        return cells.get(position);
    }

    public @Nullable Planting planting(int id)
    {
        return plantings.get(id);
    }

    public @Nullable Lineage lineage(int id)
    {
        return lineages.get(id);
    }

    public List<Planting> plantings()
    {
        return List.copyOf(plantings.values());
    }

    public List<Lineage> lineages()
    {
        return List.copyOf(lineages.values());
    }

    /** Cells a step of the planting must look at, or zero if it is gone. */
    public int cost(int planting)
    {
        var found = plantings.get(planting);
        return found == null ? 0 : found.cost();
    }

    /** Takes a cell away, as when it is cut, burned or its ground broken. */
    public void remove(long position)
    {
        var cell = cells.get(position);
        if (cell != null)
            release(position, cell);
    }

    /**
     * Takes a ripe cell's yield, setting it back to grown so it ripens again, or returns null when nothing ripe stands there. Its planting looks at it again.
     */
    public @Nullable Change harvest(long position)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() != Stage.RIPE)
            return null;
        cell.age = GlebeBalance.GROWN_STEPS;
        plantings.get(cell.planting).active.add(position);
        return new Change(position, cell.planting, cell.stage());
    }

    /**
     * Brings a cell on to its next stage at once, as an offering does: a sprout to grown, a grown cell to ripe. Returns null when nothing unripe stands there.
     * Its planting looks at it again.
     */
    public @Nullable Change quicken(long position)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() == Stage.RIPE)
            return null;
        cell.age = cell.stage() == Stage.SPROUT ? GlebeBalance.GROWN_STEPS : GlebeBalance.RIPE_STEPS;
        plantings.get(cell.planting).active.add(position);
        wake(position);
        return new Change(position, cell.planting, cell.stage());
    }

    /** Looks again at the cells round a position whose ground, light or feed changed. */
    public void wake(long position)
    {
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                for (int dz = -1; dz <= 1; dz++)
                {
                    long near = BlockPos.offset(position, dx, dy, dz);
                    var cell = cells.get(near);
                    if (cell != null)
                        plantings.get(cell.planting).active.add(near);
                }
            }
        }
    }

    /** Steps one planting once, returning every block it changed. */
    public List<Change> step(int id, GlebeGround ground, RandomGenerator random)
    {
        var changes = new ArrayList<Change>();
        var planting = plantings.get(id);
        if (planting == null)
            return changes;
        var lineage = lineages.get(planting.lineage);
        if (planting.seenLoss != lineage.losses)
        {
            planting.seenLoss = lineage.losses;
            planting.active.addAll(planting.cells);
        }

        var genome = planting.genome;
        var habit = genome.expressed(Locus.HABIT);
        var spread = genome.expressed(Locus.SPREAD);
        var feed = genome.expressed(Locus.FEED);
        double pace = genome.pace();
        var sides = sides(habit);

        sport(planting, random, changes);
        if (!plantings.containsKey(id))
            return changes;

        var snapshot = planting.active.toLongArray();
        Arrays.sort(snapshot);
        var open = new LongArrayList(6);
        for (long position : snapshot)
        {
            var cell = cells.get(position);
            if (cell == null || cell.planting != id)
            {
                planting.active.remove(position);
                continue;
            }
            boolean fed = ground.fed(position, feed);
            if (fed && cell.age < GlebeBalance.RIPE_STEPS)
            {
                var before = cell.stage();
                cell.age++;
                if (cell.stage() != before)
                {
                    changes.add(new Change(position, id, cell.stage()));
                    wake(position);
                }
            }

            open.clear();
            for (var side : sides)
            {
                long target = resolve(position, side, habit, planting.lineage, ground);
                if (target != NOWHERE && canTake(planting, lineage, target, ground))
                    open.add(target);
            }
            if (open.isEmpty())
            {
                if (cell.stage() == Stage.RIPE)
                    planting.active.remove(position);
                continue;
            }
            if (!fed || spread == Allele.SESSILE || spread == Allele.BUD && cell.stage() != Stage.RIPE)
                continue;
            if (random.nextDouble() >= GlebeBalance.SPREAD_ODDS * pace * open.size() / sides.length)
                continue;

            long target = switch (spread)
            {
                case SPORE -> jump(position, GlebeBalance.SPORE_RADIUS, habit, planting.lineage, ground, random);
                case RHIZOME -> jump(position, GlebeBalance.RHIZOME_RADIUS, habit, planting.lineage, ground, random);
                default -> open.getLong(random.nextInt(open.size()));
            };
            if (target != NOWHERE)
                attempt(planting, lineage, target, ground, random, changes);
        }
        return changes;
    }

    private void sport(Planting planting, RandomGenerator random, List<Change> changes)
    {
        var steadiness = planting.genome.expressed(Locus.STEADINESS);
        double odds = switch (steadiness)
        {
            case WILD -> GlebeBalance.WILD_SPORT_ODDS;
            case DRIFTING -> GlebeBalance.DRIFT_SPORT_ODDS;
            default -> 0;
        };
        if (odds == 0 || random.nextDouble() >= odds)
            return;
        var ripe = new LongArrayList();
        for (long position : planting.cells())
        {
            if (cells.get(position).stage() == Stage.RIPE)
                ripe.add(position);
        }
        if (ripe.size() < GlebeBalance.SPORT_RIPE_CELLS)
            return;
        long position = ripe.getLong(random.nextInt(ripe.size()));
        var sport = new Planting(nextPlanting++, planting.lineage, planting.genome.sport(random));
        plantings.put(sport.id, sport);
        var cell = cells.get(position);
        planting.cells.remove(position);
        planting.active.remove(position);
        cell.planting = sport.id;
        cell.age = 0;
        sport.cells.add(position);
        sport.active.add(position);
        changes.add(new Change(position, sport.id, cell.stage()));
        wake(position);
        dropIfEmpty(planting);
    }

    private void attempt(Planting planting, Lineage lineage, long target, GlebeGround ground, RandomGenerator random, List<Change> changes)
    {
        var defender = cells.get(target);
        if (defender == null)
        {
            if (lineage.full() || !ground.fed(target, planting.genome.expressed(Locus.FEED)))
                return;
            claim(target, planting, lineage);
            changes.add(new Change(target, planting.id, Stage.SPROUT));
            return;
        }
        if (defender.planting == planting.id)
            return;
        var odds = takeOdds(planting, lineage, target, defender, ground);
        if (odds <= 0 || random.nextDouble() >= odds)
            return;
        var lost = plantings.get(defender.planting);
        if (lost.lineage == planting.lineage)
        {
            lost.cells.remove(target);
            lost.active.remove(target);
            defender.planting = planting.id;
            defender.age = 0;
            planting.cells.add(target);
            planting.active.add(target);
            wake(target);
            dropIfEmpty(lost);
        }
        else
        {
            release(target, defender);
            claim(target, planting, lineage);
        }
        changes.add(new Change(target, planting.id, Stage.SPROUT));
    }

    /** Whether a step could ever put this planting on the target as things stand, so a cell with no such side can rest. */
    private boolean canTake(Planting planting, Lineage lineage, long target, GlebeGround ground)
    {
        var defender = cells.get(target);
        if (defender == null)
            return !lineage.full() && ground.fed(target, planting.genome.expressed(Locus.FEED));
        if (defender.planting == planting.id)
            return false;
        return takeOdds(planting, lineage, target, defender, ground) > 0;
    }

    private double takeOdds(Planting attacker, Lineage lineage, long target, Cell defender, GlebeGround ground)
    {
        var held = plantings.get(defender.planting);
        var attack = attacker.genome.expressed(Locus.RIVALRY).attack;
        var defence = held.genome.expressed(Locus.RIVALRY).defence;
        boolean starved = !ground.fed(target, held.genome.expressed(Locus.FEED));
        int beats = attack - defence + (starved ? 1 : 0);
        if (held.lineage != attacker.lineage)
        {
            if (lineage.full())
                return 0;
            if (defender.stage() == Stage.RIPE)
                beats--;
        }
        // Kin only take ground from kin that could never take it back, so a lineage's plantings settle instead of trading cells for ever
        else if (held.genome.expressed(Locus.RIVALRY).attack > attacker.genome.expressed(Locus.RIVALRY).defence)
            return 0;
        return Math.min(1, Math.max(0, beats) * GlebeBalance.CONTEST_ODDS);
    }

    /**
     * The odds that something growing from outside every glebe, such as a breach's flesh, takes a cell on one try, by its rivalry against the cell's as
     * between two lineages: less for a ripe cell, more for a starved one. Ground no cell holds is always taken.
     */
    public double invadeOdds(long position, Genome invader, GlebeGround ground)
    {
        var cell = cells.get(position);
        if (cell == null)
            return 1;
        var held = plantings.get(cell.planting).genome;
        boolean starved = !ground.fed(position, held.expressed(Locus.FEED));
        int beats = invader.expressed(Locus.RIVALRY).attack - held.expressed(Locus.RIVALRY).defence + (starved ? 1 : 0)
                - (cell.stage() == Stage.RIPE ? 1 : 0);
        return Math.min(1, Math.max(0, beats) * GlebeBalance.CONTEST_ODDS);
    }

    private void claim(long position, Planting planting, Lineage lineage)
    {
        cells.put(position, new Cell(planting.id));
        planting.cells.add(position);
        planting.active.add(position);
        lineage.count++;
        wake(position);
    }

    private void release(long position, Cell cell)
    {
        cells.remove(position);
        var planting = plantings.get(cell.planting);
        planting.cells.remove(position);
        planting.active.remove(position);
        var lineage = lineages.get(planting.lineage);
        if (lineage.full())
            lineage.losses++;
        lineage.count--;
        wake(position);
        dropIfEmpty(planting);
    }

    private void dropIfEmpty(Planting planting)
    {
        if (!planting.cells.isEmpty())
            return;
        plantings.remove(planting.id);
        var lineage = lineages.get(planting.lineage);
        if (lineage.count <= 0)
            lineages.remove(lineage.id);
    }

    private static int[][] sides(Allele habit)
    {
        return habit == Allele.CREEPER || habit == Allele.STALK ? SIDES : FLAT;
    }

    private static int[] rises(Allele habit)
    {
        return habit == Allele.CARPET || habit == Allele.ROOT || habit == Allele.CANOPY ? FOLLOWS_GROUND : LEVEL;
    }

    private static long resolve(long from, int[] side, Allele habit, int lineage, GlebeGround ground)
    {
        for (int rise : rises(habit))
        {
            long target = BlockPos.offset(from, side[0], side[1] + rise, side[2]);
            if (ground.holds(target, habit, lineage))
                return target;
        }
        return NOWHERE;
    }

    private static long jump(long from, int radius, Allele habit, int lineage, GlebeGround ground, RandomGenerator random)
    {
        int dx;
        int dz;
        do
        {
            dx = random.nextInt(-radius, radius + 1);
            dz = random.nextInt(-radius, radius + 1);
        }
        while (dx == 0 && dz == 0);
        for (int rise : JUMPS)
        {
            long target = BlockPos.offset(from, dx, rise, dz);
            if (ground.holds(target, habit, lineage))
                return ground.barred(from, target) ? NOWHERE : target;
        }
        return NOWHERE;
    }
}
