package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.glebe.StrainAtlas;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Alleles;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeMutagens;
import net.voxelindustry.voidheart.common.content.glebe.Mutagen;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchMenu;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchTile;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Prospects;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.GraftingBenchMenuLayout.*;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;

/**
 * The Grafting Bench over the player's inventory, in a slab of the repository's voidstone. Each parent sits at a side with its strain drawn beside it and
 * its expressed genes listed under, the hidden ones beside them once the player's Herbal has worked them out or The Hidden Seed is studied. The torn mouth between them holds the graft plate, the
 * seam the graft fills, the outputs and the Offering held, and one line says what the bench waits on. Beside the inventory, sketches show the plants the
 * two may give by what the Herbal knows, and a plate opens it.
 * <p>
 * Per frame: one blit for the baked slab, 41 slot plates, a blit for each of fourteen sketches at most, fourteen lines and two bars.
 */
public class GraftingBenchScreen extends AbstractContainerScreen<GraftingBenchMenu>
{
    private static final int PAD     = 10;
    private static final int TITLE_Y = 8;
    private static final int TEAR    = 3;

    private static final int SLOT_BACK     = 0xF40B0810;
    private static final int CELL_LINE     = 0xFF2A2038;
    private static final int OUTLINE_COLOR = 0xFF040208;
    private static final int TRACK_COLOR   = 0xFF08050C;
    private static final int OFFERING_COLOR = 0xFFE6C27A;
    private static final int OFFERING_DIM  = 0xFF7A6640;
    private static final int GRAFT_COLOR   = 0xFF36C5B0;
    private static final int MOUTH_RGB     = 0x3A2A4E;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/grafting_bench_panel");

    /** The loci a sketch tells of, as its tooltip lists them. */
    private static final List<Locus> LOOKS = List.of(Locus.HABIT, Locus.SPREAD, Locus.FEED, Locus.YIELD, Locus.TEMPER);

    /** What the sketches of what may come were last worked out from. */
    private record Asked(Genome mother, Genome father, @Nullable Allele forces, boolean sureFire, boolean seesHidden, int revision)
    {
    }

    private ResearchButton      graft;
    private @Nullable Asked     asked;
    private @Nullable Prospects prospects;
    private int                 comingScroll;

