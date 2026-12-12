package net.voxelindustry.voidheart.common.content.abomination.bell;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimes;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.function.Consumer;

/**
 * A hand bell of Listless Lead that its maker rings at a creature to tell it what to do. Rung at a creature, it opens a ring of its stances on its maker's
 * screen, where they pick how it fights and, for a companion or mount, where it keeps, and may name it; picked, each is sent back as a {@link
 * BellPayloads.Tend}. A guardian or labourer's ring, or the bell rung at one while sneaking, takes up its note instead of a movement stance, which the bell
 * then binds to the next wind chime it rings at. Rung at the chime a creature already keeps to, it frees it from that chime.
 */
public class TendingBellItem extends Item
{
    public TendingBellItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    public static boolean isBell(ItemStack stack)
    {
        return stack.getItem() instanceof TendingBellItem;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand)
    {
        if (!(target instanceof Abomination body) || !body.isAlive())
            return InteractionResult.PASS;
        if (!body.answersTo(player))
        {
            if (!player.level().isClientSide())
                player.sendOverlayMessage(Component.translatable("voidheart.jar.not_yours"));
            return InteractionResult.FAIL;
        }
        if (!(player.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer viewer))
            return InteractionResult.SUCCESS;

        if (player.isSecondaryUseActive() && body.keepsHome())
            takeNote(level, player.getItemInHand(hand), player, body);
        else
        {
            // Cleaned to what the ring can hold, since a name from an anvil or a command may run past it
            var name = body.getCustomName() != null ? AbominationRoster.cleanName(body.getCustomName().getString()) : "";
            ServerPlayNetworking.send(viewer, new BellPayloads.Open(body.getId(), body.combat(), body.movement(), body.keepsHome(), name));
            ring(level, body.position(), 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Takes up a guardian or labourer's note on the bell, to bind it to the next wind chime the bell rings at. */
    private static void takeNote(ServerLevel level, ItemStack bell, Player player, Abomination body)
    {
        // Held in the hand, so changed in place
        var name = body.getCustomName() != null ? body.getCustomName().getString() : body.getName().getString();
        bell.set(VoidHeartDataComponents.BELL_NOTE, new BellNote(body.getUUID(), name));
        say(player, Component.translatable("voidheart.bell.taken", name));
        ring(level, body.position(), 1.3F);
    }

    /**
     * What its maker picked on the ring for a creature, which still has to answer to them, stand within {@link AbominationBalance#TEND_REACH} of them,
     * and be tended with a bell in either hand.
     */
    public static void tend(ServerPlayer player, BellPayloads.Tend tend)
    {
        var level = player.level();
        var bell = isBell(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem();
        if (!isBell(bell) || !(level.getEntity(tend.entity()) instanceof Abomination body) || !body.isAlive() || !body.answersTo(player)
            || body.distanceTo(player) > AbominationBalance.TEND_REACH)
            return;

        tend.combat().ifPresent(combat ->
        {
            body.setCombat(combat);
            var stance = "voidheart.abomination.combat." + combat.getSerializedName();
            say(player, Component.translatable("voidheart.bell.combat", Component.translatable(stance), Component.translatable(stance + ".desc")));
            ring(level, body.position(), 1.6F + combat.ordinal() * 0.15F);
        });
        tend.movement().filter(movement -> !body.keepsHome()).ifPresent(movement ->
        {
            body.setMovement(movement);
            say(player, Component.translatable("voidheart.abomination.movement." + movement.getSerializedName()));
            ring(level, body.position(), 1.4F + movement.ordinal() * 0.15F);
        });
        tend.name().ifPresent(name ->
        {
            body.rename(name);
            say(player, body.getCustomName() == null ? Component.translatable("voidheart.bell.unnamed")
                    : Component.translatable("voidheart.bell.named", body.getCustomName()));
            ring(level, body.position(), 1.0F);
        });
        if (tend.note() && body.keepsHome())
            takeNote(level, bell, player, body);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var state = level.getBlockState(context.getClickedPos());
        if (!(state.getBlock() instanceof WindChimeBlock))
            return InteractionResult.PASS;
        var stack = context.getItemInHand();
        var player = context.getPlayer();
        var note = stack.get(VoidHeartDataComponents.BELL_NOTE);
        if (!(level instanceof ServerLevel server) || player == null)
            return InteractionResult.SUCCESS;
        if (note == null)
        {
            say(player, Component.translatable("voidheart.bell.no_note"));
            return InteractionResult.SUCCESS;
        }
        var tile = WindChimes.at(level, WindChimeBlock.base(context.getClickedPos(), state));
        if (tile == null)
            return InteractionResult.FAIL;
        if (!(server.getEntity(note.body()) instanceof Abomination body) || !body.isAlive() || !body.keepsHome())
        {
            say(player, Component.translatable("voidheart.bell.unheard", note.name()));
            return InteractionResult.FAIL;
        }
        if (!body.answersTo(player))
        {
            say(player, Component.translatable("voidheart.jar.not_yours"));
            return InteractionResult.FAIL;
        }
        if (tile.getBlockPos().equals(body.chime()))
        {
            body.unbindChime();
            stack.remove(VoidHeartDataComponents.BELL_NOTE);
            say(player, Component.translatable("voidheart.bell.unbound", note.name()));
            ring(server, tile.ringCenter(), 1.1F);
            return InteractionResult.SUCCESS;
        }
        if (tile.ringCenter().distanceTo(body.position()) > AbominationBalance.BELL_REACH)
        {
            say(player, Component.translatable("voidheart.bell.too_far", note.name()));
            return InteractionResult.FAIL;
        }
        body.bindChime(tile);
        stack.remove(VoidHeartDataComponents.BELL_NOTE);
        say(player, Component.translatable("voidheart.bell.bound", note.name()));
        ring(server, tile.ringCenter(), 1.3F);
        return InteractionResult.SUCCESS;
    }

    /** Rung at nothing while sneaking, it lets go of the note it carries. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || !stack.has(VoidHeartDataComponents.BELL_NOTE))
            return InteractionResult.PASS;
        if (!level.isClientSide())
        {
            stack.remove(VoidHeartDataComponents.BELL_NOTE);
            say(player, Component.translatable("voidheart.bell.forgot"));
        }
        return InteractionResult.SUCCESS;
    }

    private static void say(Player player, Component message)
    {
        player.sendOverlayMessage(message);
    }

    private static void ring(ServerLevel level, Vec3 at, float pitch)
    {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.5F, pitch);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var note = stack.get(VoidHeartDataComponents.BELL_NOTE);
        if (note != null)
            tooltip.accept(Component.translatable("voidheart.bell.carries", note.name()).withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("voidheart.tending_bell.combat").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("voidheart.tending_bell.chime").withStyle(ChatFormatting.DARK_GRAY));
    }
}
