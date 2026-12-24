package net.voxelindustry.voidheart.common.content.glebe;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class CellTempersTest
{
    private static final long HERE = ChunkPos.pack(-1, 2);

    private static long at(int x, int y, int z)
    {
        return BlockPos.asLong(x, y, z);
    }

    @Test
    void aChunkTellsItsOwnCellsAlone()
    {
        var ledger = new CellTempers.Ledger();
        ledger.note(at(-1, -60, 32), Allele.THORNED);
        ledger.note(at(-16, 300, 47), Allele.HUNGRY);
        ledger.note(at(0, -60, 32), Allele.SNARING);
        var shown = ledger.shown(HERE);
        assertThat(shown.at()).hasSize(2);
        assertThat(shown.temper(-1, -60, 32)).isSameAs(Allele.THORNED);
        assertThat(shown.temper(-16, 300, 47)).isSameAs(Allele.HUNGRY);
        assertThat(shown.temper(-2, -60, 32)).isNull();
        for (int key : shown.at().keySet())
            assertThat(CellTempers.height(key)).isIn(-60, 300);
    }

    @Test
    void onlyWhatChangesIsTold()
    {
        var ledger = new CellTempers.Ledger();
        ledger.note(at(-1, 64, 32), Allele.INERT);
        ledger.note(at(-1, 64, 32), null);
        assertThat(ledger.waiting()).isFalse();
        assertThat(ledger.shown(HERE)).isNull();
        ledger.note(at(-1, 64, 32), Allele.SOPORIFIC);
        assertThat(ledger.waiting()).isTrue();
        ledger.note(at(-1, 64, 32), Allele.INERT);
        assertThat(ledger.shown(HERE)).as("its last marked cell turned Inert").isNull();
    }

    /** What is sent reads back the same, two bytes to a cell growing beside another. */
    @Test
    void whatIsSentReadsBackTheSame()
    {
        var ledger = new CellTempers.Ledger();
        var random = new SplittableRandom(5);
        var tempers = Allele.of(Locus.TEMPER).stream().filter(temper -> temper != Allele.INERT).toList();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                ledger.note(at(-16 + x, 70 + random.nextInt(2), 32 + z), tempers.get(random.nextInt(tempers.size())));
        var shown = ledger.shown(HERE);
        var buffer = Unpooled.buffer();
        CellTempers.write(buffer, shown);
        assertThat(buffer.readableBytes()).isLessThan(256 * 3);
        assertThat(CellTempers.read(buffer).at()).isEqualTo(shown.at());
        assertThat(buffer.readableBytes()).isZero();
    }

    /** A glebe tells of every cell claimed, taken or given up, so what is shown follows it. */
    @Test
    void theGlebeTellsOfEveryCellThatChangesHands()
    {
        var glebe = new Glebe();
        var ledger = new CellTempers.Ledger();
        glebe.watch(position ->
        {
            var cell = glebe.cell(position);
            ledger.note(position, cell == null ? null : glebe.planting(cell.planting()).genome().expressed(Locus.TEMPER));
        });
        var thorned = WildStock.PLAIN.with(Locus.TEMPER, Allele.THORNED, true).with(Locus.TEMPER, Allele.THORNED, false);
        long place = at(-5, 64, 40);
        glebe.plant(thorned, place);
        assertThat(ledger.shown(HERE).temper(-5, 64, 40)).isSameAs(Allele.THORNED);
        glebe.remove(place);
        assertThat(ledger.shown(HERE)).isNull();
    }
}
