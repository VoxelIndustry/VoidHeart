package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every creature the mod adds that a player can slay pays a discovery, and so does every theme and kind of place, so new content can't be forgotten. Read
 * from the registrations and enums without starting the game, so it runs in CI.
 */
class DiscoveryCoverageTest
{
    private static final Path   DISCOVERIES = Path.of("src/main/resources/data/voidheart/voidheart/discovery");
    /** Where the mod keeps its entity types: its own list, and the keepers of the palatine halls. */
    private static final List<String> ENTITIES = List.of("net.voxelindustry.voidheart.common.setup.VoidHeartEntities",
            "net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent",
            "net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent");
    private static final Path   LANG        = Path.of("src/main/resources/assets/voidheart/lang/en_us.json");

    private static final Map<String, Discovery> ALL = new HashMap<>();

    @BeforeAll
    static void load() throws IOException
    {
        try (var files = Files.walk(DISCOVERIES))
        {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList())
            {
                var json = JsonParser.parseString(Files.readString(file));
                ALL.put(DISCOVERIES.relativize(file).toString().replace('\\', '/').replace(".json", ""), Discovery.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
            }
        }
    }

    /** What nothing can slay, which is met rather than slain, and what only a litany calls up beside its caster, which no one goes out to slay. */
    private static final Set<String> NEVER_SLAIN = Set.of("ARMORED_CONVOY", "BUDDED_BELL");

    /** Registered entity ids follow their field names, so the field tells both the id and the class. */
    private static Map<String, Class<?>> slayableEntities() throws ClassNotFoundException
    {
        var slayable = new HashMap<String, Class<?>>();
        for (var holder : ENTITIES)
        {
            for (var field : Class.forName(holder, false, DiscoveryCoverageTest.class.getClassLoader()).getDeclaredFields())
            {
                if (!Modifier.isStatic(field.getModifiers()) || field.getType() != EntityType.class
                    || !(field.getGenericType() instanceof ParameterizedType type) || !(type.getActualTypeArguments()[0] instanceof Class<?> entity))
                    continue;
                if (NEVER_SLAIN.contains(field.getName()))
                    continue;
                if (Enemy.class.isAssignableFrom(entity) || MountedUnit.class.isAssignableFrom(entity))
                    slayable.put(field.getName().toLowerCase(Locale.ROOT), entity);
            }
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

    /** The lower-case names of an enum's constants, read without initialising it, since themes hold blocks the test never registers. */
    private static TreeSet<String> constants(String enumClass) throws ClassNotFoundException
    {
        var names = new TreeSet<String>();
        for (var field : Class.forName(enumClass, false, DiscoveryCoverageTest.class.getClassLoader()).getDeclaredFields())
            if (field.isEnumConstant())
                names.add(field.getName().toLowerCase(Locale.ROOT));
        return names;
    }

    private static TreeSet<String> visitTargets(String prefix)
    {
        var targets = new TreeSet<String>();
        ALL.values().stream().filter(discovery -> discovery.kind() == Discovery.Kind.VISIT).map(discovery -> discovery.target().getPath())
                .filter(path -> path.startsWith(prefix)).map(path -> path.substring(prefix.length())).forEach(targets::add);
        return targets;
    }

    @Test
    void everyThemeAndSizeIsAPlaceToDiscover() throws ClassNotFoundException
    {
        assertThat(visitTargets("dungeon_theme/")).isEqualTo(constants("net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme"));
        assertThat(visitTargets("dungeon_size/")).isEqualTo(constants("net.voxelindustry.voidheart.common.world.dungeon.DungeonSize"));
        assertThat(visitTargets("daedalus_theme/")).isEqualTo(constants("net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme"));
    }

    @Test
    void everyNamedPlaceHasADiscovery() throws IllegalAccessException
    {
        var visits = ALL.values().stream().filter(discovery -> discovery.kind() == Discovery.Kind.VISIT).map(Discovery::target).toList();
        for (var field : DiscoveryPlaces.class.getDeclaredFields())
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == Identifier.class)
                assertThat(visits).as("place %s", field.getName()).contains((Identifier) field.get(null));
    }

    @Test
    void everyPlaceAndRegionIsNamed() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        ALL.forEach((name, discovery) ->
        {
            assertThat(lang.has("voidheart.discovery.where." + discovery.where())).as("region %s of %s", discovery.where(), name).isTrue();
            if (discovery.kind() == Discovery.Kind.VISIT)
                assertThat(lang.has("discovery.voidheart." + name)).as("name of %s", name).isTrue();
        });
    }

    @Test
    void overworldDiscoveriesPayInsightsAlone()
    {
        var overworld = ALL.values().stream().filter(discovery -> discovery.where().equals(Discovery.OVERWORLD)).toList();
        assertThat(overworld).as("old anchors and fissures are found in the overworld").hasSizeGreaterThanOrEqualTo(2);
        overworld.forEach(discovery -> assertThat(discovery.knowledge(200)).as("knowledge of %s", discovery.target()).isZero());
        ALL.values().stream().filter(discovery -> !discovery.where().equals(Discovery.OVERWORLD) && discovery.kind() != Discovery.Kind.RIPEN)
                .forEach(discovery -> assertThat(discovery.knowledge(200)).as("knowledge of %s", discovery.target()).isEqualTo(discovery.worth() * 200D));
    }

    @Test
    void everyGeneBreedingGivesPaysOneInsightRipened()
    {
        var genes = new TreeSet<String>();
        for (var locus : Locus.values())
            Allele.bred(locus).stream().filter(gene -> gene.kind() != null).forEach(gene -> genes.add(gene.id().toString()));
        var ripened = new TreeSet<String>();
        ALL.forEach((name, discovery) ->
        {
            var id = Identifier.fromNamespaceAndPath("voidheart", name);
            assertThat(Discovery.isGene(id)).as("id of %s", name).isEqualTo(discovery.kind() == Discovery.Kind.RIPEN);
            if (discovery.kind() != Discovery.Kind.RIPEN)
                return;
            assertThat(name).isEqualTo("gene/" + discovery.target().getPath());
            assertThat(discovery.worth()).as("worth of %s", name).isEqualTo(1);
            assertThat(discovery.knowledge(200)).as("knowledge of %s", name).isZero();
            ripened.add(discovery.target().toString());
        });
        assertThat(ripened).isEqualTo(genes);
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
