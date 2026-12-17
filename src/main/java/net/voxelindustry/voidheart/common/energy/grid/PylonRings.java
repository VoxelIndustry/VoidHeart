package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.energy.superfluid.TesseractItem;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Rings of superfluid azurium wound about a pylon's bundle or a lantern from a tesseract, a pearl's ring's worth each, up to
 * {@link VoidGridBalance#MAX_RINGS}, each passing four times over what it passed before. Used sneaking, the tesseract takes the outermost back whole.
 */
public final class PylonRings
{
    private PylonRings()
    {
    }

    /**
     * The pylon or lantern a tesseract used on that block winds: the block itself, or the pylon holding the bundle there.
     */
    public static @Nullable AzuriumPylonTile target(Level level, BlockPos clicked)
    {
        if (level.getBlockEntity(clicked) instanceof AzuriumPylonTile pylon)
            return pylon;
        var holder = PylonBundle.holder(level, clicked);
        return holder != null && level.getBlockEntity(holder) instanceof AzuriumPylonTile pylon ? pylon : null;
    }

    /**
     * Winds a ring on, or sneaking takes the outermost off, into the tesseract in hand.
     */
    public static InteractionResult use(Level level, AzuriumPylonTile pylon, ItemStack tesseract, @Nullable Player player, boolean sneaking)
    {
        if (!(level instanceof ServerLevel serverLevel))
            return InteractionResult.SUCCESS;

        var pos = pylon.getBlockPos();
        if (sneaking)
        {
            if (pylon.rings() <= 0)
                return refuse(player, ".azurium_pylon.rings.none");
            if (TesseractItem.room(tesseract) < SuperfluidBalance.RING_UNITS)
                return refuse(player, ".tesseract.full");
            TesseractItem.setHeld(tesseract, TesseractItem.held(tesseract) + SuperfluidBalance.RING_UNITS);
            pylon.setRings(pylon.rings() - 1);
            serverLevel.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6F, 1.2F);
            return InteractionResult.SUCCESS;
        }

        if (pylon.rings() >= VoidGridBalance.MAX_RINGS)
            return refuse(player, ".azurium_pylon.rings.full");
        if (TesseractItem.held(tesseract) < SuperfluidBalance.RING_UNITS)
            return refuse(player, ".azurium_pylon.rings.short");
        TesseractItem.setHeld(tesseract, TesseractItem.held(tesseract) - SuperfluidBalance.RING_UNITS);
        pylon.setRings(pylon.rings() + 1);
        serverLevel.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6F, 1.6F);
        serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 1.4F);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult refuse(@Nullable Player player, String key)
    {
        if (player != null)
            player.sendOverlayMessage(Component.translatable(MODID + key));
        return InteractionResult.SUCCESS;
    }
}
