package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Jade hand-off for the Reverse Field Fold, called through EnergyJade: where its memory reaches, how many pylons answer there, and what it passes.
 */
public final class FoldJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "reverse_field_fold");

    private FoldJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), ReverseFieldFoldTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), ReverseFieldFoldBlock.class);
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof ReverseFieldFoldTile fold))
                return;
            tag.putBoolean("memory", !fold.memory().isEmpty());
            fold.target().ifPresent(target ->
            {
                tag.putString("dimension", target.dimension().identifier().toString());
                tag.putString("center", target.center().toShortString());
            });
            tag.putInt("reached", fold.reached().size());
            tag.putLong("rate", fold.rate());
            tag.putBoolean("fed", fold.homeFed());
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    public static class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("memory"))
                return;
            String key = MODID + ".jade.reverse_field_fold.";
            if (!data.getBooleanOr("memory", false))
            {
                tooltip.add(Component.translatable(key + "empty"));
                return;
            }
            if (!data.contains("dimension"))
            {
                tooltip.add(Component.translatable(key + "lost"));
                return;
            }
            tooltip.add(Component.translatable(key + "target", dimensionName(data.getStringOr("dimension", "")), data.getStringOr("center", "")));
            int reached = data.getIntOr("reached", 0);
            tooltip.add(reached == 0 ? Component.translatable(key + "none") : Component.translatable(key + "reached", reached));
            if (!data.getBooleanOr("fed", false))
                tooltip.add(Component.translatable(key + "unfed"));
            else if (reached > 0)
                tooltip.add(Component.translatable(key + "passing", data.getLongOr("rate", 0)));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }

        /**
         * A level's name as a memoriam's tooltip gives it, such as "the Nether".
         */
        private static Component dimensionName(String dimension)
        {
            var id = Identifier.tryParse(dimension);
            return id == null ? Component.literal(dimension)
                              : net.voxelindustry.voidheart.client.render.crystal.CrystalHabitTooltip.where(id);
        }
    }
}
