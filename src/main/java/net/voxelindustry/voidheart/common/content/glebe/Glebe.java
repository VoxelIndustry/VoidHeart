package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongAVLTreeSet;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.LongConsumer;
import java.util.function.LongPredicate;
import java.util.random.RandomGenerator;

/**
 * Every glebe of one level and the rules they grow by, pure so the preview and tests run them without a game.
 * <p>
 * A scion planted founds a planting and a lineage. A planting carries one genome; its cells ripen while fed and, past sprouting, spread onto neighbouring ground, or
 * jump to it for spores and rhizomes, crowding slowing those with few open sides. Every planting of a lineage, its sports included, shares the reach of the scion
 * that founded it, so a lineage stops at that many cells and rests. Where two lineages meet, the attacker's rivalry against the defender's, less for a ripe
 * defender and more for one starving where the attacker would not, decides the odds of taking a cell, so young borders move and ripe ones settle. A
 * Drifting or Wild planting now and then throws a sport, a new planting of its lineage with one gene changed, which takes over the cells of its own
 * lineage it beats.
 * <p>
 * What presses on the place a sport is thrown decides most of them ({@link Pressure}): it takes the gene asked for twice, so it always shows, and takes over
 * its kin's cells wherever what shaped it still holds. A cell goes only to a strain more of the place shaped, never back, so a lineage settles into the
 * place it grows in.
 * <p>
 * An Armed strain's ripe cells are heads, which strike and ripen again. Its cells keep heads apart: beside one that is ripe, or fed and on its way, the
 * rest stay grown. A Sessile one raises a single head for its whole clump, as a Sessile Essence strain raises a single bloom.
 * <p>
 * Strains of one side give each other something for growing in storeys ({@link GlebeStoreys}): a root carries its feed to what grows over it, a canopy
 * shades what grows under it and a creeper binds what it grows beside. A Symbiont tends whatever stands round it.
 * <p>
 * Where two strains of one planter stand ripe side by side, a cell between them now and then gives way to a {@link Hedge}, a weed carrying a cross of both.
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

    /**
     * What befell a lineage, for runes watching it: a cell ripened, was reaped or drained, was lost to a rival or cut away, a sport budded, a head struck,
     * or a cell was hewn down to a sprout.
     */
    public enum Tilling
    {
        RIPENED,
        REAPED,
        LOST,
        SPORTED,
        STRUCK,
        HEWN
    }

    /**
     * Something that befell a lineage at a position.
     *
     * @param planting whose cell it was, which may have lost it or be gone altogether by the time this is read
     * @param strain   that planting's own
     */
    public record Tilled(int lineage, int planting, Genome strain, long position, Tilling tilling)
    {
    }

    /**
     * A weed that came up between two plantings and holds its ground until it is cut or goes.
     *
     * @param genome the cross it carries
     * @param mother the planting whose allele it took first at each locus
     */
    public record Hedge(long position, Genome genome, int mother, int father)
    {
        boolean of(int planting)
        {
            return mother == planting || father == planting;
        }
    }

    public static final long NOWHERE = Long.MAX_VALUE;

    private static final int[][] FLAT  = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
    private static final int[][] NO_SIDES = {};
    static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 }, { 0, -1, 0 } };

    /** Where a cell bordering another stands from it: beside it, a step up or down included, over it or under it. */
    static final int[][] BORDERS = { { 1, 0, 0 }, { 1, 1, 0 }, { 1, -1, 0 }, { -1, 0, 0 }, { -1, 1, 0 }, { -1, -1, 0 }, { 0, 0, 1 }, { 0, 1, 1 },
            { 0, -1, 1 }, { 0, 0, -1 }, { 0, 1, -1 }, { 0, -1, -1 }, { 0, 1, 0 }, { 0, -1, 0 } };

    /** Where a Symbiont stands from what it tends: beside it, over it or under it, a canopy and the ground two blocks under it included. */
    private static final int[][] TENDED = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 2, 0 }, { 0, -2, 0 } };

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
        /** What shaped the strain, first to last, one that asked for two genes counted for each. Empty for one planted, and for a sport of chance. */
        private final List<Pressure>  shaped;
        /** Where it was planted or sprang, whatever stands there now. */
        private       long            origin;
        private final LongOpenHashSet cells  = new LongOpenHashSet();
        private final LongOpenHashSet active = new LongOpenHashSet();
        /** A Rhizome's lost cells, which it may send up again. Not saved: a reloaded glebe forgets them. */
        private final LongOpenHashSet roots  = new LongOpenHashSet();
        /** The cells a root's feed reached when it last looked, so what grows over those it newly does looks again. Not saved. */
        private       LongOpenHashSet carried = new LongOpenHashSet();
        private       int             seenLoss;

        private Planting(int id, int lineage, Genome genome, List<Pressure> shaped, long origin)
        {
            this.origin = origin;
            this.id = id;
            this.lineage = lineage;
            this.genome = genome;
            this.shaped = List.copyOf(shaped);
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

        /** What of the place shaped the strain, first to last; empty for one planted, and for a sport of chance. */
        public List<Pressure> shaped()
        {
            return shaped;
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
    private final Long2ObjectOpenHashMap<Hedge>   hedges    = new Long2ObjectOpenHashMap<>();
    /** Where sports sprang and still stand, each the odd plant that gives its patch away. Patches grown into one keep each its own. */
    private final LongOpenHashSet                 odd       = new LongOpenHashSet();
    /** What befell lineages since {@link #tilled()} was last drained. Not saved. */
    private final List<Tilled>                    tilled    = new ArrayList<>();
    private final GlebeStoreys                    storeys   = new GlebeStoreys(this);
    private       int                             nextPlanting;
    private       int                             nextLineage;
    /** Counts every cell that came, went or changed stage, so whoever looked over the glebe knows whether to look again. Not saved. */
    private       int                             revision;
    private       LongConsumer                    watcher  = position ->
    {
    };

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
        var planting = new Planting(nextPlanting++, lineage.id, genome, List.of(), position);
        plantings.put(planting.id, planting);
        claim(position, planting, lineage);
        return planting;
    }

    /**
     * Sows another cell of a planting at a free position, sharing its lineage's reach, as a grafted creature does; null if the planting is gone, the
     * position is taken, or its lineage already holds its reach.
     */
    public @Nullable Planting sow(int plantingId, long position)
    {
        var planting = plantings.get(plantingId);
        if (planting == null || cells.containsKey(position))
            return null;
        var lineage = lineages.get(planting.lineage);
        if (lineage == null || lineage.full())
            return null;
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
        return restore(nextPlanting, nextLineage, lineages, plantings, cells, List.of(), List.of());
    }

    /**
     * Rebuilds a saved glebe with the hedge crosses standing in it, those where a cell stands dropped, and the cells its sports sprang from, those with no
     * cell left dropped.
     */
    public static Glebe restore(int nextPlanting, int nextLineage, List<SavedLineage> lineages, List<SavedPlanting> plantings, List<SavedCell> cells,
                                List<Hedge> hedges, List<Long> odd)
    {
        var glebe = new Glebe();
        for (var saved : lineages)
            glebe.lineages.putIfAbsent(saved.id(), new Lineage(saved.id(), Math.max(1, saved.reach())));
        for (var saved : plantings)
        {
            if (glebe.lineages.containsKey(saved.lineage()))
                glebe.plantings.putIfAbsent(saved.id(), new Planting(saved.id(), saved.lineage(), saved.genome(), saved.shaped(), saved.origin()));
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
        // One saved before it was kept is taken to have been planted in its middle
        for (var planting : glebe.plantings.values())
        {
            if (planting.origin == NOWHERE)
                planting.origin = middle(planting);
        }
        glebe.lineages.values().removeIf(lineage -> lineage.count <= 0);
        int highestPlanting = glebe.plantings.keySet().intStream().max().orElse(-1);
        int highestLineage = glebe.lineages.keySet().intStream().max().orElse(-1);
        glebe.nextPlanting = Math.max(nextPlanting, highestPlanting + 1);
        glebe.nextLineage = Math.max(nextLineage, highestLineage + 1);
        for (var hedge : hedges)
        {
            if (!glebe.cells.containsKey(hedge.position()))
                glebe.hedges.putIfAbsent(hedge.position(), hedge);
        }
        for (long position : odd)
        {
            if (glebe.cells.containsKey(position))
                glebe.odd.add(position);
        }
        return glebe;
    }

    public record SavedLineage(int id, int reach)
    {
    }

    /** @param origin where it was planted or sprang, or {@link #NOWHERE} when that wasn't kept */
    public record SavedPlanting(int id, int lineage, Genome genome, List<Pressure> shaped, long origin)
    {
        SavedPlanting(int id, int lineage, Genome genome)
        {
            this(id, lineage, genome, List.of(), NOWHERE);
        }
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
        return plantings.values().stream().map(planting -> new SavedPlanting(planting.id, planting.lineage, planting.genome, planting.shaped, planting.origin)).toList();
    }

    public List<SavedCell> savedCells()
    {
        var saved = new ArrayList<SavedCell>(cells.size());
        for (var entry : cells.long2ObjectEntrySet())
            saved.add(new SavedCell(entry.getLongKey(), entry.getValue().planting, entry.getValue().age));
        return saved;
    }

    public List<Hedge> hedges()
    {
        return List.copyOf(hedges.values());
    }

    public List<Long> savedOdd()
    {
        return List.copyOf(odd);
    }

    /** Whether a sport sprang at the position and still stands there. */
    public boolean odd(long position)
    {
        return odd.contains(position);
    }

    /** Whether a cell gives a scion: a ripe one, or a sport's odd plant at any age, which may stand where it is never fed or let ripen. */
    public boolean givesScion(long position)
    {
        var cell = cells.get(position);
        return cell != null && (cell.stage() == Stage.RIPE || odd(position));
    }

    public @Nullable Hedge hedgeAt(long position)
    {
        return hedges.get(position);
    }

    /** The hedge cross a planting raised with a neighbour that still stands, or null. */
    public @Nullable Hedge hedgeOf(int planting)
    {
        for (var hedge : hedges.values())
        {
            if (hedge.of(planting))
                return hedge;
        }
        return null;
    }

    /** Forgets a hedge cross that was cut or went, its ground free to grow over again; null when none stood there. */
    public @Nullable Hedge clearHedge(long position)
    {
        var cleared = hedges.remove(position);
        if (cleared != null)
            wake(position);
        return cleared;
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

    /** The plantings as they stand, for a look over them that changes none. */
    Iterable<Planting> standing()
    {
        return plantings.values();
    }

    /** The first planting of a lineage still standing, which its others are sports of, or null for a lineage that is gone. */
    public @Nullable Planting founder(int lineage)
    {
        Planting founder = null;
        for (var planting : plantings.values())
        {
            if (planting.lineage == lineage && (founder == null || planting.id < founder.id))
                founder = planting;
        }
        return founder;
    }

    /** The cell nearest the middle of a planting's ground. */
    private static long middle(Planting planting)
    {
        long[] parts = planting.cells();
        double x = Arrays.stream(parts).mapToInt(BlockPos::getX).average().orElse(0);
        double y = Arrays.stream(parts).mapToInt(BlockPos::getY).average().orElse(0);
        double z = Arrays.stream(parts).mapToInt(BlockPos::getZ).average().orElse(0);
        return nearest(parts, x, y, z);
    }

    private static long nearest(long[] parts, double x, double y, double z)
    {
        long nearest = NOWHERE;
        double least = Double.MAX_VALUE;
        for (long part : parts)
        {
            double dx = BlockPos.getX(part) - x;
            double dy = BlockPos.getY(part) - y;
            double dz = BlockPos.getZ(part) - z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < least - 1.0E-6)
            {
                least = distance;
                nearest = part;
            }
        }
        return nearest;
    }

    private static long nearest(long[] parts, long to)
    {
        return nearest(parts, BlockPos.getX(to), BlockPos.getY(to), BlockPos.getZ(to));
    }

    /**
     * Where the sap of a whole planting comes up, for a strain whose roots bring it there: where it was planted, or while nothing past sprouting of it
     * stands there, its nearest cell that is. {@link #NOWHERE} for any other strain.
     */
    public long tapOf(int plantingId)
    {
        var planting = plantings.get(plantingId);
        return planting == null || Harmony.TAPROOT.in(planting.genome) == null ? NOWHERE : nearest(grown(planting), planting.origin);
    }

    /** The ripe cell of a planting whose sap comes up next at its tap, the tap itself before those nearest it, or {@link #NOWHERE} for none. */
    public long tapped(int plantingId)
    {
        long tap = tapOf(plantingId);
        return tap == NOWHERE ? NOWHERE : nearest(ripe(plantingId), tap);
    }

    /** Whether a planting is a sport: another of its lineage was there before it, or the place shaped it, whatever is left of what it came of. */
    public boolean isSport(Planting planting)
    {
        return !planting.shaped.isEmpty() || founder(planting.lineage) != planting;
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
        if (cell == null)
            return;
        var planting = plantings.get(cell.planting);
        till(cell.planting, position, Tilling.LOST);
        release(position, cell);
        // A rhizome lives on under the ground it lost, to come up there again
        if (plantings.containsKey(planting.id) && planting.genome.expressed(Locus.SPREAD) == Allele.RHIZOME
            && planting.roots.size() < GlebeBalance.RHIZOME_ROOTS)
            planting.roots.add(position);
    }

    /**
     * Takes a ripe cell's yield, setting it back to grown so it ripens again, or returns null when nothing ripe stands there. Its planting looks at it again.
     */
    public @Nullable Change harvest(long position)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() != Stage.RIPE)
            return null;
        return setBack(position, cell, GlebeBalance.GROWN_STEPS, Tilling.REAPED);
    }

    /** Spends an Armed strain's head as it strikes, setting it back to grown so a head rises there again, or returns null when none stands there. */
    public @Nullable Change strike(long position)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() != Stage.RIPE || !armed(plantings.get(cell.planting)))
            return null;
        return setBack(position, cell, GlebeBalance.GROWN_STEPS, Tilling.STRUCK);
    }

    /** Beats a cell down to a sprout, which grows back where it stands, or returns null when nothing past sprouting stands there. */
    public @Nullable Change hew(long position)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() == Stage.SPROUT)
            return null;
        return setBack(position, cell, 0, Tilling.HEWN);
    }

    private Change setBack(long position, Cell cell, int age, Tilling tilling)
    {
        cell.age = age;
        till(cell.planting, position, tilling);
        // Set back it may be taken, so rivals that rested beside it look again too
        wake(position);
        wakeStoreys(position, plantings.get(cell.planting));
        wakeCrowded(position, plantings.get(cell.planting));
        return changed(position, cell.planting, cell.stage());
    }

    /** The heads of an Armed planting, its ripe cells, or the one a clump that blooms bears, in order; none for any other strain. */
    public long[] heads(int plantingId)
    {
        var planting = plantings.get(plantingId);
        if (planting == null || !headed(planting))
            return new long[0];
        return ripe(plantingId);
    }

    /** Whether the cell is a great plant's, its head or its bloom: ripe, in a Sessile clump that raises one with enough of it past sprouting. */
    public boolean great(long position)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() != Stage.RIPE)
            return false;
        var planting = plantings.get(cell.planting);
        return headed(planting) && planting.genome.expressed(Locus.SPREAD) == Allele.SESSILE && grown(planting).length >= GlebeBalance.GREAT_CELLS;
    }

    /** The ripe cells of a planting, in order; none for one that is gone. */
    public long[] ripe(int plantingId)
    {
        var planting = plantings.get(plantingId);
        return planting == null ? new long[0]
                : Arrays.stream(planting.cells()).filter(position -> cells.get(position).stage() == Stage.RIPE).toArray();
    }

    /** The cells of a planting past sprouting, in order. */
    private long[] grown(Planting planting)
    {
        return Arrays.stream(planting.cells()).filter(position -> cells.get(position).stage() != Stage.SPROUT).toArray();
    }

    /** The cells one bloom pours for, all of its clump past sprouting, in order; none while it bears no bloom, and none for a strain that never does. */
    public long[] bloomOf(int plantingId)
    {
        var planting = plantings.get(plantingId);
        return planting == null || !blooms(planting) || heads(plantingId).length == 0 ? new long[0] : grown(planting);
    }

    /**
     * Shuts every bloom but one of each clump that bears several, as clumps did before they raised one between them, and gives back the cells it shut.
     */
    LongArrayList shutBlooms()
    {
        var shut = new LongArrayList();
        for (var planting : plantings.values())
        {
            long[] heads = blooms(planting) ? heads(planting.id) : new long[0];
            if (heads.length < 2)
                continue;
            long kept = headOf(planting, part -> cells.get(part).stage() == Stage.RIPE);
            for (long head : heads)
            {
                if (head == kept || kept == NOWHERE)
                    continue;
                cells.get(head).age = GlebeBalance.GROWN_STEPS;
                shut.add(head);
            }
        }
        return shut;
    }

    /** Whether an Armed cell past sprouting leaves the head to another as things stand, or one of a clump that blooms its bloom; null when no such cell stands there. */
    public @Nullable Boolean leavesHead(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() == Stage.SPROUT)
            return null;
        var planting = plantings.get(cell.planting);
        return headed(planting) ? cell.stage() == Stage.GROWN && crowded(position, cell, planting, ground) : null;
    }

    private static boolean armed(Planting planting)
    {
        return planting.genome.expressed(Locus.YIELD) == Allele.ARMED;
    }

    /** Whether its clump raises one bloom rather than ripen cell by cell. */
    private static boolean blooms(Planting planting)
    {
        return Harmony.GREAT_BLOOM.in(planting.genome) != null;
    }

    /** Whether only some of its cells ripen, the heads the rest leave it to. */
    private static boolean headed(Planting planting)
    {
        return armed(planting) || blooms(planting);
    }

    /** Whether a cell past sprouting must stay grown, leaving the head to another. */
    private boolean crowded(long position, Cell cell, Planting planting, GlebeGround ground)
    {
        if (topped(position, planting))
            return true;
        boolean sessile = planting.genome.expressed(Locus.SPREAD) == Allele.SESSILE;
        if (sessile && headOf(planting, ground) != position)
            return true;
        // A bloom strikes nobody, so those of two clumps stand as near as they like
        if (!armed(planting))
            return false;
        int spacing = GlebeBalance.ARMED_SPACING;
        for (int dx = -spacing; dx <= spacing; dx++)
        {
            for (int dy = -spacing; dy <= spacing; dy++)
            {
                for (int dz = -spacing; dz <= spacing; dz++)
                {
                    long at = BlockPos.offset(position, dx, dy, dz);
                    var other = cells.get(at);
                    if (other == null || at == position || other.age <= GlebeBalance.GROWN_STEPS)
                        continue;
                    var held = plantings.get(other.planting);
                    if (!armed(held) || sessile && held.id == planting.id || !ground.sameSide(planting.lineage, held.lineage))
                        continue;
                    if (other.stage() == Stage.RIPE)
                        return true;
                    boolean ahead = other.age > cell.age || other.age == cell.age && at < position;
                    // One starved on its way up doesn't hold the others back
                    if (ahead && fed(at, held, ground))
                        return true;
                }
            }
        }
        return false;
    }

    /** Whether more of the same stalk stands on a cell, whose top alone heads it. */
    private boolean topped(long position, Planting planting)
    {
        if (planting.genome.expressed(Locus.HABIT) != Allele.STALK)
            return false;
        var above = cells.get(BlockPos.offset(position, 0, 1, 0));
        return above != null && above.planting == planting.id;
    }

    /** Whether a cell that is crowded is so by a head already standing, which it can rest beside until that head strikes or falls, or by the stalk standing on it. */
    private boolean besideHead(long position, Planting planting, GlebeGround ground)
    {
        return topped(position, planting) || planting.genome.expressed(Locus.SPREAD) == Allele.SESSILE && heads(planting.id).length > 0
                || armed(planting) && headNear(position, NOWHERE, planting, ground);
    }

    /** Whether a head of the same side's, but for the one left out, stands too near a cell for it to be one as well. */
    private boolean headNear(long position, long except, Planting planting, GlebeGround ground)
    {
        int spacing = GlebeBalance.ARMED_SPACING;
        for (int dx = -spacing; dx <= spacing; dx++)
        {
            for (int dy = -spacing; dy <= spacing; dy++)
            {
                for (int dz = -spacing; dz <= spacing; dz++)
                {
                    long at = BlockPos.offset(position, dx, dy, dz);
                    var other = cells.get(at);
                    if (other == null || at == except || other.stage() != Stage.RIPE)
                        continue;
                    var held = plantings.get(other.planting);
                    if (armed(held) && ground.sameSide(planting.lineage, held.lineage))
                        return true;
                }
            }
        }
        return false;
    }

    /**
     * The one cell of a Sessile clump that heads it: the furthest along past grown, or with none, the grown one nearest its middle. One starved on its way up
     * leaves the head to those that can still ripen, while there are any.
     */
    private long headOf(Planting planting, GlebeGround ground)
    {
        long able = headOf(planting, part -> cells.get(part).stage() == Stage.RIPE || ripens(part, planting, ground));
        return able != NOWHERE ? able : headOf(planting, part -> true);
    }

    private long headOf(Planting planting, LongPredicate among)
    {
        long[] parts = planting.cells();
        long furthest = NOWHERE;
        int age = GlebeBalance.GROWN_STEPS;
        double midX = 0;
        double midY = 0;
        double midZ = 0;
        for (long part : parts)
        {
            if (cells.get(part).age > age && !topped(part, planting) && among.test(part))
            {
                age = cells.get(part).age;
                furthest = part;
            }
            midX += BlockPos.getX(part) / (double) parts.length;
            midY += BlockPos.getY(part) / (double) parts.length;
            midZ += BlockPos.getZ(part) / (double) parts.length;
        }
        if (furthest != NOWHERE)
            return furthest;
        double nearest = Double.MAX_VALUE;
        for (long part : parts)
        {
            if (cells.get(part).stage() == Stage.SPROUT || topped(part, planting) || !among.test(part))
                continue;
            double x = BlockPos.getX(part) - midX;
            double y = BlockPos.getY(part) - midY;
            double z = BlockPos.getZ(part) - midZ;
            double distance = x * x + y * y + z * z;
            if (distance < nearest - 1.0E-6)
            {
                nearest = distance;
                furthest = part;
            }
        }
        return furthest;
    }

    /** Has the cells a head kept from ripening look again, now that it struck, fell or was taken. */
    private void wakeCrowded(long position, Planting planting)
    {
        if (!headed(planting))
            return;
        if (planting.genome.expressed(Locus.SPREAD) == Allele.SESSILE)
            planting.active.addAll(planting.cells);
        if (armed(planting))
            wake(position, GlebeBalance.ARMED_SPACING);
    }

    /**
     * Brings a cell on to its next stage at once, as an offering does: a sprout to grown, a grown cell to ripe, but a grown Armed one only half of the way
     * there, so no offering reloads it at once. Returns null when nothing there would come on. Its planting looks at it again.
     */
    public @Nullable Change quicken(long position, GlebeGround ground)
    {
        if (!quickens(position, ground))
            return null;
        var cell = cells.get(position);
        if (cell.stage() == Stage.SPROUT)
        {
            cell.age = GlebeBalance.GROWN_STEPS;
            wakeStoreys(position, plantings.get(cell.planting));
        }
        else
            cell.age = armed(plantings.get(cell.planting)) ? GlebeBalance.ARMED_QUICKENED : GlebeBalance.RIPE_STEPS;
        if (cell.stage() == Stage.RIPE)
            till(cell.planting, position, Tilling.RIPENED);
        plantings.get(cell.planting).active.add(position);
        wake(position);
        return changed(position, cell.planting, cell.stage());
    }

    /**
     * Ripens an Armed cell again at once, for a foe its strike devoured after it was spent. Returns null when it isn't there to ripen, or another head
     * came up near it meanwhile.
     */
    public @Nullable Change feast(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() != Stage.GROWN)
            return null;
        var planting = plantings.get(cell.planting);
        if (!armed(planting) || besideHead(position, planting, ground))
            return null;
        cell.age = GlebeBalance.RIPE_STEPS;
        till(cell.planting, position, Tilling.RIPENED);
        planting.active.add(position);
        wake(position);
        return changed(position, cell.planting, cell.stage());
    }

    /**
     * Whether an offering would bring the cell on: any unripe one, but a grown Armed one only short of half of the way to ripe and with no head near, and
     * of a clump that blooms only the one to bear its bloom.
     */
    public boolean quickens(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        if (cell == null || cell.stage() == Stage.RIPE)
            return false;
        var planting = plantings.get(cell.planting);
        return cell.stage() == Stage.SPROUT || !headed(planting)
                || (!armed(planting) || cell.age < GlebeBalance.ARMED_QUICKENED) && !crowded(position, cell, planting, ground);
    }

    /** Looks again at the cells round a position whose ground, light or feed changed. */
    public void wake(long position)
    {
        wake(position, 1);
    }

    /** Looks again at every cell of a lineage and those beside them, whose borders rested by a rule that has since changed. */
    public void wakeLineage(int lineage)
    {
        for (var planting : plantings.values())
        {
            if (planting.lineage != lineage)
                continue;
            for (long position : planting.cells)
                wake(position);
        }
    }

    private void wake(long position, int reach)
    {
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dy = -reach; dy <= reach; dy++)
            {
                for (int dz = -reach; dz <= reach; dz++)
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
        storeys.forget();
        if (!planting.active.isEmpty())
            wakeOver(planting, ground);

        var genome = planting.genome;
        var habit = genome.expressed(Locus.HABIT);
        var spread = genome.expressed(Locus.SPREAD);
        var feed = genome.expressed(Locus.FEED);
        double pace = acting(planting, ground).pace();
        int turns = turns(planting, ground);
        var sides = sides(habit);

        sport(planting, ground, random, changes);
        if (!plantings.containsKey(id))
            return changes;
        if (spread == Allele.RHIZOME)
            regrow(planting, lineage, ground, random, changes);
        boolean parasitic = genome.expressed(Locus.RIVALRY) == Allele.PARASITIC;
        boolean heads = headed(planting);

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
            // A parasite feeds on the rivals beside it; a symbiont beside a cell ripens it unfed, but never sends it spreading
            boolean onHost = parasitic && feedsOnHost(planting, lineage, position, cell, ground, random, changes);
            boolean fed = onHost || fed(position, planting, ground);
            boolean crowded = heads && cell.stage() == Stage.GROWN && crowded(position, cell, planting, ground);
            // Another heads the ground here, so what it had grown toward a head of its own goes
            if (crowded)
                cell.age = GlebeBalance.GROWN_STEPS;
            else if ((fed || symbiontBeside(position, planting)) && cell.age < GlebeBalance.RIPE_STEPS)
            {
                var before = cell.stage();
                for (int turn = 0; turn < turns && cell.age < GlebeBalance.RIPE_STEPS; turn++)
                {
                    cell.age++;
                    // The ground is asked first, so a glebe nothing quickens draws the same numbers it always did
                    double quickening = fed && cell.age < GlebeBalance.RIPE_STEPS ? ground.quickening(position, feed) : 0;
                    if (quickening > 0 && random.nextDouble() < quickening)
                        cell.age++;
                }
                if (cell.stage() != before)
                {
                    if (cell.stage() == Stage.RIPE)
                        till(id, position, Tilling.RIPENED);
                    changes.add(changed(position, id, cell.stage()));
                    wake(position);
                    if (cell.stage() == Stage.GROWN)
                        wakeStoreys(position, planting);
                }
            }

            // A sessile strain only fills out one small clump round where it was set, and rests once it has
            boolean filled = spread == Allele.SESSILE && planting.cells.size() >= GlebeBalance.SESSILE_CELLS;
            open.clear();
            for (var side : filled ? NO_SIDES : sides)
            {
                long target = resolve(position, side, habit, planting.lineage, ground);
                if (target != NOWHERE && canTake(planting, lineage, target, ground))
                    open.add(target);
            }
            if (habit == Allele.CREEPER && !filled)
                wind(position, planting, lineage, open, ground);
            // Spores and rhizomes reach past the cells beside them, so a fed one hemmed in still spreads, and keeps looking while it is fed
            boolean jumps = spread == Allele.SPORE || spread == Allele.RHIZOME;
            if (open.isEmpty() && !(jumps && fed))
            {
                // A ripe parasite keeps looking while a host stands beside it, to drain it again, and an Armed cell rests in a head's shadow
                if (cell.stage() == Stage.RIPE && !onHost || crowded && besideHead(position, planting, ground))
                    planting.active.remove(position);
                continue;
            }
            if (!fed || cell.stage() == Stage.SPROUT || spread == Allele.BUD && cell.stage() != Stage.RIPE)
                continue;
            double share = jumps ? GlebeBalance.JUMP_SHARE : Math.min(1, (double) open.size() / sides.length);
            if (random.nextDouble() >= GlebeBalance.SPREAD_ODDS * pace * share)
                continue;

            long target = switch (spread.kind())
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

    /**
     * Rolls once a step for each strain of the same side this planting borders, and raises a hedge cross between it and the one that comes up, taking
     * the place of a cell on that border. One it meets at a Trellis comes up far sooner, beside the Trellis. Returns null when none comes up. Of the two,
     * only the planting founded first rolls.
     */
    public @Nullable Hedge hedge(int id, GlebeGround ground, RandomGenerator random)
    {
        if (plantings.size() < 2)
            return null;
        // One roll picks the neighbour too, each at the odds, so the border is only looked over when one may come up
        int pair = (int) (random.nextDouble() / GlebeBalance.HEDGE_ODDS);
        if (pair < GlebeBalance.HEDGE_PAIRS)
            return hedge(id, pair, ground, random);
        var trellises = ground.trellises();
        return trellises.length > 0 && random.nextDouble() < GlebeBalance.HEDGE_TRAINED_ODDS ? trained(id, trellises, ground, random) : null;
    }

    /** Raises a hedge cross beside a Trellis this planting meets another strain at, one of them all picked at random, or null when it meets none. */
    @Nullable Hedge trained(int id, long[] trellises, GlebeGround ground, RandomGenerator random)
    {
        var planting = plantings.get(id);
        if (planting == null || hedgeOf(id) != null)
            return null;
        var places = new Int2ObjectAVLTreeMap<LongAVLTreeSet>();
        for (long trellis : trellises)
        {
            var round = roundTrellis(trellis, ground);
            for (long mine : round)
            {
                if (cells.get(mine).planting != id || !matured(mine))
                    continue;
                for (long theirs : round)
                {
                    int partner = cells.get(theirs).planting;
                    if (partner <= id || !matured(theirs) || !crosses(planting, plantings.get(partner), ground) || ground.barred(mine, theirs))
                        continue;
                    for (long place : new long[] { mine, theirs })
                    {
                        if (givesWay(place, ground))
                            places.computeIfAbsent(partner, any -> new LongAVLTreeSet()).add(place);
                    }
                }
            }
        }
        if (places.isEmpty())
            return null;
        var partners = places.keySet().toIntArray();
        return raise(planting, partners[random.nextInt(partners.length)], places, ground, random);
    }

    /** Whether strains that would cross once ripe meet at a Trellis, one of theirs standing already or not. */
    public boolean meet(long trellis, GlebeGround ground)
    {
        var round = roundTrellis(trellis, ground);
        for (long mine : round)
        {
            for (long theirs : round)
            {
                var one = plantings.get(cells.get(mine).planting);
                var other = plantings.get(cells.get(theirs).planting);
                if (one.id < other.id && differ(one, other, ground) && !ground.barred(mine, theirs))
                    return true;
            }
        }
        return false;
    }

    /** The cells round a Trellis, a step up or down included, of the plantings it serves. */
    private LongArrayList roundTrellis(long trellis, GlebeGround ground)
    {
        var round = new LongArrayList();
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int dy = -1; dy <= 1; dy++)
                {
                    long position = BlockPos.offset(trellis, dx, dy, dz);
                    var cell = dx == 0 && dz == 0 ? null : cells.get(position);
                    if (cell != null && ground.trains(trellis, plantings.get(cell.planting).lineage))
                        round.add(position);
                }
            }
        }
        return round;
    }

    /** Raises a hedge cross between a planting and its neighbour of that number, lowest id first, or null when it has no such neighbour. */
    @Nullable Hedge hedge(int id, int pair, GlebeGround ground, RandomGenerator random)
    {
        var planting = plantings.get(id);
        if (planting == null || hedgeOf(id) != null)
            return null;
        var places = new Int2ObjectAVLTreeMap<LongAVLTreeSet>();
        for (long position : planting.cells)
        {
            if (!matured(position))
                continue;
            for (var side : BORDERS)
            {
                long beside = BlockPos.offset(position, side[0], side[1], side[2]);
                var other = cells.get(beside);
                if (other == null || other.planting <= id || !matured(beside) || !crosses(planting, plantings.get(other.planting), ground)
                    || ground.barred(position, beside))
                    continue;
                for (long place : new long[] { position, beside })
                {
                    if (givesWay(place, ground))
                        places.computeIfAbsent(other.planting, any -> new LongAVLTreeSet()).add(place);
                }
            }
        }
        if (pair >= places.size())
            return null;
        return raise(planting, places.keySet().toIntArray()[pair], places, ground, random);
    }

    private Hedge raise(Planting planting, int partner, Int2ObjectAVLTreeMap<LongAVLTreeSet> places, GlebeGround ground, RandomGenerator random)
    {
        var candidates = places.get(partner).toLongArray();
        long place = candidates[random.nextInt(candidates.length)];
        var cross = conceived(Genome.cross(planting.genome, plantings.get(partner).genome, random), planting.lineage, place, ground, random);
        var hedge = new Hedge(place, cross, planting.id, partner);
        release(place, cells.get(place));
        hedges.put(place, hedge);
        return hedge;
    }

    /** Whether two plantings are different strains of one side with no hedge cross of the second's standing. A strain never crosses with its own sports. */
    private boolean crosses(Planting planting, Planting other, GlebeGround ground)
    {
        return differ(planting, other, ground) && hedgeOf(other.id) == null;
    }

    private static boolean differ(Planting planting, Planting other, GlebeGround ground)
    {
        return planting.lineage != other.lineage && !planting.genome.barren() && !other.genome.barren() && !planting.genome.equals(other.genome) && ground.sameSide(planting.lineage, other.lineage);
    }

    /** Whether a cell is as far along as it comes: ripe, or one grown while another heads its planting. */
    boolean matured(long position)
    {
        var cell = cells.get(position);
        return cell.stage() == Stage.RIPE || cell.stage() == Stage.GROWN && headed(plantings.get(cell.planting)) && heads(cell.planting).length > 0;
    }

    /** Whether a cell may give its place to a hedge cross: on the ground, not its planting's last and not a head. */
    private boolean givesWay(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        var planting = plantings.get(cell.planting);
        return planting.cells.size() > 1 && !(headed(planting) && cell.stage() == Stage.RIPE) && ground.sprouts(position);
    }

    /** Whether a planting shows Teeming where it doesn't lie dormant, and so reaches, ripens, yields and sports as it has a strain do. */
    public boolean teems(Planting planting, GlebeGround ground)
    {
        return planting.genome.expressed(Locus.STEADINESS) == Allele.TEEMING && !ground.dormant(planting.origin);
    }

    /** How many times over a planting ripens and yields on a step. */
    public int turns(Planting planting, GlebeGround ground)
    {
        return teems(planting, ground) ? GlebeBalance.TEEMING_TURNS : 1;
    }

    /** The strain a planting grows as where it was planted. */
    private Genome acting(Planting planting, GlebeGround ground)
    {
        return teems(planting, ground) ? planting.genome : planting.genome.dormant();
    }

    /**
     * A strain newly sprung at a position, now and then hiding Teeming once a garden stands round it. It never comes to show it so: only a cross of two
     * that hide it does. The garden is counted before anything is rolled, so elsewhere a glebe draws the same numbers it always did.
     */
    private Genome conceived(Genome genome, int lineage, long position, GlebeGround ground, RandomGenerator random)
    {
        if (genome.hidden(Locus.STEADINESS) == Allele.TEEMING || !ground.conceives(lineage, position) || !inGarden(lineage, position, ground)
            || random.nextDouble() >= GlebeBalance.TEEMING_ODDS)
            return genome;
        return genome.hiding(Allele.TEEMING);
    }

    /** Whether enough strains of a lineage's side, sports among them, told apart by what they show, stand ripe round a position for it to lie in a garden. */
    boolean inGarden(int lineage, long position, GlebeGround ground)
    {
        var strains = new HashSet<Genome>();
        for (var planting : plantings.values())
        {
            if (!ground.sameSide(lineage, planting.lineage) || strains.contains(planting.genome.shown()) || !ripeNear(planting, position))
                continue;
            strains.add(planting.genome.shown());
            if (strains.size() >= GlebeBalance.GARDEN_STRAINS)
                return true;
        }
        return false;
    }

    private boolean ripeNear(Planting planting, long position)
    {
        for (long at : planting.cells)
        {
            double dx = BlockPos.getX(at) - BlockPos.getX(position);
            double dy = BlockPos.getY(at) - BlockPos.getY(position);
            double dz = BlockPos.getZ(at) - BlockPos.getZ(position);
            if (dx * dx + dy * dy + dz * dz <= GlebeBalance.GARDEN_RADIUS * GlebeBalance.GARDEN_RADIUS && cells.get(at).stage() == Stage.RIPE)
                return true;
        }
        return false;
    }

    /** Sends up one of a rhizome's lost cells now and then, where nothing stands, its ground holds and it is fed. */
    private void regrow(Planting planting, Lineage lineage, GlebeGround ground, RandomGenerator random, List<Change> changes)
    {
        if (planting.roots.isEmpty() || lineage.full() || random.nextDouble() >= GlebeBalance.RHIZOME_REGROW_ODDS * acting(planting, ground).pace())
            return;
        var roots = planting.roots.toLongArray();
        Arrays.sort(roots);
        long root = roots[random.nextInt(roots.length)];
        var habit = planting.genome.expressed(Locus.HABIT);
        if (hedges.containsKey(root))
            return;
        if (cells.containsKey(root) || !ground.holds(root, habit, planting.lineage))
        {
            planting.roots.remove(root);
            return;
        }
        if (!fed(root, planting, ground))
            return;
        planting.roots.remove(root);
        claim(root, planting, lineage);
        changes.add(changed(root, planting.id, Stage.SPROUT));
    }

    /** Whether a step brings the cell nearer to ripe: fed, beside a symbiont, or a parasite on a host. */
    private boolean ripens(long position, Planting planting, GlebeGround ground)
    {
        return fed(position, planting, ground) || symbiontBeside(position, planting) || hasHost(position, ground);
    }

    /** Whether a parasite of the lineage feeds on what stands beside it: another lineage's cell past sprouting, but never a covenant mate's. */
    private boolean isHost(@Nullable Cell cell, int lineage, GlebeGround ground)
    {
        if (cell == null || cell.stage() == Stage.SPROUT)
            return false;
        int host = plantings.get(cell.planting).lineage;
        return host != lineage && !ground.mates(lineage, host);
    }

    /** Whether what the strain feeds on comes to it at the position: from the place, or lent by a strain of its side growing with it there. */
    public boolean fed(long position, Planting planting, GlebeGround ground)
    {
        return fed(position, planting, planting.genome.expressed(Locus.FEED), ground);
    }

    private boolean fed(long position, Planting planting, Allele feed, GlebeGround ground)
    {
        return ground.fed(position, feed)
               || storeys.lent(position, planting.genome.expressed(Locus.HABIT), planting.lineage, feed, other -> ground.sameSide(planting.lineage, other), ground) != null;
    }

    /** Which habit lends the cell at the position its feed, or null when the place itself feeds it, nothing does, or no cell stands there. */
    GlebeStoreys.@Nullable Lender lender(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        var planting = cell == null ? null : plantings.get(cell.planting);
        if (planting == null || ground.fed(position, planting.genome.expressed(Locus.FEED)))
            return null;
        var lent = storeys.lent(position, planting.genome.expressed(Locus.HABIT), planting.lineage, planting.genome.expressed(Locus.FEED),
                other -> ground.sameSide(planting.lineage, other), ground);
        return lent == null ? null : lent.by();
    }

    /** Whether a creeper of its side binds the cell at the position to its ground. */
    boolean bound(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        return cell != null && storeys.bound(position, plantings.get(cell.planting), ground);
    }

    /** Where the feed a root carries to the cell at the position comes from, whether or not enough of it does, or {@link #NOWHERE} when none does. */
    long carriedFrom(long position, Planting planting, GlebeGround ground)
    {
        var lent = storeys.lender(position, planting.genome.expressed(Locus.HABIT), planting.lineage, planting.genome.expressed(Locus.FEED),
                other -> ground.sameSide(planting.lineage, other), ground);
        return lent == null || lent.by() != GlebeStoreys.Lender.ROOT ? NOWHERE : lent.source();
    }

    /** Whether a strain planted at the position would be fed there, by the place or by a lineage of its side. */
    boolean wouldFeed(long position, Genome genome, IntPredicate side, GlebeGround ground)
    {
        var feed = genome.expressed(Locus.FEED);
        return ground.fed(position, feed) || storeys.lent(position, genome.expressed(Locus.HABIT), NONE, feed, side, ground) != null;
    }

    /** Has the cells over a root look again where its feed newly reaches, as ripe ones rest beside ground nothing fed. */
    private void wakeOver(Planting planting, GlebeGround ground)
    {
        if (planting.genome.expressed(Locus.HABIT) != Allele.ROOT)
            return;
        var carried = storeys.carrying(planting, ground);
        for (long position : carried)
        {
            if (planting.carried.contains(position))
                continue;
            wakeStoreys(position, planting);
        }
        planting.carried = carried;
    }

    /**
     * Has the cells a root feeds, a canopy shades, or a creeper or Symbiont holds to their ground look again, now that it does or no longer does, and the
     * rivals beside them, which rested against it.
     */
    private void wakeStoreys(long position, Planting planting)
    {
        var habit = planting.genome.expressed(Locus.HABIT);
        if (habit == Allele.ROOT)
        {
            storeys.forget();
            for (int up = 1; up <= GlebeBalance.ROOT_LENDS; up++)
                wake(BlockPos.offset(position, 0, up, 0));
        }
        else if (habit == Allele.CANOPY)
        {
            for (int down = 1; down <= GlebeBalance.SHADE_DEPTH; down++)
                wake(BlockPos.offset(position, 0, -down, 0));
        }
        else if (habit == Allele.CREEPER)
            wake(position, 2);
        // It tends cells two over and under it, whose rivals stand one further
        if (planting.genome.expressed(Locus.RIVALRY) == Allele.SYMBIONT)
            wake(position, 3);
    }

    /** Whether a ripe Symbiont of another planting tends the cell, whatever habit either has. */
    private boolean symbiontBeside(long position, Planting planting)
    {
        for (var side : TENDED)
        {
            var near = cells.get(BlockPos.offset(position, side[0], side[1], side[2]));
            if (near != null && near.planting != planting.id && near.stage() == Stage.RIPE
                && plantings.get(near.planting).genome.expressed(Locus.RIVALRY) == Allele.SYMBIONT)
                return true;
        }
        return false;
    }

    /** Whether a Parasitic cell at the position stands beside a grown or ripe host, as its step would feed on; it changes nothing. */
    public boolean hasHost(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        var planting = cell == null ? null : plantings.get(cell.planting);
        if (planting == null || planting.genome.expressed(Locus.RIVALRY) != Allele.PARASITIC)
            return false;
        for (var side : SIDES)
        {
            if (isHost(cells.get(BlockPos.offset(position, side[0], side[1], side[2])), planting.lineage, ground))
                return true;
        }
        return false;
    }

    /**
     * Whether a Parasitic cell feeds on a host beside it, grown or ripe, which feeds it whatever its own feed. Ripe itself, it now and then drains a ripe
     * host back to grown, taking its yield.
     */
    private boolean feedsOnHost(Planting planting, Lineage lineage, long position, Cell cell, GlebeGround ground, RandomGenerator random, List<Change> changes)
    {
        boolean fed = false;
        for (var side : SIDES)
        {
            long at = BlockPos.offset(position, side[0], side[1], side[2]);
            var host = cells.get(at);
            if (!isHost(host, lineage.id, ground))
                continue;
            fed = true;
            if (cell.stage() == Stage.RIPE && host.stage() == Stage.RIPE && random.nextDouble() < GlebeBalance.PARASITE_ODDS)
            {
                changes.add(setBack(at, host, GlebeBalance.GROWN_STEPS, Tilling.REAPED));
            }
        }
        return fed;
    }

    /** How much harder a cell holds against other strains for being rooted, tended or bound: a Sessile strain's own, or one by a Symbiont or a creeper. */
    private int holdBonus(long position, Planting held, GlebeGround ground)
    {
        return (held.genome.expressed(Locus.SPREAD) == Allele.SESSILE ? GlebeBalance.SESSILE_HOLD : 0)
               + (symbiontBeside(position, held) ? GlebeBalance.SYMBIONT_HOLD : 0)
               + (storeys.bound(position, held, ground) ? GlebeBalance.CREEPER_HOLD : 0);
    }

    private void sport(Planting planting, GlebeGround ground, RandomGenerator random, List<Change> changes)
    {
        var steadiness = acting(planting, ground).expressed(Locus.STEADINESS);
        double odds = switch (steadiness.kind())
        {
            case WILD, TEEMING -> GlebeBalance.WILD_SPORT_ODDS;
            case DRIFTING -> GlebeBalance.DRIFT_SPORT_ODDS;
            default -> 0;
        };
        if (odds == 0 || random.nextDouble() >= odds)
            return;
        // What shaped it may have come to hold further on since its cells rested, so a strain that shifts looks over its ground as it does
        if (!planting.shaped.isEmpty())
            planting.active.addAll(planting.cells);
        var ripe = new LongArrayList();
        for (long position : planting.cells())
        {
            if (cells.get(position).stage() == Stage.RIPE)
                ripe.add(position);
        }
        if (ripe.size() < GlebeBalance.SPORT_RIPE_CELLS)
            return;
        // The first of a few cells the place asks something of throws it, so a row along a wall counts for more than its few cells
        long position = ripe.getLong(random.nextInt(ripe.size()));
        for (int look = 1; look < GlebeBalance.SPORT_LOOKS && pressures(position, ground).isEmpty(); look++)
            position = ripe.getLong(random.nextInt(ripe.size()));
        var pressures = pressures(position, ground);
        var pressure = !pressures.isEmpty() && random.nextDouble() < GlebeBalance.PRESSED_SHARE ? pressures.get(random.nextInt(pressures.size())) : null;
        if (pressure != null || loneSports(planting.lineage) < GlebeBalance.LONE_SPORTS)
            sport(planting, position, pressure, ground, random, changes);
    }

    /** How many strains of a lineage hold too few cells to throw any sport themselves, whether or not the odd plant each sprang as still stands. */
    int loneSports(int lineage)
    {
        int lone = 0;
        for (var planting : plantings.values())
        {
            if (planting.lineage == lineage && planting.size() < GlebeBalance.SPORT_RIPE_CELLS)
                lone++;
        }
        return lone;
    }

    /** Throws a sport at one of a planting's cells, the one a pressure asks for or, for none, one of chance. */
    void sport(Planting planting, long position, @Nullable Pressure pressure, GlebeGround ground, RandomGenerator random, List<Change> changes)
    {
        var genome = pressure == null ? planting.genome.sport(random) : planting.genome.bent(pressure.asks(planting.genome));
        var habit = genome.expressed(Locus.HABIT);
        // One that couldn't stand where it sprang never does, rather than leave a hole
        if (habit != planting.genome.expressed(Locus.HABIT) && !ground.holds(position, habit, planting.lineage))
            return;

        var shaped = new ArrayList<Pressure>();
        for (var before : planting.shaped)
        {
            if (before == pressure || genome.expressed(before.locus) == planting.genome.expressed(before.locus))
                shaped.add(before);
        }
        if (pressure != null)
            shaped.add(pressure);
        // The same sport thrown again joins the one already standing, which may have come to hide Teeming as it sprang
        var sport = pressure == null ? null : planted(planting.lineage, genome, shaped);
        if (pressure != null && sport == null && genome.hidden(Locus.STEADINESS) != Allele.TEEMING)
            sport = planted(planting.lineage, genome.hiding(Allele.TEEMING), shaped);
        if (sport == null)
        {
            sport = new Planting(nextPlanting++, planting.lineage, conceived(genome, planting.lineage, position, ground, random), shaped, position);
            plantings.put(sport.id, sport);
        }
        till(planting.id, position, Tilling.SPORTED);
        // One that joins its kind's patch is no longer odd there, whatever sprang on it before
        if (besideOwn(position, sport))
            odd.remove(position);
        else
            odd.add(position);
        var cell = cells.get(position);
        planting.cells.remove(position);
        planting.active.remove(position);
        cell.planting = sport.id;
        cell.age = 0;
        watcher.accept(position);
        sport.cells.add(position);
        sport.active.add(position);
        changes.add(changed(position, sport.id, cell.stage()));
        wake(position);
        wakeStoreys(position, planting);
        wakeCrowded(position, planting);
        dropIfEmpty(planting);
    }

    private @Nullable Planting planted(int lineage, Genome genome, List<Pressure> shaped)
    {
        for (var planting : plantings.values())
        {
            if (planting.lineage == lineage && planting.shaped.equals(shaped) && planting.genome.equals(genome))
                return planting;
        }
        return null;
    }

    private boolean besideOwn(long position, Planting planting)
    {
        for (var side : BORDERS)
        {
            if (planting.cells.contains(BlockPos.offset(position, side[0], side[1], side[2])))
                return true;
        }
        return false;
    }

    /**
     * What the place asks of the strain growing at a position that it doesn't show, in the order they are declared; none where no cell stands or its planter
     * has yet to learn how a place shapes a strain. Where something that shaped a strain still holds, nothing else asks for a gene in the same place, so a
     * strain never turns back and forth between two.
     */
    public List<Pressure> pressures(long position, GlebeGround ground)
    {
        var cell = cells.get(position);
        var planting = cell == null ? null : plantings.get(cell.planting);
        if (planting == null || !ground.shapes(planting.lineage))
            return List.of();
        var pressing = new ArrayList<Pressure>();
        for (var pressure : Pressure.values())
        {
            if (pressure.asks(planting.genome) != null && !settled(planting, position, pressure, ground) && presses(pressure, position, planting, ground))
                pressing.add(pressure);
        }
        return pressing;
    }

    /** Whether something else that shaped a strain at the same locus still holds at the position. */
    private boolean settled(Planting planting, long position, Pressure pressure, GlebeGround ground)
    {
        for (var before : planting.shaped)
        {
            if (before != pressure && before.locus == pressure.locus && presses(before, position, planting, ground))
                return true;
        }
        return false;
    }

    /** Whether a pressure holds at the position for a strain, a feed one of its side carries there or a canopy's shade pressing as the place's own would. */
    private boolean presses(Pressure pressure, long position, Planting planting, GlebeGround ground)
    {
        if (pressure.feed() != null)
            return fed(position, planting, pressure.feed(), ground);
        int lineage = planting.lineage;
        return switch (pressure)
        {
            case RIVAL -> besideRival(position, lineage, ground);
            // Taken out from under itself, a stalk would fall
            case WALL -> !stalkOver(position) && ground.walled(position, lineage);
            default -> ground.marked(position, pressure);
        };
    }

    /** Whether a cell another lineage may contest stands beside the position, across a corner included, so a jagged border is one unbroken belt. */
    private boolean besideRival(long position, int lineage, GlebeGround ground)
    {
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                for (int dz = -1; dz <= 1; dz++)
                {
                    int other = lineageAt(BlockPos.offset(position, dx, dy, dz));
                    if (other != NONE && other != lineage && !ground.mates(lineage, other))
                        return true;
                }
            }
        }
        return false;
    }

    private boolean stalkOver(long position)
    {
        var above = cells.get(BlockPos.offset(position, 0, 1, 0));
        return above != null && plantings.get(above.planting).genome.expressed(Locus.HABIT) == Allele.STALK;
    }

    /** How many times over what holds at the position shaped the strain. */
    int atHome(Planting planting, long position, GlebeGround ground)
    {
        int home = 0;
        for (var pressure : planting.shaped)
        {
            if (presses(pressure, position, planting, ground))
                home++;
        }
        return home;
    }

    private void attempt(Planting planting, Lineage lineage, long target, GlebeGround ground, RandomGenerator random, List<Change> changes)
    {
        if (hedges.containsKey(target))
            return;
        var defender = cells.get(target);
        if (defender == null)
        {
            if (lineage.full() || !fed(target, planting, ground))
                return;
            claim(target, planting, lineage);
            lift(target, planting, ground, changes);
            changes.add(changed(target, planting.id, cells.get(target).stage()));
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
            odd.remove(target);
            defender.planting = planting.id;
            defender.age = 0;
            watcher.accept(target);
            planting.cells.add(target);
            planting.active.add(target);
            wake(target);
            wakeStoreys(target, lost);
            wakeCrowded(target, lost);
            dropIfEmpty(lost);
        }
        else
        {
            till(defender.planting, target, Tilling.LOST);
            release(target, defender);
            claim(target, planting, lineage);
        }
        changes.add(changed(target, planting.id, Stage.SPROUT));
    }

    /** Whether a step could ever put this planting on the target as things stand, so a cell with no such side can rest. */
    private boolean canTake(Planting planting, Lineage lineage, long target, GlebeGround ground)
    {
        if (hedges.containsKey(target))
            return false;
        var defender = cells.get(target);
        if (defender == null)
            return !lineage.full() && fed(target, planting, ground);
        if (defender.planting == planting.id)
            return false;
        return takeOdds(planting, lineage, target, defender, ground) > 0;
    }

    /**
     * A stalk rises under its head: the cell just claimed takes over what the one it stands on had grown toward a head, loaded or not. Come too near
     * another head up there, it loses it instead.
     */
    private void lift(long target, Planting planting, GlebeGround ground, List<Change> changes)
    {
        long under = BlockPos.offset(target, 0, -1, 0);
        var below = cells.get(under);
        if (below == null || below.planting != planting.id || below.age <= GlebeBalance.GROWN_STEPS || !headed(planting) || !topped(under, planting))
            return;
        if (!armed(planting) || !headNear(target, under, planting, ground))
            cells.get(target).age = below.age;
        if (below.stage() == Stage.RIPE)
            changes.add(changed(under, planting.id, Stage.GROWN));
        below.age = GlebeBalance.GROWN_STEPS;
        planting.active.add(under);
        // Those that rested in its shadow may be out of it now
        wakeCrowded(under, planting);
    }

    /** The chance a step gives the cell at {@code from} to take {@code target}, for tests. */
    double takeOdds(long from, long target, GlebeGround ground)
    {
        var attacker = plantings.get(cells.get(from).planting);
        return takeOdds(attacker, lineages.get(attacker.lineage), target, cells.get(target), ground);
    }

    private double takeOdds(Planting attacker, Lineage lineage, long target, Cell defender, GlebeGround ground)
    {
        var held = plantings.get(defender.planting);
        if (held.lineage != attacker.lineage && ground.mates(attacker.lineage, held.lineage))
            return 0;
        var attack = attacker.genome.expressed(Locus.RIVALRY).attack;
        var defence = held.genome.expressed(Locus.RIVALRY).defence + holdBonus(target, held, ground);
        // Starving only helps what would live there, or two strains whose root was cut would trade the same bare ground for ever
        boolean starved = !fed(target, held, ground) && fed(target, attacker, ground);
        int beats = attack - defence + (starved ? 1 : 0);
        if (held.lineage != attacker.lineage)
        {
            if (lineage.full())
                return 0;
            if (defender.stage() == Stage.RIPE)
                beats--;
        }
        else
        {
            // Of kin, whichever more of the place shaped takes the ground, and never gives it back while the place stays as it is
            int home = atHome(attacker, target, ground) - atHome(held, target, ground);
            if (home != 0)
                return home > 0 ? 1 : 0;
            // Kin only take ground from kin that could never take it back, so a lineage's plantings settle instead of trading cells for ever
            if (held.genome.expressed(Locus.RIVALRY).attack > attacker.genome.expressed(Locus.RIVALRY).defence)
                return 0;
        }
        return Math.min(1, Math.max(0, beats) * GlebeBalance.CONTEST_ODDS);
    }

    /**
     * The odds that something growing from outside every glebe, such as a breach's flesh, takes a cell on one try, by its rivalry against the cell's as
     * between two lineages: less for a ripe cell or one a creeper binds, more for a starved one. Ground no cell holds is always taken. Rooting and tending
     * hold only against other strains, so what keeps flesh out is a Holds strain, or a bed with creepers grown round it.
     */
    public double invadeOdds(long position, Genome invader, GlebeGround ground)
    {
        var cell = cells.get(position);
        if (cell == null)
            return 1;
        var planting = plantings.get(cell.planting);
        var held = planting.genome;
        boolean starved = !fed(position, planting, ground);
        int beats = invader.expressed(Locus.RIVALRY).attack - held.expressed(Locus.RIVALRY).defence + (starved ? 1 : 0)
                - (cell.stage() == Stage.RIPE ? 1 : 0) - (storeys.bound(position, planting, ground) ? GlebeBalance.CREEPER_HOLD : 0);
        return Math.min(1, Math.max(0, beats) * GlebeBalance.CONTEST_ODDS);
    }

    /**
     * The cells of an Overgrows planting living on seep that take a column of flesh beside them back this step: each ripe one the place itself feeds, by
     * chance, seep a root carried there never counting. Whether flesh lies there is for the level to say.
     *
     * @param roll draws in [0, 1)
     */
    public long[] reclaimers(int plantingId, GlebeGround ground, java.util.function.DoubleSupplier roll)
    {
        var planting = plantings.get(plantingId);
        if (planting == null || planting.genome.expressed(Locus.RIVALRY) != Allele.OVERGROWS || planting.genome.expressed(Locus.FEED) != Allele.SEEP)
            return new long[0];
        return Arrays.stream(planting.cells())
                .filter(position -> cells.get(position).stage() == Stage.RIPE && roll.getAsDouble() < GlebeBalance.RECLAIM_ODDS
                                    && ground.fed(position, Allele.SEEP))
                .toArray();
    }

    private void till(int planting, long position, Tilling tilling)
    {
        var found = plantings.get(planting);
        if (found != null)
            tilled.add(new Tilled(found.lineage, planting, found.genome, position, tilling));
    }

    /** Hands over what befell lineages since the last call, oldest first, and forgets it. */
    /** How many things befell lineages since {@link #tilled()} was last drained. */
    public int tilledPending()
    {
        return tilled.size();
    }

    public List<Tilled> tilled()
    {
        if (tilled.isEmpty())
            return List.of();
        var taken = List.copyOf(tilled);
        tilled.clear();
        return taken;
    }

    /** The lineage of the cell at the position, or {@link #NONE}. */
    public int lineageAt(long position)
    {
        var cell = cells.get(position);
        var planting = cell == null ? null : plantings.get(cell.planting);
        return planting == null ? NONE : planting.lineage;
    }

    /** Whoever is told of each cell that is claimed, changes hands or is given up, by its position, once it has. */
    void watch(LongConsumer watcher)
    {
        this.watcher = watcher;
    }

    /** Goes up as anything of the glebe changes, but for cells coming on within a stage. */
    int revision()
    {
        return revision;
    }

    private Change changed(long position, int planting, @Nullable Stage stage)
    {
        revision++;
        return new Change(position, planting, stage);
    }

    private void claim(long position, Planting planting, Lineage lineage)
    {
        revision++;
        cells.put(position, new Cell(planting.id));
        watcher.accept(position);
        planting.cells.add(position);
        planting.active.add(position);
        lineage.count++;
        wake(position);
    }

    private void release(long position, Cell cell)
    {
        revision++;
        cells.remove(position);
        watcher.accept(position);
        odd.remove(position);
        var planting = plantings.get(cell.planting);
        planting.cells.remove(position);
        planting.active.remove(position);
        var lineage = lineages.get(planting.lineage);
        if (lineage.full())
            lineage.losses++;
        lineage.count--;
        wake(position);
        wakeStoreys(position, planting);
        wakeCrowded(position, planting);
        dropIfEmpty(planting);
    }

    private void dropIfEmpty(Planting planting)
    {
        if (!planting.cells.isEmpty())
            return;
        plantings.remove(planting.id);
        // Two plantings of one lineage restored empty both come here, and the first already took the lineage away
        var lineage = lineages.get(planting.lineage);
        if (lineage != null && lineage.count <= 0)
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

    /** Adds what a creeper could take next round each stalk it clings to, whose corners its own sides never turn. */
    private void wind(long from, Planting creeper, Lineage lineage, LongArrayList open, GlebeGround ground)
    {
        for (var side : FLAT)
        {
            long stalk = BlockPos.offset(from, side[0], 0, side[2]);
            var cell = cells.get(stalk);
            if (cell == null || plantings.get(cell.planting).genome.expressed(Locus.HABIT) != Allele.STALK)
                continue;
            for (var turn : FLAT)
            {
                if (turn[0] * side[0] + turn[2] * side[2] != 0)
                    continue;
                long target = BlockPos.offset(stalk, turn[0], 0, turn[2]);
                if (!open.contains(target) && ground.holds(target, Allele.CREEPER, creeper.lineage) && canTake(creeper, lineage, target, ground))
                    open.add(target);
            }
        }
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
