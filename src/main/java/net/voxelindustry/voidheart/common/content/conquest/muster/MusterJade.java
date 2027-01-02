package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Jade hand-off for a muster, called through EnergyJade: what a perch or a skull waits for, and whether a waymark is on anybody's road. */
public final class MusterJade
{
    private static final Identifier PERCH = Identifier.fromNamespaceAndPath(MODID, "skull_perch");
    private static final Identifier SKULL = Identifier.fromNamespaceAndPath(MODID, "commanding_skull");
    private static final Identifier MARK  = Identifier.fromNamespaceAndPath(MODID, "waymark");

    private MusterJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), PerchBlock.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Perch(), PerchBlock.class);
        registration.registerBlockComponent(new Mark(), WaymarkBlock.class);
        registration.registerEntityComponent(new Skull(), CommandingSkull.class);
    }

    private static void tell(ITooltip tooltip, Component told, boolean troubled)
    {
        tooltip.add(told.copy().withStyle(troubled ? ChatFormatting.RED : ChatFormatting.GRAY));
    }

    private static final class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getLevel() instanceof ServerLevel level) || !(accessor.getBlock() instanceof PerchBlock block))
                return;
            var perch = block.tile(level, accessor.getPosition(), accessor.getBlockState());
            if (perch == null)
                return;
            tag.store("told", ComponentSerialization.CODEC, MusterTelling.told(level, perch));
            tag.putBoolean("troubled", perch.waits().lacks());
            tag.putString("name", perch.name());
        }

        @Override
        public Identifier getUid()
        {
            return PERCH;
        }
    }

    private static final class Perch implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            data.getString("name").filter(name -> !name.isEmpty()).ifPresent(name -> tooltip.add(Component.literal(name)));
            data.read("told", ComponentSerialization.CODEC).ifPresent(told -> tell(tooltip, told, data.getBooleanOr("troubled", false)));
        }

        @Override
        public Identifier getUid()
        {
            return PERCH;
        }
    }

    private static final class Mark implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            tell(tooltip, Component.translatable(MODID + ".waymark." + (accessor.getBlockState().getValue(WaymarkBlock.LIT) ? "walked" : "unwalked")), false);
        }

        @Override
        public Identifier getUid()
        {
            return MARK;
        }
    }

    private static final class Skull implements IEntityComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config)
        {
            if (accessor.getEntity() instanceof CommandingSkull skull)
                tell(tooltip, skull.told(), skull.troubled());
        }

        @Override
        public Identifier getUid()
        {
            return SKULL;
        }
    }
}
