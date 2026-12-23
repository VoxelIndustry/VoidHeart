package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.world.underway.UnderwayPropBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Mount.CEILING;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Mount.FLOOR;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Mount.WALL;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Sound.CLOTH;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Sound.GLASS;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Sound.METAL;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Sound.STONE;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.Sound.WOOD;

/**
 * What Kernacien's workshops hold: polished brass and walnut on the astronomer's side, blackened iron, copper and verdigris on the factory's.
 * Each prop is written once as boxes in sixteenths, seen facing north, like {@code UnderwayProp}, but a prop may span several blocks:
 * {@code size} is its width, height and depth in blocks, and its boxes are cut into one piece per block. Wall props hang on the wall to their
 * south and ceiling props from the block over them.
 */
public enum AtelierProp
{
    // Everywhere
    WALL_LAMP(WALL, GLASS, "1x1x1", 13, "6 5 15 10 13 16 brass|7 8 13 9 10 15 brass_dark|5 6 8 11 7 14 brass|6 7 9 10 12 13 lamp_lit|5 12 8 11 13 14 brass|7 13 10 9 14 12 brass"),
    LAMP_STANDARD(FLOOR, METAL, "1x2x1", 14, "4 0 4 12 2 12 iron|5 2 5 11 3 11 brass|7 3 7 9 22 9 iron|6 22 6 10 23 10 brass|4 23 4 12 24 12 brass|5 24 5 11 29 11 lamp_lit"
            + "|4 24 4 5 29 5 brass|11 24 4 12 29 5 brass|4 24 11 5 29 12 brass|11 24 11 12 29 12 brass|4 29 4 12 30 12 brass|6 30 6 10 31 10 brass|7 31 7 9 32 9 brass"),
    HANGING_LAMP(CEILING, GLASS, "1x1x1", 14, "7 12 7 9 16 9 iron|5 11 5 11 12 11 brass|6 5 6 10 11 10 lamp_lit|5 5 5 6 11 6 brass|10 5 5 11 11 6 brass|5 5 10 6 11 11 brass"
            + "|10 5 10 11 11 11 brass|5 4 5 11 5 11 brass|7 3 7 9 4 9 brass"),
    CHANDELIER(CEILING, GLASS, "1x1x1", 15, "7 14 7 9 16 9 brass|6 11 6 10 14 10 brass_dark|2 11 7 6 12 9 brass|10 11 7 14 12 9 brass|7 11 2 9 12 6 brass|7 11 10 9 12 14 brass"
            + "|1 12 7 3 15 9 lamp_lit|13 12 7 15 15 9 lamp_lit|7 12 1 9 15 3 lamp_lit|7 12 13 9 15 15 lamp_lit|7 9 7 9 11 9 brass"),
    /** A length of chain a lamp hangs lower by. */
    LAMP_CHAIN(CEILING, METAL, "7 0 7 9 16 9 iron"),
    STOOL(FLOOR, WOOD, "4 9 4 12 10 12 walnut|5 0 5 6 9 6 walnut_dark|10 0 5 11 9 6 walnut_dark|5 0 10 6 9 11 walnut_dark|10 0 10 11 9 11 walnut_dark|6 4 6 10 5 10 brass"),
    WORK_TABLE(FLOOR, WOOD, "0 14 1 16 16 15 walnut|1 0 2 3 14 4 walnut_dark|13 0 2 15 14 4 walnut_dark|1 0 12 3 14 14 walnut_dark|13 0 12 15 14 14 walnut_dark|3 3 3 13 4 13 walnut_dark"),

    // Hall of Instruments
    CELESTIAL_GLOBE(FLOOR, METAL, "1x2x1", 0, "1 0 1 2 17 2 walnut_dark|14 0 1 15 17 2 walnut_dark|1 0 14 2 17 15 walnut_dark|14 0 14 15 17 15 walnut_dark|2 4 7 14 5 9 walnut_dark"
            + "|7 4 2 9 5 7 walnut_dark|7 4 9 9 5 14 walnut_dark|7 5 7 9 11 9 walnut|3 11 7 13 12 9 brass|5 12 5 11 13 11 star_chart|4 13 4 12 23 12 star_chart|3 15 5 4 21 11 star_chart"
            + "|12 15 5 13 21 11 star_chart|5 15 3 11 21 4 star_chart|5 15 12 11 21 13 star_chart|5 23 5 11 24 11 star_chart|2 11 7 3 25 9 brass|13 11 7 14 25 9 brass|3 24 7 13 25 9 brass"
            + "|1 17 2 2 18 14 brass|14 17 2 15 18 14 brass|2 17 1 14 18 2 brass|2 17 14 14 18 15 brass"),
    ARMILLARY_SPHERE(FLOOR, METAL, "2x2x2", 0, "10 0 10 22 2 22 walnut_dark|12 2 12 20 3 20 brass|15 3 15 17 6 17 brass"
            + "|12 6 15 20 7 17 brass|8 7 15 12 9 17 brass|20 7 15 24 9 17 brass|6 9 15 8 12 17 brass|24 9 15 26 12 17 brass|5 12 15 6 24 17 brass|26 12 15 27 24 17 brass"
            + "|6 24 15 8 27 17 brass|24 24 15 26 27 17 brass|8 27 15 12 29 17 brass|20 27 15 24 29 17 brass|12 29 15 20 30 17 brass"
            + "|15 6 12 17 7 15 brass_dark|15 6 17 17 7 20 brass_dark|15 7 8 17 9 12 brass_dark|15 7 20 17 9 24 brass_dark|15 9 6 17 12 8 brass_dark|15 9 24 17 12 26 brass_dark"
            + "|15 12 5 17 24 6 brass_dark|15 12 26 17 24 27 brass_dark|15 24 6 17 27 8 brass_dark|15 24 24 17 27 26 brass_dark|15 27 8 17 29 12 brass_dark|15 27 20 17 29 24 brass_dark"
            + "|15 29 12 17 30 15 brass_dark|15 29 17 17 30 20 brass_dark"
            + "|12 17 5 15 19 6 brass|17 17 5 20 19 6 brass|8 17 6 12 19 8 brass|20 17 6 24 19 8 brass|6 17 8 8 19 12 brass|24 17 8 26 19 12 brass|5 17 12 6 19 15 brass|5 17 17 6 19 20 brass"
            + "|26 17 12 27 19 15 brass|26 17 17 27 19 20 brass|6 17 20 8 19 24 brass|24 17 20 26 19 24 brass|8 17 24 12 19 26 brass|20 17 24 24 19 26 brass|12 17 26 15 19 27 brass|17 17 26 20 19 27 brass"
            + "|15 7 15 17 16 17 iron|14 16 14 18 20 18 star_chart|15 20 15 17 29 17 iron"),
    MURAL_QUADRANT(WALL, METAL, "3x3x1", 0, "2 2 15 46 46 16 walnut|2 34 13 6 46 15 scale|4 26 13 9 34 15 scale|8 19 13 14 26 15 scale|13 13 13 20 19 15 scale|19 8 13 26 13 15 scale"
            + "|26 4 13 34 8 15 scale|34 2 13 46 6 15 scale|6 44 13 44 46 15 brass|44 6 13 46 44 15 brass|42 42 12 46 46 13 brass_dark"
            + "|36 40 11 44 42 12 iron|28 36 11 36 38 12 iron|20 32 11 28 34 12 iron|12 28 11 20 30 12 iron|10 27 10 13 31 11 brass"),
    ASTRONOMICAL_CLOCK(FLOOR, WOOD, "1x4x1", 0, "1 0 2 15 6 15 walnut_dark|2 6 4 14 52 14 walnut|2 6 3 14 14 4 walnut_dark|2 34 3 14 52 4 walnut_dark|2 14 3 4 34 4 walnut_dark"
            + "|12 14 3 14 34 4 walnut_dark|4 14 2 12 34 3 glass|7 18 3 9 33 4 brass|6 16 3 10 18 4 brass|4 38 2 12 48 3 clock_face|1 52 2 15 54 15 brass_dark|2 54 3 14 58 14 walnut_dark"
            + "|3 58 3 13 62 14 walnut_dark|4 54 2 12 62 3 star_chart|6 62 7 10 64 11 brass"),
    STANDING_ASTROLABE(FLOOR, METAL, "1x2x1", 0, "3 0 4 13 2 12 walnut_dark|7 2 7 9 17 9 brass_dark|2 17 7 14 31 9 brass n=astrolabe@2,1|1 19 7 2 29 9 brass|14 19 7 15 29 9 brass"
            + "|5 20 6 11 28 7 brass_dark|3 23 5 13 25 6 iron|7 31 7 9 32 9 brass"),
    INSTRUMENT_CASE(FLOOR, WOOD, "1x2x1", 0, "1 0 3 15 12 15 walnut_dark|2 1 2 14 11 3 walnut|5 6 1 6 7 2 brass|10 6 1 11 7 2 brass|0 12 2 16 13 16 walnut"
            + "|1 13 3 2 29 4 walnut|14 13 3 15 29 4 walnut|1 13 14 2 29 15 walnut|14 13 14 15 29 15 walnut|1 29 3 15 31 15 walnut_dark|2 13 3 14 29 4 glass"
            + "|1 13 4 2 29 14 glass|14 13 4 15 29 14 glass|2 13 14 14 29 15 walnut|2 20 4 14 21 14 walnut|4 13 7 7 16 10 brass|9 13 6 12 18 7 brass_dark"
            + "|4 21 8 8 25 12 star_chart|10 21 7 12 27 9 brass"),
    VITRINE(FLOOR, WOOD, "1 0 1 2 10 2 walnut_dark|14 0 1 15 10 2 walnut_dark|1 0 14 2 10 15 walnut_dark|14 0 14 15 10 15 walnut_dark|1 10 1 15 11 15 walnut"
            + "|1 11 1 15 15 2 walnut|1 11 14 15 15 15 walnut|1 11 2 2 15 14 walnut|14 11 2 15 15 14 walnut|2 15 2 14 16 14 glass|3 11 4 7 12 9 vellum|8 11 5 12 13 7 brass"
            + "|9 11 9 13 12 12 brass_dark"),

