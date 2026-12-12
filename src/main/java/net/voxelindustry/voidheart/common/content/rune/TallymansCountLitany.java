package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Tallyman's Count: Stillness as a Touch, Still and Searing. Five strokes of the script hang over the creature the caster looks at and go out one by one;
 * when the last is gone a tall stroke rises over where it stands and comes down there, missing it if it moved. It works best on what cannot move.
 */
public final class TallymansCountLitany implements LitanyCast
{
    public static final TallymansCountLitany INSTANCE = new TallymansCountLitany();

    // Searing under the Stillness, the Touch beside it and Still down the Touch's other side
    //   S S T L .
    //   S S . L .
    //   R . . L .
    //   R R . . .
    //   . . . . .
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(STILLNESS, 0, 0, 0),
            new Placement(TOUCH, 2, 0, 0),
            new Placement(STILL, 3, 0, 1),
            new Placement(SEARING, 0, 2, 0)));

    public static final int    COST     = 80;
    public static final int    COOLDOWN = 60;
    public static final double REACH    = 16;

    /** The count hanging over each creature. */
    private static final Map<UUID, TallyMark> COUNTS = new ConcurrentHashMap<>();

    private TallymansCountLitany()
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

    private static @Nullable LivingEntity marked(ServerLevel level, Player caster)
    {
        var creature = BossLitanies.sight(level, caster, REACH).creature();
        if (creature == null || !creature.isAlive())
            return null;
        // One count over a creature at a time, wherever it lags behind it
        var count = COUNTS.get(creature.getUUID());
        if (count != null && !count.countsDown(creature))
        {
            COUNTS.remove(creature.getUUID(), count);
            count = null;
        }
        return count != null ? null : creature;
    }

    /** Forgets every count, as the server stops. */
    static void forgetAll()
    {
        COUNTS.clear();
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return marked(level, caster) == null ? "no_mark" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var target = marked(level, caster);
        if (act == null || target == null)
            return;
        BossLitanies.drawLine(level, RuneCasting.rgb(STILLNESS), caster.getEyePosition().add(caster.getLookAngle().scale(0.6)),
                target.getBoundingBox().getCenter().add(0, target.getBbHeight() * 0.5 + 0.5, 0), 0.6, 0.1F, 10);
        COUNTS.put(target.getUUID(), TallyMark.litany(level, act, target));
    }
}
