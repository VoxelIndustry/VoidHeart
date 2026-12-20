package net.voxelindustry.voidheart.common.content.backportal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Where a bound Emergency Back Portal opens: the spot its player died on, and the last safe ground they stood on near it, in case the spot itself would
 * kill them again.
 */
public record BackPortalMark(ResourceKey<Level> dimension, Vec3 death, Optional<Vec3> lastSafe)
{
    public static final Codec<BackPortalMark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(BackPortalMark::dimension),
            Vec3.CODEC.fieldOf("death").forGetter(BackPortalMark::death),
            Vec3.CODEC.optionalFieldOf("last_safe").forGetter(BackPortalMark::lastSafe)
    ).apply(instance, BackPortalMark::new));
}
