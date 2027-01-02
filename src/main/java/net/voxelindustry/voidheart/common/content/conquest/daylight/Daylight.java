package net.voxelindustry.voidheart.common.content.conquest.daylight;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.conquest.ConquestRewards;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationBlock;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchBlock;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreBlock;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableBlock;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Setting Firstlight in things by hand, as much at once as their next step lacks. */
public final class Daylight
{
    private Daylight()
    {
    }

    public static boolean is(ItemStack stack)
    {
        return stack.is(HaulContent.FIRSTLIGHT);
    }

    /** What takes Firstlight at a place, whichever of its blocks that is, null for a table with no Dominion Lens in it too. */
    public static @Nullable Daylit at(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return switch (state.getBlock())
        {
            case StationBlock station -> StationBlock.tileOf(level, pos) instanceof Daylit lit ? lit : null;
            case PerchBlock perch -> perch.tile(level, pos, state);
            case ConquestCoreBlock core -> level.getBlockEntity(pos) instanceof Daylit lit ? lit : null;
            case OculusTableBlock table -> level.getBlockEntity(pos) instanceof OculusTableTile tile && tile.getView().dominion() ? tile : null;
            default -> null;
        };
    }

    /** Sets what is held in something, or says that it is whole, for whoever studied what it does. */
    public static InteractionResult set(ItemStack stack, Daylit into, Level level, BlockPos pos, Player player)
    {
        if (level.isClientSide())
            return InteractionResult.SUCCESS;
        if (!Knowledge.hasCompleted(level.getServer(), player.getUUID(), ConquestRewards.DAYLIGHT))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".daylight.unknown"));
            return InteractionResult.SUCCESS;
        }
        var betterment = into.betterment();
        int lacks = betterment.lacks(into.daylight()), given = Math.min(lacks, stack.getCount());
        if (given > 0)
        {
            stack.consume(given, player);
            into.setDaylight(into.daylight() + given);
            level.playSound(null, pos, given == lacks ? VoidHeartSounds.DAYLIGHT_WHOLE : VoidHeartSounds.DAYLIGHT_SET, SoundSource.BLOCKS, 1, 1);
        }
        // A step just paid for says what it does, before the next says what it would
        told(betterment, into.daylight(), given < lacks).ifPresent(player::sendOverlayMessage);
        return InteractionResult.SUCCESS;
    }

    /** Gives back all that is set in something taken up. */
    public static void giveBack(Level level, BlockPos pos, int held)
    {
        if (held > 0)
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, new ItemStack(HaulContent.FIRSTLIGHT, held));
    }

    /** @param offered whether whoever is told has some in hand */
    public static Optional<Component> told(Betterment betterment, int held, boolean offered)
    {
        int reached = betterment.reached(held);
        if (held == 0 && !offered)
            return Optional.empty();
        if (reached == betterment.steps() || held == betterment.paid(held) && !offered)
            return Optional.of(Component.translatable(key(betterment, reached)));
        return Optional.of(Component.translatable(MODID + ".daylight.asks", held, betterment.next(held), Component.translatable(key(betterment, reached + 1) + ".once")));
    }

    /** What a step does is worded under. */
    static String key(Betterment betterment, int step)
    {
        return MODID + ".daylight." + betterment.key() + (betterment.steps() > 1 ? "." + step : "");
    }

    public static boolean offered(@Nullable Player player)
    {
        return player != null && (is(player.getMainHandItem()) || is(player.getOffhandItem()));
    }
}
