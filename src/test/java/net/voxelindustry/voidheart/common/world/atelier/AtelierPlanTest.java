package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static org.assertj.core.api.Assertions.assertThat;

class AtelierPlanTest
{
    private final AtelierPlan plan = AtelierPlan.get();

    @Test
    void fitsUnderADistrictInTheUnderway()
    {
        assertThat(WIDTH).isLessThanOrEqualTo(DistrictPos.SIZE);
        assertThat(LENGTH).isLessThanOrEqualTo(DistrictPos.SIZE);
        assertThat(HEIGHT).isEqualTo(UnderwayLevels.HEIGHT);
        assertThat(UnderwayLevels.MIN_Y + FOUNDRY_FLOOR).isEqualTo(-59);
        assertThat(UnderwayLevels.MIN_Y + GALLERY_FLOOR).isEqualTo(UnderwayLevels.PLATFORM_FLOOR);
        assertThat(UnderwayLevels.MIN_Y + OBSERVATORY_FLOOR).isEqualTo(-33);
    }

    @Test
    void sealedAllRoundButForTheMouth()
    {
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                {
                    boolean face = x == 0 || z == 0 || y == 0 || x == WIDTH - 1 || z == LENGTH - 1 || y == HEIGHT - 1;
                    if (!face)
                        continue;
                    boolean mouth = z == LENGTH - 1 && x >= MOUTH_X0 && x <= MOUTH_X1 && y > GALLERY_FLOOR && y <= GALLERY_FLOOR + MOUTH_HEIGHT;
                    assertThat(plan.material(x, y, z) == AtelierMaterial.AIR).as("open at %d %d %d", x, y, z).isEqualTo(mouth);
                }
    }

    @Test
    void theStarChartIs45AcrossUnderOpenAir()
    {
        int across = 0;
        for (int x = 0; x < WIDTH; x++)
        {
            if (plan.material(x, FOUNDRY_FLOOR, CENTRE_Z) == AtelierMaterial.STAR_FLOOR)
                across++;
        }
        assertThat(across).isEqualTo(45);
        assertThat(plan.material(CENTRE_X, FOUNDRY_FLOOR - 1, CENTRE_Z)).isEqualTo(AtelierMaterial.STEAM_BED);
        for (int y = FOUNDRY_FLOOR + 1; y <= CROWN_Y; y++)
            assertThat(plan.material(CENTRE_X, y, CENTRE_Z)).as("air at %d", y).isEqualTo(AtelierMaterial.AIR);
        assertThat(plan.material(CENTRE_X, ORRERY_Y, CENTRE_Z)).isEqualTo(AtelierMaterial.ORRERY_ANCHOR);
        assertThat(CROWN_Y - FOUNDRY_FLOOR).isGreaterThanOrEqualTo(50);
        assertThat(plan.material(MESS_X, MESS_Y - 1, MESS_Z)).isEqualTo(AtelierMaterial.STAR_FLOOR);
    }

    @Test
    void theBalconyLooksDownTwelveBlocksOverARailing()
    {
        int railing = 0;
        for (int x = CENTRE_X; x < WIDTH; x++)
        {
            if (plan.material(x, GALLERY_FLOOR + 1, CENTRE_Z + 3) == AtelierMaterial.RAILING)
                railing++;
        }
        assertThat(railing).isEqualTo(1);
        assertThat(GALLERY_FLOOR - FOUNDRY_FLOOR).isEqualTo(12);
        assertThat(plan.onGrilleLine(CENTRE_X + 23, GALLERY_FLOOR + 1, CENTRE_Z + 3)).isTrue();
    }

    @Test
    void doorIsNineSquareWithItsLockFacingTheForecourt()
    {
        int tubes = 0;
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                    if (plan.material(x, y, z) == AtelierMaterial.DOOR)
                    {
                        tubes++;
                        assertThat(z).isEqualTo(DOOR_Z);
                    }
        assertThat(tubes).isEqualTo(81);
        assertThat(plan.material(LOCK_X, LOCK_Y, LOCK_Z)).isEqualTo(AtelierMaterial.LOCK);
        assertThat(plan.material(LOCK_X, LOCK_Y, LOCK_Z + 1)).isEqualTo(AtelierMaterial.AIR);
        assertThat(LOCK_X).isGreaterThan(DOOR_X1);
    }

