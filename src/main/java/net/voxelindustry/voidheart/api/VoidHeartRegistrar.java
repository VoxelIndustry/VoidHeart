package net.voxelindustry.voidheart.api;

import net.voxelindustry.voidheart.api.abomination.FormDefinition;
import net.voxelindustry.voidheart.api.abomination.PartDefinition;
import net.voxelindustry.voidheart.api.essence.Essence;
import net.voxelindustry.voidheart.api.essence.EssenceDefinition;
import net.voxelindustry.voidheart.api.glebe.TemperDefinition;
import net.voxelindustry.voidheart.api.glebe.YieldDefinition;
import net.voxelindustry.voidheart.api.rune.CarrierDefinition;
import net.voxelindustry.voidheart.api.rune.GlyphDefinition;
import net.voxelindustry.voidheart.api.rune.LitanyCast;
import net.voxelindustry.voidheart.api.rune.RuneEffect;
import net.voxelindustry.voidheart.api.rune.RuneEffectHandler;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.ApiStatus;

/**
 * What an addon registers its content through, handed to {@link VoidHeartAddon#register}. It is only good during that call.
 * <p>
 * Research, discoveries and litanies' arrangements need no registrar: they are read from an addon's data, under {@code data/<namespace>/voidheart/research},
 * {@code discovery} and {@code litany}, as VoidHeart's own are. A file under {@code data/<namespace>/voidheart/research_addition} has a research the addon
 * doesn't own, VoidHeart's or another addon's, give more.
 */
@ApiStatus.NonExtendable
public interface VoidHeartRegistrar
{
    /**
     * The mod id of the addon being registered.
     */
    String addonId();

    /**
     * Registers an essence under the addon's own namespace, {@code <addonId>:<path>}. A server and its clients must run the same addons, which the game checks
     * on joining.
     *
     * @throws IllegalArgumentException when the addon already registered an essence of that path
     */
    Essence essence(String path, EssenceDefinition definition);

    /**
     * Registers a glyph under the addon's own namespace. VoidHeart holds at most 64 glyphs, its own forty included, so register only those the addon needs.
     *
     * @return its id, which research lists to teach it
     * @throws IllegalArgumentException when the addon already registered a glyph of that path, or its definition doesn't fit its role
     * @throws IllegalStateException    when there is no room for another glyph
     */
    Identifier glyph(String path, GlyphDefinition definition);

    /**
     * Registers the handler of an addon's own rune effect, which its glyphs return as a {@link RuneEffect.Custom}.
     *
     * @return the id those effects name
     */
    Identifier runeEffect(String path, RuneEffectHandler handler);

    /**
     * Registers a new kind of rune carrier under the addon's own namespace. Its triggers may be registered after it, by this addon or another: they are
     * looked up once every addon has registered.
     *
     * @return its id
     * @throws IllegalArgumentException when the addon already registered a carrier of that path
     */
    Identifier runeCarrier(String path, CarrierDefinition definition);

    /**
     * Gives the litany {@code <addonId>:<path>} what it does when cast; its arrangement is data, see {@link LitanyCast}. A litany with no cast registered is
     * never answered as one.
     *
     * @return its id
     * @throws IllegalArgumentException when a cast is already registered for it
     */
    Identifier litanyCast(String path, LitanyCast cast);

    /**
     * Makes the litany {@code <addonId>:<path>} a graven one: it answers only from a Graven Mark, in a player's flesh, a tamed creature's or an
     * abomination's hide, and does nothing there on its own. The mark never answers its trigger, and
     * {@link net.voxelindustry.voidheart.api.rune.RuneAccess#carriesLitany} tells the addon who carries it, so the addon gives it what it does. A staff of its arrangement refuses to cast it. Its arrangement and text are as a cast litany's, see
     * {@link LitanyCast}, the Graving Table foretelling it on a body's slate.
     *
     * @return its id
     * @throws IllegalArgumentException when a cast is already registered for it
     */
    Identifier gravenLitany(String path);

    /**
     * Lets tamed creatures of these types eat Graven Marks: their owner feeds them one once they have finished {@code research}. A creature carries one mark,
     * which answers Wound, Brink and Fall from it as its owner's own marks do from them, paid in its owner's hunger while they are online; its weight is held
     * back from the owner's tolerance wherever the creature is, and salt scours it away. Abominations keep their own hides and never take one this way.
     * Several addons may each open creatures to their own research; any of them lets an owner grave.
     *
     * @param creatures the entity types, as a tag since an addon's own may not be registered yet
     */
    void markBearers(TagKey<EntityType<?>> creatures, Identifier research);

    /**
     * Registers an abomination part under the addon's own namespace. VoidHeart holds at most 64 parts, its own sixteen included. Give it a look with
     * {@link VoidHeartClientRegistrar#abominationBody}.
     *
     * @return its id
     * @throws IllegalArgumentException when the addon already registered a part of that path
     * @throws IllegalStateException    when there is no room for another part
     */
    @ApiStatus.Experimental
    Identifier abominationPart(String path, PartDefinition definition);

    /**
     * Registers a frame form under the addon's own namespace, and a frame of it in each size. VoidHeart holds at most 256 forms, its own three included.
     * Give its bodies' backs their trims with {@link VoidHeartClientRegistrar#abominationForm}.
     *
     * @return its id
     * @throws IllegalArgumentException when the addon already registered a form of that path
     * @throws IllegalStateException    when there is no room for another form
     */
    @ApiStatus.Experimental
    Identifier frameForm(String path, FormDefinition definition);

    /**
     * Registers a temper of the Glebe's under the addon's own namespace: how a strain treats creatures. VoidHeart holds at most 256 genes, its own
     * included.
     *
     * @return its id
     * @throws IllegalArgumentException when the addon already registered a gene of that path
     * @throws IllegalStateException    when there is no room for another gene
     */
    @ApiStatus.Experimental
    Identifier glebeTemper(String path, TemperDefinition definition);

    /**
     * Registers a yield of the Glebe's under the addon's own namespace: what a strain's ripe cells give. VoidHeart holds at most 256 genes, its own
     * included.
     *
     * @return its id
     * @throws IllegalArgumentException when the addon already registered a gene of that path
     * @throws IllegalStateException    when there is no room for another gene
     */
    @ApiStatus.Experimental
    Identifier glebeYield(String path, YieldDefinition definition);
}
