package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import net.voxelindustry.voidheart.common.content.conquest.muster.Demand;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The drum at the head of a line, which keeps all of it: what hangs on the rail and how far each has come. At its {@link Pace} it strikes, and the whole line goes on
 * by one beat. Its clients walk the rail for themselves and draw the line from what hangs where.
 */
public class ScoreDrumTile extends StationTile implements LineRun.Works, Daylit
{
    public static final  int   BEAT        = 20;
    public static final  int   SCORES      = 3;
    private static final int   WALK_EVERY  = 10;
    private static final int   ORDERED     = 60;
    private static final float DRUM_VOLUME = 0.7F;

    private final LineRun        run    = new LineRun();
    /** The place of the score whose turn is next. */
    private       int            turn;
    /** Works for nothing and starts bodies at this stage, for review. */
    private       boolean        free;
    private       HungBody.Stage starts = HungBody.Stage.HOOKS;
    private       int            daylight;

    /** Whatever a client makes heard and seen of a line at work, each tick. */
    public static Consumer<ScoreDrumTile> atWork = drum -> { };

    /** What the perches that hear of it ask for, each for as long as it goes on asking. */
    private final Map<BlockPos, Order> orders = new HashMap<>();

    private record Order(Demand demand, long until)
    {
    }

    private LinePath path = LinePath.NONE;
    /** On a client, the game time at which the last beat was heard of. */
    private long     heardAt = Long.MIN_VALUE / 2;
    /** On a client, what hung on the line before that beat, by number, and how many had been struck. */
    private Map<Integer, HungBody> before = Map.of();
    private long                   beatsBefore;

    public ScoreDrumTile(BlockPos pos, BlockState state)
    {
        super(FactoryContent.DRUM_TILE, pos, state);
    }

    public LineRun run()
    {
        return run;
    }

    public LinePath path()
    {
        return path;
    }

    public long heardAt()
    {
        return heardAt;
    }

    /** A body as it was before the last beat a client heard of, or as it is if it has only come up. */
    public HungBody before(HungBody body)
    {
        return before.getOrDefault(body.number(), body);
    }

    public long beatsBefore()
    {
        return beatsBefore;
    }

    @Override
    public ScoreDrumTile drum()
    {
        return this;
    }

    @Override
    public @Nullable HungBody hung()
    {
        return null;
    }

    /** The designs of the scores laid in it, in their order. */
    public List<AbominationDesign> scores()
    {
        return items.stream().map(SoldierScoreItem::written).filter(Objects::nonNull).toList();
    }

    public void setScores(List<AbominationDesign> scores)
    {
        for (int slot = 0; slot < SCORES; slot++)
            items.set(slot, slot < scores.size() ? SoldierScoreItem.of(scores.get(slot)) : ItemStack.EMPTY);
        turn = 0;
        changed();
    }

    /** What its line makes: the scores laid in it, and whatever still hangs on it of others taken out since. */
    @Override
    public List<AbominationDesign> designs()
    {
        return Stream.concat(scores().stream(), run.bodies().stream().map(HungBody::design)).distinct().toList();
    }

    /** A body as far as the line can bring one of a score, its parts in the order its arms have moulds for them, or null when the line can finish it. */
    public @Nullable HungBody unmet(AbominationDesign score)
    {
        var start = path.cells().isEmpty() ? worldPosition : path.cells().getFirst();
        return path.unmet(new HungBody(0, path.ordered(score, this), HungBody.Stage.HOOKS, 0, start, start, 0), 0, this);
    }

    public boolean canMake(AbominationDesign score)
    {
        return free || unmet(score) == null;
    }

    /** Has the line work for nothing, its bodies coming out of the drum at a stage. */
    public void setFree(HungBody.Stage starts)
    {
        free = true;
        this.starts = starts;
        changed();
    }

    boolean isFree()
    {
        return free;
    }

    // Bettered --------------------------------------------------------------------------------------------------------

    @Override
    public Betterment betterment()
    {
        return Betterment.DRUM;
    }

    @Override
    public int daylight()
    {
        return daylight;
    }

    @Override
    public void setDaylight(int daylight)
    {
        this.daylight = betterment().clamp(daylight);
        changed();
    }

    /** Ticks into the beat a client last heard of, as if each were a second long. */
    public double into(double gameTime)
    {
        return Pace.into(gameTime - heardAt, bettered());
    }

    // Beating ---------------------------------------------------------------------------------------------------------

    static void tick(Level level, BlockPos pos, BlockState state, ScoreDrumTile drum)
    {
        long now = level.getGameTime();
        if (level.isClientSide() ? now % WALK_EVERY == 0 : Pace.strikes(now, drum.bettered()))
        {
            drum.walk(level);
            if (!level.isClientSide())
                drum.beat(level);
        }
        if (level.isClientSide())
            atWork.accept(drum);
    }

    private void walk(Level level)
    {
        var along = StationGeometry.along(getBlockState().getValue(StationBlock.FRONT));
        path = LinePath.walk(new LevelRails(level), worldPosition.relative(along).above(StationGeometry.RAIL_ROW), along);
        var designs = designs();
        for (var stop : path.stops())
            if (level.isLoaded(stop.foot()) && level.getBlockEntity(stop.foot()) instanceof StationTile station)
                station.joinLine(this, designs);
    }

    /** Strikes so many beats at once, for review. */
    public void hurry(Level level, int count)
    {
        walk(level);
        for (int struck = 0; struck < count; struck++)
            beat(level);
    }

