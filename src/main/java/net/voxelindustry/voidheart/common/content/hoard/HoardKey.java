package net.voxelindustry.voidheart.common.content.hoard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;

import java.util.UUID;

/**
 * Which hoard something opens onto: a player's own, by the UUID of its pocket's owner, or a covenant's, by the covenant's id. The two are kept apart, so
 * a covenant id that happened to equal a player's UUID could never reach that player's hoard.
 *
 * @param scope whose hoard it is
 * @param id    the pocket owner's UUID, or the covenant's id
 */
public record HoardKey(Scope scope, UUID id)
{
    public enum Scope implements StringRepresentable
    {
        PERSONAL("personal"),
        COVENANT("covenant");

        public static final Codec<Scope> CODEC = StringRepresentable.fromEnum(Scope::values);

        private final String name;

        Scope(String name)
        {
            this.name = name;
        }

        @Override
        public String getSerializedName()
        {
            return name;
        }
    }

    public static final Codec<HoardKey> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Scope.CODEC.fieldOf("scope").forGetter(HoardKey::scope),
            UUIDUtil.CODEC.fieldOf("id").forGetter(HoardKey::id)
    ).apply(instance, HoardKey::new));

    public static HoardKey personal(UUID owner)
    {
        return new HoardKey(Scope.PERSONAL, owner);
    }

    public static HoardKey covenant(UUID covenant)
    {
        return new HoardKey(Scope.COVENANT, covenant);
    }

    public boolean isCovenant()
    {
        return scope == Scope.COVENANT;
    }
}
