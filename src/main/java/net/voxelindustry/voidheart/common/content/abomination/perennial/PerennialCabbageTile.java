package net.voxelindustry.voidheart.common.content.abomination.perennial;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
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
public class PerennialCabbageTile extends BlockEntity
{
    public static final int LAST_STAGE = 3;

    private @Nullable PerennialSeed seed;
    private int growth;
    private long fedUntil;
    private boolean fed;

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
        if (seed == null || level.getGameTime() % AbominationBalance.PERENNIAL_STEP_TICKS != 0)
            return;
        int total = AbominationBalance.perennialTicks(seed.size());
        if (growth >= total)
        {
            boolean opened = Perennials.regrow(level, seed, worldPosition);
            if (!opened && !state.getValue(PerennialCabbageBlock.HEAVING))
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
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        seed = input.read("Seed", PerennialSeed.CODEC).orElse(null);
        growth = input.getIntOr("Growth", 0);
        fedUntil = input.getLongOr("FedUntil", 0);
    }
}
