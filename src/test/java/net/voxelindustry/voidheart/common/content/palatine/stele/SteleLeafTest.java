package net.voxelindustry.voidheart.common.content.palatine.stele;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SteleLeafTest
{
    /** Leaves are told in their order whichever stele is read, and once all are read a stele still shows one. */
    @Test
    void toldInOrder()
    {
        var read = new ArrayList<SteleLeaf>();
        while (SteleLeaf.next(read).isPresent())
            read.add(SteleLeaf.next(read).get());
        assertThat(read).containsExactly(SteleLeaf.values());
        assertThat(SteleLeaf.next(List.of(SteleLeaf.VIGIL, SteleLeaf.OFFICES))).contains(SteleLeaf.AUDIENCE);
        assertThat(SteleLeaf.again(-5000, 7313)).isNotNull();
    }

    /** One stele shows one line all over, and the steles round it others. */
    @Test
    void aLineEach()
    {
        for (int x = -140; x < 140; x += 14)
        {
            for (int z = -140; z < 140; z += 14)
            {
                assertThat(SteleLeaf.line(x, z)).isEqualTo(SteleLeaf.line(x + 13, z + 13));
                for (int dx = -14; dx <= 14; dx += 14)
                {
                    for (int dz = -14; dz <= 14; dz += 14)
                    {
                        if (dx != 0 || dz != 0)
                            assertThat(SteleLeaf.line(x + dx, z + dz)).isNotEqualTo(SteleLeaf.line(x, z));
                    }
                }
            }
        }
    }

    @Test
    void allWritten() throws IOException
    {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        var lines = new HashSet<String>();
        for (int x = 0; x < SteleLeaf.LINES * 14; x += 14)
            lines.add(SteleLeaf.line(x, 0));
        assertThat(lines).hasSize(SteleLeaf.LINES).allMatch(lang::has);
        for (var leaf : SteleLeaf.values())
            assertThat(lang.has(leaf.leaf() + ".title") && lang.has(leaf.leaf() + ".0")).as("%s", leaf).isTrue();
    }
}
