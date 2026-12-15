package net.voxelindustry.voidheart.common.content.rune;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.rune.behaviour.GlyphBehaviour;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The glyphs as a registry of the game, synced, so that a client missing an addon's glyphs is refused on joining and a glyph is sent by the id both sides
 * agree on. A glyph is sent as that id, never as its {@link Glyph#index()}, which only holds on one side.
 */
public final class Glyphs
{
    public static final ResourceKey<Registry<Glyph>> REGISTRY_KEY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "glyph"));

    /** The most glyphs there may be: the Graving Table's buttons carry a glyph's id in six bits. */
    public static final int MOST = 64;

    // Null outside the game, in unit tests, where a glyph's index stands in for its id
    private static @Nullable MappedRegistry<Glyph> registry;

    /** A glyph as its id in the registry. */
    public static final StreamCodec<ByteBuf, Glyph> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(Glyphs::byRawId, Glyphs::rawId);

    private Glyphs()
    {
    }

    /**
     * Makes the registry and puts the mod's own glyphs in it, in their order. Called once from the mod's initializer, before the game's registries freeze.
     */
    public static void register()
    {
        registry = FabricRegistryBuilder.create(REGISTRY_KEY).attribute(RegistryAttribute.SYNCED).buildAndRegister();
        for (var glyph : Glyph.values())
            put(glyph);
    }

    /**
     * Registers an addon's glyph, in the game's registry and among {@link Glyph#values()}.
     */
    public static Glyph registerAddon(Identifier id, GlyphRole role, @Nullable CrystalHabit habit, ComponentShape shape, @Nullable Identifier counterpart,
                                      boolean profane, int weight, @Nullable FormDelivery delivery, GlyphBehaviour behaviour)
    {
        if (Glyph.values().length >= MOST)
            throw new IllegalStateException("No more than " + MOST + " glyphs may be registered, the mod's own included");
        var glyph = Glyph.create(id, role, habit, shape, counterpart, profane, weight, delivery, behaviour);
        if (registry != null)
            put(glyph);
        return glyph;
    }

    private static void put(Glyph glyph)
    {
        registry.register(ResourceKey.create(REGISTRY_KEY, glyph.id()), glyph, RegistrationInfo.BUILT_IN);
    }

    /** The id a glyph is sent as. */
    public static int rawId(Glyph glyph)
    {
        return registry == null ? glyph.index() : registry.getId(glyph);
    }

    /** The glyph sent as this id, or Fiery for one that names none, as an entity's data reads before it is set. */
    public static Glyph byRawId(int id)
    {
        if (registry == null)
        {
            var all = Glyph.values();
            return id >= 0 && id < all.length ? all[id] : Glyph.FIERY;
        }
        var glyph = registry.byId(id);
        return glyph == null ? Glyph.FIERY : glyph;
    }

    /** How many glyphs there are. */
    public static int count()
    {
        return Glyph.values().length;
    }
}
