package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.scene.AppetiteScenes;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetite;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteMenu;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetitePayloads;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetitePrice;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Ravenous tool's appetite above the player's inventory, opened by right-clicking the tool in a slot, so the other tools there can be looked over beside
 * it; a right click on another Ravenous tool turns it to that one. The tool sits in a torn hole in the slab, in the middle of three thin gold rings, ring 1
 * innermost, with each upgrade a round node on its ring in the research map's colours: teal can be taken, lilac taken, rose lacking, and only a shadow while
 * its research is unknown. Hovering a node tells what it does; clicking holds it on the tablet beside the hole, with a plate to take it, pressed twice when
 * it would add a price, and for the outer upgrades one to watch their scene over the whole screen. With nothing held, the tablet lists the prices paid, then
 * the next, named only once an upgrade that would pay it can be taken. Arrows walk the nodes and Enter takes the one held.
 * <p>
 * Per frame: one blit for the baked slab, 36 slot plates, three rings of a few hundred one pixel runs, six nodes and a few lines of text. The slab is baked
 * once per resize.
 */
public class AppetiteScreen extends AbstractContainerScreen<AppetiteMenu>
{
    private static final Identifier PANEL         = Identifier.fromNamespaceAndPath(MODID, "dynamic/appetite_panel");
    private static final int        PANEL_W       = 256;
    private static final int        PANEL_H       = 228;
    private static final int        PAD           = 10;
    private static final int        TITLE_Y       = 8;
    private static final int        WELL_X        = PAD;
    private static final int        WELL_Y        = 20;
    private static final int        WELL          = 116;
    private static final int        TEAR          = 3;
    private static final int        TABLET_X      = WELL_X + WELL + 8;
    private static final int        TABLET_W      = PANEL_W - TABLET_X - PAD;
    private static final int        TABLET_PAD    = 6;
    private static final int        TOOLTIP_WIDTH = 170;
    private static final int        DEEP_COLOR    = 0xFF07050B;
    private static final int        SCENE_RIM     = 20;
    private static final int        SLOT_BACK     = 0xF40B0810;
    private static final int        CELL_LINE     = 0xFF2A2038;
    private static final int        OUTLINE_COLOR = 0xFF040208;
    private static final int        NODE          = ResearchMapView.NODE_SIZE;
    /** Each ring's radius, as a part of the outermost's. */
    private static final float[]    RING_SHARE    = {0.55F, 0.8F, 1};
    private static final int        RING_OPEN     = ResearchScreen.GOLDEN_COLOR;
    private static final int        RING_SHUT     = 0x50000000 | ResearchScreen.GOLDEN_RGB;
    private static final int        PLATE_HEIGHT  = 16;
    private static final int        PLATE_GAP     = 3;
    private static final long       BREATH_MILLIS = 2400;
    private static final int        SHADOW_ALPHA  = 110;

    /** Where each upgrade sits on its ring, in degrees clockwise from the right. */
    private static final Map<AppetiteUpgrade, Float> ANGLES = new EnumMap<>(Map.of(
            AppetiteUpgrade.LEAN_APPETITE, -90F,
            AppetiteUpgrade.TEMPERED, 30F,
            AppetiteUpgrade.GOLD_HUNGER, 150F,
            AppetiteUpgrade.SEALING_MAW, -150F,
            AppetiteUpgrade.ORE_SCENT, -30F,
            AppetiteUpgrade.SECOND_MOUTH, 90F));

    private static final Map<AppetiteUpgrade, ItemStack> ICONS = new EnumMap<>(Map.of(
            AppetiteUpgrade.LEAN_APPETITE, new ItemStack(Items.BREAD),
            AppetiteUpgrade.TEMPERED, new ItemStack(Items.ANVIL),
            AppetiteUpgrade.GOLD_HUNGER, new ItemStack(Items.RAW_GOLD),
            AppetiteUpgrade.SEALING_MAW, new ItemStack(Items.COBBLESTONE),
            AppetiteUpgrade.ORE_SCENT, new ItemStack(Items.DEEPSLATE_DIAMOND_ORE),
            AppetiteUpgrade.SECOND_MOUTH, new ItemStack(Items.GOLDEN_PICKAXE)));

