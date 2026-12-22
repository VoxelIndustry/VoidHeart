package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Shows the essence a Rune Pedestal holds to pour into the tool laid on it, one line per essence it has any of.
 */
public class RunePedestalProvider implements IServerDataProvider<BlockAccessor>
{
    private static final Identifier UID     = Identifier.fromNamespaceAndPath(MODID, "rune_pedestal");
    private static final String     COUNT   = "pedestalTanks";
    private static final String     MAXIMUM = "pedestalTankMax";

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor)
    {
        if (!(accessor.getBlockEntity() instanceof RunePedestalTile pedestal))
            return;
        var tanks = pedestal.tanks();
        int shown = 0;
        for (int index = 0; index < tanks.storageCount(); index++)
        {
            var type = tanks.types()[index];
            int amount = tanks.amounts()[index];
            if (type == null || amount <= 0)
                continue;
            tag.putString("essenceTypeName" + shown, type.translatableName());
            tag.putInt("essenceAmount" + shown, amount);
            shown++;
        }
        tag.putInt(COUNT, shown);
        tag.putInt(MAXIMUM, tanks.maximumAmount());
    }

    public static class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains(MAXIMUM))
                return;
            int count = data.getIntOr(COUNT, 0);
            int maximum = data.getIntOr(MAXIMUM, 0);
            if (count == 0)
            {
                tooltip.add(Component.translatable(MODID + ".jade.rune_pedestal.no_essence"));
                return;
            }
            for (int index = 0; index < count; index++)
            {
                tooltip.add(EssenceType.named(data.getStringOr("essenceTypeName" + index, "")));
                tooltip.append(Component.literal("  " + data.getIntOr("essenceAmount" + index, 0) + " / " + maximum));
            }
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
