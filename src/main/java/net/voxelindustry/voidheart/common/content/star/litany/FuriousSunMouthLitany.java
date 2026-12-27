package net.voxelindustry.voidheart.common.content.star.litany;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.BossLitanies;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.LitanyCast;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Furious Sun Mouth: Contravoid as a Beam, tempered Still, for the staff that must be held level while it opens, and Searing. A mouth opens before the staff's
 * head onto the star it answers to and pours it out ({@link SunMouth}). The staff pays only to open it; what it burns with is the star's own brilliance, and
 * what it does is its making ({@link MouthMaking}).
 */
public final class FuriousSunMouthLitany implements LitanyCast
{
    public static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "furious_sun_mouth");

    public static final FuriousSunMouthLitany INSTANCE = new FuriousSunMouthLitany();

    public static final int COST     = 1_000;
    public static final int COOLDOWN = 30 * 20;

    // As the litany is first shown, on a Greater slate: the Beam along the top with Still down from its end, the Contravoid under it and Searing at the foot
    //   B B B B T
    //   C . . . T
    //   C C C . T
    //   S . . . .
    //   S S . . .
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(BEAM, 0, 0, 0),
            new Placement(STILL, 4, 0, 1),
            new Placement(CONTRAVOID, 0, 1, 0),
            new Placement(SEARING, 0, 3, 0)));

    private FuriousSunMouthLitany()
    {
    }

    public static void register()
    {
        Litanies.cast(ID, INSTANCE);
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

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return StarDraw.refusal(level, caster, star -> MouthMaking.of(star).draws());
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var link = StarDraw.link(caster);
        var star = act == null || link == null ? null : StarDraw.draw(level, caster, drawn -> MouthMaking.of(drawn).draws());
        if (star == null)
            return;
        var mouth = new SunMouth(level, act, caster, link.owner(), MouthMaking.of(star), hand, AssaultStaff.firing(caster) != null, StarLook.of(star, Stars.now(level.getServer())));
        level.addFreshEntity(mouth);
        level.playSound(null, mouth.getX(), mouth.getY(), mouth.getZ(), VoidHeartSounds.SUN_MOUTH_OPENS, SoundSource.PLAYERS, 1, 1);
    }
}
