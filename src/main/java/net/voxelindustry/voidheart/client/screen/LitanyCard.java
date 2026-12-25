package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.rune.SlateTextures;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Litany;
import net.voxelindustry.voidheart.common.content.rune.LitanyLayout;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The card a pinned litany leaves on the screen: its name, a slate graved as it is to be laid, the crystal shards its tempers are graved with, and beside
 * the Graving Table what keeps it from being laid and the plate that lays it. Hovering a glyph names it as the table does, and a shard names its habit.
 */
final class LitanyCard
{
    static final int WIDTH = 114;

    private static final int PAD        = 5;
    private static final int HEADER     = 20;
    private static final int LINE       = 10;
    private static final int LABEL      = 11;
    private static final int SLOT       = 18;
    private static final int GAP        = 4;
    private static final int ICON       = 9;
    private static final int INNER      = WIDTH - 2 * PAD;
    private static final int CTA_HEIGHT = 14;
    /** A slate shrunk past this no longer reads, so it is left off instead. */
    private static final int LEAST_SLATE = 40;

    private static final int CARD_COLOR      = 0xE00B0810;
    private static final int RULE_COLOR      = 0xFF4A3860;
    private static final int TEXT_COLOR      = 0xFFEDE6FF;
    private static final int MUTED_COLOR     = 0xFFA899BC;
    private static final int ICON_HOVER      = 0xFFEDE6FF;
    private static final int CARRIED_COLOR   = ResearchScreen.FRONTIER_COLOR;
    private static final int REACHABLE_COLOR = 0xFF6AA6FF;

    /**
     * A pinned litany as the card shows it.
     *
     * @param example  the arrangement its page shows, or null
     * @param shown    the slate the card draws: the example, or one found to hold it
     * @param crystals a shard of each habit its tempers are graved with
     */
    record Model(Identifier id, Component name, Litany shape, @Nullable Rune example, @Nullable Rune shown, List<Crystal> crystals)
    {
    }

    /** A temper's shard, shown in an azurium shard of its habit, though any crystal of that habit pays it. */
    record Crystal(Glyph temper, ItemStack icon)
    {
    }

    /** How many shards of a temper's habit the player has: carried, and with what else stands in reach, such as the hoard behind the table. */
    interface Stock
    {
        int carried(Glyph temper);

        int reachable(Glyph temper);
    }

    private ResearchItemPage.Rect slate = new ResearchItemPage.Rect(0, 0, 0, 0);
    private @Nullable Rune        slateRune;
    private float                 slateScale = 1;
    private final List<CrystalSlot> crystalSlots = new ArrayList<>();
    private ResearchItemPage.Rect pin = new ResearchItemPage.Rect(0, 0, 0, 0);

    private record CrystalSlot(Crystal crystal, ResearchItemPage.Rect bounds)
    {
    }

