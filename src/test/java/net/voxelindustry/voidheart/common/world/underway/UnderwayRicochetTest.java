package net.voxelindustry.voidheart.common.world.underway;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.RicochetChecks;
import net.voxelindustry.voidheart.common.content.underway.RicochetPath;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Banked rounds in painted posts, their armoured doors open as players leave them: from the middle of a post's vestibule, where its Gunlayer stands,
 * to every block of its entry gallery and hatch lobby within range. Every way found passes through open air only and glances off iron alone, and the fort's ribs, plate and doors let it reach
 * round corners it can't see past.
 */
class UnderwayRicochetTest
{
    private static final long[] SEEDS = { 1L, 1234L, -987654321L };
    private static final int RANGE = 3;
    private static final double REACH = 32;
    /** Where its rifle's muzzle stands over its feet. */
    private static final double MUZZLE = 2.1;
    private static final double CHEST = 1.2;

    @Test
    void banksRoundTheEntryGallery()
    {
        int posts = 0;
        int unseen = 0;
        int banked = 0;
        int twice = 0;
        for (long seed : SEEDS)
        {
            for (int dz = -RANGE; dz <= RANGE; dz++)
            {
                for (int dx = -RANGE; dx <= RANGE; dx++)
                {
                    var pos = new DistrictPos(dx, dz);
                    if (Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    if (fort.node() != UnderwayNode.POST)
                        continue;
                    var vestibule = fort.rooms().stream().filter(room -> room.kind() == UnderwayRoomKind.VESTIBULE).findFirst().orElse(null);
                    if (vestibule == null)
                        continue;
                    posts++;
                    var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                    canvas.reset(fort.pos().originX(), fort.pos().originZ());
                    UnderwayPlans.paint(seed, canvas);
                    var grid = FortIron.of(canvas, true);
                    var frame = fort.frame();
                    var gunner = new Vec3(frame.x(vestibule.centreAlong(), vestibule.centreAcross()) + 0.5, vestibule.floorY() + 1 + MUZZLE,
                            frame.z(vestibule.centreAlong(), vestibule.centreAcross()) + 0.5);
                    String where = "the post under " + pos + " of seed " + seed;
                    assertThat(grid.at((int) Math.floor(gunner.x), (int) Math.floor(gunner.y), (int) Math.floor(gunner.z))).as("the muzzle in %s", where).isEqualTo(RicochetPath.Kind.OPEN);
                    for (var room : fort.rooms())
                    {
                        if (room.kind() != UnderwayRoomKind.ENTRY_GALLERY && room.kind() != UnderwayRoomKind.HATCH_LOBBY)
                            continue;
                        for (int along = room.a0(); along <= room.a1(); along++)
                        {
                            for (int across = room.c0(); across <= room.c1(); across++)
                            {
                                int x = frame.x(along, across);
                                int z = frame.z(along, across);
                                int y = room.floorY() + 1;
                                if (grid.at(x, y, z) != RicochetPath.Kind.OPEN || grid.at(x, y + 1, z) != RicochetPath.Kind.OPEN)
                                    continue;
                                var target = new Vec3(x + 0.5, room.floorY() + 1 + CHEST, z + 0.5);
                                if (RicochetPath.isClear(grid, gunner, target) || gunner.distanceTo(target) > REACH)
                                    continue;
                                unseen++;
                                var path = RicochetPath.find(grid, gunner, target, 2, REACH);
                                if (path == null)
                                    continue;
                                RicochetChecks.checkPath(grid, path, "the way to " + target + " in " + where);
                                assertThat(path.length()).isLessThanOrEqualTo(REACH);
                                banked++;
                                if (path.glances().size() == 2)
                                    twice++;
                                // Flown, it bends where it was found to, and past its target may glance again while it has glances left
                                var flight = RicochetPath.fly(grid, gunner, path.heading(), 2, REACH + 8);
                                int bends = path.glances().size();
                                assertThat(flight.glances().size()).as("the glances flown to %s in %s", target, where).isGreaterThanOrEqualTo(bends);
                                for (int i = 0; i < bends; i++)
                                    assertThat(flight.glances().get(i).at().distanceTo(path.glances().get(i).at())).as("glance %d flown to %s in %s", i, target, where).isLessThan(1.0E-6);
                                var points = flight.points();
                                assertThat(RicochetChecks.distanceToSegment(target, points.get(bends), points.get(bends + 1)))
                                        .as("the leg flown to %s in %s", target, where).isLessThan(1.0E-6);
                            }
                        }
                    }
                }
            }
        }
        System.out.println("Ricochets in " + posts + " posts: " + banked + " of " + unseen + " unseen blocks reached, " + twice + " of them glancing twice");
        assertThat(posts).as("posts among the forts tried").isGreaterThan(3);
        // The ribs are a block wide in every eight, so a player who keeps moving is out of its reach more often than not
        assertThat(banked).as("unseen blocks of the entry galleries reached by a banked round").isGreaterThan(unseen / 20);
        assertThat(twice).as("unseen blocks reached glancing twice").isPositive();
        assertThat(unseen - banked).as("unseen blocks of the entry galleries out of its reach").isGreaterThan(unseen / 2);
    }
}
