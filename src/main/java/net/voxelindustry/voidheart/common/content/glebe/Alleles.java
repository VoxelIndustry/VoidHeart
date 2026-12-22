package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Glebe's alleles as a registry of the game, synced, so that a client missing an addon's genes is refused on joining and genes are sent by the ids both
 * sides agree on.
 */
public final class Alleles
{
    public static final ResourceKey<Registry<Allele>> REGISTRY_KEY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "glebe_allele"));

    /** The most alleles there may be: a graft's are sent in nine bits each. */
    public static final int MOST = 256;

    // Null outside the game, in unit tests, where an allele's index stands in for its id
    private static @Nullable MappedRegistry<Allele> registry;

    private Alleles()
    {
    }

    static void register()
    {
        registry = FabricRegistryBuilder.create(REGISTRY_KEY).attribute(RegistryAttribute.SYNCED).buildAndRegister();
        for (var allele : Allele.all())
            put(allele);
    }

    public static Allele registerAddon(Identifier id, Locus locus, int weight, AddonGene brought)
    {
        if (Allele.all().size() >= MOST)
            throw new IllegalStateException("No more than " + MOST + " Glebe genes may be registered, the mod's own included");
        var allele = Allele.create(id, locus, weight, brought);
        if (registry != null)
            put(allele);
        return allele;
    }

    private static void put(Allele allele)
    {
        registry.register(ResourceKey.create(REGISTRY_KEY, allele.id()), allele, RegistrationInfo.BUILT_IN);
    }

    public static int rawId(Allele allele)
    {
        return registry == null ? allele.index() : registry.getId(allele);
    }

    public static @Nullable Allele byRawId(int id)
    {
        if (registry == null)
            return id >= 0 && id < Allele.all().size() ? Allele.all().get(id) : null;
        return registry.byId(id);
    }
}
