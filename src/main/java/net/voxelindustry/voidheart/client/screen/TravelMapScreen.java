package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorPayloads;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorTerrain;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorView;
import net.voxelindustry.voidheart.common.ley.anchor.WroughtAnchorBalance;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Top-down map of the ley lines around an anchor, north up. Clicking an awakened linked anchor travels to it. At a wrought anchor the name above
 * the map can be edited, and every other wrought anchor of the level is listed beside it, each trip costing void energy.
 */
public class TravelMapScreen extends Screen
{
    private static final int MARGIN = 28;
    private static final int HOVER_RADIUS = 8;

    private static final int PANEL_COLOR = 0xE0120E17;
    private static final int BORDER_COLOR = 0xFF3B2C43;
    private static final int LINE_GLOW_COLOR = 0x305B3FA8;
    private static final int LINE_CORE_COLOR = 0xC08E6BE8;
    private static final int MOTE_RGB = 0xD9CCFF;
    private static final int MOTE_ALPHA = 110;
    private static final float GLOW_HALF_WIDTH = 2.5F;
    private static final float CORE_HALF_WIDTH = 0.6F;
    private static final float MOTE_SPACING = 40;
    private static final float MOTE_SPEED = 12;
    private static final int MOTE_TAIL = 8;
    private static final float LINE_FADE_BLOCKS = 160;
    private static final float LINE_MIN_FADE = 0.3F;
    private static final float LINE_PIECE_LENGTH = 6;
    private static final int SOURCE_COLOR = 0xFFE8F8F5;
    private static final int ACTIVE_COLOR = 0xFF36C5B0;
    private static final int DORMANT_COLOR = 0xFF6E5478;
    private static final int HOVER_COLOR = 0xFF73D1DF;
    private static final int WROUGHT_COLOR = 0xFFC9A6F2;
    private static final int MUTED_COLOR = 0xFF8A7A99;

    private static final int LIST_WIDTH = 150;
    private static final int LIST_GAP = 8;
    private static final int LIST_HEADER = 16;
    private static final int ROW_HEIGHT = 22;

