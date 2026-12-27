package net.voxelindustry.voidheart.common.world.atelier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;

/**
 * Draws the atelier to review it without starting a game: each tier from above at head height over its floor, and cuts through the hall. Run
 * with {@code DUNGEON_PREVIEW=true}, images go to build/atelier-preview.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class AtelierPreview
{
    private static final File FOLDER = new File("build/atelier-preview");
    private static final int SCALE = 6;
    private static final Map<AtelierMaterial, Integer> COLORS = new EnumMap<>(AtelierMaterial.class);

    static
    {
        COLORS.put(AtelierMaterial.AIR, 0x0E0C12);
        COLORS.put(AtelierMaterial.SHELL, 0x1C1A20);
        COLORS.put(AtelierMaterial.ASHLAR, 0x34303A);
        COLORS.put(AtelierMaterial.FLAGS, 0x4C4656);
        COLORS.put(AtelierMaterial.PLATE, 0x4A4E52);
        COLORS.put(AtelierMaterial.STAR_FLOOR, 0x2A2C50);
        COLORS.put(AtelierMaterial.STEAM_BED, 0x7A8088);
        COLORS.put(AtelierMaterial.PANEL, 0x6A4A30);
        COLORS.put(AtelierMaterial.PIER, 0x8A8494);
        COLORS.put(AtelierMaterial.RIB, 0xC9A43A);
        COLORS.put(AtelierMaterial.COFFER, 0x3E2E5A);
        COLORS.put(AtelierMaterial.CORNICE, 0x6A6470);
        COLORS.put(AtelierMaterial.RAILING, 0xD8B450);
        COLORS.put(AtelierMaterial.BAND, 0xB08A30);
        COLORS.put(AtelierMaterial.DOOR, 0x9AA0A8);
        COLORS.put(AtelierMaterial.TUBE_GATE, 0xE04040);
        COLORS.put(AtelierMaterial.LOCK, 0xB060F0);
        COLORS.put(AtelierMaterial.PLINTH, 0xA88A50);
        COLORS.put(AtelierMaterial.ORRERY_ANCHOR, 0xF0F0F0);
        COLORS.put(AtelierMaterial.SOIL, 0x4E6A3A);
        COLORS.put(AtelierMaterial.WINDOW, 0x9A5CFF);
        COLORS.put(AtelierMaterial.WINDOW_HOLLOW, 0xE8D8A0);
        for (var material : AtelierMaterial.values())
            if (material.isStairs())
                COLORS.put(material, 0x7C7488);
    }

    @Test
    void draw() throws IOException
    {
        FOLDER.mkdirs();
        var plan = AtelierPlan.get();
        ImageIO.write(tier(plan, FOUNDRY_FLOOR, "Foundry tier"), "png", new File(FOLDER, "tier-1-foundry.png"));
        ImageIO.write(tier(plan, GALLERY_FLOOR, "Gallery tier"), "png", new File(FOLDER, "tier-2-gallery.png"));
        ImageIO.write(tier(plan, OBSERVATORY_FLOOR, "Observatory tier"), "png", new File(FOLDER, "tier-3-observatory.png"));
        ImageIO.write(section(plan, true, CENTRE_X, "North to south through the hall"), "png", new File(FOLDER, "section-north-south.png"));
        ImageIO.write(section(plan, false, CENTRE_Z, "West to east through the hall"), "png", new File(FOLDER, "section-west-east.png"));
        ImageIO.write(section(plan, false, 83, "West to east along the Grand Stair"), "png", new File(FOLDER, "section-grand-stair.png"));
        ImageIO.write(section(plan, true, 31, "North to south through the west stair tower"), "png", new File(FOLDER, "section-tower.png"));
    }

    /** From above, two blocks over a tier's floor: what stands there, or the floor below it darkened where it is open. Rooms are named. */
    private static BufferedImage tier(AtelierPlan plan, int floor, String title)
    {
        int cut = floor + 2;
        var image = new BufferedImage(WIDTH * SCALE, LENGTH * SCALE, BufferedImage.TYPE_INT_RGB);
        var graphics = graphics(image);
        for (int z = 0; z < LENGTH; z++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                var material = plan.material(x, cut, z);
                int color;
                if (material != AtelierMaterial.AIR)
                    color = COLORS.get(material);
                else
                {
                    int depth = 0;
                    var below = AtelierMaterial.AIR;
                    for (int y = cut - 1; y >= 0 && below == AtelierMaterial.AIR; y--, depth++)
                        below = plan.material(x, y, z);
                    color = shade(COLORS.get(below), depth <= 2 ? 1 : depth <= 6 ? 0.6 : 0.3);
                }
                graphics.setColor(new Color(color));
                graphics.fillRect(x * SCALE, z * SCALE, SCALE, SCALE);
            }
        }
        for (int z = 0; z < LENGTH; z++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                for (int y = floor + 1; y <= floor + 4; y++)
                {
                    int placed = plan.prop(x, y, z);
                    if (placed == AtelierPlan.NO_PROP)
                        continue;
                    graphics.setColor(new Color(propColor(placed)));
                    graphics.fillRect(x * SCALE + 1, z * SCALE + 1, SCALE - 2, SCALE - 2);
                    break;
                }
            }
        }
        mark(graphics, MESS_X, MESS_Z, floor == FOUNDRY_FLOOR, Color.RED);
        mark(graphics, ENTRY_X, ENTRY_Z, floor == GALLERY_FLOOR, Color.GREEN);
        mark(graphics, REWARD_X, REWARD_Z, floor == FOUNDRY_FLOOR, Color.YELLOW);
        mark(graphics, DIARY_X, DIARY_Z, floor == OBSERVATORY_FLOOR, Color.YELLOW);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        for (var room : plan.rooms())
        {
            if (room.floorY() != floor || room.kind() == AtelierRoomKind.STAIR_TOWER || room.kind() == AtelierRoomKind.GRAND_STAIR)
                continue;
            label(graphics, name(room.kind()), room.centreX() * SCALE, room.centreZ() * SCALE + (room.kind() == AtelierRoomKind.ORRERY_HALL ? 40 : 0));
        }
        title(graphics, title + " (floor Y " + (floor - 64) + "), north up", image.getWidth());
        graphics.dispose();
        return image;
    }

    /** Lamps yellow, the Underway's props blue, the atelier's own by what they are made of. */
    private static int propColor(int placed)
    {
        if (AtelierPlan.isUnderwayProp(placed))
            return 0x6F9FE8;
        var prop = AtelierProp.of(AtelierPlan.propOrdinal(placed));
        if (prop.light() > 0)
            return 0xFFE36A;
        return switch (prop.sound())
        {
            case WOOD -> 0xB0703A;
            case METAL -> 0xD7A548;
            case CLOTH -> 0xC05070;
            case STONE -> 0x9A9A9A;
            case GLASS -> 0x7FE0D0;
        };
    }

    /** A cut upright through the plan, along z when {@code northSouth}, else along x. */
    private static BufferedImage section(AtelierPlan plan, boolean northSouth, int at, String title)
    {
        int length = northSouth ? LENGTH : WIDTH;
        var image = new BufferedImage(length * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_RGB);
        var graphics = graphics(image);
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int i = 0; i < length; i++)
            {
                var material = northSouth ? plan.material(at, y, i) : plan.material(i, y, at);
                graphics.setColor(new Color(COLORS.get(material)));
                graphics.fillRect(i * SCALE, (HEIGHT - 1 - y) * SCALE, SCALE, SCALE);
            }
        }
        title(graphics, title + (northSouth ? ", north left" : ", west left"), image.getWidth());
        graphics.dispose();
        return image;
    }

    private static Graphics2D graphics(BufferedImage image)
    {
        var graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return graphics;
    }

    private static void mark(Graphics2D graphics, int x, int z, boolean show, Color color)
    {
        if (!show)
            return;
        graphics.setColor(color);
        graphics.fillOval(x * SCALE - 3, z * SCALE - 3, SCALE + 6, SCALE + 6);
    }

    private static void label(Graphics2D graphics, String text, int x, int y)
    {
        var metrics = graphics.getFontMetrics();
        int width = metrics.stringWidth(text);
        graphics.setColor(new Color(0, 0, 0, 170));
        graphics.fillRect(x - width / 2 - 3, y - metrics.getAscent(), width + 6, metrics.getHeight());
        graphics.setColor(Color.WHITE);
        graphics.drawString(text, x - width / 2, y);
    }

    private static void title(Graphics2D graphics, String text, int width)
    {
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        graphics.setColor(new Color(0, 0, 0, 190));
        graphics.fillRect(0, 0, width, 20);
        graphics.setColor(Color.WHITE);
        graphics.drawString(text, 6, 15);
    }

    private static String name(AtelierRoomKind kind)
    {
        var words = kind.name().toLowerCase(Locale.ROOT).split("_");
        var name = new StringBuilder();
        for (var word : words)
        {
            if (!name.isEmpty())
                name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }

    private static int shade(int color, double factor)
    {
        int r = (int) ((color >> 16 & 0xFF) * factor), g = (int) ((color >> 8 & 0xFF) * factor), b = (int) ((color & 0xFF) * factor);
        return r << 16 | g << 8 | b;
    }
}
