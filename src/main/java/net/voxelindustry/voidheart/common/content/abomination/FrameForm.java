package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a frame is made of: its body's numbers, skin and voice, the essence a making of it draws and the piece the organ plays for it.
 * <p>
 * The mod's own stand as the constants here, each backed by a {@link BuiltInForm} that code tells apart through {@link #kind()}; an addon's form has no
 * kind and answers through its {@link FormBehaviour}. There is one instance per id, so forms compare with {@code ==}, and every form is also in the game's
 * registry, see {@link FrameForms}, whose ids are what a body's form is sent as.
 */
public final class FrameForm implements Comparable<FrameForm>
{
    private static final List<FrameForm>            ALL   = new ArrayList<>();
    private static final Map<Identifier, FrameForm> BY_ID = new ConcurrentHashMap<>();

    public static final FrameForm FLESH = builtIn(BuiltInForm.FLESH);
    public static final FrameForm EARTH = builtIn(BuiltInForm.EARTH);
    public static final FrameForm METAL = builtIn(BuiltInForm.METAL);
    public static final FrameForm WRAITH = builtIn(BuiltInForm.WRAITH);

    /** An id, where one without a namespace is the mod's own, as saves name them. */
    public static final Codec<FrameForm> CODEC = Codec.STRING.comapFlatMap(FrameForm::read, FrameForm::getSerializedName);

    private final Identifier              id;
    private final @Nullable BuiltInForm   kind;
    private final Identifier              score;
    private final @Nullable FormBehaviour behaviour;
    private final int                     index;

    private FrameForm(Identifier id, @Nullable BuiltInForm kind, Identifier score, @Nullable FormBehaviour behaviour, int index)
    {
        this.id = id;
        this.kind = kind;
        this.score = score;
        this.behaviour = behaviour;
        this.index = index;
    }

    private static FrameForm builtIn(BuiltInForm kind)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, kind.getSerializedName());
        var form = new FrameForm(id, kind, id, null, ALL.size());
        add(form);
        return form;
    }

    /** Makes a form of an addon's. Only {@link FrameForms} calls it, which also puts it in the game's registry. */
    static synchronized FrameForm create(Identifier id, Identifier score, FormBehaviour behaviour)
    {
        if (BY_ID.containsKey(id))
            throw new IllegalArgumentException("A frame form " + id + " is already registered");
        var form = unlisted(id, score, behaviour, ALL.size());
        add(form);
        return form;
    }

    /** Makes an addon's form without listing it among {@link #values()}, for tests that must not leave it behind for others. */
    static FrameForm unlisted(Identifier id, Identifier score, FormBehaviour behaviour, int index)
    {
        return new FrameForm(id, null, score, behaviour, index);
    }

    private static void add(FrameForm form)
    {
        ALL.add(form);
        BY_ID.put(form.id, form);
    }

    private static DataResult<FrameForm> read(String name)
    {
        var id = Identifier.tryParse(name.contains(":") ? name : MODID + ":" + name);
        var form = id == null ? null : BY_ID.get(id);
        return form == null ? DataResult.error(() -> "Unknown frame form: " + name) : DataResult.success(form);
    }

    /** Every form, the mod's own first in their order, then addons' in the order they were registered. */
    public static FrameForm[] values()
    {
        return ALL.toArray(FrameForm[]::new);
    }

    public static List<FrameForm> all()
    {
        return Collections.unmodifiableList(ALL);
    }

    public static @Nullable FrameForm byId(Identifier id)
    {
        return BY_ID.get(id);
    }

    /** The mod's own form of that constant's name, as {@code EARTH}; for tests and review commands. */
    public static FrameForm valueOf(String name)
    {
        var form = BY_ID.get(Identifier.fromNamespaceAndPath(MODID, name.toLowerCase(Locale.ROOT)));
        if (form == null)
            throw new IllegalArgumentException("No frame form " + name);
        return form;
    }

    public Identifier id()
    {
        return id;
    }

    /** The mod's own form this is, or null for an addon's. */
    public @Nullable BuiltInForm kind()
    {
        return kind;
    }

    /** What an addon's form is, or null for the mod's own. */
    public @Nullable FormBehaviour behaviour()
    {
        return behaviour;
    }

    /** The written piece the organ plays for it, see {@code OrganScores}. */
    public Identifier score()
    {
        return score;
    }

    /** Where it stands among {@link #values()}, the same for the mod's own on every side. */
    public int index()
    {
        return index;
    }

    /** Its id as saves write it, bare for the mod's own. */
    public String getSerializedName()
    {
        return id.getNamespace().equals(MODID) ? id.getPath() : id.toString();
    }

    /** {@code <namespace>.abomination.form.<path>}. */
    public String translationKey()
    {
        return id.getNamespace() + ".abomination.form." + id.getPath();
    }

    /** Where its skins and wounds lie, under {@code textures/entity/abomination/}: {@code <namespace>:<path>}. */
    public Identifier texture(String suffix)
    {
        return Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/entity/abomination/" + suffix);
    }

    @Override
    public int compareTo(FrameForm other)
    {
        return Integer.compare(index, other.index);
    }

    @Override
    public String toString()
    {
        return id.toString();
    }
}
