package net.voxelindustry.voidheart.common.content.rune;

import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * A school of carving left in ruins, each holding its own glyphs. Reading one teaches the glyphs a player does not know yet, once: nothing is carried home and
 * nothing on the surface is used up, so others can still learn from it.
 */
public enum GlyphCarving
{
    /** Broken monoliths and Old Anchors: the plainest strokes, for what comes near and what falls. */
    MONOLITH(FALL, APPROACH),
    /** The Underway's warding steles, cut to answer harm and to scour what crossed them. */
    WARD_STELE(HARM, SCOURED),
    /** The glyph walls of a mausoleum, written for the dead. */
    GLYPH_WALL(KILL, BRINK),
    /** The temple mosaic, where the script was turned to worship: its stare and its fouled strokes. */
    MOSAIC(GAZE, FOULED);

    private final List<Glyph> glyphs;

    GlyphCarving(Glyph... glyphs)
    {
        this.glyphs = List.of(glyphs);
    }

    public List<Glyph> glyphs()
    {
        return glyphs;
    }

    /**
     * What reading it would teach someone who knows these glyphs, in its own order.
     */
    public List<Glyph> unknownTo(Predicate<Glyph> known)
    {
        return glyphs.stream().filter(known.negate()).toList();
    }
}
