package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class UnderwayStashTest
{
    @Test
    void whatWasLeftOpenOrBrokenHoldsNothing()
    {
        for (var prop : new UnderwayProp[] { UnderwayProp.LOCKER_OPEN, UnderwayProp.CRATE_OPEN, UnderwayProp.BROKEN_CRATE, UnderwayProp.SHELVING_EMPTY,
                UnderwayProp.CELL_CASES, UnderwayProp.CELL_RACK, UnderwayProp.BREAKER_CABINET })
            assertThat(UnderwayStash.of(prop)).as(prop.name()).isNull();
    }

    @Test
    void whatLooksShutHoldsALittle()
    {
        for (var prop : new UnderwayProp[] { UnderwayProp.LOCKER, UnderwayProp.FOOTLOCKER, UnderwayProp.CRATE, UnderwayProp.CRATE_STACK, UnderwayProp.FILING_CABINET,
                UnderwayProp.MEDICINE_CABINET, UnderwayProp.TRASH_BIN })
            assertThat(UnderwayStash.of(prop)).as(prop.name()).isNotNull();
    }

    @Test
    void everyStashIsSmallAndHasItsTable()
    {
        for (var stash : UnderwayStash.values())
        {
            assertThat(stash.slots()).as(stash.name()).isIn(5, 9);
            assertThat(Files.exists(Path.of("src/main/resources/data/voidheart/loot_table/chests/" + stash.table() + ".json"))).as(stash.table()).isTrue();
        }
    }
}