    @Test
    void everyGateIsShutTubesAcrossAPassage()
    {
        assertThat(plan.gates()).hasSize(4);
        assertThat(plan.gates()).filteredOn(Gate::lockdown).hasSize(3);
        for (var gate : plan.gates())
        {
            for (int y = gate.y0(); y <= gate.y1(); y++)
                for (int z = gate.z0(); z <= gate.z1(); z++)
                    for (int x = gate.x0(); x <= gate.x1(); x++)
                        assertThat(plan.material(x, y, z)).isEqualTo(AtelierMaterial.TUBE_GATE);
            assertThat(gate.y0()).isEqualTo(FOUNDRY_FLOOR + 1);
        }
    }

    /**
     * With its gates and grilles shut no one leaves the hall, not even flying: from over the star chart, through every open block up to the dome,
     * nothing but the hall and the Grand Stair behind its gate is reached. With them open, the same way reaches the door.
     */
    @Test
    void lockdownShutsTheHallToFlyersToo()
    {
        var leaks = new java.util.TreeMap<String, String>();
        for (int[] at : flownThroughFromTheHall(true))
            for (var room : plan.rooms())
                if (room.kind() != AtelierRoomKind.ORRERY_HALL && room.kind() != AtelierRoomKind.GRAND_STAIR && room.contains(at[0], at[1], at[2]))
                    leaks.putIfAbsent(room.kind().name(), at[0] + " " + at[1] + " " + at[2]);
        assertThat(leaks).as("rooms flown into from the shut hall, and where first").isEmpty();
        assertThat(flownThroughFromTheHall(false).stream().anyMatch(at -> at[0] == ENTRY_X && at[1] == ENTRY_Y && at[2] == 100)).isTrue();
    }

    /** Over the railing nothing holds a grille up, so none stands there while the one under it doesn't. */
    @Test
    void railingGrillesRiseFromTheRail()
    {
        var steps = new java.util.HashMap<String, Integer>();
        for (var grille : plan.grilles())
            if (grille.front() == ON_RAILING)
                steps.put(grille.x() + " " + grille.y() + " " + grille.z(), grille.step());
        assertThat(steps).isNotEmpty();
        for (var grille : plan.grilles())
            if (grille.front() == ON_RAILING && !plan.onGrilleLine(grille.x(), grille.y() - 1, grille.z()))
                assertThat(steps.getOrDefault(grille.x() + " " + (grille.y() - 1) + " " + grille.z(), Integer.MAX_VALUE)).isLessThan(grille.step());
    }

    /** Every way out is grilled from side to side and from its head to its foot, and its grilles end in one last step. */
    @Test
    void waysOutAreShutWhole()
    {
        assertThat(plan.ways()).hasSize(7);
        for (var way : plan.ways())
        {
            int last = 0;
            for (int y = way.y0(); y <= way.y1(); y++)
                for (int z = way.z0(); z <= way.z1(); z++)
                    for (int x = way.x0(); x <= way.x1(); x++)
                    {
                        int cx = x, cy = y, cz = z;
                        assertThat(plan.material(x, y, z)).as("%d %d %d", x, y, z).isEqualTo(AtelierMaterial.AIR);
                        assertThat(plan.prop(x, y, z)).as("prop at %d %d %d", x, y, z).isEqualTo(NO_PROP);
                        var grille = plan.grilles().stream().filter(at -> at.x() == cx && at.y() == cy && at.z() == cz).findFirst();
                        assertThat(grille).isPresent();
                        last = Math.max(last, grille.get().step());
                    }
            assertThat(last).isEqualTo(GRILLE_STEPS - 1);
        }
    }

