package net.voxelindustry.voidheart.common.content.forest;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Corrupted Forest's hazard sounds, each its own event mapped in sounds.json onto vanilla files, so a recording can replace one without touching code.
 */
public final class ForestSounds
{
    public static SoundEvent TIDE_STIR;
    public static SoundEvent TIDE_RISE;
    public static SoundEvent TIDE_DRAIN;
    public static SoundEvent SNARE_RUSTLE;
    public static SoundEvent SNARE_LASH;

    private ForestSounds()
    {
    }

    static void register()
    {
        TIDE_STIR = register("block.tide_spring.stir");
        TIDE_RISE = register("block.tide_spring.rise");
        TIDE_DRAIN = register("block.tide_spring.drain");
        SNARE_RUSTLE = register("block.snare_root.rustle");
        SNARE_LASH = register("block.snare_root.lash");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
