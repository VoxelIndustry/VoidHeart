package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.ArmillaryPortalRender;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryChart;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryPayloads;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What an armillary's way was just opened on, lingering a few seconds after the chart closed on its own: the research toast's tablet, with the core in a
 * ring of light turning in the colour of the place.
 */
public class ArmillaryToast implements Toast
{
    private static final int   MIN_WIDTH  = 160;
    private static final int   MAX_TEXT   = 190;
    private static final int   PAD        = 4;
    private static final int   ICON       = 26;
    private static final int   TEXT_GAP   = 8;
    private static final int   TEXT_TOP   = 7;
    private static final int   LINE       = 10;
    private static final int   BOTTOM     = 5;
    private static final int   ITEM       = 16;
    /** Kept under Jade's tooltip, which reaches over a toast's usual place and always shows here, as the player still looks at the armillary. */
    private static final int   DROP       = 54;
    private static final int   RING_DOTS  = 14;
    private static final float RING_SPEED = 0.0012F;

    private static final long DISPLAY_MILLIS = 5000;

    private final ItemStack core = new ItemStack(VoidHeartBlocks.ARMILLARY_CORE);

    private final Component                   name;
    private final List<FormattedCharSequence> details;
    private final int                         rgb;
    private final int                         width;
    private final int                         height;

    private Visibility visibility = Visibility.HIDE;

    public ArmillaryToast(Font font, ArmillaryPayloads.Opened opened)
    {
        Component detail;
        if (opened.target() == ArmillaryChart.SHORES)
        {
            name = Component.translatable(MODID + ".armillary.shores.name");
            detail = Component.translatable(MODID + ".armillary.shores.landing");
            rgb = ArmillaryMapView.SHORES_RGB;
        }
        else if (opened.target() == ArmillaryChart.STRATA)
        {
            name = Component.translatable(MODID + ".armillary.strata.name");
            detail = Component.translatable(MODID + ".armillary.strata.district", opened.district().orElse(Component.empty()));
            rgb = DaedalusTheme.values()[opened.theme()].color();
        }
        else
        {
            var theme = DungeonTheme.byId(opened.theme());
            name = Component.translatable(MODID + ".armillary.bubble.depth", ArmillaryMapView.numeral(opened.difficulty()));
            detail = Component.translatable(MODID + ".armillary.bubble.theme." + (theme == null ? "unknown" : theme.getSerializedName()));
            rgb = ArmillaryPortalRender.themeColor(theme);
        }
        details = font.split(detail, MAX_TEXT);

        int text = Math.max(font.width(title()), font.width(name));
        for (var line : details)
            text = Math.max(text, font.width(line));
        width = Math.max(MIN_WIDTH, textX() + text + PAD * 2);
        height = Math.max(SLOT_HEIGHT, TEXT_TOP + (2 + details.size()) * LINE + BOTTOM);
    }

    public static void show(ArmillaryPayloads.Opened opened)
    {
        var minecraft = Minecraft.getInstance();
        minecraft.gui.toastManager().addToast(new ArmillaryToast(minecraft.font, opened));
    }

    private static Component title()
    {
        return Component.translatable(MODID + ".armillary.toast.title");
    }

    private static int textX()
    {
        return PAD * 2 + ICON + TEXT_GAP;
    }

    /** What it was opened on, for tests. */
    public String name()
    {
        return name.getString();
    }

    @Override
    public Visibility getWantedVisibility()
    {
        return visibility;
    }

    @Override
    public void update(ToastManager manager, long fullyVisibleForMs)
    {
        visibility = fullyVisibleForMs >= DISPLAY_MILLIS * manager.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
    }

    @Override
    public int width()
    {
        return width;
    }

    @Override
    public int height()
    {
        return height;
    }

    /** Counted in slots rather than in its own height, as vanilla does, which would push it past the slots it takes when it isn't the first. */
    @Override
    public float yPos(int firstSlotIndex)
    {
        return firstSlotIndex * SLOT_HEIGHT + DROP;
    }

    /** Counts the room left above it too, so the next toast comes under it. */
    @Override
    public int occcupiedSlotCount()
    {
        return Mth.positiveCeilDiv(DROP + height, SLOT_HEIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs)
    {
        ResearchScreen.tablet(graphics, new ResearchScreen.Bounds(0, 0, width, height));

        int iconX = PAD * 2;
        int iconY = (height - ICON) / 2;
        ResearchMapView.dotRing(graphics, iconX + ICON / 2F - 1, iconY + ICON / 2F - 1, ICON / 2F - 1, RING_DOTS, fullyVisibleForMs * RING_SPEED, ARGB.opaque(rgb));
        graphics.item(core, iconX + (ICON - ITEM) / 2, iconY + (ICON - ITEM) / 2);

        int x = textX();
        int y = TEXT_TOP;
        graphics.text(font, title(), x, y, ResearchScreen.KNOWN_COLOR, false);
        y += LINE;
        graphics.text(font, name, x, y, ResearchScreen.TEXT_COLOR, false);
        for (var line : details)
        {
            y += LINE;
            graphics.text(font, line, x, y, ARGB.opaque(rgb), false);
        }
    }
}
