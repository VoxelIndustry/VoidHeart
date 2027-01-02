package net.voxelindustry.voidheart.common.content.conquest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Everything conquest sounds is told in a subtitle, and nothing else of it takes after the horn or the blows that say a landing may fall. */
class ConquestSoundsTest
{
    private static final Path         ASSETS   = Path.of("src/main/resources/assets/voidheart");
    private static final Pattern      OURS     = Pattern.compile(
            "^(event\\.conquest_|block\\.(conquest_|frame_press|blood_vat|grafting_arms|armoury|quickening_kiln|skull_perch)|entity\\.(conquest_|commanding_skull)|item\\.dominion_lens)");
    /** Only ever heard under the pull of the chains, which is told. */
    private static final String       UNDER    = "event.conquest_haul.groan";
    private static final List<String> WARNINGS = List.of("event.conquest_storm.horn", "block.conquest_core.fray", "block.conquest_core.beaten");

    private static JsonObject read(String file) throws IOException
    {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject();
    }

    private static List<String> ours(JsonObject sounds)
    {
        var ours = new ArrayList<String>();
        for (var key : sounds.keySet())
            if (OURS.matcher(key).find())
                ours.add(key);
        return ours;
    }

    private static Set<String> files(JsonObject sounds, String key)
    {
        var files = new TreeSet<String>();
        for (var entry : sounds.getAsJsonObject(key).getAsJsonArray("sounds"))
            files.add(entry.isJsonObject() ? entry.getAsJsonObject().get("name").getAsString() : entry.getAsString());
        return files;
    }

    @Test
    void everySoundIsToldInASubtitle() throws IOException
    {
        var sounds = read("sounds.json");
        var words = read("lang/en_us.json");

        assertThat(ours(sounds)).hasSizeGreaterThan(40);
        for (var key : ours(sounds))
            if (!key.equals(UNDER))
                assertThat(words.has(sounds.getAsJsonObject(key).get("subtitle").getAsString())).as("whether %s has its words", key).isTrue();
    }

    @Test
    void nothingBorrowsAWarning() throws IOException
    {
        var sounds = read("sounds.json");
        for (var warning : WARNINGS)
            for (var key : ours(sounds))
                if (!WARNINGS.contains(key))
                    assertThat(files(sounds, key)).as("what %s shares with %s", key, warning).doesNotContainAnyElementsOf(files(sounds, warning));
    }
}
