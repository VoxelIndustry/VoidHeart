package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.conquest.lens.AidStore;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** The rites a player leaning over a war may pour on it, a plate to an essence, each showing how much of the two casts it can keep is there. */
final class RitePlates
{
    static final int         SIDE       = 22;
    private static final int GAP        = 4;
    private static final int BAR_HIGH   = 2;
    private static final int BAR_PAD    = 3;
    private static final int FACE       = 0xFF0B0810;
    private static final int LIFTED     = 0xFF1D1530;
    private static final int READY      = 0xFF36C5B0;
    private static final int LACK_SHADE = 0x50080510;
    private static final int PART_SHADE = 0x70000000;

    private final Bounds bounds;

    RitePlates(int middle, int bottom)
    {
        int wide = Aid.values().length * (SIDE + GAP) - GAP;
        bounds = new Bounds(middle - wide / 2, bottom - SIDE, wide, SIDE);
    }

    Bounds plate(Aid aid)
    {
        return new Bounds(bounds.x() + aid.ordinal() * (SIDE + GAP), bounds.y(), SIDE, SIDE);
    }

    @Nullable Aid at(double x, double y)
    {
        for (var aid : Aid.values())
            if (plate(aid).contains(x, y))
                return aid;
        return null;
    }

    void extract(GuiGraphicsExtractor graphics, Font font, List<Integer> kept, @Nullable Aid hand, @Nullable Aid pointed)
    {
        for (var aid : Aid.values())
        {
            var plate = plate(aid);
            int had = kept.get(aid.ordinal());
            boolean ready = had >= aid.price;
            int right = plate.x() + SIDE;
            int bottom = plate.y() + SIDE;
            graphics.fill(plate.x(), plate.y(), right, bottom, aid == hand || aid == pointed && ready ? LIFTED : FACE);
            var icon = aid.essence().iconText();
            if (icon != null)
                graphics.text(font, icon, plate.x() + (SIDE - font.width(icon) + 1) / 2, plate.y() + (SIDE - BAR_HIGH - BAR_PAD - font.lineHeight) / 2 + 1, 0xFFFFFFFF,
                        false);
            if (!ready)
                graphics.fill(plate.x(), plate.y(), right, bottom, LACK_SHADE);
            bars(graphics, plate, aid, had);
            if (ready)
                graphics.outline(plate.x(), plate.y(), SIDE, SIDE, aid == hand ? ResearchScreen.ACTIVE_COLOR : READY);
            else
                ResearchScreen.warnedOutline(graphics, plate.x(), plate.y(), SIDE, SIDE, ResearchScreen.LACK_COLOR);
        }
    }

    /** One length to a cast, dim until it is whole. */
    private static void bars(GuiGraphicsExtractor graphics, Bounds plate, Aid aid, int had)
    {
        int wide = (SIDE - BAR_PAD * 2 - (AidStore.CASTS - 1)) / AidStore.CASTS;
        int top = plate.y() + SIDE - BAR_PAD - BAR_HIGH;
        for (int cast = 0; cast < AidStore.CASTS; cast++)
        {
            int from = plate.x() + BAR_PAD + cast * (wide + 1);
            int full = Math.clamp((long) (had - cast * aid.price) * wide / aid.price, 0, wide);
            graphics.fill(from, top, from + wide, top + BAR_HIGH, ResearchScreen.RULE_COLOR);
            graphics.fill(from, top, from + full, top + BAR_HIGH, 0xFF000000 | aid.essence().colour());
            if (full < wide)
                graphics.fill(from, top, from + full, top + BAR_HIGH, PART_SHADE);
        }
    }
}
