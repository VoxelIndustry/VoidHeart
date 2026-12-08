package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * Holds which mob a frozen effigy keeps, and wakes it: once a player comes near, the ice cracks for {@link #CRACK_TICKS}, then shatters. It wakes once.
 */
public class FrozenEffigyTile extends TileBase
{
    public static final double WAKE_RANGE = 4;
    public static final int CRACK_TICKS = 20;
    public static final DungeonMob DEFAULT_MOB = DungeonMob.VOID_SKELETON;
    public static final long NOT_CRACKING = -1;

    private static final int CHECK_INTERVAL = 5;
    private static final int CRACKLE_INTERVAL = 5;
    private static final float CRACKLE_PITCH = 0.5F;

    private DungeonMob mob = DEFAULT_MOB;
    private long crackStart = NOT_CRACKING;
    /** On the client, its own game time when it first saw the ice crack, since its clock can trail the server's. */
    private long crackSeen = NOT_CRACKING;

    public FrozenEffigyTile(BlockPos pos, BlockState state)
    {
        super(RimeContent.EFFIGY_TILE, pos, state);
    }

    public DungeonMob mob()
    {
        return mob;
    }

    /**
     * Set as the dungeon is written, before anyone can see it.
     */
    public void hold(DungeonMob mob)
    {
        this.mob = mob;
        setChanged();
    }

    public long crackStart()
    {
        return crackStart;
    }

    /**
     * Ticks since this client saw the ice start cracking, or -1 while it is whole.
     */
    public float crackingFor(long clientTime, float partialTick)
    {
        if (crackStart == NOT_CRACKING)
        {
            crackSeen = NOT_CRACKING;
            return -1;
        }
        if (crackSeen == NOT_CRACKING)
            crackSeen = clientTime;
        return clientTime - crackSeen + partialTick;
    }

    void tickServer(ServerLevel level)
    {
        long now = level.getGameTime();
        var pos = getBlockPos();
        if (crackStart == NOT_CRACKING)
        {
            if ((now + pos.asLong()) % CHECK_INTERVAL != 0 || level.getDifficulty() == Difficulty.PEACEFUL)
                return;
            var player = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, WAKE_RANGE, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
            if (player == null)
                return;
            crackStart = now;
            setChanged();
            sync();
        }

        long cracking = now - crackStart;
        if (cracking % CRACKLE_INTERVAL == 0)
            level.playSound(null, pos.above(), VoidHeartSounds.EFFIGY_CRACK, SoundSource.BLOCKS, 0.8F, CRACKLE_PITCH + level.getRandom().nextFloat() * 0.3F);
        if (cracking >= CRACK_TICKS)
            FrozenEffigyBlock.shatter(level, pos, null);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        mob = input.getString("mob").map(FrozenEffigyTile::parse).orElse(DEFAULT_MOB);
        crackStart = input.getLongOr("crack", NOT_CRACKING);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putString("mob", mob.name());
        if (crackStart != NOT_CRACKING)
            output.putLong("crack", crackStart);
    }

    private static DungeonMob parse(String name)
    {
        try
        {
            return DungeonMob.valueOf(name);
        }
        catch (IllegalArgumentException e)
        {
            return DEFAULT_MOB;
        }
    }
}
