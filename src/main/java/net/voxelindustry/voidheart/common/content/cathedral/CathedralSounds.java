package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Cathedral's sounds, each its own event mapped in sounds.json onto vanilla files, so a recording can replace one without touching code.
 */
public final class CathedralSounds
{
    public static SoundEvent CENSER_SWING;
    public static SoundEvent CENSER_CREAK;
    public static SoundEvent CENSER_STRIKE;
    public static SoundEvent VOTIVE_SNUFF;
    public static SoundEvent VOTIVE_FLARE;

    private CathedralSounds()
    {
    }

    static void register()
    {
        CENSER_SWING = register("block.censer.swing");
        CENSER_CREAK = register("block.censer.creak");
        CENSER_STRIKE = register("block.censer.strike");
        VOTIVE_SNUFF = register("block.votive_rack.snuff");
        VOTIVE_FLARE = register("block.votive_rack.flare");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
