package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfBlock;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfTile;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfLayout;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Fold gives back, and the room a coffer gives and how full its hoard is, all read from what the blocks sync; and what an Aspect Fold's
 * reserve holds, read on the server.
 */
public final class HoardJade
{
    private HoardJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new AspectFoldServer(), AspectFoldTile.class);
        registration.registerBlockDataProvider(new FoldServer(), FoldTile.class);
        registration.registerBlockDataProvider(new CofferServer(), HoardCofferTile.class);
        registration.registerBlockDataProvider(new ShelfServer(), HoardShelfTile.class);
    }

    /**
     * Says a block is widened to its placer's covenant.
     */
    static void widened(ITooltip tooltip, @Nullable UUID widenedTo)
    {
        if (widenedTo != null)
            tooltip.add(Component.translatable(MODID + ".jade.widened").withStyle(ChatFormatting.DARK_AQUA));
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new AspectFoldClient(), AspectFoldBlock.class);
        registration.registerBlockComponent(new FoldClient(), FoldBlock.class);
        registration.registerBlockComponent(new CofferClient(), HoardCofferBlock.class);
        registration.registerBlockComponent(new ShelfClient(), HoardShelfBlock.class);
    }

    private static final Identifier SHELF_UID = Identifier.fromNamespaceAndPath(MODID, "hoard_shelf");

    /**
     * Whose hoard a shelf shows, and how many it holds of what stands at each place.
     */
    private static final class ShelfServer implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof HoardShelfTile shelf) || shelf.getOwner() == null || accessor.getLevel().getServer() == null)
                return;
            net.voxelindustry.voidheart.common.util.ProfileUtil.cachedName(accessor.getLevel().getServer(), shelf.getOwner())
                    .ifPresent(name -> tag.putString("owner", name));
            var hoard = shelf.hoard();
            if (hoard == null)
                return;
            var counts = new long[ShelfLayout.PLACES];
            for (int place = 0; place < counts.length; place++)
                counts[place] = shelf.shown(place) == null ? 0 : hoard.count(shelf.shown(place));
            tag.putLongArray("counts", counts);
        }

        @Override
        public Identifier getUid()
        {
            return SHELF_UID;
        }
    }

    private static final class ShelfClient implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            if (!(accessor.getBlockEntity() instanceof HoardShelfTile shelf))
                return;
            var data = accessor.getServerData();
            data.getString("owner").ifPresent(name -> tooltip.add(Component.translatable(MODID + ".jade.hoard_shelf.owner", name).withStyle(ChatFormatting.GRAY)));
            widened(tooltip, shelf.getWidenedTo());
            int place = HoardShelfBlock.placeAt(accessor.getBlockState(), accessor.getHitResult());
            var counts = data.getLongArray("counts").orElse(new long[0]);
            if (place == ShelfLayout.NONE || shelf.shown(place) == null || place >= counts.length)
                return;
            tooltip.add(Component.translatable(MODID + ".jade.hoard_shelf.stands", shelf.shown(place).toStack().getHoverName(), counts[place]));
        }

        @Override
        public Identifier getUid()
        {
            return SHELF_UID;
        }
    }

    private static final class FoldClient implements IBlockComponentProvider
    {
        private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "fold");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            if (!(accessor.getBlockEntity() instanceof FoldTile fold))
                return;
            accessor.getServerData().getString("owner").ifPresent(name ->
                    tooltip.add(Component.translatable(MODID + ".jade.fold.owner", name).withStyle(ChatFormatting.GRAY)));
            widened(tooltip, fold.getWidenedTo());
            var attuned = fold.getAttuned();
            if (attuned == null)
                tooltip.add(Component.translatable(MODID + ".jade.fold.only_takes").withStyle(ChatFormatting.GRAY));
            else
                tooltip.add(Component.translatable(MODID + ".jade.fold.gives", attuned.toStack().getHoverName()).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    private static final Identifier ASPECT_FOLD_UID = Identifier.fromNamespaceAndPath(MODID, "aspect_fold");

    /**
     * Whose hoard a Fold opens onto, by name when the server knows it.
     */
    private static final class FoldServer implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (accessor.getBlockEntity() instanceof FoldTile fold && fold.getOwner() != null && accessor.getLevel().getServer() != null)
                net.voxelindustry.voidheart.common.util.ProfileUtil.cachedName(accessor.getLevel().getServer(), fold.getOwner())
                        .ifPresent(name -> tag.putString("owner", name));
        }

        @Override
        public Identifier getUid()
        {
            return Identifier.fromNamespaceAndPath(MODID, "fold");
        }
    }

    private static final class AspectFoldServer implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof AspectFoldTile fold))
                return;
            if (fold.getOwner() != null && accessor.getLevel().getServer() != null)
                net.voxelindustry.voidheart.common.util.ProfileUtil.cachedName(accessor.getLevel().getServer(), fold.getOwner())
                        .ifPresent(name -> tag.putString("owner", name));
            var hoard = fold.hoard();
            if (hoard == null)
                return;
            tag.putBoolean("open", fold.isOpen());
            var aspects = new ListTag();
            hoard.reserve().amounts().forEach((aspect, amount) ->
            {
                var entry = new CompoundTag();
                entry.putString("name", aspect.translatableName());
                entry.putLong("amount", amount);
                entry.putLong("capacity", hoard.reserve().capacityOf(aspect));
                aspects.add(entry);
            });
            tag.put("aspects", aspects);
            tag.putLong("free", hoard.reserve().freeCapacity());
        }

        @Override
        public Identifier getUid()
        {
            return ASPECT_FOLD_UID;
        }
    }

    private static final class AspectFoldClient implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("open"))
                return;
            data.getString("owner").ifPresent(name -> tooltip.add(Component.translatable(MODID + ".jade.aspect_fold.owner", name).withStyle(ChatFormatting.GRAY)));
            if (accessor.getBlockEntity() instanceof AspectFoldTile fold)
                widened(tooltip, fold.getWidenedTo());
            if (!data.getBooleanOr("open", false))
                tooltip.add(Component.translatable(MODID + ".jade.aspect_fold.closed").withStyle(ChatFormatting.YELLOW));
            var aspects = data.getListOrEmpty("aspects");
            if (aspects.isEmpty())
                tooltip.add(Component.translatable(MODID + ".jade.aspect_fold.empty").withStyle(ChatFormatting.GRAY));
            for (int index = 0; index < aspects.size(); index++)
            {
                var entry = aspects.getCompoundOrEmpty(index);
                tooltip.add(EssenceType.named(entry.getStringOr("name", "")));
                tooltip.append(Component.literal("  " + entry.getLongOr("amount", 0) + " / " + entry.getLongOr("capacity", 0)));
            }
            var free = data.getLongOr("free", 0);
            if (free > 0)
                tooltip.add(Component.translatable(MODID + ".jade.aspect_fold.free", free).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid()
        {
            return ASPECT_FOLD_UID;
        }
    }

    private static final Identifier COFFER_UID = Identifier.fromNamespaceAndPath(MODID, "hoard_coffer");

    /**
     * Whether the hoard has no room left, counted exactly: the synced fill is rounded and only sent once it moves by half a percent.
     */
    private static final class CofferServer implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof HoardCofferTile coffer) || accessor.getLevel().getServer() == null)
                return;
            if (coffer.addsRoom())
                coffer.registeredTo().ifPresent(key -> tag.putBoolean("full", PocketHoard.get(accessor.getLevel().getServer()).of(key).room() <= 0));
            else if (coffer.heldBack())
                coffer.pocketOwner().ifPresent(owner -> tag.putInt("limit", HoardCofferTile.limitOf(accessor.getLevel().getServer(), owner)));
        }

        @Override
        public Identifier getUid()
        {
            return COFFER_UID;
        }
    }

    private static final class CofferClient implements IBlockComponentProvider
    {
        private static final Identifier UID = COFFER_UID;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            if (!(accessor.getBlockEntity() instanceof HoardCofferTile coffer))
                return;
            if (coffer.getBundle().isEmpty())
            {
                tooltip.add(Component.translatable(MODID + ".jade.hoard_coffer.empty").withStyle(ChatFormatting.YELLOW));
                return;
            }
            if (!coffer.addsRoom())
            {
                // Widened to a covenant its owner has left, standing outside any pocket, or past the coffers its pocket may use
                var limit = accessor.getServerData().getIntOr("limit", 0);
                if (limit > 0)
                    tooltip.add(Component.translatable(MODID + ".jade.hoard_coffer.past_limit", limit).withStyle(ChatFormatting.RED));
                else
                    tooltip.add(Component.translatable(MODID + (coffer.getWidenedTo() != null ? ".widening.lapsed" : ".jade.hoard_coffer.outside"))
                            .withStyle(ChatFormatting.RED));
                return;
            }
            widened(tooltip, coffer.getWidenedTo());
            tooltip.add(Component.translatable(MODID + ".jade.hoard_coffer.room", coffer.capacity()).withStyle(ChatFormatting.GRAY));
            // Full only on the server's exact count; the synced fill is rounded, so a hoard two items short may read 100
            if (accessor.getServerData().getBooleanOr("full", false))
                tooltip.add(Component.translatable(MODID + ".jade.hoard_coffer.full").withStyle(ChatFormatting.RED));
            else
                tooltip.add(Component.translatable(MODID + ".jade.hoard_coffer.fill", Math.min(99, Math.round(coffer.getFill() * 100))).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
