package net.voxelindustry.voidheart.common.content.rune.mark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.rune.Rune;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Graven Marks in every tamed creature's flesh and who bore them, kept here so the owner's tolerance knows them wherever the creature is. A creature's
 * marks go with its death; one taken by another owner keeps marks its first owner bears, which then never answer for the new one.
 */
public final class PetMarkRoster extends SavedData
{
    /** Whose marks a creature carries, oldest first. */
    public record Entry(UUID owner, BodyMarks marks)
    {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(Entry::owner),
                BodyMarks.CODEC.fieldOf("marks").forGetter(Entry::marks)
        ).apply(instance, Entry::new));
    }

    public static final Codec<PetMarkRoster> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC).xmap(PetMarkRoster::new, roster -> roster.pets);

    public static final SavedDataType<PetMarkRoster> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "pet_marks"), PetMarkRoster::new, CODEC, null);

    private final Map<UUID, Entry> pets;

    public PetMarkRoster()
    {
        this(Map.of());
    }

    private PetMarkRoster(Map<UUID, Entry> pets)
    {
        this.pets = new HashMap<>(pets);
    }

    public static PetMarkRoster get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The marks in this creature's flesh, oldest first, and who bears them, if it carries any. */
    public Optional<Entry> of(UUID pet)
    {
        return Optional.ofNullable(pets.get(pet));
    }

    /** The marks this creature carries for this owner, none when it carries another's. */
    public List<Rune> marksOf(UUID pet, UUID owner)
    {
        var entry = pets.get(pet);
        return entry != null && entry.owner().equals(owner) ? entry.marks().marks() : List.of();
    }

    /** Graves a mark into the creature's flesh, borne by this owner; refused when it carries marks another bears. */
    public boolean engrave(UUID pet, UUID owner, Rune mark)
    {
        var entry = pets.get(pet);
        if (entry != null && !entry.owner().equals(owner))
            return false;
        pets.put(pet, new Entry(owner, (entry == null ? BodyMarks.NONE : entry.marks()).with(mark)));
        setDirty();
        return true;
    }

    /** Scours the newest mark from the creature; the mark scoured, or empty when it carries none. */
    public Optional<Rune> scourNewest(UUID pet)
    {
        var entry = pets.get(pet);
        if (entry == null)
            return Optional.empty();
        var left = entry.marks().withoutNewest();
        if (left.isEmpty())
            pets.remove(pet);
        else
            pets.put(pet, new Entry(entry.owner(), left));
        setDirty();
        return Optional.of(entry.marks().marks().getLast());
    }

    /** Forgets the creature's marks, as it dies. */
    public void forget(UUID pet)
    {
        if (pets.remove(pet) != null)
            setDirty();
    }

    /** What the marks in every creature this owner bears weigh together, held back from their tolerance. */
    public int weightOf(UUID owner)
    {
        return pets.values().stream().filter(entry -> entry.owner().equals(owner)).mapToInt(entry -> MarkRules.weight(entry.marks().marks())).sum();
    }
}