    private static final float TERRAIN_OPACITY = 0.28F;
    private static final float HILL_SHADING = 1.6F;
    private static final int CONTOUR_INTERVAL = 16;
    private static final int CONTOUR_COLOR = 0x14000000;
    private static final int COAST_COLOR = 0x28B8C8D8;
    private static final int TEXELS_PER_CELL = 4;
    private static final Identifier TERRAIN_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "dynamic/travel_map_terrain");

    private final AnchorPayloads.TravelMap map;

    private AnchorPayloads.Terrain terrain;

    private int left, top, right, bottom;
    private double centerX, centerZ, scale;

    private EditBox nameBox;
    private String sentName;
    private int listLeft, listScroll;

    public TravelMapScreen(AnchorPayloads.TravelMap map)
    {
        super(Component.translatable("voidheart.travel_map.title", map.source().name()));
        this.map = map;
    }

    @Override
    protected void init()
    {
        left = MARGIN;
        right = width - MARGIN - (map.far().isEmpty() ? 0 : LIST_WIDTH + LIST_GAP);
        listLeft = right + LIST_GAP;
        top = MARGIN + 6;
        bottom = height - MARGIN;

        if (map.source().wrought())
        {
            if (sentName == null)
                sentName = map.source().name();
            var previous = nameBox == null ? sentName : nameBox.getValue();
            nameBox = new EditBox(font, width / 2 - 90, top - 18, 180, 14, Component.translatable("voidheart.travel_map.rename"));
            nameBox.setMaxLength(WroughtAnchorBalance.NAME_MAX_LENGTH);
            nameBox.setCentered(true);
            nameBox.setValue(previous);
            addRenderableWidget(nameBox);
        }

        int minX = map.source().x(), maxX = minX, minZ = map.source().z(), maxZ = minZ;
        for (var anchor : map.linked())
        {
            minX = Math.min(minX, anchor.x());
            maxX = Math.max(maxX, anchor.x());
            minZ = Math.min(minZ, anchor.z());
            maxZ = Math.max(maxZ, anchor.z());
        }
        centerX = (minX + maxX) / 2D;
        centerZ = (minZ + maxZ) / 2D;

        double spanX = Math.max(AnchorTerrain.MIN_SPAN, (maxX - minX) * AnchorTerrain.MAP_PADDING);
        double spanZ = Math.max(AnchorTerrain.MIN_SPAN, (maxZ - minZ) * AnchorTerrain.MAP_PADDING);
        scale = Math.min((right - left) / spanX, (bottom - top) / spanZ);
    }

    private float screenX(double worldX)
    {
        return (float) ((left + right) / 2D + (worldX - centerX) * scale);
    }

    private float screenY(double worldZ)
    {
        return (float) ((top + bottom) / 2D + (worldZ - centerZ) * scale);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.fill(left, top, right, bottom, PANEL_COLOR);
        graphics.outline(left - 1, top - 1, right - left + 2, bottom - top + 2, BORDER_COLOR);
        if (nameBox == null)
            graphics.centeredText(font, title, width / 2, top - 12, 0xFFFFFFFF);

        graphics.enableScissor(left, top, right, bottom);
        if (terrain != null)
            drawTerrain(graphics);
        else
            graphics.text(font, Component.translatable("voidheart.travel_map.surveying"), left + 6, bottom - 12, 0xFF8A7A99);
        drawLeyLines(graphics);

        var hovered = hovered(mouseX, mouseY);
        if (hovered == null)
            hovered = hoveredRow(mouseX, mouseY);
        for (var anchor : onMap().toList())
        {
            int color = anchor == hovered ? HOVER_COLOR : anchor.wrought() ? WROUGHT_COLOR : anchor.travelable() ? ACTIVE_COLOR : DORMANT_COLOR;
            marker(graphics, anchor, anchor.travelable() ? 5 : 4, color, !anchor.travelable());
        }
        marker(graphics, map.source(), 6, SOURCE_COLOR, false);
        graphics.disableScissor();

        if (map.linked().isEmpty() && map.far().isEmpty())
            graphics.centeredText(font, Component.translatable("voidheart.travel_map.empty"), (left + right) / 2, bottom - 20, 0xFFB8A9D9);
        if (!map.far().isEmpty())
            drawList(graphics, hovered);

        if (hovered != null)
            graphics.setComponentTooltipForNextFrame(font, tooltip(hovered), mouseX, mouseY);
        else if (Math.hypot(mouseX - screenX(map.source().x()), mouseY - screenY(map.source().z())) <= HOVER_RADIUS)
            graphics.setComponentTooltipForNextFrame(font, List.of(
                    Component.literal(map.source().name()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
                    Component.translatable("voidheart.travel_map.here").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)), mouseX, mouseY);
    }

    public long sourceId()
    {
        return map.source().id();
    }

    /**
     * Linked anchors, then far ones that happen to fall inside the map.
     */
    private Stream<AnchorView> onMap()
    {
        return Stream.concat(map.linked().stream(), map.far().stream().filter(anchor ->
        {
            float x = screenX(anchor.x());
            float y = screenY(anchor.z());
            return x >= left && x <= right && y >= top && y <= bottom;
        }));
    }

    private int visibleRows()
    {
        return Math.max(1, (bottom - top - LIST_HEADER) / ROW_HEIGHT);
    }

    /**
     * Every other wrought anchor, closest first, with how far it is and what the trip draws.
     */
    private void drawList(GuiGraphicsExtractor graphics, AnchorView hovered)
    {
        int listRight = listLeft + LIST_WIDTH;
        graphics.fill(listLeft, top, listRight, bottom, PANEL_COLOR);
        graphics.outline(listLeft - 1, top - 1, LIST_WIDTH + 2, bottom - top + 2, BORDER_COLOR);
        graphics.text(font, Component.translatable("voidheart.travel_map.wrought"), listLeft + 6, top + 4, WROUGHT_COLOR);

        int rows = visibleRows();
        listScroll = Math.clamp(listScroll, 0, Math.max(0, map.far().size() - rows));
        for (int row = 0; row < rows && listScroll + row < map.far().size(); row++)
        {
            var anchor = map.far().get(listScroll + row);
            int y = top + LIST_HEADER + row * ROW_HEIGHT;
            if (anchor == hovered)
                graphics.fill(listLeft + 1, y, listRight - 1, y + ROW_HEIGHT - 1, 0x30C9A6F2);

            var name = font.plainSubstrByWidth(anchor.name(), LIST_WIDTH - 12);
            graphics.text(font, name, listLeft + 6, y + 2, anchor == hovered ? HOVER_COLOR : 0xFFE8E0F0);
            graphics.text(font, Component.translatable("voidheart.travel_map.row", distanceTo(anchor), cost(anchor)), listLeft + 6, y + 12, MUTED_COLOR);
        }

        if (map.far().size() > rows)
        {
            int trackHeight = bottom - top - LIST_HEADER;
            int thumbHeight = Math.max(8, trackHeight * rows / map.far().size());
            int thumbTop = top + LIST_HEADER + (trackHeight - thumbHeight) * listScroll / (map.far().size() - rows);
            graphics.fill(listRight - 3, thumbTop, listRight - 1, thumbTop + thumbHeight, BORDER_COLOR);
        }
    }

    private AnchorView hoveredRow(double mouseX, double mouseY)
    {
        if (map.far().isEmpty() || mouseX < listLeft || mouseX >= listLeft + LIST_WIDTH || mouseY < top + LIST_HEADER)
            return null;
        int row = (int) ((mouseY - top - LIST_HEADER) / ROW_HEIGHT);
        int index = listScroll + row;
        return row < visibleRows() && index >= 0 && index < map.far().size() ? map.far().get(index) : null;
    }

    private int distanceTo(AnchorView anchor)
    {
        return (int) Math.hypot(anchor.x() - map.source().x(), anchor.z() - map.source().z());
    }

    private long cost(AnchorView anchor)
    {
        return WroughtAnchorBalance.travelCost(Math.hypot(anchor.x() - map.source().x(), anchor.z() - map.source().z()));
    }

    /**
     * Bakes the sampled terrain into a texture once: biome color lit from the north west by the slope and
     * lifted with elevation, water darkened with depth, faded into the panel so it stays a background,
     * with contour lines and coastlines drawn on cell edges.
     */
    public void setTerrain(AnchorPayloads.Terrain terrain)
    {
        int sizeX = terrain.sizeX();
        int sizeZ = terrain.sizeZ();
        var image = new NativeImage(sizeX * TEXELS_PER_CELL, sizeZ * TEXELS_PER_CELL, false);

        for (int j = 0; j < sizeZ; j++)
        {
            for (int i = 0; i < sizeX; i++)
            {
                int index = j * sizeX + i;
                int height = terrain.heights()[index];
                boolean water = terrain.isWater(index);

                float light;
                if (water)
                    light = 1 - Math.min(terrain.seaLevel() - height, 48) / 96F;
                else
                {
                    float slopeX = (heightAt(terrain, i + 1, j) - heightAt(terrain, i - 1, j)) / (2F * terrain.step());
                    float slopeZ = (heightAt(terrain, i, j + 1) - heightAt(terrain, i, j - 1)) / (2F * terrain.step());
                    light = Math.clamp(1 - (slopeX + slopeZ) * HILL_SHADING, 0.55F, 1.4F);
                    light *= 0.85F + 0.3F * Math.clamp((height - terrain.seaLevel()) / 160F, 0, 1);
                }

                int rgb = terrain.colors()[index];
                int shaded = ARGB.color(255,
                        Math.min(255, (int) (ARGB.red(rgb) * light)),
                        Math.min(255, (int) (ARGB.green(rgb) * light)),
                        Math.min(255, (int) (ARGB.blue(rgb) * light)));
                int color = ARGB.srgbLerp(TERRAIN_OPACITY, PANEL_COLOR | 0xFF000000, shaded);

                int x0 = i * TEXELS_PER_CELL;
                int y0 = j * TEXELS_PER_CELL;
                image.fillRect(x0, y0, TEXELS_PER_CELL, TEXELS_PER_CELL, color);

                int east = i + 1 < sizeX ? edgeBetween(terrain, index, index + 1) : 0;
                int south = j + 1 < sizeZ ? edgeBetween(terrain, index, index + sizeX) : 0;
                for (int k = 0; k < TEXELS_PER_CELL; k++)
                {
                    if (east != 0)
                        image.setPixel(x0 + TEXELS_PER_CELL - 1, y0 + k, overlay(color, east));
                    if (south != 0)
                        image.setPixel(x0 + k, y0 + TEXELS_PER_CELL - 1, overlay(color, south));
                }
            }
        }

        var textures = minecraft.getTextureManager();
        textures.release(TERRAIN_TEXTURE);
        var texture = new DynamicTexture(() -> "Travel map terrain", image);
        texture.upload();
        textures.register(TERRAIN_TEXTURE, texture);
        this.terrain = terrain;
    }

    private static int overlay(int color, int edge)
    {
        int line = edge == 2 ? COAST_COLOR : CONTOUR_COLOR;
        return ARGB.srgbLerp(ARGB.alpha(line) / 255F, color, line | 0xFF000000);
    }

    @Override
    public void removed()
    {
        sendName();
        if (terrain != null)
            minecraft.getTextureManager().release(TERRAIN_TEXTURE);
        super.removed();
    }

    /**
     * 1 when a contour line runs between the two cells, 2 for a coastline, 0 otherwise.
     */
    private static byte edgeBetween(AnchorPayloads.Terrain terrain, int a, int b)
    {
        boolean waterA = terrain.isWater(a);
        if (waterA != terrain.isWater(b))
            return 2;
        if (!waterA && Math.floorDiv(terrain.heights()[a], CONTOUR_INTERVAL) != Math.floorDiv(terrain.heights()[b], CONTOUR_INTERVAL))
            return 1;
        return 0;
    }

    private static int heightAt(AnchorPayloads.Terrain terrain, int i, int j)
    {
        int clampedI = Math.clamp(i, 0, terrain.sizeX() - 1);
        int clampedJ = Math.clamp(j, 0, terrain.sizeZ() - 1);
        return terrain.heights()[clampedJ * terrain.sizeX() + clampedI];
    }

    private void drawTerrain(GuiGraphicsExtractor graphics)
    {
        int x0 = Math.round(screenX(terrain.minX()));
        int y0 = Math.round(screenY(terrain.minZ()));
        int x1 = Math.round(screenX(terrain.minX() + terrain.sizeX() * terrain.step()));
        int y1 = Math.round(screenY(terrain.minZ() + terrain.sizeZ() * terrain.step()));
        int textureWidth = terrain.sizeX() * TEXELS_PER_CELL;
        int textureHeight = terrain.sizeZ() * TEXELS_PER_CELL;

        graphics.blit(RenderPipelines.GUI_TEXTURED, TERRAIN_TEXTURE, x0, y0, 0, 0, x1 - x0, y1 - y0,
                textureWidth, textureHeight, textureWidth, textureHeight);
    }

    /**
     * Each line is a soft glow under a thin core, with motes drifting along it in its flow direction.
     * Lines are centered on their path and every node gets a joint so segments meet cleanly.
     */
    private void drawLeyLines(GuiGraphicsExtractor graphics)
    {
        float drift = (Util.getMillis() % 1_000_000L) / 1000F * MOTE_SPEED;
        var joints = new HashSet<Long>();

        for (var line : map.lines())
        {
            joints.add((long) line.fromX() << 32 | line.fromZ() & 0xFFFFFFFFL);
            joints.add((long) line.toX() << 32 | line.toZ() & 0xFFFFFFFFL);
            fadingLine(graphics, screenX(line.fromX()), screenY(line.fromZ()), screenX(line.toX()), screenY(line.toZ()), GLOW_HALF_WIDTH, LINE_GLOW_COLOR);
        }
        for (long joint : joints)
            joint(graphics, screenX((int) (joint >> 32)), screenY((int) joint), GLOW_HALF_WIDTH, LINE_GLOW_COLOR);
        for (var line : map.lines())
            fadingLine(graphics, screenX(line.fromX()), screenY(line.fromZ()), screenX(line.toX()), screenY(line.toZ()), CORE_HALF_WIDTH, LINE_CORE_COLOR);
        for (long joint : joints)
            joint(graphics, screenX((int) (joint >> 32)), screenY((int) joint), CORE_HALF_WIDTH + 1, LINE_CORE_COLOR);

        for (var line : map.lines())
            motes(graphics, screenX(line.fromX()), screenY(line.fromZ()), screenX(line.toX()), screenY(line.toZ()), drift);
    }

    /**
     * Opacity along a line: full at its nodes, fading to {@link #LINE_MIN_FADE} once {@link #LINE_FADE_BLOCKS} away from both.
     */
    private float lineFade(float along, float length)
    {
        float fromNode = Math.min(along, length - along);
        return LINE_MIN_FADE + (1 - LINE_MIN_FADE) * Math.max(0, 1 - fromNode / (float) (LINE_FADE_BLOCKS * scale));
    }

    /**
     * The line drawn in short pieces, each as opaque as {@link #lineFade} at its middle.
     */
    private void fadingLine(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float halfWidth, int color)
    {
        float length = (float) Math.hypot(x2 - x1, y2 - y1);
        int pieces = Math.max(1, (int) Math.ceil(length / LINE_PIECE_LENGTH));
        for (int piece = 0; piece < pieces; piece++)
        {
            float t0 = piece / (float) pieces;
            float t1 = (piece + 1) / (float) pieces;
            int alpha = (int) (ARGB.alpha(color) * lineFade((t0 + t1) / 2 * length, length));
            line(graphics, x1 + (x2 - x1) * t0, y1 + (y2 - y1) * t0, x1 + (x2 - x1) * t1, y1 + (y2 - y1) * t1, halfWidth,
                    ARGB.color(alpha, ARGB.red(color), ARGB.green(color), ARGB.blue(color)));
        }
    }

    private void motes(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float drift)
    {
        float length = (float) Math.hypot(x2 - x1, y2 - y1);
        if (length < MOTE_SPACING)
            return;

        float angle = (float) Math.atan2(y2 - y1, x2 - x1);
        for (float along = drift % MOTE_SPACING; along < length; along += MOTE_SPACING)
        {
            // Fade in and out near the nodes so motes don't pop at segment ends
            float fade = Math.min(1, Math.min(along - MOTE_TAIL, length - along) / (MOTE_SPACING / 2));
            if (fade <= 0)
                continue;
            float t = along / length;
            mote(graphics, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, angle, (int) (fade * lineFade(along, length) * MOTE_ALPHA));
        }
    }

    /**
     * A faint comet: bright head with a tail fading behind it along the line. The gradient hides the
     * pixel to pixel stepping a small solid dot shows when it moves slowly.
     */
    private static void mote(GuiGraphicsExtractor graphics, float x, float y, float angle, int alpha)
    {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        // Local +y now points along the flow, so the vertical gradient runs from tail to head
        pose.rotate(angle - (float) (Math.PI / 2));
        pose.scale(0.5F, 1);
        graphics.fillGradient(-1, -MOTE_TAIL, 1, 0, MOTE_RGB, alpha << 24 | MOTE_RGB);
        pose.popMatrix();
    }

    private static void joint(GuiGraphicsExtractor graphics, float x, float y, float radius, int color)
    {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.rotate((float) (Math.PI / 4));
        pose.scale(radius);
        graphics.fill(-1, -1, 1, 1, color);
        pose.popMatrix();
    }

    /**
     * Old Anchors are diamonds, wrought ones squares.
     */
    private void marker(GuiGraphicsExtractor graphics, AnchorView anchor, int size, int color, boolean hollow)
    {
        float x = screenX(anchor.x());
        float y = screenY(anchor.z());

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        if (anchor.wrought())
            size -= 1;
        else
            pose.rotate((float) (Math.PI / 4));
        graphics.fill(-size, -size, size, size, color);
        if (hollow)
            graphics.fill(-size + 2, -size + 2, size - 2, size - 2, PANEL_COLOR | 0xFF000000);
        pose.popMatrix();

        // The source follows the name being typed above the map
        var name = anchor == map.source() && nameBox != null ? nameBox.getValue() : anchor.name();
        graphics.centeredText(font, name, (int) x, (int) y + size + 5, color);
    }

    /**
     * A band centered on the segment: drawn as a unit square stretched along and across it, so its width is symmetric.
     */
    static void line(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float halfWidth, int color)
    {
        float length = (float) Math.hypot(x2 - x1, y2 - y1);
        if (length <= 0)
            return;

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x1, y1);
        pose.rotate((float) Math.atan2(y2 - y1, x2 - x1));
        pose.scale(length, halfWidth);
        graphics.fill(0, -1, 1, 1, color);
        pose.popMatrix();
    }

    private List<Component> tooltip(AnchorView anchor)
    {
        var lines = new ArrayList<Component>();
        lines.add(Component.literal(anchor.name()).withStyle(anchor.travelable() ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));

        lines.add(Component.translatable("voidheart.travel_map.distance", Component.literal(Integer.toString(distanceTo(anchor))).withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.GRAY));
        if (anchor.wrought())
            lines.add(Component.translatable("voidheart.travel_map.wrought_tag").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        if (map.source().wrought())
            lines.add(Component.translatable("voidheart.travel_map.cost", Component.literal(Long.toString(cost(anchor))).withStyle(ChatFormatting.WHITE))
                    .withStyle(ChatFormatting.GRAY));

        if (anchor.travelable())
            lines.add(Component.translatable("voidheart.travel_map.travel").withStyle(ChatFormatting.GREEN));
        else if (!anchor.active())
            lines.add(Component.translatable("voidheart.travel_map.dormant").withStyle(ChatFormatting.GOLD));
        if (!anchor.reached())
            lines.add(Component.translatable("voidheart.travel_map.unreached").withStyle(ChatFormatting.GOLD));
        return lines;
    }

    private AnchorView hovered(double mouseX, double mouseY)
    {
        AnchorView closest = null;
        double closestDistance = HOVER_RADIUS;
        if (mouseX < left || mouseX > right || mouseY < top || mouseY > bottom)
            return null;
        for (var anchor : onMap().toList())
        {
            double distance = Math.hypot(mouseX - screenX(anchor.x()), mouseY - screenY(anchor.z()));
            if (distance <= closestDistance)
            {
                closest = anchor;
                closestDistance = distance;
            }
        }
        return closest;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        var target = hovered(event.x(), event.y());
        if (target == null)
            target = hoveredRow(event.x(), event.y());
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && target != null && target.travelable())
        {
            ClientPlayNetworking.send(new AnchorPayloads.TravelRequest(map.source().id(), target.id()));
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (!map.far().isEmpty() && mouseX >= listLeft)
        {
            listScroll = Math.clamp(listScroll - (int) Math.signum(scrollY), 0, Math.max(0, map.far().size() - visibleRows()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (nameBox != null && nameBox.isFocused())
        {
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)
            {
                sendName();
                nameBox.setFocused(false);
                setFocused(null);
                return true;
            }
            // Typing a name never closes the screen through the inventory key
            if (event.key() != InputConstants.KEY_ESCAPE)
                return nameBox.keyPressed(event) || true;
        }
        return super.keyPressed(event);
    }

    /**
     * Sends the edited name once it differs from the last one sent. The server cleans and checks it.
     */
    private void sendName()
    {
        if (nameBox == null)
            return;
        var name = WroughtAnchorBalance.cleanName(nameBox.getValue());
        if (name.isEmpty() || name.equals(sentName))
            return;
        sentName = name;
        ClientPlayNetworking.send(new AnchorPayloads.RenameRequest(map.source().id(), name));
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
