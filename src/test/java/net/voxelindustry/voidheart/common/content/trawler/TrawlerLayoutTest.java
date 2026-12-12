package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerGeometry.Piece;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout.Kind;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class TrawlerLayoutTest
{
    @Test
    void cage_isEightCollarsFourPostsFourArchesAndFourLegs()
    {
        var parts = TrawlerLayout.parts();
        assertThat(parts).hasSize(36);
        assertThat(parts.stream().filter(part -> part.kind() == Kind.COLLAR)).hasSize(8).allMatch(part -> part.offset().getY() == -2);
        assertThat(parts.stream().filter(part -> part.piece() == Piece.RIB_POST)).hasSize(4)
                .allMatch(part -> part.offset().getY() == -1 && part.offset().getX() != 0 && part.offset().getZ() != 0);
        assertThat(parts.stream().filter(part -> part.piece() == Piece.RIB_ARCH)).hasSize(4)
                .allMatch(part -> part.offset().getY() == 0 && (part.offset().getX() == 0) != (part.offset().getZ() == 0));
        assertThat(parts.stream().filter(part -> part.piece().name().startsWith("LEG"))).hasSize(20)
                .allMatch(part -> part.kind() == Kind.RIB && Math.abs(part.offset().getX()) == 2 && Math.abs(part.offset().getZ()) == 2);
        assertThat(parts.stream().map(TrawlerLayout.Part::offset).distinct()).hasSize(36);
    }

    @Test
    void cage_standsClearOfTheRings()
    {
        var core = new BlockPos(10, 64, -3);
        var crown = TrawlerLayout.crownOver(core);
        assertThat(TrawlerLayout.coreUnder(crown)).isEqualTo(core);
        int lowest = TrawlerLayout.parts().stream().filter(part -> !part.piece().name().startsWith("LEG"))
                .mapToInt(part -> crown.offset(part.offset()).getY()).min().orElseThrow();
        assertThat(lowest).isEqualTo(core.getY() + 4);
        assertThat(crown.getY()).isEqualTo(core.getY() + 6);
        // The middle column under the crown stays open for the line
        assertThat(TrawlerLayout.parts()).noneMatch(part -> part.offset().getX() == 0 && part.offset().getZ() == 0);
        // Nothing stands in the base's layer or the three over it the armillary keeps for its rings, but the legs, outside it
        for (var part : TrawlerLayout.parts())
        {
            var pos = crown.offset(part.offset());
            boolean overArmillary = Math.abs(pos.getX() - core.getX()) <= 1 && Math.abs(pos.getZ() - core.getZ()) <= 1;
            assertThat(overArmillary && pos.getY() <= core.getY() + 3).as("%s over the armillary", part.offset()).isFalse();
        }
    }

    /** Each leg is one column from the core's level to the collar's, its foot on the ground and its head beside the collar's corner. */
    @Test
    void legs_riseFromTheGroundToTheCollarsCorners()
    {
        var core = new BlockPos(0, 64, 0);
        var crown = TrawlerLayout.crownOver(core);
        for (int dx = -2; dx <= 2; dx += 4)
        {
            for (int dz = -2; dz <= 2; dz += 4)
            {
                for (int up = 0; up <= 4; up++)
                {
                    var pos = core.offset(dx, up, dz);
                    var part = TrawlerLayout.parts().stream().filter(each -> crown.offset(each.offset()).equals(pos)).findFirst();
                    assertThat(part).as("leg block at %s", pos).isPresent();
                    assertThat(part.get().piece()).isEqualTo(up == 0 ? Piece.LEG_FOOT : up == 4 ? Piece.LEG_HEAD : part.get().piece());
                }
                int cx = dx / 2, cz = dz / 2;
                assertThat(TrawlerLayout.parts()).anyMatch(part -> part.piece() == Piece.COLLAR_CORNER && part.offset().equals(new BlockPos(cx, -2, cz)));
            }
        }
    }

    @Test
    void everyPart_findsItsCrown()
    {
        var crown = new BlockPos(3, 70, 8);
        for (var part : TrawlerLayout.parts())
            assertThat(TrawlerLayout.crownsAround(crown.offset(part.offset()))).contains(crown);
    }

    @Test
    void corners_faceFourWays()
    {
        var facings = new HashSet<Direction>();
        for (var part : TrawlerLayout.parts())
        {
            if (part.piece() == Piece.COLLAR_CORNER)
                facings.add(part.facing());
        }
        assertThat(facings).containsExactlyInAnyOrder(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
    }

    /** Each corner's post rises from its outer corner, and each edge's lip lies toward the open middle. */
    @Test
    void pieces_turnTowardTheMiddle()
    {
        for (var part : TrawlerLayout.parts())
        {
            int dx = part.offset().getX();
            int dz = part.offset().getZ();
            if (part.piece() == Piece.COLLAR_CORNER)
            {
                var foot = TrawlerGeometry.boxes(part.piece(), part.facing()).getLast();
                assertThat(Integer.signum(foot.x0() + foot.x1() - 16)).as("foot of %s", part.offset()).isEqualTo(dx);
                assertThat(Integer.signum(foot.z0() + foot.z1() - 16)).as("foot of %s", part.offset()).isEqualTo(dz);
            }
            else if (part.piece() == Piece.LEG_HEAD)
            {
                var bite = TrawlerGeometry.boxes(part.piece(), part.facing()).get(3);
                assertThat(Integer.signum(bite.x0() + bite.x1() - 16)).as("bracket of %s", part.offset()).isEqualTo(-Integer.signum(dx));
                assertThat(Integer.signum(bite.z0() + bite.z1() - 16)).as("bracket of %s", part.offset()).isEqualTo(-Integer.signum(dz));
            }
            else if (part.piece() == Piece.COLLAR_EDGE)
            {
                var lip = TrawlerGeometry.boxes(part.piece(), part.facing()).get(1);
                assertThat(Integer.signum(lip.x0() + lip.x1() - 16)).as("lip of %s", part.offset()).isEqualTo(-dx);
                assertThat(Integer.signum(lip.z0() + lip.z1() - 16)).as("lip of %s", part.offset()).isEqualTo(-dz);
            }
        }
    }
}
