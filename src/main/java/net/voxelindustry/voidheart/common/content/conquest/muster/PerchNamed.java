package net.voxelindustry.voidheart.common.content.conquest.muster;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the squads of the perch whose screen is open are to be called, blank for nothing. */
public record PerchNamed(int menu, String name) implements CustomPacketPayload
{
    public static final Type<PerchNamed> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_perch_named"));

    public static final StreamCodec<ByteBuf, PerchNamed> CODEC = StreamCodec.composite(
            ByteBufCodecs.CONTAINER_ID, PerchNamed::menu,
            ByteBufCodecs.stringUtf8(PerchTile.LONGEST_NAME * 4), PerchNamed::name,
            PerchNamed::new);

    static void handle(PerchNamed named, ServerPlayNetworking.Context context)
    {
        if (context.player().containerMenu instanceof PerchMenu menu && menu.containerId == named.menu)
            menu.rename(context.player(), named.name);
    }

    @Override
    public Type<PerchNamed> type()
    {
        return TYPE;
    }
}
