package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.rune.behaviour.ElementBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.FormBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.GlyphBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.TemperBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.TriggerBehaviour;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A piece of a rune, laid on a slate as a shape that turns but never mirrors. Its weight counts against the inscriber's bearable strain, from {@link RuneBalance}.
 * <p>
 * The mod's own glyphs stand as the constants here, each backed by a {@link BuiltInGlyph} that code switches over through {@link #kind()}; an addon's glyph
 * has no kind. There is one instance per id, so glyphs compare with {@code ==}, and every glyph is also in the game's registry, see {@link Glyphs}, whose ids
 * are what a glyph is sent as. Its {@link #index()} only orders glyphs on this side and keys what is kept per glyph here.
 */
public final class Glyph implements StringRepresentable, Comparable<Glyph>
{
    private static final List<Glyph>            ALL   = new ArrayList<>();
    private static final Map<Identifier, Glyph> BY_ID = new ConcurrentHashMap<>();

    public static final Glyph FIERY      = builtIn(BuiltInGlyph.FIERY);
    public static final Glyph STILLNESS  = builtIn(BuiltInGlyph.STILLNESS);
    public static final Glyph SUFFERING  = builtIn(BuiltInGlyph.SUFFERING);
    public static final Glyph CONTRAVOID = builtIn(BuiltInGlyph.CONTRAVOID);
    public static final Glyph VOID       = builtIn(BuiltInGlyph.VOID);
    public static final Glyph OFFERING   = builtIn(BuiltInGlyph.OFFERING);
    public static final Glyph TOUCH      = builtIn(BuiltInGlyph.TOUCH);
    public static final Glyph BOLT       = builtIn(BuiltInGlyph.BOLT);
    public static final Glyph BEAM       = builtIn(BuiltInGlyph.BEAM);
    public static final Glyph CHAIN      = builtIn(BuiltInGlyph.CHAIN);
    public static final Glyph BURST      = builtIn(BuiltInGlyph.BURST);
    public static final Glyph WARD       = builtIn(BuiltInGlyph.WARD);
    public static final Glyph CAST       = builtIn(BuiltInGlyph.CAST);
    public static final Glyph STRIKE     = builtIn(BuiltInGlyph.STRIKE);
    public static final Glyph KILL       = builtIn(BuiltInGlyph.KILL);
    public static final Glyph WOUND      = builtIn(BuiltInGlyph.WOUND);
    public static final Glyph BRINK      = builtIn(BuiltInGlyph.BRINK);
    public static final Glyph FALL       = builtIn(BuiltInGlyph.FALL);
    public static final Glyph HEARTBREAK = builtIn(BuiltInGlyph.HEARTBREAK);
    public static final Glyph TREAD      = builtIn(BuiltInGlyph.TREAD);
    public static final Glyph GAZE       = builtIn(BuiltInGlyph.GAZE);
    public static final Glyph APPROACH   = builtIn(BuiltInGlyph.APPROACH);
    public static final Glyph HARM       = builtIn(BuiltInGlyph.HARM);
    public static final Glyph SIGNAL     = builtIn(BuiltInGlyph.SIGNAL);
    public static final Glyph ANSWER     = builtIn(BuiltInGlyph.ANSWER);
    public static final Glyph CONCORD    = builtIn(BuiltInGlyph.CONCORD);
    public static final Glyph TIDE       = builtIn(BuiltInGlyph.TIDE);
    public static final Glyph REST       = builtIn(BuiltInGlyph.REST);
    public static final Glyph CHANGE     = builtIn(BuiltInGlyph.CHANGE);
    public static final Glyph SEARING    = builtIn(BuiltInGlyph.SEARING);
    public static final Glyph STILL      = builtIn(BuiltInGlyph.STILL);
    public static final Glyph WRUNG      = builtIn(BuiltInGlyph.WRUNG);
    public static final Glyph DEEP       = builtIn(BuiltInGlyph.DEEP);
    public static final Glyph SCOURED    = builtIn(BuiltInGlyph.SCOURED);
    public static final Glyph CLEAR      = builtIn(BuiltInGlyph.CLEAR);
    public static final Glyph FOULED     = builtIn(BuiltInGlyph.FOULED);
    public static final Glyph BLOCK      = builtIn(BuiltInGlyph.BLOCK);
    public static final Glyph ITEM       = builtIn(BuiltInGlyph.ITEM);
    public static final Glyph HUNGER     = builtIn(BuiltInGlyph.HUNGER);
    public static final Glyph GULLET     = builtIn(BuiltInGlyph.GULLET);
    public static final Glyph GLUT       = builtIn(BuiltInGlyph.GLUT);
    public static final Glyph TEETH      = builtIn(BuiltInGlyph.TEETH);
    public static final Glyph TILTH      = builtIn(BuiltInGlyph.TILTH);
    public static final Glyph VERDANT    = builtIn(BuiltInGlyph.VERDANT);

    /** An id, where one without a namespace is the mod's own, as saves and data name them. */
    public static final Codec<Glyph> CODEC = Codec.STRING.comapFlatMap(Glyph::read, Glyph::getSerializedName);

    private final Identifier             id;
    private final @Nullable BuiltInGlyph kind;
    private final GlyphRole              role;
    private final @Nullable CrystalHabit habit;
    private final ComponentShape         shape;
    private final @Nullable Identifier   counterpart;
    private final boolean                profane;
    private final int                    weight;
    private final int                    index;
    private final @Nullable FormDelivery   delivery;
    private final @Nullable GlyphBehaviour behaviour;

    private Glyph(Identifier id, @Nullable BuiltInGlyph kind, GlyphRole role, @Nullable CrystalHabit habit, ComponentShape shape, @Nullable Identifier counterpart,
                  boolean profane, int weight, int index, @Nullable FormDelivery delivery, @Nullable GlyphBehaviour behaviour)
    {
        this.delivery = delivery;
        this.behaviour = behaviour;
        this.id = id;
        this.kind = kind;
        this.role = role;
        this.habit = habit;
        this.shape = shape;
        this.counterpart = counterpart;
        this.profane = profane;
        this.weight = weight;
        this.index = index;
    }

    private static Glyph builtIn(BuiltInGlyph kind)
    {
        var counterpart = kind.counterpart();
        var glyph = new Glyph(Identifier.fromNamespaceAndPath(MODID, kind.getSerializedName()), kind, kind.role(), kind.habit(), kind.shape(),
                counterpart == null ? null : Identifier.fromNamespaceAndPath(MODID, counterpart.getSerializedName()), counterpart != null || kind == BuiltInGlyph.FOULED,
                RuneBalance.weight(kind), ALL.size(), FormDelivery.of(kind), null);
        add(glyph);
        return glyph;
    }

    /**
     * Makes a glyph of an addon's. Only {@link Glyphs} calls it, which also puts it in the game's registry.
     */
    static synchronized Glyph create(Identifier id, GlyphRole role, @Nullable CrystalHabit habit, ComponentShape shape, @Nullable Identifier counterpart,
                                     boolean profane, int weight, @Nullable FormDelivery delivery, GlyphBehaviour behaviour)
    {
        if (BY_ID.containsKey(id))
            throw new IllegalArgumentException("A glyph " + id + " is already registered");
        var glyph = unlisted(id, role, habit, shape, counterpart, profane, weight, delivery, behaviour, ALL.size());
        add(glyph);
        return glyph;
    }

    /**
     * Makes an addon's glyph without listing it among {@link #values()} or by its id, for tests that must not leave it behind for others.
     */
    static Glyph unlisted(Identifier id, GlyphRole role, @Nullable CrystalHabit habit, ComponentShape shape, @Nullable Identifier counterpart, boolean profane,
                          int weight, @Nullable FormDelivery delivery, GlyphBehaviour behaviour, int index)
    {
        boolean fits = switch (role)
        {
            case ELEMENT -> behaviour instanceof ElementBehaviour;
            case FORM -> behaviour instanceof FormBehaviour && delivery != null;
            case TEMPER -> behaviour instanceof TemperBehaviour && habit != null;
            case TRIGGER -> behaviour instanceof TriggerBehaviour;
            // What a target reaches is the mod's own to say
            case TARGET -> false;
        };
        if (!fits)
            throw new IllegalArgumentException("A glyph " + id + " of role " + role + " can't be made from " + behaviour + (role == GlyphRole.FORM ? " and " + delivery : ""));
        if (role != GlyphRole.FORM && delivery != null)
            throw new IllegalArgumentException("Only a form has a delivery, not " + id);
        return new Glyph(id, null, role, habit, shape, counterpart, profane, weight, index, delivery, behaviour);
    }

    private static void add(Glyph glyph)
    {
        ALL.add(glyph);
        BY_ID.put(glyph.id, glyph);
    }

    /**
     * Every glyph, the mod's own first in the order of {@link BuiltInGlyph}, then each addon's in the order it was registered.
     */
    public static Glyph[] values()
    {
        return ALL.toArray(Glyph[]::new);
    }

    public static List<Glyph> all()
    {
        return List.copyOf(ALL);
    }

    public static @Nullable Glyph byId(Identifier id)
    {
        return BY_ID.get(id);
    }

    public static Glyph of(BuiltInGlyph kind)
    {
        return Objects.requireNonNull(BY_ID.get(Identifier.fromNamespaceAndPath(MODID, kind.getSerializedName())));
    }

    private static DataResult<Glyph> read(String name)
    {
        var id = name.indexOf(':') < 0 ? Identifier.tryBuild(MODID, name) : Identifier.tryParse(name);
        var glyph = id == null ? null : BY_ID.get(id);
        return glyph == null ? DataResult.error(() -> "No glyph " + name) : DataResult.success(glyph);
    }

    /** As saves and data name it: a bare name is the mod's own. */
    public static @Nullable Glyph parse(String name)
    {
        return read(name).result().orElse(null);
    }

    public Identifier id()
    {
        return id;
    }

    /**
     * The mod's own glyph this is, for code switching over them, or null for an addon's.
     */
    public @Nullable BuiltInGlyph kind()
    {
        return kind;
    }

    public boolean isBuiltIn()
    {
        return kind != null;
    }

    /** Where it stands among {@link #values()}: the same for the mod's own on every side, and only ever compared or kept by on this side. */
    public int index()
    {
        return index;
    }

    public GlyphRole role()
    {
        return role;
    }

    /**
     * How a form carries its rune, which code asks rather than which form it is. Null for every other role.
     */
    public @Nullable FormDelivery delivery()
    {
        return delivery;
    }

    /**
     * What an addon's element does, which code switching over the mod's own asks where the glyph has no kind.
     *
     * @throws IllegalStateException for any glyph but an addon's element
     */
    public ElementBehaviour element()
    {
        if (behaviour instanceof ElementBehaviour element)
            return element;
        throw new IllegalStateException(this + " is not an addon's element");
    }

    /** An addon's form's behaviour, nothing for the mod's own and every other glyph. */
    public FormBehaviour form()
    {
        return behaviour instanceof FormBehaviour form ? form : FormBehaviour.NONE;
    }

    /** An addon's temper's behaviour, or null for the mod's own and every other glyph. */
    public @Nullable TemperBehaviour temper()
    {
        return behaviour instanceof TemperBehaviour temper ? temper : null;
    }

    /**
     * The crystal habit a temper is paid in, a shard of it per inscription. Null for every other role.
     */
    public @Nullable CrystalHabit habit()
    {
        return habit;
    }

    public ComponentShape shape()
    {
        return shape;
    }

    /**
     * The ley glyph a profane glyph doubles, or null for a glyph of the ley script itself.
     */
    public @Nullable Glyph counterpart()
    {
        return counterpart == null ? null : BY_ID.get(counterpart);
    }

    /**
     * The glyph itself, or for a profane glyph the ley glyph it doubles, which answers wherever only the ley script is understood.
     */
    public Glyph ley()
    {
        var counterpart = counterpart();
        return counterpart == null ? this : counterpart;
    }

    /**
     * Whether it is a stroke of the script turned to worship, which corrupts its user each time its rune answers: the Deities' glyphs and the mosaic's Fouled.
     */
    public boolean profane()
    {
        return profane;
    }

    public int weight()
    {
        return weight;
    }

    public static List<Glyph> of(GlyphRole role)
    {
        return ALL.stream().filter(glyph -> glyph.role == role).toList();
    }

    /** The translation key of its name. */
    public String translationKey()
    {
        return id.getNamespace() + ".glyph." + id.getPath();
    }

    /** Its name in saves and data: the bare name for the mod's own, as before addons could add any, and the full id for an addon's. */
    @Override
    public String getSerializedName()
    {
        return kind != null ? id.getPath() : id.toString();
    }

    /** As {@link BuiltInGlyph#name()} for the mod's own, the upper case name. */
    public String name()
    {
        return kind != null ? kind.name() : id.toString();
    }

    @Override
    public int compareTo(Glyph other)
    {
        return Integer.compare(index, other.index);
    }

    @Override
    public String toString()
    {
        return name();
    }
}