    private java.util.List<int[]> flownThroughFromTheHall(boolean shut)
    {
        var closed = new java.util.HashSet<Long>();
        if (shut)
            for (var grille : plan.grilles())
                if (grille.front() != ON_RAILING)
                    closed.add(key(grille.x(), grille.y(), grille.z()));
        var seen = new java.util.HashSet<Long>();
        var reached = new java.util.ArrayList<int[]>();
        var next = new java.util.ArrayDeque<int[]>();
        next.add(new int[] { CENTRE_X, FOUNDRY_FLOOR + 10, CENTRE_Z + 12 });
        while (!next.isEmpty())
        {
            int[] at = next.poll();
            int x = at[0], y = at[1], z = at[2];
            if (x < 0 || y < 0 || z < 0 || x >= WIDTH || y >= HEIGHT || z >= LENGTH || closed.contains(key(x, y, z)) || !seen.add(key(x, y, z)))
                continue;
            var material = plan.material(x, y, z);
            boolean gate = material == AtelierMaterial.TUBE_GATE && !shut;
            if (material != AtelierMaterial.AIR && !material.isStairs() && !gate)
                continue;
            reached.add(at);
            for (int[] step : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } })
                next.add(new int[] { x + step[0], y + step[1], z + step[2] });
        }
        return reached;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) y * LENGTH + z) * WIDTH + x;
    }

    /** Every gate looks into the hall, and its lattice is held from one of its own blocks. */
    @Test
    void gatesLookIntoTheHall()
    {
        for (var gate : plan.gates())
        {
            assertThat(gate.contains(gate.masterX(), gate.y0(), gate.masterZ())).isTrue();
            assertThat(onStarFloor(gate.x0() + Compass.dx(gate.front()), gate.z0() + Compass.dz(gate.front()))).isTrue();
        }
        assertThat(plan.material(DOOR_MASTER_X, DOOR_Y0, DOOR_Z)).isEqualTo(AtelierMaterial.DOOR);
        assertThat(plan.material(DOOR_MASTER_X + 1, DOOR_Y0, DOOR_Z)).isNotEqualTo(AtelierMaterial.DOOR);
    }

    /** Once the door is open, every room is reached on foot from the forecourt, the vault and the study too while the gates stand open. */
    @Test
    void everyRoomIsReachedOnFootOnceTheDoorIsOpen()
    {
        var walker = new AtelierWalker(plan, ENTRY_X, ENTRY_Y, ENTRY_Z, true, true);
        for (var room : plan.rooms())
            assertThat(walker.reachesAny(room::contains)).as("reaches the %s", room.kind()).isTrue();
        assertThat(walker.reaches(REWARD_X, REWARD_Y, REWARD_Z + 1)).isTrue();
        assertThat(walker.reaches(DIARY_X, DIARY_Y, DIARY_Z)).isTrue();
        assertThat(walker.reaches(MESS_X + 6, MESS_Y, MESS_Z)).isTrue();
    }

    /**
     * Back up from the star chart to the door, the study and every room, walking: each rise is a stair with three blocks of air over its tread,
     * so a flight neither ends in a full block to jump nor bumps a head under a ceiling. Walking down alone shows neither.
     */
    @Test
    void everyRoomIsClimbedBackToOnStairs()
    {
        var walker = new AtelierWalker(plan, MESS_X + 6, MESS_Y, MESS_Z, true, true, true);
        assertThat(walker.reaches(ENTRY_X, ENTRY_Y, ENTRY_Z)).isTrue();
        assertThat(walker.reaches(DIARY_X, DIARY_Y, DIARY_Z)).isTrue();
        for (var room : plan.rooms())
            assertThat(walker.reachesAny(room::contains)).as("climbs back to the %s", room.kind()).isTrue();
    }

    /** With its gate shut the Grand Stair's landing is only left up its flights, which must be walked to the balcony without a jump. */
    @Test
    void theGrandStairIsClimbedWithoutAJump()
    {
        var walker = new AtelierWalker(plan, CENTRE_X, FOUNDRY_FLOOR + 1, 83, true, false, true);
        assertThat(walker.reaches(CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 26)).isTrue();
    }

    @Test
    void theShutDoorKeepsEveryoneInTheForecourt()
    {
        var walker = new AtelierWalker(plan, ENTRY_X, ENTRY_Y, ENTRY_Z, false, true);
        assertThat(walker.reachesOnly((x, y, z) -> z > DOOR_Z)).isTrue();
    }

    /** At lockdown nobody leaves the star chart, and nobody reaches it from the balcony or the factory. */
    @Test
    void lockdownSealsTheStarChart()
    {
        var inside = new AtelierWalker(plan, MESS_X + 6, MESS_Y, MESS_Z, true, false);
        assertThat(inside.reachesOnly((x, y, z) -> fromCentre(x, z) <= ARENA_RADIUS + 1 && y <= FOUNDRY_FLOOR + 3)).isTrue();

        var outside = new AtelierWalker(plan, ENTRY_X, ENTRY_Y, ENTRY_Z, true, false);
        assertThat(outside.reachesAny((x, y, z) -> onStarFloor(x, z) && y == FOUNDRY_FLOOR + 1)).isFalse();
        assertThat(outside.reaches(REWARD_X, REWARD_Y, REWARD_Z)).isFalse();
    }

    /** The study is only reached up the vault's spiral stair, so the diary waits until the Mess has fallen. */
    @Test
    void theStudyIsReachedOnlyThroughTheVault()
    {
        var walker = new AtelierWalker(plan, ENTRY_X, ENTRY_Y, ENTRY_Z, true, false);
        assertThat(walker.reaches(DIARY_X, DIARY_Y, DIARY_Z)).isFalse();
        var room = plan.room(AtelierRoomKind.CALCULATING_ENGINE);
        assertThat(walker.reaches(room.centreX(), room.floorY() + 1, room.centreZ())).isTrue();
    }

    /** The garden is only reached through the study, so it waits with the diary; its four beds are soil, and about two in three places on them bloom. */
    @Test
    void theGardenIsReachedThroughTheStudyAndItsBedsBloom()
    {
        var garden = plan.room(AtelierRoomKind.GARDEN);
        var beforeTheFall = new AtelierWalker(plan, ENTRY_X, ENTRY_Y, ENTRY_Z, true, false);
        assertThat(beforeTheFall.reachesAny(garden::contains)).isFalse();
        var study = plan.room(AtelierRoomKind.STUDY);
        var fromTheStudy = new AtelierWalker(plan, DIARY_X, DIARY_Y, DIARY_Z, true, false);
        assertThat(fromTheStudy.reaches(garden.centreX() - 1, garden.floorY() + 1, garden.z0())).isTrue();
        assertThat(study.floorY()).isEqualTo(garden.floorY());

        int soil = 0, blooming = 0;
        for (int z = garden.z0(); z <= garden.z1(); z++)
        {
            for (int x = garden.x0(); x <= garden.x1(); x++)
            {
                if (plan.material(x, garden.floorY(), z) != AtelierMaterial.SOIL)
                    continue;
                soil++;
                assertThat(plan.isFree(x, garden.floorY() + 1, z)).as("bed at %d %d is clear", x, z).isTrue();
                if (blooms(x, z))
                    blooming++;
            }
        }
        assertThat(soil).isEqualTo(64);
        assertThat(blooming).isBetween(soil / 2, soil * 5 / 6);
    }

    @Test
    void theGrandStairLeadsFromTheBalconyToTheFloor()
    {
        var stair = plan.gates().stream().filter(gate -> gate.alongX() && gate.lockdown()).findFirst().orElseThrow();
        assertThat(stair.z0()).isGreaterThan(CENTRE_Z);
        assertThat(onStarFloor(stair.x0() + 1, stair.z0() - 1)).isTrue();
        // Only the stair's own gate open, so no way round through a bay reaches the floor
        var walker = new AtelierWalker(plan, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 26, true, stair::contains, true);
        assertThat(walker.reaches(MESS_X + 6, MESS_Y, MESS_Z)).isTrue();
    }

    @Test
    void coverStandsOnTheStarChart()
    {
        int plinths = 0;
        for (int z = 0; z < LENGTH; z++)
            for (int x = 0; x < WIDTH; x++)
                if (plan.material(x, FOUNDRY_FLOOR + 1, z) == AtelierMaterial.PLINTH)
                {
                    plinths++;
                    assertThat(onStarFloor(x, z)).isTrue();
                }
        assertThat(plinths).isEqualTo(4 * 9);
    }

    /** The window over the vault's reward opens nothing: stone behind it, the vault before it and no prop on it or in front of it. */
    @Test
    void theVaultsWindowIsSetIntoItsBackWall()
    {
        var window = AtelierPlan.WINDOW_GLASS;
        window.forEach((x, y, z, tile) ->
        {
            assertThat(plan.material(x, y, z)).as("%d %d %d", x, y, z).isEqualTo(AtelierMaterial.WINDOW);
            assertThat(plan.material(x, y, z - 1)).as("behind %d %d %d", x, y, z).isEqualTo(AtelierMaterial.WINDOW_HOLLOW);
            assertThat(plan.material(x, y, z - 2)).as("behind the hollow at %d %d %d", x, y, z).isEqualTo(AtelierMaterial.ASHLAR);
            assertThat(plan.material(x, y, z + 1)).as("before %d %d %d", x, y, z).isEqualTo(AtelierMaterial.AIR);
            assertThat(plan.prop(x, y, z + 1)).as("prop before %d %d %d", x, y, z).isEqualTo(AtelierPlan.NO_PROP);
        });
    }
}
