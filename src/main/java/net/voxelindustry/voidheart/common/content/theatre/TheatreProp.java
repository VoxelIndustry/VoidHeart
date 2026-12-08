package net.voxelindustry.voidheart.common.content.theatre;

import net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Mount;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Sound;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPropBox;

import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Mount.CEILING;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Mount.FLOOR;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Mount.WALL;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Sound.CLOTH;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Sound.GLASS;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Sound.METAL;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayProp.Sound.WOOD;

/**
 * What the Grand Theatre's company left in the house, written like the Underway's props: boxes in sixteenths of a block seen facing north, each
 * {@code x0 y0 z0 x1 y1 z1 texture}, the texture a file of textures/block/theatre. Floor props face north, wall props hang on the wall to their south, ceiling
 * props hang from the block above.
 */
public enum TheatreProp
{
    // The house
    SEAT(FLOOR, CLOTH, Parts.SEAT_ARMS + "|1 3 2 15 6 12 velvet|1 6 11 15 16 14 velvet|2 1 4 14 3 11 wood_dark"),
    SEAT_TIPPED(FLOOR, CLOTH, Parts.SEAT_ARMS + "|1 4 9 15 14 11 velvet|1 6 11 15 16 14 velvet"),
    SEAT_BROKEN(FLOOR, CLOTH, Parts.SEAT_ARMS + "|1 3 2 15 6 12 velvet|2 0 0 14 3 5 velvet|2 6 11 6 9 14 velvet"),
    CANDELABRA(FLOOR, METAL, 11, "5 0 5 11 1 11 gilt|7 1 7 9 9 9 gilt|3 9 7 13 10 9 gilt|3 10 7 5 14 9 wax|7 10 7 9 15 9 wax|11 10 7 13 13 9 wax"),
    SCONCE(WALL, METAL, 9, "6 4 15 10 10 16 gilt|7 8 12 9 9 15 gilt|6 9 11 10 10 14 gilt|7 10 12 9 14 13 wax"),
    LITTER(FLOOR, CLOTH, "2 0 3 7 1 9 paper|9 0 7 14 1 12 paper|5 0 11 8 1 14 paper"),

    // The pit and the stage
    MUSIC_STAND(FLOOR, METAL, "6 0 6 10 1 10 brass|7 1 7 9 11 9 brass|3 10 7 13 16 8 brass|4 11 6 12 15 7 paper"),
    ORGAN(FLOOR, WOOD, "0 0 5 16 9 16 wood_dark|0 9 2 16 10 10 wood_dark|1 10 3 15 11 9 ivory|0 9 10 16 16 16 wood_dark|1 11 9 15 15 10 brass|2 1 4 14 2 5 wood_dark"),
    ORGAN_PIPES(FLOOR, METAL, "0 0 8 16 3 16 wood_dark|1 3 10 3 16 12 pipe|4 3 10 6 13 12 pipe|7 3 10 9 16 12 pipe|10 3 10 12 14 12 pipe|13 3 10 15 11 12 pipe"
            + "|2 3 13 4 12 15 pipe|6 3 13 8 15 15 pipe|10 3 13 12 10 15 pipe"),
    FOOTLIGHT(FLOOR, METAL, 10, "1 0 9 15 3 15 brass|2 3 10 14 5 14 brass|3 1 8 13 4 9 lamp"),
    SCENERY_FLAT(FLOOR, WOOD, "0 0 9 16 16 10 scenery|1 0 10 2 14 15 wood|14 0 10 15 14 15 wood|0 0 14 16 1 15 wood"),
    TRUNK(FLOOR, WOOD, "1 0 3 15 8 13 leather|1 8 3 15 10 13 leather|0 2 5 1 4 11 brass|15 2 5 16 4 11 brass|7 5 2 9 8 3 brass"),

