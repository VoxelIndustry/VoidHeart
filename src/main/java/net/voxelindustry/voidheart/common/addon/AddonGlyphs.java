package net.voxelindustry.voidheart.common.addon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.api.rune.ElementGlyph;
import net.voxelindustry.voidheart.api.rune.FormGlyph;
import net.voxelindustry.voidheart.api.rune.GlyphDefinition;
import net.voxelindustry.voidheart.api.rune.RuneEffect;
import net.voxelindustry.voidheart.api.rune.RuneEffectHandler;
import net.voxelindustry.voidheart.api.rune.TemperGlyph;
import net.voxelindustry.voidheart.api.rune.Tempering;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.rune.CustomEffects;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Glyphs;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneColour;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;
import net.voxelindustry.voidheart.common.content.rune.behaviour.ElementBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.FormBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.GlyphBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.TemperBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.TriggerBehaviour;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Turns an addon's glyphs and rune effects, given in the API's terms, into the mod's own.
 */
public final class AddonGlyphs
{
    private AddonGlyphs()
    {
    }

    public static Identifier register(Identifier id, GlyphDefinition definition)
    {
        var role = GlyphRole.valueOf(definition.role().name());
        var habit = definition.habit() == null ? null : CrystalHabit.valueOf(definition.habit().name());
        var delivery = definition.delivery() == null ? null : FormDelivery.valueOf(definition.delivery().name());
        GlyphBehaviour behaviour = switch (definition.behaviour())
        {
            case ElementGlyph element -> element(element);
            case FormGlyph form -> form(form);
            case TemperGlyph temper -> temper(temper);
            case null -> TriggerBehaviour.NONE;
        };
        Glyphs.registerAddon(id, role, habit, ComponentShape.of(definition.shape().toArray(String[]::new)), definition.counterpart(),
                definition.counterpart() != null, definition.weight(), delivery, behaviour);
        return id;
    }

    public static Identifier registerEffect(Identifier id, RuneEffectHandler handler)
    {
        CustomEffects.register(id, new CustomEffects.Handler()
        {
            @Override
            public void apply(RuneAct act, LivingEntity target, Entity direct, Vec3 heading, CompoundTag args)
            {
                handler.apply(new RuneEffectHandler.Landing(act.level(), act.caster(), target, direct, heading, tempering(act.tempering())), args);
            }

            @Override
            public Component describe(CompoundTag args)
            {
                return handler.describe(args);
            }
        });
        return id;
    }

    private static ElementBehaviour element(ElementGlyph element)
    {
        return new ElementBehaviour()
        {
            @Override
            public EssenceType essence()
            {
                if (element.essence() instanceof EssenceType type)
                    return type;
                throw new IllegalStateException("An element's essence must be one registered with VoidHeart, not " + element.essence());
            }

            @Override
            public boolean drawsLey()
            {
                return element.drawsLey();
            }

            @Override
            public int rgb()
            {
                return element.rgb();
            }

            @Override
            public List<RuneOutcome.Effect> landing(FormDelivery delivery, RuneTempering tempering, RuneColour colour, int link)
            {
                return effects(element.landing(net.voxelindustry.voidheart.api.rune.FormDelivery.valueOf(delivery.name()), tempering(tempering), link));
            }

            @Override
            public List<RuneOutcome.Effect> spread(RuneTempering tempering, boolean throat)
            {
                return effects(element.spread(tempering(tempering), throat));
            }

            @Override
            public List<RuneOutcome.Effect> pulse(RuneTempering tempering)
            {
                return effects(element.pulse(tempering(tempering)));
            }

            @Override
            public @Nullable Identifier opposed()
            {
                return element.opposed();
            }

            @Override
            public boolean undo(LivingEntity target)
            {
                return element.undo(target);
            }

            @Override
            public boolean actsOn(ServerLevel level, BlockPos pos, BlockState state)
            {
                return element.actsOn(level, pos, state);
            }

            @Override
            public void onBlock(ServerLevel level, BlockPos pos, BlockState state)
            {
                element.onBlock(level, pos, state);
            }

            @Override
            public boolean actsOn(ServerLevel level, ItemStack stack)
            {
                return element.actsOn(level, stack);
            }

            @Override
            public List<ItemEntity> onItem(ServerLevel level, ItemEntity item)
            {
                return element.onItem(level, item);
            }

            @Override
            public String toString()
            {
                return element.toString();
            }
        };
    }

    private static FormBehaviour form(FormGlyph form)
    {
        return new FormBehaviour()
        {
            @Override
            public RuneTempering temper(RuneTempering tempering)
            {
                return tempering(form.temper(tempering(tempering)));
            }

            @Override
            public List<RuneOutcome.Effect> amend(List<RuneOutcome.Effect> effects)
            {
                return AddonGlyphs.effects(form.amend(effects.stream().map(AddonGlyphs::effect).toList()));
            }
        };
    }

    private static TemperBehaviour temper(TemperGlyph temper)
    {
        return new TemperBehaviour()
        {
            @Override
            public RuneTempering temper(RuneTempering tempering, boolean inVoid)
            {
                return tempering(temper.temper(tempering(tempering), inVoid));
            }

            @Override
            public int rgb()
            {
                return temper.rgb();
            }
        };
    }