    // Drafting Hall
    DRAFTING_TABLE(FLOOR, WOOD, "2x1x1", 0, Parts.DRAFTING_FRAME + "|2 13 3 16 14 6 plans|16 13 3 30 14 6 plans|2 14 6 16 15 10 plans|16 14 6 30 15 10 plans|2 15 10 16 16 14 plans"
            + "|16 15 10 30 16 14 plans"),
    DRAFTING_TABLE_AUTOMATON(FLOOR, WOOD, "2x1x1", 0, Parts.DRAFTING_FRAME + "|2 13 3 16 14 6 automaton_plan|16 13 3 30 14 6 automaton_plan|2 14 6 16 15 10 automaton_plan"
            + "|16 14 6 30 15 10 automaton_plan|2 15 10 16 16 14 automaton_plan|16 15 10 30 16 14 automaton_plan"),
    PLAN_RACK(FLOOR, WOOD, "0 0 4 3 1 12 walnut_dark|13 0 4 16 1 12 walnut_dark|1 1 6 2 16 10 walnut_dark|14 1 6 15 16 10 walnut_dark|2 14 7 14 15 9 brass|3 3 7 13 14 8 plans"
            + "|4 5 8 12 14 9 automaton_plan"),
    PLAN_BIN(FLOOR, WOOD, "3 0 3 13 1 13 walnut_dark|3 1 3 13 8 4 walnut_dark|3 1 12 13 8 13 walnut_dark|3 1 4 4 8 12 walnut_dark|12 1 4 13 8 12 walnut_dark"
            + "|5 1 5 7 15 7 vellum|8 1 5 10 13 7 plans|5 1 9 7 12 11 plans|8 1 8 10 16 10 vellum|10 1 10 12 11 12 vellum"),
    COMPASSES(FLOOR, METAL, "3 0 4 11 1 5 brass|3 0 6 11 1 7 brass|11 0 4 13 1 7 brass_dark|5 0 10 14 1 11 iron|5 0 12 14 1 13 iron|4 0 10 5 2 13 brass|2 0 14 15 1 16 walnut"),
    T_SQUARE(WALL, WOOD, "2 13 15 14 15 16 walnut|7 2 15 9 13 16 walnut|7 15 14 9 16 15 brass|10 3 15 13 8 16 brass"),
    MODEL_ARMATURE(FLOOR, METAL, "1x2x1", 0, "3 0 3 13 2 13 walnut_dark|7 2 7 9 10 9 brass|5 10 6 11 12 10 iron|4 12 5 12 20 11 void_metal|2 18 6 4 20 10 brass|12 18 6 14 20 10 brass"
            + "|2 11 7 4 18 9 iron|12 11 7 14 18 9 iron|7 20 7 9 21 9 brass|6 21 6 10 26 10 void_metal|7 23 5 9 24 6 core|7 12 11 9 20 12 brass"),
    INK_AND_QUILLS(FLOOR, METAL, "3 0 4 7 3 8 glass_dark|4 3 5 6 4 7 iron|5 4 6 6 11 7 vellum|9 0 3 15 1 11 vellum|10 1 4 14 2 6 plans|11 0 12 14 2 14 brass_dark"),
    PINNED_SKETCHES(WALL, CLOTH, "1 7 15 7 14 16 plans|8 5 15 14 12 16 automaton_plan|2 1 15 7 5 16 vellum|10 13 15 13 15 16 vellum|3 13 14 4 14 15 brass|10 11 14 11 12 15 brass"),
    ARM_MODELS(FLOOR, METAL, "2 0 4 9 2 6 iron|9 0 4 12 2 6 brass|12 0 3 14 3 7 brass_dark|3 0 9 6 2 11 void_metal|6 0 9 13 2 11 void_metal|13 0 8 15 1 12 iron"),
    PLAN_PRESS(FLOOR, WOOD, "1 0 2 15 14 15 walnut_dark|2 1 1 14 4 2 walnut|2 5 1 14 8 2 walnut|2 9 1 14 12 2 walnut|6 2 0 10 3 1 brass|6 6 0 10 7 1 brass|6 10 0 10 11 1 brass"
            + "|0 14 1 16 16 16 walnut"),

