package net.voxelindustry.voidheart.common.content.rune;

import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * What a rune is put on. The carrier decides the largest slate it takes and which triggers it offers; a carrier with a default trigger needs no trigger glyph.
 */
public enum RuneCarrier
{
    STAFF(SlateSize.SUPREME, EnumSet.of(CAST), CAST),
    WEAPON(SlateSize.GREATER, EnumSet.of(STRIKE, KILL, GLUT), null),
    ARMOR(SlateSize.LESSER, EnumSet.of(WOUND, BRINK, FALL), null),
    VOID_ARMOR(SlateSize.GREATER, EnumSet.of(CAST, WOUND), null),
    /** The Void Armor's flak cannon, which takes a staff's slate and casts it as a staff does. */
    ASSAULT_STAFF(SlateSize.SUPREME, EnumSet.of(CAST), CAST),
    BODY(SlateSize.LESSER, EnumSet.of(WOUND, BRINK, FALL, HEARTBREAK), null),
    FACE(SlateSize.GREATER, EnumSet.of(TREAD, GAZE, APPROACH, HARM, SIGNAL), null),
    COMPLEX_NODE(SlateSize.GREATER, EnumSet.of(TREAD, GAZE, APPROACH, HARM, SIGNAL, ANSWER, CONCORD, TIDE, REST, CHANGE), ANSWER);

    private final SlateSize           largest;
    private final Set<Glyph>          triggers;
    private final @Nullable Glyph     defaultTrigger;

    RuneCarrier(SlateSize largest, Set<Glyph> triggers, @Nullable Glyph defaultTrigger)
    {
        this.largest = largest;
        this.triggers = triggers;
        this.defaultTrigger = defaultTrigger;
    }

    public SlateSize largest()
    {
        return largest;
    }

    public Set<Glyph> triggers()
    {
        return triggers;
    }

    public @Nullable Glyph defaultTrigger()
    {
        return defaultTrigger;
    }
}
