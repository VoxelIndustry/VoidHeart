package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.voxelindustry.voidheart.common.content.conquest.haul.Haul;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.portal.Beyond;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateStore;
import net.voxelindustry.voidheart.common.content.conquest.portal.Holds;
import net.voxelindustry.voidheart.common.content.conquest.portal.Spoils;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Troop;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarBalance;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A war and what feeds it: the portals it is fought through, its owner's and their mates', which share one store and one hold, or for one started by command
 * an army that comes by itself and is never saved.
 */
public final class Waged
{
    private static final long SEED_AGAIN = 0xD1B54A32D192ED03L;

    /**
     * A portal a war is fought through.
     *
     * @param blocks how many are open
     * @param number the world's among those adrift near whom the war belongs to
     * @param by     whoever set its core
     * @param deep   whether its core has land drink deeper
     */
    public record Gate(GlobalPos core, int blocks, int number, Optional<UUID> by, boolean deep)
    {
        private static final Codec<Gate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("core").forGetter(Gate::core),
                Codec.INT.fieldOf("blocks").forGetter(Gate::blocks),
                Codec.INT.fieldOf("number").forGetter(Gate::number),
                UUIDUtil.STRING_CODEC.optionalFieldOf("by").forGetter(Gate::by),
                Codec.BOOL.optionalFieldOf("deep", false).forGetter(Gate::deep)
        ).apply(instance, Gate::new));

        private double pours()
        {
            return GateBalance.pour(blocks) * (deep ? WarBalance.DEEP : 1);
        }
    }

    /** What a squad is made of and called. Those of a kind go by one number, by which the war knows whose remnants may join up. */
    private record Kind(List<Troop> troops, Doctrine doctrine, String name, Optional<UUID> by)
    {
        private static final Codec<Kind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Troop.CODEC.listOf().fieldOf("troops").forGetter(Kind::troops),
                Doctrine.CODEC.fieldOf("doctrine").forGetter(Kind::doctrine),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Kind::name),
                UUIDUtil.STRING_CODEC.optionalFieldOf("by").forGetter(Kind::by)
        ).apply(instance, Kind::new));
    }

    /** A squad through the portal which the landing has no room for yet. */
    private record Arrival(List<Troop> bodies, Doctrine doctrine, String name, Optional<UUID> by)
    {
        private static final Codec<Arrival> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Troop.CODEC.listOf().fieldOf("bodies").forGetter(Arrival::bodies),
                Doctrine.CODEC.fieldOf("doctrine").forGetter(Arrival::doctrine),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Arrival::name),
                UUIDUtil.STRING_CODEC.optionalFieldOf("by").forGetter(Arrival::by)
        ).apply(instance, Arrival::new));

        private Kind kind()
        {
            return new Kind(bodies.stream().distinct().toList(), doctrine, name, by);
        }
    }

    static final Codec<Waged> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("id").forGetter(Waged::id),
            War.CODEC.fieldOf("war").forGetter(Waged::war),
            // A war had one portal at most once, kept by itself
            Codec.withAlternative(Gate.CODEC.listOf(), Gate.CODEC, List::of).fieldOf("gate").forGetter(waged -> waged.gates),
            GateStore.CODEC.fieldOf("store").forGetter(waged -> waged.store),
            Spoils.CODEC.fieldOf("spoils").forGetter(waged -> waged.spoils),
            Kind.CODEC.listOf().fieldOf("kinds").forGetter(waged -> waged.kinds),
            Arrival.CODEC.listOf().fieldOf("arrivals").forGetter(waged -> waged.arrivals),
            Codec.INT.optionalFieldOf("over", 0).forGetter(waged -> waged.over),
            Haul.CODEC.optionalFieldOf("haul").forGetter(waged -> Optional.of(waged.haul)),
            Codec.LONG.optionalFieldOf("hold", Holds.NONE).forGetter(waged -> waged.hold),
            Beyond.CODEC.optionalFieldOf("garrison").forGetter(waged -> Optional.of(waged.beyond))
    ).apply(instance, Waged::new));

    private final long                 id;
    private final War                  war;
    private final @Nullable ReviewArmy army;
    /** Those it was first fought through first, none for a war started by command. */
    private final List<Gate>           gates    = new ArrayList<>();
    private final GateStore            store;
    private final Spoils               spoils;
    private final Haul                 haul;
    private final Beyond               beyond;
    private final List<Kind>           kinds    = new ArrayList<>();
    private final List<Arrival>        arrivals = new ArrayList<>();
    private       double               made     = ReviewArmy.HEAD_START;
    private       int                  next;
    private       int                  pace     = 1;
    /** Seconds since it was won or lost. */
    private       int                  over;
    private       long                 hold;
    private       @Nullable UUID       owner;
    private       @Nullable Account    account;

    Waged(long id, WorldSpec spec, ReviewArmy army)
    {
        this.id = id;
        this.army = army;
        store = GateStore.of(1);
        spoils = new Spoils();
        haul = new Haul();
        beyond = new Beyond();
        war = new War(WorldPlan.of(spec), spec.seed(), ReviewArmy.POUR);
    }

    /** @param hold the number of what its portals bring home to */
    Waged(long id, Adrift.Drifting world, Gate gate, long hold)
    {
        this.id = id;
        this.hold = hold;
        gates.add(gate);
        army = null;
        beyond = new Beyond();
        store = GateStore.of(gate.blocks());
        spoils = new Spoils();
        haul = new Haul();
        war = new War(WorldPlan.of(world.world()), world.world().seed() ^ world.past().beaten() * SEED_AGAIN, 0, world.past());
    }

    private Waged(long id, War war, List<Gate> gates, GateStore store, Spoils spoils, List<Kind> kinds, List<Arrival> arrivals, int over, Optional<Haul> haul, long hold,
                  Optional<Beyond> beyond)
    {
        this.id = id;
        this.war = war;
        this.gates.addAll(gates);
        this.store = store;
        this.spoils = spoils;
        this.over = over;
        this.haul = haul.orElseGet(Haul::new);
        this.hold = hold;
        this.beyond = beyond.orElseGet(Beyond::new);
        army = null;
        this.kinds.addAll(kinds);
        this.arrivals.addAll(arrivals);
    }

    public long id()
    {
        return id;
    }

    public War war()
    {
        return war;
    }

    public int pace()
    {
        return pace;
    }

    /** @param pace seconds of the war that pass in one */
    public void setPace(int pace)
    {
        this.pace = pace;
    }

    /** Whose war it is, whose mates may fight it with them. */
    public UUID owner()
    {
        return Objects.requireNonNull(owner);
    }

    Waged of(UUID owner)
    {
        this.owner = owner;
        return this;
    }

    public List<Gate> gates()
    {
        return List.copyOf(gates);
    }

    /** Whether it is fought through portals rather than started by command. */
    public boolean through()
    {
        return !gates.isEmpty();
    }

    public boolean through(GlobalPos core)
    {
        return gates.stream().anyMatch(gate -> gate.core.equals(core));
    }

    /** Whether a player's own portal is one of those it is fought through. */
    public boolean through(UUID player)
    {
        return gates.stream().anyMatch(gate -> gate.by.filter(player::equals).isPresent());
    }

    /** Its world's number among those adrift near whom it belongs to, or 0 with no portal onto it. */
    public int number()
    {
        return gates.isEmpty() ? 0 : gates.getFirst().number;
    }

    void join(Gate gate)
    {
        gates.add(gate);
        fit();
    }

    void part(GlobalPos core)
    {
        gates.removeIf(gate -> gate.core.equals(core));
        fit();
    }

    private void fit()
    {
        store.fit(gates.stream().mapToInt(Gate::blocks).sum());
    }

    /** The number of the hold it pays into. */
    public long hold()
    {
        return hold;
    }

    public void setHold(long hold)
    {
        this.hold = hold;
    }

    public Beyond beyond()
    {
        return beyond;
    }

    /** Whoever's squads fought its champion, or whose war it is where nobody's did. */
    public List<UUID> slayers()
    {
        var slayers = war.championFoes().stream().filter(score -> score < kinds.size()).flatMap(score -> kinds.get(score).by.stream()).distinct().toList();
        return slayers.isEmpty() ? List.of(owner()) : slayers;
    }

    public GateStore store()
    {
        return store;
    }

    public Spoils spoils()
    {
        return spoils;
    }

    public Haul haul()
    {
        return haul;
    }

    public int haulAsks()
    {
        return HaulBalance.asks(war.plan().spec().size());
    }

    /** What there is to tell of hauling it, once all its land is held through a portal. */
    public Optional<HaulSight> haulSight()
    {
        return !through() || war.outcome() == War.Outcome.LOST || !won() && war.heldShare() < 1 ? Optional.empty() : Optional.of(haul.sight(haulAsks(), won()));
    }

    /** Has it hauled in once whatever its land still owes is paid, which it owes at once. */
    public boolean callHaul()
    {
        if (!through() || !won() || !haul.call(haulAsks()))
            return false;
        spoils.hasten(war);
        return true;
    }

    public boolean fought()
    {
        return war.outcome() == War.Outcome.FOUGHT;
    }

    public boolean won()
    {
        return war.outcome() == War.Outcome.WON;
    }

    int over()
    {
        return over;
    }

    /** Whether it keeps another war from being begun: one being fought, or a world won through a portal and not hauled in yet. */
    public boolean counts()
    {
        return fought() || through() && won() && !haul.given();
    }

    /** Essence its portals pass in a second at most. */
    public double pours()
    {
        return gates.stream().mapToDouble(Gate::pours).sum();
    }

    /** Has its land drink twice as fast of what one of its portals passes, or as it did. */
    public void deepen(GlobalPos core, boolean deep)
    {
        gates.replaceAll(gate -> gate.core.equals(core) && gate.deep != deep ? new Gate(core, gate.blocks, gate.number, gate.by, deep) : gate);
    }

    public boolean deep()
    {
        return gates.stream().anyMatch(Gate::deep);
    }

    /** What room is left for whoever else would cross, in the width of a Small body. */
    public int room()
    {
        return war.room() - arrivals.stream().mapToInt(arrival -> Troop.room(arrival.bodies())).sum();
    }

    /** What each of the army's squads is called, by the number of its kind, blank for those nobody named. */
    public List<String> names()
    {
        return kinds.stream().map(Kind::name).toList();
    }

    /** How it went, once it is over. */
    public Optional<Account> account()
    {
        if (account == null && !fought())
            account = war.account(this::role);
        return Optional.ofNullable(account);
    }

    private @Nullable Role role(int score)
    {
        if (army != null)
            return army.scores().get(score).doctrine().role();
        return score >= 0 && score < kinds.size() ? kinds.get(score).doctrine().role() : null;
    }

    /** Has a squad of somebody's come out on the landing. */
    public void arrive(List<Troop> bodies, Doctrine doctrine, String name, Optional<UUID> by)
    {
        if (!fought() || bodies.isEmpty())
            return;
        // Alike squads list their bodies alike, whoever fell in first
        arrivals.add(new Arrival(bodies.stream().sorted(Comparator.comparing(Troop::name).thenComparing(Troop::toString)).toList(), doctrine, name, by));
        settle();
    }

    private void settle()
    {
        arrivals.removeIf(arrival -> war.land(arrival.bodies(), arrival.doctrine(), number(arrival.kind())));
    }

    private int number(Kind kind)
    {
        if (!kinds.contains(kind))
            kinds.add(kind);
        return kinds.indexOf(kind);
    }

    public void run(int seconds)
    {
        for (int second = 0; second < seconds; second++)
        {
            if (through())
                spoils.step(war);
            if (!fought())
            {
                over++;
                haul.step();
                continue;
            }
            if (army != null)
                send(army);
            settle();
            if (through())
            {
                war.deepen(deep());
                war.pour(store.pours(pours()));
            }
            double drunk = war.essenceDrunk();
            war.step();
            if (through())
                store.pay(war.essenceDrunk() - drunk);
        }
    }

    /** Lands the squads of an army that comes by itself as fast as one line would make them. */
    private void send(ReviewArmy army)
    {
        made = Math.min(made + 1, ReviewArmy.MOST_WAITING);
        int score = next % army.scores().size();
        var squad = army.scores().get(score);
        if (made < squad.seconds() || !war.land(squad.bodies(), squad.doctrine(), score))
            return;
        made -= squad.seconds();
        next++;
    }
}
