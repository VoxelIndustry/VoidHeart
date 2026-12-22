package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Whom one block of a thicket lets through: its planter's side as it stood when the thicket rose, which its few seconds outlast nothing of. Clients are
 * told, since each works out its own player's way through, along with how the thicket looks, which each draws for itself.
 */
public class GlebeThicketTile extends BlockEntity
{
    private Set<UUID> side = Set.of();
    private Allele    temper = Allele.THORNED;
    private Allele    feed   = Allele.LIGHT;
    private boolean   alongX;
    private int       out;
    private int       up;
    private long      until;

    /** When this client first drew it, by which it grows, as the client's clock may trail the server's; -1 before. */
    public long seenAt = -1;

    public GlebeThicketTile(BlockPos pos, BlockState state)
    {
        super(GlebeContent.GLEBE_THICKET_TILE, pos, state);
    }

    /** Tells it as it rises whom it lets through and how it looks. */
    void raise(Set<UUID> side, Allele temper, Allele feed, boolean alongX, int out, int up, long until)
    {
        this.side = Set.copyOf(side);
        this.temper = temper;
        this.feed = feed;
        this.alongX = alongX;
        this.out = out;
        this.up = up;
        this.until = until;
        setChanged();
    }

    public Allele temper()
    {
        return temper;
    }

    public Allele feed()
    {
        return feed;
    }

    /** Whether its thicket's row runs east and west. */
    public boolean alongX()
    {
        return alongX;
    }

    /** How many columns it stands from its thicket's middle. */
    public int out()
    {
        return out;
    }

    /** How many blocks it stands over its column's foot. */
    public int up()
    {
        return up;
    }

    /** The game time at which it falls apart. */
    public long until()
    {
        return until;
    }

    /** Whether it lets the entity through. */
    public boolean passes(Entity entity)
    {
        return passes(side, entity);
    }

    /** Whether an entity is of a side: one of its players, a pet of theirs, or what one of them rides. */
    static boolean passes(Set<UUID> side, Entity entity)
    {
        if (side.contains(entity.getUUID()))
            return true;
        if (entity instanceof OwnableEntity pet && pet.getOwnerReference() != null && side.contains(pet.getOwnerReference().getUUID()))
            return true;
        var rider = entity.getControllingPassenger();
        return rider != null && side.contains(rider.getUUID());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.store("side", UUIDUtil.CODEC.listOf(), List.copyOf(side));
        output.putString("temper", temper.name());
        output.putString("feed", feed.name());
        output.putBoolean("along_x", alongX);
        output.putInt("out", out);
        output.putInt("up", up);
        output.putLong("until", until);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        side = input.read("side", UUIDUtil.CODEC.listOf()).map(Set::copyOf).orElse(Set.of());
        temper = allele(input.getStringOr("temper", ""), Locus.TEMPER, Allele.THORNED);
        feed = allele(input.getStringOr("feed", ""), Locus.FEED, Allele.LIGHT);
        alongX = input.getBooleanOr("along_x", false);
        out = input.getIntOr("out", 0);
        up = input.getIntOr("up", 0);
        until = input.getLongOr("until", 0);
    }

    private static Allele allele(String name, Locus locus, Allele otherwise)
    {
        return Allele.of(locus).stream().filter(allele -> allele.name().equals(name)).findFirst().orElse(otherwise);
    }
}
