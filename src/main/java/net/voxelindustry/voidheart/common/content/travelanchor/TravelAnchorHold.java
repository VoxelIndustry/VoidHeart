package net.voxelindustry.voidheart.common.content.travelanchor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a Travel Anchor draws its holder home to: beside the portal they last took into the depths. */
public record TravelAnchorHold(ResourceKey<Level> dimension, Vec3 at)
{
    public static final Codec<TravelAnchorHold> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(TravelAnchorHold::dimension),
            Vec3.CODEC.fieldOf("at").forGetter(TravelAnchorHold::at)
    ).apply(instance, TravelAnchorHold::new));
}
