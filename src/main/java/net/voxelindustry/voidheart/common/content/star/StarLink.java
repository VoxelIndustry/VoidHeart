package net.voxelindustry.voidheart.common.content.star;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

/**
 * The star a staff answers to, kept on a Rune Staff, or on an Assault Staff in hand or set in a frame. Whether that star still hangs, is lit and is open to
 * whoever holds the staff is asked at each cast, never kept here.
 *
 * @param owner whose star it is, each player having one
 * @param name  what they were called when it was linked, for its tooltip
 */
public record StarLink(UUID owner, String name)
{
    public static final Codec<StarLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(StarLink::owner),
            Codec.STRING.fieldOf("name").forGetter(StarLink::name)
    ).apply(instance, StarLink::new));
}
