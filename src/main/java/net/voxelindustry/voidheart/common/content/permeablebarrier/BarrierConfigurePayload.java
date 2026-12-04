package net.voxelindustry.voidheart.common.content.permeablebarrier;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Sent by the barrier screen to edit the config of the structure it was opened on.
 */
public record BarrierConfigurePayload(Action action, int flag) implements CustomPacketPayload
{
    public static final Type<BarrierConfigurePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "barrier_configure"));


    public static final StreamCodec<RegistryFriendlyByteBuf, BarrierConfigurePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Action.values()[index], Action::ordinal), BarrierConfigurePayload::action,
            ByteBufCodecs.VAR_INT, BarrierConfigurePayload::flag,
            BarrierConfigurePayload::new);

    public enum Action
    {
        TOGGLE_FLAG,
        SET_APPEARANCE,
        CLEAR_APPEARANCE
    }

    public static BarrierConfigurePayload of(Action action)
    {
        return new BarrierConfigurePayload(action, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }

    public static void handle(BarrierConfigurePayload payload, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        if (!(player.containerMenu instanceof PermeableBarrierMenu menu) || !menu.stillValid(player))
            return;

        var level = player.level();
        var tile = PermeableBarrierStructure.getTile(level, menu.getPos());
        if (tile == null || !tile.getConfig().isAlly(player))
            return;

        switch (payload.action())
        {
            case TOGGLE_FLAG ->
            {
                var flags = BarrierConfig.Flag.values();
                if (payload.flag() >= 0 && payload.flag() < flags.length)
                    PermeableBarrierStructure.updateConfig(level, menu.getPos(), config -> config.toggle(flags[payload.flag()]));
            }
            case SET_APPEARANCE -> menu.trySetAppearance(player, menu.getCarried());
            case CLEAR_APPEARANCE -> PermeableBarrierStructure.updateConfig(level, menu.getPos(), config -> config.withAppearance(Optional.empty()));
        }
    }
}
