package net.voxelindustry.voidheart.common.content.blight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;

import java.util.UUID;

/** Who a contraption was kept for: only they can unfold it, though anyone may carry it. The name is kept with it, for the item to bear. */
public record BlueprintOwner(UUID id, String name)
{
    public static final Codec<BlueprintOwner> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(BlueprintOwner::id),
            Codec.STRING.optionalFieldOf("name", "").forGetter(BlueprintOwner::name)
    ).apply(instance, BlueprintOwner::new));

    public static BlueprintOwner of(MinecraftServer server, UUID id)
    {
        return new BlueprintOwner(id, server.services().nameToIdCache().get(id).map(NameAndId::name).orElse(""));
    }
}
