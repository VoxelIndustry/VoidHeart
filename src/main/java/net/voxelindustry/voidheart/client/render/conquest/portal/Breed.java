package net.voxelindustry.voidheart.client.render.conquest.portal;

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** How each kind that comes for a landing is seen to go about it, by its name in the war: how fast it runs, how far it reaches to its sides, what it shoots. */
enum Breed
{
    LEVY(0.17F, 0.35F),
    BOWMAN(0.16F, 0.35F, Shot.ARROW),
    KNIGHT(0.3F, 0.7F),
    KING(0.26F, 1),
    PACKBEAST(0.29F, 0.55F),
    BRUTE(0.24F, 0.95F),
    ELDEST(0.24F, 1.9F),
    AUTOMATON(0.13F, 0.75F),
    GUN(0.12F, 0.9F, Shot.SHELL),
    ENGINE(0.09F, 2, Shot.SHELL),
    ACOLYTE(0.16F, 0.35F),
    TEMPLAR(0.17F, 0.4F),
    SAINT(0.13F, 0.6F, Shot.LIGHT),
    GIANT(0.19F, 1.5F),
    OLDEST(0.17F, 2.1F),
    FLIER(0.24F, 0.9F),
    HEALER(0.15F, 0.35F),
    FIREBRAND(0.16F, 0.35F, Shot.FLAME),
    SORCERER(0.15F, 0.35F, Shot.SPELL);

    /** What is shot, by how fast it flies, how high it arcs for each block of its way, and how thick, how long and what colour it is. */
    enum Shot
    {
        ARROW(0.95F, 0.05F, 0.09F, 0.8F, 0xC9B79A),
        SHELL(1.3F, 0.02F, 0.22F, 0.35F, 0x3A3532),
        LIGHT(0.7F, 0.02F, 0.2F, 0.9F, 0xFFE9A8),
        FLAME(0.6F, 0.09F, 0.28F, 0.4F, 0xFF9A3A),
        SPELL(0.7F, 0.03F, 0.2F, 0.6F, 0xB58CFF);

        final float speed, arcs, thick, length;
        final int   color;

        Shot(float speed, float arcs, float thick, float length, int color)
        {
            this.speed = speed;
            this.arcs = arcs;
            this.thick = thick;
            this.length = length;
            this.color = color;
        }
    }

    final float          pace, half;
    final @Nullable Shot shoots;

    Breed(float pace, float half)
    {
        this(pace, half, null);
    }

    Breed(float pace, float half, @Nullable Shot shoots)
    {
        this.pace = pace;
        this.half = half;
        this.shoots = shoots;
    }

    /** Whether it keeps behind whoever fights hand to hand. */
    boolean holdsBack()
    {
        return shoots != null || this == HEALER;
    }

    static Breed of(String kind)
    {
        return valueOf(kind.toUpperCase(Locale.ROOT));
    }
}
