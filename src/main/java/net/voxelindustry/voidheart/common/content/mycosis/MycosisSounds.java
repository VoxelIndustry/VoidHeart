package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Mycosis Hell's hazard sounds, each its own event mapped in sounds.json onto vanilla files, so a recording can replace one without touching code.
 */
public final class MycosisSounds
{
    public static SoundEvent PUFFBALL_SWELL;
    public static SoundEvent PUFFBALL_BURST;
    public static SoundEvent PUFFBALL_FLASH;
    public static SoundEvent EMBER_SMOULDER;
    public static SoundEvent EMBER_CATCH;

    private MycosisSounds()
    {
    }

    static void register()
    {
        PUFFBALL_SWELL = register("block.spore_puffball.swell");
        PUFFBALL_BURST = register("block.spore_puffball.burst");
        PUFFBALL_FLASH = register("block.spore_puffball.flash");
        EMBER_SMOULDER = register("block.ember_mycelium.smoulder");
        EMBER_CATCH = register("block.ember_mycelium.catch");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
