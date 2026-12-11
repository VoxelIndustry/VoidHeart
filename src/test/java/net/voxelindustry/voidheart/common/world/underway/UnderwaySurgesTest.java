package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The bays a flooded fort's water still holds: only flooded forts have them, at least one each and about a quarter of the bays that could be, each full of water to its vault behind a surge
 * door facing its gallery, with no unit posted in it, never the bay of its level's breaker cabinet, and its surge with room to run along the gallery the way it sweeps.
 */
class UnderwaySurgesTest
{
    private static final long[] SEEDS = { 1L, 1234L, -987654321L, 77L };
    private static final int RANGE = 4;
    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DZ = { -1, 0, 1, 0 };
    private static final EnumSet<UnderwayRoomKind> NEVER = EnumSet.of(UnderwayRoomKind.TEMPLE, UnderwayRoomKind.CAVED_IN, UnderwayRoomKind.BREACH, UnderwayRoomKind.ARMOURY,
            UnderwayRoomKind.STORES, UnderwayRoomKind.COMMAND_POST, UnderwayRoomKind.ARCHIVE, UnderwayRoomKind.LABORATORY);

    @Test
    void floodedFortsHoldSomeOfTheirBaysBehindSurgeDoors()
    {
        int flooded = 0;
        int held = 0;
        int bays = 0;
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
                    String where = fort.node() + " " + fort.ruin() + " under " + pos + " of seed " + seed;
                    if (fort.ruin() != UnderwayRuin.FLOODED)
                    {
                        assertThat(fort.surges()).as("surges in the %s", where).isEmpty();
                        continue;
                    }
                    flooded++;
                    assertThat(fort.surges()).as("held bays in the %s", where).isNotEmpty();
                    held += fort.surges().size();
                    bays += (int) fort.rooms().stream().filter(room -> room.kind().bayWidth() > 0 && room.floorY() == UnderwayLevels.LIVING_FLOOR).count();

                    var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                    canvas.reset(fort.pos().originX(), fort.pos().originZ());
                    UnderwayPlans.paint(seed, canvas);
                    var frame = fort.frame();
                    for (var surge : fort.surges())
                        check(fort, surge, canvas, frame, where);
                }
            }
        }
        System.out.printf("%d flooded forts hold %d of %d bays (%.0f%%)%n", flooded, held, bays, 100.0 * held / bays);
        assertThat(flooded).as("flooded forts among those tried").isGreaterThan(5);
        assertThat(held / (double) bays).isBetween(0.1, 0.4);
    }

    private static void check(UnderwayFort fort, UnderwaySurge surge, UnderwayCanvas canvas, UnderwayFrame frame, String where)
    {
        var bay = surge.bay();
        assertThat(bay.kind()).as("a held bay of the %s", where).isNotIn(NEVER);
        assertThat(fort.cabinet(UnderwaySection.LIVING)).as("the living level's cabinet, in a held bay of the %s", where)
                .matches(cabinet -> cabinet == null || !surge.holds(cabinet.along(), cabinet.y(), cabinet.across()));
        assertThat(fort.units()).as("units in a held bay of the %s", where).noneMatch(unit -> surge.holds(unit.along(), unit.y(), unit.across()));
        assertThat(fort.waves()).as("waves posted in a held bay of the %s", where)
                .allSatisfy(wave -> assertThat(wave.units()).noneMatch(unit -> surge.holds(unit.along(), unit.y(), unit.across())));

        for (int along = bay.a0(); along <= bay.a1(); along++)
        {
            for (int across = bay.c0(); across <= bay.c1(); across++)
            {
                int x = frame.x(along, across);
                int z = frame.z(along, across);
                for (int y = bay.floorY() + 1; y <= bay.floorY() + bay.height(); y++)
                {
                    var material = canvas.get(x, y, z);
                    assertThat(material == UnderwayMaterial.AIR && canvas.propAt(x, y, z) == null).as("air left at %d %d %d in a held bay of the %s", x, y, z, where).isFalse();
                }
            }
        }

        int facing = frame.compass(surge.faceAlong(), surge.faceAcross());
        int sweep = frame.compass(surge.sweepAlong(), surge.sweepAcross());
        assertThat(sweep % 2).as("a surge sweeping along its gallery, of the %s", where).isNotEqualTo(facing % 2);
        for (int leaf = 0; leaf < UnderwaySurge.LEAVES; leaf++)
        {
            int x = frame.x(surge.leafAlong(leaf), surge.leafAcross(leaf));
            int z = frame.z(surge.leafAlong(leaf), surge.leafAcross(leaf));
            for (int y = UnderwayLevels.LIVING_FLOOR + 1; y <= UnderwayLevels.LIVING_FLOOR + FortBuilder.DOOR_HEIGHT; y++)
            {
                assertThat(canvas.get(x, y, z)).as("the door at %d %d %d of the %s", x, y, z, where).isEqualTo(UnderwayMaterial.SURGE_DOOR);
                assertThat(canvas.propFacing(x, y, z)).as("the way the door at %d %d %d faces, of the %s", x, y, z, where).isEqualTo(facing);
                assertThat(canvas.surgeSweepsClockwise(x, y, z)).isEqualTo(sweep == (facing + 1) % 4);
                assertThat(canvas.get(x - DX[facing], y, z - DZ[facing])).as("the bay behind the door at %d %d %d of the %s", x, y, z, where)
                        .isIn(UnderwayMaterial.WATER, UnderwayMaterial.AIR, UnderwayMaterial.LOCKER, UnderwayMaterial.CRATE);
                assertThat(canvas.get(x + DX[facing], y, z + DZ[facing]).isOpen()).as("the gallery before the door at %d %d %d of the %s", x, y, z, where).isTrue();
            }
        }
        // The gallery runs on past the door the way the surge sweeps
        int ahead = surge.leafAlong(UnderwaySurge.LEAVES - 1) + surge.faceAlong() + surge.sweepAlong() * 2;
        int aheadAcross = surge.leafAcross(UnderwaySurge.LEAVES - 1) + surge.faceAcross() + surge.sweepAcross() * 2;
        assertThat(canvas.get(frame.x(ahead, aheadAcross), UnderwayLevels.LIVING_FLOOR + 1, frame.z(ahead, aheadAcross)).isOpen()
                || canvas.propAt(frame.x(ahead, aheadAcross), UnderwayLevels.LIVING_FLOOR + 1, frame.z(ahead, aheadAcross)) != null)
                .as("room for the surge to run past the door of %s in the %s", bay, where).isTrue();
    }
}
