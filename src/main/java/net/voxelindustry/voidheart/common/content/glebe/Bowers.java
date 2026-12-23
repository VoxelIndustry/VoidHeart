package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.oil.Brew;
import net.voxelindustry.voidheart.common.content.oil.Brews;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * A level's bowers, kept by its {@link GlebeState}: what stands round each Trellis whose setter studied The Bower, whether it is awake, the dew it gathered
 * and who rests in it. A Trellis looks round it once a step at most, and only where something of the level's glebes changed since; what feeds its floor is
 * asked every step. Which bower stands and its dew are saved, the rest is found again.
 */
public final class Bowers
{
    /** How often those on a floor are looked for, in ticks. */
    static final int REST_EVERY = 20;
    /** How many steps a Trellis goes at most without looking round it, for what no cell tells of: a mate leaving, a research finished. */
    private static final int LOOK_AGAIN = 8;
    /** How far off the motes under a bower's leaves are still sent. */
    private static final double MOTES_SEEN = 32;

    /** What a Trellis was last seen to have round it. */
    static final class Round
    {
        private final BlockPos at;
        private @Nullable Bower first;
        private @Nullable Bower second;
        private BowerDew dew = BowerDew.NONE;
        private @Nullable BowerSite site;
        private LongOpenHashSet floor = new LongOpenHashSet();
        private int glebeSeen;
        private int trellisesSeen;
        private int unlooked;
        /** Whether what its floor lives on is there, and whether enough of it comes too, which only Void has to. */
        private boolean fed;
        private boolean awake;
        private double pace = 1;
        private BlockPos source = BlockPos.ZERO;
        private VoidDrawAccount drawn = new VoidDrawAccount();
        private boolean rested;

        private Round(BlockPos at)
        {
            this.at = at;
        }

        /** Whether it does this, by its canopy or by its creepers. */
        boolean does(Bower bower)
        {
            return first == bower || second == bower;
        }

        /** Whether it has anything to do now: somebody to rest, or room for dew. */
        private boolean busy()
        {
            return first != null && (first.rests() ? rested : !dew.full());
        }

        private List<Bower> kinds()
        {
            return Stream.of(first, second).filter(Objects::nonNull).toList();
        }
    }

    /**
     * What a Trellis tells of what stands round it.
     *
     * @param does  what the bower does, by its canopy first; empty while none stands
     * @param awake whether its carpet is fed, so it does it
     * @param drops the dew hanging on it
     * @param lacks what a garden not yet a bower lacks, empty where nobody seems to be growing one
     */
    public record Told(List<Bower> does, boolean awake, int drops, List<BowerSite.Lack> lacks)
    {
        private static final Told NOTHING = new Told(List.of(), false, 0, List.of());
    }

