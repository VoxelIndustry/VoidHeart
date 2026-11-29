package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every creature the mod adds that a player can slay pays a discovery, so a new mob can't be forgotten. Read from the entity registrations without starting
 * the game, so it runs in CI.
 */
class DiscoveryCoverageTest
{
    private static final Path   DISCOVERIES = Path.of("src/main/resources/data/voidheart/voidheart/discovery");
    private static final String ENTITIES    = "net.voxelindustry.voidheart.common.setup.VoidHeartEntities";

    private static final Map<String, Discovery> ALL = new HashMap<>();

    @BeforeAll
    static void load() throws IOException
    {
        try (var files = Files.list(DISCOVERIES))
        {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList())
            {
                var json = JsonParser.parseString(Files.readString(file));
                ALL.put(file.getFileName().toString().replace(".json", ""), Discovery.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
            }
        }
    }

    /** Registered entity ids follow their field names, so the field tells both the id and the class. */
    private static Map<String, Class<?>> slayableEntities() throws ClassNotFoundException
    {
        var slayable = new HashMap<String, Class<?>>();
        for (var field : Class.forName(ENTITIES, false, DiscoveryCoverageTest.class.getClassLoader()).getDeclaredFields())
        {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != EntityType.class
                || !(field.getGenericType() instanceof ParameterizedType type) || !(type.getActualTypeArguments()[0] instanceof Class<?> entity))
                continue;
            if (Enemy.class.isAssignableFrom(entity) || MountedUnit.class.isAssignableFrom(entity))
                slayable.put(field.getName().toLowerCase(Locale.ROOT), entity);
        }
        return slayable;
    }

    private static TreeSet<String> slayTargets()
    {
        var targets = new TreeSet<String>();
        ALL.values().stream().filter(discovery -> discovery.kind() == Discovery.Kind.SLAY).map(Discovery::target)
                .filter(target -> target.getNamespace().equals("voidheart")).map(Identifier::getPath).forEach(targets::add);
        return targets;
    }

    @Test
    void everySlayableCreaturePaysADiscovery() throws ClassNotFoundException
    {
        assertThat(slayTargets()).containsAll(slayableEntities().keySet());
    }

    @Test
    void everySlayDiscoveryNamesACreatureOfTheMod() throws ClassNotFoundException
    {
        assertThat(slayableEntities().keySet()).containsAll(slayTargets());
    }

    @Test
    void eachCreatureIsDiscoveredOnce()
    {
        var targets = ALL.values().stream().filter(discovery -> discovery.kind() == Discovery.Kind.SLAY).map(Discovery::target).toList();
        assertThat(targets).doesNotHaveDuplicates();
    }

    @Test
    void creaturesAreFoundUnderTheirOwnName()
    {
        ALL.forEach((name, discovery) ->
        {
            if (discovery.kind() == Discovery.Kind.SLAY)
                assertThat(discovery.target().getPath()).as("file of %s", name).isEqualTo(name);
        });
    }
}
