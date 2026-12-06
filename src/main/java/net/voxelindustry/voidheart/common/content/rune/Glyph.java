package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * A piece of a rune, laid on a slate as a shape that turns but never mirrors. Its weight counts against the inscriber's bearable strain, from {@link RuneBalance}.
 */
public enum Glyph implements StringRepresentable
{
    // Only the slightest glyphs, weightless and always at hand, take a single cell; the rest grow with their weight
    FIERY(GlyphRole.ELEMENT, "##.", ".##"),
    STILLNESS(GlyphRole.ELEMENT, "##", "##"),
    SUFFERING(GlyphRole.ELEMENT, ".##", "##."),
    CONTRAVOID(GlyphRole.ELEMENT, "#..", "###"),
    VOID(GlyphRole.ELEMENT, "..#", "###"),
    OFFERING(GlyphRole.ELEMENT, "#.#", "###"),

    TOUCH(GlyphRole.FORM, "#"),
    BOLT(GlyphRole.FORM, "###"),
    BEAM(GlyphRole.FORM, "####"),
    CHAIN(GlyphRole.FORM, "##.", ".#.", ".##"),
    BURST(GlyphRole.FORM, ".#.", "###", ".#."),
    WARD(GlyphRole.FORM, "###", ".#.", ".#."),

    CAST(GlyphRole.TRIGGER, "#"),
    STRIKE(GlyphRole.TRIGGER, "#"),
    KILL(GlyphRole.TRIGGER, "#.", "##"),
    WOUND(GlyphRole.TRIGGER, "#"),
    BRINK(GlyphRole.TRIGGER, ".#.", "###"),
    FALL(GlyphRole.TRIGGER, "#.", "##"),
    HEARTBREAK(GlyphRole.TRIGGER, ".#.", "###"),
    TREAD(GlyphRole.TRIGGER, "#"),
    GAZE(GlyphRole.TRIGGER, ".#.", "###"),
    APPROACH(GlyphRole.TRIGGER, "#.", "##"),
    HARM(GlyphRole.TRIGGER, "#.", "##"),
    SIGNAL(GlyphRole.TRIGGER, "#"),
    ANSWER(GlyphRole.TRIGGER, "#"),
    CONCORD(GlyphRole.TRIGGER, ".#.", "###"),
    TIDE(GlyphRole.TRIGGER, "#.", "##"),
    REST(GlyphRole.TRIGGER, "#.", "##"),
    CHANGE(GlyphRole.TRIGGER, "#.", "##"),

    SEARING(GlyphRole.TEMPER, CrystalHabit.SEARING, "#.", "##"),
    STILL(GlyphRole.TEMPER, CrystalHabit.STILL, "###"),
    WRUNG(GlyphRole.TEMPER, CrystalHabit.WRUNG, ".#.", "###"),
    DEEP(GlyphRole.TEMPER, CrystalHabit.DEEP, "####"),
    SCOURED(GlyphRole.TEMPER, CrystalHabit.SCOURED, "##"),
    CLEAR(GlyphRole.TEMPER, CrystalHabit.CLEAR, "##", "##", "#."),
    FOULED(GlyphRole.TEMPER, CrystalHabit.FOULED, ".##", "##."),

    BLOCK(GlyphRole.TARGET, "##", "##"),
    ITEM(GlyphRole.TARGET, "#.", "##");

    public static final Codec<Glyph> CODEC = StringRepresentable.fromEnum(Glyph::values);

    private final GlyphRole              role;
    private final @Nullable CrystalHabit habit;
    private final ComponentShape         shape;

    Glyph(GlyphRole role, String... rows)
    {
        this(role, null, rows);
    }

    Glyph(GlyphRole role, @Nullable CrystalHabit habit, String... rows)
    {
        this.role = role;
        this.habit = habit;
        this.shape = ComponentShape.of(rows);
    }

    public GlyphRole role()
    {
        return role;
    }

    /**
     * The crystal habit a temper is paid in, a shard of it per inscription. Null for every other role.
     */
    public @Nullable CrystalHabit habit()
    {
        return habit;
    }

    public ComponentShape shape()
    {
        return shape;
    }

    public int weight()
    {
        return RuneBalance.weight(this);
    }

    public static List<Glyph> of(GlyphRole role)
    {
        return Arrays.stream(values()).filter(glyph -> glyph.role == role).toList();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
