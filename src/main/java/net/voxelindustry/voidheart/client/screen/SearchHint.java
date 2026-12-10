package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;

/**
 * A search field's one quiet suggestion: the rest of a name it could be typing, drawn faint after the caret with a small Tab key beside it, which takes
 * it. A name the whole query begins goes first; failing one, the last word typed is finished from a word of any name.
 */
final class SearchHint
{
    private static final int HINT_COLOR = 0x9A8A7A99;
    private static final int KEY_COLOR  = 0x9A8A7A99;
    private static final int KEY_W      = 9;
    private static final int KEY_H      = 7;
    private static final int KEY_GAP    = 3;

    private SearchHint()
    {
    }

    /**
     * @param typed what the field holds
     * @param names what may be found, the likeliest first
     * @return what would finish it, or empty
     */
    static String complete(String typed, Iterable<String> names)
    {
        if (typed.isBlank() || typed.endsWith(" "))
            return "";
        // Compared char by char, ignoring case, so the rest is cut where what was typed ends even where lower case changes a name's length
        for (var name : names)
        {
            if (name.length() > typed.length() && name.regionMatches(true, 0, typed, 0, typed.length()))
                return name.substring(typed.length());
        }

        var lastWord = typed.substring(typed.lastIndexOf(' ') + 1);
        for (var name : names)
        {
            for (var word : name.split(" "))
            {
                if (word.length() > lastWord.length() && word.regionMatches(true, 0, lastWord, 0, lastWord.length()))
                    return word.substring(lastWord.length());
            }
        }
        return "";
    }

    /**
     * Draws the suggestion after the caret, cut at the field's edge, and the Tab key after it where there is room. Shown only while the field is
     * focused and the caret stands at the end of what is typed.
     */
    static void extract(GuiGraphicsExtractor graphics, Font font, EditBox field, String suffix)
    {
        if (suffix.isEmpty() || !shown(field))
            return;
        int x = field.getScreenX(field.getValue().length());
        int right = field.getX() + field.getWidth();
        int room = right - x - KEY_GAP - KEY_W;
        if (room <= font.width("…"))
            return;
        var text = font.width(suffix) <= room ? suffix : font.plainSubstrByWidth(suffix, room - font.width("…")) + "…";
        int y = field.getY();
        graphics.text(font, text, x, y, HINT_COLOR, false);
        tabKey(graphics, x + font.width(text) + KEY_GAP, y);
    }

    static boolean shown(EditBox field)
    {
        return field.isFocused() && field.getCursorPosition() == field.getValue().length();
    }

    /** A small key cap with an arrow to a bar, the Tab key's mark. */
    private static void tabKey(GuiGraphicsExtractor graphics, int x, int y)
    {
        graphics.outline(x, y, KEY_W, KEY_H, KEY_COLOR);
        int mid = y + KEY_H / 2;
        // The shaft and its head, then the bar it runs up against
        graphics.fill(x + 2, mid, x + 6, mid + 1, KEY_COLOR);
        graphics.fill(x + 5, mid - 1, x + 6, mid + 2, KEY_COLOR);
        graphics.fill(x + 7, mid - 2, x + 8, mid + 3, KEY_COLOR);
    }
}
