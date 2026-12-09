package net.voxelindustry.voidheart.common.world.dungeon;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates each blueprint's plan once for a test class whose parameterized tests all walk the same blueprints.
 * Tests only read the plans they get, and the class clears its cache when it is done so the plans don't pile up
 * in a test JVM that goes on to run other classes.
 */
final class DungeonPlans
{
    private final Map<DungeonBlueprint, DungeonPlan> plans = new ConcurrentHashMap<>();

    DungeonPlan of(DungeonBlueprint blueprint)
    {
        return plans.computeIfAbsent(blueprint, DungeonPlan::generate);
    }

    void clear()
    {
        plans.clear();
    }
}
