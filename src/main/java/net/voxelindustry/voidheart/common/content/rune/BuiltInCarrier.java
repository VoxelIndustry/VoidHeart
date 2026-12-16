package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * The mod's own carriers, which code switches over through {@link RuneCarrier#kind()}.
 */
public enum BuiltInCarrier implements StringRepresentable
{
    STAFF(SlateSize.SUPREME, Set.of(CAST), CAST, RuneBalance.STAFF_CHARGE),
    WEAPON(SlateSize.GREATER, Set.of(STRIKE, KILL, GLUT), null, RuneBalance.WEAPON_CHARGE),
    ARMOR(SlateSize.LESSER, Set.of(WOUND, BRINK, FALL), null, RuneBalance.ARMOR_CHARGE),
    VOID_ARMOR(SlateSize.GREATER, Set.of(CAST, WOUND), null, 0),
    /** The Void Armor's flak cannon, which takes a staff's slate and casts it as a staff does. */
    ASSAULT_STAFF(SlateSize.SUPREME, Set.of(CAST), CAST, 0),
    BODY(SlateSize.LESSER, Set.of(WOUND, BRINK, FALL, HEARTBREAK), null, RuneBalance.STAFF_CHARGE),
    FACE(SlateSize.GREATER, Set.of(TREAD, GAZE, APPROACH, HARM, SIGNAL), null, RuneBalance.STAFF_CHARGE),
    COMPLEX_NODE(SlateSize.GREATER, Set.of(TREAD, GAZE, APPROACH, HARM, SIGNAL, ANSWER, CONCORD, TIDE, REST, CHANGE, TILTH), ANSWER, RuneBalance.STAFF_CHARGE);

    final SlateSize       largest;
    final Set<Glyph>      triggers;
    final @Nullable Glyph defaultTrigger;
    final int             charge;

    BuiltInCarrier(SlateSize largest, Set<Glyph> triggers, @Nullable Glyph defaultTrigger, int charge)
    {
        this.largest = largest;
        this.triggers = triggers;
        this.defaultTrigger = defaultTrigger;
        this.charge = charge;
    }

    /** Whether it is laid in the world rather than held or worn. */
    boolean laid()
    {
        return this == FACE || this == COMPLEX_NODE;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
