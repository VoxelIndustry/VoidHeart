package net.voxelindustry.voidheart.common.content.underway;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Underway's air and the hum of its live sections borrow no warning: no file that one of its hazards, units or head units sounds, nor the vanilla
 * sounds its code plays for them, such as the klaxon's note, the steam's fizz or the cook-off's whine.
 */
class UnderwaySoundsTest
{
    private static final Path SOUNDS = Path.of("src/main/resources/assets/voidheart/sounds.json");
    private static final List<String> CALM = List.of("ambient.underway.loop", "ambient.underway.mood", "ambient.underway.additions", "block.underway_cabinet.hum",
            "block.underway_machine.throb");
    private static final Pattern WARNING = Pattern.compile("^(block\\.underway_(?!cabinet\\.hum|machine\\.throb)|entity\\.(stoker|marshal|gunlayer|armored_convoy)\\.|block\\.(stoker_whistle|marshal_lamp|gunlayer_rangefinder)\\.)");
    /** What the Underway's code plays straight from vanilla as a warning: the klaxon and pings, the steam, the whine, the bursts, doors and shutters. */
    private static final List<String> VANILLA_WARNINGS = List.of("minecraft:note/", "minecraft:random/fizz", "minecraft:mob/guardian/", "minecraft:random/explode",
            "minecraft:mob/breeze/", "minecraft:block/iron_door/", "minecraft:block/iron_trapdoor/", "minecraft:event/raid/", "minecraft:ambient/underwater/enter",
            "minecraft:item/trident/riptide", "minecraft:liquid/");

    @Test
    void theAirBorrowsNoWarning() throws IOException
    {
        var sounds = JsonParser.parseString(Files.readString(SOUNDS)).getAsJsonObject();
        var warnings = new HashMap<String, Set<String>>();
        for (var key : sounds.keySet())
        {
            if (WARNING.matcher(key).find())
                files(sounds, key).forEach(file -> warnings.computeIfAbsent(file, missing -> new HashSet<>()).add(key));
        }
        assertThat(warnings).as("the Underway's warning sounds").isNotEmpty();
        for (var key : CALM)
        {
            assertThat(sounds.has(key)).as("whether %s is defined", key).isTrue();
            for (var file : files(sounds, key))
            {
                assertThat(warnings.get(file)).as("the warnings sounding %s, which %s borrows", file, key).isNull();
                assertThat(VANILLA_WARNINGS).as("the vanilla warnings %s takes after", key).noneMatch(file::startsWith);
            }
        }
    }

    /** The convoy's whistle is its own warning: no other warning of the Underway sounds like it. */
    @Test
    void theConvoysWhistleIsItsOwn() throws IOException
    {
        var sounds = JsonParser.parseString(Files.readString(SOUNDS)).getAsJsonObject();
        var whistle = files(sounds, "entity.armored_convoy.whistle");
        assertThat(whistle).isNotEmpty();
        for (var key : sounds.keySet())
        {
            if (WARNING.matcher(key).find() && !key.startsWith("entity.armored_convoy."))
                assertThat(files(sounds, key)).as("what %s sounds", key).doesNotContainAnyElementsOf(whistle);
        }
    }

    private static Set<String> files(JsonObject sounds, String key)
    {
        var files = new HashSet<String>();
        for (var entry : sounds.getAsJsonObject(key).getAsJsonArray("sounds"))
            files.add(entry.isJsonObject() ? entry.getAsJsonObject().get("name").getAsString() : entry.getAsString());
        return files;
    }
}
