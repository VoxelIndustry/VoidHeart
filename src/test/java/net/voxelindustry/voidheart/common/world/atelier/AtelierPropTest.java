package net.voxelindustry.voidheart.common.world.atelier;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class AtelierPropTest
{
    private static final File TEXTURES = new File("src/main/resources/assets/voidheart/textures/block");

    @Test
    void everyBoxFitsInsideItsProp()
    {
        for (var prop : AtelierProp.values())
        {
            for (var box : prop.boxes())
            {
                assertThat(Math.min(box.x0(), Math.min(box.y0(), box.z0()))).as("%s %s", prop, box).isNotNegative();
                assertThat(box.x1()).as("%s %s", prop, box).isLessThanOrEqualTo(prop.width() * 16);
                assertThat(box.y1()).as("%s %s", prop, box).isLessThanOrEqualTo(prop.height() * 16);
                assertThat(box.z1()).as("%s %s", prop, box).isLessThanOrEqualTo(prop.depth() * 16);
                assertThat(box.x1() > box.x0() && box.y1() > box.y0() && box.z1() > box.z0()).as("%s %s", prop, box).isTrue();
            }
        }
    }

    /** Two boxes sharing space draw faces on the same plane, which flicker. */
    @Test
    void boxesOfAPropNeverShareSpace()
    {
        for (var prop : AtelierProp.values())
        {
            var boxes = prop.boxes();
            for (int first = 0; first < boxes.size(); first++)
                for (int second = first + 1; second < boxes.size(); second++)
                    assertThat(boxes.get(first).overlaps(boxes.get(second))).as("%s: %s and %s", prop, boxes.get(first), boxes.get(second)).isFalse();
        }
    }

    @Test
    void propsTouchWhatTheyAreMountedOn()
    {
        for (var prop : AtelierProp.values())
        {
            int low = Integer.MAX_VALUE, high = 0, back = 0;
            for (var box : prop.boxes())
            {
                low = Math.min(low, box.y0());
                high = Math.max(high, box.y1());
                back = Math.max(back, box.z1());
            }
            switch (prop.mount())
            {
                case FLOOR -> assertThat(low).as("%s stands on the floor", prop).isZero();
                case WALL -> assertThat(back).as("%s hangs on the wall to its south", prop).isEqualTo(prop.depth() * 16);
                case CEILING -> assertThat(high).as("%s hangs from the ceiling", prop).isEqualTo(prop.height() * 16);
            }
        }
    }

    /** Each block a prop is cut into holds part of it, and its first corner always does, since a renderer draws from there. */
    @Test
    void piecesCoverThePropAndStartAtItsCorner()
    {
        for (var prop : AtelierProp.values())
        {
            int boxes = 0;
            for (var piece : prop.pieces())
            {
                assertThat(piece.boxes()).isNotEmpty();
                boxes += piece.boxes().size();
                assertThat(piece.index()).isLessThan(prop.pieceCount());
            }
            assertThat(boxes).as("%s keeps all of its boxes when cut", prop).isGreaterThanOrEqualTo(prop.boxes().size());
            if (prop.drawn() != AtelierProp.Drawn.NONE)
                assertThat(prop.piece(0)).as("%s has its first corner", prop).isNotNull();
        }
    }

    @Test
    void everyTextureExistsAndCroppedFacesStayInOneBlock()
    {
        var names = new HashSet<String>();
        for (var prop : AtelierProp.values())
        {
            for (var box : prop.boxes())
            {
                names.add(box.texture());
                if (box.faces().isEmpty())
                    continue;
                assertThat(box.x0() / 16 == (box.x1() - 1) / 16 && box.y0() / 16 == (box.y1() - 1) / 16 && box.z0() / 16 == (box.z1() - 1) / 16)
                        .as("%s %s shows a cropped face across blocks", prop, box).isTrue();
                for (var face : box.faces())
                {
                    names.add(face.texture());
                    assertThat(face.u() + box.faceWidth(face.side())).as("%s %s", prop, face).isLessThanOrEqualTo(16);
                    assertThat(face.v() + box.faceHeight(face.side())).as("%s %s", prop, face).isLessThanOrEqualTo(16);
                }
            }
        }
        for (var name : names)
            assertThat(new File(TEXTURES, AtelierProp.texturePath(name) + ".png")).as("texture %s", name).exists();
    }

    /** Turned any way, a prop's blocks fill exactly its turned footprint. */
    @Test
    void turningKeepsTheFootprint()
    {
        for (var prop : AtelierProp.values())
        {
            for (int facing = 0; facing < 4; facing++)
            {
                var seen = new HashSet<Integer>();
                for (int z = 0; z < prop.depth(); z++)
                {
                    for (int x = 0; x < prop.width(); x++)
                    {
                        int[] at = prop.turned(x, z, facing);
                        assertThat(at[0]).isBetween(0, prop.spanX(facing) - 1);
                        assertThat(at[1]).isBetween(0, prop.spanZ(facing) - 1);
                        seen.add(at[1] * 64 + at[0]);
                    }
                }
                assertThat(seen).hasSize(prop.width() * prop.depth());
            }
        }
    }
}