    enum Look
    {
        SHADOW, LACKING, TAKEABLE, TAKEN
    }

    private final int[]             radii    = new int[3];
    /** Each ring's outline as rows of runs, worked out once: {x0, y, x1} relative to the centre. */
    private final List<List<int[]>> ringRuns = new ArrayList<>();

    private @Nullable AppetiteUpgrade   pinned;
    /** The upgrade whose plate was pressed once and named its price, waiting for the second press. */
    private @Nullable AppetiteUpgrade   armed;
    private ResearchButton              plate;
    private ResearchButton              watch;
    private @Nullable ResearchSceneView sceneView;

    public AppetiteScreen(AppetiteMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
        int outer = WELL / 2 - NODE / 2 - 3;
        for (int ring = 0; ring < 3; ring++)
        {
            radii[ring] = Math.round(outer * RING_SHARE[ring]);
            ringRuns.add(circle(radii[ring]));
        }
    }

    /** The slot of the player's inventory the tool shown lies in. */
    public int slot()
    {
        return menu.toolSlot();
    }

    ItemStack tool()
    {
        return menu.tool();
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        plate = addRenderableWidget(new ResearchButton(0, 0, TABLET_W - TABLET_PAD * 2, PLATE_HEIGHT, button -> press()));
        plate.visible = false;
        watch = addRenderableWidget(new ResearchButton(0, 0, TABLET_W - TABLET_PAD * 2, PLATE_HEIGHT, button -> watchPinned()));
        watch.setMessage(Component.translatable("voidheart.appetite.watch"));
        watch.visible = false;
    }

    // The slab, baked once: voidstone with a lip around its edge, and a torn hole for the rings, lit from within like the research map

    private void bakePanel()
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(PANEL_W, PANEL_H, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() + 7;
        var lights = List.of(new ResearchVoid.Light(WELL_X + WELL / 2D, WELL_Y + WELL / 2D, WELL * 0.7, 0.9, ResearchVoid.LIT_RGB));
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, WELL_X, WELL_Y, WELL, WELL, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(PANEL_W - 1 - x, PANEL_H - 1 - y));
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

    /**
     * A one pixel ring as horizontal runs, two on each row but where the ring is flat at its top and bottom.
     */
    static List<int[]> circle(int radius)
    {
        var runs = new ArrayList<int[]>();
        double outer = radius + 0.5, inner = radius - 0.5;
        for (int dy = -radius; dy <= radius; dy++)
        {
            double y = dy;
            int far = (int) Math.floor(Math.sqrt(Math.max(0, outer * outer - y * y)));
            int near = inner * inner - y * y > 0 ? (int) Math.ceil(Math.sqrt(inner * inner - y * y)) : 0;
            // Keep the ring closed where it turns flat: a run reaches at least as far in as the next row's outer edge
            double nextY = Math.abs(dy) + 1;
            int nextFar = nextY > outer ? 0 : (int) Math.floor(Math.sqrt(outer * outer - nextY * nextY));
            near = Math.min(near, Math.max(0, nextFar + 1));
            if (near == 0)
                runs.add(new int[]{-far, dy, far + 1});
            else
            {
                runs.add(new int[]{-far, dy, -near + 1});
                runs.add(new int[]{near, dy, far + 1});
            }
        }
        return runs;
    }

    private int centerX()
    {
        return leftPos + WELL_X + WELL / 2;
    }

    private int centerY()
    {
        return topPos + WELL_Y + WELL / 2;
    }

    public int nodeX(AppetiteUpgrade upgrade)
    {
        return centerX() + Math.round(Mth.cos(ANGLES.get(upgrade) * Mth.DEG_TO_RAD) * radii[upgrade.ring() - 1]);
    }

