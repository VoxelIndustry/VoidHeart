package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Why a repository is not gathering or researching, read from the status it already syncs. Says nothing while it works.
 */
public class KnowledgeRepositoryProvider implements IBlockComponentProvider
{
    private static final Identifier KNOWLEDGE_REPOSITORY = Identifier.fromNamespaceAndPath(MODID, "knowledge_repository");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (!(accessor.getBlockEntity() instanceof KnowledgeRepositoryTile repository))
            return;

        switch (repository.getStatus())
        {
            case DORMANT -> tooltip.add(Component.translatable(MODID + (repository.getOwner().isPresent() ? ".jade.repository.dormant" : ".jade.repository.unclaimed"))
                    .withStyle(ChatFormatting.YELLOW));
            case FULL ->
            {
                tooltip.add(Component.translatable(MODID + ".jade.repository.full").withStyle(ChatFormatting.YELLOW));
                // Columns only raise how much it holds, so their absence matters once it is full
                if (!repository.hasColumns())
                    tooltip.add(Component.translatable(MODID + ".jade.repository.no_columns").withStyle(ChatFormatting.GRAY));
            }
            case STARVED -> tooltip.add(Component.translatable(MODID + ".jade.repository.starved").withStyle(ChatFormatting.RED));
            case STRAINED -> tooltip.add(Component.translatable(MODID + ".jade.repository.strained").withStyle(ChatFormatting.RED));
            default ->
            {
            }
        }
    }

    @Override
    public Identifier getUid()
    {
        return KNOWLEDGE_REPOSITORY;
    }
}
