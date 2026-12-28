package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Effect;
import net.voxelindustry.voidheart.common.content.rune.face.FaceTriggers;
import net.voxelindustry.voidheart.common.content.rune.face.Tending;
import net.voxelindustry.voidheart.common.content.rune.face.WorldVerbs;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;
import net.voxelindustry.voidheart.common.content.sin.RuneTemperament;
import net.voxelindustry.voidheart.common.content.sin.SinProficiencies;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a rune will do, foretold at the Graving Table from {@link RuneOutcome}, the same list the server lays on what it lands on: when it answers, how it
 * reaches, what it does there with its numbers, what its tempers and the blade's sin change, and what each answer costs on the item it is set in.
 */
public final class RuneForetelling
{
    private static final String KEY = MODID + ".foretell.";

    private RuneForetelling()
    {
    }

    /**
     * @param stack  the item the rune is set in, for a weapon's sin, or empty for a bare slate
     * @param inVoid whether the table stands in the void, where Deep is stronger
     * @param litany the litany the rune answers as for this player, which they know, or null
     * @param laidAs the litany the rune is laid as but this player doesn't know, so it answers as its glyphs, or null
     * @return the card's lines, empty when the rune doesn't read on the carrier
     */
    public static List<Component> lines(Rune rune, RuneCarrier carrier, ItemStack stack, boolean inVoid, @Nullable Identifier litany, @Nullable Identifier laidAs)
    {
        var lines = new ArrayList<Component>();
        boolean laid = carrier.laid();
        var cast = laid ? RuneEffects.resolveLaid(rune, carrier) : RuneEffects.resolve(rune, carrier);
        if (cast == null)
            return lines;
        var tempering = RuneTempering.of(cast, inVoid);
        lines.add(Component.translatable(KEY + "title").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(when(rune, carrier));
        if (litany != null)
        {
            lines.add(line(Component.translatable(KEY + "litany", Litanies.name(litany)), ChatFormatting.GOLD));
            lines.add(line(Component.translatable(Litanies.doesKey(litany)), ChatFormatting.WHITE));
            lines.add(litanyCost(rune, litany, carrier));
            return lines;
        }
        // A rune naming a target acts on blocks or items instead of on creatures
        var target = rune.single(GlyphRole.TARGET).orElse(null);
        lines.add(form(cast, tempering, laid, target));
        var effects = cast.form().delivery() == FormDelivery.WARD ? RuneOutcome.pulse(cast.element(), cast.form(), tempering)
                      : cast.spreads() ? RuneOutcome.spread(cast.element(), cast.form(), tempering, cast.form().delivery() == FormDelivery.GULLET)
                      : RuneOutcome.landing(cast.element(), cast.form(), tempering, RuneColour.PLAIN, 0);
        if (target == null)
        {
            var does = effects(effects, tempering, castScale(rune, carrier));
            if (does != null)
                lines.add(does);
        }
        else
        {
            var element = cast.element().ley();
            boolean spared = cast.tempered(Glyph.SCOURED) && (element == Glyph.FIERY || element == Glyph.CONTRAVOID);
            lines.add(line(Component.translatable(KEY + "target." + target.getSerializedName() + "." + element.getSerializedName() + (spared ? ".scoured" : "")),
                    ChatFormatting.WHITE));
        }
        tempers(cast, inVoid, lines);
        sin(cast, carrier, stack, lines);
        lines.add(cost(rune, carrier));
        if (laidAs != null)
            lines.add(line(Component.translatable(KEY + "litany.unknown", Litanies.name(laidAs)), ChatFormatting.GOLD));
        return lines;
    }

    private static Component when(Rune rune, RuneCarrier carrier)
    {
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(carrier.defaultTrigger());
        if (trigger == null)
            return Component.empty();
        String name = trigger.getSerializedName();
        MutableComponent text = trigger == Glyph.ANSWER ? Component.translatable(KEY + "when.answer")
                                : Component.translatable(KEY + "when", RuneText.phrase(trigger));
        var detail = switch (trigger.kind())
        {
            case APPROACH -> Component.translatable(KEY + "when.detail." + name, number(RuneBalance.APPROACH_RADIUS));
            case HARM -> Component.translatable(KEY + "when.detail." + name, number(RuneBalance.HARM_RADIUS));
            case GAZE -> Component.translatable(KEY + "when.detail." + name, number(RuneBalance.GAZE_RANGE), seconds(RuneBalance.GAZE_TICKS));
            case FALL -> Component.translatable(KEY + "when.detail." + name, number(RuneBalance.FALL_MIN_DISTANCE));
            case BRINK, GLUT, SIGNAL -> Component.translatable(KEY + "when.detail." + name);
            case TIDE -> Component.translatable(KEY + "when.detail." + name, seconds(RuneBalance.TIDE_TICKS));
            case CONCORD -> Component.translatable(KEY + "when.detail." + name, seconds(RuneBalance.CONCORD_WINDOW));
            case null, default -> null;
        };
        if (detail != null)
            text.append(Component.literal(" ")).append(detail);
        return line(text, ChatFormatting.GRAY);
    }

    /**
     * @param target the Block or Item the rune names, which its form reaches as a face rune's TargetReach and WorldVerbs.reachedItems do, or null
     */
    private static Component form(RuneEffects.Cast cast, RuneTempering tempering, boolean laid, @Nullable Glyph target)
    {
        var reach = RuneOutcome.reach(cast, tempering);
        var form = cast.form();
        MutableComponent text;
        if (target != null)
            text = targetForm(cast, target);
        // Scoured, a Void Bolt only cleanses what it strikes, and its hole cleanses rather than pulls
        else if (cast.element() == Glyph.VOID && form.delivery() == FormDelivery.BOLT && tempering.harms())
            text = Component.translatable(KEY + "form.void_bolt", number(reach.reach()), number(reach.radius()));
        else if (reach.lasts() > 0 && form.delivery() != FormDelivery.WARD)
            text = Component.translatable(KEY + "form.hole" + (tempering.harms() ? "" : ".scoured"), number(reach.reach()), number(reach.radius()),
                    seconds(reach.lasts()));
        else if (cast.element() == Glyph.OFFERING && form.delivery() == FormDelivery.BEAM)
            text = Component.translatable(KEY + "form.tether", number(reach.reach()), seconds(tempering.ticks(RuneBalance.TETHER_TICKS)),
                    number(RuneOutcome.heal(RuneColour.PLAIN, tempering, RuneBalance.TETHER_HEAL)), seconds(RuneBalance.TETHER_PULSE_TICKS));
        else
            text = switch (form.delivery())
            {
                // A rune laid in the world touches from its face, as far as FaceRunes lets it, whatever its tempers
                case TOUCH -> Component.translatable(KEY + "form.touch", number(laid ? RuneBalance.FACE_TOUCH_REACH : reach.reach()));
                case BOLT, BEAM -> Component.translatable(KEY + "form." + form.delivery().key(), number(reach.reach()));
                case CHAIN -> Component.translatable(KEY + "form.chain", reach.links(), number(reach.radius()), number(reach.reach()));
                // Laid in the world, a burst or a gullet opens around the rune itself rather than at a point ahead
                case BURST, GULLET -> laid ? Component.translatable(KEY + "form." + form.delivery().key() + ".laid", number(reach.radius()))
                                           : Component.translatable(KEY + "form." + form.delivery().key(), number(reach.radius()), number(reach.reach()));
                case WARD -> Component.translatable(KEY + "form.ward", number(reach.radius()), seconds(reach.lasts()), seconds(RuneBalance.WARD_PULSE));
                default -> Component.empty();
            };
        if (reach.waits() > 0)
            text.append(Component.literal(" ")).append(Component.translatable(KEY + "waits", seconds(reach.waits())));
        return line(text, ChatFormatting.GRAY);
    }

    private static MutableComponent targetForm(RuneEffects.Cast cast, Glyph target)
    {
        var form = cast.form();
        // A Deep rune's lanes run further and its burst digs deeper, as WorldVerbs.reach has them
        int lane = WorldVerbs.reach(cast);
        String key = KEY + "form.target." + target.getSerializedName() + ".";
        if (target == Glyph.ITEM)
            return switch (form.delivery())
            {
                case TOUCH -> Component.translatable(key + "touch");
                case BOLT, BEAM -> Component.translatable(key + form.delivery().key(), RuneBalance.TARGET_LINE_BLOCKS);
                default -> Component.translatable(key + "around", RuneBalance.TARGET_ITEM_BURST_BLOCKS);
            };
        return switch (form.delivery())
        {
            case TOUCH -> Component.translatable(key + "touch");
            case BOLT -> Component.translatable(key + "bolt", lane);
            case BEAM -> Component.translatable(key + "beam", RuneBalance.TARGET_BEAM_BLOCKS, lane);
            case CHAIN -> Component.translatable(key + "chain", RuneBalance.TARGET_CHAIN_BLOCKS);
            default -> Component.translatable(key + "around", RuneBalance.TARGET_BURST_RADIUS, lane);
        };
    }

    /**
     * How much harder than its base harm the rune strikes from this carrier, as {@link RuneAct} deals it: a rune riding on gear's blows or a Graven Mark
     * keeps the base, one let go by hand or laid in the world strikes harder.
     */
    static float castScale(Rune rune, RuneCarrier carrier)
    {
        return switch (carrier.kind())
        {
            // An addon's carrier answers at the base, as gear does, see RuneAct
            case null -> 1;
            case WEAPON, ARMOR, BODY -> 1;
            case VOID_ARMOR -> rune.single(GlyphRole.TRIGGER).orElse(null) == Glyph.WOUND ? 1 : RuneBalance.CAST_DAMAGE_SCALE;
            default -> RuneBalance.CAST_DAMAGE_SCALE;
        };
    }

    private static @Nullable Component effects(List<Effect> effects, RuneTempering tempering, float harmScale)
    {
        var parts = new ArrayList<Component>();
        for (var raw : effects)
        {
            var effect = RuneOutcome.shown(raw, RuneColour.PLAIN, tempering);
            var part = switch (effect)
            {
                case RuneOutcome.Hurt hurt -> Component.translatable(KEY + "effect.hurt." + hurt.then().name().toLowerCase(Locale.ROOT), number(hurt.base() * harmScale));
                case RuneOutcome.Ignite ignite -> Component.translatable(KEY + "effect.ignite", number(ignite.seconds()));
                case RuneOutcome.Afflict afflict -> afflict.who() == RuneOutcome.Who.ANY ? status(afflict.status(), afflict.ticks())
                                                    : Component.translatable(KEY + "effect.only." + afflict.who().name().toLowerCase(Locale.ROOT),
                                                            status(afflict.status(), afflict.ticks()));
                case RuneOutcome.Hold hold -> status(hold.status(), hold.ticks());
                case RuneOutcome.Fold fold -> Component.translatable(KEY + "effect.fold", seconds(fold.ticks()));
                case RuneOutcome.Strip strip -> Component.translatable(KEY + "effect.strip");
                case RuneOutcome.Cleanse cleanse -> Component.translatable(KEY + "effect.cleanse");
                case RuneOutcome.Heal heal -> Component.translatable(KEY + "effect.heal", number(heal.base()));
                case RuneOutcome.Bless bless -> status(bless.status(), bless.ticks());
                case RuneOutcome.Push push -> Component.translatable(KEY + "effect.push");
                case RuneOutcome.PourBack pour -> Component.translatable(KEY + "effect.pour_back", pour.amount());
                case RuneOutcome.FoldAround fold -> null;
                case RuneOutcome.Gather gather -> Component.translatable(KEY + "effect.gather");
                case RuneOutcome.Custom custom -> CustomEffects.describe(custom).copy();
            };
            if (part != null)
                parts.add(part);
        }
        if (parts.isEmpty())
            return null;
        MutableComponent text = Component.translatable(KEY + "does");
        for (int i = 0; i < parts.size(); i++)
            text.append(i == 0 ? Component.literal(" ") : Component.literal(", ")).append(parts.get(i));
        return line(text, ChatFormatting.WHITE);
    }

    private static Component status(RuneOutcome.Status status, int ticks)
    {
        return Component.translatable(KEY + "status." + status.name().toLowerCase(Locale.ROOT), seconds(ticks));
    }

    /**
     * One line for each temper on the rune, named, what it gives in teal and what it takes in amber, or dark red when it corrupts, by the factors
     * {@link RuneTempering} applies, so the numbers above can be traced to it.
     */
    private static void tempers(RuneEffects.Cast cast, boolean inVoid, List<Component> lines)
    {
        if (!cast.tempered(Glyph.CLEAR) && RuneEffects.reaches(cast, false, true, true))
            lines.add(line(Component.translatable(KEY + "reaches_you"), ChatFormatting.RED));
        cast.tempers().stream().sorted().forEach(temper -> lines.add(temperLine(cast, temper, inVoid)));
    }

    private static Component temperLine(RuneEffects.Cast cast, Glyph temper, boolean inVoid)
    {
        // An addon's temper says what it gives under its own name
        String key = temper.isBuiltIn() ? KEY + "temper." + temper.getSerializedName() : temper.translationKey();
        int corruption = RuneBalance.corruption(temper);
        MutableComponent gives = switch (temper.kind())
        {
            case SEARING -> Component.translatable(key + ".gives", number(RuneBalance.SEARING_STRENGTH));
            case STILL -> Component.translatable(key + ".gives", number(RuneBalance.STILL_DURATION));
            case WRUNG -> Component.translatable(key + ".gives", number(RuneBalance.WRUNG_CHARGE_PER_HARM));
            case DEEP -> inVoid ? Component.translatable(key + ".gives.in_void", number(RuneBalance.DEEP_RANGE), number(RuneBalance.DEEP_IN_VOID))
                                : Component.translatable(key + ".gives", number(RuneBalance.DEEP_RANGE));
            case CLEAR -> Component.translatable(KEY + (cast.gives() ? "clear.gives" : "clear"));
            case FOULED -> Component.translatable(key + ".gives", number(RuneBalance.FOULED_STRENGTH));
            case TEETH -> Component.translatable(key + ".gives", number(RuneBalance.TEETH_STRENGTH));
            case null, default -> Component.translatable(key + ".gives");
        };
        @Nullable MutableComponent costs = switch (temper.kind())
        {
            case SEARING -> Component.translatable(key + ".costs", number(RuneBalance.SEARING_DURATION));
            // A Still bolt flies slower; every other form gathers before it acts, for as long as the form line says
            case STILL -> cast.form().delivery() == FormDelivery.BOLT ? Component.translatable(key + ".costs.bolt", number(RuneBalance.STILL_SPEED))
                                                    : Component.translatable(key + ".costs");
            case SCOURED -> Component.translatable(key + ".costs");
            case FOULED, TEETH -> Component.translatable(KEY + "corrupts", corruption);
            case null, default -> null;
        };
        MutableComponent text = Component.translatable(KEY + "temper", RuneText.name(temper).copy().withStyle(ChatFormatting.WHITE),
                gives.withStyle(ChatFormatting.DARK_AQUA));
        if (costs != null)
            text.append(Component.literal("; ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(corruption > 0 ? costs.withStyle(ChatFormatting.DARK_RED) : costs.withColor(RuneText.COST_COLOR));
        return line(text, ChatFormatting.DARK_GRAY);
    }

    private static void sin(RuneEffects.Cast cast, RuneCarrier carrier, ItemStack stack, List<Component> lines)
    {
        if (carrier != RuneCarrier.WEAPON || stack.isEmpty())
            return;
        var sin = SinProficiencies.combatSinOf(stack);
        if (sin == null)
            return;
        String name = sin.getSerializedName();
        lines.add(line(Component.translatable(KEY + "sin." + name, Component.translatable(MODID + ".sin." + name)), ChatFormatting.GOLD));
        if (RuneTemperament.kindred(sin) == cast.element().ley())
            lines.add(line(Component.translatable(KEY + "sin." + name + ".kindred"), ChatFormatting.GOLD));
    }

    /** What a cast of the litany draws from the staff, how many a full staff holds, and its rest, or its price in void energy on the Assault Staff, as the litany's own code has them. */
    private static Component litanyCost(Rune rune, Identifier litany, RuneCarrier carrier)
    {
        var cast = Litanies.castOf(litany);
        if (cast == null)
            return cost(rune, carrier);
        // Graven into a body it holds its weight back for good; a staff refuses it
        if (Litanies.isGraven(litany))
            return carrier == RuneCarrier.BODY ? line(Component.translatable(KEY + "cost.graven"), ChatFormatting.DARK_GRAY)
                    : line(Component.translatable(MODID + ".rune_staff.graven"), ChatFormatting.DARK_GRAY);
        if (carrier == RuneCarrier.ASSAULT_STAFF)
            return line(Component.translatable(KEY + "cost.assault_staff", net.voxelindustry.voidheart.common.content.armor.ArmorDrain.assaultCost(cast.demand()),
                    seconds(cast.cooldown())), ChatFormatting.DARK_GRAY);
        int demand = Math.max(1, cast.demand());
        int capacity = RuneBalance.staffCapacity(Math.max(RuneBalance.castCost(rune), demand));
        return line(Component.translatable(KEY + "cost.staff", demand, capacity / demand, seconds(cast.cooldown())), ChatFormatting.DARK_GRAY);
    }

    private static Component cost(Rune rune, RuneCarrier carrier)
    {
        int cost = RuneBalance.castCost(rune);
        int litanyDemand = Litanies.demand(rune);
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(carrier.defaultTrigger());
        boolean searing = rune.has(Glyph.SEARING);
        var text = switch (carrier.kind())
        {
            case null -> carrier.charge() > 0 ? Component.translatable(KEY + "cost.carrier", cost, carrier.charge() / Math.max(1, cost))
                                              : Component.translatable(KEY + "cost.carrier.free", cost);
            // A litany it is laid as sizes the staff, but here it answers as its glyphs and draws their cost
            case STAFF -> Component.translatable(KEY + "cost.staff", cost, RuneBalance.staffCapacity(Math.max(cost, litanyDemand)) / Math.max(1, cost),
                    seconds(RuneBalance.cooldown(rune)));
            case WEAPON -> Component.translatable(KEY + "cost.weapon", cost, RuneBalance.weaponCapacity(cost) / Math.max(1, cost));
            case ARMOR -> Component.translatable(KEY + "cost.armor", RuneBalance.armorCost(rune),
                    RuneBalance.armorCapacity(RuneBalance.armorCost(rune)) / RuneBalance.armorCost(rune),
                    seconds(rest(trigger == null ? GearTriggers.rest(Glyph.WOUND) : GearTriggers.rest(trigger), searing)));
            case BODY -> Component.translatable(KEY + "cost.body", number(MarkRules.exhaustion(rune) / 4F),
                    seconds(rest(trigger == null ? GearTriggers.rest(Glyph.WOUND) : GearTriggers.rest(trigger), searing)));
            case VOID_ARMOR -> Component.translatable(KEY + "cost.void_armor", net.voxelindustry.voidheart.common.content.armor.ArmorDrain.mountPrice(rune));
            case ASSAULT_STAFF -> Component.translatable(KEY + "cost.assault_staff", net.voxelindustry.voidheart.common.content.armor.ArmorDrain.assaultCost(cost),
                    seconds(RuneBalance.cooldown(rune)));
            // Planting and growing draw no charge: they spend what is planted and the bone meal from the container the rune lies on
            case FACE, COMPLEX_NODE -> Tending.paidInItems(rune) ? Component.translatable(KEY + "cost.face.items", seconds(FaceTriggers.rest(rune)))
                                                                 : Component.translatable(KEY + "cost.face", cost, seconds(FaceTriggers.rest(rune)));
        };
        return line(text, ChatFormatting.DARK_GRAY);
    }

    private static int rest(int ticks, boolean searing)
    {
        return searing ? Math.round(ticks * RuneBalance.SEARING_REST) : ticks;
    }

    private static Component line(MutableComponent text, ChatFormatting style)
    {
        return text.withStyle(style);
    }

    /** A number of blocks, harm or seconds as the card writes it: whole, or with one decimal. */
    static String number(double value)
    {
        double rounded = Math.round(value * 10) / 10D;
        return rounded == Math.rint(rounded) ? Long.toString(Math.round(rounded)) : String.format(Locale.ROOT, "%.1f", rounded);
    }

    static String seconds(int ticks)
    {
        return number(ticks / 20D);
    }
}
