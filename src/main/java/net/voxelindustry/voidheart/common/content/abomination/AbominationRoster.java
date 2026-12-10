package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Which body of each size every maker keeps, so a maker keeps one Small, one Medium and one Large at a time. A place frees when its body dies or is otherwise
 * removed for good; an operator can free a place whose body was lost some other way.
 */
public final class AbominationRoster extends SavedData
{
    private static final Codec<Map<FrameSize, UUID>> PLACES = Codec.unboundedMap(FrameSize.CODEC, UUIDUtil.STRING_CODEC);

    public static final Codec<AbominationRoster> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, PLACES)
            .xmap(AbominationRoster::new, roster -> roster.kept)
            .fieldOf("kept").codec();

    public static final SavedDataType<AbominationRoster> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "abomination_roster"),
            AbominationRoster::new,
            CODEC,
            null);

    private final Map<UUID, Map<FrameSize, UUID>> kept;

    public AbominationRoster()
    {
        this(Map.of());
    }

    private AbominationRoster(Map<UUID, Map<FrameSize, UUID>> kept)
    {
        this.kept = new HashMap<>();
        kept.forEach((maker, places) ->
        {
            var copy = new EnumMap<FrameSize, UUID>(FrameSize.class);
            copy.putAll(places);
            this.kept.put(maker, copy);
        });
    }

    public static AbominationRoster get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Optional<UUID> keptBy(UUID maker, FrameSize size)
    {
        return Optional.ofNullable(kept.getOrDefault(maker, Map.of()).get(size));
    }

    public Map<FrameSize, UUID> placesOf(UUID maker)
    {
        return Map.copyOf(kept.getOrDefault(maker, Map.of()));
    }

    public void keep(UUID maker, FrameSize size, UUID body)
    {
        kept.computeIfAbsent(maker, key -> new EnumMap<>(FrameSize.class)).put(size, body);
        setDirty();
    }

    /** Frees the place this body held, if it still holds it. */
    public void release(UUID maker, FrameSize size, UUID body)
    {
        var places = kept.get(maker);
        if (places == null || !body.equals(places.get(size)))
            return;
        places.remove(size);
        if (places.isEmpty())
            kept.remove(maker);
        setDirty();
    }

    /** Frees a place whatever holds it. */
    public boolean free(UUID maker, FrameSize size)
    {
        var places = kept.get(maker);
        if (places == null || places.remove(size) == null)
            return false;
        if (places.isEmpty())
            kept.remove(maker);
        setDirty();
        return true;
    }
}
