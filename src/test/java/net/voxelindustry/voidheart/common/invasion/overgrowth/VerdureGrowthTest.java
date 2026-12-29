package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureGrowth.Lie;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureGrowth.Piece;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureGrowth.Sprite;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

/** What a patch and a stem of the Verdure are drawn as, and where stems stand. */
class VerdureGrowthTest
{
    private static final int SEEDS = 300;

    private static List<Piece> everything(long seed)
    {
        var pieces = new ArrayList<Piece>();
        for (int stage = 0; stage <= VerdureBlock.RIPE; stage++)
        {
            for (var on : Direction.values())
                pieces.addAll(VerdureGrowth.patch(seed, stage, List.of(Lie.flat(on)), Sprite.SKIN, true));
            pieces.addAll(VerdureGrowth.patch(seed, stage, List.of(Lie.flat(Direction.DOWN), new Lie(Direction.WEST, 6, true), Lie.flat(Direction.UP)), Sprite.CRYSTAL, false));
        }
        for (boolean tree : new boolean[] { false, true })
            for (boolean umbrella : new boolean[] { false, true })
            {
                var site = new VerdureSite(4, tree, umbrella);
                pieces.addAll(VerdureGrowth.crown(seed, site, Sprite.BURR, true));
                VerdureGrowth.stem(pieces, seed, site, 16, Sprite.THORN);
            }
        return pieces;
    }

    @Test
    void keepsItsPixelsTheirSizeAndItsReach()
    {
        for (long seed = 0; seed < SEEDS; seed++)
            for (var piece : everything(seed))
            {
                var corners = piece.corners();
                assertThat(corners[0].distance(corners[1])).as("%s", piece.sprite()).isCloseTo(piece.v1() - piece.v0(), offset(0.01F));
                assertThat(corners[1].distance(corners[2])).as("%s", piece.sprite()).isCloseTo(Math.abs(piece.u1() - piece.u0()), offset(0.01F));
                assertThat(corners[0].distance(corners[3])).isCloseTo(corners[1].distance(corners[2]), offset(0.01F));
                for (var corner : corners)
                    assertThat(new Vector3f(corner).sub(8, 8, 8).length()).as("%s", piece.sprite()).isLessThan(VerdureGrowth.REACH);
            }
    }

    @Test
    void whatHasFallenLiesFlatOnItsGround()
    {
        for (long seed = 0; seed < SEEDS; seed++)
        {
            var litter = VerdureGrowth.litter(seed);
            assertThat(litter).hasSizeBetween(2, 8);
            for (var piece : litter)
                for (var corner : piece.corners())
                    assertThat(corner.y).isBetween(0.01F, 2F);
        }
    }

    @Test
    void aLeafIsLitTowardItsTip()
    {
        for (var piece : everything(4))
            assertThat(piece.tip()).isGreaterThanOrEqualTo(piece.foot());
    }

    @Test
    void theMatFacesOutOfWhatItLiesOn()
    {
        for (var on : Direction.values())
        {
            var mat = VerdureGrowth.patch(7, 1, List.of(Lie.flat(on)), null, false).stream().filter(piece -> piece.sprite() == Sprite.MAT || piece.sprite() == Sprite.OTHER_MAT).findFirst().orElseThrow();
            var corners = mat.corners();
            var out = new Vector3f(corners[1]).sub(corners[0]).cross(new Vector3f(corners[2]).sub(corners[1])).normalize();
            assertThat(out.dot(on.getOpposite().step())).as("%s", on).isCloseTo(1, offset(0.001F));
        }
    }

    /** A large overgrowth lays tens of thousands of patches, so what the most of them cost is kept down. */
    @Test
    void anOrdinaryPatchCostsLittle()
    {
        int faces = 0;
        for (long seed = 0; seed < SEEDS; seed++)
            faces += VerdureGrowth.patch(seed, VerdureBlock.RIPE, List.of(Lie.flat(Direction.DOWN)), null, false).size();
        assertThat(faces / (double) SEEDS).isBetween(8.0, 15.0);
    }

    @Test
    void aStemStandsInMostSquaresAndTreesWaitForTheOrchard()
    {
        int stems = 0, trees = 0, bears = 0, across = VerdureSite.EVERY * 40;
        for (int x = -across / 2; x < across / 2; x++)
            for (int z = -across / 2; z < across / 2; z++)
            {
                bears += VerdureSite.bears(x, 64, z) ? 1 : 0;
                var site = VerdureSite.at(x, z);
                if (site == null)
                    continue;
                stems++;
                trees += site.tree() ? 1 : 0;
                assertThat(site.height()).isBetween(site.tree() ? VerdureSite.TREE_LEAST : VerdureSite.STALK_LEAST, site.tree() ? VerdureSite.TREE_MOST : VerdureSite.STALK_MOST);
                assertThat(site.height(OvergrowthStage.NURSERY)).isLessThanOrEqualTo(VerdureSite.STALK_MOST);
                assertThat(site.height(OvergrowthStage.ORCHARD)).isEqualTo(site.height());
            }
        assertThat(stems).isBetween(960, 1180);
        assertThat(trees).isBetween(150, 290);
        assertThat(bears / (double) (across * across)).isBetween(0.05, 0.085);
    }

    @Test
    void theEdgeComesOnAStageInAQuarterOfAnHour()
    {
        assertThat(Verdures.EDGE * 15 * 60 * 20).isCloseTo(OvergrowthStage.NURSERY.reach - OvergrowthStage.BLOOM.reach, offset(0.01F));
    }
}
