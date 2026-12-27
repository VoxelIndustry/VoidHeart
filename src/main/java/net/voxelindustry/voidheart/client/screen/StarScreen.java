package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.client.render.star.StarWindowRender;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.StarPayloads;
import net.voxelindustry.voidheart.common.content.star.nursery.StarPayloads.Sharing;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A star or its seed looked at through its nursery's mouth: a tall window onto it, the eye drifting with the cursor, and beside it a tablet telling how it
 * fares and whose it is, with a plate its owner opens it to their covenant by. It closes on its own once the nursery is gone or too far.
 * <p>
 * Per frame: one picture of the star, two tablets and a few lines of text.
 */
public class StarScreen extends Screen
{
    private static final Identifier SLAB = Identifier.fromNamespaceAndPath(MODID, "dynamic/star_slab");
    private static final int DEEP_COLOR = 0xFF07050B;
    private static final int RIM_MIN = 20, RIM_MAX = 40;
    private static final int PAD = 10;
    private static final int GAP = 10;
    /** How much of the mouth's glass the window takes in, in blocks. */
    private static final float GLASS_WIDE = 3.25F, GLASS_TALL = 3.875F;
    private static final int WINDOW_MAX = 256;
    private static final int TABLET_MIN = 120, TABLET_MAX = 180;
    private static final int LINE_GAP   = 4;
    private static final int PLATE_H    = 18;
    /** How far the game sets a tooltip right of and over the place it is given. */
    private static final int TOOLTIP_SET = 12;
    /** How far the eye drifts with the cursor at the screen's edge, in blocks, and how long it takes to get there. */
    private static final float DRIFT        = 1.6F;
    private static final float DRIFT_MILLIS = 220;
    private static final int   ASKS_EVERY   = 10;

    private final BlockPos lance;
    private final StarWindowRender.Window window = new StarWindowRender.Window();
    private final List<List<FormattedCharSequence>> lines = new ArrayList<>();
    private StarPayloads.Told told;
    private int    left, right;
    private Bounds glass;
    private Bounds tablet;
    private @Nullable ResearchButton share;
    private float  driftX, driftZ;
    private long   drawnAt;
    private int    ticks;

    public StarScreen(StarPayloads.Told told)
    {
        super(Component.translatable(MODID + ".star.screen.star"));
        lance = told.lance();
        this.told = told;
    }