    // Optics Grindery
    LENS_LATHE(FLOOR, WOOD, "2x1x1", 0, "1 0 4 3 11 12 iron|29 0 4 31 11 12 iron|0 11 5 32 13 11 walnut|3 13 5 9 16 11 brass_dark|24 13 6 28 16 10 brass_dark|9 14 7 13 15 9 iron"
            + "|14 14 7 24 15 9 iron|13 13 6 14 16 10 lens|4 1 2 28 2 4 walnut_dark|15 2 5 17 10 11 iron"),
    GRINDING_WHEEL(FLOOR, STONE, "2 0 3 14 5 13 walnut_dark|6 6 5 10 14 11 grindstone|6 5 6 10 6 10 grindstone|6 14 6 10 15 10 grindstone|6 7 4 10 13 5 grindstone"
            + "|6 7 11 10 13 12 grindstone|2 9 7 6 11 9 iron|10 9 7 14 11 9 iron|2 5 7 3 9 9 walnut|13 5 7 14 9 9 walnut|14 11 7 15 13 9 iron|14 13 7 16 14 9 iron"),
    LENS_TRAY(FLOOR, GLASS, "1 0 2 15 1 14 walnut|1 1 2 15 2 3 walnut|1 1 13 15 2 14 walnut|1 1 3 2 2 13 walnut|14 1 3 15 2 13 walnut|3 1 4 6 2 7 lens|7 1 4 10 2 7 lens"
            + "|11 1 5 13 2 7 glass_dark|3 1 9 5 2 11 lens|7 1 8 11 2 12 lens"),
    TELESCOPE_TRIPOD(FLOOR, METAL, "1x2x1", 0, "2 0 13 3 6 14 walnut_dark|3 6 12 4 11 13 walnut_dark|4 11 11 5 14 12 walnut_dark|13 0 13 14 6 14 walnut_dark|12 6 12 13 11 13 walnut_dark"
            + "|11 11 11 12 14 12 walnut_dark|7 0 1 9 6 2 walnut_dark|7 6 2 9 11 3 walnut_dark|7 11 3 9 14 5 walnut_dark|5 14 5 11 16 11 brass_dark|7 16 9 9 17 11 iron"
            + "|6 17 9 10 21 15 brass|6 19 5 10 23 9 brass|6 21 1 10 25 5 brass_dark|5 22 0 11 26 1 brass|7 16 15 9 18 16 iron"),
    PRISM_STAND(FLOOR, GLASS, "5 0 5 11 1 11 brass_dark|7 1 7 9 5 9 brass|5 5 6 11 6 10 brass|5 6 6 11 7 10 lens|6 7 6 10 8 10 lens|7 8 6 9 9 10 lens"),
    LEY_LENS(FLOOR, GLASS, "1x1x1", 6, "4 0 4 12 2 12 brass_dark|7 2 7 9 6 9 brass|4 6 7 12 7 9 brass|3 7 7 4 14 9 brass|12 7 7 13 14 9 brass|4 14 7 12 15 9 brass"
            + "|6 7 6 10 14 7 ley|6 7 9 10 14 10 ley|6 7 7 10 14 9 lens"),
    POLISHING_BENCH(FLOOR, WOOD, "2x1x1", 0, "0 12 2 32 14 14 walnut|1 0 3 3 12 5 walnut_dark|29 0 3 31 12 5 walnut_dark|1 0 11 3 12 13 walnut_dark|29 0 11 31 12 13 walnut_dark"
            + "|4 14 4 12 15 12 iron|5 15 5 11 16 11 velvet|18 14 5 24 15 11 iron|19 15 6 23 16 10 velvet|26 14 4 30 15 8 lens|26 14 9 29 15 12 glass_dark"),
    /** What the grindery's telescopes were trained on to test their lenses: rings painted on a board. */
    TARGET_BOARD(WALL, WOOD, "1 1 15 15 15 16 walnut|2 2 14 14 14 15 target|0 0 15 16 1 16 walnut_dark"),
    LENS_RACK(WALL, GLASS, "1 3 13 15 4 16 walnut|1 9 13 15 10 16 walnut|2 4 14 5 8 15 lens|6 4 14 9 7 15 lens|10 4 14 14 8 15 glass_dark|2 10 14 6 14 15 lens"
            + "|7 10 14 10 13 15 glass_dark|11 10 14 14 14 15 lens|0 2 15 1 12 16 walnut_dark|15 2 15 16 12 16 walnut_dark"),

    // Archive
    FOLIO_SHELF(FLOOR, WOOD, "1x3x1", 0, "0 0 1 1 48 16 walnut_dark|15 0 1 16 48 16 walnut_dark|1 0 15 15 48 16 walnut_dark|1 0 1 15 1 15 walnut|1 12 1 15 13 15 walnut"
            + "|1 24 1 15 25 15 walnut|1 36 1 15 37 15 walnut|1 47 1 15 48 15 walnut|1 1 3 15 12 15 folios|1 13 3 15 24 15 folios|1 25 4 15 36 15 folios|1 37 3 15 47 15 folios"),
    LIBRARY_LADDER(FLOOR, WOOD, "1x3x1", 0, "3 0 12 5 46 14 walnut|11 0 12 13 46 14 walnut|5 5 12 11 6 14 walnut_dark|5 13 12 11 14 14 walnut_dark|5 21 12 11 22 14 walnut_dark"
            + "|5 29 12 11 30 14 walnut_dark|5 37 12 11 38 14 walnut_dark|5 44 12 11 45 14 walnut_dark|3 46 14 5 48 16 brass|11 46 14 13 48 16 brass"),
    CHAINED_LECTERN(FLOOR, WOOD, "4 0 4 12 1 12 walnut_dark|7 1 7 9 11 9 walnut_dark|3 11 4 13 12 12 walnut|3 12 7 13 13 12 walnut|3 13 10 13 14 12 walnut|4 12 4 12 13 7 folio_open"
            + "|12 6 8 13 11 9 iron|11 5 8 12 6 9 iron"),
    CHART_CABINET(FLOOR, WOOD, "2x1x1", 0, "0 0 2 32 15 16 walnut_dark|1 1 1 15 4 2 walnut|17 1 1 31 4 2 walnut|1 5 1 15 8 2 walnut|17 5 1 31 8 2 walnut|1 9 1 15 12 2 walnut"
            + "|17 9 1 31 12 2 walnut|6 2 0 10 3 1 brass|22 2 0 26 3 1 brass|6 6 0 10 7 1 brass|22 6 0 26 7 1 brass|6 10 0 10 11 1 brass|22 10 0 26 11 1 brass|0 15 1 32 16 16 walnut"),
    MAP_TUBE_RACK(FLOOR, WOOD, "1 0 3 15 1 15 walnut_dark|1 1 14 15 14 15 walnut_dark|0 0 3 1 14 15 walnut_dark|15 0 3 16 14 15 walnut_dark|1 13 3 15 14 14 walnut"
            + "|1 6 3 15 7 14 walnut|2 1 4 5 4 14 leather|6 1 4 9 4 14 vellum|10 1 4 13 4 14 leather|2 7 4 5 10 14 vellum|6 7 4 9 10 14 leather|10 7 4 14 10 14 vellum"),
    READING_DESK(FLOOR, WOOD, "2x1x1", 0, "0 13 1 32 15 15 walnut|1 0 2 3 13 4 walnut_dark|29 0 2 31 13 4 walnut_dark|1 0 12 3 13 14 walnut_dark|29 0 12 31 13 14 walnut_dark"
            + "|3 15 3 12 16 9 folio_open|20 15 4 26 16 12 vellum|27 15 9 30 16 13 glass_dark"),