    private void beat(Level level)
    {
        if (!(level instanceof ServerLevel server))
            return;
        // What lies where nothing is loaded waits for it, rather than being taken for gone
        if (!path.whole() || run.bodies().stream().anyMatch(body -> !level.isLoaded(body.at())))
            return;
        var rails = new LevelRails(level);
        boolean was = run.running();
        boolean dropped = run.dropUnhung(body -> rails.at(body.at()) != null);
        boolean went = run.beat(path, this);
        went |= startNext(server);
        for (var stop : path.stops())
            if (stop.station() == Station.KILN && level.getBlockEntity(stop.foot()) instanceof KilnTile kiln)
            {
                var body = run.at(path.cells().get(stop.cell()));
                kiln.fire(body != null && body.worked() > 0, path.way(stop.cell()));
            }
        if (went)
            level.playSound(null, worldPosition, VoidHeartSounds.MUSTER_DRUM, SoundSource.BLOCKS, DRUM_VOLUME, 1);
        if (went || was || dropped)
            changed();
    }

    /** Has it make what a perch lacks before anything else, and nothing beyond what perches ask for. */
    public void order(BlockPos perch, Demand demand)
    {
        if (level != null)
            orders.put(perch.immutable(), new Order(demand, level.getGameTime() + ORDERED));
    }

    /** The kilns its line runs through. */
    public List<KilnTile> kilns(ServerLevel level)
    {
        return path.stops().stream().filter(stop -> stop.station() == Station.KILN).map(stop -> level.isLoaded(stop.foot()) ? level.getBlockEntity(stop.foot()) : null)
                .filter(KilnTile.class::isInstance).map(KilnTile.class::cast).toList();
    }

    /** Starts a body of the next score in turn, or of one that is asked for, passing over those the line can't finish. */
    private boolean startNext(ServerLevel level)
    {
        var scores = new ArrayList<@Nullable AbominationDesign>();
        for (var item : items)
        {
            var score = SoldierScoreItem.written(item);
            scores.add(score == null || !canMake(score) ? null : score);
        }
        int slot = next(level, scores);
        if (slot < 0 || run.start(path, path.ordered(scores.get(slot), this), starts) == null)
            return false;
        turn = (slot + 1) % SCORES;
        return true;
    }

    private int next(ServerLevel level, List<@Nullable AbominationDesign> scores)
    {
        orders.values().removeIf(order -> order.until() < level.getGameTime());
        if (orders.isEmpty())
            return IntStream.range(0, SCORES).map(tried -> (turn + tried) % SCORES).filter(slot -> scores.get(slot) != null).findFirst().orElse(-1);
        var made = Stream.concat(run.bodies().stream().map(HungBody::design), kilns(level).stream().flatMap(kiln -> kiln.waiting(level).stream())).toList();
        return new Demand(orders.values().stream().flatMap(order -> order.demand().lacking().stream()).toList(),
                orders.values().stream().flatMap(order -> order.demand().next().stream()).toList()).pick(scores, made, turn);
    }

    private @Nullable StationTile at(LinePath.Stop stop)
    {
        return level != null && level.getBlockEntity(stop.foot()) instanceof StationTile station ? station : null;
    }

    @Override
    public boolean cultured(LinePath.Stop vat, AbominationDesign design)
    {
        return free || at(vat) instanceof StationTile station && station.cultured(design);
    }

    @Override
    public boolean moulded(LinePath.Stop arms, AbominationDesign design, AbominationPart part)
    {
        return free || at(arms) instanceof StationTile station && station.mouldOf(design, part) >= 0;
    }

    @Override
    public boolean pays(LinePath.Stop stop, HungBody body)
    {
        if (!(level instanceof ServerLevel server) || !(at(stop) instanceof StationTile station))
            return false;
        var lack = station.lack(server, body, path.way(stop.cell()));
        if (free)
            return lack != Lack.RANKS;
        if (lack == null)
            station.pay(body);
        return lack == null;
    }

    @Override
    public boolean takes(LinePath.Stop stop)
    {
        return !(level instanceof ServerLevel server && server.getBlockEntity(stop.foot()) instanceof KilnTile kiln) || kiln.empty(server);
    }

    @Override
    public HeldArms arm(LinePath.Stop stop)
    {
        return at(stop) instanceof ArmouryTile armoury ? armoury.hand(free) : HeldArms.NONE;
    }

    @Override
    public void fired(LinePath.Stop stop, HungBody body)
    {
        if (level instanceof ServerLevel server && server.getBlockEntity(stop.foot()) instanceof KilnTile kiln)
            kiln.release(server, body, path.way(stop.cell()));
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.putInt("turn", turn);
        tag.putInt("daylight", daylight);
        tag.putBoolean("free", free);
        tag.store("starts", HungBody.Stage.CODEC, starts);
        tag.store("bodies", HungBody.CODEC.listOf(), run.bodies());
        tag.store("beats", Codec.LONG, run.beats());
        tag.putBoolean("running", run.running());
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        turn = tag.getIntOr("turn", 0);
        daylight = tag.getIntOr("daylight", 0);
        free = tag.getBooleanOr("free", false);
        starts = tag.read("starts", HungBody.Stage.CODEC).orElse(HungBody.Stage.HOOKS);
        var hung = run.bodies();
        long beats = run.beats();
        run.restore(tag.read("bodies", HungBody.CODEC.listOf()).orElse(List.of()), tag.getLongOr("beats", 0), tag.getBooleanOr("running", false));
        if (level != null && level.isClientSide())
        {
            if (beats != run.beats() || !hung.equals(run.bodies()))
            {
                heardAt = level.getGameTime();
                beatsBefore = beats;
                before = hung.stream().collect(Collectors.toMap(HungBody::number, Function.identity()));
            }
            walk(level);
        }
    }
}
