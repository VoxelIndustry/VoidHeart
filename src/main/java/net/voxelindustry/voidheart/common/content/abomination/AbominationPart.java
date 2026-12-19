package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A part built into a body: a look and an ability, a weight on the blood's budget, a research that teaches it and a reagent that pays for it.
 * <p>
 * The mod's own stand as the constants here, each backed by a {@link BuiltInPart} that code tells apart through {@link #kind()}; an addon's part has no kind
 * and acts through its {@link PartBehaviour}. There is one instance per id, so parts compare with {@code ==}, and every part is also in the game's registry,
 * see {@link AbominationParts}, whose ids are what a body's parts are sent as.
 */
public final class AbominationPart implements Comparable<AbominationPart>
{
    private static final List<AbominationPart>            ALL   = new ArrayList<>();
    private static final Map<Identifier, AbominationPart> BY_ID = new ConcurrentHashMap<>();

    public static final AbominationPart LEGS          = builtIn(BuiltInPart.LEGS);
    public static final AbominationPart CLAWS         = builtIn(BuiltInPart.CLAWS);
    public static final AbominationPart MAW           = builtIn(BuiltInPart.MAW);
    public static final AbominationPart POUCH         = builtIn(BuiltInPart.POUCH);
    public static final AbominationPart ARMS          = builtIn(BuiltInPart.ARMS);
    public static final AbominationPart HOOKED_LEGS   = builtIn(BuiltInPart.HOOKED_LEGS);
    public static final AbominationPart FINS          = builtIn(BuiltInPart.FINS);
    public static final AbominationPart WINGS         = builtIn(BuiltInPart.WINGS);
    public static final AbominationPart SADDLE_BACK   = builtIn(BuiltInPart.SADDLE_BACK);
    public static final AbominationPart HORNS         = builtIn(BuiltInPart.HORNS);
    public static final AbominationPart SPINES        = builtIn(BuiltInPart.SPINES);
    public static final AbominationPart SPIT          = builtIn(BuiltInPart.SPIT);
    public static final AbominationPart FEEDING_MOUTH = builtIn(BuiltInPart.FEEDING_MOUTH);
    public static final AbominationPart EYES          = builtIn(BuiltInPart.EYES);
    public static final AbominationPart EARS          = builtIn(BuiltInPart.EARS);
    public static final AbominationPart CARAPACE      = builtIn(BuiltInPart.CARAPACE);
    public static final AbominationPart GRAFT         = builtIn(BuiltInPart.GRAFT);
    public static final AbominationPart BELLOWS       = builtIn(BuiltInPart.BELLOWS);

    /** An id, where one without a namespace is the mod's own, as saves name them. */
    public static final Codec<AbominationPart> CODEC = Codec.STRING.comapFlatMap(AbominationPart::read, AbominationPart::getSerializedName);

    private final Identifier              id;
    private final @Nullable BuiltInPart   kind;
    private final @Nullable PartFamily    family;
    private final int                     weight;
    private final Identifier              research;
    private final @Nullable TagKey<Item>  reagents;
    private final @Nullable PartBehaviour behaviour;
    private final int                     index;

    private AbominationPart(Identifier id, @Nullable BuiltInPart kind, @Nullable PartFamily family, int weight, Identifier research,
                            @Nullable TagKey<Item> reagents, @Nullable PartBehaviour behaviour, int index)
    {
        this.id = id;
        this.kind = kind;
        this.family = family;
        this.weight = weight;
        this.research = research;
        this.reagents = reagents;
        this.behaviour = behaviour;
        this.index = index;
    }

    private static AbominationPart builtIn(BuiltInPart kind)
    {
        var part = new AbominationPart(Identifier.fromNamespaceAndPath(MODID, kind.getSerializedName()), kind, kind.family(), kind.weight(),
                Identifier.fromNamespaceAndPath(MODID, kind.research()), null, null, ALL.size());
        add(part);
        return part;
    }

