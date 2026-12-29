package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Blessing;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * The Nuncio's Blessing, taught by an overgrowth's Nuncio: an Offering as a Touch, Verdant and Wrung. The creature the caster looks at bears two eggs over its
 * head for a while, and dying under them gets up as two half its size, which fight for the caster ({@link Blessing}).
 */
public final class NuncioBlessingLitany implements LitanyCast
{
    public static final NuncioBlessingLitany INSTANCE = new NuncioBlessingLitany();

    // The Touch held in the Offering as an eye in a palm, Verdant beside the Offering and Wrung under it
    //   O T O . V
    //   O O O V V
    //   . W . V .
    //   W W W . .
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(OFFERING, 0, 0, 0),
            new Placement(TOUCH, 1, 0, 0),
            new Placement(VERDANT, 3, 0, 0),
            new Placement(WRUNG, 0, 2, 0)));

    public static final int    COST     = 120;
    public static final int    COOLDOWN = 300;
    public static final double REACH    = 16;

    private NuncioBlessingLitany()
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
    public int cooldown()
    {
        return COOLDOWN;
    }

    @Override
    public Rune example()
    {
        return ARRANGEMENT;
    }

    private static @Nullable LivingEntity looked(ServerLevel level, Player caster)
    {
        var creature = BossLitanies.sight(level, caster, REACH).creature();
        return creature == null || !creature.isAlive() ? null : creature;
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        var creature = looked(level, caster);
        return creature == null ? "nobody_to_bless" : Blessing.bears(creature) ? null : "bears_no_twins";
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var creature = looked(level, caster);
        if (creature == null || !Blessing.bears(creature))
            return;
        Blessing.lay(level, caster, creature);
        var from = caster.getEyePosition().add(caster.getLookAngle().scale(1.2)).add(0, -0.3, 0);
        BossLitanies.drawLine(level, RuneCasting.rgb(OFFERING), from, creature.getBoundingBox().getCenter(), 0.6, 0.18F, 12);
        level.playSound(null, creature.getX(), creature.getY(), creature.getZ(), VoidHeartSounds.NUNCIO_BLESSED, SoundSource.PLAYERS, 1, 1);
    }
}
