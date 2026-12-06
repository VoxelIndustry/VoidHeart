package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The glyphs laid on a slate, each at the top left corner of its turned shape. The same data on every carrier, copied from the slate it was inscribed on. Whether
 * it reads as a rune at all is {@link RuneGrammar}'s to say.
 */
public record Rune(SlateSize slate, List<Placement> placements)
{
    public record Placement(Glyph glyph, int x, int y, int rotation)
    {
        public static final Codec<Placement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Glyph.CODEC.fieldOf("glyph").forGetter(Placement::glyph),
                Codec.intRange(0, 15).fieldOf("x").forGetter(Placement::x),
                Codec.intRange(0, 15).fieldOf("y").forGetter(Placement::y),
                Codec.intRange(0, 3).optionalFieldOf("rotation", 0).forGetter(Placement::rotation)
        ).apply(instance, Placement::new));

        public ComponentShape shape()
        {
            return glyph.shape().rotated(rotation);
        }

        public Set<Cell> cells()
        {
            var cells = new HashSet<Cell>();
            for (var cell : shape().cells())
                cells.add(new Cell(x + cell.x(), y + cell.y()));
            return cells;
        }

        public boolean covers(int cellX, int cellY)
        {
            return cells().contains(new Cell(cellX, cellY));
        }

        /**
         * Whether the two share an edge. Corners alone don't touch.
         */
        public boolean touches(Placement other)
        {
            var theirs = other.cells();
            for (var cell : cells())
                if (theirs.contains(new Cell(cell.x() + 1, cell.y())) || theirs.contains(new Cell(cell.x() - 1, cell.y()))
                        || theirs.contains(new Cell(cell.x(), cell.y() + 1)) || theirs.contains(new Cell(cell.x(), cell.y() - 1)))
                    return true;
            return false;
        }
    }

    public static final Codec<Rune> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SlateSize.CODEC.fieldOf("slate").forGetter(Rune::slate),
            Placement.CODEC.listOf().optionalFieldOf("glyphs", List.of()).forGetter(Rune::placements)
    ).apply(instance, Rune::new));

    public enum Refusal
    {
        OUTSIDE,
        OVERLAPS
    }

    public Rune
    {
        placements = List.copyOf(placements);
    }

    public static Rune blank(SlateSize slate)
    {
        return new Rune(slate, List.of());
    }

    /**
     * A byte-sized digest of the slate and every glyph on it, its kind, place and turn, the same wherever it is worked out, so a lift aimed at one slate can
     * tell another laid there since.
     */
    public int digest()
    {
        // FNV-1a over every value, each counted from one so a glyph in the corner, unturned, still moves it
        int hash = mix(0x811C9DC5, slate.ordinal() + 1);
        for (var placement : placements)
        {
            hash = mix(hash, placement.glyph().ordinal() + 1);
            hash = mix(hash, placement.x() + 1);
            hash = mix(hash, placement.y() + 1);
            hash = mix(hash, placement.rotation() + 1);
        }
        // The high bits folded down, so every glyph moves the byte kept
        hash ^= hash >>> 16;
        hash ^= hash >>> 8;
        return hash & 0xFF;
    }

    private static int mix(int hash, int value)
    {
        return (hash ^ value) * 0x01000193;
    }

    public boolean isEmpty()
    {
        return placements.isEmpty();
    }

    public @Nullable Refusal refusal(Glyph glyph, int x, int y, int rotation)
    {
        for (var cell : glyph.shape().rotated(rotation).cells())
        {
            int cellX = x + cell.x();
            int cellY = y + cell.y();
            if (cellX < 0 || cellY < 0 || cellX >= slate.grid() || cellY >= slate.grid())
                return Refusal.OUTSIDE;
            if (at(cellX, cellY) != null)
                return Refusal.OVERLAPS;
        }
        return null;
    }

    public Rune with(Placement placement)
    {
        var next = new ArrayList<>(placements);
        next.add(placement);
        return new Rune(slate, next);
    }

    public Rune without(Placement placement)
    {
        var next = new ArrayList<>(placements);
        next.remove(placement);
        return new Rune(slate, next);
    }

    public @Nullable Placement at(int cellX, int cellY)
    {
        for (var placement : placements)
            if (placement.covers(cellX, cellY))
                return placement;
        return null;
    }

    public List<Placement> of(GlyphRole role)
    {
        return placements.stream().filter(placement -> placement.glyph().role() == role).toList();
    }

    public Optional<Glyph> single(GlyphRole role)
    {
        var found = of(role);
        return found.size() == 1 ? Optional.of(found.getFirst().glyph()) : Optional.empty();
    }

    public boolean has(Glyph glyph)
    {
        return placements.stream().anyMatch(placement -> placement.glyph() == glyph);
    }

    /**
     * The sum of its glyphs' weights, which must not exceed the bearable strain of whoever inscribes or uses it.
     */
    public int weight()
    {
        return placements.stream().mapToInt(placement -> placement.glyph().weight()).sum();
    }
}
