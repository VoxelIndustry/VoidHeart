package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/**
 * The essence a rite running on the altar drinks, read from what the altar syncs to clients, and why an item set on it waits, from the server.
 */
public class AltarProvider implements IBlockComponentProvider
{
    private static final Identifier ALTAR = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "altar");
    private static final Server SERVER = new Server();

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (!(accessor.getBlockEntity() instanceof VoidAltarTile altar))
            return;

        if (altar.isCrafting())
        {
            altar.getDraught().forEach((aspect, needed) ->
            {
                int drunk = Math.min(needed, altar.getDrunk().getOrDefault(aspect, 0));
                tooltip.add(Component.translatable(aspect.translatableName())
                        .append(": " + drunk + "/" + needed)
                        .withStyle(drunk >= needed ? ChatFormatting.GREEN : altar.getThirst().contains(aspect) ? ChatFormatting.RED : ChatFormatting.YELLOW));
            });
        }

        SERVER.decodeFromData(accessor).ifPresent(data ->
        {
            var stalls = VoidAltarTile.Stall.values();
            var stall = data.stall() >= 0 && data.stall() < stalls.length ? stalls[data.stall()] : VoidAltarTile.Stall.NONE;
            switch (stall)
            {
                case PILLARS -> tooltip.add(line("pillars").withStyle(ChatFormatting.RED));
                case NO_RITE -> tooltip.add(line("no_rite").withStyle(ChatFormatting.RED));
                case RESEARCH -> tooltip.add(line("locked").withStyle(ChatFormatting.RED));
                case INGREDIENTS -> tooltip.add(line("ingredients").withStyle(ChatFormatting.YELLOW));
                case ITEM -> tooltip.add(line("waiting", data.item().getHoverName()).withStyle(ChatFormatting.YELLOW));
                case SKULL -> tooltip.add(line("no_skull").withStyle(ChatFormatting.RED));
                case ESSENCE -> tooltip.add(line("thirst").withStyle(ChatFormatting.RED));
                case NONE ->
                {
                }
            }
        });
    }

    private static MutableComponent line(String key, Object... args)
    {
        return Component.translatable(VoidHeart.MODID + ".jade.altar." + key, args);
    }

    @Override
    public Identifier getUid()
    {
        return ALTAR;
    }

    /**
     * Registered through EnergyJade, as the client part is through the plugin.
     */
    public static class Server implements StreamServerDataProvider<BlockAccessor, Data>
    {
        @Override
        public Data streamData(BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof VoidAltarTile altar))
                return null;
            var stall = altar.stall();
            return new Data(stall.ordinal(), stall == VoidAltarTile.Stall.ITEM ? altar.awaitedItem().copyWithCount(1) : ItemStack.EMPTY);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
        {
            return Data.STREAM_CODEC;
        }

        @Override
        public Identifier getUid()
        {
            return ALTAR;
        }
    }

    public record Data(int stall, ItemStack item)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Data::stall,
                ItemStack.OPTIONAL_STREAM_CODEC, Data::item,
                Data::new);
    }
}
