package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Palace's sounds, each its own event mapped in sounds.json onto vanilla files, so a recording can replace one without touching code.
 */
public final class PalaceSounds
{
    public static SoundEvent TRAP_CLICK;
    public static SoundEvent PORTCULLIS_GRIND;
    public static SoundEvent PORTCULLIS_SLAM;
    public static SoundEvent PORTCULLIS_RAISE;
    public static SoundEvent SENTINEL_GRIND;
    public static MobSounds SENTINEL;
    public static MobSounds SENESCHAL;
    public static SoundEvent SENESCHAL_PARRY;
    public static SoundEvent SENESCHAL_RIPOSTE;
    public static SoundEvent SENESCHAL_SWING;
    public static SoundEvent SENESCHAL_SLAM;
    public static SoundEvent SENESCHAL_OPEN;

    private PalaceSounds()
    {
    }

    static void register()
    {
        TRAP_CLICK = register("block.palace_trap.click");
        PORTCULLIS_GRIND = register("block.portcullis.grind");
        PORTCULLIS_SLAM = register("block.portcullis.slam");
        PORTCULLIS_RAISE = register("block.portcullis.raise");
        SENTINEL_GRIND = register("entity.sentinel_statue.grind");
        SENTINEL = new MobSounds(register("entity.sentinel_statue.ambient"), register("entity.sentinel_statue.hurt"), register("entity.sentinel_statue.death"),
                register("entity.sentinel_statue.step"));
        SENESCHAL = new MobSounds(register("entity.seneschal.ambient"), register("entity.seneschal.hurt"), register("entity.seneschal.death"),
                register("entity.seneschal.step"));
        SENESCHAL_PARRY = register("entity.seneschal.parry");
        SENESCHAL_RIPOSTE = register("entity.seneschal.riposte");
        SENESCHAL_SWING = register("entity.seneschal.swing");
        SENESCHAL_SLAM = register("entity.seneschal.slam");
        SENESCHAL_OPEN = register("entity.seneschal.open");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
