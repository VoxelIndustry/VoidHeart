package net.voxelindustry.voidheart.common.content.door;

import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTeleportLock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jetbrains.annotations.Nullable;

public class VoidKeyItem extends Item
{
    public VoidKeyItem(Properties properties)
    {
        super(properties
                .rarity(Rarity.UNCOMMON)
                .stacksTo(1));
    }

    /**
     * A door handles a plain click before the item in hand, opening instead. So a blank key binds to a void door in the pocket, and a bound key
     * links any other door, ahead of the door's own use, without the player having to sneak.
     */
    public static InteractionResult useBeforeDoor(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        var stack = player.getItemInHand(hand);
        // Adventure mode keeps the item's own rule, so a key only acts there through a sneaking use
        if (player.isSpectator() || !player.getAbilities().mayBuild || !(stack.getItem() instanceof VoidKeyItem key))
            return InteractionResult.PASS;
        var pos = hit.getBlockPos();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock))
            return InteractionResult.PASS;
        var binding = state.getBlock() == VoidHeartBlocks.VOID_DOOR && key.isBlank(stack) && level.dimension().equals(VoidHeart.VOID_WORLD_KEY);
        // A door the key already leads through opens to be walked into, and a dungeon's doors open as ever: sneaking still links or tells why not
        var linking = state.getBlock() != VoidHeartBlocks.VOID_DOOR && !key.isBlank(stack) && !DungeonTeleportLock.isLocked(player)
                && !leadsTo(level, pos, state, stack);
        if (!binding && !linking)
            return InteractionResult.PASS;
        var result = key.useOn(new UseOnContext(player, hand, hit));
        // Refused a door of someone else's pocket, the key leaves it to open as it would
        return result == InteractionResult.FAIL ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    /**
     * Whether the door is already linked to the key's void door. Only the server knows the links, so a client asks the server by sending the use.
     */
    private static boolean leadsTo(Level level, BlockPos pos, BlockState state, ItemStack stack)
    {
        var link = stack.get(VoidHeartDataComponents.DOOR_LINK);
        if (link == null || !(level instanceof ServerLevel serverLevel))
            return false;
        var lower = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        return VoidDoorLinks.get(serverLevel.getServer()).getVoidDoor(GlobalPos.of(level.dimension(), lower)).filter(link.doorPos()::equals).isPresent();
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        BlockPos pos = context.getClickedPos();
        Level world = context.getLevel();
        BlockState state = world.getBlockState(pos);
        ItemStack stack = context.getItemInHand();

        if (state.getBlock() == VoidHeartBlocks.VOID_DOOR)
        {
            if (isBlank(stack) && !world.isClientSide() && world.dimension().equals(VoidHeart.VOID_WORLD_KEY))
            {
                if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER)
                    pos = pos.below();
                var owner = VoidPocketState.getVoidPocketState(world).ownerAt(pos);
                var player = context.getPlayer();
                if (owner.isEmpty() || player == null || !owner.get().equals(player.getUUID()))
                {
                    if (player != null)
                        player.sendOverlayMessage(Component.translatable(VoidHeart.MODID + ".void_key.not_your_pocket"));
                    return InteractionResult.FAIL;
                }
                setDoor(stack, (ServerLevel) world, pos, player);
            }
        }
        else if (state.getBlock() instanceof DoorBlock)
        {
            if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER)
                pos = pos.below();
            if (!isBlank(stack) && world instanceof ServerLevel serverLevel)
            {
                if (context.getPlayer() == null || !DungeonTeleportLock.refuse(context.getPlayer()))
                    linkDoor(stack, serverLevel, pos, context.getPlayer(), context.getClickLocation());
                return InteractionResult.SUCCESS;
            }
        }
        return super.useOn(context);
    }

    private boolean isBlank(ItemStack stack)
    {
        return !stack.has(VoidHeartDataComponents.DOOR_LINK);
    }

    private void setDoor(ItemStack stack, ServerLevel world, BlockPos pos, Player player)
    {
        if (!(world.getBlockEntity(pos) instanceof VoidDoorTile door))
            return;

        stack.set(VoidHeartDataComponents.DOOR_LINK, new VoidHeartDataComponents.DoorLink(pos, door.getId()));

        // The door's void breathes out up both halves as the key takes it in
        world.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 40, 0.25, 0.6, 0.25, 0.05);
        world.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 0.7F);
        player.sendOverlayMessage(Component.translatable(VoidHeart.MODID + ".void_key.bound"));
    }

    private void linkDoor(ItemStack stack, ServerLevel world, BlockPos pos, @Nullable Player player, net.minecraft.world.phys.Vec3 touch)
    {
        ServerLevel voidWorld = world.getServer().getLevel(VoidHeart.VOID_WORLD_KEY);
        var link = stack.get(VoidHeartDataComponents.DOOR_LINK);

        // The bound void door was broken or replaced since the key was made
        if (!(voidWorld.getBlockEntity(link.doorPos()) instanceof VoidDoorTile door) || !door.getId().equals(link.doorId()))
        {
            if (player != null)
                player.sendOverlayMessage(Component.translatable(VoidHeart.MODID + ".void_door_missing"));
            return;
        }

        VoidDoorLinks.get(world.getServer()).link(GlobalPos.of(world.dimension(), pos), link.doorPos());
        DoorSights.scanSoon();
        DoorGuises.linked(world, pos, touch);
        world.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 0.5F);
        world.playSound(null, pos, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.25F, 1.6F);

        if (player != null)
            player.sendOverlayMessage(Component.translatable(VoidHeart.MODID + ".void_door_linked"));
    }
}