    // Foundry
    CRUCIBLE_GANTRY(FLOOR, METAL, "2x3x2", 0, "0 0 0 2 46 2 iron|30 0 0 32 46 2 iron|0 0 30 2 46 32 iron|30 0 30 32 46 32 iron|0 46 0 32 48 2 iron|0 46 30 32 48 32 iron"
            + "|0 46 2 2 48 30 iron|30 46 2 32 48 30 iron|2 44 15 30 46 17 iron|13 41 13 19 44 19 brass_dark|13 28 15 14 41 17 iron|18 28 15 19 41 17 iron"
            + "|10 14 10 22 26 22 iron|9 26 9 23 28 23 brass_dark|15 24 8 17 27 9 brass_dark"),
    CASTING_MOULD_BLADE(FLOOR, STONE, Parts.MOULD + "|1 0 1 15 4 15 sand u=mould_blade@1,1"),
    CASTING_MOULD_HAMMER(FLOOR, STONE, Parts.MOULD + "|1 0 1 15 4 15 sand u=mould_hammer@1,1"),
    CASTING_MOULD_PLATE(FLOOR, STONE, Parts.MOULD + "|1 0 1 15 4 15 sand u=mould_plate@1,1"),
    DROP_HAMMER(FLOOR, METAL, "1x2x1", 0, "0 0 2 16 3 14 iron|4 3 4 12 5 12 steel_dark|0 3 6 2 30 10 iron|14 3 6 16 30 10 iron|0 30 4 16 32 12 brass_dark|4 16 5 12 24 11 iron"
            + "|7 24 7 9 30 9 iron|5 26 5 11 29 6 copper"),
    QUENCH_TROUGH(FLOOR, METAL, "2x1x1", 0, "0 0 2 32 8 3 iron|0 0 13 32 8 14 iron|0 0 3 1 8 13 iron|31 0 3 32 8 13 iron|1 0 3 31 1 13 iron|1 1 3 31 6 13 water_dark"),
    INGOT_STACK(FLOOR, METAL, "2 0 2 7 2 14 void_metal|9 0 2 14 2 14 void_metal|2 2 2 14 4 7 void_metal|2 2 9 14 4 14 void_metal|2 4 2 7 6 14 void_metal|9 4 2 14 6 14 void_metal"),
    ANVIL(FLOOR, METAL, "3 0 3 13 3 13 iron|5 3 5 11 7 11 iron|2 7 4 14 11 12 iron|14 8 6 16 10 10 iron"),
    RIVET_FORGE(FLOOR, METAL, "2x1x1", 0, "1 0 3 3 9 5 iron|13 0 3 15 9 5 iron|1 0 11 3 9 13 iron|13 0 11 15 9 13 iron|0 9 2 16 11 14 iron|1 11 3 15 12 13 ash"
            + "|18 2 4 30 6 12 leather|18 6 3 30 7 13 walnut|18 1 3 30 2 13 walnut|20 0 5 28 1 11 walnut_dark|17 3 6 18 5 10 brass_dark|17 5 7 18 9 9 brass|16 9 7 18 10 9 brass"),
    TONGS_RACK(WALL, METAL, "1 12 14 15 14 16 iron|3 3 14 4 12 15 iron|5 2 14 6 12 15 iron|9 4 14 10 12 15 iron|11 2 14 12 12 15 iron|2 1 14 4 3 15 iron|5 0 14 7 2 15 iron"
            + "|8 2 14 10 4 15 iron|11 0 14 13 2 15 iron"),
    SLAG_CART(FLOOR, METAL, "2 3 2 14 4 14 iron|2 4 2 14 10 3 iron|2 4 13 14 10 14 iron|2 4 3 3 10 13 iron|13 4 3 14 10 13 iron|3 4 3 13 8 13 ash|1 0 3 2 3 6 iron"
            + "|14 0 3 15 3 6 iron|1 0 10 2 3 13 iron|14 0 10 15 3 13 iron|6 9 14 10 10 16 iron"),
    PLATE_STACK(FLOOR, METAL, "1 0 1 15 1 15 iron|2 1 2 14 2 14 iron|1 2 1 15 3 15 void_metal|2 3 2 14 4 14 iron|1 4 2 15 5 14 iron|2 5 1 14 6 15 void_metal"),

    // Boiler Hall
    GREAT_BOILER(FLOOR, METAL, "3x4x3", 0, "2 0 2 46 4 46 iron"
            + "|10 4 4 38 14 44 copper|4 4 10 10 14 38 copper|38 4 10 44 14 38 copper|9 14 3 39 16 45 brass|3 14 9 9 16 39 brass|39 14 9 45 16 39 brass"
            + "|10 16 4 38 30 44 copper|4 16 10 10 30 38 copper|38 16 10 44 30 38 copper|9 30 3 39 32 45 brass|3 30 9 9 32 39 brass|39 30 9 45 32 39 brass"
            + "|10 32 4 38 46 44 verdigris|4 32 10 10 46 38 copper|38 32 10 44 46 38 copper|9 46 3 39 48 45 brass|3 46 9 9 48 39 brass|39 46 9 45 48 39 brass"
            + "|10 48 4 38 56 44 copper|4 48 10 10 56 38 verdigris|38 48 10 44 56 38 copper|12 56 8 36 60 40 copper|8 56 12 12 60 36 copper|36 56 12 40 60 36 copper"
            + "|16 60 14 32 62 34 brass|20 62 20 28 64 28 brass|18 5 3 30 13 4 iron|22 34 3 26 44 4 glass_dark|20 49 3 28 55 4 brass|21 50 2 27 54 3 dials"
            + "|44 40 22 48 42 26 copper|45 4 22 47 40 26 copper"),
    FLYWHEEL(FLOOR, METAL, "1x3x3", 0, Drawn.FLYWHEEL, "0 0 4 16 3 44 iron|1 3 22 4 20 26 iron|12 3 22 15 20 26 iron|0 20 20 5 26 28 brass_dark|11 20 20 16 26 28 brass_dark"
            + "|5 22 23 11 24 25 iron"),
    LINE_SHAFT(CEILING, METAL, "0 14 6 16 16 10 iron|0 10 7 12 11 9 iron|12 9 6 14 12 10 brass_dark|14 10 7 16 11 9 iron"),
    LINE_SHAFT_HANGER(CEILING, METAL, "0 14 6 16 16 10 iron|7 12 7 9 14 9 iron|6 9 6 10 12 10 brass_dark|0 10 7 6 11 9 iron|10 10 7 16 11 9 iron"),
    STEAM_MANIFOLD(WALL, METAL, "2x1x1", 0, "0 6 12 32 10 16 copper|4 10 13 6 13 15 brass|26 10 13 28 13 15 brass|2 13 12 8 14 16 iron|24 13 12 30 14 16 iron|14 0 13 18 6 15 verdigris"
            + "|18 10 13 22 14 14 brass"),
    CELL_BUNKER(FLOOR, METAL, "2x2x1", 0, "0 0 1 32 24 3 iron|0 0 14 32 30 16 iron|0 0 3 2 26 14 iron|30 0 3 32 26 14 iron|2 0 3 30 20 14 rubrum|4 20 5 28 22 12 rubrum"
            + "|12 2 0 20 8 1 brass_dark"),
    STOKER_TOOLS(WALL, METAL, "2 14 14 14 15 16 iron|3 4 14 4 14 15 walnut|2 0 14 6 4 15 iron|8 2 14 9 14 15 iron|7 1 14 9 2 15 iron|11 3 14 12 14 15 walnut|10 1 14 14 3 15 iron"),

