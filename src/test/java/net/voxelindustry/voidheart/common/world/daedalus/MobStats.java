package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.Map;

import static java.util.Map.entry;

/** What the guard tests weigh the dungeons', the Daedalus's and the Underway's mobs by. */
public final class MobStats
{
    /**
     * Base health and blow of every mob either can hold, from their {@code createAttributes}: keep them in step. A barnacle counts at its middle
     * stage, and a Stalking Wraith by the creeping blow it lands most, not its rush.
     */
    public static final Map<String, double[]> ALL = Map.ofEntries(
            entry("VOID_SKELETON", new double[] { 26, 6 }),
            entry("VOID_GHOUL", new double[] { 34, 7 }),
            entry("WRAITH", new double[] { 30, 6 }),
            entry("WRAITH_SCARAB", new double[] { 14, 4 }),
            entry("WRAITH_BEAST", new double[] { 70, 16 }),
            entry("CRAB_SMALL", new double[] { 8, 3 }),
            entry("CRAB_MEDIUM", new double[] { 22, 5 }),
            entry("CRAB_LARGE", new double[] { 50, 9 }),
            entry("BARNACLE", new double[] { 16, 4 }),
            entry("FALLEN_NOVICE", new double[] { 20, 5 }),
            entry("FALLEN_ADEPT", new double[] { 44, 9 }),
            entry("FALLEN_ELDER", new double[] { 80, 8 }),
            entry("EYE_MAW", new double[] { 10, 5 }),
            entry("ARCANE_EYE", new double[] { 24, 6 }),
            entry("LARGE_EYE_MAW", new double[] { 60, 0 }),
            entry("MARIONETTE_SOLDIER", new double[] { 40, 7 }),
            entry("MARIONETTE_DANCER", new double[] { 20, 5 }),
            entry("MARIONETTE_JESTER", new double[] { 24, 6 }),
            entry("SENTINEL_STATUE", new double[] { 40, 7 }),
            entry("STALKING_WRAITH", new double[] { 100, 28 }),
            entry("FALLEN_BISHOP", new double[] { 120, 16 }),
            entry("MALIGNANT_BOULDER", new double[] { 240, 20 }),
            entry("LEGIONARY", new double[] { 70, 18 }),
            entry("CENTURION", new double[] { 150, 16 }),
            entry("KERNACIAN_DRAGOON", new double[] { 400, 12 }),
            // The armillary themes' head mobs, one to a bubble
            entry("FOREMAN", new double[] { 140, 8 }),
            entry("SENESCHAL", new double[] { 110, 9 }),
            entry("AUROCHS", new double[] { 130, 8 }),
            entry("PENITENT", new double[] { 100, 6 }),
            entry("SANDCLAD", new double[] { 110, 9 }),
            entry("PEACOCK", new double[] { 80, 5 }),
            entry("UNDERSTUDY", new double[] { 100, 4 }),
            entry("CANTOR", new double[] { 100, 3 }),
            entry("UNDERTOW", new double[] { 90, 4 }),
            entry("CAP_MOTHER", new double[] { 120, 9 }),
            // A colony is six to ten bells of 14 health, each stinging for 2
            entry("COLONY", new double[] { 112, 2 }),
            entry("LAMMERGEIER", new double[] { 90, 4 }),
            entry("INGROWN", new double[] { 230, 14 }),
            entry("CONDUCTOR", new double[] { 210, 14 }),
            entry("CRIER", new double[] { 200, 14 }),
            entry("DIVER", new double[] { 240, 14 }),
            entry("REGISTRAR", new double[] { 220, 14 }),
            entry("PENDULUM", new double[] { 260, 16 }));

    private MobStats()
    {
    }
}
