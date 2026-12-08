package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Grand Theatre's sounds, each its own event mapped in sounds.json onto vanilla files, so a recording can replace one without touching code.
 * The music is note block tones, played by {@code client/theatre/TheatreMusic} a phrase at a time.
 */
public final class TheatreSounds
{
    public static SoundEvent LOOP;
    public static SoundEvent MOOD;
    public static SoundEvent ADDITIONS;
    public static SoundEvent NOTE_HARP;
    public static SoundEvent NOTE_FLUTE;
    public static SoundEvent NOTE_BELL;
    public static SoundEvent NOTE_BASS;
    public static SoundEvent TRAP_CREAK;
    public static SoundEvent TRAP_OPEN;
    public static SoundEvent TRAP_SHUT;
    public static SoundEvent CHANDELIER_TINKLE;
    public static SoundEvent CHANDELIER_FALL;
    public static SoundEvent CHANDELIER_SHATTER;
    public static SoundEvent LIMELIGHT_HISS;
    public static SoundEvent LIMELIGHT_CATCH;
    public static SoundEvent LIMELIGHT_BREAK;
    public static SoundEvent LIFT_MOVE;

    private TheatreSounds()
    {
    }

    static void register()
    {
        LOOP = register("ambient.theatre.loop");
        MOOD = register("ambient.theatre.mood");
        ADDITIONS = register("ambient.theatre.additions");
        NOTE_HARP = register("ambient.theatre.note_harp");
        NOTE_FLUTE = register("ambient.theatre.note_flute");
        NOTE_BELL = register("ambient.theatre.note_bell");
        NOTE_BASS = register("ambient.theatre.note_bass");
        TRAP_CREAK = register("block.stage_trap.creak");
        TRAP_OPEN = register("block.stage_trap.open");
        TRAP_SHUT = register("block.stage_trap.shut");
        CHANDELIER_TINKLE = register("block.chandelier.tinkle");
        CHANDELIER_FALL = register("block.chandelier.fall");
        CHANDELIER_SHATTER = register("block.chandelier.shatter");
        LIMELIGHT_HISS = register("block.limelight.hiss");
        LIMELIGHT_CATCH = register("block.limelight.catch");
        LIMELIGHT_BREAK = register("block.limelight.break");
        LIFT_MOVE = register("block.stage_lift.move");
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
