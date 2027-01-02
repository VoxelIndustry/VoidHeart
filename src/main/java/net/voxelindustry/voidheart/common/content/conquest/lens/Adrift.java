package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.last.Hauls;
import net.voxelindustry.voidheart.common.content.conquest.war.Past;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

/** The handful of worlds drifting near one player's lens, and the essence poured to draw the next one. All times are the game's own ticks. */
public final class Adrift
{
    public static final int  WORLDS        = 5;
    public static final long ARRIVAL_TICKS = 10 * 60 * 20;
    public static final int  CALL          = 50_000;
    public static final int  GRAND_AFTER   = 2;

    /** How long an essence not yet poured whole keeps others out once nothing more of it comes. */
    static final long           CALL_LAPSES  = 60 * 20;
    private static final double GRAND_ODDS   = 0.3;
    private static final int    MOST_ALIKE   = 2;
    private static final int    POUR_TOLD_BY = CALL / 64;

    /**
     * @param number which arrival it was, so that a place taken again is told from the world that left it
     * @param past   what it keeps of wars it won
     */
    public record Drifting(int number, WorldSpec world, Past past)
    {
        private static final Codec<Drifting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("number").forGetter(Drifting::number),
                WorldSpec.CODEC.fieldOf("world").forGetter(Drifting::world),
                Past.CODEC.optionalFieldOf("past", Past.NONE).forGetter(Drifting::past)
        ).apply(instance, Drifting::new));

        Drifting(int number, WorldSpec world)
        {
            this(number, world, Past.NONE);
        }
    }

    /** @param due when the next world comes there, while none is */
    private record Place(Optional<Drifting> here, long due)
    {
        private static final Codec<Place> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Drifting.CODEC.optionalFieldOf("here").forGetter(Place::here),
                Codec.LONG.optionalFieldOf("due", 0L).forGetter(Place::due)
        ).apply(instance, Place::new));
    }

    private record Poured(EssenceType essence, int amount, long last)
    {
        private static final Codec<Poured> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EssenceRegistry.ASPECT_CODEC.fieldOf("essence").forGetter(Poured::essence),
                Codec.INT.fieldOf("amount").forGetter(Poured::amount),
                Codec.LONG.fieldOf("last").forGetter(Poured::last)
        ).apply(instance, Poured::new));
    }

    public static final Codec<Adrift> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("seed").forGetter(adrift -> adrift.seed),
            Codec.INT.fieldOf("arrived").forGetter(adrift -> adrift.arrived),
            Codec.INT.optionalFieldOf("conquests", 0).forGetter(adrift -> adrift.conquests),
            Hauls.CODEC.optionalFieldOf("hauls", Hauls.NONE).forGetter(adrift -> adrift.hauls),
            Place.CODEC.listOf(WORLDS, WORLDS).fieldOf("places").forGetter(adrift -> List.of(adrift.places)),
            Poured.CODEC.optionalFieldOf("poured").forGetter(adrift -> Optional.ofNullable(adrift.poured)),
            AidStore.CODEC.optionalFieldOf("aid").forGetter(adrift -> Optional.of(adrift.aid))
    ).apply(instance, Adrift::new));

    private final long       seed;
    private final Place[]    places;
    private final AidStore   aid;
    private int              arrived;
    private int              conquests;
    private Hauls            hauls;
    private @Nullable Poured poured;
    private int              version;

    public Adrift(long seed)
    {
        this(seed, 0, 0, Hauls.NONE, Collections.nCopies(WORLDS, new Place(Optional.empty(), 0)), Optional.empty(), Optional.empty());
    }

    private Adrift(long seed, int arrived, int conquests, Hauls hauls, List<Place> places, Optional<Poured> poured, Optional<AidStore> aid)
    {
        this.seed = seed;
        this.arrived = arrived;
        this.conquests = conquests;
        this.hauls = hauls;
        this.places = places.toArray(Place[]::new);
        this.poured = poured.orElse(null);
        this.aid = aid.orElseGet(AidStore::new);
    }

    /** The worlds hauled in by them, or by their covenant while they were in it. */
    public Hauls hauls()
    {
        return hauls;
    }

    void setHauls(Hauls hauls)
    {
        this.hauls = hauls;
    }

    /** What is kept for the rites of their wars, whichever war they are in. */
    public AidStore aid()
    {
        return aid;
    }

    /** Goes up with every change worth telling whoever watches. */
    public int version()
    {
        return version;
    }

    /** By place, empty where one was let go and the next is still to come. */
    public List<Optional<Drifting>> worlds()
    {
        return Arrays.stream(places).map(Place::here).toList();
    }

    /** Lets in whatever was due by now. */
    public boolean settle(long now)
    {
        boolean changed = false;
        for (int place = 0; place < WORLDS; place++)
        {
            if (places[place].here.isPresent() || places[place].due > now)
                continue;
            var world = draw();
            places[place] = new Place(Optional.of(new Drifting(++arrived, world)), 0);
            version++;
            changed = true;
        }
        return changed;
    }

    public boolean letGo(int number, long now)
    {
        for (int place = 0; place < WORLDS; place++)
        {
            if (places[place].here.isEmpty() || places[place].here.get().number != number)
                continue;
            places[place] = new Place(Optional.empty(), now + ARRIVAL_TICKS);
            version++;
            return true;
        }
        return false;
    }

    public Optional<Drifting> find(int number)
    {
        return Arrays.stream(places).flatMap(place -> place.here.stream()).filter(world -> world.number == number).findFirst();
    }

    /** Has a world that beat an army stay, with what it keeps of the war. */
    public void throwBack(int number, Past past)
    {
        for (int place = 0; place < WORLDS; place++)
        {
            var here = places[place].here;
            if (here.isEmpty() || here.get().number != number)
                continue;
            places[place] = new Place(Optional.of(new Drifting(number, here.get().world, past)), 0);
            version++;
        }
    }

    /** Brings whatever is still to come in at once, for review. */
    public void hurry()
    {
        for (int place = 0; place < WORLDS; place++)
            if (places[place].here.isEmpty())
                places[place] = new Place(Optional.empty(), 0);
    }

    /** Has a world hang in a place whatever did, for review. */
    public void put(int place, WorldSpec world)
    {
        places[place] = new Place(Optional.of(new Drifting(++arrived, world)), 0);
        version++;
    }

    public int conquests()
    {
        return conquests;
    }

    public void setConquests(int conquests)
    {
        this.conquests = conquests;
    }

    public int room(EssenceType essence, long now)
    {
        if (Land.calledBy(essence).isEmpty())
            return 0;
        if (poured == null || poured.essence == essence)
            return CALL - (poured == null ? 0 : poured.amount);
        return poured.amount < CALL && now - poured.last > CALL_LAPSES ? CALL : 0;
    }

    public int pour(EssenceType essence, int amount, long now)
    {
        int taken = Math.clamp(amount, 0, room(essence, now));
        if (taken == 0)
            return 0;
        int before = poured == null || poured.essence != essence ? 0 : poured.amount;
        if (before == 0 || before / POUR_TOLD_BY != (before + taken) / POUR_TOLD_BY)
            version++;
        poured = new Poured(essence, before + taken, now);
        return taken;
    }

    public Optional<EssenceType> calling()
    {
        return Optional.ofNullable(poured).map(Poured::essence);
    }

    /** How much of what draws a world is poured, 1 once the next to come is settled. */
    public float called()
    {
        return poured == null ? 0 : poured.amount / (float) CALL;
    }

    private WorldSpec draw()
    {
        var random = new SplittableRandom(seed + arrived * 0x9E3779B97F4A7C15L);
        var others = Arrays.stream(places).flatMap(place -> place.here.stream()).map(Drifting::world).toList();
        var lands = new ArrayList<>(List.of(Land.values()));
        if (called() >= 1)
        {
            lands.retainAll(Land.calledBy(poured.essence));
            poured = null;
        }
        else
            others.forEach(other -> lands.remove(other.land()));
        var peoples = new ArrayList<>(List.of(People.values()));
        peoples.removeIf(people -> others.stream().filter(other -> other.people() == people).count() >= MOST_ALIKE);
        return WorldSpec.of(random.nextLong(), size(random, others), lands.get(random.nextInt(lands.size())), peoples.get(random.nextInt(peoples.size())));
    }

    /** Weak and strong always drift past together. */
    private WorldSize size(SplittableRandom random, List<WorldSpec> others)
    {
        if (conquests >= GRAND_AFTER && random.nextDouble() < GRAND_ODDS)
            return WorldSize.GRAND;
        for (var size : List.of(WorldSize.SMALL, WorldSize.MIDDLING))
            if (others.size() == WORLDS - 1 && others.stream().noneMatch(other -> other.size() == size))
                return size;
        return random.nextBoolean() ? WorldSize.SMALL : WorldSize.MIDDLING;
    }
}
