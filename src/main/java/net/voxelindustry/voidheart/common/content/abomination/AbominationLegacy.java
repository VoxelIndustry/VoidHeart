package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The creatures each maker has lost, newest first: what each was, how long it lived and what it died of, for the organ's Legacy list. One grown back from
 * its Perennial Seed is taken off it again.
 */
public final class AbominationLegacy extends SavedData
{
    /** How many losses are remembered for each maker; the oldest is forgotten past it. */
    public static final int REMEMBERED = 50;

    private static final Logger LOGGER           = LogUtils.getLogger();
    private static final long   TICKS_PER_MINUTE = 20 * 60;

    /**
     * @param cause what it died of, a whole sentence naming it, as its loss was told in chat
     * @param lived the ticks from its making to its death, empty for one made before they were counted
     * @param life  what it remembered of its life, oldest first, each at the age it was then
     */
    public record Entry(UUID body, AbominationDesign design, Optional<String> name, Component cause, Optional<Long> lived,
                        List<AbominationMemoir.Event> life)
    {
        String called()
        {
            return AbominationDeaths.called(design.size(), name.orElse("")).getString();
        }

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("body").forGetter(Entry::body),
                AbominationDesign.CODEC.fieldOf("design").forGetter(Entry::design),
                Codec.STRING.optionalFieldOf("name").forGetter(Entry::name),
                ComponentSerialization.CODEC.fieldOf("cause").forGetter(Entry::cause),
                Codec.LONG.optionalFieldOf("lived").forGetter(Entry::lived),
                AbominationMemoir.Event.LIST_CODEC.optionalFieldOf("life", List.of()).forGetter(Entry::life)
        ).apply(instance, Entry::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, List<Entry>> LIST_STREAM_CODEC =
                ByteBufCodecs.fromCodecWithRegistries(CODEC).apply(ByteBufCodecs.list(REMEMBERED));
    }

    // One that no longer reads, such as a body of a removed addon's form, is dropped without the others
    private static final Codec<List<Entry>> ENTRIES = Entry.CODEC.listOf().promotePartial(error -> LOGGER.warn("Forgetting a lost creature: {}", error));

    public static final Codec<AbominationLegacy> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ENTRIES).fieldOf("lost")
            .xmap(AbominationLegacy::new, legacy -> legacy.lost).codec();

    public static final SavedDataType<AbominationLegacy> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "abomination_legacy"),
            AbominationLegacy::new,
            CODEC,
            null);

    private final Map<UUID, List<Entry>> lost;

    public AbominationLegacy()
    {
        this(Map.of());
    }

    private AbominationLegacy(Map<UUID, List<Entry>> lost)
    {
        this.lost = new HashMap<>(lost);
    }

    public static AbominationLegacy get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** What this maker has lost, newest first. */
    public List<Entry> of(UUID maker)
    {
        return lost.getOrDefault(maker, List.of());
    }

    public Optional<Entry> find(UUID maker, UUID body)
    {
        return of(maker).stream().filter(entry -> entry.body().equals(body)).findFirst();
    }

    public void record(UUID maker, Entry entry)
    {
        var entries = new ArrayList<Entry>();
        entries.add(entry);
        of(maker).stream().filter(older -> !older.body().equals(entry.body())).limit(REMEMBERED - 1).forEach(entries::add);
        lost.put(maker, List.copyOf(entries));
        setDirty();
    }

    /** The names this maker's lost creatures go by, newest first, one never named going by its kind. */
    public List<String> names(UUID maker)
    {
        return of(maker).stream().map(Entry::called).distinct().toList();
    }

    /** The last creature this maker lost that went by this name, in any case. */
    public Optional<Entry> named(UUID maker, String name)
    {
        return of(maker).stream().filter(entry -> entry.called().equalsIgnoreCase(name.strip())).findFirst();
    }

    /** Takes a body off its maker's list, as it lives again. */
    public void forget(UUID maker, UUID body)
    {
        if (find(maker, body).isEmpty())
            return;
        lost.put(maker, of(maker).stream().filter(entry -> !entry.body().equals(body)).toList());
        setDirty();
    }

    /** A length of life in its two largest units, in the time the world ran. */
    public static Component lifespan(long ticks)
    {
        long minutes = Math.max(0, ticks) / TICKS_PER_MINUTE;
        long hours = minutes / 60;
        if (minutes == 0)
            return Component.translatable("voidheart.organ.legacy.span.moment");
        if (hours == 0)
            return Component.translatable("voidheart.organ.legacy.span.minutes", minutes);
        if (hours < 24)
            return Component.translatable("voidheart.organ.legacy.span.hours", hours, minutes % 60);
        return Component.translatable("voidheart.organ.legacy.span.days", hours / 24, hours % 24);
    }
}
