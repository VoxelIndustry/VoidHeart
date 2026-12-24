package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the player remembers of the void's creatures and places, and of the genes their glebes have ripened, as a tablet over the map. Met ones go by name;
 * what is still unmet shows only as one line for each region it waits in, so the plate points the way without naming or counting what is there.
 */
final class DiscoveryPlate
{
    static final int WIDTH = 196;
    static final int ROWS  = 13;

    private static final int LINE        = 10;
    private static final int PAD         = 8;
    private static final int MARK        = 3;
    private static final int MARK_GAP    = 6;
    private static final int GROUP_GAP   = 4;
    private static final int MET_COLOR   = 0xFFEDE6FF;
    private static final int UNMET_COLOR = 0xFF8A7A99;
    private static final int HEAD_COLOR  = 0xFFA899BC;
    private static final int MET_MARK    = 0xFF7CE8D6;
    private static final int UNMET_MARK  = 0xFF4A3860;

    private record Row(FormattedCharSequence text, int color, int mark, boolean head)
    {
    }

    private DiscoveryPlate()
    {
    }

    /** The rows, creatures, places, then genes once any ripened, each group with its met ones by name and then a line for each region still holding something unmet. */
    private static List<Row> rows(Font font, Map<Identifier, Discovery> all, Collection<Identifier> discovered)
    {
        var rows = new ArrayList<Row>();
        int textWidth = WIDTH - PAD * 2 - MARK_GAP;
        for (var kind : Discovery.Kind.values())
        {
            // Genes mean nothing to someone who never kept a glebe
            if (kind == Discovery.Kind.RIPEN && discovered.stream().noneMatch(Discovery::isGene))
                continue;
            String group = switch (kind)
            {
                case SLAY -> "creatures";
                case VISIT -> "places";
                case RIPEN -> "genes";
            };
            rows.add(new Row(Component.translatable(MODID + ".research.discoveries." + group).getVisualOrderText(), HEAD_COLOR, 0, true));

            var met = all.entrySet().stream()
                    .filter(entry -> entry.getValue().kind() == kind && discovered.contains(entry.getKey()))
                    .map(entry -> Discoveries.nameOf(entry.getKey(), entry.getValue()))
                    .sorted(Comparator.comparing(Component::getString))
                    .toList();
            for (var name : met)
                addWrapped(rows, font.split(name, textWidth), MET_COLOR, MET_MARK);

            var unmetRegions = new TreeSet<String>();
            all.forEach((id, discovery) ->
            {
                if (discovery.kind() == kind && !discovered.contains(id))
                    unmetRegions.add(discovery.where());
            });
            for (var region : unmetRegions)
            {
                var hint = Component.translatable(MODID + ".research.discoveries.unmet_" + kind.getSerializedName(), Component.translatable(MODID + ".discovery.where." + region));
                addWrapped(rows, font.split(hint, textWidth), UNMET_COLOR, UNMET_MARK);
            }
        }
        return rows;
    }

    /** Only an entry's first line carries its mark, the rest stay indented under it. */
    private static void addWrapped(List<Row> rows, List<FormattedCharSequence> lines, int color, int mark)
    {
        for (int index = 0; index < lines.size(); index++)
            rows.add(new Row(lines.get(index), color, index == 0 ? mark : 0, false));
    }

    static int rowCount(Font font, Map<Identifier, Discovery> all, Collection<Identifier> discovered)
    {
        return rows(font, all, discovered).size();
    }

    static int height(int shownRows)
    {
        return LINE + 3 + shownRows * LINE + GROUP_GAP + PAD * 2;
    }

    /** How many rows a plate this tall at most has room for. */
    static int rowsFitting(int maxHeight)
    {
        return Math.max(1, (maxHeight - height(0)) / LINE);
    }

    static void extract(GuiGraphicsExtractor graphics, Font font, ResearchScreen.Bounds bounds, int shownRows, int scroll, Map<Identifier, Discovery> all,
                        Collection<Identifier> discovered)
    {
        graphics.text(font, Component.translatable(MODID + ".research.discoveries"), bounds.x() + PAD, bounds.y() + PAD, HEAD_COLOR);
        var rows = rows(font, all, discovered);
        int y = bounds.y() + PAD + LINE + 3;
        for (int index = scroll; index < rows.size() && index - scroll < shownRows; index++)
        {
            var row = rows.get(index);
            if (row.head() && index > scroll)
                y += GROUP_GAP;
            int x = bounds.x() + PAD;
            if (!row.head())
            {
                int markY = y + (LINE - MARK) / 2 - 1;
                if (row.mark() != 0)
                    graphics.fill(x, markY, x + MARK, markY + MARK, row.mark());
                x += MARK_GAP;
            }
            graphics.text(font, row.text(), x, y, row.color());
            y += LINE;
        }
    }
}
