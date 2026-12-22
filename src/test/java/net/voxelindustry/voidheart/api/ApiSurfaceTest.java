package net.voxelindustry.voidheart.api;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Holds the API to its version. Every public type and member of the api package is written to {@code api/surface.txt}, and a change to them must move
 * {@link VoidHeartApi#VERSION} as semver asks: anything taken away or changed needs a new major version, anything added a new minor one. What is
 * still experimental, the abomination and glebe packages and whatever names their types, may change in a minor version. The {@code ApiStatus} annotations aren't kept
 * at run time, so internal members and non-extendable types are read from the sources. Once the version is right, rewrite the file with
 * {@code API_SURFACE_WRITE=true ./gradlew test --tests '*ApiSurfaceTest'}.
 */
class ApiSurfaceTest
{
    private static final Path   SOURCES      = Path.of("src/main/java/net/voxelindustry/voidheart/api");
    private static final Path   SURFACE      = Path.of("src/test/resources/api/surface.txt");
    private static final String EXPERIMENTAL = "~ ";

    private static final List<String> EXPERIMENTAL_PACKAGES = List.of("abomination", "glebe");

    @Test
    void surface_isTheOneItsVersionWasWrittenWith() throws IOException
    {
        var current = surface();
        if ("true".equals(System.getenv("API_SURFACE_WRITE")))
        {
            var lines = new ArrayList<String>();
            lines.add("version " + VoidHeartApi.VERSION);
            lines.addAll(current);
            Files.writeString(SURFACE, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
            return;
        }

        var written = Files.readAllLines(SURFACE, StandardCharsets.UTF_8);
        var version = written.getFirst().substring("version ".length());
        var kept = new TreeSet<>(written.subList(1, written.size()));

        var removed = new TreeSet<>(kept);
        removed.removeAll(current);
        var added = new TreeSet<>(current);
        added.removeAll(kept);
        var broken = removed.stream().filter(line -> !line.startsWith(EXPERIMENTAL)).toList();

        if (!broken.isEmpty() && major(VoidHeartApi.VERSION) == major(version))
            fail("The API took away or changed what " + version + " offered, which needs a new major version:\n  " + String.join("\n  ", broken));
        if ((!added.isEmpty() || !removed.isEmpty()) && VoidHeartApi.VERSION.equals(version))
            fail("The API changed since " + version + " without a new version; added:\n  " + String.join("\n  ", added) + "\nremoved:\n  "
                    + String.join("\n  ", removed));
        assertThat(added).as("The API is a new version; rewrite " + SURFACE + " with API_SURFACE_WRITE=true").isEmpty();
        assertThat(removed).as("The API is a new version; rewrite " + SURFACE + " with API_SURFACE_WRITE=true").isEmpty();
        assertThat(version).as("The surface was written for another version; rewrite it with API_SURFACE_WRITE=true").isEqualTo(VoidHeartApi.VERSION);
    }

    private static int major(String version)
    {
        return Integer.parseInt(version.substring(0, version.indexOf('.')));
    }

    /** Every public type and member as one sorted line each, those of experimental types marked. */
    static Set<String> surface() throws IOException
    {
        var lines = new TreeSet<String>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(SOURCES))
        {
            files = walk.filter(file -> file.toString().endsWith(".java") && !file.getFileName().toString().equals("package-info.java")).toList();
        }
        for (var file : files)
        {
            var relative = SOURCES.relativize(file).toString().replace('\\', '.').replace('/', '.');
            var name = "net.voxelindustry.voidheart.api." + relative.substring(0, relative.length() - ".java".length());
            try
            {
                describe(Class.forName(name, false, ApiSurfaceTest.class.getClassLoader()), Files.readString(file), lines);
            }
            catch (ClassNotFoundException exception)
            {
                throw new AssertionError("No class " + name, exception);
            }
        }
        var marked = new TreeSet<String>();
        for (var line : lines)
            marked.add((EXPERIMENTAL_PACKAGES.stream().anyMatch(name -> line.startsWith(name + ".") || line.contains("net.voxelindustry.voidheart.api." + name + "."))
                    ? EXPERIMENTAL : "") + line);
        return marked;
    }

    private static void describe(Class<?> type, String source, Set<String> lines)
    {
        if (!Modifier.isPublic(type.getModifiers()))
            return;
        var prefix = type.getName().replace("net.voxelindustry.voidheart.api.", "");
        var supers = new LinkedHashSet<String>();
        if (type.getGenericSuperclass() != null && type.getSuperclass() != Object.class && type.getSuperclass() != Record.class && type.getSuperclass() != Enum.class)
            supers.add(type.getGenericSuperclass().getTypeName());
        Arrays.stream(type.getGenericInterfaces()).map(java.lang.reflect.Type::getTypeName).forEach(supers::add);
        lines.add(prefix + " " + kind(type) + (supers.isEmpty() ? "" : " : " + String.join(", ", supers))
                + (java.util.regex.Pattern.compile("@ApiStatus\\.NonExtendable\\s+public[\\w\\s]*\\b" + type.getSimpleName() + "\\b").matcher(source).find()
                ? " (non-extendable)" : ""));

        if (type.isRecord())
            for (var component : type.getRecordComponents())
                lines.add(prefix + " component " + component.getGenericType().getTypeName() + " " + component.getName());
        if (type.isEnum())
            for (var constant : enumNames(type))
                lines.add(prefix + " constant " + constant);
        for (var field : type.getDeclaredFields())
            if (Modifier.isPublic(field.getModifiers()) && !field.isEnumConstant() && !field.isSynthetic())
                lines.add(prefix + " field " + Modifier.toString(field.getModifiers()) + " " + field.getGenericType().getTypeName() + " " + field.getName());
        for (var constructor : type.getDeclaredConstructors())
            if (Modifier.isPublic(constructor.getModifiers()) && !type.isRecord())
                lines.add(prefix + " new(" + String.join(", ", Arrays.stream(constructor.getGenericParameterTypes()).map(java.lang.reflect.Type::getTypeName).toList()) + ")");
        for (var method : type.getDeclaredMethods())
        {
            if (!Modifier.isPublic(method.getModifiers()) || method.isSynthetic() || method.isBridge()
                    || java.util.regex.Pattern.compile("@ApiStatus\\.Internal\\s+public[\\w\\s<>,.?\\[\\]]*\\b" + method.getName() + "\\(").matcher(source).find())
                continue;
            if (type.isRecord() && method.getParameterCount() == 0 && Arrays.stream(type.getRecordComponents()).anyMatch(c -> c.getName().equals(method.getName())))
                continue;
            if (type.isEnum() && (method.getName().equals("values") || method.getName().equals("valueOf")))
                continue;
            if (type.isRecord() && List.of("equals", "hashCode", "toString").contains(method.getName()))
                continue;
            var modifiers = Modifier.toString(method.getModifiers() & (Modifier.STATIC | Modifier.ABSTRACT)) + (method.isDefault() ? "default" : "");
            lines.add(prefix + " method " + (modifiers.isEmpty() ? "" : modifiers + " ") + method.getGenericReturnType().getTypeName() + " " + method.getName()
                    + "(" + String.join(", ", Arrays.stream(method.getGenericParameterTypes()).map(java.lang.reflect.Type::getTypeName).toList()) + ")");
        }
        for (var nested : type.getDeclaredClasses())
            describe(nested, source, lines);
    }

    private static Object[] enumNames(Class<?> type)
    {
        return Arrays.stream(type.getDeclaredFields()).filter(java.lang.reflect.Field::isEnumConstant).map(java.lang.reflect.Field::getName).toArray();
    }

    private static String kind(Class<?> type)
    {
        if (type.isAnnotation())
            return "annotation";
        if (type.isRecord())
            return "record";
        if (type.isEnum())
            return "enum";
        if (type.isInterface())
            return (type.isSealed() ? "sealed " : "") + "interface";
        return (Modifier.isFinal(type.getModifiers()) ? "final " : "") + (type.isSealed() ? "sealed " : "") + "class";
    }
}