    public static void receive(StarPayloads.Told told)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof StarScreen screen && screen.lance.equals(told.lance()))
            screen.tell(told);
        else if (told.opens())
            minecraft.gui.setScreen(new StarScreen(told));
    }

    private void tell(StarPayloads.Told told)
    {
        this.told = told;
        wrap();
        setShare();
    }

    /** Its lance, or null once there is nothing to look at any more. */
    private @Nullable KindlingLanceTile lance()
    {
        return minecraft.level != null && minecraft.player != null && minecraft.player.position().closerThan(Vec3.atCenterOf(lance), StarPayloads.REACH)
                && minecraft.level.getBlockEntity(lance) instanceof KindlingLanceTile tile && tile.isFormed() && tile.look() != null ? tile : null;
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        left = rim;
        right = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height, false, lance.asLong());

        int room = right - left - PAD * 2;
        int tall = Math.min(WINDOW_MAX, height - PAD * 4);
        int wide = Math.min(Math.round(tall * GLASS_WIDE / GLASS_TALL), room - GAP - TABLET_MIN);
        tall = Math.round(wide * GLASS_TALL / GLASS_WIDE);
        int beside = Math.clamp(room - GAP - wide, TABLET_MIN, TABLET_MAX);
        int x = (width - wide - GAP - beside) / 2, y = (height - tall) / 2;
        glass = new Bounds(x, y, wide, tall);
        tablet = new Bounds(x + wide + GAP, y, beside, tall);
        wrap();

        share = addRenderableWidget(new ResearchButton(tablet.x() + PAD, tablet.y() + tablet.height() - PAD - PLATE_H, tablet.width() - PAD * 2, PLATE_H,
                button -> ClientPlayNetworking.send(new StarPayloads.Ask(lance, true))));
        setShare();
    }

    private void wrap()
    {
        lines.clear();
        for (var line : told.lines())
            lines.add(font.split(line, tablet.width() - PAD * 2));
    }

    private void setShare()
    {
        share.visible = told.sharing() != Sharing.NOT_THEIRS;
        share.active = told.sharing() == Sharing.KEPT || told.sharing() == Sharing.OPENED;
        share.setMessage(Component.translatable(MODID + ".star.screen." + (told.sharing() == Sharing.OPENED ? "keep" : "open")));
    }

    @Override
    public void tick()
    {
        if (lance() == null)
            onClose();
        else if (++ticks % ASKS_EVERY == 0)
            ClientPlayNetworking.send(new StarPayloads.Ask(lance, false));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.fill(left, 0, right, height, DEEP_COLOR);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);
        ResearchScreen.tablet(graphics, glass);
        ResearchScreen.tablet(graphics, tablet);
        var tile = lance();
        if (tile == null)
            return;

        long now = Util.getMillis();
        float share = drawnAt == 0 ? 1 : 1 - (float) Math.exp(-(now - drawnAt) / DRIFT_MILLIS);
        drawnAt = now;
        driftX = Mth.lerp(share, driftX, DRIFT * Mth.clamp((mouseX - glass.x() - glass.width() / 2F) / (width / 2F), -1, 1));
        driftZ = Mth.lerp(share, driftZ, DRIFT * Mth.clamp((mouseY - glass.y() - glass.height() / 2F) / (height / 2F), -1, 1));
        int x = glass.x() + 1, y = glass.y() + 1, wide = glass.width() - 2, tall = glass.height() - 2;
        graphics.guiRenderState.addPicturesInPictureState(window.look(tile, minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false), driftX, driftZ, wide / GLASS_WIDE,
                x, y, x + wide, y + tall));

        extractTold(graphics, tile.look().lit());
        extractHint(graphics, mouseX, mouseY);
    }

    private void extractTold(GuiGraphicsExtractor graphics, boolean lit)
    {
        int x = tablet.x() + PAD, y = tablet.y() + PAD, end = tablet.x() + tablet.width() - PAD;
        graphics.text(font, lit ? title : Component.translatable(MODID + ".star.screen.seed"), x, y, ResearchScreen.KNOWN_COLOR);
        y += font.lineHeight + PAD / 2;
        graphics.fill(x, y, end, y + 1, ResearchScreen.RULE_COLOR);
        y += PAD / 2 + 1;
        for (var line : lines)
        {
            for (var piece : line)
            {
                graphics.text(font, piece, x, y, ResearchScreen.TEXT_COLOR);
                y += font.lineHeight + 1;
            }
            y += LINE_GAP;
        }
        // Whose it is stands over the plate that changes it
        var pieces = font.split(told.whose(), end - x);
        int foot = tablet.y() + tablet.height() - PAD - (share.visible ? PLATE_H + LINE_GAP : 0) - pieces.size() * (font.lineHeight + 1);
        for (var piece : pieces)
        {
            graphics.text(font, piece, x, foot, ResearchScreen.MUTED_COLOR);
            foot += font.lineHeight + 1;
        }
    }

    private void extractHint(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (!share.visible || !new Bounds(share.getX(), share.getY(), share.getWidth(), share.getHeight()).contains(mouseX, mouseY))
            return;
        var hint = Component.translatable(MODID + ".star.screen." + switch (told.sharing())
        {
            case OPENED -> "keep.hint";
            case NO_COVENANT -> "alone";
            default -> "open.hint";
        });
        // Under the plate, or it would hide what it tells of
        ResearchScreen.wrappedTooltip(graphics, font, hint, share.getX() - TOOLTIP_SET, share.getY() + share.getHeight() + TOOLTIP_SET + LINE_GAP * 2);
    }

    @Override
    public Component getNarrationMessage()
    {
        var parts = new ArrayList<Component>();
        parts.add(title);
        parts.addAll(told.lines());
        parts.add(told.whose());
        return CommonComponents.joinForNarration(parts.toArray(Component[]::new));
    }

    /** What it tells now, for game tests. */
    public StarPayloads.Told told()
    {
        return told;
    }

    /** The middle of the plate it is opened by, for game tests. */
    public int[] sharePosition()
    {
        return new int[] { share.getX() + share.getWidth() / 2, share.getY() + share.getHeight() / 2 };
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    public void removed()
    {
        super.removed();
        minecraft.getTextureManager().release(SLAB);
    }
}
