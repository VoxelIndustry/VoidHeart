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
    void cage_isEightCollarsFourPostsAndFourArches()
    {
        var parts = TrawlerLayout.parts();
        assertThat(parts).hasSize(16);
        assertThat(parts.stream().filter(part -> part.kind() == Kind.COLLAR)).hasSize(8).allMatch(part -> part.offset().getY() == -2);
        assertThat(parts.stream().filter(part -> part.piece() == Piece.RIB_POST)).hasSize(4)
                .allMatch(part -> part.offset().getY() == -1 && part.offset().getX() != 0 && part.offset().getZ() != 0);
        assertThat(parts.stream().filter(part -> part.piece() == Piece.RIB_ARCH)).hasSize(4)
                .allMatch(part -> part.offset().getY() == 0 && (part.offset().getX() == 0) != (part.offset().getZ() == 0));
        assertThat(parts.stream().map(TrawlerLayout.Part::offset).distinct()).hasSize(16);
    }

    /** The armillary keeps the three layers over its core clear for its rings, so the cage starts on the fourth. */
    @Test
    void cage_standsClearOfTheRings()
    {
        var core = new BlockPos(10, 64, -3);
        var crown = TrawlerLayout.crownOver(core);
        assertThat(TrawlerLayout.coreUnder(crown)).isEqualTo(core);
        int lowest = TrawlerLayout.parts().stream().mapToInt(part -> crown.offset(part.offset()).getY()).min().orElseThrow();
        assertThat(lowest).isEqualTo(core.getY() + 4);
        assertThat(crown.getY()).isEqualTo(core.getY() + 6);
        // The middle column under the crown stays open for the line
        assertThat(TrawlerLayout.parts()).noneMatch(part -> part.offset().getX() == 0 && part.offset().getZ() == 0);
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
            else if (part.piece() == Piece.COLLAR_EDGE)
            {
                var lip = TrawlerGeometry.boxes(part.piece(), part.facing()).get(1);
                assertThat(Integer.signum(lip.x0() + lip.x1() - 16)).as("lip of %s", part.offset()).isEqualTo(-dx);
                assertThat(Integer.signum(lip.z0() + lip.z1() - 16)).as("lip of %s", part.offset()).isEqualTo(-dz);
            }
        }
    }
}