    static Tempering tempering(RuneTempering tempering)
    {
        return new Tempering(tempering.strength(), tempering.duration(), tempering.range(), tempering.rest(), tempering.speed(), tempering.harms(),
                tempering.spares(), tempering.wrung(), tempering.bites(), tempering.corruption());
    }

    static RuneTempering tempering(Tempering tempering)
    {
        return new RuneTempering(tempering.strength(), tempering.duration(), tempering.range(), tempering.rest(), tempering.speed(), tempering.harms(),
                tempering.spares(), tempering.wrung(), tempering.bites(), tempering.corruption());
    }

    static List<RuneOutcome.Effect> effects(List<RuneEffect> effects)
    {
        return effects.stream().map(AddonGlyphs::effect).toList();
    }

    static RuneOutcome.Effect effect(RuneEffect effect)
    {
        return switch (effect)
        {
            case RuneEffect.Hurt hurt -> new RuneOutcome.Hurt(hurt.base(), RuneOutcome.Then.valueOf(hurt.then().name()), hurt.share(), hurt.bound());
            case RuneEffect.Ignite ignite -> new RuneOutcome.Ignite(ignite.seconds());
            case RuneEffect.Afflict afflict -> new RuneOutcome.Afflict(status(afflict.status()), afflict.ticks(), afflict.amplifier(),
                    RuneOutcome.Who.valueOf(afflict.who().name()));
            case RuneEffect.Hold hold -> new RuneOutcome.Hold(status(hold.status()), hold.ticks());
            case RuneEffect.Fold fold -> new RuneOutcome.Fold(fold.ticks());
            case RuneEffect.Strip strip -> new RuneOutcome.Strip();
            case RuneEffect.Cleanse cleanse -> new RuneOutcome.Cleanse();
            case RuneEffect.Heal heal -> new RuneOutcome.Heal(heal.base());
            case RuneEffect.Bless bless -> new RuneOutcome.Bless(status(bless.status()), bless.ticks(), bless.amplifier());
            case RuneEffect.Push push -> new RuneOutcome.Push(push.strength());
            case RuneEffect.Custom custom -> kept(custom);
        };
    }

    /**
     * The mod's own effect in the API's terms, for an addon's form to amend. Those the API doesn't name, a Void Bolt's pull, a Chain's gathering, a
     * Suffering burst's pouring back, come through as custom effects under the mod's namespace, which the form may keep or drop but not make.
     */
    static RuneEffect effect(RuneOutcome.Effect effect)
    {
        return switch (effect)
        {
            case RuneOutcome.Hurt hurt -> new RuneEffect.Hurt(hurt.base(), RuneEffect.Then.valueOf(hurt.then().name()), hurt.share(), hurt.bound());
            case RuneOutcome.Ignite ignite -> new RuneEffect.Ignite(ignite.seconds());
            case RuneOutcome.Afflict afflict -> new RuneEffect.Afflict(status(afflict.status()), afflict.ticks(), afflict.amplifier(),
                    RuneEffect.Who.valueOf(afflict.who().name()));
            case RuneOutcome.Hold hold -> new RuneEffect.Hold(status(hold.status()), hold.ticks());
            case RuneOutcome.Fold fold -> new RuneEffect.Fold(fold.ticks());
            case RuneOutcome.Strip strip -> new RuneEffect.Strip();
            case RuneOutcome.Cleanse cleanse -> new RuneEffect.Cleanse();
            case RuneOutcome.Heal heal -> new RuneEffect.Heal(heal.base());
            case RuneOutcome.Bless bless -> new RuneEffect.Bless(status(bless.status()), bless.ticks(), bless.amplifier());
            case RuneOutcome.Push push -> new RuneEffect.Push(push.strength());
            case RuneOutcome.Custom custom -> new RuneEffect.Custom(custom.id(), custom.args());
            case RuneOutcome.PourBack pour -> kept("pour_back", pour.amount());
            case RuneOutcome.FoldAround fold -> kept("fold_around", 0);
            case RuneOutcome.Gather gather -> kept("gather", 0);
        };
    }

    private static RuneEffect kept(String name, int amount)
    {
        var args = new CompoundTag();
        args.putInt("amount", amount);
        return new RuneEffect.Custom(Identifier.fromNamespaceAndPath("voidheart", name), args);
    }

    /** The mod's own effect a form passed back through as a custom one, or the custom one itself. */
    private static RuneOutcome.Effect kept(RuneEffect.Custom custom)
    {
        if (custom.id().getNamespace().equals("voidheart"))
        {
            switch (custom.id().getPath())
            {
                case "pour_back" ->
                {
                    return new RuneOutcome.PourBack(custom.args().getIntOr("amount", 0));
                }
                case "fold_around" ->
                {
                    return new RuneOutcome.FoldAround();
                }
                case "gather" ->
                {
                    return new RuneOutcome.Gather();
                }
                default ->
                {
                }
            }
        }
        return new RuneOutcome.Custom(custom.id(), custom.args());
    }

    private static RuneOutcome.Status status(RuneEffect.Status status)
    {
        return RuneOutcome.Status.valueOf(status.name());
    }

    private static RuneEffect.Status status(RuneOutcome.Status status)
    {
        return RuneEffect.Status.valueOf(status.name());
    }
}
