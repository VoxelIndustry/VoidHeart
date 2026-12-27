package net.voxelindustry.voidheart.common.content.star.litany;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.BossLitanies;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.LitanyCast;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Stellar Fangs: Fiery and a Bolt, tempered Deep so they go through what they strike and Clear so they spare the caster's own. Splinters of the star the staff
 * answers to rise one after another round its head and leave for whatever hunts nearby ({@link StellarFang}). The staff pays only to show the star; what
 * they burn with is the star's own brilliance, and what they are is its making ({@link FangMaking}).
 */
public final class StellarFangsLitany implements LitanyCast
{
    public static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "stellar_fangs");

    public static final StellarFangsLitany INSTANCE = new StellarFangsLitany();

    public static final int COST     = 200;
    public static final int COOLDOWN = 8 * 20;

    // As the litany is first shown, on a Greater slate: Deep over the Fiery and the Clear, the Bolt under both
    //   D D D D .
    //   F F . C C
    //   . F F C C
    //   B B B C .
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(DEEP, 0, 0, 0),
            new Placement(FIERY, 0, 1, 0),
            new Placement(CLEAR, 3, 1, 0),
            new Placement(BOLT, 0, 3, 0)));

    private StellarFangsLitany()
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
        return StarDraw.refusal(level, caster, star -> FangMaking.of(star).draws());
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var link = StarDraw.link(caster);
        var star = act == null || link == null ? null : StarDraw.draw(level, caster, drawn -> FangMaking.of(drawn).draws());
        if (star == null)
            return;
        boolean right = (hand == InteractionHand.MAIN_HAND) == (caster.getMainArm() == HumanoidArm.RIGHT);
        var volley = new StellarFang.Volley(act, caster, link.owner(), FangMaking.of(star), level.getGameTime());
        for (int slot = 0; slot < volley.making().fangs(); slot++)
            level.addFreshEntity(new StellarFang(level, volley, slot, right, AssaultStaff.firing(caster) != null, (float) star.trait(StarTrait.HEAT)));
        if (caster instanceof ServerPlayer player)
            Milestone.STELLAR_FANGS.reach(player);
    }
}