    /** The model of a litany from this client's registries, or null when it is unknown to them. */
    static @Nullable Model of(Identifier id)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return null;
        var shape = minecraft.level.registryAccess().lookup(Litanies.REGISTRY).flatMap(lookup -> lookup.get(ResourceKey.create(Litanies.REGISTRY, id)));
        if (shape.isEmpty())
            return null;
        var litany = shape.get().value();
        var cast = Litanies.castOf(id);
        var example = cast == null ? null : cast.example();
        Rune shown = example;
        if (shown == null)
        {
            var smallest = LitanyLayout.smallest(litany, null);
            shown = smallest == null ? null : LitanyLayout.plan(litany, null, Rune.blank(smallest)).whole();
        }
        return new Model(id, Litanies.name(id), litany, example, shown, crystalsOf(litany));
    }

    /** A shard of each habit the litany's tempers are graved with, in the glyphs' order. */
    static List<Crystal> crystalsOf(Litany litany)
    {
        return litany.glyphs().stream().sorted().filter(glyph -> glyph.role() == GlyphRole.TEMPER && glyph.habit() != null)
                .map(glyph -> new Crystal(glyph, CrystalBundles.shards(CrystalKind.AZURIUM, 1, glyph.habit()))).toList();
    }

    /**
     * How tall the card is with these notes and a plate under it or not.
     */
    static int height(Font font, Model model, List<Component> notes, boolean cta)
    {
        int height = HEADER + PAD;
        if (model.shown() != null)
            height += slateSide(model.shown()) + GAP;
        if (!model.crystals().isEmpty())
            height += LABEL + crystalRows(model) * SLOT + GAP;
        for (var note : notes)
            height += font.split(note, INNER).size() * LINE;
        if (!notes.isEmpty())
            height += GAP;
        if (cta)
            height += CTA_HEIGHT + GAP;
        return height + PAD - GAP;
    }

    /** A row holds as many shards as the card is wide, the rest going on under it. */
    private static final int SHARDS_PER_ROW = INNER / SLOT;

    private static int crystalRows(Model model)
    {
        return (model.crystals().size() + SHARDS_PER_ROW - 1) / SHARDS_PER_ROW;
    }

    private static int slateSide(Rune rune)
    {
        return Math.min(SlateImage.size(rune), INNER);
    }

    /**
     * @param stock  what the player has of each shard, to mark under each, or null to mark nothing
     * @param notes  lines under the shards, such as what keeps it from being laid
     * @param cta    the plate that lays it, placed under the notes, or null
     * @param mouseX where the cursor stands, to light the pin's mark under it, or -1 where nothing can press it
     * @return the card's height
     */
    int extract(GuiGraphicsExtractor graphics, Font font, int x, int y, int maxHeight, Model model, @Nullable Stock stock, List<Component> notes,
                @Nullable ResearchButton cta, int mouseX, int mouseY, float partialTick)
    {
        int full = height(font, model, notes, cta != null);
        // Short of room, the slate gives way first, so the shards and what is said under them still show
        int slateSide = model.shown() == null ? 0 : slateSide(model.shown());
        int side = Math.max(0, slateSide - Math.max(0, full - maxHeight));
        if (side < LEAST_SLATE)
            side = 0;
        int height = Math.min(maxHeight, full - (slateSide - side) - (slateSide > 0 && side == 0 ? GAP : 0));
        int right = x + WIDTH;
        int bottom = y + height - PAD;
        graphics.fill(x, y, right, y + height, CARD_COLOR);
        graphics.outline(x, y, WIDTH, height, RULE_COLOR);

        graphics.fill(x + PAD - 2, y + 2, x + PAD + 14, y + 18, ResearchItemPage.SLOT_PLATE);
        graphics.item(new ItemStack(RuneContent.RUNE_STAFF), x + PAD - 2, y + 2);
        int titleX = x + PAD + 18;
        int pinX = right - PAD - ICON;
        graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(model.name(), pinX - 3 - titleX)), titleX, y + 6, TEXT_COLOR, false);
        pin = new ResearchItemPage.Rect(pinX - 2, y + 3, ICON + 4, ICON + 4);
        int pinTint = pin.contains(mouseX, mouseY) ? ICON_HOVER : ResearchScreen.FRONTIER_COLOR;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, pinX, y + 5, ResearchItemPage.PIN_U, ResearchItemPage.ICON_V, ICON, ICON,
                ResearchMapView.ATLAS, ResearchMapView.ATLAS, pinTint);
        graphics.fill(x + 1, y + HEADER - 1, right - 1, y + HEADER, RULE_COLOR);

        int inner = x + PAD;
        int top = y + HEADER + PAD;
        slateRune = null;
        crystalSlots.clear();
        if (model.shown() != null)
        {
            var rune = model.shown();
            int size = SlateImage.size(rune);
            if (side > 0 && top + side <= bottom)
            {
                int slateX = inner + (INNER - side) / 2;
                var textures = SlateTextures.of(rune);
                graphics.blit(RenderPipelines.GUI_TEXTURED, textures.stone(), slateX, top, 0, 0, side, side, size, size, size, size);
                graphics.blit(RenderPipelines.GUI_TEXTURED, textures.glow(), slateX, top, 0, 0, side, side, size, size, size, size);
                slate = new ResearchItemPage.Rect(slateX, top, side, side);
                slateRune = rune;
                slateScale = side / (float) size;
                top += side + GAP;
            }
        }
        if (!model.crystals().isEmpty() && top + LABEL + crystalRows(model) * SLOT <= bottom)
        {
            graphics.text(font, Component.translatable(MODID + ".page.litany.crystals"), inner, top, MUTED_COLOR, false);
            top += LABEL;
            for (int index = 0; index < model.crystals().size(); index++)
            {
                var crystal = model.crystals().get(index);
                var bounds = new ResearchItemPage.Rect(inner + index % SHARDS_PER_ROW * SLOT, top + index / SHARDS_PER_ROW * SLOT, SLOT - 1, SLOT - 1);
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), ResearchItemPage.SLOT_PLATE);
                graphics.item(crystal.icon(), bounds.x(), bounds.y());
                if (stock != null)
                {
                    int mark = stock.carried(crystal.temper()) >= 1 ? CARRIED_COLOR : stock.reachable(crystal.temper()) >= 1 ? REACHABLE_COLOR : ResearchScreen.LACK_COLOR;
                    graphics.fill(bounds.x(), bounds.y() + bounds.height() - 1, bounds.x() + bounds.width(), bounds.y() + bounds.height(), mark);
                }
                crystalSlots.add(new CrystalSlot(crystal, bounds));
            }
            top += crystalRows(model) * SLOT + GAP;
        }
        int ctaRoom = cta != null ? CTA_HEIGHT + GAP : 0;
        boolean anyNote = false;
        for (var note : notes)
        {
            for (var line : font.split(note, INNER))
            {
                if (top + LINE > bottom - ctaRoom)
                    break;
                graphics.text(font, line, inner, top, MUTED_COLOR, false);
                top += LINE;
                anyNote = true;
            }
        }
        if (anyNote)
            top += GAP;
        if (cta != null)
        {
            cta.setPosition(inner, Math.min(top, bottom - CTA_HEIGHT));
            cta.setWidth(INNER);
            cta.setHeight(CTA_HEIGHT);
            cta.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
        return height;
    }

    boolean overPin(double mouseX, double mouseY)
    {
        return pin.contains(mouseX, mouseY);
    }

    int[] pinPosition()
    {
        return new int[] { pin.x() + pin.width() / 2, pin.y() + pin.height() / 2 };
    }

    /** The glyph drawn under the cursor on the slate as last drawn. */
    Optional<Glyph> glyphAt(double mouseX, double mouseY)
    {
        if (slateRune == null || !slate.contains(mouseX, mouseY))
            return Optional.empty();
        float lip = GravingScreen.SLATE_LIP * slateScale;
        float cell = GravingScreen.CELL * slateScale;
        int cellX = (int) Math.floor((mouseX - slate.x() - lip) / cell);
        int cellY = (int) Math.floor((mouseY - slate.y() - lip) / cell);
        var placement = slateRune.at(cellX, cellY);
        return placement == null ? Optional.empty() : Optional.of(placement.glyph());
    }

    /** The middle of a cell of the slate as last drawn, for tests that hover a glyph. */
    @Nullable int[] cellCenter(int cellX, int cellY)
    {
        if (slateRune == null)
            return null;
        float lip = GravingScreen.SLATE_LIP * slateScale;
        float cell = GravingScreen.CELL * slateScale;
        return new int[] { (int) (slate.x() + lip + (cellX + 0.5F) * cell), (int) (slate.y() + lip + (cellY + 0.5F) * cell) };
    }

    /** What the cursor stands over, said as a tooltip: a glyph as the table names it, or a shard and what it pays. */
    List<Component> tooltip(double mouseX, double mouseY)
    {
        if (pin.contains(mouseX, mouseY))
            return List.of(Component.translatable(MODID + ".page.unpin"));
        var glyph = glyphAt(mouseX, mouseY);
        if (glyph.isPresent())
            return RuneText.glyphTooltip(glyph.get(), ResearchScreen.learnedGlyphs::contains);
        for (var slot : crystalSlots)
            if (slot.bounds().contains(mouseX, mouseY))
                return crystalTooltip(slot.crystal());
        return List.of();
    }

    /** A temper's shard named by its habit, since any crystal of that habit pays it. */
    static List<Component> crystalTooltip(Crystal crystal)
    {
        return List.of(Component.translatable(MODID + ".page.litany.crystal.name", Component.translatable(crystal.temper().habit().translationKey())),
                Component.translatable(MODID + ".page.litany.crystal", RuneText.name(crystal.temper())).withColor(MUTED_COLOR));
    }

    /** The middle of the first shard as last drawn, for tests. */
    @Nullable int[] crystalCenter()
    {
        return crystalSlots.isEmpty() ? null : new int[] { crystalSlots.getFirst().bounds().x() + 8, crystalSlots.getFirst().bounds().y() + 8 };
    }
}
