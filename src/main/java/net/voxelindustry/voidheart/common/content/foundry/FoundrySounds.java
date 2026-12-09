package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Foundry's sounds, each its own event mapped in sounds.json onto vanilla files, so a recording can replace one without touching code.
 */
public final class FoundrySounds
{
    public static SoundEvent PRESS_WARN;
    public static SoundEvent PRESS_SLAM;
    public static SoundEvent PRESS_LIFT;
    public static SoundEvent CONVEYOR_RUN;

    private FoundrySounds()
    {
    }

    static void register()
    {
        PRESS_WARN = register("block.drop_press.warn");
        PRESS_SLAM = register("block.drop_press.slam");
        PRESS_LIFT = register("block.drop_press.lift");
        CONVEYOR_RUN = register("block.conveyor.run");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
