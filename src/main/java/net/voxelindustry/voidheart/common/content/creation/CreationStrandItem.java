package net.voxelindustry.voidheart.common.content.creation;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Strand of Creation or a Creation Thread spun from them: unstable, it holds for a while and then goes inert. Stamped with the tick it goes inert the
 * first time anything looks at it, and turned inert by whatever finds it past that tick (see {@link CreationDecay}). A strand held for the first time
 * teaches its holder the two designs it leads to.
 */
public class CreationStrandItem extends Item
{
    /** The client's game time, for tooltips, set by the client; negative where unknown. */
    public static LongSupplier clientTime = () -> -1;

    private final long           lifespan;
    private final Supplier<Item> inert;
    private final String         name;
    private final boolean        teaches;

    public CreationStrandItem(Properties properties, String name, long lifespan, Supplier<Item> inert, boolean teaches)
    {
        super(properties);
        this.name = name;
        this.lifespan = lifespan;
        this.inert = inert;
        this.teaches = teaches;
    }

    public long lifespan()
    {
        return lifespan;
    }

    public Item inert()
    {
        return inert.get();
    }

    /**
     * Stamps an unstamped strand, and gives what a spent one has become.
     *
     * @return the stack itself, stamped, while it holds, else a stack of its inert form of the same count
     */
    public static ItemStack settle(ItemStack stack, long now)
    {
        if (!(stack.getItem() instanceof CreationStrandItem strand))
            return stack;
        var decaysAt = stack.get(CreationContent.DECAYS_AT);
        if (decaysAt == null)
        {
            stack.set(CreationContent.DECAYS_AT, CreationDecay.stamp(now, strand.lifespan));
            return stack;
        }
        if (!CreationDecay.spent(decaysAt, now))
            return stack;
        return new ItemStack(strand.inert(), stack.getCount());
    }

    /**
     * @return whether the stack is a stamped strand or thread whose time ran out
     */
    public static boolean isSpent(ItemStack stack, long now)
    {
        if (!(stack.getItem() instanceof CreationStrandItem))
            return false;
        var decaysAt = stack.get(CreationContent.DECAYS_AT);
        return decaysAt != null && CreationDecay.spent(decaysAt, now);
    }

    /**
     * Stamps a fresh strand to go inert a whole lifespan from now, rounded as {@link CreationDecay#stamp} does.
     */
    public static ItemStack fresh(ItemStack stack, long now)
    {
        if (stack.getItem() instanceof CreationStrandItem strand)
            stack.set(CreationContent.DECAYS_AT, CreationDecay.stamp(now, strand.lifespan));
        return stack;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot)
    {
        if (!(entity instanceof ServerPlayer player))
            return;
        if (teaches)
            teach(player);
        if (level.getGameTime() % 20 != Math.floorMod(entity.getId(), 20))
            return;
        var settled = settle(stack, level.getGameTime());
        if (settled == stack)
            return;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
        {
            if (inventory.getItem(i) == stack)
            {
                inventory.setItem(i, settled);
                level.playSound(null, player.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.5F, 0.4F);
                return;
            }
        }
    }

    private static void teach(ServerPlayer player)
    {
        var knowledge = Knowledge.of(player.level().getServer(), player.getUUID());
        if (knowledge.knowsBlueprint(Blueprints.SIC_MUNDUS) && knowledge.knowsBlueprint(Blueprints.STASIS_FIELD))
            return;
        boolean learned = BlessedContraptionItem.learn(player, Blueprints.SIC_MUNDUS);
        learned |= BlessedContraptionItem.learn(player, Blueprints.STASIS_FIELD);
        if (!learned)
            return;
        player.sendOverlayMessage(Component.translatable(MODID + ".strand_of_creation.learned"));
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.4F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + "." + name + ".lore").withStyle(ChatFormatting.GRAY));
        var decaysAt = stack.get(CreationContent.DECAYS_AT);
        long now = clientTime.getAsLong();
        var stage = decaysAt == null || now < 0 ? CreationDecay.Stage.WHOLE : CreationDecay.stage(decaysAt, now, lifespan);
        tooltip.accept(Component.translatable(MODID + ".creation_strand." + stage.key()).withStyle(stage == CreationDecay.Stage.WHOLE
                ? ChatFormatting.DARK_AQUA : ChatFormatting.DARK_GRAY));
    }
}
