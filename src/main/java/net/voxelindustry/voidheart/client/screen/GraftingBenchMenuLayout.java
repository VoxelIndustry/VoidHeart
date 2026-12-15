package net.voxelindustry.voidheart.client.screen;

import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchMenu;

/** Where the Grafting Bench screen draws what the menu doesn't place: the mouth, its plate, seam and gauge, the sketches and the gene lists. */
final class GraftingBenchMenuLayout
{
    static final int MOUTH_X = 100;
    static final int MOUTH_Y = 18;
    static final int MOUTH_W = 100;
    static final int MOUTH_H = 94;

    static final int PLATE_X = 110;
    static final int PLATE_Y = 24;
    static final int PLATE_W = 80;
    static final int PLATE_H = 16;

    static final int SEAM_X0 = 110;
    static final int SEAM_X1 = 190;
    static final int SEAM_Y  = 64;
    static final int GAUGE_Y = 93;

    static final int WHISPER_Y = 101;

    static final int SKETCH          = 32;
    static final int SKETCH_Y        = 20;
    static final int MOTHER_SKETCH_X = GraftingBenchMenu.MOTHER_X + 22;
    static final int FATHER_SKETCH_X = GraftingBenchMenu.FATHER_X - 6 - SKETCH;

    static final int MOTHER_TRAITS_X = GraftingBenchMenu.MOTHER_X;
    static final int FATHER_TRAITS_X = MOUTH_X + MOUTH_W + 4;
    static final int TRAITS_Y        = 58;
    static final int TRAIT_LINE      = 9;
    static final int TRAITS_W        = MOUTH_X - 4 - GraftingBenchMenu.MOTHER_X;

    private GraftingBenchMenuLayout()
    {
    }
}
