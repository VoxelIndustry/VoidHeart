package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** Null backs any role. */
public record Doctrine(Role role, Seek seek, Losses losses, @Nullable Role backs)
{
    public static final Doctrine PLAIN = new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null);

    private static final Codec<Role> ROLE = byName(Role.values());

    public static final Codec<Doctrine> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ROLE.fieldOf("role").forGetter(Doctrine::role),
            byName(Seek.values()).fieldOf("seek").forGetter(Doctrine::seek),
            byName(Losses.values()).fieldOf("losses").forGetter(Doctrine::losses),
            ROLE.optionalFieldOf("backs").forGetter(doctrine -> Optional.ofNullable(doctrine.backs()))
    ).apply(instance, (role, seek, losses, backs) -> new Doctrine(role, seek, losses, backs.orElse(null))));

    public static <E extends Enum<E>> Codec<E> byName(E[] all)
    {
        return Codec.STRING.comapFlatMap(name -> Arrays.stream(all).filter(one -> name(one).equals(name)).findFirst().map(DataResult::success)
                .orElseGet(() -> DataResult.error(() -> "Nothing goes by " + name)), Doctrine::name);
    }

    public static String name(Enum<?> one)
    {
        return one.name().toLowerCase(Locale.ROOT);
    }

    public Doctrine as(Role role)
    {
        return new Doctrine(role, seek, losses, backs);
    }

    public Doctrine seeking(Seek seek)
    {
        return new Doctrine(role, seek, losses, backs);
    }

    public Doctrine bearing(Losses losses)
    {
        return new Doctrine(role, seek, losses, backs);
    }

    public Doctrine backing(@Nullable Role backs)
    {
        return new Doctrine(role, seek, losses, backs);
    }

    boolean supports(Squad squad)
    {
        return squad.doctrine != null && (backs == null || squad.doctrine.role() == backs);
    }
}
