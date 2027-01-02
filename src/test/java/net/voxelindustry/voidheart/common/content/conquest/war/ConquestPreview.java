package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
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
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

/**
 * Draws a world of every land and people at each size, and wars as they go, with their chronicles beside them. Run with {@code DUNGEON_PREVIEW=true},
 * images go to build/conquest-preview.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class ConquestPreview
{
    private static final File  FOLDER  = new File("build/conquest-preview");
    private static final int   MARGIN  = 10;
    private static final int   CAPTION = 16;
    private static final int   MOMENTS = 8;
    private static final Color BEHIND  = new Color(0x0B0910);
    private static final Color WRITING = new Color(0xCFC6DD);

    @Test
    void drawWorlds() throws IOException
    {
        FOLDER.mkdirs();
        for (var size : WorldSize.values())
        {
            var plans = new WorldPlan[People.values().length][Land.values().length];
            int widest = 0;
            for (var people : People.values())
                for (var land : Land.values())
                {
                    var plan = WorldPlan.of(WorldSpec.of(people.ordinal() * 31L + land.ordinal(), size, land, people));
                    plans[people.ordinal()][land.ordinal()] = plan;
                    widest = Math.max(widest, plan.span());
                }
            int scale = Math.max(2, 260 / widest);
            int cell = widest * scale + MARGIN;
            var image = sheet(cell * plans[0].length, (cell + CAPTION) * plans.length);
            var graphics = pen(image);
            for (int row = 0; row < plans.length; row++)
                for (int column = 0; column < plans[row].length; column++)
                {
                    var plan = plans[row][column];
                    int x = column * cell + MARGIN / 2;
                    int y = row * (cell + CAPTION) + CAPTION;
                    drawLand(image, graphics, plan, null, x, y, scale);
                    write(graphics, plan.spec().land() + " " + plan.spec().people() + " " + plan.spec().strengths(), x, y - 4);
                }
            save(image, "worlds_" + size);
        }
    }

    @Test
    void drawWars() throws IOException
    {
        FOLDER.mkdirs();
        war("combined", WorldSpec.of(3, WorldSize.SMALL, Land.ARID, People.WILDS));
        war("combined", WorldSpec.of(8, WorldSize.MIDDLING, Land.HIGHLAND, People.FEUDAL));
        war("raiders", WorldSpec.of(5, WorldSize.MIDDLING, Land.DROWNED, People.GIANTS));
        war("oxen", WorldSpec.of(6, WorldSize.MIDDLING, Land.VERDANT, People.HOLY));
    }

    private static void war(String name, WorldSpec spec) throws IOException
    {
        var army = Army.made().stream().filter(made -> made.name().equals(name)).findFirst().orElseThrow();
        var plan = WorldPlan.of(spec);
        var whole = army.wage(plan, spec.seed(), 6 * 3600);
        int scale = Math.max(2, 420 / plan.span());
        int cell = plan.span() * scale + MARGIN;
        var image = sheet(cell * MOMENTS / 2, (cell + CAPTION) * 2);
        var graphics = pen(image);
        for (int moment = 0; moment < MOMENTS; moment++)
        {
            var war = army.wage(plan, spec.seed(), whole.second() * (moment + 1) / MOMENTS);
            int x = moment % (MOMENTS / 2) * cell + MARGIN / 2;
            int y = moment / (MOMENTS / 2) * (cell + CAPTION) + CAPTION;
            drawLand(image, graphics, plan, war, x, y, scale);
            drawSquads(graphics, war, x, y, scale);
            write(graphics, String.format("%s  %s  %s  held %.0f%%", clock(war.second()), war.outcome(), war.alarm(), 100 * war.heldShare()), x, y - 4);
        }
        var file = ("war_" + name + "_" + spec.size() + "_" + spec.people()).toLowerCase(Locale.ROOT);
        save(image, file);

        var told = new StringBuilder();
        for (var line : whole.chronicle())
            told.append(String.format("%s %-14s %3d %s%s%s%n", clock(line.second()), line.kind(), line.territory(), line.score() < 0 ? "" : "score " + line.score(),
                    line.undoing() == null ? "" : " by " + line.undoing(), line.lesson() == null ? "" : line.lesson()));
        Files.writeString(new File(FOLDER, file + ".txt").toPath(), told);
    }

    private static String clock(int second)
    {
        return String.format("%d:%02d:%02d", second / 3600, second / 60 % 60, second % 60);
    }

    private static void drawLand(BufferedImage image, Graphics2D graphics, WorldPlan plan, War war, int left, int top, int scale)
    {
        for (int x = 0; x < plan.span(); x++)
            for (int z = 0; z < plan.span(); z++)
            {
                int owner = plan.owner(x, z);
                if (owner < 0)
                    continue;
                int colour = shaded(ground(plan.territory(owner).ground(), plan.spec().land()), relief(plan, x, z));
                if (war != null)
                    colour = held(colour, war.front(owner));
                for (int px = 0; px < scale; px++)
                    for (int pz = 0; pz < scale; pz++)
                    {
                        boolean border = px == 0 && x > 0 && plan.owner(x - 1, z) != owner || pz == 0 && z > 0 && plan.owner(x, z - 1) != owner;
                        image.setRGB(left + x * scale + px, top + z * scale + pz, border ? 0x15101C : colour);
                    }
            }
        for (var territory : plan.territories())
        {
            int x = left + territory.x() * scale;
            int y = top + territory.z() * scale;
            int half = 2 + 2 * territory.site().ordinal();
            if (territory.site() != Site.NONE)
            {
                graphics.setColor(war != null && war.front(territory.index()).razedFor > 0 ? new Color(0x3A2A22) : new Color(0xE8DFC8));
                graphics.fillRect(x - half, y - half, 2 * half, 2 * half);
                graphics.setColor(Color.BLACK);
                graphics.drawRect(x - half, y - half, 2 * half, 2 * half);
            }
            if (territory.index() == plan.landing())
            {
                graphics.setColor(new Color(0x59F0C8));
                graphics.drawOval(x - 9, y - 9, 18, 18);
                graphics.drawOval(x - 8, y - 8, 16, 16);
            }
        }
    }

    private static void drawSquads(Graphics2D graphics, War war, int left, int top, int scale)
    {
        var standing = new int[war.plan.size()];
        for (var side : List.of(war.army, war.world))
            for (var squad : side)
            {
                if (squad.posted)
                    continue;
                var at = war.plan.territory(squad.at);
                int place = standing[squad.at]++;
                int x = left + at.x() * scale + 8 * (place % 4) - 12;
                int y = top + at.z() * scale + 8 + 8 * (place / 4);
                int across = squad.champion ? 10 : 7;
                graphics.setColor(squad.army() ? role(squad.doctrine.role()) : squad.champion ? new Color(0xFFC23A) : new Color(0xE0342B));
                graphics.fillOval(x, y, across, across);
                graphics.setColor(Color.BLACK);
                graphics.drawOval(x, y, across, across);
            }
    }

    private static Color role(Role role)
    {
        return switch (role)
        {
            case VANGUARD -> Color.WHITE;
            case GARRISON -> new Color(0x6FA8FF);
            case RAIDER -> new Color(0xFF9CF0);
            case SIEGE -> new Color(0xC9B28A);
            case ESCORT -> new Color(0x8CFF9A);
            case SCOUT -> new Color(0xFFF27A);
        };
    }

    private static int ground(Ground ground, Land land)
    {
        int plain = switch (land)
        {
            case FROZEN -> 0xC9D6DE;
            case VOLCANIC -> 0x5A4B48;
            case DROWNED -> 0x7C9A78;
            case VERDANT -> 0x6FA04E;
            case HIGHLAND -> 0x9AA06C;
            case ARID -> 0xD3B677;
        };
        return switch (ground)
        {
            case PLAIN -> plain;
            case COAST -> mixed(plain, 0xE3D6A5, 0.5);
            case FOREST -> mixed(plain, 0x1F4A2A, 0.6);
            case HILLS -> mixed(plain, 0x7A6B5C, 0.55);
            case PASS -> mixed(plain, 0x4A4048, 0.75);
            case MARSH -> mixed(plain, 0x3E5B4C, 0.65);
            case WATER -> land == Land.VOLCANIC ? 0xB0481C : 0x3B6C9C;
        };
    }

    private static int held(int colour, Front front)
    {
        if (!front.held)
            return mixed(colour, 0x15101C, front.seen ? 0 : 0.3 + 0.4 * front.steeped / front.thirst);
        return mixed(mixed(colour, front.joined ? 0x7A3FD0 : 0xC03A7A, 0.35), 0x0A0416, 0.75 * front.steeped / front.thirst);
    }

    private static double relief(WorldPlan plan, int x, int z)
    {
        int west = Math.max(0, x - 1);
        int north = Math.max(0, z - 1);
        return Math.clamp(1 + 2.5 * (plan.height(x, z) - plan.height(west, north)), 0.65, 1.3);
    }

    private static int shaded(int colour, double light)
    {
        int shaded = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            shaded |= (int) Math.min(255, (colour >> shift & 255) * light) << shift;
        return shaded;
    }

    private static int mixed(int from, int to, double share)
    {
        int mixed = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            mixed |= (int) ((from >> shift & 255) * (1 - share) + (to >> shift & 255) * share) << shift;
        return mixed;
    }

    private static BufferedImage sheet(int width, int height)
    {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(BEHIND);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        return image;
    }

    private static Graphics2D pen(BufferedImage image)
    {
        var graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        return graphics;
    }

    private static void write(Graphics2D graphics, String text, int x, int y)
    {
        graphics.setColor(WRITING);
        graphics.drawString(text, x, y);
    }

    private static void save(BufferedImage image, String name) throws IOException
    {
        ImageIO.write(image, "png", new File(FOLDER, name.toLowerCase(Locale.ROOT) + ".png"));
    }
}
