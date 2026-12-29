package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.IntPredicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A level's glebes, who planted each lineage and where Trellises stand, saved with the level. Every tick it steps the plantings the shared budget reaches,
 * only those whose ground is all ticking, and lays what changed as blocks a few at a time.
 */
public final class GlebeState extends SavedData
{
    private record Saved(int nextPlanting, int nextLineage, List<Glebe.SavedLineage> lineages, List<Glebe.SavedPlanting> plantings,
                         List<Glebe.SavedCell> cells, Map<String, UUID> owners, List<Long> trellisAt, List<UUID> trellisOwners, List<Long> unlaid,
                         List<Glebe.Hedge> hedges, List<Poured> poured, List<Long> widenedAt, List<UUID> widenedTo, List<Long> odd,
                         List<SavedLarder> larders, List<Bowers.Saved> bowers)
    {
        static final MapCodec<Saved> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT.optionalFieldOf("next_planting", 0).forGetter(Saved::nextPlanting),
                Codec.INT.optionalFieldOf("next_lineage", 0).forGetter(Saved::nextLineage),
                GlebeCodecs.LINEAGE.listOf().optionalFieldOf("lineages", List.of()).forGetter(Saved::lineages),
                GlebeCodecs.PLANTING.listOf().optionalFieldOf("plantings", List.of()).forGetter(Saved::plantings),
                GlebeCodecs.CELLS.optionalFieldOf("cells", List.of()).forGetter(Saved::cells),
                Codec.unboundedMap(Codec.STRING, UUIDUtil.CODEC).optionalFieldOf("owners", Map.of()).forGetter(Saved::owners),
                Codec.LONG.listOf().optionalFieldOf("trellis_at", List.of()).forGetter(Saved::trellisAt),
                UUIDUtil.CODEC.listOf().optionalFieldOf("trellis_owners", List.of()).forGetter(Saved::trellisOwners),
                Codec.LONG.listOf().optionalFieldOf("unlaid", List.of()).forGetter(Saved::unlaid),
                GlebeCodecs.HEDGE.listOf().optionalFieldOf("hedges", List.of()).forGetter(Saved::hedges),
                Poured.CODEC.listOf().optionalFieldOf("poured", List.of()).forGetter(Saved::poured),
                Codec.LONG.listOf().optionalFieldOf("trellis_widened_at", List.of()).forGetter(Saved::widenedAt),
                UUIDUtil.CODEC.listOf().optionalFieldOf("trellis_widened_to", List.of()).forGetter(Saved::widenedTo),
                Codec.LONG.listOf().optionalFieldOf("odd", List.of()).forGetter(Saved::odd),
                SavedLarder.CODEC.listOf().optionalFieldOf("larders", List.of()).forGetter(Saved::larders),
                Bowers.Saved.CODEC.listOf().optionalFieldOf("bowers", List.of()).forGetter(Saved::bowers)
        ).apply(instance, Saved::new));
    }

    /** One group of fields holds no more than what {@link Saved} does. */
    public static final Codec<GlebeState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Saved.CODEC.forGetter(GlebeState::save),
            Leanings.Saved.CODEC.listOf().optionalFieldOf("leanings", List.of()).forGetter(state -> state.leanings.save())
    ).apply(instance, GlebeState::new));

    public static final SavedDataType<GlebeState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "glebes"), GlebeState::new, CODEC, null);

    private Glebe                              glebe;
    private final Int2ObjectOpenHashMap<UUID>  owners    = new Int2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<UUID> trellises = new Long2ObjectOpenHashMap<>();
    /** The covenant each widened Trellis serves beside its setter, by where it stands. */
    private final Long2ObjectOpenHashMap<UUID> widened   = new Long2ObjectOpenHashMap<>();
    private final GlebeSchedule                schedule  = new GlebeSchedule();
    private final GlebeVoidDraw                voidDraw  = new GlebeVoidDraw();
    private final Bowers                       bowers    = new Bowers();
    /** What befell each lineage lately, for Tilth runes watching it. Not saved. */
    private final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<ArrayDeque<Tillage>> tillages = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();

    /** Something that befell a lineage, and when. */
    /**
     * @param number its place among every tillage of the level, counted up as they are gathered, so two of one tick still come one after the other
     */
    public record Tillage(Glebe.Tilled tilled, long time, long number)
    {
    }

    /** The number the last gathered tillage was given; not saved, as tillages last seconds. */
    private long lastTillage;
    private final ArrayDeque<Glebe.Change>     pending   = new ArrayDeque<>();
    /** Changes whose chunk was unloaded when they came to be laid, by chunk, laid once it loads again. */
    private final Long2ObjectOpenHashMap<LongOpenHashSet> parked = new Long2ObjectOpenHashMap<>();
    private final SplittableRandom             random    = new SplittableRandom();
    /** Deaths lately, unsaved, for Carrion feeds. */
    private final java.util.ArrayDeque<Death> deaths = new java.util.ArrayDeque<>();
    /** Black blood poured on Blood-fed glebes, until each bottle's worth is drunk. */
    private final java.util.ArrayList<Poured> poured = new java.util.ArrayList<>();
    /** What feet, falls and blades left on the cells they touched, for the sports thrown there. */
    private final GlebeMarks marks = new GlebeMarks();
    /** Cells waiting for the budget to take a column of flesh back, unsaved: one a restart forgets is picked again in time. */
    private final LongLinkedOpenHashSet        reclaiming = new LongLinkedOpenHashSet();
    /** What canopies' trunks hold of what their leaves bear, by the canopy cell over each. */
    private final Long2ObjectOpenHashMap<TrunkStorage> larders = new Long2ObjectOpenHashMap<>();
    /** The plantings whose planter was told of their first ripe cell. Unsaved: told again, a Herbal writes nothing twice. */
    private final IntOpenHashSet               ripened   = new IntOpenHashSet();
    private       boolean                      scheduled;
    /** What each chunk's cells show of their tempers, told to whoever sees them. */
    private final CellTempers.Ledger           tempers   = new CellTempers.Ledger();
    /** The lids of each planting that has any, unsaved, and what the glebe's revision was when they were last worked out. */
    private Int2ObjectMap<Lids>                lids      = Int2ObjectMaps.emptyMap();
    private int                                gardensSeen = -1;
    /** Every garden some of whose strains show Teeming, as last looked over. Unsaved. */
    private List<TeemingGarden>                gardens   = List.of();
    /** The gardens whose plants bow to a spot. */
    private final Leanings                     leanings  = new Leanings();

    public GlebeState()
    {
        glebe = new Glebe();
        glebe.watch(this::noteTemper);
    }

    private void noteTemper(long position)
    {
        var cell = glebe.cell(position);
        var planting = cell == null ? null : glebe.planting(cell.planting());
        tempers.note(position, planting == null ? null : planting.genome().expressed(Locus.TEMPER), planting == null ? Lids.NONE : lidsOf(planting));
    }

    /** The lids on what a planting bears. */
    public Lids lidsOf(Glebe.Planting planting)
    {
        return lids.getOrDefault(planting.id(), Lids.NONE);
    }

    /** Counts again how far along each garden is, and tells the cells of whichever plantings' lids changed for it. */
    private void lookOverGardens(ServerLevel level, long now)
    {
        // A covenant joined or left changes a garden with nothing of the glebe changing
        if (now % GlebeBalance.GARDEN_LOOKS != 0 || gardensSeen == glebe.revision() && now % (GlebeBalance.GARDEN_LOOKS * 30L) != 0)
            return;
        gardensSeen = glebe.revision();
        var before = lids;
        gardens = TeemingGarden.in(glebe, new LevelGlebeGround(level, this));
        var bowed = leanings.save();
        leanings.look(gardens, cell -> GardenWatch.spotOver(level, this, cell), now);
        if (!leanings.save().equals(bowed))
            setDirty();
        lids = TeemingGarden.lidsOf(gardens);
        if (lids.equals(before))
            return;
        for (var planting : glebe.standing())
        {
            if (lidsOf(planting) != before.getOrDefault(planting.id(), Lids.NONE))
                for (long cell : planting.cells())
                    noteTemper(cell);
        }
    }

    /** A chunk that loads is told its cells' tempers again, which it never saves. */
    static void chunkLoaded(ServerLevel level, LevelChunk chunk)
    {
        if (!growsIn(level))
            return;
        var state = get(level);
        state.tempers.loaded(chunk.getPos().pack());
        state.leanings.loaded(chunk.getPos().pack());
    }

    private GlebeState(Saved saved, List<Leanings.Saved> leaned)
    {
        glebe = Glebe.restore(saved.nextPlanting(), saved.nextLineage(), saved.lineages(), saved.plantings(), saved.cells(), saved.hedges(),
                saved.odd());
        glebe.watch(this::noteTemper);
        for (var planting : glebe.plantings())
            for (long position : planting.cells())
                noteTemper(position);
        saved.owners().forEach((lineage, owner) ->
        {
            try
            {
                int id = Integer.parseInt(lineage);
                if (glebe.lineage(id) != null)
                    owners.put(id, owner);
            }
            catch (NumberFormatException ignored)
            {
            }
        });
        for (int i = 0; i < Math.min(saved.trellisAt().size(), saved.trellisOwners().size()); i++)
            trellises.put((long) saved.trellisAt().get(i), saved.trellisOwners().get(i));
        for (int i = 0; i < Math.min(saved.widenedAt().size(), saved.widenedTo().size()); i++)
        {
            if (trellises.containsKey((long) saved.widenedAt().get(i)))
                widened.put((long) saved.widenedAt().get(i), saved.widenedTo().get(i));
        }
        poured.addAll(saved.poured());
        for (var larder : saved.larders())
            larders.put(larder.at(), new TrunkStorage(this, larder.holds()));
        bowers.restore(saved.bowers().stream().filter(bower -> trellises.containsKey(bower.at())).toList());
        leanings.restore(leaned);
        // What was still to be laid when it was saved is laid from the model as it stands, so blocks and cells agree again
        for (long position : saved.unlaid())
            pending.add(reconciling(position));
        for (long position : glebe.shutBlooms())
            pending.add(reconciling(position));
    }

    private Saved save()
    {
        var savedOwners = new java.util.HashMap<String, UUID>();
        owners.forEach((lineage, owner) -> savedOwners.put(Integer.toString(lineage), owner));
        var at = new java.util.ArrayList<Long>(trellises.size());
        var by = new java.util.ArrayList<UUID>(trellises.size());
        for (var entry : trellises.long2ObjectEntrySet())
        {
            at.add(entry.getLongKey());
            by.add(entry.getValue());
        }
        var widenedAt = new java.util.ArrayList<Long>(widened.size());
        var widenedTo = new java.util.ArrayList<UUID>(widened.size());
        for (var entry : widened.long2ObjectEntrySet())
        {
            widenedAt.add(entry.getLongKey());
            widenedTo.add(entry.getValue());
        }
        var savedLarders = new java.util.ArrayList<SavedLarder>(larders.size());
        for (var entry : larders.long2ObjectEntrySet())
        {
            if (!entry.getValue().holds().isEmpty())
                savedLarders.add(new SavedLarder(entry.getLongKey(), entry.getValue().holds()));
        }
        var unlaid = new java.util.ArrayList<Long>(pending.size());
        for (var change : pending)
            unlaid.add(change.position());
        for (var chunk : parked.values())
            unlaid.addAll(chunk);
        return new Saved(glebe.nextPlanting(), glebe.nextLineage(), glebe.savedLineages(), glebe.savedPlantings(), glebe.savedCells(), savedOwners, at, by,
                unlaid, glebe.hedges(), List.copyOf(poured), widenedAt, widenedTo, glebe.savedOdd(), savedLarders, bowers.save());
    }

    public static GlebeState get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Glebes grow anywhere but the dungeons and the Daedalus, the Underway lying under it. */
    public static boolean growsIn(ServerLevel level)
    {
        return level.dimension() != VoidDungeons.WORLD_KEY && level.dimension() != VoidDaedalus.WORLD_KEY;
    }

    /** What this level's Void-fed glebes draw to grow. */
    GlebeVoidDraw voidDraw()
    {
        return voidDraw;
    }

    /** The spot the bowing garden nearest a place bows to, or null with none. */
    public @Nullable BlockPos bowsTo(BlockPos near)
    {
        var spot = leanings.nearest(near.asLong());
        return spot == null ? null : BlockPos.of(spot);
    }

    /** Has the garden nearest a place bow so many steps and stay so, for review. */
    public void holdBowed(BlockPos near, int step)
    {
        leanings.hold(near.asLong(), step);
        setDirty();
    }

    /** Has the garden nearest a place bow from upright of its own accord, as if it had been about to for so many ticks. */
    public void freeBowed(ServerLevel level, BlockPos near, long ago)
    {
        leanings.free(near.asLong(), level.getGameTime(), ago);
        setDirty();
    }

    /**
     * A garden that has bowed as far as it goes.
     *
     * @param ripe    how many ripe cells of it show Teeming
     * @param strains the strain of each of its three ripest lineages, the ripest first
     */
    public record Ready(BlockPos spot, int ripe, List<Genome> strains)
    {
    }

    /** Every garden some of whose strains show Teeming, as it stood a moment ago. */
    public List<TeemingGarden> teemingGardens()
    {
        return gardens;
    }

    /** The gardens that may bud. */
    public List<Ready> gardensReady(ServerLevel level)
    {
        return leanings.bowed(level.getGameTime()).stream().map(bowed -> new Ready(BlockPos.of(bowed.spot()),
                bowed.garden().teeming().stream().mapToInt(planting -> glebe.ripe(planting.id()).length).sum(), strains(bowed.garden()))).toList();
    }

    /** The strains of the garden that bows to a spot, as {@link Ready#strains}, or none where none does. */
    public List<Genome> strainsAt(BlockPos spot)
    {
        var garden = leanings.bowingTo(spot.asLong());
        return garden == null ? List.of() : strains(garden);
    }

    /** Whoever planted what shows Teeming in the garden that bows to a spot. */
    public java.util.Set<UUID> plantersAt(BlockPos spot)
    {
        var garden = leanings.bowingTo(spot.asLong());
        return garden == null ? java.util.Set.of() : garden.lineages().stream().map(this::ownerOf).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    }

    private List<Genome> strains(TeemingGarden garden)
    {
        var ripest = new Int2ObjectOpenHashMap<Glebe.Planting>();
        var ripe = new Int2ObjectOpenHashMap<Integer>();
        for (var planting : garden.teeming())
        {
            int cells = glebe.ripe(planting.id()).length;
            if (cells == 0)
                continue;
            var best = ripest.get(planting.lineage());
            if (best == null || glebe.ripe(best.id()).length < cells)
                ripest.put(planting.lineage(), planting);
            ripe.merge(planting.lineage(), Integer.valueOf(cells), Integer::sum);
        }
        return ripest.values().stream().sorted(java.util.Comparator.comparing((Glebe.Planting planting) -> -ripe.get(planting.lineage())).thenComparing(Glebe.Planting::id))
                .limit(Leanings.READY).map(Glebe.Planting::genome).toList();
    }

    /** Beats every cell showing Teeming down to a sprout in the garden that bows to a spot. */
    public void setBackTeeming(ServerLevel level, BlockPos spot)
    {
        var garden = leanings.bowingTo(spot.asLong());
        if (garden == null)
            return;
        for (var planting : garden.teeming())
            for (long cell : planting.cells())
                hew(level, BlockPos.of(cell));
    }

    /** What stands as a bower round this level's Trellises. */
    public Bowers bowers()
    {
        return bowers;
    }

    /** Whether the cell at the position is fed as its next step would find it, or null when no cell stands there. */
    public @Nullable Boolean fedAt(ServerLevel level, BlockPos pos)
    {
        var cell = glebe.cell(pos.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        if (planting == null)
            return null;
        // A parasite beside a host feeds on it, as its step would
        var ground = new LevelGlebeGround(level, this);
        return glebe.hasHost(pos.asLong(), ground) || glebe.fed(pos.asLong(), planting, ground);
    }

    /** Which habit of its side lends the cell at the position its feed, or null when the place itself feeds it or nothing does. */
    public GlebeStoreys.@Nullable Lender lenderAt(ServerLevel level, BlockPos pos)
    {
        return glebe.lender(pos.asLong(), new LevelGlebeGround(level, this));
    }

    /** Whether a creeper of its side binds the cell at the position to its ground. */
    public boolean boundAt(ServerLevel level, BlockPos pos)
    {
        return glebe.bound(pos.asLong(), new LevelGlebeGround(level, this));
    }

    /** Whether two planters are one side: the same one, or mates of one covenant. What nobody planted is on nobody's side. */
    boolean sides(ServerLevel level, @Nullable UUID owner, @Nullable UUID other)
    {
        return owner != null && other != null && Covenants.allied(level.getServer(), owner, other);
    }

    /** Whether an Armed cell at the position leaves the head to another near it, or null when none past sprouting stands there. */
    public @Nullable Boolean leavesHeadAt(ServerLevel level, BlockPos pos)
    {
        return glebe.leavesHead(pos.asLong(), new LevelGlebeGround(level, this));
    }

    public Glebe glebe()
    {
        return glebe;
    }

    /**
     * How many ripe cells of strains living on this feed stand within a radius of a point, as a fissure counts the Seep-fed glebe drawing on its seep.
     * A level glebes never grow in has none, and no saved data is made for it.
     */
    public static int ripeCellsFedOn(ServerLevel level, Allele feed, BlockPos centre, float radius)
    {
        if (!growsIn(level) || !(radius > 0))
            return 0;
        var glebe = get(level).glebe;
        double reachSq = (double) radius * radius;
        int count = 0;
        for (var planting : glebe.plantings())
        {
            if (planting.genome().expressed(Locus.FEED) != feed)
                continue;
            for (long position : planting.cells())
            {
                double dx = BlockPos.getX(position) - centre.getX();
                double dy = BlockPos.getY(position) - centre.getY();
                double dz = BlockPos.getZ(position) - centre.getZ();
                if (dx * dx + dy * dy + dz * dz > reachSq)
                    continue;
                var cell = glebe.cell(position);
                if (cell != null && cell.stage() == Glebe.Stage.RIPE)
                    count++;
            }
        }
        return count;
    }

    /**
     * Whether a ripe cell stands within a radius of a point, fed where it grows, of a strain that doesn't live on seep, as a Crystal Cradle among a
     * glebe looks for one to teach its crystal Verdant. A level glebes never grow in has none.
     */
    public static boolean ripeAndFedNear(ServerLevel level, BlockPos centre, float radius)
    {
        return ripeNear(level, centre, radius, feed -> feed != Allele.SEEP);
    }

    /** Whether a ripe, fed cell of a Seep-fed strain stands within the radius, which fouls a cradle's crystal. */
    public static boolean seepRipeNear(ServerLevel level, BlockPos centre, float radius)
    {
        return ripeNear(level, centre, radius, feed -> feed == Allele.SEEP);
    }

    private static boolean ripeNear(ServerLevel level, BlockPos centre, float radius, java.util.function.Predicate<Allele> feeds)
    {
        if (!growsIn(level) || !(radius > 0))
            return false;
        var state = get(level);
        var ground = new LevelGlebeGround(level, state);
        double reachSq = (double) radius * radius;
        for (var planting : state.glebe.plantings())
        {
            var feed = planting.genome().expressed(Locus.FEED);
            if (!feeds.test(feed))
                continue;
            for (long position : planting.cells())
            {
                double dx = BlockPos.getX(position) - centre.getX();
                double dy = BlockPos.getY(position) - centre.getY();
                double dz = BlockPos.getZ(position) - centre.getZ();
                if (dx * dx + dy * dy + dz * dz > reachSq)
                    continue;
                var cell = state.glebe.cell(position);
                if (cell != null && cell.stage() == Glebe.Stage.RIPE && (state.glebe.hasHost(position, ground) || state.glebe.fed(position, planting, ground)))
                    return true;
            }
        }
        return false;
    }

    public @Nullable UUID ownerOf(int lineage)
    {
        return owners.get(lineage);
    }

    /** The strains a player planted that still stand here, their sports aside. */
    public List<Genome> plantedBy(UUID player)
    {
        var strains = new java.util.ArrayList<Genome>();
        for (var entry : owners.int2ObjectEntrySet())
        {
            var founder = entry.getValue().equals(player) ? glebe.founder(entry.getIntKey()) : null;
            if (founder != null)
                strains.add(founder.genome());
        }
        return strains;
    }

    /** Founds a planting, its first cell laid at once. */
    public Glebe.Planting plant(ServerLevel level, Genome genome, BlockPos pos, @Nullable UUID owner)
    {
        var planting = glebe.plant(genome, pos.asLong(), (LevelGlebeGround.dormant(level, pos) ? genome.dormant() : genome).reach());
        if (owner != null)
            owners.put(planting.lineage(), owner);
        schedule.add(planting.id(), level.getGameTime());
        var cell = GlebeContent.cellState(level, pos, genome, Glebe.Stage.SPROUT);
        if (cell != null)
            level.setBlock(pos, cell, Block.UPDATE_ALL);
        if (genome.expressed(Locus.HABIT) == Allele.CANOPY)
            standTrunk(level, pos, genome);
        setDirty();
        return planting;
    }

    /** Sows another cell of a planting, its block laid at once; null if the glebe refused it, see {@link Glebe#sow}. */
    public Glebe.@Nullable Planting sow(ServerLevel level, int planting, BlockPos pos)
    {
        var sown = glebe.sow(planting, pos.asLong());
        if (sown == null)
            return null;
        var cell = GlebeContent.cellState(level, pos, sown.genome(), Glebe.Stage.SPROUT);
        if (cell != null)
            level.setBlock(pos, cell, Block.UPDATE_ALL);
        if (sown.genome().expressed(Locus.HABIT) == Allele.CANOPY)
            standTrunk(level, pos, sown.genome());
        setDirty();
        return sown;
    }

    /** Whether a strain could take the position as its own planter's: a place a glebe of its habit holds, fed by itself or by the strains of their side there. */
    public boolean mayHold(ServerLevel level, BlockPos pos, Genome genome, @Nullable UUID owner)
    {
        return LevelGlebeGround.holds(level, this, pos.asLong(), genome.expressed(Locus.HABIT), owner)
               && glebe.wouldFeed(pos.asLong(), genome, lineage -> sides(level, owner, ownerOf(lineage)), new LevelGlebeGround(level, this));
    }

    /** Whether the glebe's ground at the position meets the feed, by its own measures. */
    public boolean groundFed(ServerLevel level, BlockPos pos, Allele feed)
    {
        return new LevelGlebeGround(level, this).fed(pos.asLong(), feed);
    }

    /** Whether a glebe of the habit could hold the position for its planter. */
    public boolean holds(ServerLevel level, BlockPos pos, Allele habit, @Nullable UUID owner)
    {
        return LevelGlebeGround.holds(level, this, pos.asLong(), habit, owner);
    }

    /** Stands a canopy's trunk in the air under its first cell, down to the ground it hangs over. */
    private static void standTrunk(ServerLevel level, BlockPos canopy, Genome genome)
    {
        var trunk = GlebeContent.GLEBE_TRUNK.defaultBlockState()
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(genome.expressed(Locus.FEED)));
        var at = canopy.below();
        for (int depth = 0; depth < LevelGlebeGround.CANOPY_HEIGHT - 1; depth++, at = at.below())
        {
            var here = level.getBlockState(at);
            if (!here.isAir() && !(here.canBeReplaced() && here.getFluidState().isEmpty()))
                break;
            // Grass or a flower under the canopy gives way to the trunk, dropping what it would when broken
            if (!here.isAir())
                level.destroyBlock(at, true);
            level.setBlock(at, GlebeCellBlock.withUndergrowth(trunk.setValue(GlebeTrunkBlock.TOP, depth == 0), level, at), Block.UPDATE_ALL);
        }
    }

    /** Takes up the trunk under a canopy cell that went, so none stands holding up nothing. */
    static void fellTrunk(ServerLevel level, BlockPos canopy)
    {
        var at = canopy.below();
        for (int depth = 0; depth < LevelGlebeGround.CANOPY_HEIGHT - 1 && level.getBlockState(at).is(GlebeContent.GLEBE_TRUNK); depth++, at = at.below())
            level.removeBlock(at, false);
    }

    /** Notes a creature's death, which feeds Carrion cells near it a while. */
    public void died(ServerLevel level, BlockPos pos)
    {
        deaths.addLast(new Death(pos.immutable(), level.getGameTime()));
        while (deaths.size() > MAX_DEATHS)
            deaths.removeFirst();
        // Only Carrion strains feed on it, so only their cells near it look again
        for (var planting : glebe.plantings())
        {
            if (planting.genome().expressed(Locus.FEED) != Allele.CARRION)
                continue;
            for (long cell : planting.cells())
            {
                if (Math.abs(BlockPos.getX(cell) - pos.getX()) <= GlebeBalance.CARRION_REACH
                    && Math.abs(BlockPos.getY(cell) - pos.getY()) <= GlebeBalance.CARRION_REACH
                    && Math.abs(BlockPos.getZ(cell) - pos.getZ()) <= GlebeBalance.CARRION_REACH)
                    glebe.wake(cell);
            }
        }
    }

    /** Notes that something befell a cell, which presses on the sports thrown there once it is marked deep enough; nothing where no cell stands. */
    void mark(ServerLevel level, BlockPos pos, Pressure pressure, double by)
    {
        if (glebe.cell(pos.asLong()) != null && marks.deepen(pressure, pos.asLong(), by, level.getGameTime()))
            glebe.wake(pos.asLong());
    }

    /** Marks the cells a creature died on: those round its feet, and those of a root under them. */
    void fell(ServerLevel level, BlockPos pos)
    {
        for (var near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 0, 1)))
            mark(level, near, Pressure.LITTER, GlebeBalance.LITTER_DEATH);
    }

    /** Whether what befell the position presses on what grows there still. */
    boolean marked(long position, Pressure pressure, long now)
    {
        return marks.presses(pressure, position, now);
    }

    /** What the place asks of the strain growing at the position, see {@link Glebe#pressures}. */
    public List<Pressure> pressures(ServerLevel level, BlockPos pos)
    {
        return glebe.pressures(pos.asLong(), new LevelGlebeGround(level, this));
    }

    /** Whether a creature died near the position lately. */
    boolean carrionNear(BlockPos pos, long now)
    {
        long reach = (long) GlebeBalance.CARRION_REACH * GlebeBalance.CARRION_REACH;
        deaths.removeIf(death -> now - death.time > GlebeBalance.CARRION_TICKS);
        for (var death : deaths)
        {
            if (death.pos.distSqr(pos) <= reach)
                return true;
        }
        return false;
    }

    /**
     * Pours black blood on a Blood-fed strain's cell, feeding every such glebe near it a while. False when another strain stands there, or this very spot
     * was poured on so lately that the bottle would be wasted.
     */
    public boolean pour(ServerLevel level, BlockPos pos)
    {
        var cell = glebe.cell(pos.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        long now = level.getGameTime();
        if (planting == null || planting.genome().expressed(Locus.FEED) != Allele.BLOOD || poured.stream().anyMatch(blood ->
                blood.until() - now > GlebeBalance.BLOOD_TICKS / 2 && blood.at().distSqr(pos) <= GlebeBalance.BLOOD_REACH * GlebeBalance.BLOOD_REACH / 4D))
            return false;
        poured.removeIf(blood -> blood.until() <= now);
        poured.add(new Poured(pos.immutable(), now + GlebeBalance.BLOOD_TICKS));
        for (var fed : glebe.plantings())
        {
            if (fed.genome().expressed(Locus.FEED) != Allele.BLOOD)
                continue;
            for (long position : fed.cells())
            {
                if (BlockPos.of(position).distSqr(pos) <= GlebeBalance.BLOOD_REACH * GlebeBalance.BLOOD_REACH)
                    glebe.wake(position);
            }
        }
        setDirty();
        return true;
    }

    /** Whether black blood poured near the position still feeds it. */
    boolean pouredNear(BlockPos pos, long now)
    {
        for (var blood : poured)
        {
            if (blood.until() > now && blood.at().distSqr(pos) <= GlebeBalance.BLOOD_REACH * GlebeBalance.BLOOD_REACH)
                return true;
        }
        return false;
    }

    /**
     * What the trunk at a position holds of its canopy's bearing, whichever of its segments stands there, or null where none stands up a canopy cell. One
     * that never held any is made empty.
     */
    @Nullable TrunkStorage larder(ServerLevel level, BlockPos trunk)
    {
        var at = trunk;
        for (int up = 1; up < LevelGlebeGround.CANOPY_HEIGHT && level.getBlockState(at).is(GlebeContent.GLEBE_TRUNK); up++)
            at = at.above();
        return at != trunk && level.getBlockState(at).is(GlebeContent.GLEBE_CANOPY) ? larders.computeIfAbsent(at.asLong(), any -> new TrunkStorage(this, TrunkLarder.EMPTY)) : null;
    }

    /** What the trunk a position is of holds, or null for one that gathers nothing and holds nothing. */
    public @Nullable TrunkLarder larderAt(ServerLevel level, BlockPos trunk)
    {
        var larder = larder(level, trunk);
        if (larder == null)
            return null;
        var at = trunk;
        while (level.getBlockState(at).is(GlebeContent.GLEBE_TRUNK))
            at = at.above();
        var cell = glebe.cell(at.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        return !larder.holds().isEmpty() || planting != null && Harmony.LARDER_TRUNK.in(planting.genome()) != null ? larder.holds() : null;
    }

    /** Empties the trunk that stood under a canopy cell, handing over what it held. */
    TrunkLarder clearLarder(BlockPos canopy)
    {
        var larder = larders.remove(canopy.asLong());
        if (larder == null)
            return TrunkLarder.EMPTY;
        setDirty();
        return larder.holds();
    }

    /** The cell a bottle held to one taps: the ripe one whose sap comes up there, where the strain's all does, or the cell itself. */
    BlockPos tappedAt(BlockPos pos)
    {
        var cell = glebe.cell(pos.asLong());
        if (cell == null || glebe.tapOf(cell.planting()) != pos.asLong())
            return pos;
        long tapped = glebe.tapped(cell.planting());
        return tapped == Glebe.NOWHERE ? pos : BlockPos.of(tapped);
    }

    /** Takes a ripe cell's yield, setting its block back to grown at once; false when no ripe cell stands there. */
    public boolean harvest(ServerLevel level, BlockPos pos)
    {
        return apply(level, glebe.harvest(pos.asLong()));
    }

    /** Spends an Armed strain's head as it strikes, setting its block back to grown at once; false when none stands there. */
    boolean strike(ServerLevel level, BlockPos pos)
    {
        return apply(level, glebe.strike(pos.asLong()));
    }

    /** Beats a cell down to a sprout, setting its block back at once; false when nothing past sprouting stands there. */
    public boolean hew(ServerLevel level, BlockPos pos)
    {
        return apply(level, glebe.hew(pos.asLong()));
    }

    /** Draws a standing head or bloom as a great plant's or not, since its clump may have grown or lost cells after it ripened. */
    static void showGreat(ServerLevel level, BlockPos head, boolean great)
    {
        var state = level.getBlockState(head);
        if (!GlebeContent.isCell(state) || GlebeCellBlock.yieldOf(state) != Allele.ARMED && GlebeCellBlock.yieldOf(state) != Allele.ESSENCE)
            return;
        int shown = GlebeCellBlock.yieldValue(GlebeCellBlock.yieldOf(state), great);
        if (state.getValue(GlebeCellBlock.YIELD) != shown)
            level.setBlock(head, state.setValue(GlebeCellBlock.YIELD, shown), Block.UPDATE_CLIENTS);
    }

    /** Ripens a spent head again at once, fed by the foe it devoured; false when it can't. */
    boolean feast(ServerLevel level, BlockPos pos)
    {
        return apply(level, glebe.feast(pos.asLong(), new LevelGlebeGround(level, this)));
    }

    /**
     * Brings an unripe cell on to its next stage at once, as an offering does, or a grown Armed one half of the way to ripe; false when nothing there
     * would come on.
     */
    public boolean quicken(ServerLevel level, BlockPos pos)
    {
        return apply(level, glebe.quicken(pos.asLong(), new LevelGlebeGround(level, this)));
    }

    /** Whether an offering would bring the cell here on. */
    public boolean quickens(ServerLevel level, BlockPos pos)
    {
        return glebe.quickens(pos.asLong(), new LevelGlebeGround(level, this));
    }

    private boolean apply(ServerLevel level, Glebe.@Nullable Change change)
    {
        if (change == null)
            return false;
        place(level, change);
        schedule.add(change.planting(), level.getGameTime());
        setDirty();
        return true;
    }

    /**
     * Whether a glebe holds a column against a breach's flesh taking it: the topmost cell in it rolls the flesh's rivalry against its own, and a cell the
     * flesh takes is forgotten, its block left to the flesh. A column no cell holds is taken.
     */
    public boolean holdsAgainstFlesh(ServerLevel level, int x, int bottom, int top, int z)
    {
        if (glebe.isEmpty())
            return false;
        for (int y = top + 1; y >= bottom; y--)
        {
            long position = BlockPos.asLong(x, y, z);
            if (glebe.cell(position) == null)
                continue;
            double odds = glebe.invadeOdds(position, Genome.BREACH_FLESH, new LevelGlebeGround(level, this));
            if (random.nextDouble() >= odds)
                return true;
            glebe.remove(position);
            setDirty();
            return false;
        }
        return false;
    }

    /**
     * Whether a cell gives way to something growing over it from outside every glebe, by its rivalry against that one's as between two strains. One that does
     * is forgotten, its block left to what took it. A strain that is itself among those given never holds.
     */
    public boolean yieldsTo(ServerLevel level, BlockPos pos, Genome invader, List<Genome> own)
    {
        long position = pos.asLong();
        var cell = glebe.cell(position);
        if (cell == null)
            return true;
        if (!own.contains(glebe.planting(cell.planting()).genome()) && random.nextDouble() >= glebe.invadeOdds(position, invader, new LevelGlebeGround(level, this)))
            return false;
        glebe.remove(position);
        forgetGoneLineages();
        setDirty();
        return true;
    }

    /** Forgets a cell whose block went, and looks again round it. A ripe one cut away leaves its mark on the ground. */
    public void lost(ServerLevel level, BlockPos pos)
    {
        var cell = glebe.cell(pos.asLong());
        if (cell == null)
            return;
        if (cell.stage() == Glebe.Stage.RIPE)
            mark(level, pos, Pressure.BLADE, 1);
        glebe.remove(pos.asLong());
        forgetGoneLineages();
        setDirty();
    }

    /** Raises a hedge cross between a planting and a neighbour now and then, one standing at a time, and forgets one whose block is gone. */
    private void hedge(ServerLevel level, int id, LevelGlebeGround ground)
    {
        var standing = glebe.hedgeOf(id);
        if (standing == null)
            stand(level, glebe.hedge(id, ground, random));
        else if (level.isLoaded(BlockPos.of(standing.position())) && !level.getBlockState(BlockPos.of(standing.position())).is(GlebeContent.HEDGE_CROSS))
            glebe.clearHedge(standing.position());
    }

    /** Raises a hedge cross at once between a planting and one it meets at a Trellis, or else the first neighbour it can, for review; null when it borders none. */
    @Nullable BlockPos hedgeNow(ServerLevel level, int id)
    {
        var ground = new LevelGlebeGround(level, this);
        var hedge = glebe.trained(id, ground.trellises(), ground, random);
        if (hedge == null)
            hedge = glebe.hedge(id, 0, ground, random);
        stand(level, hedge);
        return hedge == null ? null : BlockPos.of(hedge.position());
    }

    /**
     * Throws a sport at once at a cell, for review: the one a pressure asks for as though it held there, or for none the first the place asks for, if it asks
     * for any, else one of chance. Null when no cell stands there or the strain already shows what the pressure asks for.
     */
    Glebe.@Nullable Planting sportNow(ServerLevel level, BlockPos pos, @Nullable Pressure pressure)
    {
        var ground = new LevelGlebeGround(level, this);
        var cell = glebe.cell(pos.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        if (planting == null || pressure != null && pressure.asks(planting.genome()) == null)
            return null;
        var asked = glebe.pressures(pos.asLong(), ground);
        var changes = new java.util.ArrayList<Glebe.Change>();
        glebe.sport(planting, pos.asLong(), pressure != null || asked.isEmpty() ? pressure : asked.getFirst(), ground, random, changes);
        enqueue(changes, level.getGameTime());
        setDirty();
        var thrown = glebe.planting(glebe.cell(pos.asLong()).planting());
        return thrown == planting ? null : thrown;
    }

    private void stand(ServerLevel level, Glebe.@Nullable Hedge hedge)
    {
        if (hedge == null)
            return;
        level.setBlock(BlockPos.of(hedge.position()), HedgeCrossBlock.between(glebe.planting(hedge.mother()).genome(), glebe.planting(hedge.father()).genome()),
                Block.UPDATE_ALL);
        setDirty();
    }

    /** The cross a hedge cross standing here carries, or null when the glebe knows of none. */
    public @Nullable Genome crossAt(BlockPos pos)
    {
        var hedge = glebe.hedgeAt(pos.asLong());
        return hedge == null ? null : hedge.genome();
    }

    /** Forgets a hedge cross whose block went, freeing its ground. */
    void hedgeGone(BlockPos pos)
    {
        if (glebe.clearHedge(pos.asLong()) != null)
            setDirty();
    }

    public void wake(BlockPos pos)
    {
        glebe.wake(pos.asLong());
    }

    public void setTrellis(BlockPos pos, UUID owner)
    {
        trellises.put(pos.asLong(), owner);
        widened.remove(pos.asLong());
        bowers.forget(pos);
        wakeAround(pos);
        setDirty();
    }

    public void removeTrellis(BlockPos pos)
    {
        widened.remove(pos.asLong());
        bowers.forget(pos);
        if (trellises.remove(pos.asLong()) != null)
            setDirty();
    }

    /** The covenant the Trellis at the position was widened to, or null while it serves its setter alone. */
    public @Nullable UUID trellisWidenedTo(BlockPos pos)
    {
        return widened.get(pos.asLong());
    }

    /** Widens the Trellis at the position to a covenant, or keeps it for its setter alone when given none. */
    public void widenTrellis(BlockPos pos, @Nullable UUID covenant)
    {
        if (!trellises.containsKey(pos.asLong()))
            return;
        if (covenant == null)
            widened.remove(pos.asLong());
        else
        {
            widened.put(pos.asLong(), covenant);
            wakeAround(pos);
        }
        bowers.trellisesChanged();
        setDirty();
    }

    /** Looks again at the borders of whoever left a covenant, which rested against their mates' while they were in it. */
    static void parted(MinecraftServer server, CovenantBook.Parting parting)
    {
        for (var level : server.getAllLevels())
        {
            if (!growsIn(level))
                continue;
            var state = get(level);
            for (var entry : state.owners.int2ObjectEntrySet())
            {
                if (parting.left().contains(entry.getValue()))
                    state.glebe.wakeLineage(entry.getIntKey());
            }
        }
    }

    /** Who set the Trellis at the position, or null when none stands there. */
    public @Nullable UUID trellisOwner(BlockPos pos)
    {
        return trellises.get(pos.asLong());
    }

    /** Whether a Trellis the owner set, or one a covenant mate widened to them, stands within its reach of the position. */
    public boolean trellisNear(ServerLevel level, long position, @Nullable UUID owner)
    {
        if (owner == null || trellises.isEmpty())
            return false;
        int x = BlockPos.getX(position);
        int y = BlockPos.getY(position);
        int z = BlockPos.getZ(position);
        int reach = GlebeBalance.TRELLIS_REACH;
        for (var entry : trellises.long2ObjectEntrySet())
        {
            long at = entry.getLongKey();
            if (Math.abs(BlockPos.getX(at) - x) > reach || Math.abs(BlockPos.getY(at) - y) > reach || Math.abs(BlockPos.getZ(at) - z) > reach)
                continue;
            if (Widening.reaches(level.getServer(), owner, entry.getValue(), widened.get(at)) && standsAt(level, at))
                return true;
        }
        return false;
    }

    long[] trellises()
    {
        return trellises.isEmpty() ? GlebeGround.NO_TRELLISES : trellises.keySet().toLongArray();
    }

    /** Whether the Trellis there still stands and serves the owner. */
    boolean trellisServes(ServerLevel level, long at, @Nullable UUID owner)
    {
        var setter = trellises.get(at);
        return owner != null && setter != null && Widening.reaches(level.getServer(), owner, setter, widened.get(at)) && standsAt(level, at);
    }

    /** Whether strains meet at the Trellis whose hedge crosses are trained to it. */
    public boolean trainsAt(ServerLevel level, BlockPos pos)
    {
        return trellises.containsKey(pos.asLong()) && glebe.meet(pos.asLong(), new LevelGlebeGround(level, this));
    }

    private static boolean standsAt(ServerLevel level, long at)
    {
        var pos = BlockPos.of(at);
        return !level.isLoaded(pos) || level.getBlockState(pos).is(GlebeContent.TRELLIS);
    }

    private void wakeAround(BlockPos pos)
    {
        int reach = GlebeBalance.TRELLIS_REACH + 1;
        for (var planting : glebe.plantings())
        {
            for (long cell : planting.cells())
            {
                if (Math.abs(BlockPos.getX(cell) - pos.getX()) <= reach && Math.abs(BlockPos.getY(cell) - pos.getY()) <= reach
                        && Math.abs(BlockPos.getZ(cell) - pos.getZ()) <= reach)
                    glebe.wake(cell);
            }
        }
    }

    public void tick(ServerLevel level)
    {
        long now = level.getGameTime();
        gatherTillages(level, now);
        bowers.tick(level, this, trellises.keySet());
        lookOverGardens(level, now);
        tempers.tell(level);
        if (GardenWatch.tick(level, leanings, now))
            setDirty();
        if (glebe.isEmpty() && pending.isEmpty() && parked.isEmpty())
            return;
        if (!parked.isEmpty() && now % 20 == 0)
            unpark(level);
        if (!scheduled)
        {
            scheduled = true;
            for (var planting : glebe.plantings())
            {
                schedule.add(planting.id(), now - random.nextInt(GlebeBalance.STEP_TICKS));
                // One that ripened before its planter's Herbal told of it
                if (glebe.ripe(planting.id()).length > 0)
                    ripened(level, planting.id(), planting.lineage(), planting.genome());
            }
        }

        if (now % MARKS_FADE_EVERY == 0)
            marks.fade(now);
        voidDraw.tick(level, glebe);
        GlebeStrikes.tick(level, this);
        GlebeHarmonies.tick(level, this);
        int budget = lay(level, GlebeBalance.CHANGES_PER_TICK);
        if (!pending.isEmpty())
            return;

        var ground = new LevelGlebeGround(level, this);
        boolean stepped = false;
        for (int id : schedule.take(now, glebe::cost))
        {
            var planting = glebe.planting(id);
            if (planting == null)
            {
                schedule.remove(id);
                continue;
            }
            if (!ticking(level, planting))
                continue;
            enqueue(glebe.step(id, ground, random), now);
            var wanting = GlebeYields.pour(level, this, planting, ground).wanting();
            var filling = GlebeHarmonies.larder(level, this, planting, ground);
            voidDraw.refresh(level, glebe, planting, ground, filling.isEmpty() ? wanting : filling);
            GlebeTempers.puff(level, this, planting, ground);
            hedge(level, id, ground);
            for (long cell : glebe.reclaimers(id, ground, random::nextDouble))
                reclaiming.add(cell);
            GlebeYields.tend(level, this, planting, ground);
            stepped = true;
        }
        if (stepped)
        {
            gatherTillages(level, now);
            forgetGoneLineages();
            setDirty();
        }
        GlebeReclaiming.drain(reclaiming, lay(level, budget), cell -> GlebeReclaiming.reclaim(level, this, cell));
    }

    private void gatherTillages(ServerLevel level, long now)
    {
        for (var tilled : glebe.tilled())
        {
            if (tilled.tilling() == Glebe.Tilling.RIPENED)
                ripened(level, tilled.planting(), tilled.lineage(), tilled.strain());
            var kept = tillages.computeIfAbsent(tilled.lineage(), any -> new ArrayDeque<>());
            kept.addLast(new Tillage(tilled, now, ++lastTillage));
            while (kept.size() > GlebeBalance.TILLAGES_KEPT || kept.peekFirst().time() < now - GlebeBalance.TILLAGE_TICKS)
                kept.removeFirst();
        }
        if (now % GlebeBalance.STEP_TICKS == 0)
            tillages.values().removeIf(kept -> kept.isEmpty() || kept.peekLast().time() < now - GlebeBalance.TILLAGE_TICKS);
    }

    /** Tells a planting's planter that it ripened, the first time it does, even if its kin took the cell since. */
    private void ripened(ServerLevel level, int planting, int lineage, Genome strain)
    {
        var owner = ripened.add(planting) ? ownerOf(lineage) : null;
        if (owner != null)
            Herbals.ripened(level.getServer(), owner, strain);
    }

    /** The first thing that befell a lineage after the tillage of that number, within the last {@link GlebeBalance#TILLAGE_TICKS}, or null. */
    public @Nullable Tillage tillageAfter(int lineage, long after, long now)
    {
        var kept = tillages.get(lineage);
        if (kept == null)
            return null;
        for (var tillage : kept)
        {
            if (tillage.number() > after && tillage.time() >= now - GlebeBalance.TILLAGE_TICKS)
                return tillage;
        }
        return null;
    }

    /**
     * The number the last thing to befall a lineage has or will be given, those still waiting to be gathered included, so a watcher starting now answers
     * only what comes after.
     */
    public long lastTillage()
    {
        return lastTillage + glebe.tilledPending();
    }

    /** Steps every planting at once, ignoring the clock and the budget, for review. */
    public int grow(ServerLevel level, int steps)
    {
        return grow(level, steps, planting -> true);
    }

    /** Steps the plantings of these ids at once, for review. */
    public int grow(ServerLevel level, int steps, IntPredicate which)
    {
        var ground = new LevelGlebeGround(level, this);
        int changed;
        voidDraw.probing(true);
        try
        {
            changed = growAtOnce(level, ground, steps, which);
        }
        finally
        {
            voidDraw.probing(false);
        }
        forgetGoneLineages();
        setDirty();
        return changed;
    }

    private int growAtOnce(ServerLevel level, LevelGlebeGround ground, int steps, IntPredicate which)
    {
        int changed = 0;
        for (int step = 0; step < steps; step++)
        {
            for (var planting : glebe.plantings())
            {
                if (!which.test(planting.id()) || glebe.planting(planting.id()) == null || !ticking(level, planting))
                    continue;
                var changes = glebe.step(planting.id(), ground, random);
                GlebeYields.pour(level, this, planting, ground);
                GlebeHarmonies.larder(level, this, planting, ground);
                GlebeTempers.puff(level, this, planting, ground);
                for (long cell : glebe.reclaimers(planting.id(), ground, random::nextDouble))
                    GlebeReclaiming.reclaim(level, this, cell);
                GlebeYields.tend(level, this, planting, ground);
                changed += changes.size();
                enqueue(changes, level.getGameTime());
                while (!pending.isEmpty())
                    place(level, pending.poll());
            }
        }
        return changed;
    }

    private static boolean ticking(ServerLevel level, Glebe.Planting planting)
    {
        var chunks = new LongOpenHashSet();
        for (long cell : planting.cells())
        {
            long chunk = ChunkPos.pack(BlockPos.getX(cell) >> 4, BlockPos.getZ(cell) >> 4);
            if (chunks.add(chunk) && !level.shouldTickBlocksAt(chunk))
                return false;
        }
        return true;
    }

    /** Lays queued changes until the budget is spent, parking those whose chunk is gone, and gives back what is left of the budget. */
    private int lay(ServerLevel level, int budget)
    {
        while (budget > 0 && !pending.isEmpty())
        {
            var change = pending.poll();
            if (!level.isLoaded(BlockPos.of(change.position())))
            {
                park(change.position());
                continue;
            }
            place(level, change);
            budget--;
        }
        return budget;
    }

    private void park(long position)
    {
        parked.computeIfAbsent(ChunkPos.pack(BlockPos.getX(position) >> 4, BlockPos.getZ(position) >> 4), chunk -> new LongOpenHashSet()).add(position);
        setDirty();
    }

    /** Queues again the parked changes of every chunk loaded once more. */
    private void unpark(ServerLevel level)
    {
        var chunks = parked.long2ObjectEntrySet().iterator();
        while (chunks.hasNext())
        {
            var entry = chunks.next();
            long chunk = entry.getLongKey();
            if (entry.getValue().isEmpty() || !level.isLoaded(BlockPos.of(entry.getValue().iterator().nextLong())))
                continue;
            for (long position : entry.getValue())
                pending.add(reconciling(position));
            chunks.remove();
        }
    }

    /** A change that lays a position as the model holds it now: its cell if one stands there, or bare ground if none does. */
    private Glebe.Change reconciling(long position)
    {
        var cell = glebe.cell(position);
        return new Glebe.Change(position, cell == null ? Glebe.NONE : cell.planting(), cell == null ? null : cell.stage());
    }

    private void place(ServerLevel level, Glebe.Change change)
    {
        var pos = BlockPos.of(change.position());
        if (!level.isLoaded(pos))
        {
            park(change.position());
            return;
        }
        var current = level.getBlockState(pos);
        boolean isCell = GlebeContent.isCell(current);
        var cell = glebe.cell(change.position());
        if (cell == null || change.planting() == Glebe.NONE)
        {
            if (isCell && cell == null)
                level.setBlock(pos, GlebeContent.emptyState(current), Block.UPDATE_ALL);
            return;
        }
        var planting = glebe.planting(cell.planting());
        if (planting == null)
            return;
        var state = GlebeContent.roomFor(planting.genome().expressed(Locus.HABIT), current)
                    ? GlebeContent.cellState(level, pos, planting.genome(), cell.stage(), glebe.great(change.position()), glebe.odd(change.position())) : null;
        if (state == null)
        {
            // Something was set here, or what held the cell went, since the glebe looked, so it gives the cell up
            glebe.remove(change.position());
            return;
        }
        // A flower or grass the cell grows over drops what it would when broken
        if (!isCell && !current.isAir() && current.canBeReplaced() && current.getFluidState().isEmpty())
            level.destroyBlock(pos, true);
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    /** Queues a step's changes, counting in any sport it budded off. */
    private void enqueue(List<Glebe.Change> changes, long now)
    {
        for (var change : changes)
        {
            if (change.planting() != Glebe.NONE && !schedule.contains(change.planting()) && glebe.planting(change.planting()) != null)
                schedule.add(change.planting(), now);
        }
        pending.addAll(changes);
    }

    private void forgetGoneLineages()
    {
        owners.keySet().removeIf(lineage -> glebe.lineage(lineage) == null);
    }

    private record Poured(BlockPos at, long until)
    {
        static final Codec<Poured> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Poured::at),
                Codec.LONG.fieldOf("until").forGetter(Poured::until)
        ).apply(instance, Poured::new));
    }

    private record SavedLarder(long at, TrunkLarder holds)
    {
        static final Codec<SavedLarder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("at").forGetter(SavedLarder::at),
                GlebeCodecs.LARDER.fieldOf("holds").forGetter(SavedLarder::holds)
        ).apply(instance, SavedLarder::new));
    }

    private record Death(BlockPos pos, long time)
    {
    }

    private static final int MAX_DEATHS = 256;
    /** How often marks faded away are forgotten, in ticks. */
    private static final int MARKS_FADE_EVERY = 1200;
}
