package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The abomination parts as a registry of the game, synced, so that a client missing an addon's parts is refused on joining and a body's parts are sent by
 * the ids both sides agree on: as a bit per part's raw id, so there may be at most 64.
 */
public final class AbominationParts
{
    public static final ResourceKey<Registry<AbominationPart>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "abomination_part"));

    /** The most parts there may be: a body's parts are sent as the bits of a long. */
    public static final int MOST = 64;

    // Null outside the game, in unit tests, where a part's index stands in for its id
    private static @Nullable MappedRegistry<AbominationPart> registry;

    private AbominationParts()
    {
    }

    public static void register()
    {
        registry = FabricRegistryBuilder.create(REGISTRY_KEY).attribute(RegistryAttribute.SYNCED).buildAndRegister();
        for (var part : AbominationPart.values())
            put(part);
    }

    public static AbominationPart registerAddon(Identifier id, int weight, Identifier research, TagKey<Item> reagents, PartBehaviour behaviour)
    {
        if (AbominationPart.values().length >= MOST)
            throw new IllegalStateException("No more than " + MOST + " abomination parts may be registered, the mod's own included");
        var part = AbominationPart.create(id, weight, research, reagents, behaviour);
        if (registry != null)
            put(part);
        return part;
    }

    private static void put(AbominationPart part)
    {
        registry.register(ResourceKey.create(REGISTRY_KEY, part.id()), part, RegistrationInfo.BUILT_IN);
    }

    public static int rawId(AbominationPart part)
    {
        return registry == null ? part.index() : registry.getId(part);
    }

    public static @Nullable AbominationPart byRawId(int id)
    {
        if (registry == null)
        {
            var all = AbominationPart.values();
            return id >= 0 && id < all.length ? all[id] : null;
        }
        return registry.byId(id);
    }

    /** Parts as a bit per raw id, for sending. */
    public static long bits(Collection<AbominationPart> parts)
    {
        long bits = 0;
        for (var part : parts)
            bits |= 1L << rawId(part);
        return bits;
    }

    /** The parts those bits name, in their order among {@link AbominationPart#values()}. */
    public static List<AbominationPart> ofBits(long bits)
    {
        var parts = new ArrayList<AbominationPart>();
        for (int id = 0; id < MOST; id++)
        {
            if ((bits & 1L << id) == 0)
                continue;
            var part = byRawId(id);
            if (part != null)
                parts.add(part);
        }
        parts.sort(null);
        return parts;
    }
}
