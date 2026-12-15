package net.voxelindustry.voidheart.common.content.rune;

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

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The rune carriers as a registry of the game, synced, so that a client missing an addon's carriers is refused on joining.
 */
public final class RuneCarriers
{
    public static final ResourceKey<Registry<RuneCarrier>> REGISTRY_KEY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "rune_carrier"));

    private static @Nullable MappedRegistry<RuneCarrier> registry;

    private RuneCarriers()
    {
    }

    /**
     * Makes the registry and puts the mod's own carriers in it. Called once from the mod's initializer, before the game's registries freeze.
     */
    public static void register()
    {
        registry = FabricRegistryBuilder.create(REGISTRY_KEY).attribute(RegistryAttribute.SYNCED).buildAndRegister();
        for (var carrier : RuneCarrier.values())
            put(carrier);
    }

    /**
     * Registers an addon's carrier, in the game's registry and among {@link RuneCarrier#values()}. Its triggers are found once every addon has registered,
     * by {@link #seal()}.
     */
    public static RuneCarrier registerAddon(Identifier id, SlateSize largest, List<Identifier> triggers, @Nullable Identifier defaultTrigger, int charge,
                                            TagKey<Item> items)
    {
        var carrier = RuneCarrier.create(id, largest, triggers, defaultTrigger, charge, items);
        if (registry != null)
            put(carrier);
        return carrier;
    }

    /**
     * Finds every addon carrier's triggers, once every addon has registered its glyphs.
     *
     * @throws IllegalStateException when a carrier names a trigger no one registered
     */
    public static void seal()
    {
        for (var carrier : RuneCarrier.values())
            carrier.resolve();
    }

    private static void put(RuneCarrier carrier)
    {
        registry.register(ResourceKey.create(REGISTRY_KEY, carrier.id()), carrier, RegistrationInfo.BUILT_IN);
    }
}
