package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.mark.BodyMarks;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorRules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Which body stands in each {@link RosterPlace} of every maker: one Small, one Medium and one Large at a time, and those research opens beside them, a second
 * Large and the guardians of their {@link Watch}. A place frees when its body dies or is otherwise removed for good; an operator can free a place whose body was lost some other way. Each kept body's last sighting is kept beside it for the organ's roster,
 * and rosters saved before sightings load with none. A maker may also dismiss a body from the organ: its place frees at once and the body is doomed, dying
 * the moment it is found loaded, in the world or in a jar, wherever that is. A name given from the organ waits here for its body, which takes it the next
 * time it is found loaded.
 */
public final class AbominationRoster extends SavedData
{
    private static final Codec<Map<RosterPlace, UUID>> PLACES = Codec.unboundedMap(RosterPlace.CODEC, UUIDUtil.STRING_CODEC);

    public static final Codec<AbominationRoster> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, PLACES).fieldOf("kept").forGetter(roster -> roster.kept),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Sighting.CODEC).lenientOptionalFieldOf("seen", Map.of()).forGetter(roster -> roster.seen),
            UUIDUtil.STRING_CODEC.listOf().lenientOptionalFieldOf("doomed", List.of()).forGetter(roster -> List.copyOf(roster.doomed)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).lenientOptionalFieldOf("named", Map.of()).forGetter(roster -> roster.named),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, BodyMarks.CODEC).lenientOptionalFieldOf("graven", Map.of()).forGetter(roster -> roster.graven),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).lenientOptionalFieldOf("seeds", Map.of()).forGetter(roster -> roster.seeds),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, net.minecraft.world.item.component.CustomData.CODEC).lenientOptionalFieldOf("fallow", Map.of())
                    .forGetter(roster -> roster.fallow),
            Codec.INT.lenientOptionalFieldOf("last_seed", 0).forGetter(roster -> roster.lastSeed),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, AbominationMemoir.Event.LIST_CODEC).lenientOptionalFieldOf("lives", Map.of()).forGetter(roster -> roster.lives)
    ).apply(instance, AbominationRoster::new));

    /** The longest name a creature may be given. */
    public static final int NAME_LENGTH = 32;

    public static final SavedDataType<AbominationRoster> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "abomination_roster"),
            AbominationRoster::new,
            CODEC,
            null);

    private final Map<UUID, Map<RosterPlace, UUID>> kept;
    private final Map<UUID, Sighting>             seen;
    private final Set<UUID>                       doomed;
    /** Names given from the organ to bodies not loaded then, an empty one taking its name away. */
    private final Map<UUID, String>               named;
    /** The Graven Marks in each kept body's hide, oldest first, kept here so its maker's tolerance knows them wherever the body is. */
    private final Map<UUID, BodyMarks>            graven;
    /** The number of each kept body's living Perennial Seed; a seed bearing another number has withered. */
    private final Map<UUID, Integer>              seeds;
    /** Each body lying fallow, dead with a seed cut of it: the whole of it as it died, to be grown back from. Its place stays held meanwhile. */
    private final Map<UUID, net.minecraft.world.item.component.CustomData> fallow;
    /** What each kept body remembers of its life so far, oldest first, kept through its jar, its lying fallow and its growing back. */
    private final Map<UUID, List<AbominationMemoir.Event>> lives;
    /** The last seed number given, so no two seeds of a body ever share one. */
    private int lastSeed;

    public AbominationRoster()
    {
        this(Map.of(), Map.of(), List.of(), Map.of(), Map.of(), Map.of(), Map.of(), 0, Map.of());
    }

    private AbominationRoster(Map<UUID, Map<RosterPlace, UUID>> kept, Map<UUID, Sighting> seen, List<UUID> doomed, Map<UUID, String> named,
                              Map<UUID, BodyMarks> graven, Map<UUID, Integer> seeds, Map<UUID, net.minecraft.world.item.component.CustomData> fallow,
                              int lastSeed, Map<UUID, List<AbominationMemoir.Event>> lives)
    {
        this.lives = new HashMap<>(lives);
        this.seeds = new HashMap<>(seeds);
        this.fallow = new HashMap<>(fallow);
        // Saved, as a seed spent or withered leaves no trace in the living ones, and a number given again would bring its old seed back
        this.lastSeed = Math.max(lastSeed, seeds.values().stream().mapToInt(Integer::intValue).max().orElse(0));
        this.kept = new HashMap<>();
        kept.forEach((maker, places) ->
        {
            var copy = new EnumMap<RosterPlace, UUID>(RosterPlace.class);
            copy.putAll(places);
            this.kept.put(maker, copy);
        });
        this.seen = new HashMap<>(seen);
        this.doomed = new HashSet<>(doomed);
        this.named = new HashMap<>(named);
        this.graven = new HashMap<>(graven);
    }

    public static AbominationRoster get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Optional<UUID> keptBy(UUID maker, RosterPlace place)
    {
        return Optional.ofNullable(kept.getOrDefault(maker, Map.of()).get(place));
    }

    /** The body in the place every maker has for this size, those research opens aside. */
    public Optional<UUID> keptBy(UUID maker, FrameSize size)
    {
        return keptBy(maker, RosterPlace.of(size));
    }

    /** The place this body holds on its maker's roster, if it still holds one. */
    public Optional<RosterPlace> placeOf(UUID maker, UUID body)
    {
        return kept.getOrDefault(maker, Map.of()).entrySet().stream().filter(entry -> entry.getValue().equals(body)).map(Map.Entry::getKey).findFirst();
    }

    /** Whether this body holds one of its maker's places for its size. */
    private boolean holds(UUID maker, FrameSize size, UUID body)
    {
        return placeOf(maker, body).filter(place -> place.size() == size).isPresent();
    }

    /** The places a maker may fill, whether or not they are online: those every maker has and those their research has opened. */
    public static Set<RosterPlace> openTo(MinecraftServer server, UUID maker)
    {
        if (!VoidHeartConfig.get().researchGating)
            return EnumSet.allOf(RosterPlace.class);
        // Read once, as a playing organ asks every tick and each reading settles the maker's knowledge over the whole tree
        var completed = Knowledge.of(server, maker).getCompleted();
        var open = EnumSet.noneOf(RosterPlace.class);
        for (var place : RosterPlace.values())
            if (place.research() == null || completed.contains(place.research()))
                open.add(place);
        return open;
    }

    /**
     * The place a new body would take: a Medium guardian the watch's first free one, then any body the first free one of its size. Another Medium body finds
     * the Medium place free too while a guardian out of the depths that could stand in the watch instead holds it, see {@link #claim}.
     *
     * @param open the places its maker may fill, see {@link #openTo}
     */
    public Optional<RosterPlace> placeFor(UUID maker, FrameSize size, Calling calling, Set<RosterPlace> open)
    {
        var post = size == FrameSize.MEDIUM ? freePlace(maker, size, true, open) : Optional.<RosterPlace>empty();
        if (post.isPresent() && RosterPlace.mayWatch(size, calling))
            return post;
        var free = freePlace(maker, size, false, open);
        if (free.isPresent())
            return free;
        var own = RosterPlace.of(size);
        return post.isPresent() && keptBy(maker, own).filter(this::mayMoveToWatch).isPresent() ? Optional.of(own) : Optional.empty();
    }

    private Optional<RosterPlace> freePlace(UUID maker, FrameSize size, boolean watch, Set<RosterPlace> open)
    {
        return Arrays.stream(RosterPlace.values()).filter(place -> place.size() == size && place.watch() == watch && open.contains(place))
                .filter(place -> keptBy(maker, place).isEmpty()).findFirst();
    }

    /** A guardian last seen in the depths keeps its place, or its jar would shut on it down there. */
    private boolean mayMoveToWatch(UUID body)
    {
        return lastSeen(body).filter(seen -> RosterPlace.mayWatch(seen.design().size(), seen.design().calling()))
                .filter(seen -> !TravelAnchorRules.inDepths(seen.dimension())).isPresent();
    }

    /** Gives a body the place {@link #placeFor} finds it, first moving a guardian holding that place into the watch; the place, or empty with none free. */
    public Optional<RosterPlace> claim(UUID maker, FrameSize size, Calling calling, Set<RosterPlace> open, UUID body)
    {
        var place = placeFor(maker, size, calling, open);
        place.ifPresent(found ->
        {
            keptBy(maker, found).ifPresent(guardian -> freePlace(maker, size, true, open).ifPresent(post ->
            {
                kept.get(maker).remove(found);
                kept.get(maker).put(post, guardian);
            }));
            keep(maker, found, body);
        });
        return place;
    }

    public Map<RosterPlace, UUID> placesOf(UUID maker)
    {
        return Map.copyOf(kept.getOrDefault(maker, Map.of()));
    }

    public void keep(UUID maker, FrameSize size, UUID body)
    {
        keep(maker, RosterPlace.of(size), body);
    }

    public void keep(UUID maker, RosterPlace place, UUID body)
    {
        var previous = kept.computeIfAbsent(maker, key -> new EnumMap<>(RosterPlace.class)).put(place, body);
        if (previous != null && !previous.equals(body))
        {
            seen.remove(previous);
            named.remove(previous);
            graven.remove(previous);
            seeds.remove(previous);
            fallow.remove(previous);
            lives.remove(previous);
        }
        setDirty();
    }

    /** Notes where a body was last seen and how, if it still holds its maker's place. */
    public void sight(UUID maker, FrameSize size, UUID body, Sighting sighting)
    {
        if (!holds(maker, size, body) || sighting.equals(seen.get(body)))
            return;
        seen.put(body, sighting);
        setDirty();
    }

    public Optional<Sighting> lastSeen(UUID body)
    {
        return Optional.ofNullable(seen.get(body));
    }

    /** Every place this maker holds, smallest first and the watch last, with its last sighting and the name of whoever has it on loan. */
    public List<Kept> keptOf(MinecraftServer server, UUID maker)
    {
        var lines = new ArrayList<Kept>();
        placesOf(maker).forEach((place, body) ->
        {
            var sighting = lastSeen(body);
            var borrower = sighting.flatMap(Sighting::borrower).map(id -> nameOf(server, id)).orElse("");
            lines.add(new Kept(place, sighting, borrower, marksOf(body), isFallow(body)));
        });
        lines.sort((first, second) -> first.place().compareTo(second.place()));
        return lines;
    }

    /** A player's name, in the game or not, blank if the server never knew it. */
    static String nameOf(MinecraftServer server, UUID id)
    {
        var online = server.getPlayerList().getPlayer(id);
        if (online != null)
            return online.getScoreboardName();
        return server.services().nameToIdCache().get(id).map(NameAndId::name).orElse("");
    }

    /** Frees the place this body held, if it still holds it. */
    public void release(UUID maker, FrameSize size, UUID body)
    {
        placeOf(maker, body).filter(place -> place.size() == size).ifPresent(place -> free(maker, place));
    }

    /** Frees a place whatever holds it. */
    public boolean free(UUID maker, FrameSize size)
    {
        return free(maker, RosterPlace.of(size));
    }

    public boolean free(UUID maker, RosterPlace place)
    {
        var places = kept.get(maker);
        var body = places == null ? null : places.remove(place);
        if (body == null)
            return false;
        if (places.isEmpty())
            kept.remove(maker);
        seen.remove(body);
        named.remove(body);
        graven.remove(body);
        seeds.remove(body);
        fallow.remove(body);
        lives.remove(body);
        setDirty();
        return true;
    }

    /** Frees one of a maker's places and dooms its body, wherever it is; the body freed, if there was one. */
    public Optional<UUID> dismiss(UUID maker, RosterPlace place)
    {
        var body = keptBy(maker, place);
        body.ifPresent(id ->
        {
            free(maker, place);
            doomed.add(id);
            setDirty();
        });
        return body;
    }

    // Memories --------------------------------------------------------------------------------------------------------

    /** What this body remembers of its life so far, oldest first. */
    public List<AbominationMemoir.Event> lifeOf(UUID body)
    {
        return lives.getOrDefault(body, List.of());
    }

    public boolean remembers(UUID body, AbominationMemoir.Moment moment)
    {
        return lifeOf(body).stream().anyMatch(event -> event.moment() == moment);
    }

    /** Has a body remember a moment if it is the first of its kind and the body holds a place of its maker's. */
    public void remember(UUID maker, UUID body, AbominationMemoir.Event event)
    {
        if (remembers(body, event.moment()) || placeOf(maker, body).isEmpty())
            return;
        var life = new ArrayList<>(lifeOf(body));
        life.add(event);
        lives.put(body, List.copyOf(life));
        setDirty();
    }

    /** Gives a body made again all it remembered before its death. */
    void restore(UUID body, List<AbominationMemoir.Event> life)
    {
        lives.put(body, List.copyOf(life));
        setDirty();
    }

    // Perennial seeds ---------------------------------------------------------------------------------------------------

    /** Cuts a new seed of a kept body, withering any before it; its number, which the seed item bears. */
    public int cutSeed(UUID body)
    {
        int number = ++lastSeed;
        seeds.put(body, number);
        setDirty();
        return number;
    }

    /** Whether a seed of this number is the body's living one. */
    public boolean seedLives(UUID body, int number)
    {
        return Integer.valueOf(number).equals(seeds.get(body));
    }

    public boolean hasSeed(UUID body)
    {
        return seeds.containsKey(body);
    }

    /** Withers the body's seed, as a burst for its player does. */
    public void witherSeed(UUID body)
    {
        if (seeds.remove(body) != null)
            setDirty();
    }

    /**
     * Lays a dead body fallow if a living seed of it was cut, holding its place and keeping the whole of it as it died; whether it did. The body's marks are
     * forgotten, as its hide will grow new.
     */
    public boolean layFallow(UUID maker, FrameSize size, UUID body, net.minecraft.world.item.component.CustomData whole)
    {
        if (!seeds.containsKey(body) || !holds(maker, size, body))
            return false;
        fallow.put(body, whole);
        graven.remove(body);
        setDirty();
        return true;
    }

    public boolean isFallow(UUID body)
    {
        return fallow.containsKey(body);
    }

    /** The whole of a fallow body, or empty if it lies fallow no longer. */
    public Optional<net.minecraft.world.item.component.CustomData> fallowBody(UUID body)
    {
        return Optional.ofNullable(fallow.get(body));
    }

    /** A fallow body has grown back: it lies fallow no longer and its seed is spent. */
    public void regrown(UUID body)
    {
        fallow.remove(body);
        seeds.remove(body);
        setDirty();
    }

    /** A name as a creature may bear it: printable, trimmed and at most {@link #NAME_LENGTH} long, empty for none. */
    public static String cleanName(String name)
    {
        var clean = StringUtil.filterText(name).strip();
        return clean.length() > NAME_LENGTH ? clean.substring(0, NAME_LENGTH).strip() : clean;
    }

    /**
     * Gives the body in one of a maker's places a name, shown on the roster at once and taken by the body the next time it is found loaded; an empty name takes
     * its name away. The body named, if the place is held.
     */
    public Optional<UUID> rename(UUID maker, RosterPlace place, String name)
    {
        var body = keptBy(maker, place);
        body.ifPresent(id ->
        {
            var clean = cleanName(name);
            named.put(id, clean);
            var sighting = seen.get(id);
            if (sighting != null)
                seen.put(id, sighting.named(clean));
            setDirty();
        });
        return body;
    }

    /** The name given this body from the organ while it was away, left for the body to take; blank to take its name away. */
    public Optional<String> givenName(UUID body)
    {
        return Optional.ofNullable(named.get(body));
    }

    /** The name given this body from the organ while it was away, taken once; empty for none to take, blank to take its name away. */
    public Optional<String> takeName(UUID body)
    {
        var name = named.remove(body);
        if (name != null)
            setDirty();
        return Optional.ofNullable(name);
    }

    /** The Graven Marks in this body's hide, oldest first. */
    public List<Rune> marksOf(UUID body)
    {
        return graven.getOrDefault(body, BodyMarks.NONE).marks();
    }

    /** Graves a mark into this body's hide, if it still holds its maker's place. */
    public boolean engrave(UUID maker, FrameSize size, UUID body, Rune mark)
    {
        if (!holds(maker, size, body))
            return false;
        graven.put(body, graven.getOrDefault(body, BodyMarks.NONE).with(mark));
        setDirty();
        return true;
    }

    /** Scours the newest mark from this body's hide; the mark scoured, or empty when it carries none. */
    public Optional<Rune> scourNewest(UUID body)
    {
        var marks = graven.get(body);
        if (marks == null || marks.isEmpty())
            return Optional.empty();
        var left = marks.withoutNewest();
        if (left.isEmpty())
            graven.remove(body);
        else
            graven.put(body, left);
        setDirty();
        return Optional.of(marks.marks().getLast());
    }

    /** What the marks in the hides of every body this maker keeps weigh together, held back from the maker's tolerance. */
    public int hideWeightOf(UUID maker)
    {
        return placesOf(maker).values().stream().mapToInt(body -> MarkRules.weight(marksOf(body))).sum();
    }

    /** Whether its maker dismissed this body. A doomed body stays doomed, so a copy of its jar can't bring it back either. */
    public boolean doomed(UUID body)
    {
        return doomed.contains(body);
    }

    /** Where and how a kept body was last seen: in a jar, or loose at a place, with its hide's {@link Wounds} stage, whoever has it on loan, any name it was given and the game time it was made at. */
    public record Sighting(AbominationDesign design, boolean jarred, ResourceKey<Level> dimension, BlockPos pos, int wound, Optional<UUID> borrower,
                           Optional<String> name, Optional<Long> born)
    {
        public static final Codec<Sighting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                AbominationDesign.CODEC.fieldOf("design").forGetter(Sighting::design),
                Codec.BOOL.fieldOf("jarred").forGetter(Sighting::jarred),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Sighting::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Sighting::pos),
                Codec.INT.fieldOf("wound").forGetter(Sighting::wound),
                UUIDUtil.CODEC.optionalFieldOf("borrower").forGetter(Sighting::borrower),
                Codec.STRING.optionalFieldOf("name").forGetter(Sighting::name),
                Codec.LONG.optionalFieldOf("born").forGetter(Sighting::born)
        ).apply(instance, Sighting::new));

        /** The same sighting under another name, none if it is blank. */
        public Sighting named(String name)
        {
            return new Sighting(design, jarred, dimension, pos, wound, borrower, name.isBlank() ? Optional.empty() : Optional.of(name), born);
        }
    }

    /** A place on a maker's roster as the organ shows it, with the Graven Marks in its body's hide, oldest first, and whether it lies fallow. */
    public record Kept(RosterPlace place, Optional<Sighting> seen, String borrower, List<Rune> graven, boolean fallow)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Kept> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(RosterPlace.CODEC), Kept::place,
                ByteBufCodecs.optional(ByteBufCodecs.fromCodecWithRegistries(Sighting.CODEC)), Kept::seen,
                ByteBufCodecs.STRING_UTF8, Kept::borrower,
                BodyMarks.STREAM_CODEC.map(BodyMarks::marks, BodyMarks::new), Kept::graven,
                ByteBufCodecs.BOOL, Kept::fallow,
                Kept::new);

        public Kept
        {
            graven = List.copyOf(graven);
        }

        public FrameSize size()
        {
            return place.size();
        }
    }
}
