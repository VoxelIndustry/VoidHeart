package net.voxelindustry.voidheart.client.model.conduit;

import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.sprite.Material;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

import net.minecraft.resources.Identifier;

public class ConduitSpriteManager
{
    private static final ModelDebugName DEBUG_NAME = () -> "voidheart:ConduitSpriteManager";

    private static final Material[] SPRITE_IDENTIFIERS = new Material[24];

    private static final Material.Baked[] SPRITES = new Material.Baked[24];

    private static final Material GLYPHS_IDENTIFIER = getSpriteIdentifier("conduit_glyphs");
    private static final Material GLYPHS_LIT_IDENTIFIER = getSpriteIdentifier("conduit_glyphs_lit");

    private static Material.Baked glyphs;
    private static Material.Baked glyphsLit;

    /**
     * Side of the glyph sheets drawn by {@code .claude/tools/conduit_glyphs.lua}, in pixels.
     */
    public static final int GLYPH_SHEET_SIZE = 80;
    public static final int GLYPH_COUNT = 16;

    /**
     * Where each pattern's face may take a 3x3 glyph, as the top left pixel of it in the face's texture: in its stone, clear of the
     * channel grooves of every side the pattern joins, indexed like the conduit sprites.
     */
    private static final int[][][] GLYPH_SLOTS = {
            { { 0, 0 }, { 9, 0 }, { 12, 0 }, { 0, 8 }, { 0, 12 } },
            { { 1, 0 }, { 5, 0 }, { 12, 0 }, { 12, 12 } },
            { { 0, 0 }, { 9, 0 }, { 12, 0 }, { 12, 8 }, { 0, 12 } },
            { { 1, 0 }, { 5, 0 }, { 12, 0 }, { 5, 12 }, { 12, 12 } },
            { { 0, 0 }, { 12, 0 }, { 0, 8 }, { 0, 12 } },
            { { 0, 0 }, { 12, 0 }, { 0, 12 } },
            { { 0, 0 }, { 12, 0 }, { 12, 8 }, { 0, 12 } },
            { { 0, 0 }, { 12, 0 }, { 0, 8 }, { 12, 8 }, { 0, 12 } },
            { { 0, 0 }, { 12, 0 }, { 0, 8 }, { 0, 12 }, { 9, 12 } },
            { { 1, 0 }, { 12, 0 }, { 5, 12 }, { 12, 12 } },
            { { 0, 0 }, { 12, 0 }, { 12, 8 }, { 0, 12 }, { 9, 12 } },
            { { 0, 0 }, { 12, 0 }, { 0, 8 }, { 12, 8 }, { 0, 12 }, { 9, 12 } },
    };

    static
    {
        for (int i = 0; i < 12; i++)
            SPRITE_IDENTIFIERS[i] = getSpriteIdentifier("conduit" + i);
        for (int i = 12; i < 24; i++)
            SPRITE_IDENTIFIERS[i] = getSpriteIdentifier("conduit_lit" + (i - 11));
    }

    public static void loadSprites(MaterialBaker materials)
    {
        for (int i = 0; i < 24; i++)
            SPRITES[i] = materials.get(SPRITE_IDENTIFIERS[i], DEBUG_NAME);
        glyphs = materials.get(GLYPHS_IDENTIFIER, DEBUG_NAME);
        glyphsLit = materials.get(GLYPHS_LIT_IDENTIFIER, DEBUG_NAME);
    }

    public static int getPatternFor(boolean up, boolean down, boolean left, boolean right)
    {
        if (up && down && left && right)
            return 5;

        if (up && down && left)
            return 6;
        if (up && down && right)
            return 4;
        if (left && right && down)
            return 1;
        if (left && right && up)
            return 9;

        if (up && down)
            return 7;
        if (left && right)
            return 3;

        if (up && left)
            return 10;
        if (up && right)
            return 8;
        if (down && left)
            return 2;
        if (down && right)
            return 0;
        return 11;
    }

    public static Material.Baked getSprite(int pattern, boolean lit)
    {
        return SPRITES[pattern + (lit ? 12 : 0)];
    }

    public static Material.Baked getSpriteFor(boolean up, boolean down, boolean left, boolean right, boolean lit)
    {
        return getSprite(getPatternFor(up, down, left, right), lit);
    }

    public static int[][] getGlyphSlots(int pattern)
    {
        return GLYPH_SLOTS[pattern];
    }

    public static Material.Baked getGlyphs(boolean lit)
    {
        return lit ? glyphsLit : glyphs;
    }

    private static Material getSpriteIdentifier(String from)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/conduit/" + from));
    }
}
