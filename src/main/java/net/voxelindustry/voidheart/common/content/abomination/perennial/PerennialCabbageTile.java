package net.voxelindustry.voidheart.common.content.abomination.perennial;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.BuiltInForm;
import net.voxelindustry.voidheart.common.content.abomination.Perennials;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import org.jspecify.annotations.Nullable;

/**
 * What a Perennial Cabbage grows back: the seed planted in it, how long it has grown while fed, and until when a bottle of Quickened Blood poured on it
 * feeds a flesh one. An earth cabbage feeds on light or water over soil, a flesh one on a death near it; unfed it waits, never wilting.
 */
public class PerennialCabbageTile extends net.voxelindustry.steamlayer.tile.TileBase
{
    public static final int LAST_STAGE = 3;
    /** How long its leaves take to peel back before its creature climbs out. */
    public static final int PEEL_TICKS = 24;

    private @Nullable PerennialSeed seed;
    private int growth;
    private long fedUntil;
    private boolean fed;
    /** When its leaves began to peel back, or -1 while closed; sent to clients to draw the opening. */
    private long peelStart = -1;

    public PerennialCabbageTile(BlockPos pos, BlockState state)
    {
        super(AbominationContent.PERENNIAL_CABBAGE_TILE, pos, state);
    }

    public @Nullable PerennialSeed seed()
    {
        return seed;
    }

    public void plant(PerennialSeed seed)
    {
        this.seed = seed;
        setChanged();
        sync();
    }

    public long peelStart()
    {
        return peelStart;
    }

    /** Whether it was fed when it last looked. */
    public boolean fed()
    {
        return fed;
    }

    /** A bottle of Quickened Blood counts as a death near it, for as long as one would feed it. */
    void pour(ServerLevel level)
    {
        fedUntil = level.getGameTime() + GlebeBalance.CARRION_TICKS;
        setChanged();
    }

    void tick(ServerLevel level, BlockState state)
    {
        if (seed == null)
            return;
        if (peelStart < 0 && level.getGameTime() % AbominationBalance.PERENNIAL_STEP_TICKS != 0)
            return;
        int total = AbominationBalance.perennialTicks(seed.size());
        if (peelStart >= 0)
        {
            // Peeled back, the creature climbs out, or the leaves close again if something came to stand in its way
            if (level.getGameTime() - peelStart >= PEEL_TICKS && !Perennials.regrow(level, seed, worldPosition))
            {
                peelStart = -1;
                level.setBlock(worldPosition, state.setValue(PerennialCabbageBlock.PEELING, false).setValue(PerennialCabbageBlock.HEAVING, true), 3);
                sync();
            }
            return;
        }
        if (growth >= total)
        {
            if (Perennials.canRegrow(level, seed, worldPosition))
            {
                peelStart = level.getGameTime();
                level.setBlock(worldPosition, state.setValue(PerennialCabbageBlock.PEELING, true).setValue(PerennialCabbageBlock.HEAVING, false), 3);
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ROOTED_DIRT_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 1, 0.6F);
                sync();
            }
            else if (!state.getValue(PerennialCabbageBlock.HEAVING))
                level.setBlock(worldPosition, state.setValue(PerennialCabbageBlock.HEAVING, true), 3);
            return;
        }
        fed = fedHere(level, state);
        if (!fed)
            return;
        growth += AbominationBalance.PERENNIAL_STEP_TICKS;
        int stage = Math.min(LAST_STAGE, growth * (LAST_STAGE + 1) / total);
        if (stage != state.getValue(PerennialCabbageBlock.STAGE))
            level.setBlock(worldPosition, state.setValue(PerennialCabbageBlock.STAGE, stage), 3);
        setChanged();
    }

    private boolean fedHere(ServerLevel level, BlockState state)
    {
        var glebe = GlebeState.get(level);
        if (state.getValue(PerennialCabbageBlock.FLESH))
            return level.getGameTime() < fedUntil || glebe.groundFed(level, worldPosition, Allele.CARRION);
        return glebe.groundFed(level, worldPosition, Allele.LIGHT) || glebe.groundFed(level, worldPosition, Allele.WATER);
    }

    /** How far it has grown, as a share of its whole growth. */
    public float grown()
    {
        return seed == null ? 0 : Math.min(1, growth / (float) AbominationBalance.perennialTicks(seed.size()));
    }

    /** Sets its leaves peeling back from a moment, as opening does, without its creature climbing out, for review and tests of its look. */
    public void showPeeling(long since)
    {
        peelStart = since;
        sync();
    }

    /** Sets how far it has grown, as a share of its whole growth, for review and tests of its look. */
    public void grownTo(float share)
    {
        if (seed != null)
            growth = Math.round(AbominationBalance.perennialTicks(seed.size()) * Math.clamp(share, 0, 1));
        setChanged();
    }

    /** Brings it to the edge of opening, for review and tests. */
    public void ripen()
    {
        if (seed != null)
            growth = AbominationBalance.perennialTicks(seed.size());
        setChanged();
    }

    public static boolean fleshOf(PerennialSeed seed)
    {
        return seed.form().kind() == BuiltInForm.FLESH;
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.storeNullable("Seed", PerennialSeed.CODEC, seed);
        output.putInt("Growth", growth);
        output.putLong("FedUntil", fedUntil);
        output.putLong("PeelStart", peelStart);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        seed = input.read("Seed", PerennialSeed.CODEC).orElse(null);
        growth = input.getIntOr("Growth", 0);
        fedUntil = input.getLongOr("FedUntil", 0);
        peelStart = input.getLongOr("PeelStart", -1);
    }
}
