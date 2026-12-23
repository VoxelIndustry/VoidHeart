package net.voxelindustry.voidheart.common.content.abomination.jar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.CustomData;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationStats;

import java.util.Optional;
import java.util.UUID;

/**
 * A creature kept in a glass jar: its design, read to draw it and name the jar, its maker and its own id, read to keep its place, and the whole of the
 * body as it was saved, so it comes out as it went in. The name it bears is kept beside the body, so the jar can be called by it; jars filled before
 * names were kept have none.
 */
public record JarredAbomination(AbominationDesign design, UUID maker, UUID body, CustomData saved, Optional<String> name)
{
    public static final Codec<JarredAbomination> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AbominationDesign.CODEC.fieldOf("design").forGetter(JarredAbomination::design),
            UUIDUtil.CODEC.fieldOf("maker").forGetter(JarredAbomination::maker),
            UUIDUtil.CODEC.fieldOf("body").forGetter(JarredAbomination::body),
            CustomData.CODEC.optionalFieldOf("saved", CustomData.EMPTY).forGetter(JarredAbomination::saved),
            Codec.STRING.optionalFieldOf("name").forGetter(JarredAbomination::name)
    ).apply(instance, JarredAbomination::new));

    public JarredAbomination(AbominationDesign design, UUID maker, UUID body, CustomData saved)
    {
        this(design, maker, body, saved, Optional.empty());
    }

    /** The health the body went in with. */
    public float health()
    {
        return saved.copyTag().getFloatOr(LivingEntity.TAG_HEALTH, mostHealth());
    }

    /** The most health a body of its design has. */
    public float mostHealth()
    {
        return (float) AbominationStats.of(design).health();
    }

    /** The same jar, its body at another health. */
    public JarredAbomination atHealth(float health)
    {
        return new JarredAbomination(design, maker, body, saved.update(tag -> tag.putFloat(LivingEntity.TAG_HEALTH, health)), name);
    }

    /** The same jar called by another name, none if it is blank. */
    public JarredAbomination named(String name)
    {
        return new JarredAbomination(design, maker, body, saved, name.isBlank() ? Optional.empty() : Optional.of(name));
    }
}
