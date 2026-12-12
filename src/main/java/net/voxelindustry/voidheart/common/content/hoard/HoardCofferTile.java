package net.voxelindustry.voidheart.common.content.hoard;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A coffer in a pocket, its memoriam bundle adding room to that pocket's hoard, or once its pocket's owner has widened it, to their covenant's. It
 * holds nothing itself: the hoard is kept as data, so the pocket can stay unloaded. Its fill shows how full the hoard is.
 */
public class HoardCofferTile extends TileBase
{
    private static final int FILL_SYNC_PERIOD = 20;

    @Getter
    private ItemStack bundle = ItemStack.EMPTY;
    /** The hoard its room was last given to, synced so clients know whether it adds room. */
    @Nullable
    private HoardKey registered;
    /** The covenant its pocket's owner widened it to, or null while it is kept for them. */
    @Getter
    @Nullable
    private UUID widenedTo;
    /** How full the pocket's hoard is, from 0 to 1 and past 1 when it is kept over its room, as last sent to clients. */
    @Getter
    private float fill;

    public HoardCofferTile(BlockPos pos, BlockState state)
    {
        super(HoardContent.HOARD_COFFER_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, HoardCofferTile coffer)
    {
        if (level instanceof ServerLevel serverLevel && level.getGameTime() % FILL_SYNC_PERIOD == 0)
        {
            // Its placer may have left the covenant it was widened to, or left and joined it again while the coffer stood unloaded, its room
            // having been taken out of the covenant's hoard meanwhile
            var target = coffer.target().orElse(null);
            if (!Objects.equals(coffer.registered, target)
                    || target != null && PocketHoard.get(serverLevel.getServer()).of(target).cofferAt(pos) != coffer.capacity())
                coffer.register();
            coffer.updateFill();
            coffer.showLook();
        }
    }

    /**
     * @return whether the bundle is a memoriam bundle a coffer can take. Coffers set with a rubrum bundle before memoriam replaced it keep their
     * room until that bundle is taken out, since {@link #capacity()} only reads the bundle's size.
     */
    public static boolean fits(ItemStack stack)
    {
        return kindOf(stack) == CrystalKind.MEMORIAM;
    }

    /**
     * @return the kind of crystal the bundle is, or null if it is no bundle
     */
    @Nullable
    public static CrystalKind kindOf(ItemStack stack)
    {
        var block = CrystalBundles.bundleOf(stack);
        return block == null ? null : CrystalBundles.kindOfBundle(block);
    }

    /**
     * @return the owner of the pocket the coffer stands in, if it stands in one
     */
    public Optional<UUID> pocketOwner()
    {
        if (!(level instanceof ServerLevel serverLevel) || !serverLevel.dimension().equals(VoidHeart.VOID_WORLD_KEY))
            return Optional.empty();
        return VoidPocketState.getVoidPocketState(serverLevel).ownerAt(worldPosition);
    }

    /**
     * @return whether its bundle adds room to a pocket's hoard, known on clients too since the owner it registered with is synced
     */
    public boolean addsRoom()
    {
        return registered != null;
    }

    /**
     * @return the hoard its room is given to, if any
     */
    public Optional<HoardKey> registeredTo()
    {
        return Optional.ofNullable(registered);
    }

    /**
     * @return the hoard its room goes to: its pocket owner's, their covenant's once widened, or none without a bundle, outside a pocket or once they
     * have left that covenant
     */
    private Optional<HoardKey> target()
    {
        if (bundle.isEmpty() || !(level instanceof ServerLevel serverLevel))
            return Optional.empty();
        var owner = pocketOwner().orElse(null);
        return Widening.keyOf(serverLevel.getServer(), owner, widenedTo).filter(key -> owner != null && withinLimit(serverLevel, key, owner));
    }

    /**
     * @return the most coffers that add room in a pocket of that owner, more once they have studied wider ones
     */
    public static int limitOf(MinecraftServer server, UUID owner)
    {
        return HoardBalance.cofferLimit(Knowledge.hasCompleted(server, owner, Blueprints.WIDE_COFFERS));
    }

    /**
     * @return whether the coffer may add room to that hoard: it already does, or its pocket has fewer coffers adding room than its owner may use. A
     * coffer set before the limit stays counted, so only the ones placed past it add nothing.
     */
    private boolean withinLimit(ServerLevel serverLevel, HoardKey key, UUID owner)
    {
        var server = serverLevel.getServer();
        var hoards = PocketHoard.get(server);
        if (hoards.of(key).cofferAt(worldPosition) > 0 || registered != null && hoards.of(registered).cofferAt(worldPosition) > 0)
            return true;
        var pockets = VoidPocketState.getVoidPocketState(serverLevel);
        // A record whose coffer is gone from a loaded spot is left over, and takes no place
        return hoards.cofferCountIn(pos -> pockets.ownerAt(pos).filter(owner::equals).isPresent()
                && (!serverLevel.isLoaded(pos) || serverLevel.getBlockEntity(pos) instanceof HoardCofferTile), worldPosition) < limitOf(server, owner);
    }

    /**
     * @return whether it has a bundle and a hoard to serve, yet adds no room because its pocket has all the coffers its owner may use
     */
    public boolean heldBack()
    {
        if (registered != null || bundle.isEmpty() || !(level instanceof ServerLevel serverLevel))
            return false;
        var owner = pocketOwner().orElse(null);
        return owner != null && Widening.keyOf(serverLevel.getServer(), owner, widenedTo).isPresent();
    }

    /**
     * Flips it between its pocket owner and their covenant, for a player who sneak-clicked it.
     */
    public void toggleWidening(ServerPlayer player)
    {
        if (pocketOwner().isEmpty())
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".hoard_coffer.outside"));
            return;
        }
        var outcome = Widening.toggle(player, pocketOwner().orElse(null), widenedTo);
        if (!outcome.changed())
            return;
        widenedTo = outcome.widenedTo();
        register();
        updateFill();
        showLook();
        setChanged();
        sync();
    }

    /**
     * Shows whom it serves, lit while it adds room to a hoard.
     */
    private void showLook()
    {
        CovenantLook.show(level, worldPosition, widenedTo != null, registered != null && capacity() > 0);
    }

    public long capacity()
    {
        var block = CrystalBundles.bundleOf(bundle);
        var size = block == null ? null : CrystalBundles.sizeOf(block);
        return size == null ? 0 : HoardBalance.cofferCapacity(size);
    }

    public void setBundle(ItemStack bundle)
    {
        this.bundle = bundle.isEmpty() ? ItemStack.EMPTY : bundle.copyWithCount(1);
        register();
        updateFill();
        setChanged();
        sync();
    }

    /**
     * Tells the hoard it serves how much room this coffer adds, and forgets it in a hoard it no longer serves.
     */
    private void register()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return;

        var hoards = PocketHoard.get(serverLevel.getServer());
        var now = target().orElse(null);
        if (registered != null && !registered.equals(now))
            hoards.of(registered).setCoffer(worldPosition, 0);
        var changed = !Objects.equals(registered, now);
        registered = now;
        if (registered != null)
            hoards.of(registered).setCoffer(worldPosition, capacity());
        showLook();
        if (changed)
        {
            setChanged();
            sync();
        }
    }

    private void updateFill()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return;

        var next = 0F;
        if (registered != null && !bundle.isEmpty())
        {
            var hoard = PocketHoard.get(serverLevel.getServer()).of(registered);
            // Not capped at 1, so a hoard kept over its room after a coffer breaks shows as over it
            next = hoard.capacity() == 0 ? 0 : hoard.total() / (float) hoard.capacity();
        }
        if (Math.abs(next - fill) > 0.005F)
        {
            fill = next;
            sync();
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel serverLevel && registered != null)
            PocketHoard.get(serverLevel.getServer()).of(registered).setCoffer(pos, 0);
        if (!bundle.isEmpty())
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, bundle);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        bundle = tag.read("bundle", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        // Coffers from before covenants named only the pocket owner they gave room to
        registered = tag.read("registered", HoardKey.CODEC).or(() -> tag.read("owner", UUIDUtil.CODEC).map(HoardKey::personal)).orElse(null);
        widenedTo = tag.read("widened_to", UUIDUtil.CODEC).orElse(null);
        fill = tag.getFloatOr("fill", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.store("bundle", ItemStack.OPTIONAL_CODEC, bundle);
        if (registered != null)
            tag.store("registered", HoardKey.CODEC, registered);
        if (widenedTo != null)
            tag.store("widened_to", UUIDUtil.CODEC, widenedTo);
        tag.putFloat("fill", fill);
        super.saveAdditional(tag);
    }
}
