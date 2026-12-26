package net.voxelindustry.voidheart.common.advancement;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The generated advancements only ask for what the mod can give. One that asks for anything else loads all the same and can never be earned. */
class AdvancementsTest
{
    private static final Path ADVANCEMENTS = Path.of("src/main/generated/data/voidheart/advancement");
    private static final Path DISCOVERIES  = Path.of("src/main/resources/data/voidheart/voidheart/discovery");
    private static final Path ASSETS       = Path.of("src/main/generated/assets/voidheart");
    private static final Path TEXTURES     = Path.of("src/main/resources/assets/voidheart/textures");
    private static final Path LANG         = Path.of("src/main/resources/assets/voidheart/lang/en_us.json");

    private static final Map<String, JsonObject> ALL = new TreeMap<>();

    @BeforeAll
    static void read() throws IOException
    {
        // Recipe unlocks lie in a folder of their own beside these
        try (var files = Files.list(ADVANCEMENTS))
        {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList())
                ALL.put(file.getFileName().toString().replace(".json", ""), JsonParser.parseString(Files.readString(file)).getAsJsonObject());
        }
    }

    @Test
    void everyDiscoveryAskedForExists()
    {
        var asked = conditions("voidheart:discovery", "discovery");
        assertTrue(asked.size() > 60, "Only " + asked.size() + " discoveries are asked for");
        for (var discovery : asked)
            assertTrue(Files.exists(DISCOVERIES.resolve(discovery.substring("voidheart:".length()) + ".json")), "No discovery " + discovery);
    }

    @Test
    void everyMilestoneIsAskedForAndExists()
    {
        var known = new TreeSet<String>();
        for (var milestone : Milestone.values())
            known.add(milestone.getSerializedName());
        assertEquals(known, conditions("voidheart:milestone", "milestone"));
    }

    @Test
    void everyAdvancementIsNamedAndHangsFromAnother() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        ALL.forEach((id, advancement) ->
        {
            assertTrue(lang.has("advancements.voidheart." + id + ".title"), "No title for " + id);
            assertTrue(lang.has("advancements.voidheart." + id + ".description"), "No description for " + id);
            if (advancement.has("parent"))
                assertTrue(ALL.containsKey(advancement.get("parent").getAsString().substring("voidheart:".length())), id + " hangs from nothing");
        });
    }

    @Test
    void noIconLacksItsTexture() throws IOException
    {
        for (var entry : ALL.entrySet())
        {
            var icon = entry.getValue().getAsJsonObject("display").getAsJsonObject("icon").get("id").getAsString();
            // A block's icon is its own model, which has no file here
            var model = ASSETS.resolve("models/item/" + icon.substring(icon.indexOf(':') + 1) + ".json");
            if (!Files.exists(model))
                continue;
            var textures = JsonParser.parseString(Files.readString(model)).getAsJsonObject().getAsJsonObject("textures");
            if (textures == null)
                continue;
            for (var texture : textures.asMap().values())
            {
                var name = texture.getAsString();
                if (name.startsWith("voidheart:"))
                    assertTrue(Files.exists(TEXTURES.resolve(name.substring("voidheart:".length()) + ".png")), entry.getKey() + " has no icon: " + name);
            }
        }
    }

    @Test
    void theHallsStayHiddenUntilEarned()
    {
        ALL.forEach((id, advancement) ->
        {
            if (advancement.has("parent") && id.startsWith("palatine"))
                assertTrue(advancement.getAsJsonObject("display").get("hidden").getAsBoolean(), id + " shows before it is earned");
        });
    }

    private static TreeSet<String> conditions(String trigger, String name)
    {
        var found = new TreeSet<String>();
        for (var advancement : ALL.values())
        {
            for (var criterion : advancement.getAsJsonObject("criteria").asMap().values())
            {
                var asked = criterion.getAsJsonObject();
                if (asked.get("trigger").getAsString().equals(trigger))
                    found.add(asked.getAsJsonObject("conditions").get(name).getAsString());
            }
        }
        return found;
    }
}
