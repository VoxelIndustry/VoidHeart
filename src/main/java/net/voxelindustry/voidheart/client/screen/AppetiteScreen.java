package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.scene.AppetiteScenes;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetite;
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

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Ravenous tool's appetite, opened over the screen its slot was right-clicked in, which stays open beneath and shows again on closing. The tool sits large
 * in the middle of three thin gold rings, ring 1 innermost, with each upgrade a round node on its ring in the research map's colours: teal can be taken,
 * lilac taken, rose lacking, and only a shadow while its research is unknown. Hovering a node shows what it does on a tablet beside it; clicking holds that
 * tablet, with a plate to take it, pressed twice when it would add a price, and for the outer upgrades one to watch their scene over the rings. Arrows walk
 * the nodes and Enter takes the one held. The prices it pays are listed under the rings, then the next, named only once an upgrade that would pay it can
 * be taken.
 */
public class AppetiteScreen extends Screen
{
    private static final Identifier SLAB       = Identifier.fromNamespaceAndPath(MODID, "dynamic/appetite_slab");
    private static final int        DEEP_COLOR = 0xFF07050B;
    private static final int        RIM_MIN    = 20, RIM_MAX = 40;
    private static final int        NODE       = ResearchMapView.NODE_SIZE;
    private static final int        PAD        = 8;
    private static final int        TOP        = 22;
    private static final int        MAX_RADIUS = 110;
    /** Each ring's radius, as a part of the outermost's. */
    private static final float[]    RING_SHARE = {0.45F, 0.73F, 1};
    private static final int        RING_OPEN  = ResearchScreen.GOLDEN_COLOR;
    private static final int        RING_SHUT  = 0x50000000 | ResearchScreen.GOLDEN_RGB;
    /** The tool's scale for each so many pixels of the innermost ring's radius, at least 2. */
    private static final int        TOOL_SCALE_STEP = 22;
    private static final int        PANEL_WIDTH = 170;
    private static final int        PANEL_MIN_WIDTH = 120;
    private static final int        PLATE_HEIGHT = 16;
    private static final int        PLATE_GAP    = 3;
    private static final long       BREATH_MILLIS = 2400;
    private static final int        SHADOW_ALPHA = 110;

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

    private final int    slot;
    private final @Nullable Screen parent;
    /** Set as it closes back onto its parent, which was never told it closed and so must not be told now. */
    private boolean      returningToParent;

    private int left, right;
    private int centerX, centerY;
    private final int[] radii = new int[3];
    /** Each ring's outline as rows of runs, worked out once per size: {x0, y, x1} relative to the centre. */
    private final List<List<int[]>> ringRuns = new ArrayList<>();

    private @Nullable AppetiteUpgrade pinned;
    /** The upgrade whose plate was pressed once and named its price, waiting for the second press. */
    private @Nullable AppetiteUpgrade armed;
    private ResearchButton plate;
    private ResearchButton watch;
    private @Nullable ResearchSceneView sceneView;

    public AppetiteScreen(int slot, @Nullable Screen parent)
    {
        super(Component.translatable("voidheart.appetite.title"));
        this.slot = slot;
        this.parent = parent;
    }