    record Saved(long at, Optional<Bower> first, Optional<Bower> second, double dew)
    {
        /** A kind no longer known reads as none, so what stands there is found again. */
        private static final Codec<Optional<Bower>> KIND = Codec.STRING.xmap(id -> Optional.ofNullable(Bower.byId(id)), kind -> kind.map(Bower::id).orElse(""));

        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("at").forGetter(Saved::at),
                KIND.optionalFieldOf("kind", Optional.empty()).forGetter(Saved::first),
                KIND.optionalFieldOf("second", Optional.empty()).forGetter(Saved::second),
                Codec.DOUBLE.optionalFieldOf("dew", 0D).forGetter(Saved::dew)
        ).apply(instance, Saved::new));
    }

    private final Long2ObjectOpenHashMap<Round> rounds = new Long2ObjectOpenHashMap<>();
    private final Map<UUID, BowerRests.Rest>    rests  = new HashMap<>();
    /** Counts every Trellis set, widened or taken, each of which may take cells from those round it. */
    private int trellises;

    void restore(List<Saved> saved)
    {
        for (var bower : saved)
        {
            var round = new Round(BlockPos.of(bower.at()));
            round.first = bower.first().orElse(null);
            round.second = round.first == null ? null : bower.second().orElse(null);
            round.dew = new BowerDew(bower.dew());
            rounds.put(bower.at(), round);
        }
    }

    List<Saved> save()
    {
        return rounds.values().stream().filter(round -> round.first != null || round.dew.gathered() > 0)
                .map(round -> new Saved(round.at.asLong(), Optional.ofNullable(round.first), Optional.ofNullable(round.second), round.dew.gathered())).toList();
    }

    void trellisesChanged()
    {
        trellises++;
    }

    void forget(BlockPos trellis)
    {
        rounds.remove(trellis.asLong());
        trellisesChanged();
    }

    /** What rest a player has in this level's bowers, or null while they have none. */
    BowerRests.@Nullable Rest restOf(ServerPlayer player)
    {
        return rests.get(player.getUUID());
    }

    void tick(ServerLevel level, GlebeState state, LongSet standing)
    {
        if (standing.isEmpty() || rounds.isEmpty() && state.glebe().isEmpty())
        {
            rests.clear();
            return;
        }
        long now = level.getGameTime();
        for (long trellis : standing.toLongArray())
        {
            if (Math.floorMod(now + Long.hashCode(trellis), GlebeBalance.STEP_TICKS) == 0)
                step(level, state, BlockPos.of(trellis), GlebeBalance.STEP_TICKS);
        }
        for (var round : rounds.values())
        {
            if (round.fed && round.site != null && round.site.floor().gene() == Allele.VOID && round.busy() && level.shouldTickBlocksAt(ChunkPos.pack(round.at)))
                state.voidDraw().drawFor(level, round.source, round.drawn);
        }
        if (now % REST_EVERY == 0)
            rest(level, state, now);
    }

    /** Has a Trellis gather what this many ticks bring, then look at what stands round it and what feeds it. */
    void step(ServerLevel level, GlebeState state, BlockPos trellis, int ticks)
    {
        if (!level.shouldTickBlocksAt(ChunkPos.pack(trellis)))
            return;
        var owner = state.trellisOwner(trellis);
        var round = rounds.get(trellis.asLong());
        if (owner == null || !studied(level, owner))
        {
            if (round != null)
                show(level, state, round, null, null);
            return;
        }
        if (round == null)
            rounds.put(trellis.asLong(), round = new Round(trellis.immutable()));
        if (round.first != null && !round.first.rests() && round.awake && !round.dew.full())
        {
            round.dew = round.dew.over(ticks, round.pace);
            state.setDirty();
        }

        var ground = new LevelGlebeGround(level, state);
        if (round.site == null || round.glebeSeen != state.glebe().revision() || round.trellisesSeen != trellises || ++round.unlooked >= LOOK_AGAIN)
        {
            round.site = BowerSite.look(state.glebe(), ground, trellis.asLong(), others(level, state, trellis));
            round.floor = new LongOpenHashSet(round.site.floor().cells());
            round.glebeSeen = state.glebe().revision();
            round.trellisesSeen = trellises;
            round.unlooked = 0;
        }
        var first = round.site.bower(round.first != null);
        show(level, state, round, first, round.site.second(first, round.second != null));
        feed(state, ground, round);
    }

    private static boolean studied(ServerLevel level, UUID player)
    {
        return Knowledge.of(level.getServer(), player).getCompleted().contains(GlebeStudies.THE_BOWER);
    }

    /** The Trellises near enough to one to share its reach whose setters could have a bower at them. */
    private long[] others(ServerLevel level, GlebeState state, BlockPos trellis)
    {
        var others = new LongArrayList();
        int reach = 2 * GlebeBalance.TRELLIS_REACH;
        for (long at : state.trellises())
        {
            var other = BlockPos.of(at);
            if (at != trellis.asLong() && Math.abs(other.getX() - trellis.getX()) <= reach && Math.abs(other.getY() - trellis.getY()) <= reach
                && Math.abs(other.getZ() - trellis.getZ()) <= reach && studied(level, state.trellisOwner(other)))
                others.add(at);
        }
        return others.toLongArray();
    }

    /** Has a Trellis bloom for what stands round it, or go bare, and tells its setter of a bower they never had. */
    private void show(ServerLevel level, GlebeState state, Round round, @Nullable Bower first, @Nullable Bower second)
    {
        boolean formed = first != null && first != round.first;
        boolean joined = second != null && second != round.second;
        if (first != round.first || second != round.second)
        {
            round.first = first;
            round.second = second;
            state.setDirty();
        }
        TrellisBlock.show(level, round.at, first, first == null || first.rests() ? 0 : round.dew.drops());
        if (!formed && !joined)
            return;
        level.playSound(null, round.at, SoundEvents.FLOWERING_AZALEA_PLACE, SoundSource.BLOCKS, 1, formed ? 0.7F : 0.9F);
        level.sendParticles(dust(formed ? first : second, 1), round.at.getX() + 0.5, round.at.getY() + 0.7, round.at.getZ() + 0.5, 16, 0.35, 0.3, 0.35, 0);
        Herbals.raised(level.getServer(), Objects.requireNonNull(state.trellisOwner(round.at)), round.kinds());
    }

    /** Asks whether as much of a floor is fed as makes a bower, and how fast it goes on it. */
    private void feed(GlebeState state, LevelGlebeGround ground, Round round)
    {
        round.fed = false;
        var glebe = state.glebe();
        var drawn = round.drawn;
        round.drawn = new VoidDrawAccount();
        if (round.first == null || round.site == null)
        {
            round.awake = false;
            return;
        }
        var speaks = round.site.floor().gene();
        boolean found = false;
        int fed = 0;
        for (long position : round.site.floor().cells())
        {
            var cell = glebe.cell(position);
            var planting = cell == null ? null : glebe.planting(cell.planting());
            if (planting == null || !glebe.hasHost(position, ground) && !glebe.fed(position, planting, ground))
                continue;
            if (!found && planting.genome().expressed(Locus.FEED) == speaks)
            {
                found = true;
                round.pace = Bower.pace(speaks, ground.quickening(position, speaks));
                long carried = ground.fed(position, speaks) ? Glebe.NOWHERE : glebe.carriedFrom(position, planting, ground);
                round.source = BlockPos.of(carried == Glebe.NOWHERE ? position : carried);
            }
            if (++fed >= GlebeBalance.BOWER_FLOOR && found)
                break;
        }
        round.fed = found && fed >= GlebeBalance.BOWER_FLOOR;
        round.awake = round.fed && (speaks != Allele.VOID || drawn.met(true));
    }

    /** Rests whoever is on the floor of a bower of their side's, and lets motes drift under the leaves of those awake. */
    private void rest(ServerLevel level, GlebeState state, long now)
    {
        for (var round : rounds.values())
            round.rested = false;
        var resting = new HashMap<UUID, BowerRests.Rest>();
        for (var player : level.players())
        {
            var round = under(level, state, player, now);
            if (round == null)
                continue;
            round.rested = true;
            if (!round.awake)
                continue;
            var rest = rests.get(player.getUUID());
            if (rest == null || !rest.at().equals(round.at) || !rest.does().equals(round.kinds()))
            {
                rest = new BowerRests.Rest(round.at, round.kinds());
                BowerRests.begin(player, rest);
            }
            rest.pace = round.pace;
            BowerRests.rest(player, rest, REST_EVERY);
            resting.put(player.getUUID(), rest);
        }
        rests.clear();
        rests.putAll(resting);
        for (var round : rounds.values())
        {
            if (round.awake && round.first != null && (round.first.rests() || !round.dew.full()))
                motes(level, round);
        }
    }

    /**
     * The bower a player rests in: one of their side's for whoever rests, on its floor or a step from it, with no blow lately. Where several reach them it is
     * the one they rest in already, or else one awake, before any asleep.
     */
    private @Nullable Round under(ServerLevel level, GlebeState state, ServerPlayer player, long now)
    {
        if (!player.isAlive() || player.isSpectator() || BowerRests.fought(player, now))
            return null;
        var feet = player.blockPosition();
        var resting = rests.get(player.getUUID());
        Round found = null;
        for (var round : rounds.values())
        {
            if (round.first == null || !round.first.rests() || !near(round, feet, 1, 1) || !state.sides(level, state.trellisOwner(round.at), player.getUUID()))
                continue;
            if (round.awake && resting != null && resting.at().equals(round.at))
                return round;
            if (found == null || round.awake && !found.awake)
                found = round;
        }
        return found;
    }

    /** Whether some of a bower's floor lies this near a position. */
    private static boolean near(Round round, BlockPos pos, int across, int up)
    {
        int reach = GlebeBalance.TRELLIS_REACH + Math.max(across, up);
        if (Math.abs(pos.getX() - round.at.getX()) > reach || Math.abs(pos.getY() - round.at.getY()) > reach || Math.abs(pos.getZ() - round.at.getZ()) > reach)
            return false;
        for (int dx = -across; dx <= across; dx++)
            for (int dy = -up; dy <= up; dy++)
                for (int dz = -across; dz <= across; dz++)
                    if (round.floor.contains(BlockPos.asLong(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz)))
                        return true;
        return false;
    }

    private static DustParticleOptions dust(Bower bower, float size)
    {
        return new DustParticleOptions(StrainSketch.temperColour(bower.temper) & 0xFFFFFF, size);
    }

    /** Lets a mote or two go under a bower's leaves, for those near enough to see. */
    private static void motes(ServerLevel level, Round round)
    {
        var cells = Objects.requireNonNull(round.site).floor().cells();
        if (cells.isEmpty() || level.getNearestPlayer(round.at.getX(), round.at.getY(), round.at.getZ(), MOTES_SEEN, false) == null)
            return;
        var random = level.getRandom();
        for (var bower : round.kinds())
        {
            var from = BlockPos.of(cells.getLong(random.nextInt(cells.size())));
            level.sendParticles(dust(bower, 0.7F), from.getX() + 0.5, from.getY() + 1.4, from.getZ() + 0.5, 1, 0.3, 0.3, 0.3, 0);
        }
    }

    /**
     * What a drink or an oil just finished comes out as beside bowers of the brewer's side that hold dew: each that would do more for it than its shards
     * already did gives a drop.
     */
    public static Brew steep(ServerLevel level, BlockPos athanor, @Nullable UUID brewer, ItemStack product, Brew brew)
    {
        if (brewer == null || !GlebeState.growsIn(level) || !Brews.refines(product))
            return brew;
        var state = GlebeState.get(level);
        for (var round : state.bowers().rounds.values())
        {
            boolean stronger = round.does(Bower.SHARP_STEEPING) && !brew.empowered();
            boolean longer = round.does(Bower.LONG_STEEPING) && !brew.prolonged();
            if (!stronger && !longer || round.dew.drops() == 0 || !near(round, athanor, GlebeBalance.DEW_REACH, GlebeBalance.DEW_REACH)
                || !state.sides(level, state.trellisOwner(round.at), brewer))
                continue;
            round.dew = round.dew.spent();
            state.setDirty();
            TrellisBlock.show(level, round.at, round.first, round.dew.drops());
            for (var bower : round.kinds())
                level.sendParticles(dust(bower, 1), athanor.getX() + 0.5, athanor.getY() + 1.6, athanor.getZ() + 0.5, 12, 0.25, 0.4, 0.25, 0);
            brew = new Brew(brew.empowered() || stronger, brew.prolonged() || longer, brew.remembering(), brew.vessel());
        }
        return brew;
    }

    /** What the Trellis at a position tells of what stands round it, nothing for one whose setter knows of no bowers. */
    public Told told(BlockPos trellis)
    {
        var round = rounds.get(trellis.asLong());
        if (round == null || round.site == null)
            return Told.NOTHING;
        return new Told(round.kinds(), round.awake, round.first == null || round.first.rests() ? 0 : round.dew.drops(),
                round.first == null && round.site.begun() ? round.site.lacks() : List.of());
    }

    /** The floor round the Trellis at a position, a garden's not yet a bower too; empty where none was seen. */
    public List<Long> floorOf(BlockPos trellis)
    {
        var round = rounds.get(trellis.asLong());
        return round == null || round.site == null ? List.of() : new ArrayList<>(round.site.floor().cells());
    }

    /** Fills or empties the dew of the bower at a Trellis, for review; false where none gathers any. */
    boolean dew(ServerLevel level, GlebeState state, BlockPos trellis, double drops)
    {
        var round = rounds.get(trellis.asLong());
        if (round == null || round.first == null || round.first.rests())
            return false;
        round.dew = new BowerDew(drops);
        state.setDirty();
        TrellisBlock.show(level, trellis, round.first, round.dew.drops());
        return true;
    }
}
