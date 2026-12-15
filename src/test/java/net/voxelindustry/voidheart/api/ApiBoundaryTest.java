package net.voxelindustry.voidheart.api;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The API stands alone: it names nothing of VoidHeart's outside its own package, nor any of VoidHeart's dependencies but Minecraft and Fabric, so that the
 * published voidheart-api jar compiles on its own. The test addon holds to the same, as an outside addon would have to.
 */
class ApiBoundaryTest
{
    private static final Path    API_SOURCES     = Path.of("src/main/java/net/voxelindustry/voidheart/api");
    private static final Path    TESTMOD_SOURCES = Path.of("src/testmod/java");
    // Fully qualified names too, not only imports
    private static final Pattern VOXEL_NAME      = Pattern.compile("net\\.voxelindustry\\.[\\w.]+");
    private static final Pattern FOREIGN_IMPORT  = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)", Pattern.MULTILINE);
    private static final List<String> ALLOWED_ROOTS = List.of("java.", "net.minecraft.", "net.fabricmc.", "com.mojang.", "org.jetbrains.annotations.",
            "org.jspecify.", "net.voxelindustry.voidheart.api.", "net.voxelindustry.voidheart.testmod.");

    @Test
    void apiNamesOnlyItselfMinecraftAndFabric()
    {
        assertThat(sources(API_SOURCES)).isNotEmpty();
        assertThat(violations(API_SOURCES)).isEmpty();
    }

    @Test
    void testAddonUsesOnlyTheApi()
    {
        assertThat(sources(TESTMOD_SOURCES)).isNotEmpty();
        assertThat(violations(TESTMOD_SOURCES)).isEmpty();
    }

    @Test
    void versionMatchesTheBuild() throws IOException
    {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("gradle.properties")))
        {
            properties.load(reader);
        }
        assertThat(VoidHeartApi.VERSION).isEqualTo(properties.getProperty("api_version"));
    }

    private static List<String> violations(Path root)
    {
        var found = new ArrayList<String>();
        for (var file : sources(root))
        {
            String text = read(file);
            var names = VOXEL_NAME.matcher(text);
            while (names.find())
                if (!allowed(names.group() + "."))
                    found.add(file + ": " + names.group());
            var imports = FOREIGN_IMPORT.matcher(text);
            while (imports.find())
                if (!allowed(imports.group(1) + "."))
                    found.add(file + ": import " + imports.group(1));
        }
        return found;
    }

    private static boolean allowed(String name)
    {
        // Names come with a dot added, so the api's own package declaration passes
        return ALLOWED_ROOTS.stream().anyMatch(name::startsWith);
    }

    private static List<Path> sources(Path root)
    {
        try (Stream<Path> files = Files.walk(root))
        {
            return files.filter(file -> file.toString().endsWith(".java")).toList();
        }
        catch (IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    private static String read(Path file)
    {
        try
        {
            return Files.readString(file);
        }
        catch (IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }
}