    public int nodeY(AppetiteUpgrade upgrade)
    {
        return centerY() + Math.round(Mth.sin(ANGLES.get(upgrade) * Mth.DEG_TO_RAD) * radii[upgrade.ring() - 1]);
    }

    private Bounds tablet()
    {
        return new Bounds(leftPos + TABLET_X, topPos + WELL_Y, TABLET_W, WELL);
    }

    static Look lookOf(Appetite appetite, AppetiteUpgrade upgrade)
    {
        if (!ResearchUnlocks.knows(upgrade.research()))
            return Look.SHADOW;
        if (appetite.has(upgrade))
            return Look.TAKEN;
        return appetite.canTake(upgrade, ResearchUnlocks::knows) ? Look.TAKEABLE : Look.LACKING;
    }

    /** Why it can't be taken now, for a node that lacks something. */
    private static Component lack(Appetite appetite, AppetiteUpgrade upgrade)
    {
        String reason;
        if (!upgrade.built())
            reason = "unbuilt";
        else if (!appetite.ringOpen(upgrade.ring()))
            reason = "ring";
        else
            reason = "hungry";
        return Component.literal(ResearchScreen.WARN_MARK).append(Component.translatable("voidheart.appetite.lack." + reason));
    }

    private @Nullable AppetiteUpgrade nodeAt(double mouseX, double mouseY)
    {
        for (var upgrade : AppetiteUpgrade.values())
        {
            double dx = mouseX - nodeX(upgrade), dy = mouseY - nodeY(upgrade);
            if (dx * dx + dy * dy <= NODE * NODE / 4D)
                return upgrade;
        }
        return null;
    }

    public @Nullable AppetiteUpgrade pinned()
    {
        return pinned;
    }

    /** Holds a node on the tablet, as a click on it does, for game tests too. */
    public void pin(@Nullable AppetiteUpgrade upgrade)
    {
        if (upgrade != pinned)
            armed = null;
        pinned = upgrade;
    }

    public boolean armed()
    {
        return armed != null;
    }

    /** Presses the held upgrade's plate, as a click does, for game tests too. */
    public void press()
    {
        if (pinned == null)
            return;
        var appetite = Appetites.of(tool());
        if (lookOf(appetite, pinned) != Look.TAKEABLE)
            return;
        if (appetite.priceOf(pinned).isPresent() && armed != pinned)
        {
            armed = pinned;
            return;
        }
        ClientPlayNetworking.send(new AppetitePayloads.Take(slot(), pinned));
        armed = null;
    }

    /** Plays the held upgrade's scene over the whole screen, as its plate does, for game tests too. */
    public void watchPinned()
    {
        if (pinned == null || lookOf(Appetites.of(tool()), pinned) == Look.SHADOW)
            return;
        var index = AppetiteScenes.sceneOf(pinned);
        var scenes = ResearchScenes.all(AppetiteScenes.RESEARCH);
        if (index.isEmpty() || index.get() >= scenes.size())
            return;
        var research = Knowledge.tree(minecraft.level.registryAccess()).get(AppetiteScenes.RESEARCH);
        sceneView = new ResearchSceneView(font, scenes, ConstellationLook.of(research == null ? Constellation.RITES : research.constellation()));
        sceneView.showScene(index.get());
    }

    public boolean watching()
    {
        return sceneView != null;
    }

    /** The scene shown, as its tab's index, or -1 with none. */
    public int watchedScene()
    {
        return sceneView == null ? -1 : sceneView.shownScene();
    }

    /** The middle of the plate taking the held upgrade as last drawn, or null when it isn't shown. */
    public int @Nullable [] takePlate()
    {
        return plate.visible ? new int[]{plate.getX() + plate.getWidth() / 2, plate.getY() + plate.getHeight() / 2} : null;
    }

    /** The middle of the plate to watch the held upgrade's scene as last drawn, or null when it isn't shown. */
    public int @Nullable [] watchPlate()
    {
        return watch.visible ? new int[]{watch.getX() + watch.getWidth() / 2, watch.getY() + watch.getHeight() / 2} : null;
    }

