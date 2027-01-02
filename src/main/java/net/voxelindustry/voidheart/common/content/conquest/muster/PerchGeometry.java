package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry.Piece;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry.Skin;

import java.util.ArrayList;
import java.util.List;

/** What a perch is built of, in pixels, its front to the south: a foot, a post and a wrapped bar two blocks up for a skull to rest on, a hook for the hood under one end. */
public final class PerchGeometry
{
    private static final int BLOCK = 16;
    /** Where the hood's hook ends, across and over the floor. */
    public static final  int HOOK_X = 16, HOOK_Y = 19;
    /** The step its stock lies on. */
    public static final  int STEP = 4;

    private static final List<Piece>        WHOLE = whole();
    private static final List<List<Piece>>  HALVES = List.of(StationGeometry.cut(WHOLE, 0, 0, 0), StationGeometry.cut(WHOLE, 0, BLOCK, 0));
    private static final List<VoxelShape[]> SHAPES = HALVES.stream().map(StationGeometry::shapes).toList();

    private PerchGeometry()
    {
    }

    public static List<Piece> whole()
    {
        var pieces = new ArrayList<Piece>();
        StationGeometry.box(pieces, 1, 0, 1, 15, 3, 15, Skin.POLISHED);
        StationGeometry.box(pieces, 2, 3, 2, 14, STEP, 14, Skin.BRONZE);
        StationGeometry.box(pieces, 4, STEP, 4, 12, 7, 12, Skin.POLISHED);
        StationGeometry.box(pieces, 6, 7, 6, 10, 24, 10, Skin.POLISHED);
        StationGeometry.box(pieces, 5, 15, 5, 11, 16, 11, Skin.BRONZE);
        StationGeometry.box(pieces, 2, 24, 6, 14, 27, 10, Skin.POLISHED);
        StationGeometry.box(pieces, 5, 23, 5, 11, 28, 11, Skin.LEATHER);
        for (int x = 0; x <= 14; x += 14)
            StationGeometry.box(pieces, x, 23, 5, x + 2, 28, 11, Skin.BRONZE);
        StationGeometry.box(pieces, HOOK_X - 1, HOOK_Y, 7, HOOK_X, 24, 9, Skin.LEAD);
        StationGeometry.box(pieces, 6, 28, 6, 10, 32, 10, Skin.LEATHER);
        return pieces;
    }

    public static List<Piece> half(boolean upper)
    {
        return HALVES.get(upper ? 1 : 0);
    }

    static VoxelShape shape(boolean upper, Direction front)
    {
        return SHAPES.get(upper ? 1 : 0)[StationGeometry.turns(front)];
    }

    /** All of it, as seen from one half. */
    static VoxelShape outline(boolean upper, Direction front)
    {
        return Shapes.or(shape(upper, front), shape(!upper, front).move(0, upper ? -1 : 1, 0));
    }
}