    // The fly tower and the understage
    ROPES(CEILING, CLOTH, "3 0 6 4 16 7 rope|8 0 3 9 16 4 rope|12 0 10 13 16 11 rope|6 0 12 7 16 13 rope"),
    SANDBAG(CEILING, CLOTH, "7 11 7 9 16 9 rope|4 3 4 12 11 12 sandbag|6 1 6 10 3 10 sandbag"),
    ROPE_CLEAT(WALL, WOOD, "0 4 14 16 7 16 wood|2 7 13 3 16 14 rope|6 7 13 7 16 14 rope|10 7 13 11 16 14 rope|13 7 13 14 16 14 rope|1 5 12 15 6 14 brass"),
    WINCH(FLOOR, WOOD, "1 0 3 3 12 13 wood_dark|13 0 3 15 12 13 wood_dark|3 5 5 13 11 11 rope_drum|0 7 7 1 9 9 brass|15 7 7 16 9 9 brass|15 2 7 16 9 8 brass|0 0 2 16 1 14 wood"),

    // Dressing rooms and wardrobe
    DRESSING_TABLE(FLOOR, WOOD, "0 10 1 16 12 15 wood|1 0 2 3 10 4 wood_dark|13 0 2 15 10 4 wood_dark|1 0 12 3 10 14 wood_dark|13 0 12 15 10 14 wood_dark|3 12 9 5 15 11 bottle"
            + "|8 12 3 12 13 7 cloth|11 12 10 13 16 12 brass"),
    MIRROR(WALL, GLASS, "1 1 15 15 15 16 gilt|2 2 14 14 14 15 mirror|0 0 15 1 16 16 lamp|15 0 15 16 16 16 lamp"),
    COSTUME_RACK(FLOOR, CLOTH, "0 0 7 1 16 9 brass|15 0 7 16 16 9 brass|0 15 7 16 16 9 brass|1 3 6 5 15 10 costume_red|5 5 6 9 15 10 costume_blue|9 2 6 13 15 10 costume_gold"
            + "|13 6 6 15 15 10 costume_red"),
    DRESS_FORM(FLOOR, CLOTH, "5 0 5 11 1 11 wood_dark|7 1 7 9 6 9 wood_dark|5 6 5 11 14 11 costume_red|4 9 4 12 11 12 costume_gold|6 14 6 10 16 10 canvas"),

    // What is left of a chandelier that fell
    CHANDELIER_WRECK(FLOOR, METAL, "0 0 2 16 2 14 gilt|2 0 0 14 2 2 gilt|3 0 4 6 3 7 crystal|9 0 8 13 2 12 crystal|6 2 5 10 5 9 gilt|11 0 1 13 4 3 wax|2 0 11 5 1 15 crystal");

    /** Boxes several props share. */
    private static final class Parts
    {
        static final String SEAT_ARMS = "0 0 3 1 9 14 gilt|15 0 3 16 9 14 gilt|0 9 3 1 10 13 wood_dark|15 9 3 16 10 13 wood_dark";
    }

    private final Mount mount;
    private final Sound sound;
    private final int light;
    private final List<UnderwayPropBox> boxes;

    TheatreProp(Mount mount, Sound sound, String boxes)
    {
        this(mount, sound, 0, boxes);
    }

    TheatreProp(Mount mount, Sound sound, int light, String boxes)
    {
        this.mount = mount;
        this.sound = sound;
        this.light = light;
        this.boxes = UnderwayPropBox.parse(boxes);
    }

    public String id()
    {
        return "theatre_" + name().toLowerCase(Locale.ROOT);
    }

    public Mount mount()
    {
        return mount;
    }

    public Sound sound()
    {
        return sound;
    }

    public int light()
    {
        return light;
    }

    public List<UnderwayPropBox> boxes()
    {
        return boxes;
    }

    /** @return the box around the whole prop, as its lowest then highest corner in sixteenths of a block */
    public int[] bounds()
    {
        int[] bounds = { 16, 16, 16, 0, 0, 0 };
        for (var box : boxes)
        {
            bounds[0] = Math.min(bounds[0], box.x0());
            bounds[1] = Math.min(bounds[1], box.y0());
            bounds[2] = Math.min(bounds[2], box.z0());
            bounds[3] = Math.max(bounds[3], box.x1());
            bounds[4] = Math.max(bounds[4], box.y1());
            bounds[5] = Math.max(bounds[5], box.z1());
        }
        return bounds;
    }
}