    public GraftingBenchScreen(GraftingBenchMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, GraftingBenchMenu.PANEL_W, GraftingBenchMenu.PANEL_H);
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        graft = addRenderableWidget(new ResearchButton(leftPos + PLATE_X, topPos + PLATE_Y, PLATE_W, PLATE_H, pressed -> press(GraftingBenchTile.BUTTON_GRAFT)));
        graft.toggle = true;
        var herbal = addRenderableWidget(new ResearchButton(leftPos + HERBAL_X, topPos + HERBAL_Y, HERBAL_W, HERBAL_H, true,
                pressed -> minecraft.gui.setScreen(new HerbalScreen(this))));
        herbal.setMessage(Component.translatable("item." + MODID + ".herbal"));
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        super.removed();
    }

    private void press(int id)
    {
        if (minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private void bakePanel()
    {
        var stone = ResearchVoid.readStone(minecraft);
        int width = GraftingBenchMenu.PANEL_W;
        int height = GraftingBenchMenu.PANEL_H;
        var image = new NativeImage(width, height, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() ^ 0x6A7;
        var lights = List.of(new ResearchVoid.Light(MOUTH_X + MOUTH_W / 2D, MOUTH_Y + MOUTH_H * 0.6, MOUTH_W * 0.6, 0.9, MOUTH_RGB));
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, MOUTH_X, MOUTH_Y, MOUTH_W, MOUTH_H, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(width - 1 - x, height - 1 - y));
                int color;
                if (hole >= 0)
                    color = ResearchVoid.voidAt(x, y, hole, 0, lights, seed);
                else if (rim == 0)
                    color = OUTLINE_COLOR;
                else
                    color = ResearchVoid.stoneAt(stone, x, y, Math.min(-hole, rim), seed);
                image.setPixel(x, y, color);
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, PANEL, image);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int width = GraftingBenchMenu.PANEL_W;
        int height = GraftingBenchMenu.PANEL_H;
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0, 0, width, height, width, height);
        for (var slot : menu.slots)
        {
            if (!slot.isActive())
                continue;
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + 18, y + 18, SLOT_BACK);
            graphics.outline(x, y, 18, 18, CELL_LINE);
        }

        sketch(graphics, parent(GraftingBenchTile.MOTHER), leftPos + MOTHER_SKETCH_X, topPos + SKETCH_Y);
        sketch(graphics, parent(GraftingBenchTile.FATHER), leftPos + FATHER_SKETCH_X, topPos + SKETCH_Y);

        int seamX0 = leftPos + SEAM_X0;
        int seamX1 = leftPos + SEAM_X1;
        int seamY = topPos + SEAM_Y;
        graphics.fill(seamX0, seamY, seamX1, seamY + 3, TRACK_COLOR);
        int filled = Math.round((seamX1 - seamX0) * menu.progress());
        if (filled > 0)
            graphics.fill(seamX0, seamY, seamX0 + filled, seamY + 3, GRAFT_COLOR);

        int gaugeY = topPos + GAUGE_Y;
        graphics.fill(seamX0, gaugeY, seamX1, gaugeY + 2, TRACK_COLOR);
        int held = Math.round((seamX1 - seamX0) * Math.min(1F, menu.offering() / (float) GlebeBalance.GRAFT_TANK));
        if (held > 0)
            graphics.fill(seamX0, gaugeY, seamX0 + held, gaugeY + 2, menu.offering() >= GlebeBalance.GRAFT_OFFERING ? OFFERING_COLOR : OFFERING_DIM);
        // A notch where one graft's worth ends
        int notch = seamX0 + (seamX1 - seamX0) * GlebeBalance.GRAFT_OFFERING / GlebeBalance.GRAFT_TANK;
        graphics.fill(notch, gaugeY + 3, notch + 1, gaugeY + 5, RULE_COLOR);
    }

    private ItemStack parent(int slot)
    {
        return menu.slots.get(slot).getItem();
    }

    /** The strain drawn in two-unit blocks, or nothing for an empty slot. */
    private static void sketch(GuiGraphicsExtractor graphics, ItemStack stack, int x0, int y0)
    {
        graphics.fill(x0 - 1, y0 - 1, x0 + SKETCH + 1, y0 + SKETCH + 1, CELL_LINE);
        graphics.fill(x0, y0, x0 + SKETCH, y0 + SKETCH, SLOT_BACK);
        if (!stack.is(GlebeContent.SCION))
            return;
        StrainAtlas.strain(ScionItem.genome(stack)).blit(graphics, x0, y0, SKETCH / StrainSketch.SIZE, 0xFFFFFFFF);
    }

    /** What may come of the two strains laid, by what the player's Herbal knows of them, or null without two. */
    private @Nullable Prospects prospects()
    {
        var mother = parent(GraftingBenchTile.MOTHER);
        var father = parent(GraftingBenchTile.FATHER);
        if (!mother.is(GlebeContent.SCION) || !father.is(GlebeContent.SCION))
            return null;
        var mutagen = parent(GraftingBenchTile.MUTAGEN);
        var forces = GlebeMutagens.push(mutagen, menu.strandChoice());
        var asked = new Asked(ScionItem.genome(mother), ScionItem.genome(father), forces, GlebeMutagens.isSure(mutagen), ClientHerbal.seesHidden(),
                ClientHerbal.revision());
        if (!asked.equals(this.asked))
        {
            this.asked = asked;
            prospects = Prospects.of(ClientHerbal.get(), asked.mother, asked.father, asked.seesHidden, forces, asked.sureFire);
            comingScroll = 0;
        }
        return prospects;
    }

    /** How many sketches there are to show: a plant each, a veiled one where something unknown may show, and a mark after them where there are too many. */
    private static int coming(Prospects prospects)
    {
        return prospects.looks().size() + (prospects.unknown().isEmpty() ? 0 : 1) + (prospects.cut() ? 1 : 0);
    }

    private static int mostComingScroll(Prospects prospects)
    {
        return Math.max(0, Math.ceilDiv(coming(prospects), COMING_COLUMNS) - COMING_ROWS);
    }

    /** The plants the graft may give, a veiled one first where a parent may hide something unknown; returns the hovered one's lines, or none. */
    private List<Component> extractComing(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var prospects = prospects();
        if (prospects == null)
            return List.of();
        List<Component> hovered = List.of();
        graphics.text(font, Component.translatable(MODID + ".grafting_bench.may_come"), leftPos + COMING_X, topPos + COMING_LABEL_Y, MUTED_COLOR, false);
        int veiled = prospects.unknown().isEmpty() ? 0 : 1;
        for (int cell = 0; cell < COMING_COLUMNS * COMING_ROWS; cell++)
        {
            int at = cell + comingScroll * COMING_COLUMNS;
            if (at >= coming(prospects))
                break;
            int x = leftPos + COMING_X + cell % COMING_COLUMNS * COMING_PITCH;
            int y = topPos + COMING_Y + cell / COMING_COLUMNS * COMING_PITCH;
            graphics.fill(x, y, x + COMING_PITCH - 1, y + COMING_PITCH - 1, SLOT_BACK);
            boolean over = mouseX >= x && mouseX < x + COMING_PITCH && mouseY >= y && mouseY < y + COMING_PITCH;
            if (over)
                graphics.outline(x - 1, y - 1, COMING_PITCH + 1, COMING_PITCH + 1, KNOWN_COLOR);
            if (at < veiled)
            {
                StrainAtlas.veiled(Allele.INERT).blit(graphics, x, y, 1, 0xFFFFFFFF);
                graphics.centeredText(font, "?", x + 8, y + 4, ACTIVE_COLOR);
                if (over)
                    hovered = List.of(Component.translatable(MODID + ".grafting_bench.may_come.unknown",
                            HerbalWords.listed(prospects.unknown().stream().map(HerbalWords::locus).toList())));
                continue;
            }
            if (at - veiled >= prospects.looks().size())
            {
                graphics.centeredText(font, "...", x + 8, y + 4, MUTED_COLOR);
                if (over)
                    hovered = List.of(Component.translatable(MODID + ".grafting_bench.may_come.more"));
                continue;
            }
            var look = prospects.looks().get(at - veiled);
            StrainAtlas.strain(look).blit(graphics, x, y, 1, 0xFFFFFFFF);
            if (over)
                hovered = LOOKS.stream().map(locus -> (Component) Component.translatable(MODID + ".grafting_bench.may_come.gene", HerbalWords.locus(locus),
                        HerbalWords.gene(look.expressed(locus)))).toList();
        }
        int most = mostComingScroll(prospects);
        if (most > 0)
        {
            int x = leftPos + COMING_X + COMING_COLUMNS * COMING_PITCH + 1;
            int y = topPos + COMING_Y;
            int height = COMING_ROWS * COMING_PITCH;
            int thumb = Math.max(6, height * COMING_ROWS / (COMING_ROWS + most));
            graphics.fill(x, y, x + 2, y + height, TRACK_COLOR);
            int from = y + (height - thumb) * comingScroll / most;
            graphics.fill(x, from, x + 2, from + thumb, RULE_COLOR);
        }
        return hovered;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        var prospects = prospects();
        if (prospects != null && mouseX >= leftPos + COMING_X && mouseY >= topPos + COMING_Y && mouseX < leftPos + COMING_X + (COMING_COLUMNS + 1) * COMING_PITCH
                && mouseY < topPos + COMING_Y + COMING_ROWS * COMING_PITCH)
        {
            comingScroll = Math.clamp(comingScroll - (int) Math.signum(scrollY), 0, mostComingScroll(prospects));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        graphics.text(font, font.plainSubstrByWidth(title.getString(), GraftingBenchMenu.PANEL_W - 2 * PAD), PAD, TITLE_Y, KNOWN_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        graft.selected = menu.grafting();
        graft.setMessage(Component.translatable(MODID + ".grafting_bench." + (menu.grafting() ? "grafting" : "graft")));
        super.extractContents(graphics, mouseX, mouseY, partialTick);

        @Nullable Component hovered = null;
        var choice = strandLaid() ? menu.strandChoice() : null;
        hovered = traits(graphics, parent(GraftingBenchTile.MOTHER), MOTHER_TRAITS_X, choice, mouseX, mouseY, hovered);
        hovered = traits(graphics, parent(GraftingBenchTile.FATHER), FATHER_TRAITS_X, choice, mouseX, mouseY, hovered);
        extractWhisper(graphics);
        var coming = extractComing(graphics, mouseX, mouseY);

        if (!menu.getCarried().isEmpty())
            return;
        if (!coming.isEmpty())
            ResearchScreen.wrappedTooltip(graphics, font, coming, mouseX, mouseY);
        else if (hovered != null)
            ResearchScreen.wrappedTooltip(graphics, font, hovered, mouseX, mouseY);
        else if (hoveredSlot != null && hoveredSlot.index == GraftingBenchTile.MUTAGEN && !hoveredSlot.hasItem() && menu.knowsSport())
            ResearchScreen.wrappedTooltip(graphics, font, Component.translatable(MODID + ".grafting_bench.mutagen_slot"), mouseX, mouseY);
        else if (mouseX >= leftPos + SEAM_X0 && mouseX < leftPos + SEAM_X1 && mouseY >= topPos + GAUGE_Y - 2 && mouseY < topPos + GAUGE_Y + 5)
            ResearchScreen.wrappedTooltip(graphics, font, Component.translatable(MODID + ".grafting_bench.offering_gauge"), mouseX, mouseY);
    }

    /** A parent's genes, one locus a line; returns the hovered line's description, or what was hovered before. */
    private @Nullable Component traits(GuiGraphicsExtractor graphics, ItemStack stack, int x0, @Nullable Allele choice, int mouseX, int mouseY, @Nullable Component hovered)
    {
        if (!stack.is(GlebeContent.SCION))
            return hovered;
        var genome = ScionItem.genome(stack);
        int x = leftPos + x0;
        for (var locus : Locus.values())
        {
            int y = topPos + TRAITS_Y + locus.ordinal() * TRAIT_LINE;
            var expressed = genome.expressed(locus);
            var hidden = ClientHerbal.get().hidden(genome, locus, ClientHerbal.seesHidden());
            var name = HerbalWords.gene(expressed).getString();
            graphics.text(font, name, x, y, choice != null && choice.locus == locus ? ACTIVE_COLOR : TEXT_COLOR, false);
            // What it hides, once the Herbal can tell, or that it hides something, or that it hides nothing else
            if (hidden.sure())
            {
                boolean named = hidden.gene() != null && ClientHerbal.named(hidden.gene());
                var carried = " / " + (named ? HerbalWords.gene(hidden.gene()).getString() : "?");
                graphics.text(font, font.plainSubstrByWidth(carried, TRAITS_W - font.width(name)), x + font.width(name), y,
                        named ? MUTED_COLOR : ACTIVE_COLOR, false);
            }
            else if (hidden.gene() != null)
                HerbalWords.stud(graphics, x + font.width(name) + HerbalWords.STUD_GAP, y);
            if (mouseX >= x && mouseX < x + TRAITS_W && mouseY >= y - 1 && mouseY < y + TRAIT_LINE - 1)
            {
                var lines = new ArrayList<Component>();
                lines.add(Component.translatable(ScionItem.traitKey(expressed)));
                if (hidden.sure() && hidden.gene() != null && ClientHerbal.named(hidden.gene()))
                    lines.add(Component.translatable(MODID + ".grafting_bench.carries", Component.translatable(ScionItem.traitKey(hidden.gene()))));
                else if (HerbalWords.hidden(genome, locus) != null)
                    lines.add(HerbalWords.hidden(genome, locus));
                if (strandLaid())
                    lines.add(Component.translatable(MODID + ".grafting_bench.strand_hint"));
                var joined = Component.empty();
                for (int i = 0; i < lines.size(); i++)
                    joined.append(i == 0 ? Component.empty() : Component.literal("\n")).append(lines.get(i));
                hovered = lines.size() == 1 ? lines.getFirst() : joined;
            }
        }
        return hovered;
    }

    private boolean strandLaid()
    {
        return GlebeMutagens.isStrand(menu.slots.get(GraftingBenchTile.MUTAGEN).getItem());
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick)
    {
        // With a strand laid, a click on a parent's gene picks its locus, then steps through what it may force there
        if (strandLaid() && menu.getCarried().isEmpty())
        {
            var locus = traitAt(event.x(), event.y());
            if (locus != null)
            {
                press(GraftingBenchTile.BUTTON_CHOOSE + Alleles.rawId(Mutagen.nextChoice(locus, menu.strandChoice())));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private @Nullable Locus traitAt(double mouseX, double mouseY)
    {
        for (int x0 : new int[] { MOTHER_TRAITS_X, FATHER_TRAITS_X })
        {
            int parentSlot = x0 == MOTHER_TRAITS_X ? GraftingBenchTile.MOTHER : GraftingBenchTile.FATHER;
            if (!parent(parentSlot).is(GlebeContent.SCION))
                continue;
            int x = leftPos + x0;
            for (var locus : Locus.values())
            {
                int y = topPos + TRAITS_Y + locus.ordinal() * TRAIT_LINE;
                if (mouseX >= x && mouseX < x + TRAITS_W && mouseY >= y - 1 && mouseY < y + TRAIT_LINE - 1)
                    return locus;
            }
        }
        return null;
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack)
    {
        var lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot == null || hoveredSlot.index != GraftingBenchTile.MUTAGEN)
            return lines;
        lines = new ArrayList<>(lines);
        var push = GlebeMutagens.push(stack, menu.strandChoice());
        if (push == null)
            lines.add(ResearchScreen.marked(Component.translatable(MODID + ".grafting_bench.strand_unchosen"), LACK_COLOR));
        else
            lines.add(ResearchScreen.marked(Component.translatable(MODID + ".grafting_bench.forces",
                    Component.translatable(locusKey(push.locus)), Component.translatable(alleleKey(push))), ACTIVE_COLOR));
        return lines;
    }

    static String locusKey(Locus locus)
    {
        return MODID + ".glebe.locus." + locus.name().toLowerCase(Locale.ROOT);
    }

    static String alleleKey(Allele allele)
    {
        return allele.nameKey();
    }

    private void extractWhisper(GuiGraphicsExtractor graphics)
    {
        String key;
        int color = MUTED_COLOR;
        boolean parents = parent(GraftingBenchTile.MOTHER).is(GlebeContent.SCION) && parent(GraftingBenchTile.FATHER).is(GlebeContent.SCION);
        boolean room = false;
        for (int slot = GraftingBenchTile.OUTPUT; slot < GraftingBenchTile.OUTPUT + GraftingBenchTile.OUTPUTS; slot++)
            room |= menu.slots.get(slot).getItem().isEmpty();
        if (!parents)
            key = "parents";
        else if (strandLaid() && menu.strandChoice() == null)
        {
            key = "strand";
            color = LACK_COLOR;
        }
        else if (!menu.grafting())
            key = "off";
        else if (!room)
        {
            key = "room";
            color = LACK_COLOR;
        }
        else if (menu.waiting())
        {
            key = "offering";
            color = LACK_COLOR;
        }
        else
        {
            key = "grafting";
            color = ACTIVE_COLOR;
        }
        var text = Component.translatable(MODID + ".grafting_bench.whisper." + key);
        var line = font.plainSubstrByWidth(ResearchScreen.marked(text, color).getString(), MOUTH_W - 4);
        graphics.text(font, line, leftPos + MOUTH_X + (MOUTH_W - font.width(line)) / 2, topPos + WHISPER_Y, color, false);
    }
}
