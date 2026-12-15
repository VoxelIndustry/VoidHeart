package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * How each glyph is written in the Kernacian script: one character of the script in every cell it covers, joined across the edges its cells share, so a glyph
 * reads as a single carved sign. The weightless glyphs, a cell each, are the bare characters; the rest are ligatures of several.
 */
public final class RuneScript
{
    /** Characters in the script atlas: the twelve the Shatter Forge's runes show. */
    public static final int CHARACTERS = 12;

    private RuneScript()
    {
    }

    /**
     * One character of the script in a cell of a laid glyph, turned with it.
     *
     * @param turn clockwise quarter turns, the atlas row to draw from
     */
    public record Mark(int x, int y, int character, int turn)
    {
    }

    /**
     * A stroke joining the characters of two neighbouring cells, across the edge on the right of or below the cell given.
     */
    public record Join(int x, int y, boolean down)
    {
    }

    /**
     * The character in each of a glyph's cells, in the order its unturned shape lists them.
     */
    public static int[] characters(Glyph glyph)
    {
        // Each glyph's writing is worked out from every earlier one of its shape, so it is kept rather than redone every frame
        var written = WRITTEN.get(glyph);
        if (written == null)
        {
            written = write(glyph);
            WRITTEN.put(glyph, written);
        }
        return written.clone();
    }

    private static final java.util.Map<Glyph, int[]> WRITTEN = new java.util.concurrent.ConcurrentHashMap<>();

    private static int[] write(Glyph glyph)
    {
        var cells = glyph.shape().cells();
        var characters = new int[cells.size()];
        if (cells.size() == 1)
        {
            characters[0] = single(glyph);
            return characters;
        }
        for (int i = 0; i < cells.size(); i++)
        {
            int character = Math.floorMod(glyph.index() * 7 + i * 5 + glyph.index() * i * 3, CHARACTERS);
            // Neighbouring characters never repeat, so a ligature never reads as a doubled letter
            while (i > 0 && touchesSame(cells, characters, i, character))
                character = (character + 1) % CHARACTERS;
            characters[i] = character;
        }
        // Glyphs of one shape are told apart by their writing: shifting every character keeps neighbours apart
        for (int shift = 0; shift < CHARACTERS && writtenLikeAnEarlier(glyph, characters); shift++)
            for (int i = 0; i < characters.length; i++)
                characters[i] = (characters[i] + 1) % CHARACTERS;
        return characters;
    }

    private static boolean writtenLikeAnEarlier(Glyph glyph, int[] characters)
    {
        for (var earlier : Glyph.values())
        {
            if (earlier.index() >= glyph.index())
                break;
            if (earlier.shape().equals(glyph.shape()) && Arrays.equals(characters(earlier), characters))
                return true;
        }
        return false;
    }

    private static boolean touchesSame(List<ComponentShape.Cell> cells, int[] characters, int index, int character)
    {
        var cell = cells.get(index);
        for (int j = 0; j < index; j++)
        {
            var other = cells.get(j);
            if (Math.abs(other.x() - cell.x()) + Math.abs(other.y() - cell.y()) == 1 && characters[j] == character)
                return true;
        }
        return false;
    }

    private static int single(Glyph glyph)
    {
        return switch (glyph.kind())
        {
            case TOUCH -> 0;
            case CAST -> 1;
            case STRIKE -> 2;
            case WOUND -> 3;
            case TREAD -> 4;
            case SIGNAL -> 5;
            case ANSWER -> 6;
            case null, default -> glyph.index() % CHARACTERS;
        };
    }

    /**
     * The characters of a glyph turned a number of quarters clockwise, at their cells from its top left corner, as {@link ComponentShape#rotated} places
     * them.
     */
    public static List<Mark> marks(Glyph glyph, int rotation)
    {
        int turn = Math.floorMod(rotation, 4);
        var cells = turned(glyph.shape().cells(), turn);
        var characters = characters(glyph);
        var marks = new ArrayList<Mark>(cells.size());
        for (int i = 0; i < cells.size(); i++)
            marks.add(new Mark(cells.get(i).x(), cells.get(i).y(), characters[i], turn));
        return marks;
    }

    /**
     * The strokes joining a turned glyph's cells, one for every edge two of them share.
     */
    public static List<Join> joins(Glyph glyph, int rotation)
    {
        var cells = turned(glyph.shape().cells(), Math.floorMod(rotation, 4));
        var joins = new ArrayList<Join>();
        for (var cell : cells)
        {
            if (cells.contains(new ComponentShape.Cell(cell.x() + 1, cell.y())))
                joins.add(new Join(cell.x(), cell.y(), false));
            if (cells.contains(new ComponentShape.Cell(cell.x(), cell.y() + 1)))
                joins.add(new Join(cell.x(), cell.y(), true));
        }
        return joins;
    }

    /**
     * Turns cells like {@link ComponentShape#rotated} but keeps their order, so each keeps its character.
     */
    static List<ComponentShape.Cell> turned(List<ComponentShape.Cell> cells, int turn)
    {
        var turned = cells;
        for (int i = 0; i < turn; i++)
            turned = turned.stream().map(cell -> new ComponentShape.Cell(-cell.y(), cell.x())).toList();
        int minX = turned.stream().mapToInt(ComponentShape.Cell::x).min().orElse(0);
        int minY = turned.stream().mapToInt(ComponentShape.Cell::y).min().orElse(0);
        return turned.stream().map(cell -> new ComponentShape.Cell(cell.x() - minX, cell.y() - minY)).toList();
    }
}
