package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a rune is put on. The carrier decides the largest slate it takes, which triggers it offers and how much of its element it holds; a carrier with a
 * default trigger needs no trigger glyph.
 * <p>
 * The mod's own stand as the constants here, each backed by a {@link BuiltInCarrier} that code switches over through {@link #kind()}; an addon's carrier has
 * no kind and answers only when its addon fires it, through {@link RuneTriggers}. There is one instance per id, so carriers compare with {@code ==}.
 */
public final class RuneCarrier
{
    private static final List<RuneCarrier>            ALL   = new ArrayList<>();
    private static final Map<Identifier, RuneCarrier> BY_ID = new ConcurrentHashMap<>();

    public static final RuneCarrier STAFF         = builtIn(BuiltInCarrier.STAFF);
    public static final RuneCarrier WEAPON        = builtIn(BuiltInCarrier.WEAPON);
    public static final RuneCarrier ARMOR         = builtIn(BuiltInCarrier.ARMOR);
    public static final RuneCarrier VOID_ARMOR    = builtIn(BuiltInCarrier.VOID_ARMOR);
    public static final RuneCarrier ASSAULT_STAFF = builtIn(BuiltInCarrier.ASSAULT_STAFF);
    public static final RuneCarrier BODY          = builtIn(BuiltInCarrier.BODY);
    public static final RuneCarrier FACE          = builtIn(BuiltInCarrier.FACE);
    public static final RuneCarrier COMPLEX_NODE  = builtIn(BuiltInCarrier.COMPLEX_NODE);

    private final Identifier               id;
    private final @Nullable BuiltInCarrier kind;
    private final SlateSize                largest;
    private final List<Identifier>         triggerIds;
    private final @Nullable Identifier     defaultTriggerId;
    private final int                      charge;
    private final @Nullable TagKey<Item>   items;

    // An addon's triggers are named by id and found once every addon has registered, since a trigger may be another addon's
    private volatile @Nullable Set<Glyph> triggers;
    private volatile @Nullable Glyph      defaultTrigger;

    private RuneCarrier(Identifier id, @Nullable BuiltInCarrier kind, SlateSize largest, List<Identifier> triggerIds, @Nullable Identifier defaultTriggerId,
                        int charge, @Nullable TagKey<Item> items)
    {
        this.id = id;
        this.kind = kind;
        this.largest = largest;
        this.triggerIds = List.copyOf(triggerIds);
        this.defaultTriggerId = defaultTriggerId;
        this.charge = charge;
        this.items = items;
    }

    private static RuneCarrier builtIn(BuiltInCarrier kind)
    {
        var carrier = new RuneCarrier(Identifier.fromNamespaceAndPath(MODID, kind.getSerializedName()), kind, kind.largest,
                kind.triggers.stream().map(Glyph::id).toList(), kind.defaultTrigger == null ? null : kind.defaultTrigger.id(), kind.charge, null);
        carrier.triggers = Collections.unmodifiableSet(new TreeSet<>(kind.triggers));
        carrier.defaultTrigger = kind.defaultTrigger;
        add(carrier);
        return carrier;
    }

    /**
     * Makes a carrier of an addon's. Only {@link RuneCarriers} calls it, which also puts it in the game's registry.
     */
    static synchronized RuneCarrier create(Identifier id, SlateSize largest, List<Identifier> triggers, @Nullable Identifier defaultTrigger, int charge,
                                           TagKey<Item> items)
    {
        if (BY_ID.containsKey(id))
            throw new IllegalArgumentException("A rune carrier " + id + " is already registered");
        var carrier = unlisted(id, largest, triggers, defaultTrigger, charge, items);
        add(carrier);
        return carrier;
    }

