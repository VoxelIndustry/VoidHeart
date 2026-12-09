package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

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
    public static MobSounds FOREMAN;
    public static SoundEvent FOREMAN_WINDUP;
    public static SoundEvent FOREMAN_SLAM;
    public static SoundEvent FOREMAN_TONGS;
    public static SoundEvent FOREMAN_GRAB;
    public static SoundEvent FOREMAN_WHITE;
    public static SoundEvent FOREMAN_VENT;
    public static SoundEvent FOREMAN_SHUT;
    public static SoundEvent FOREMAN_TEAR;

    private FoundrySounds()
    {
    }

    static void register()
    {
        PRESS_WARN = register("block.drop_press.warn");
        PRESS_SLAM = register("block.drop_press.slam");
        PRESS_LIFT = register("block.drop_press.lift");
        CONVEYOR_RUN = register("block.conveyor.run");
        FOREMAN = new MobSounds(register("entity.foreman.ambient"), register("entity.foreman.hurt"), register("entity.foreman.death"), register("entity.foreman.step"));
        FOREMAN_WINDUP = register("entity.foreman.windup");
        FOREMAN_SLAM = register("entity.foreman.slam");
        FOREMAN_TONGS = register("entity.foreman.tongs");
        FOREMAN_GRAB = register("entity.foreman.grab");
        FOREMAN_WHITE = register("entity.foreman.white");
        FOREMAN_VENT = register("entity.foreman.vent");
        FOREMAN_SHUT = register("entity.foreman.shut");
        FOREMAN_TEAR = register("entity.foreman.tear");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
