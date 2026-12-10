package net.voxelindustry.voidheart.common.content.abomination.jar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.component.CustomData;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;

import java.util.UUID;

/**
 * A creature kept in a glass jar: its design, read to draw it and name the jar, its maker and its own id, read to keep its place, and the whole of the
 * body as it was saved, so it comes out as it went in.
 */
public record JarredAbomination(AbominationDesign design, UUID maker, UUID body, CustomData saved)
{
    public static final Codec<JarredAbomination> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AbominationDesign.CODEC.fieldOf("design").forGetter(JarredAbomination::design),
            UUIDUtil.CODEC.fieldOf("maker").forGetter(JarredAbomination::maker),
            UUIDUtil.CODEC.fieldOf("body").forGetter(JarredAbomination::body),
            CustomData.CODEC.optionalFieldOf("saved", CustomData.EMPTY).forGetter(JarredAbomination::saved)
    ).apply(instance, JarredAbomination::new));
}
