package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.sanctum.BilePool;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Bile: Suffering as a Burst, Wrung and Fouled. Where the caster looks, the Sanctum's bile spreads in a pool that wounds every creature standing in it, the
 * caster spared, and each wound feeds the caster a little.
 */
public final class BileLitany implements LitanyCast
{
    public static final BileLitany INSTANCE = new BileLitany();

    // Fouled off the burst's arm, Suffering under the burst and Wrung beside the Suffering
    //   . B . O .
    //   B B B O O
    //   . B . . O
    //   . S S W .
    //   S S W W W
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(BURST, 0, 0, 0),
            new Placement(SUFFERING, 0, 3, 0),
            new Placement(WRUNG, 2, 3, 0),
            new Placement(FOULED, 3, 0, 1)));

    public static final int    COST     = 150;
    public static final int    COOLDOWN = 100;
    public static final double REACH    = 16;
    public static final int    BILE_RGB = 0x9BC23A;

    private BileLitany()
    {
    }

    @Override
    public int cost(Level level)
    {
        return COST;
    }

    @Override
    public int demand()
    {
        return COST;
    }

    @Override
    public Rune example()
    {
        return ARRANGEMENT;
    }

    @Override
    public int cooldown()
    {
        return COOLDOWN;
    }

    /** Where the bile pools: on the floor under what the caster looks at, or nowhere over a drop or open sky. */
    static @Nullable Vec3 landing(ServerLevel level, Player caster)
    {
        var sight = BossLitanies.sight(level, caster, REACH);
        return BilePool.floorUnder(level, sight.creature() != null ? sight.creature().position() : sight.point());
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return landing(level, caster) == null ? "groundless" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var at = landing(level, caster);
        if (at == null)
            return;
        BilePool.pour(level, caster, at);
        BossLitanies.drawLine(level, BILE_RGB, caster.getEyePosition().add(caster.getLookAngle().scale(0.6)), at, 0.6, 0.12F, 10);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1, 0.5F);
    }
}
