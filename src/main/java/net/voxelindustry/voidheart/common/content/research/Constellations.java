package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import static net.voxelindustry.voidheart.VoidHeart.LOGGER;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How each constellation looks, from data/&lt;namespace&gt;/voidheart/constellation, synced to clients. A constellation is named by its id in research files
 * and needs no entry here to exist; without one it shows in a plain grey.
 */
public final class Constellations
{
    public static final ResourceKey<Registry<Style>> REGISTRY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "constellation"));

    // The hidden constellation's look is kept here rather than in a data file, so that no public file name gives it away. Data may still override it
    private static final Map<Constellation, Style> IN_CODE = Map.of(Constellation.DEITIES, new Style(0xD8586A, 0x4A0E16, Optional.empty(), 40),
            // Not a constellation, so it has no file of its own: the violet of the star its research opens onto
            Constellation.NONE, new Style(0xB58CF2, 0x2C1250, Optional.empty(), 0));

    // From the registries last seen on this side: a server's on starting or reloading, a client's on joining
    private static volatile Map<Constellation, Style> styles = IN_CODE;

    /**
     * @param colour the sigil and the name
     * @param light  the void lit around its researches, dark enough for the state colours to keep reading over it
     * @param sigil  a texture drawn whole as its sigil, or none for one of the sigils in the research screen's atlas
     * @param sigilU where its sigil is in that atlas, when it has no texture of its own
     */
    public record Style(int colour, int light, Optional<Identifier> sigil, int sigilU)
    {
        private static final Codec<Integer> HEX = Codec.STRING.comapFlatMap(Style::readHex, rgb -> String.format("#%06X", rgb));

        public static final Codec<Style> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                HEX.fieldOf("colour").forGetter(Style::colour),
                HEX.fieldOf("light").forGetter(Style::light),
                Identifier.CODEC.optionalFieldOf("sigil").forGetter(Style::sigil),
                Codec.intRange(0, 1024).optionalFieldOf("sigil_u", 0).forGetter(Style::sigilU)
        ).apply(instance, Style::new));

        private static DataResult<Integer> readHex(String text)
        {
            var digits = text.startsWith("#") ? text.substring(1) : text;
            try
            {
                return digits.length() == 6 ? DataResult.success(Integer.parseInt(digits, 16)) : DataResult.error(() -> "Not a #RRGGBB colour: " + text);
            }
            catch (NumberFormatException exception)
            {
                return DataResult.error(() -> "Not a #RRGGBB colour: " + text);
            }
        }
    }

    private Constellations()
    {
    }

    public static void register()
    {
        DynamicRegistries.registerSynced(REGISTRY, Style.CODEC);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> remember(server.registryAccess(), Knowledge.tree(server.registryAccess())));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) ->
        {
            if (success)
                remember(server.registryAccess(), Knowledge.tree(server.registryAccess()));
        });
    }

    /**
     * Keeps the constellations' looks from these registries, and warns of research naming a constellation no data gives a look to.
     */
    public static void remember(HolderLookup.Provider registries, @Nullable Map<Identifier, Research> tree)
    {
        var found = new HashMap<>(IN_CODE);
        registries.lookup(REGISTRY).ifPresent(lookup -> lookup.listElements().forEach(entry -> found.put(Constellation.of(entry.key().identifier()), entry.value())));
        styles = Map.copyOf(found);

        if (tree == null)
            return;
        var unstyled = new TreeSet<String>();
        tree.forEach((id, research) ->
        {
            if (!found.containsKey(research.constellation()))
                unstyled.add(id + " in " + research.constellation());
        });
        if (!unstyled.isEmpty())
            LOGGER.warning("Research in a constellation with no data/<namespace>/voidheart/constellation entry, shown in grey: " + unstyled);
    }

    public static Optional<Style> style(Constellation constellation)
    {
        return Optional.ofNullable(styles.get(constellation));
    }
}
