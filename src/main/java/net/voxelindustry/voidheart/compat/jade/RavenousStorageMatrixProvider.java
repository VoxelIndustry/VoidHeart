package net.voxelindustry.voidheart.compat.jade;

import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class RavenousStorageMatrixProvider implements IServerDataProvider<BlockAccessor>
{
    private static final Identifier RAVENOUS_STORAGE_MATRIX = Identifier.fromNamespaceAndPath(MODID, "ravenous_storage_matrix");

    @Override
    public Identifier getUid()
    {
        return RAVENOUS_STORAGE_MATRIX;
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor)
    {
        var blockEntity = accessor.getBlockEntity();

        if (blockEntity instanceof RavenousStorageMatrixTile storage)
        {
            tag.putInt("storageCount", storage.storage().storageCount());

            for (int index = 0; index < storage.storage().storageCount(); index++)
            {
                var type = storage.storage().types()[index];
                tag.putString("essenceTypeName" + index, (type == null ? EssenceRegistry.EMPTY : type).translatableName());
                tag.putInt("essenceAmount" + index, storage.storage().amounts()[index]);
            }
            tag.putInt("essenceMaxAmount", storage.storage().maximumAmount());
            if (storage.emptying())
                tag.putBoolean("storageEmptying", true);
        }
    }

    public static class Client implements IBlockComponentProvider
    {

        @Override
        public void appendTooltip(
                ITooltip tooltip,
                BlockAccessor accessor,
                IPluginConfig config
        )
        {
            if (!accessor.getServerData().contains("essenceMaxAmount"))
                return;
    
            var storageCount = accessor.getServerData().getIntOr("storageCount", 0);
    
            var shown = false;
            for (int index = 0; index < storageCount; index++)
            {
                if (accessor.getServerData().getIntOr("essenceAmount" + index, 0) == 0)
                    continue;

                shown = true;
                tooltip.add(Component.literal(index + ": "));
                tooltip.append(EssenceType.named(accessor.getServerData().getStringOr("essenceTypeName" + index, "")));
                tooltip.append(Component.literal("  " + accessor.getServerData().getIntOr("essenceAmount" + index, 0) + " / " + accessor.getServerData().getIntOr("essenceMaxAmount", 0)));
            }

            if (!shown)
                tooltip.add(Component.translatable(MODID + ".jade.storage.empty"));
            if (accessor.getServerData().getBooleanOr("storageEmptying", false))
                tooltip.add(Component.translatable(MODID + ".jade.storage.emptying").withStyle(net.minecraft.ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid()
        {
            return RAVENOUS_STORAGE_MATRIX;
        }
    }
}