    /**
     * Makes a part of an addon's. Only {@link AbominationParts} calls it, which also puts it in the game's registry.
     */
    static synchronized AbominationPart create(Identifier id, int weight, Identifier research, TagKey<Item> reagents, PartBehaviour behaviour)
    {
        if (BY_ID.containsKey(id))
            throw new IllegalArgumentException("An abomination part " + id + " is already registered");
        var part = unlisted(id, weight, research, reagents, behaviour, ALL.size());
        add(part);
        return part;
    }

    /**
     * Makes an addon's part without listing it among {@link #values()}, for tests that must not leave it behind for others.
     */
    static AbominationPart unlisted(Identifier id, int weight, Identifier research, @Nullable TagKey<Item> reagents, PartBehaviour behaviour, int index)
    {
        if (weight < 1)
            throw new IllegalArgumentException("Abomination part " + id + " weighs nothing; every part weighs at least 1");
        return new AbominationPart(id, null, null, weight, research, reagents, behaviour, index);
    }

    private static void add(AbominationPart part)
    {
        ALL.add(part);
        BY_ID.put(part.id, part);
    }

    private static DataResult<AbominationPart> read(String name)
    {
        var id = Identifier.tryParse(name.contains(":") ? name : MODID + ":" + name);
        var part = id == null ? null : BY_ID.get(id);
        return part == null ? DataResult.error(() -> "Unknown abomination part: " + name) : DataResult.success(part);
    }

    /** Every part, the mod's own first in their order, then addons' in the order they were registered. */
    public static AbominationPart[] values()
    {
        return ALL.toArray(AbominationPart[]::new);
    }

    public static List<AbominationPart> all()
    {
        return Collections.unmodifiableList(ALL);
    }

    public static @Nullable AbominationPart byId(Identifier id)
    {
        return BY_ID.get(id);
    }

    /** The mod's own part of that constant's name, as {@code CLAWS}; for tests and review commands. */
    public static AbominationPart valueOf(String name)
    {
        var part = BY_ID.get(Identifier.fromNamespaceAndPath(MODID, name.toLowerCase(Locale.ROOT)));
        if (part == null)
            throw new IllegalArgumentException("No abomination part " + name);
        return part;
    }

    /**
     * The part a reagent pays for: the mod's own reagents name theirs, an addon's part names its reagents by a tag.
     */
    public static @Nullable AbominationPart ofReagent(ItemStack stack)
    {
        if (stack.isEmpty())
            return null;
        if (stack.getItem() instanceof ReagentItem reagent)
            return reagent.part();
        // A graft is paid with a scion of the strain it grows
        if (stack.is(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SCION))
            return GRAFT;
        for (var part : ALL)
            if (part.reagents != null && stack.is(part.reagents))
                return part;
        return null;
    }

    public Identifier id()
    {
        return id;
    }

    /** The mod's own part this is, or null for an addon's. */
    public @Nullable BuiltInPart kind()
    {
        return kind;
    }

    /** The family whose research teaches it, or null for an addon's part, which names its research alone. */
    public @Nullable PartFamily family()
    {
        return family;
    }

    /** What it weighs on the blood's budget, and how much more blood it takes. */
    public int weight()
    {
        return weight;
    }

    /** The research that teaches it. */
    public Identifier research()
    {
        return research;
    }

    /** The items that pay for an addon's part, or null for the mod's own, whose reagents name their part. */
    public @Nullable TagKey<Item> reagents()
    {
        return reagents;
    }

    /** What an addon's part does, or null for the mod's own. */
    public @Nullable PartBehaviour behaviour()
    {
        return behaviour;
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

    /** {@code <namespace>.abomination.part.<path>}. */
    public String translationKey()
    {
        return id.getNamespace() + ".abomination.part." + id.getPath();
    }

    @Override
    public int compareTo(AbominationPart other)
    {
        return Integer.compare(index, other.index);
    }

    @Override
    public String toString()
    {
        return id.toString();
    }
}