    // Assembly Bay, where the Dragoons were built: cradles holding them half finished, and the arsenal's spare arms
    DRAGOON_CRADLE_FRAME(FLOOR, METAL, "2x4x2", 0, Drawn.DRAGOON_FRAME, Parts.CRADLE),
    DRAGOON_CRADLE_LIMBED(FLOOR, METAL, "2x4x2", 0, Drawn.DRAGOON_LIMBED, Parts.CRADLE),
    DRAGOON_CRADLE_PLATED(FLOOR, METAL, "2x4x2", 0, Drawn.DRAGOON_PLATED, Parts.CRADLE),
    ARM_RACK_SWORDS(FLOOR, METAL, "1x2x1", 0, Parts.ARM_RACK + "|3 18 10 6 30 13 void_metal|3 15 10 6 18 13 brass|2 14 10 7 15 13 brass|4 2 11 5 14 12 blade"
            + "|10 18 10 13 30 13 brass|10 15 10 13 18 13 iron|9 14 10 14 15 13 brass|11 2 11 12 14 12 blade"),
    ARM_RACK_HAMMERS(FLOOR, METAL, "1x2x1", 0, Parts.ARM_RACK + "|3 18 10 6 30 13 iron|3 15 10 6 18 13 brass|4 6 11 5 15 12 walnut_dark|2 2 10 7 6 12 iron"
            + "|10 18 10 13 30 13 verdigris|10 15 10 13 18 13 brass|11 6 11 12 15 12 walnut_dark|9 2 10 14 6 12 iron"),
    ARM_RACK_ARBALESTS(FLOOR, METAL, "1x2x1", 0, Parts.ARM_RACK + "|3 18 10 6 30 13 void_metal|3 15 10 6 18 13 brass|4 4 10 5 15 12 walnut|1 5 9 8 6 10 iron|5 8 9 6 11 10 copper"
            + "|10 18 10 13 30 13 copper|10 15 10 13 18 13 iron|11 4 10 12 15 12 walnut|8 5 9 15 6 10 iron"),
    FACEPLATE_SHELF(WALL, METAL, "1 7 12 15 8 16 iron|2 8 13 6 14 14 void_metal|7 8 13 11 14 14 void_metal|12 8 13 15 13 14 void_metal|3 11 12 5 12 13 glass_dark"
            + "|8 11 12 10 12 13 glass_dark|13 10 12 14 11 13 glass_dark|1 1 12 15 2 16 iron|2 2 13 6 7 14 void_metal|9 2 13 13 7 14 void_metal"),
    PARTS_BIN(FLOOR, METAL, "1 0 2 15 1 14 iron|1 1 2 15 8 3 iron|1 1 13 15 8 14 iron|1 1 3 2 8 13 iron|14 1 3 15 8 13 iron|2 1 3 14 6 13 parts"),
    GEAR_CRATE(FLOOR, WOOD, "1 0 1 15 1 15 walnut_dark|1 1 1 2 10 15 walnut_dark|14 1 1 15 10 15 walnut_dark|2 1 1 14 10 2 walnut_dark|2 1 14 14 10 15 walnut_dark"
            + "|2 1 2 14 7 14 parts|4 7 3 9 8 8 gear|9 7 7 13 9 12 gear|3 7 9 7 8 13 gear"),
    TORSO_TRESTLE(FLOOR, WOOD, "2x1x1", 0, "1 0 4 3 9 12 walnut_dark|29 0 4 31 9 12 walnut_dark|0 9 4 8 10 12 walnut_dark|24 9 4 32 10 12 walnut_dark|3 10 3 29 15 13 void_metal"
            + "|8 15 4 24 16 12 iron|1 11 6 3 14 10 brass|29 11 6 31 14 10 brass"),
    GANTRY_HOOK(CEILING, METAL, "7 10 7 9 16 9 iron|5 7 5 11 10 11 brass_dark|7 2 7 9 7 9 iron|6 0 6 10 2 9 iron|6 2 9 10 4 10 iron"),
    SPRING_COILS(FLOOR, METAL, "2 0 2 7 8 7 spring|9 0 3 14 6 8 spring|5 0 9 11 4 15 spring"),
    VICE_BENCH(FLOOR, WOOD, "2x1x1", 0, "0 12 2 32 14 14 walnut|1 0 3 3 12 5 walnut_dark|29 0 3 31 12 5 walnut_dark|1 0 11 3 12 13 walnut_dark|29 0 11 31 12 13 walnut_dark"
            + "|3 14 4 9 16 7 iron|3 14 1 9 16 3 iron|5 14 0 7 15 1 brass|14 14 5 22 15 7 iron|24 14 8 28 15 12 brass_dark"),

    // Observatory tier
    CALCULATING_ENGINE(WALL, METAL, "3x3x1", 0, "0 0 12 48 2 16 iron|0 46 12 48 48 16 iron|0 2 12 2 46 16 iron|46 2 12 48 46 16 iron|2 2 15 46 46 16 walnut_dark"
            + Parts.drums(4) + Parts.drums(14) + Parts.drums(25) + Parts.drums(36) + "|46 20 6 48 22 12 iron|46 22 6 48 26 7 brass"),
    TALLY_BOARD(WALL, WOOD, "1 2 15 15 14 16 tally|0 1 15 16 2 16 walnut|0 14 15 16 15 16 walnut|0 2 15 1 14 16 walnut|15 2 15 16 14 16 walnut|1 1 13 15 2 15 walnut_dark"),
    GREAT_TELESCOPE(FLOOR, METAL, "1x2x3", 0, "3 17 0 13 27 4 brass|4 18 4 12 26 14 brass|3 17 14 13 27 16 brass_dark|4 18 16 12 26 26 brass|3 17 26 13 27 28 brass_dark"
            + "|4 18 28 12 26 36 brass|5 19 36 11 25 44 brass_dark|7 21 44 9 23 48 iron|3 0 16 13 2 28 iron|6 2 18 10 18 26 iron|4 14 20 5 18 24 brass_dark|11 14 20 12 18 24 brass_dark"),
    SCRYING_GLASS(WALL, GLASS, "2x2x1", 5, "0 0 14 32 2 16 brass|0 30 14 32 32 16 brass|0 2 14 2 30 16 brass|30 2 14 32 30 16 brass|2 2 15 30 30 16 scrying"
            + "|2 2 14 6 6 15 brass|26 2 14 30 6 15 brass|2 26 14 6 30 15 brass|26 26 14 30 30 15 brass"),
    STAR_CHART_TABLE(FLOOR, WOOD, "2x1x1", 0, "0 13 1 32 15 15 walnut|1 0 2 3 13 4 walnut_dark|29 0 2 31 13 4 walnut_dark|1 0 12 3 13 14 walnut_dark|29 0 12 31 13 14 walnut_dark"
            + "|2 15 2 30 16 14 star_chart"),