    /** Opens another tab of the scenes, for game tests. */
    public void showScene(int index)
    {
        sceneView.showScene(index);
    }

    public int sceneSteps()
    {
        return sceneView.steps();
    }

    /** Holds the scene still at the end of a step, for game tests. */
    public void holdScene(int step)
    {
        sceneView.holdAtEndOf(step);
    }

    /** Holds the scene still a number of ticks into a step, for game tests. */
    public void holdScene(int step, int offset)
    {
        sceneView.holdAt(step, offset);
    }

    // Input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (sceneView != null)
        {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && sceneView.mouseClicked(event.x(), event.y()))
                sceneView = null;
            return true;
        }
        var node = nodeAt(event.x(), event.y());
        if (node != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT)
        {
            pin(node == pinned ? null : node);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        return sceneView != null || super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        return sceneView != null || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        return sceneView != null || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (sceneView != null)
        {
            if (event.key() == InputConstants.KEY_ESCAPE)
                sceneView = null;
            else
                sceneView.keyPressed(event.key());
            return true;
        }
        // Arrows walk the nodes round the rings and Enter takes the one held, beside the mouse
        int step = switch (event.key())
        {
            case InputConstants.KEY_RIGHT, InputConstants.KEY_DOWN -> 1;
            case InputConstants.KEY_LEFT, InputConstants.KEY_UP -> -1;
            default -> 0;
        };
        var upgrades = AppetiteUpgrade.values();
        if (step != 0)
        {
            pin(upgrades[pinned == null ? (step > 0 ? 0 : upgrades.length - 1) : Math.floorMod(pinned.ordinal() + step, upgrades.length)]);
            return true;
        }
        if ((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) && getFocused() == null && pinned != null)
        {
            press();
            return true;
        }
        return super.keyPressed(event);
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        for (var slot : menu.slots)
        {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + 18, y + 18, SLOT_BACK);
            graphics.outline(x, y, 18, 18, CELL_LINE);
        }
        ResearchScreen.tablet(graphics, tablet());

        var appetite = Appetites.of(tool());
        int centerX = centerX(), centerY = centerY();
        for (int ring = 0; ring < 3; ring++)
        {
            int color = appetite.ringOpen(ring + 1) ? RING_OPEN : RING_SHUT;
            for (var run : ringRuns.get(ring))
                graphics.fill(centerX + run[0], centerY + run[1], centerX + run[2], centerY + run[1] + 1, color);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        // Cut to fit with its style kept, so a renamed or rare tool reads as it does in its tooltip
        graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(title, PANEL_W - 2 * PAD)), PAD, TITLE_Y, ResearchScreen.KNOWN_COLOR,
                false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        if (sceneView == null)
        {
            super.extractRenderState(graphics, mouseX, mouseY, a);
            return;
        }
        // A scene plays over the whole screen, the slots blind beneath it
        graphics.nextStratum();
        graphics.fill(0, 0, width, height, DEEP_COLOR);
        sceneView.extract(graphics, mouseX, mouseY, width, height, SCENE_RIM, width - SCENE_RIM, height - PAD);
        var hint = sceneView.tooltip(mouseX, mouseY);
        if (hint != null)
            graphics.setComponentTooltipForNextFrame(font, List.of(hint), mouseX, mouseY);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        var tool = tool();
        var appetite = Appetites.of(tool);
        graphics.item(tool, centerX() - 8, centerY() - 8);

        long now = Util.getMillis();
        var hovered = nodeAt(mouseX, mouseY);
        for (var upgrade : AppetiteUpgrade.values())
            node(graphics, appetite, upgrade, now);
        if (pinned != null)
            ResearchMapView.brackets(graphics, nodeX(pinned), nodeY(pinned), NODE / 2 + 2, ResearchScreen.TEXT_COLOR);
        if (hovered != null && hovered != pinned)
            ResearchMapView.brackets(graphics, nodeX(hovered), nodeY(hovered), NODE / 2 + 2, ResearchScreen.MUTED_COLOR);

        plate.visible = false;
        watch.visible = false;
        if (pinned != null)
            held(graphics, appetite, pinned);
        else
            prices(graphics, appetite);

        super.extractContents(graphics, mouseX, mouseY, partialTick);
        if (hovered != null)
            graphics.setTooltipForNextFrame(font, tooltip(appetite, hovered), mouseX, mouseY);
    }

    private void node(GuiGraphicsExtractor graphics, Appetite appetite, AppetiteUpgrade upgrade, long now)
    {
        int x = nodeX(upgrade) - NODE / 2, y = nodeY(upgrade) - NODE / 2;
        switch (lookOf(appetite, upgrade))
        {
            case SHADOW -> ResearchMapView.sprite(graphics, 3, x, y, ARGB.color(SHADOW_ALPHA, 0xFFFFFF));
            case LACKING ->
            {
                ResearchMapView.sprite(graphics, 3, x, y, ResearchScreen.LACK_COLOR);
                graphics.item(ICONS.get(upgrade), x + 4, y + 4);
            }
            case TAKEABLE ->
            {
                float breath = 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / BREATH_MILLIS + upgrade.ordinal());
                ResearchMapView.sprite(graphics, 6, x, y, ARGB.color((int) (40 + 150 * breath), ResearchScreen.FRONTIER_RGB));
                ResearchMapView.sprite(graphics, 1, x, y, 0xFFFFFFFF);
                graphics.item(ICONS.get(upgrade), x + 4, y + 4);
            }
            case TAKEN ->
            {
                ResearchMapView.sprite(graphics, 0, x, y, 0xFFFFFFFF);
                graphics.item(ICONS.get(upgrade), x + 4, y + 4);
            }
        }
    }

    /** What a hovered node tells: its name, what it does, whether it is taken or what it lacks, and the price it would add. */
    private List<FormattedCharSequence> tooltip(Appetite appetite, AppetiteUpgrade upgrade)
    {
        var lines = new ArrayList<FormattedCharSequence>();
        var look = lookOf(appetite, upgrade);
        if (look == Look.SHADOW)
        {
            lines.addAll(font.split(Component.translatable("voidheart.appetite.shadow").withColor(ResearchScreen.MUTED_COLOR), TOOLTIP_WIDTH));
            return lines;
        }
        lines.addAll(font.split(Component.translatable(upgrade.translationKey()).withColor(nameColor(look)), TOOLTIP_WIDTH));
        lines.addAll(font.split(Component.translatable(upgrade.translationKey() + ".desc").withColor(ResearchScreen.MUTED_COLOR), TOOLTIP_WIDTH));
        status(appetite, upgrade, look).ifPresent(line -> lines.addAll(font.split(line, TOOLTIP_WIDTH)));
        if (look == Look.TAKEABLE || look == Look.LACKING)
            appetite.priceOf(upgrade).ifPresent(price -> lines.addAll(font.split(Component.literal(ResearchScreen.WARN_MARK)
                    .append(Component.translatable("voidheart.appetite.price.adds", priceLine(price))).withColor(ResearchScreen.LACK_COLOR), TOOLTIP_WIDTH)));
        return lines;
    }

    private static int nameColor(Look look)
    {
        return switch (look)
        {
            case TAKEN -> ResearchScreen.KNOWN_COLOR;
            case TAKEABLE -> ResearchScreen.FRONTIER_COLOR;
            default -> ResearchScreen.TEXT_COLOR;
        };
    }

    private static Optional<Component> status(Appetite appetite, AppetiteUpgrade upgrade, Look look)
    {
        return switch (look)
        {
            case TAKEN -> Optional.of(Component.translatable("voidheart.appetite.taken").withColor(ResearchScreen.KNOWN_COLOR));
            case LACKING -> Optional.of(lack(appetite, upgrade).copy().withColor(ResearchScreen.LACK_COLOR));
            default -> Optional.empty();
        };
    }

    /** The held node on the tablet: its name, whether it is taken, what it lacks or the price it adds, and the plates to take it and watch it. */
    private void held(GuiGraphicsExtractor graphics, Appetite appetite, AppetiteUpgrade upgrade)
    {
        var tablet = tablet();
        int inner = tablet.width() - TABLET_PAD * 2;
        int x = tablet.x() + TABLET_PAD;
        int y = tablet.y() + TABLET_PAD;
        var look = lookOf(appetite, upgrade);
        if (look == Look.SHADOW)
        {
            write(graphics, Component.translatable("voidheart.appetite.shadow"), x, y, inner, ResearchScreen.MUTED_COLOR);
            return;
        }
        y = write(graphics, Component.translatable(upgrade.translationKey()), x, y, inner, nameColor(look)) + 3;
        var status = status(appetite, upgrade, look);
        if (status.isPresent())
            y = write(graphics, status.get(), x, y, inner, ResearchScreen.TEXT_COLOR);
        var price = look == Look.TAKEABLE || look == Look.LACKING ? appetite.priceOf(upgrade) : Optional.<AppetitePrice> empty();
        if (price.isPresent())
            write(graphics, Component.literal(ResearchScreen.WARN_MARK)
                    .append(Component.translatable("voidheart.appetite.price.adds", Component.translatable(price.get().translationKey()))), x, y, inner,
                    ResearchScreen.LACK_COLOR);

        int bottom = tablet.y() + tablet.height() - TABLET_PAD;
        if (AppetiteScenes.sceneOf(upgrade).isPresent())
        {
            watch.setPosition(x, bottom - PLATE_HEIGHT);
            watch.visible = true;
            bottom -= PLATE_HEIGHT + PLATE_GAP;
        }
        if (look == Look.TAKEABLE)
        {
            plate.setMessage(Component.translatable(armed == upgrade ? "voidheart.appetite.pay" : "voidheart.appetite.take"));
            plate.warning = price.isPresent() && armed == upgrade;
            plate.setPosition(x, bottom - PLATE_HEIGHT);
            plate.visible = true;
        }
    }

    /** The prices paid, then the next one, named only once an upgrade that would pay it can be taken. */
    private void prices(GuiGraphicsExtractor graphics, Appetite appetite)
    {
        var tablet = tablet();
        int inner = tablet.width() - TABLET_PAD * 2;
        int x = tablet.x() + TABLET_PAD;
        int y = tablet.y() + TABLET_PAD;
        y = write(graphics, Component.translatable("voidheart.appetite.prices"), x, y, inner, ResearchScreen.MUTED_COLOR) + 3;
        var paid = appetite.prices();
        for (var price : paid)
            y = write(graphics, Component.translatable(price.translationKey()), x, y, inner, ResearchScreen.LACK_COLOR) + 1;
        var next = Arrays.stream(AppetitePrice.values()).filter(price -> !paid.contains(price)).findFirst();
        if (next.isEmpty())
            return;
        y += 2;
        boolean near = Arrays.stream(AppetiteUpgrade.values())
                .anyMatch(upgrade -> upgrade.ring() == next.get().ring() && appetite.canTake(upgrade, ResearchUnlocks::knows));
        if (near)
            write(graphics, Component.literal(ResearchScreen.WARN_MARK).append(Component.translatable("voidheart.appetite.price.next", priceLine(next.get()))),
                    x, y, inner, ResearchScreen.LACK_COLOR);
        else
            write(graphics, Component.translatable("voidheart.appetite.price.sealed"), x, y, inner, ResearchScreen.MUTED_COLOR);
    }

    /** Writes text wrapped to a width, and gives where the next line starts. */
    private int write(GuiGraphicsExtractor graphics, Component text, int x, int y, int width, int color)
    {
        for (var line : font.split(text, width))
        {
            graphics.text(font, line, x, y, color, false);
            y += font.lineHeight + 1;
        }
        return y;
    }

    private static Component priceLine(AppetitePrice price)
    {
        return Component.translatable(price.translationKey()).append(": ").append(Component.translatable(price.translationKey() + ".desc"));
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        super.removed();
    }
}
