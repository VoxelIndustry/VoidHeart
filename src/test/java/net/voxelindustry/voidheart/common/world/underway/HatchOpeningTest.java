package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.HatchOpening.Change;
import net.voxelindustry.voidheart.common.world.underway.HatchOpening.Part;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class HatchOpeningTest
{
    private static final long SEED = 1234L;
    private static final int RANGE = 6;
    private static final int LEAVES = 6;

    @Test
    void leavesDrawBackFromTheMiddleAndLeaveTheCoaming()
    {
        var fort = UnderwayPlans.fort(SEED, new DistrictPos(0, 0));
        var gone = new HashSet<Change>();
        for (int stage = 0; stage < HatchOpening.STAGES; stage++)
        {
            for (var change : HatchOpening.retreat(fort, stage))
            {
                assertThat(change.part()).isEqualTo(Part.AIR);
                assertThat(Math.abs(change.x() - fort.hatchX() - 3.5)).isEqualTo(stage + 0.5);
                assertThat(change.z() - fort.hatchZ()).isBetween(1, LEAVES);
                assertThat(change.y()).isBetween(0, UnderwayLevels.HATCH_FLOOR);
                assertThat(gone.add(change)).isTrue();
            }
        }
        assertThat(gone).hasSize(LEAVES * LEAVES * 2);
    }

    @Test
    void stairsCarryOnFromTheShaftToTheFloor()
    {
        var canvas = new UnderwayCanvas(StairShaft.SIZE, StairShaft.SIZE);
        for (int z = -RANGE; z <= RANGE; z++)
        {
            for (int x = -RANGE; x <= RANGE; x++)
            {
                if (Ateliers.at(SEED, new DistrictPos(x, z)) != null)
                    continue;
                var fort = UnderwayPlans.fort(SEED, new DistrictPos(x, z));
                canvas.reset(fort.hatchX(), fort.hatchZ());
                UnderwayPlans.paint(SEED, canvas);
                var changes = HatchOpening.stairs(fort);

                // The flight comes up two lanes wide, the inner one over the cage's side, and leads onto the landing in the outer
                var lowers = steps(changes, 0);
                var uppers = steps(changes, UnderwayLevels.HATCH_FLOOR);
                assertThat(lowers).hasSize(2);
                assertThat(uppers).hasSize(2);
                var landing = only(changes, Part.LANDING, UnderwayLevels.HATCH_FLOOR);
                int climb = lowers.get(0).climb();
                int dx = Compass.dx(climb);
                int dz = Compass.dz(climb);
                assertThat(Math.abs(lowers.get(0).x() - lowers.get(1).x()) + Math.abs(lowers.get(0).z() - lowers.get(1).z())).isEqualTo(1);
                for (var lower : lowers)
                {
                    assertThat(lower.climb()).isEqualTo(climb);
                    var behind = new Change(lower.x() - dx, UnderwayLevels.TOP_Y, lower.z() - dz, Part.STEP, climb);
                    assertThat(changes.contains(behind) || canvas.get(behind.x(), behind.y(), behind.z()) == UnderwayMaterial.stairs(climb)).as("the step under %s", lower).isTrue();
                    assertThat(uppers).contains(new Change(lower.x() + dx, UnderwayLevels.HATCH_FLOOR, lower.z() + dz, Part.STEP, climb));
                }
                assertThat(uppers.stream().filter(upper -> landing.equals(new Change(upper.x() + dx, UnderwayLevels.HATCH_FLOOR, upper.z() + dz, Part.LANDING, 0)))).hasSize(1);

                var caps = changes.stream().filter(change -> change.part() == Part.CAP).toList();
                assertThat(caps).hasSize(4).allSatisfy(cap -> assertThat(canvas.get(cap.x(), cap.y(), cap.z())).isEqualTo(UnderwayMaterial.AIR));
                assertThat(changes).allSatisfy(change ->
                {
                    assertThat(change.x() - fort.hatchX()).isBetween(1, LEAVES);
                    assertThat(change.z() - fort.hatchZ()).isBetween(1, LEAVES);
                });
            }
        }
    }

    /**
     * Once the hatch is open every step of its shaft has room over it, none of it under the coaming that stays: three blocks over a step with
     * a higher one after it, two over one leading onto a landing.
     */
    @Test
    void everyStepOfTheHatchShaftHasHeadroomOnceOpen()
    {
        var canvas = new UnderwayCanvas(StairShaft.SIZE, StairShaft.SIZE);
        for (int z = -RANGE; z <= RANGE; z++)
        {
            for (int x = -RANGE; x <= RANGE; x++)
            {
                if (Ateliers.at(SEED, new DistrictPos(x, z)) != null)
                    continue;
                var fort = UnderwayPlans.fort(SEED, new DistrictPos(x, z));
                canvas.reset(fort.hatchX(), fort.hatchZ());
                UnderwayPlans.paint(SEED, canvas);
                var laid = new HashSet<java.util.List<Integer>>();
                for (var change : HatchOpening.stairs(fort))
                    laid.add(java.util.List.of(change.x(), change.y(), change.z()));
                for (int y = UnderwayLevels.TOP_Y - 8; y <= UnderwayLevels.TOP_Y; y++)
                {
                    for (int sz = fort.hatchZ(); sz < fort.hatchZ() + StairShaft.SIZE; sz++)
                    {
                        for (int sx = fort.hatchX(); sx < fort.hatchX() + StairShaft.SIZE; sx++)
                        {
                            var material = canvas.get(sx, y, sz);
                            if (!material.name().startsWith("STAIRS"))
                                continue;
                            int climb = material.ordinal() - UnderwayMaterial.STAIRS_NORTH.ordinal();
                            int nx = sx + Compass.dx(climb), nz = sz + Compass.dz(climb);
                            boolean higher = canvas.get(nx, y + 1, nz) == UnderwayMaterial.stairs(climb) || laid.contains(java.util.List.of(nx, y + 1, nz));
                            for (int up = 1; up <= (higher ? 3 : 2); up++)
                            {
                                int over = y + up;
                                boolean clear = over <= UnderwayLevels.TOP_Y ? canvas.get(sx, over, sz).isOpen()
                                        : over > UnderwayLevels.HATCH_FLOOR || sx - fort.hatchX() >= 1 && sx - fort.hatchX() <= LEAVES
                                          && sz - fort.hatchZ() >= 1 && sz - fort.hatchZ() <= LEAVES && !laid.contains(java.util.List.of(sx, over, sz));
                                assertThat(clear).as("%s over the step at %s %s %s of %s", up, sx, y, sz, fort.pos()).isTrue();
                            }
                        }
                    }
                }
            }
        }
    }

    /** A Void Armor's frame, two blocks wide and crouching under two, climbs from the shaft's foot out onto the district's floor once the hatch is open. */
    @Test
    void aFrameClimbsOutOfTheOpenHatch()
    {
        for (int z = -RANGE; z <= RANGE; z++)
        {
            for (int x = -RANGE; x <= RANGE; x++)
            {
                var pos = new DistrictPos(x, z);
                if (Ateliers.at(SEED, pos) != null)
                    continue;
                var fort = UnderwayPlans.fort(SEED, pos);
                var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                canvas.reset(pos.originX(), pos.originZ());
                UnderwayPlans.paint(SEED, canvas);
                var opened = new java.util.HashMap<java.util.List<Integer>, UnderwayMaterial>();
                for (int stage = 0; stage < HatchOpening.STAGES; stage++)
                {
                    for (var change : HatchOpening.retreat(fort, stage))
                        opened.put(java.util.List.of(change.x(), change.y(), change.z()), UnderwayMaterial.AIR);
                }
                for (var change : HatchOpening.stairs(fort))
                {
                    var material = switch (change.part())
                    {
                        case AIR -> UnderwayMaterial.AIR;
                        case STEP -> UnderwayMaterial.stairs(change.climb());
                        case LANDING, CAP -> UnderwayMaterial.GRATING;
                    };
                    opened.put(java.util.List.of(change.x(), change.y(), change.z()), material);
                }
                var space = new FrameWalker.Space()
                {
                    @Override
                    public UnderwayMaterial get(int sx, int sy, int sz)
                    {
                        var laid = opened.get(java.util.List.of(sx, sy, sz));
                        if (laid != null)
                            return laid;
                        if (sy <= UnderwayLevels.TOP_Y)
                            return canvas.get(sx, sy, sz);
                        boolean inside = sx >= pos.originX() && sx < pos.originX() + DistrictPos.PITCH && sz >= pos.originZ() && sz < pos.originZ() + DistrictPos.PITCH;
                        return sy > UnderwayLevels.HATCH_FLOOR && inside ? UnderwayMaterial.AIR : UnderwayMaterial.ROCK;
                    }

                    @Override
                    public UnderwayProp propAt(int sx, int sy, int sz)
                    {
                        return opened.containsKey(java.util.List.of(sx, sy, sz)) ? null : canvas.propAt(sx, sy, sz);
                    }
                };
                var frame = fort.frame();
                var armour = new FrameWalker(space, frame.x(fort.footAlong(), fort.footAcross()), UnderwayLevels.ENTRY_FLOOR + 1, frame.z(fort.footAlong(), fort.footAcross()));
                boolean out = false;
                for (int side = 0; side < StairShaft.SIZE && !out; side++)
                {
                    out = armour.reaches(fort.hatchX() - 1, UnderwayLevels.HATCH_FLOOR + 1, fort.hatchZ() + side)
                          || armour.reaches(fort.hatchX() + StairShaft.SIZE, UnderwayLevels.HATCH_FLOOR + 1, fort.hatchZ() + side)
                          || armour.reaches(fort.hatchX() + side, UnderwayLevels.HATCH_FLOOR + 1, fort.hatchZ() - 1)
                          || armour.reaches(fort.hatchX() + side, UnderwayLevels.HATCH_FLOOR + 1, fort.hatchZ() + StairShaft.SIZE);
                }
                assertThat(out).as("a frame out of the hatch over %s", pos).isTrue();
            }
        }
    }

    private static java.util.List<Change> steps(java.util.List<Change> changes, int y)
    {
        return changes.stream().filter(change -> change.part() == Part.STEP && change.y() == y).toList();
    }

    private static Change only(java.util.List<Change> changes, Part part, int y)
    {
        var found = changes.stream().filter(change -> change.part() == part && change.y() == y).toList();
        assertThat(found).hasSize(1);
        return found.get(0);
    }
}
