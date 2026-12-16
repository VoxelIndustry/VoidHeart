package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The mod's own glyphs, each standing behind one {@link Glyph} as its {@link Glyph#kind()}, so that code may still switch over them. An addon's glyph has
 * none.
 */
public enum BuiltInGlyph implements StringRepresentable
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
    ITEM(GlyphRole.TARGET, "#.", "##"),

    // Profane glyphs, taught by the Deities: each doubles a ley glyph, stronger, and corrupts whoever lets it answer
    HUNGER(GlyphRole.ELEMENT, ".##", "##.", ".#."),
    GULLET(GlyphRole.FORM, "###", "#..", "###"),
    GLUT(GlyphRole.TRIGGER, "#.", "##", "#.", "#."),
    TEETH(GlyphRole.TEMPER, "#..", "##.", ".##"),

    // Taught by the Glebe, last so the script of every glyph before it stays as it was: answers what befalls the glebe its face watches
    TILTH(GlyphRole.TRIGGER, ".#", "##"),
    // Taught with the Verdant habit's growth: every harm it lands roots its target a moment
    VERDANT(GlyphRole.TEMPER, CrystalHabit.VERDANT, ".#", "##", "#.");

    

    private final GlyphRole              role;
    private final @Nullable CrystalHabit habit;
    private final ComponentShape         shape;

    BuiltInGlyph(GlyphRole role, String... rows)
    {
        this(role, null, rows);
    }

    BuiltInGlyph(GlyphRole role, @Nullable CrystalHabit habit, String... rows)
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

    /**
     * The ley glyph a profane glyph doubles, or null for a glyph of the ley script itself.
     */
    public @Nullable BuiltInGlyph counterpart()
    {
        return switch (this)
        {
            case HUNGER -> SUFFERING;
            case GULLET -> BURST;
            case GLUT -> KILL;
            case TEETH -> SEARING;
            default -> null;
        };
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