    /** Opens it over whatever screen shows, on the tool in this slot of the player's inventory. */
    public static void open(int slot)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.gui.screen() instanceof AppetiteScreen)
            return;
        minecraft.gui.setScreen(new AppetiteScreen(slot, minecraft.gui.screen()));
    }

    /** Whether this screen shows over that one, which stays open beneath it. */
    public boolean over(@Nullable Screen screen)
    {
        return screen != null && screen == parent;
    }

    public int slot()
    {
        return slot;
    }

    ItemStack tool()
    {
        var player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.getInventory().getItem(slot);
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        left = rim;
        right = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height, false, slot * 31L + 7);

        int prices = PAD + 3 * (font.lineHeight + 3);
        int room = height - TOP - prices - PAD;
        int outer = Math.clamp(room / 2 - NODE / 2 - 2, 30, MAX_RADIUS);
        centerX = width / 2;
        centerY = TOP + room / 2;
        ringRuns.clear();
        for (int ring = 0; ring < 3; ring++)
        {
            radii[ring] = Math.round(outer * RING_SHARE[ring]);
            ringRuns.add(circle(radii[ring]));
        }

        plate = addRenderableWidget(new ResearchButton(0, 0, 80, PLATE_HEIGHT, button -> press()));
        plate.visible = false;
        watch = addRenderableWidget(new ResearchButton(0, 0, 80, PLATE_HEIGHT, button -> watchPinned()));
        watch.setMessage(Component.translatable("voidheart.appetite.watch"));
        watch.visible = false;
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

    public int nodeX(AppetiteUpgrade upgrade)
    {
        return centerX + Math.round(Mth.cos(ANGLES.get(upgrade) * Mth.DEG_TO_RAD) * radii[upgrade.ring() - 1]);
    }

    public int nodeY(AppetiteUpgrade upgrade)
    {
        return centerY + Math.round(Mth.sin(ANGLES.get(upgrade) * Mth.DEG_TO_RAD) * radii[upgrade.ring() - 1]);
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

    /** Holds a node's tablet, as a click on it does, for game tests too. */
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

    /** Presses the held tablet's plate, as a click does, for game tests too. */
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
        ClientPlayNetworking.send(new AppetitePayloads.Take(slot, pinned));
        armed = null;
    }

    /** Plays the held upgrade's scene over the rings, as its plate does, for game tests too. */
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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (sceneView != null)
        {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && sceneView.mouseClicked(event.x(), event.y()))
                sceneView = null;
            return true;
        }
        if (super.mouseClicked(event, doubleClick))
            return true;
        var node = nodeAt(event.x(), event.y());
        pin(node == pinned ? null : node);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (sceneView == null)
        {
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
        if (event.key() == InputConstants.KEY_ESCAPE)
            sceneView = null;
        else
            sceneView.keyPressed(event.key());
        return true;
    }

    @Override
    public void tick()
    {
        if (!RavenousBite.bites(tool()))
            onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.fill(left, 0, right, height, DEEP_COLOR);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);

        var tool = tool();
        var appetite = Appetites.of(tool);
        graphics.centeredText(font, tool.getHoverName(), centerX, PAD, ResearchScreen.KNOWN_COLOR);

        for (int ring = 0; ring < 3; ring++)
        {
            int color = appetite.ringOpen(ring + 1) ? RING_OPEN : RING_SHUT;
            for (var run : ringRuns.get(ring))
                graphics.fill(centerX + run[0], centerY + run[1], centerX + run[2], centerY + run[1] + 1, color);
        }

        int scale = Math.clamp(radii[0] / TOOL_SCALE_STEP, 2, 4);
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX - 8 * scale, centerY - 8 * scale);
        graphics.pose().scale(scale);
        graphics.item(tool, 0, 0);
        graphics.pose().popMatrix();

        long now = Util.getMillis();
        var hovered = nodeAt(mouseX, mouseY);
        for (var upgrade : AppetiteUpgrade.values())
            node(graphics, appetite, upgrade, now);
        if (pinned != null)
            ResearchMapView.brackets(graphics, nodeX(pinned), nodeY(pinned), NODE / 2 + 2, ResearchScreen.TEXT_COLOR);
        if (hovered != null && hovered != pinned)
            ResearchMapView.brackets(graphics, nodeX(hovered), nodeY(hovered), NODE / 2 + 2, ResearchScreen.MUTED_COLOR);

        prices(graphics, appetite);

        var shown = hovered != null ? hovered : pinned;
        plate.visible = false;
        watch.visible = false;
        if (sceneView != null)
        {
            sceneView.extract(graphics, mouseX, mouseY, width, height, left, right, height - PAD);
            var hint = sceneView.tooltip(mouseX, mouseY);
            if (hint != null)
                graphics.setComponentTooltipForNextFrame(font, List.of(hint), mouseX, mouseY);
        }
        else if (shown != null)
            panel(graphics, appetite, shown, shown == pinned);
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

    /** The prices paid, then the next one, named only once an upgrade that would pay it can be taken. */
    private void prices(GuiGraphicsExtractor graphics, Appetite appetite)
    {
        int y = centerY + radii[2] + NODE / 2 + PAD;
        int wide = right - left - PAD * 4;
        var paid = appetite.prices();
        for (var price : paid)
            y = centered(graphics, priceLine(price), wide, y, ResearchScreen.LACK_COLOR);
        var next = Arrays.stream(AppetitePrice.values()).filter(price -> !paid.contains(price)).findFirst();
        if (next.isEmpty())
            return;
        boolean near = Arrays.stream(AppetiteUpgrade.values())
                .anyMatch(upgrade -> upgrade.ring() == next.get().ring() && appetite.canTake(upgrade, ResearchUnlocks::knows));
        if (near)
            centered(graphics, Component.literal(ResearchScreen.WARN_MARK).append(Component.translatable("voidheart.appetite.price.next", priceLine(next.get()))),
                    wide, y, ResearchScreen.LACK_COLOR);
        else
            centered(graphics, Component.translatable("voidheart.appetite.price.sealed"), wide, y, ResearchScreen.MUTED_COLOR);
    }

    /** Writes a line centred, wrapped to a width, and gives where the next one starts. */
    private int centered(GuiGraphicsExtractor graphics, Component text, int width, int y, int color)
    {
        for (var line : font.split(text, width))
        {
            graphics.centeredText(font, line, centerX, y, color);
            y += font.lineHeight + 1;
        }
        return y + 2;
    }

    private static Component priceLine(AppetitePrice price)
    {
        return Component.translatable(price.translationKey()).append(": ").append(Component.translatable(price.translationKey() + ".desc"));
    }

    /** A node's tablet beside it, with the plate to take it when held. */
    private void panel(GuiGraphicsExtractor graphics, Appetite appetite, AppetiteUpgrade upgrade, boolean held)
    {
        var look = lookOf(appetite, upgrade);
        // On the side of the node away from the middle, or the side with more room, narrowed to fit before it would cover the rings
        int nodeX = nodeX(upgrade), nodeY = nodeY(upgrade);
        int roomRight = right - PAD - (nodeX + NODE / 2 + PAD);
        int roomLeft = nodeX - NODE / 2 - PAD - (left + PAD);
        boolean onRight = nodeX >= centerX ? roomRight >= PANEL_MIN_WIDTH || roomRight >= roomLeft : roomLeft < PANEL_MIN_WIDTH && roomRight > roomLeft;
        int panelWidth = Math.clamp(onRight ? roomRight : roomLeft, PANEL_MIN_WIDTH, PANEL_WIDTH);
        int inner = panelWidth - PAD * 2;
        var lines = new ArrayList<FormattedCharSequence>();
        var colors = new ArrayList<Integer>();
        if (look == Look.SHADOW)
        {
            add(lines, colors, Component.translatable("voidheart.appetite.shadow"), inner, ResearchScreen.MUTED_COLOR);
        }
        else
        {
            int nameColor = switch (look)
            {
                case TAKEN -> ResearchScreen.KNOWN_COLOR;
                case TAKEABLE -> ResearchScreen.FRONTIER_COLOR;
                default -> ResearchScreen.TEXT_COLOR;
            };
            add(lines, colors, Component.translatable(upgrade.translationKey()), inner, nameColor);
            add(lines, colors, Component.translatable(upgrade.translationKey() + ".desc"), inner, ResearchScreen.MUTED_COLOR);
            switch (look)
            {
                case TAKEN -> add(lines, colors, Component.translatable("voidheart.appetite.taken"), inner, ResearchScreen.KNOWN_COLOR);
                case LACKING -> add(lines, colors, lack(appetite, upgrade), inner, ResearchScreen.LACK_COLOR);
                default ->
                {
                }
            }
            if (look == Look.TAKEABLE || look == Look.LACKING)
                appetite.priceOf(upgrade).ifPresent(price -> add(lines, colors,
                        Component.literal(ResearchScreen.WARN_MARK).append(Component.translatable("voidheart.appetite.price.adds", priceLine(price))), inner,
                        ResearchScreen.LACK_COLOR));
        }

        boolean plated = held && look == Look.TAKEABLE;
        boolean watched = held && look != Look.SHADOW && AppetiteScenes.sceneOf(upgrade).isPresent();
        int textHeight = lines.size() * (font.lineHeight + 1) + (lines.size() > 1 ? 3 : 0);
        int plates = (plated ? 1 : 0) + (watched ? 1 : 0);
        int panelHeight = PAD * 2 + textHeight + plates * (PLATE_HEIGHT + PLATE_GAP) + (plates > 0 ? PAD - PLATE_GAP : 0);
        int x = onRight ? nodeX + NODE / 2 + PAD : nodeX - NODE / 2 - PAD - panelWidth;
        x = Math.clamp(x, left, Math.max(left, right - panelWidth));
        int y = Math.clamp(nodeY - panelHeight / 2, PAD, Math.max(PAD, height - PAD - panelHeight));
        ResearchScreen.tablet(graphics, new Bounds(x, y, panelWidth, panelHeight));

        int lineY = y + PAD;
        for (int i = 0; i < lines.size(); i++)
        {
            graphics.text(font, lines.get(i), x + PAD, lineY, colors.get(i));
            lineY += font.lineHeight + 1 + (i == 0 ? 3 : 0);
        }

        if (plated)
        {
            boolean priced = appetite.priceOf(upgrade).isPresent();
            plate.setMessage(Component.translatable(armed == upgrade ? "voidheart.appetite.pay" : "voidheart.appetite.take"));
            plate.warning = priced && armed == upgrade;
            plate.setWidth(inner);
            plate.setX(x + PAD);
            plate.setY(y + panelHeight - PAD - PLATE_HEIGHT - (watched ? PLATE_HEIGHT + PLATE_GAP : 0));
            plate.visible = true;
        }
        if (watched)
        {
            watch.setWidth(inner);
            watch.setX(x + PAD);
            watch.setY(y + panelHeight - PAD - PLATE_HEIGHT);
            watch.visible = true;
        }
    }

    private void add(List<FormattedCharSequence> lines, List<Integer> colors, Component text, int width, int color)
    {
        for (var line : font.split(text, width))
        {
            lines.add(line);
            colors.add(color);
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    public void onClose()
    {
        returningToParent = true;
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed()
    {
        // Closed onto anything but the screen beneath, that screen closes too, and is told so as it would have been when this one opened
        if (parent != null && !returningToParent)
            parent.removed();
        minecraft.getTextureManager().release(SLAB);
        super.removed();
    }
}
