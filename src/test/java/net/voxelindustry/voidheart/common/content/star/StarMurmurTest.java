package net.voxelindustry.voidheart.common.content.star;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StarMurmurTest
{
    private static final Path ASSETS = Path.of("src/main/resources/assets/voidheart");

    @Test
    void itsThudsHurryAndClimbUntilItFlares()
    {
        for (double tremble = 0.1; tremble <= 1; tremble += 0.1)
        {
            assertThat(StarMurmur.thudsEvery(tremble)).isLessThan(StarMurmur.thudsEvery(tremble - 0.1)).isPositive();
            assertThat(StarMurmur.thudPitch(tremble)).isGreaterThan(StarMurmur.thudPitch(tremble - 0.1));
        }
    }

    /** Vanilla keeps every pitch it plays between a half and two. */
    @Test
    void aLargerAndALighterStarMurmursLower()
    {
        for (int size = 0; size < StarBalance.GROWTH.length; size++)
        {
            assertThat(StarMurmur.pitch(size, 1)).isGreaterThan(StarMurmur.pitch(size, 0)).isLessThan(2);
            assertThat(StarMurmur.pitch(size, -1)).isLessThan(StarMurmur.pitch(size, 0)).isGreaterThan(0.5F);
            if (size > 0)
                assertThat(StarMurmur.pitch(size, 0)).isLessThan(StarMurmur.pitch(size - 1, 0));
        }
    }

    /** What warns that a star is about to flare is heard in nothing else of a nursery, and every sound of a star has its subtitle. */
    @Test
    void itsWarningIsItsOwn() throws IOException
    {
        var sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject();
        var lines = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        var warning = files(sounds, "block.nursery.tremble");
        int heard = 0;
        for (var key : sounds.keySet())
        {
            if (!key.matches("(block\\.(nursery|kindling_lance)|entity\\.(stellar_fang|sun_mouth))\\..*"))
                continue;
            heard++;
            assertThat(lines.has(sounds.getAsJsonObject(key).get("subtitle").getAsString())).as("whether %s has a subtitle", key).isTrue();
            if (!key.equals("block.nursery.tremble"))
                assertThat(files(sounds, key)).as("what %s sounds", key).doesNotContainAnyElementsOf(warning);
        }
        assertThat(heard).isGreaterThan(20);
    }

    private static Set<String> files(JsonObject sounds, String key)
    {
        var files = new HashSet<String>();
        for (var entry : sounds.getAsJsonObject(key).getAsJsonArray("sounds"))
            files.add(entry.getAsJsonObject().get("name").getAsString());
        return files;
    }
}