    /**
     * Makes an addon's carrier without listing it among {@link #values()}, for tests that must not leave it behind for others.
     */
    static RuneCarrier unlisted(Identifier id, SlateSize largest, List<Identifier> triggers, @Nullable Identifier defaultTrigger, int charge,
                                @Nullable TagKey<Item> items)
    {
        if (triggers.isEmpty())
            throw new IllegalArgumentException("Rune carrier " + id + " offers no trigger");
        if (defaultTrigger != null && !triggers.contains(defaultTrigger))
            throw new IllegalArgumentException("Rune carrier " + id + "'s default trigger " + defaultTrigger + " isn't among those it offers");
        if (charge < 0)
            throw new IllegalArgumentException("Rune carrier " + id + " holds a negative charge");
        return new RuneCarrier(id, null, largest, triggers, defaultTrigger, charge, items);
    }

    /**
     * Makes an addon's carrier offering glyphs already in hand, without listing it, for tests whose glyphs are never listed either.
     */
    static RuneCarrier unlisted(Identifier id, SlateSize largest, Set<Glyph> triggers, @Nullable Glyph defaultTrigger, int charge)
    {
        var carrier = unlisted(id, largest, triggers.stream().map(Glyph::id).toList(), defaultTrigger == null ? null : defaultTrigger.id(), charge, null);
        carrier.triggers = Collections.unmodifiableSet(new TreeSet<>(triggers));
        carrier.defaultTrigger = defaultTrigger;
        return carrier;
    }

    private static void add(RuneCarrier carrier)
    {
        ALL.add(carrier);
        BY_ID.put(carrier.id, carrier);
    }

    /** Every carrier, the mod's own first in their order, then addons' in the order they were registered. */
    public static RuneCarrier[] values()
    {
        return ALL.toArray(RuneCarrier[]::new);
    }

    public static List<RuneCarrier> all()
    {
        return Collections.unmodifiableList(ALL);
    }

    public static @Nullable RuneCarrier byId(Identifier id)
    {
        return BY_ID.get(id);
    }

    public Identifier id()
    {
        return id;
    }

    /** The mod's own carrier this is, or null for an addon's. */
    public @Nullable BuiltInCarrier kind()
    {
        return kind;
    }

    public SlateSize largest()
    {
        return largest;
    }

    public Set<Glyph> triggers()
    {
        var found = triggers;
        if (found == null)
            found = resolve().triggers;
        return found;
    }

    public @Nullable Glyph defaultTrigger()
    {
        if (triggers == null)
            resolve();
        return defaultTrigger;
    }

    /**
     * Finds the trigger glyphs an addon's carrier names.
     *
     * @throws IllegalStateException when one names no trigger glyph
     */
    RuneCarrier resolve()
    {
        if (triggers != null)
            return this;
        var found = new TreeSet<Glyph>();
        for (var trigger : triggerIds)
            found.add(trigger(trigger));
        defaultTrigger = defaultTriggerId == null ? null : trigger(defaultTriggerId);
        triggers = Collections.unmodifiableSet(found);
        return this;
    }

    private Glyph trigger(Identifier trigger)
    {
        var glyph = Glyph.byId(trigger);
        if (glyph == null)
            throw new IllegalStateException("Rune carrier " + id + " offers " + trigger + ", which is no glyph");
        if (glyph.role() != GlyphRole.TRIGGER)
            throw new IllegalStateException("Rune carrier " + id + " offers " + trigger + ", which is no trigger");
        // The mod's own triggers answer only through its own hooks, which never watch an addon's carrier
        if (glyph.kind() != null)
            throw new IllegalStateException("Rune carrier " + id + " offers " + trigger + ", which only VoidHeart's own carriers answer");
        return glyph;
    }

    /** How much of its rune's element it holds; 0 for one paid from something else, such as the frame a Rune Mount is set in. */
    public int charge()
    {
        return charge;
    }

    /** Whether it is laid in the world rather than held or worn. */
    public boolean laid()
    {
        return kind != null && kind.laid();
    }

    /** The items an addon's carrier is, or null for the mod's own, which are found by their items. */
    public @Nullable TagKey<Item> items()
    {
        return items;
    }

    @Override
    public String toString()
    {
        return id.toString();
    }
}