    // The study, lived in for decades
    WRITING_DESK(FLOOR, WOOD, "2x1x1", 0, "0 13 1 32 15 15 walnut|1 0 2 9 13 14 walnut_dark|23 0 2 31 13 14 walnut_dark|2 4 1 8 7 2 walnut|2 8 1 8 11 2 walnut|24 4 1 30 7 2 walnut"
            + "|24 8 1 30 11 2 walnut|4 5 0 6 6 1 brass|4 9 0 6 10 1 brass|26 5 0 28 6 1 brass|26 9 0 28 10 1 brass"),
    HIGH_CHAIR(FLOOR, WOOD, "1x2x1", 0, "3 7 3 13 9 13 velvet|3 0 3 4 7 4 walnut_dark|12 0 3 13 7 4 walnut_dark|3 0 12 4 7 13 walnut_dark|12 0 12 13 7 13 walnut_dark"
            + "|3 9 12 13 30 14 walnut_dark|4 10 11 12 28 12 velvet|2 9 4 3 13 12 walnut|13 9 4 14 13 12 walnut|3 30 12 5 32 14 walnut|11 30 12 13 32 14 walnut"),
    BED(FLOOR, CLOTH, "1x1x2", 0, "0 0 0 2 8 2 walnut_dark|14 0 0 16 8 2 walnut_dark|0 0 30 2 12 32 walnut_dark|14 0 30 16 12 32 walnut_dark|0 3 2 2 5 30 walnut_dark"
            + "|14 3 2 16 5 30 walnut_dark|2 3 2 14 6 30 linen|2 6 2 14 7 22 velvet|3 6 24 13 8 29 linen|2 5 30 14 12 31 walnut|2 3 0 14 7 1 walnut"),
    HEARTH(WALL, STONE, "2x2x1", 0, "0 0 8 32 2 16 ashlar_0|0 2 8 6 24 16 ashlar_1|26 2 8 32 24 16 ashlar_1|0 24 7 32 30 16 ashlar_2|0 30 6 32 32 16 walnut"
            + "|6 2 14 26 24 16 steel_dark|9 2 10 23 3 13 ash|10 3 10 12 6 11 iron|20 3 10 22 6 11 iron"),
    PORTRAIT_TURNED(WALL, WOOD, "1x2x1", 0, "2 2 13 14 30 16 canvas|2 2 12 3 30 13 walnut|13 2 12 14 30 13 walnut|3 2 12 13 3 13 walnut|3 29 12 13 30 13 walnut"
            + "|3 15 12 13 17 13 walnut|7 3 12 9 15 13 walnut|7 17 12 9 29 13 walnut"),
    HOURGLASS(FLOOR, GLASS, "5 0 5 11 1 11 walnut|5 7 5 11 8 11 walnut|5 1 5 6 7 6 walnut_dark|10 1 5 11 7 6 walnut_dark|5 1 10 6 7 11 walnut_dark|10 1 10 11 7 11 walnut_dark"
            + "|6 1 6 10 3 10 vellum|7 3 7 9 4 9 glass|6 4 6 10 6 10 glass"),
    CANDLESTICK(FLOOR, METAL, "6 0 6 10 1 10 brass|7 1 7 9 5 9 brass|6 5 6 10 6 10 brass|7 6 7 9 11 9 wax"),
    SMALL_GLOBE(FLOOR, METAL, "6 0 6 10 1 10 walnut|7 1 7 9 2 9 brass|6 2 6 10 3 10 star_chart|5 3 5 11 9 11 star_chart|6 9 6 10 10 10 star_chart|4 2 7 5 10 9 brass"
            + "|11 2 7 12 10 9 brass|5 10 7 11 11 9 brass"),
    STUDY_CHEST(FLOOR, WOOD, "1 0 3 15 9 13 walnut_dark|1 9 3 15 11 13 walnut|3 0 2 4 11 3 brass|12 0 2 13 11 3 brass|7 6 2 9 9 3 iron"),

    // Vault
    WEAPON_RACK(FLOOR, METAL, "1x2x1", 0, "0 0 10 16 2 16 iron|0 2 12 2 28 14 iron|14 2 12 16 28 14 iron|0 28 11 16 30 15 brass_dark|2 20 12 14 21 13 brass"
            + "|4 2 10 5 22 11 walnut_dark|3 22 9 6 30 10 void_metal|8 2 10 9 22 11 void_metal|7 22 9 10 23 11 brass|8 23 10 9 27 11 walnut_dark|11 2 10 12 20 11 walnut_dark"
            + "|10 20 9 13 24 12 iron"),
    /** Where each who saw the Mess fall takes their share: a brass-banded strongbox with an astrolabe dial. */
    REWARD_VAULT(FLOOR, METAL, "1 0 2 3 2 4 iron|13 0 2 15 2 4 iron|1 0 12 3 2 14 iron|13 0 12 15 2 14 iron|1 2 2 15 4 14 walnut_dark|1 4 2 15 5 14 brass"
            + "|1 5 2 15 10 14 walnut_dark|1 10 2 15 11 14 brass|1 11 2 15 13 14 walnut_dark|0 13 1 16 15 15 brass_dark|7 15 6 9 16 10 brass|5 5 1 11 11 2 astrolabe"),

    // The study's desk, the diary lying open on the half that stands at the reader's place once the desk is turned to face its chair
    STUDY_DESK(FLOOR, WOOD, "2x1x1", 0, "0 13 1 32 15 15 walnut|1 0 2 9 13 14 walnut_dark|23 0 2 31 13 14 walnut_dark|2 4 1 8 7 2 walnut|2 8 1 8 11 2 walnut"
            + "|24 4 1 30 7 2 walnut|24 8 1 30 11 2 walnut|4 5 0 6 6 1 brass|4 9 0 6 10 1 brass|26 5 0 28 6 1 brass|26 9 0 28 10 1 brass"
            + "|2 15 3 7 16 13 vellum|7 15 3 8 16 13 leather|8 15 3 13 16 13 vellum|7 15 13 8 16 15 velvet|13 15 9 15 16 12 glass_dark"),

