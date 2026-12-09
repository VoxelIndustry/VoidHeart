package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Void Temple's sounds, each its own event mapped in sounds.json onto vanilla files, so a recording can replace one without touching code.
 */
public final class VoidTempleSounds
{
    public static SoundEvent VEIN_INHALE;
    public static SoundEvent VEIN_EXHALE;
    public static SoundEvent MONOLITH_NOTICE;
    public static SoundEvent MONOLITH_MARK;
    public static SoundEvent MASONRY_FADE;
    public static SoundEvent MASONRY_RETURN;

    private VoidTempleSounds()
    {
    }

    static void register()
    {
        VEIN_INHALE = register("block.breathing_vein.inhale");
        VEIN_EXHALE = register("block.breathing_vein.exhale");
        MONOLITH_NOTICE = register("block.watching_monolith.notice");
        MONOLITH_MARK = register("block.watching_monolith.mark");
        MASONRY_FADE = register("block.phasing_voidstone.fade");
        MASONRY_RETURN = register("block.phasing_voidstone.return");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
