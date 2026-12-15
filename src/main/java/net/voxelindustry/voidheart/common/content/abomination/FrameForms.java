package net.voxelindustry.voidheart.common.content.abomination;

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
 * The frame forms as a registry of the game, synced, so that a client missing an addon's forms is refused on joining and a body's form is sent by the id
 * both sides agree on, in a byte of its packed design, so there may be at most 256.
 */
public final class FrameForms
{
    public static final ResourceKey<Registry<FrameForm>> REGISTRY_KEY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "frame_form"));

    /** The most forms there may be: a body's form is sent in a byte. */
    public static final int MOST = 256;

    // Null outside the game, in unit tests, where a form's index stands in for its id
    private static @Nullable MappedRegistry<FrameForm> registry;

    private FrameForms()
    {
    }

    public static void register()
    {
        registry = FabricRegistryBuilder.create(REGISTRY_KEY).attribute(RegistryAttribute.SYNCED).buildAndRegister();
        for (var form : FrameForm.values())
            put(form);
    }

    /** Registers an addon's form and a frame of it in each size, {@code <namespace>:<size>_<path>_frame}. */
    public static FrameForm registerAddon(Identifier id, Identifier score, FormBehaviour behaviour)
    {
        if (FrameForm.values().length >= MOST)
            throw new IllegalStateException("No more than " + MOST + " frame forms may be registered, the mod's own included");
        var form = FrameForm.create(id, score, behaviour);
        if (registry != null)
        {
            put(form);
            for (var size : FrameSize.values())
                AbominationContent.frame(size, form);
        }
        return form;
    }

    private static void put(FrameForm form)
    {
        registry.register(ResourceKey.create(REGISTRY_KEY, form.id()), form, RegistrationInfo.BUILT_IN);
    }

    public static int rawId(FrameForm form)
    {
        return registry == null ? form.index() : registry.getId(form);
    }

    public static FrameForm byRawId(int id)
    {
        var form = registry == null ? (id >= 0 && id < FrameForm.values().length ? FrameForm.values()[id] : null) : registry.byId(id);
        return form == null ? FrameForm.FLESH : form;
    }
}