    /** A stone basin on a stem where the garden's paths cross, still holding water. */
    GARDEN_BASIN(FLOOR, STONE, "4 0 4 12 2 12 ashlar_0|6 2 6 10 8 10 ashlar_1|2 8 2 14 9 14 ashlar_0|2 9 2 14 11 14 water_dark|1 9 1 15 12 2 ashlar_0"
            + "|1 9 14 15 12 15 ashlar_0|1 9 2 2 12 14 ashlar_0|14 9 2 15 12 14 ashlar_0"),
    /** A walnut bench for two against the garden's wall, looking onto the beds. */
    GARDEN_BENCH(FLOOR, WOOD, "2x1x1", 0, "2 0 4 4 7 6 walnut_dark|28 0 4 30 7 6 walnut_dark|2 0 10 4 7 12 walnut_dark|28 0 10 30 7 12 walnut_dark"
            + "|1 7 3 31 9 13 walnut|2 9 12 4 15 14 walnut_dark|28 9 12 30 15 14 walnut_dark|4 11 12 28 14 14 walnut|1 15 12 5 16 14 brass|27 15 12 31 16 14 brass"),
    WATERING_CAN(FLOOR, METAL, "4 0 5 11 6 11 copper|5 6 6 10 7 10 verdigris|7 7 6 8 9 7 brass_dark|7 7 9 8 9 10 brass_dark|7 9 6 8 10 10 brass_dark"
            + "|11 3 7 13 5 9 copper|13 5 7 15 7 9 copper|14 7 6 16 8 10 brass"),

    /** The gantry the Mess stands dormant in at the middle of the star chart: two posts and a beam, its clamps drawn hung from the beam. */
    MESS_GANTRY(FLOOR, METAL, "5x6x1", 0, Drawn.GANTRY, "2 0 2 14 3 14 iron|66 0 2 78 3 14 iron|5 3 4 11 90 12 brass_dark|69 3 4 75 90 12 brass_dark"
            + "|0 90 3 80 96 13 iron|11 84 5 15 90 11 brass|65 84 5 69 90 11 brass|36 86 5 44 90 11 brass"),

    /** What the Mess falls to: its plates, frame, limbs and weapons in a heap on the star chart. */
    MESS_WRECK(FLOOR, METAL, "3x1x3", 0, "12 0 16 36 7 30 pewter|21 7 20 27 9 26 void_metal|14 0 4 24 8 13 pewter|15 3 3 23 5 4 lamp_off"
            + "|2 0 30 16 4 34 pewter|34 0 6 46 4 10 pewter|38 0 31 46 4 43 pewter|4 0 8 8 4 21 pewter|8 0 18 12 2 28 pewter|36 0 18 40 2 28 pewter"
            + "|16 0 35 37 1 38 blade|0 0 40 28 1 43 blade|2 0 1 12 7 8 iron|12 1 0 32 3 2 walnut_dark|34 0 0 40 2 5 gear|40 0 44 44 3 48 spring"
            + "|25 0 33 33 3 35 parts|40 0 12 47 2 17 iron|1 0 22 3 1 27 brass|44 0 20 47 3 26 copper"),
    // The transport wrecked on the Shores
    /** The door of the transport's vault, seen from the hold: a slab of iron with its wheel, its bolts still thrown from its free edge. */
    VAULT_DOOR(FLOOR, METAL, "3x3x1", 0, "2 0 4 44 48 12 iron|5 4 3 41 8 4 pewter|5 40 3 41 44 4 pewter|5 8 3 9 40 4 pewter|37 8 3 41 40 4 pewter"
            + "|21 22 1 25 26 4 brass|13 22 1 21 26 2 brass|25 22 1 33 26 2 brass|21 26 1 25 34 2 brass|21 14 1 25 22 2 brass|13 34 1 33 36 2 brass_dark|13 12 1 33 14 2 brass_dark"
            + "|11 14 1 13 34 2 brass_dark|33 14 1 35 34 2 brass_dark|44 6 6 48 10 10 pewter|44 16 6 48 20 10 pewter|44 28 6 48 32 10 pewter|44 38 6 48 42 10 pewter"
            + "|0 6 5 2 14 13 brass_dark|0 34 5 2 42 13 brass_dark|6 6 12 40 10 14 brass_dark|6 22 12 40 26 14 brass_dark|6 38 12 40 42 14 brass_dark"),
    /** What the vault was built round: a cradle whose clasps stand open over a bed with nothing in it. */
    WEAPON_CRADLE_EMPTY(FLOOR, METAL, "3x3x3", 0, "0 0 0 48 3 48 iron|5 3 5 43 7 43 void_metal|8 7 8 40 9 40 brass_dark|12 9 12 36 11 14 brass|12 9 34 36 11 36 brass|12 9 14 14 11 34 brass"
            + "|34 9 14 36 11 34 brass|14 9 14 34 10 34 velvet"
            + "|1 3 1 5 34 5 iron|43 3 1 47 34 5 iron|1 3 43 5 34 47 iron|43 3 43 47 34 47 iron"
            + "|0 34 0 7 37 7 brass|41 34 0 48 37 7 brass|0 34 41 7 37 48 brass|41 34 41 48 37 48 brass"
            + "|2 37 2 5 46 5 pewter|43 37 2 46 46 5 pewter|2 37 43 5 46 46 pewter|43 37 43 46 46 46 pewter"
            + "|5 20 2 11 23 4 brass_dark|37 20 44 43 23 46 brass_dark|2 20 37 4 23 43 brass_dark|44 20 5 46 23 11 brass_dark"),
    /** An engine's airscrew, five blocks across, and one with two of its blades snapped. */
    AIRSCREW(FLOOR, METAL, "5x5x1", 0, Parts.SCREW_HUB + "|37 48 9 43 80 11 pewter|35 56 9 37 78 11 pewter|37 0 9 43 32 11 pewter|43 2 9 45 24 11 pewter"
            + "|48 37 9 80 43 11 pewter|56 43 9 78 45 11 pewter|0 37 9 32 43 11 pewter|2 35 9 24 37 11 pewter"),
    AIRSCREW_BROKEN(FLOOR, METAL, "5x5x1", 0, Parts.SCREW_HUB + "|37 48 9 43 60 11 pewter|39 60 9 43 64 11 pewter|37 0 9 43 32 11 pewter|43 2 9 45 24 11 pewter"
            + "|48 37 9 80 43 11 pewter|56 43 9 78 45 11 pewter|26 37 9 32 43 11 pewter|22 37 9 26 40 11 pewter");

    /** Those placed only in the transport wrecked on the Shores, never in an atelier. */
    public static final Set<AtelierProp> TRANSPORTS = Collections.unmodifiableSet(EnumSet.of(VAULT_DOOR, WEAPON_CRADLE_EMPTY, AIRSCREW, AIRSCREW_BROKEN));

    public enum Mount
    {
        FLOOR,
        WALL,
        CEILING
    }

    public enum Sound
    {
        METAL,
        WOOD,
        CLOTH,
        STONE,
        GLASS
    }

    /** What a renderer draws on a prop beside its boxes, from the block at its first corner. */
    public enum Drawn
    {
        NONE,
        /** A Dragoon's bare frame: trunk and legs. */
        DRAGOON_FRAME,
        /** Its head and arms fitted, unplated. */
        DRAGOON_LIMBED,
        /** Plated but for its core. */
        DRAGOON_PLATED,
        /** A great wheel turning on the axle between the bearings. */
        FLYWHEEL,
        /** The clamps hung from the Mess's gantry onto its shoulders, which let go as it wakes. */
        GANTRY
    }

    /** A block's part of a prop, in sixteenths of that block. */
    public record Piece(int index, int x, int y, int z, List<UnderwayPropBox> boxes)
    {
        /** @return the box around this piece, as its lowest then highest corner */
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

