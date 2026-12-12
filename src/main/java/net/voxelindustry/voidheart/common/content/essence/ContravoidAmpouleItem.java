package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.voxelindustry.voidheart.common.block.TwoHighBlock;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A little Contravoid sealed away, found in the void's dungeons and the Daedalus's strongboxes. Used on a collector attuned to Contravoid, or on a store
 * with room for it, it pours in whole. Never into a fissure or a breach: those take Contravoid only through a relay.
 */
public class ContravoidAmpouleItem extends Item
{
    public static final int AMOUNT = 250;

    public ContravoidAmpouleItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var target = target(level, pos);
        if (target == null)
            return InteractionResult.PASS;
        if (level.isClientSide())
            return InteractionResult.SUCCESS;

        // Whatever went in spends the ampoule, so a store taking less than it offered, as an Aspect Fold short of void energy can, never leaves it whole
        int poured = target instanceof RavenousCollectorTile collector
                ? collector.draw(EssenceRegistry.CONTRAVOID, AMOUNT, context.getPlayer() != null ? context.getPlayer().blockPosition() : pos)
                : ((IEssenceReceiver) target).receive(EssenceRegistry.CONTRAVOID, AMOUNT);
        if (poured <= 0)
            return InteractionResult.FAIL;

        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 0.6F);
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * The collector or store at the clicked block, under it for the upper half of a two-high storage, or at the core of a matrix whose pillar was
     * clicked, that has room for a whole ampoule.
     */
    @Nullable
    private static BlockEntity target(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        var at = pos;
        if (state.getBlock() instanceof TwoHighBlock<?> block && block.isUpper(state))
            at = pos.below();
        else if (state.getBlock() instanceof RavenousStorageMatrixBlock)
        {
            var part = state.getValue(RavenousStorageMatrixBlock.PART);
            if (part != RavenousStorageMatrixBlock.RavenousStorageMatrixPart.BASE)
                at = pos.relative(part.face().getOpposite());
        }
        var entity = level.getBlockEntity(at);
        if (entity instanceof RavenousCollectorTile collector)
            return collector.storage().type() == EssenceRegistry.CONTRAVOID && collector.storage().spaceLeft() >= AMOUNT ? collector : null;
        if (entity instanceof IEssenceReceiver receiver && receiver.isStore())
            return receiver.spaceFor(EssenceRegistry.CONTRAVOID) >= AMOUNT ? entity : null;
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".contravoid_ampoule.holds", AMOUNT).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".contravoid_ampoule.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
