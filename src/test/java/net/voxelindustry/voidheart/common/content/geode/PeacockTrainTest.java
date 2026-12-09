package net.voxelindustry.voidheart.common.content.geode;

import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.geode.GeodeCrystal.AZURIUM;
import static net.voxelindustry.voidheart.common.content.geode.GeodeCrystal.RUBRUM;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PeacockTrainTest
{
    @Test
    void grazingGrowsTheTrainUntilFull()
    {
        var train = new PeacockTrain();
        for (int i = 0; i < PeacockTrain.CAPACITY; i++)
            assertTrue(train.graze(i % 2 == 0 ? AZURIUM : RUBRUM));
        assertTrue(train.isFull());
        assertFalse(train.graze(AZURIUM), "A full train takes no more");
        assertEquals(PeacockTrain.CAPACITY, train.size());
    }

    @Test
    void aBlowOnTheTrainKnocksTheLastGemLoose()
    {
        var train = new PeacockTrain();
        train.graze(AZURIUM);
        train.graze(RUBRUM);
        assertEquals(RUBRUM, train.knockLoose().orElseThrow());
        assertEquals(AZURIUM, train.knockLoose().orElseThrow());
        assertTrue(train.knockLoose().isEmpty(), "A bare train has nothing to lose");
        assertTrue(train.isBare());
    }

    @Test
    void fanningThrowsEveryGemAndLeavesItBare()
    {
        var train = new PeacockTrain();
        train.set(List.of(AZURIUM, RUBRUM, RUBRUM));
        assertEquals(List.of(AZURIUM, RUBRUM, RUBRUM), train.fan());
        assertTrue(train.isBare());
        assertTrue(train.fan().isEmpty());
    }

    @Test
    void itFansFullInSightOrCornered()
    {
        assertTrue(PeacockTrain.shouldFan(PeacockTrain.CAPACITY, false, true));
        assertFalse(PeacockTrain.shouldFan(PeacockTrain.CAPACITY, false, false), "Not at a foe it cannot see");
        assertFalse(PeacockTrain.shouldFan(PeacockTrain.CAPACITY - 1, false, true), "A partial train keeps running");
        assertTrue(PeacockTrain.shouldFan(1, true, true), "Cornered, any gem will do");
        assertFalse(PeacockTrain.shouldFan(0, true, true), "Bare, it has nothing to throw");
    }

    @Test
    void onlyBlowsFromBehindLandOnTheTrain()
    {
        // Facing +z: the train trails toward -z
        assertTrue(PeacockTrain.onTrain(0, -2, 0));
        assertTrue(PeacockTrain.onTrain(1, -2, 0));
        assertFalse(PeacockTrain.onTrain(0, 2, 0), "From the front");
        assertFalse(PeacockTrain.onTrain(2, 0, 0), "From the side");
        // Facing +x (yaw -90): the train trails toward -x
        assertTrue(PeacockTrain.onTrain(-2, 0, -90));
        assertFalse(PeacockTrain.onTrain(2, 0, -90));
    }

    @Test
    void aVolleySpreadsEvenlyAcrossItsArc()
    {
        assertArrayEquals(new double[] { 0 }, PeacockTrain.volleyYaws(1));
        double half = PeacockTrain.VOLLEY_ARC_DEGREES / 2;
        assertArrayEquals(new double[] { -half, 0, half }, PeacockTrain.volleyYaws(3), 1e-9);
        assertEquals(0, PeacockTrain.volleyYaws(0).length);
    }

    @Test
    void theTrainSurvivesBeingPackedForSync()
    {
        var gems = List.of(RUBRUM, AZURIUM, AZURIUM, RUBRUM, RUBRUM);
        assertEquals(gems, PeacockTrain.decode(PeacockTrain.encode(gems)));
        assertEquals(List.of(), PeacockTrain.decode(PeacockTrain.encode(List.of())));
    }
}