    /** The glass of a lit lamp, which glows; an unlit lamp shows {@link #LAMP_GLASS_DARK} instead. */
    public static final String LAMP_GLASS = "lamp_lit";
    public static final String LAMP_GLASS_DARK = "lamp_off";

    /** Textures shared with the Underway's props, since it is the same people's steel and copper. */
    private static final Set<String> UNDERWAY_TEXTURES = Set.of("copper", "copper_dark", "steel_dark", "glass_dark", "leather", "dials", "ash", "wax", "rubrum", "ley", "canvas");
    /** Textures of the atelier's own blocks. */
    private static final Set<String> BLOCK_TEXTURES = Set.of("astrolabe", "core", "ashlar_0", "ashlar_1", "ashlar_2");

    private static final class Parts
    {
        static final String SCREW_HUB = "32 32 4 48 48 13 brass_dark|36 36 1 44 44 4 brass|38 38 13 42 42 16 iron";
        static final String DRAFTING_FRAME = "1 0 3 3 12 5 walnut_dark|29 0 3 31 12 5 walnut_dark|1 0 12 3 14 14 walnut_dark|29 0 12 31 14 14 walnut_dark|3 3 3 29 4 5 walnut_dark"
                + "|0 12 2 32 13 6 walnut|0 13 6 32 14 10 walnut|0 14 10 32 15 14 walnut|0 13 1 32 14 2 brass_dark";
        static final String MOULD = "0 0 0 16 5 1 iron|0 0 15 16 5 16 iron|0 0 1 1 5 15 iron|15 0 1 16 5 15 iron";
        static final String ARM_RACK = "0 0 12 16 2 16 iron|0 2 13 2 30 15 iron|14 2 13 16 30 15 iron|0 30 12 16 32 16 iron";
        static final String CRADLE = "0 0 0 32 2 32 iron|0 2 26 3 60 30 iron|29 2 26 32 60 30 iron|0 60 24 32 64 32 brass_dark|14 56 8 18 60 24 iron|15 52 14 17 56 16 iron"
                + "|3 36 27 29 38 29 iron|6 10 29 8 50 30 copper_dark|24 12 29 26 46 30 copper_dark|3 30 24 9 32 27 iron|23 30 24 29 32 27 iron|3 4 27 29 6 29 brass_dark";

        /** A row of gear drums along an engine, with collars between them. */
        static String drums(int y)
        {
            var row = new StringBuilder();
            int[] starts = { 3, 15, 27, 39 };
            int[] ends = { 13, 25, 37, 45 };
            for (int drum = 0; drum < starts.length; drum++)
            {
                row.append('|').append(starts[drum]).append(' ').append(y).append(" 9 ").append(ends[drum]).append(' ').append(y + 8).append(" 15 gear_drum");
                if (drum < starts.length - 1)
                    row.append('|').append(ends[drum]).append(' ').append(y + 1).append(" 10 ").append(starts[drum + 1]).append(' ').append(y + 7).append(" 14 brass");
            }
            return row.toString();
        }
    }

    private static final AtelierProp[] VALUES = values();

    private final Mount mount;
    private final Sound sound;
    private final int light;
    private final int width, height, depth;
    private final Drawn drawn;
    private final List<UnderwayPropBox> boxes;
    private final List<Piece> pieces;

    AtelierProp(Mount mount, Sound sound, String boxes)
    {
        this(mount, sound, "1x1x1", 0, Drawn.NONE, boxes);
    }

    AtelierProp(Mount mount, Sound sound, String size, int light, String boxes)
    {
        this(mount, sound, size, light, Drawn.NONE, boxes);
    }

    AtelierProp(Mount mount, Sound sound, String size, int light, Drawn drawn, String boxes)
    {
        this.mount = mount;
        this.sound = sound;
        this.light = light;
        this.drawn = drawn;
        var blocks = size.split("x");
        width = Integer.parseInt(blocks[0]);
        height = Integer.parseInt(blocks[1]);
        depth = Integer.parseInt(blocks[2]);
        this.boxes = UnderwayPropBox.parse(boxes);

        var cut = new ArrayList<Piece>();
        for (int y = 0; y < height; y++)
        {
            for (int z = 0; z < depth; z++)
            {
                for (int x = 0; x < width; x++)
                {
                    var inside = new ArrayList<UnderwayPropBox>();
                    for (var box : this.boxes)
                    {
                        var part = box.clip(x, y, z);
                        if (part != null)
                            inside.add(part);
                    }
                    // A block holding none of the prop stays empty, so a gantry's frame leaves the space under it open
                    if (!inside.isEmpty())
                        cut.add(new Piece(pieceIndex(x, y, z), x, y, z, List.copyOf(inside)));
                }
            }
        }
        pieces = List.copyOf(cut);
    }

    public static AtelierProp of(int ordinal)
    {
        return VALUES[ordinal];
    }

    /** @return where a texture a box names is found under textures/block */
    public static String texturePath(String name)
    {
        if (UNDERWAY_TEXTURES.contains(name))
            return "underway/" + name;
        if (BLOCK_TEXTURES.contains(name))
            return "atelier/" + name;
        return "atelier/prop/" + name;
    }

    public String id()
    {
        return "atelier_" + name().toLowerCase(Locale.ROOT);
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

    public int width()
    {
        return width;
    }

    public int height()
    {
        return height;
    }

    public int depth()
    {
        return depth;
    }

    public Drawn drawn()
    {
        return drawn;
    }

    /** @return whether it is a lamp, lit and put out with the atelier's power */
    public boolean isLamp()
    {
        return boxes.stream().anyMatch(box -> box.texture().equals(LAMP_GLASS));
    }

    /** @return whether it stands in one block, so it can be broken and carried off like the Underway's props */
    /** @return whether it is part of the atelier's working, which can't be broken or carried off even standing in one block */
    public boolean isFixed()
    {
        return this == REWARD_VAULT || this == STUDY_DESK || this == MESS_WRECK || this == MESS_GANTRY;
    }

    public boolean isSingle()
    {
        return width == 1 && height == 1 && depth == 1;
    }

    public int pieceIndex(int x, int y, int z)
    {
        return (y * depth + z) * width + x;
    }

    public int pieceCount()
    {
        return width * height * depth;
    }

    public List<UnderwayPropBox> boxes()
    {
        return boxes;
    }

    /** @return each block holding part of the prop, from the lowest up */
    public List<Piece> pieces()
    {
        return pieces;
    }

    public Piece piece(int index)
    {
        for (var piece : pieces)
        {
            if (piece.index() == index)
                return piece;
        }
        return null;
    }

    /** @return how far along x, then z, a block of the prop lies from the footprint's least corner once the prop is turned to face a way */
    public int[] turned(int x, int z, int facing)
    {
        return switch (facing)
        {
            case 1 -> new int[] { depth - 1 - z, x };
            case 2 -> new int[] { width - 1 - x, depth - 1 - z };
            case 3 -> new int[] { z, width - 1 - x };
            default -> new int[] { x, z };
        };
    }

    /** @return how many blocks the prop spans along x once turned to face a way */
    public int spanX(int facing)
    {
        return facing % 2 == 0 ? width : depth;
    }

    /** @return how many blocks it spans along z once turned to face a way */
    public int spanZ(int facing)
    {
        return facing % 2 == 0 ? depth : width;
    }
}
