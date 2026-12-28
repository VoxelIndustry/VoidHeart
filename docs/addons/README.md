# Writing a VoidHeart addon

VoidHeart has an API for other Fabric mods that add to it. With it an addon can add:

- essences;
- constellations and research;
- more for an existing research to give;
- rune glyphs and rune effects;
- new kinds of rune carrier;
- litanies, cast or graven;
- tamed creatures that take Graven Marks;
- abomination parts and frame forms;
- tempers and yields for the Glebe.

Everything an addon may rely on is in `net.voxelindustry.voidheart.api` and the packages under it. Nothing outside them is kept stable.

The test addon in [`src/testmod`](../../src/testmod) uses one of each and is built against the API alone. Read it beside this guide. The client game tests load it, so every example below runs in game.

Agents writing an addon, and anyone working like one, should also read [`AGENTS.md`](AGENTS.md): what the API won't do, and the numbers and rules VoidHeart holds its own content to.

## Versions

The API has its own version, `VoidHeartApi.VERSION`, separate from the mod's. It follows semver:

- A minor version only adds.
- A major version may take away or change.

`ApiSurfaceTest` holds the API to this. It records every public type and member in `src/test/resources/api/surface.txt`, and fails if one changes without the version moving.

**Abominations and the Glebe's genes are still experimental.** The `api.abomination` and `api.glebe` packages, and the registrar methods that take their types, may change in a minor version until real addons have used them. Everything else is stable from 1.0.0.

## Setting up

The API lives in the mod's own jar, so players install nothing more.

For building, the API is also cut out alone as `net.voxelindustry:voidheart-api`. It names only itself, Minecraft and Fabric, so an addon compiles against it without VoidHeart's own dependencies.

Each API version is published to this repository's GitHub Packages, as soon as it reaches master. GitHub Packages asks for a token even to download a public package. Any GitHub account's personal access token with the `read:packages` scope will do. Keep it out of your build file, for example as `gpr.user` and `gpr.key` in your user `gradle.properties`:

```groovy
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/VoxelIndustry/VoidHeart")
        credentials {
            username = findProperty("gpr.user") ?: System.getenv("GITHUB_ACTOR")
            password = findProperty("gpr.key") ?: System.getenv("GITHUB_TOKEN")
        }
        content {
            includeModule "net.voxelindustry", "voidheart-api"
        }
    }
}

dependencies {
    compileOnly "net.voxelindustry:voidheart-api:1.3.0"
}
```

In GitHub Actions, the workflow's own `GITHUB_TOKEN` reads it.

To run your addon in its dev environment, put a VoidHeart jar of a matching version in it, for example from a release, as a runtime-only file dependency. Without a token, you can also build the API from a VoidHeart checkout into your local Maven with `./gradlew publishApiPublicationToMavenLocal`.

In `fabric.mod.json`, declare the two entrypoints and depend on VoidHeart:

```json
"entrypoints": {
  "voidheart": ["com.example.MyAddon"],
  "voidheart-client": ["com.example.MyClientAddon"]
},
"depends": {
  "voidheart": "*"
}
```

VoidHeart calls every `voidheart` entrypoint as the last step of its own setup, after its own content is registered. It calls every `voidheart-client` entrypoint at the end of its client setup. They are separate entrypoints so a dedicated server never loads an addon's client classes.

```java
public class MyAddon implements VoidHeartAddon
{
    @Override
    public void register(VoidHeartRegistrar registrar)
    {
        // registrar.essence(...), registrar.glyph(...) and so on
    }
}

public class MyClientAddon implements VoidHeartClientAddon
{
    @Override
    public void registerClient(VoidHeartClientRegistrar registrar)
    {
        // registrar.abominationBody(...), registrar.abominationForm(...)
    }
}
```

Everything an addon registers is named under its own mod id, `<modid>:<path>`.

Essences, glyphs, carriers, parts, forms and Glebe genes are synced registries. A server and its clients must therefore run the same addons, and a client missing one is refused when it joins.

Once VoidHeart has started, `VoidHeartApi` answers questions about the game:
- `research()` covers a player's research and blueprints.
- `essences()` lists the essences.
- `runes()` covers the runes on items, sets off an addon's carriers, tells whether a player knows a litany and whether a creature carries a graven one.

## Constellations and research

These are data, with no code.

A constellation is a file at `data/<modid>/voidheart/constellation/<path>.json`:

```json
{
  "colour": "#8FD18B",
  "light": "#1F3B1D",
  "sigil": "minecraft:textures/item/ender_eye.png"
}
```

A research item is a file at `data/<modid>/voidheart/research/<path>.json`, in the same format as VoidHeart's own:

```json
{
  "tier": 2,
  "constellation": "voidheart_testmod:husbandry",
  "icon": "minecraft:ender_pearl",
  "insight_cost": 1,
  "knowledge_cost": 30,
  "knowledge_per_second": 0.25,
  "requires": ["voidheart_testmod:husk_lore"],
  "glyphs": ["voidheart_testmod:brine", "voidheart_testmod:harpoon"]
}
```

- **Its place:** the research map places every research from the tree alone, so a research has no position. A research may require any other, VoidHeart's included.
- **Its names:** it is named by `research.<modid>.<path>`, with its description in `research.<modid>.<path>.desc`. A constellation is named by `<modid>.research.constellation.<path>`.
- **Checking it from code:** `VoidHeartApi.research().isComplete(player, id)` tells whether a player has finished one.

### Adding to an existing research (since 1.2.0)

An addon can have a research it doesn't own give more, VoidHeart's or another addon's. That is a file at `data/<modid>/voidheart/research_addition/<path>.json`, naming the research and what finishing it gives as well:

```json
{
  "research": "voidheart:azurium_lantern",
  "unlocks": ["minecraft:sea_lantern"],
  "recipes": ["voidheart_testmod:sea_lantern"],
  "glyphs": ["voidheart_testmod:harpoon"]
}
```

Every field but `research` is optional, but the file must give something:

- **`unlocks`:** items shown among what the research unlocks, each with a page.
- **`recipes`:** recipes locked until the research is done. List what they make in `unlocks`, as clients are never told the recipes. A recipe another research already names stays with that one, and of two additions naming one, the first by id keeps it. Both log a warning.
- **`grants`:** items shown there that no recipe makes, each with a page.
- **`pages`:** items it describes without unlocking them.
- **`glyphs`** and **`litanies`:** what it teaches.
- **`passive_bonus`**, **`column_capacity`** and **`cogitant_rate`:** added to the research's own, never below 0.

How it behaves:

- **It only adds.** The research's costs, requirements, place and existing rewards stay as they are.
- **Several may add to one research**, from one addon or many. Something listed twice shows once.
- **It counts for players who already finished the research.** They have the additions as soon as the addon is installed, and lose them if it is taken out.
- **A page's text** is `voidheart.page.<item path>`, without the item's namespace. Ship it for each item listed that VoidHeart has no page for.
- **A research that isn't there** is skipped, with a warning in the log when the server starts. This lets an addon add to another addon's research without requiring it. A glyph that isn't there is an error instead, and the world won't load, so list only your own or VoidHeart's.

## Essences

```java
Essence brine = registrar.essence("brine", new EssenceDefinition(MOD_ID + ".essence.brine", 0x3FA7A0, 0x7FD8D0,
        TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "brine_sources")),
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "brine_catalysts")),
        new EssenceIcon("≈", EssenceIcon.DEFAULT_FONT)));
```

The fields are, in order:
- the translation key of its name;
- its colour;
- the colour of its text;
- the blocks a collector eats for it;
- the items that attune a collector to it;
- its icon.

The blocks and items are tags, because an addon's own blocks and items may not be registered yet when this runs.

## Glyphs

A glyph has a role: element, form, temper or trigger. Make its definition with `GlyphDefinition.element`, `form`, `temper` or `trigger`. Give it:
- a weight, set against its graver's bearable strain;
- its shape on a slate, one string per row, with `#` for a cell;
- for an element, form or temper, a behaviour.

```java
Identifier brineGlyph = registrar.glyph("brine", GlyphDefinition.element(5, new Brine(), ".#.", "###"));
Identifier harpoonGlyph = registrar.glyph("harpoon", GlyphDefinition.form(5, FormDelivery.BOLT, new Harpoon(), "#..", ".##"));
Identifier soundGlyph = registrar.glyph("sound", GlyphDefinition.trigger(2, "#.#", "###"));
```

Each role's behaviour does a different job:
- **Element (`ElementGlyph`):** names the essence it is graved with and the `RuneEffect`s it lands, spreads and pulses.
- **Form (`FormGlyph`):** tempers what carries it and amends the effects it delivers.
- **Temper (`TemperGlyph`):** changes the `Tempering` it is paid in.

`RuneEffect` holds the effects VoidHeart already knows how to apply: `Hurt`, `Heal`, `Afflict`, `Bless`, `Cleanse`, `Ignite`, `Push`, `Hold`, `Strip`
and `Fold`.

**An effect of your own:** register a handler, then have your glyph return a `RuneEffect.Custom` naming it.

```java
Identifier soak = registrar.runeEffect("soak", new RuneEffectHandler() { ... });
```

**Limits and text:**
- VoidHeart holds at most 64 glyphs, its own forty-four included, so register only those you need.
- A glyph is only known once a research lists it in `glyphs`.
- Its text keys are:
  - `<modid>.glyph.<path>` for its name;
  - `.phrase` for its phrase in a rune's description;
  - `.does` for what an element does, and optionally for when a trigger acts, whose phrase shows without it;
  - `.gives` and `.costs` for what a temper gives and costs.

## Rune carriers

A carrier is a new kind of item that holds a rune, beside the staff, weapons, armour and the body. It names:
- the largest slate it takes;
- the charge it holds;
- the item tag of its items;
- the triggers its rune may answer on.

```java
Identifier conch = registrar.runeCarrier("conch", CarrierDefinition.of(SlateSize.LESSER, 60,
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "conches")), soundGlyph));
```

An item is a carrier through the `voidheart:rune_carrier` data component, then VoidHeart's own items and tags, then an addon carrier's tag.

An addon carrier answers only when the addon fires one of its own triggers:

```java
VoidHeartApi.runes().fire(holder, stack, soundGlyph, foe);
```

## Litanies

A litany's arrangement is data, at `data/<modid>/voidheart/litany/<path>.json`:

```json
{
  "glyphs": ["voidheart_testmod:brine", "voidheart_testmod:harpoon"],
  "touches": [["voidheart_testmod:brine", "voidheart_testmod:harpoon"]]
}
```

A rune answers as the litany when it holds exactly its glyphs, triggers aside, all joined into one piece, on a slate of any size. `touches` is the arrangement its page shows and the Graving Table lays, a guide rather than a demand, so two litanies of the same glyphs clash and only the first answers.

What it does is a `LitanyCast`, bound to the litany of the same id:

```java
registrar.litanyCast("tidal_call", new TidalCall());
```

- A cast gives its cost, its cooldown and what it does.
- It may also give a refusal, in your own words, for when it won't answer.
- A Void Armor's Assault Staff casts it too, and is held in neither hand: the hand passed is then the main one, whatever that holds, so don't read the staff from it.
- Teach it by listing it in a research's `litanies`.

Its text keys are:
- `litany.<modid>.<path>` for its name;
- `<modid>.page.litany.<path>` for its page;
- `<modid>.foretell.litany.does.<path>` for what it does.

### Graven litanies (since 1.3.0)

A graven litany is never cast. It answers only from a Graven Mark, in a player's flesh, a tamed creature's or an abomination's hide, and does nothing there by itself: the addon gives it what it does, by asking who carries it.

```java
Identifier brineBond = registrar.gravenLitany("brine_bond");
// later, on the server
VoidHeartApi.runes().carriesLitany(creature, brineBond);
```

How it behaves:

- **Its arrangement, research and text** are those of a cast litany. The Graving Table names it on a body's slate.
- **Its mark keeps a trigger**, since a body reads no rune without one, but never answers it. Any of Wound, Brink or Fall will do.
- **`carriesLitany`** is true for a player whose own mark it is, for a tamed creature whose mark its owner bears, and for an abomination whose mark its maker bears. The bearer must know the litany, be online and still bear every mark they hold.
- **Its cost** is its weight, held back from its bearer's tolerance as long as they carry it. Charge nothing more for it.
- **A staff of its arrangement** refuses to cast it.

## Graven Marks on tamed creatures (since 1.3.0)

VoidHeart lets no tamed creature take a Graven Mark on its own. An addon names which creatures may, as an entity type tag, and the research that lets their owner grave them:

```java
registrar.markBearers(TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "graven_pets")), tideLore);
```

Once the owner has finished that research, a Graven Mark used on one of their creatures goes into its flesh:

- **Room:** a creature carries one mark, and refuses Heartbreak, since it has no second heart.
- **What it answers:** Wound, Brink and Fall from the creature, as its owner's own marks do from them.
- **Its price:** each answer costs its owner hunger, while they are online.
- **Its weight:** held back from the owner's tolerance wherever the creature is, and freed when the creature dies.
- **Taking it back:** sneaking with four salt on the creature scours the mark away, burning it a little.

Only the owner graves their creatures, and abominations keep their own hides. When several addons open creatures, any of their researches lets an owner grave the creatures that addon names.

## Abomination parts (experimental)

A part is something a maker builds into a creature at the Amalgamation Organ:

```java
registrar.abominationPart("barnacle_crust", PartDefinition.of(1, Identifier.fromNamespaceAndPath(MOD_ID, "crust_lore"),
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "barnacle_crusts")), new PartStats(1.25, 1, 0.9, 4, 0.1))
        .withAbilities(new BarnacleCrust()));
```

**What a part gives:**
- **Weight:** counts against the blood's budget, and adds that many draughts of blood. VoidHeart's own parts weigh 1 or 2.
- **Research:** the research that teaches it.
- **Reagents:** an item tag; any item in it pays for the part.
- **`PartStats`:** health, damage and speed factors, plus added armour and knockback resistance. These are applied after everything else.
- **`PartAbilities` (optional):** acts each tick, and after each of the body's blows lands.

**Limits and text:** VoidHeart holds at most 64 parts, its own eighteen included. A part is named by `<modid>.abomination.part.<path>`.

**Its look** is registered on the client, as boxes laid on the torso or head:

```java
registrar.abominationBody(Identifier.fromNamespaceAndPath(MOD_ID, "barnacle_crust"), (frame, random, body) ->
        body.onTorso("plate", BodyRegion.CARAPACE, -1, -frame.height() / 2 - 1.5F, 0, 2, 1.5F, 2.5F));
```

- **The frame:** the `BodyFrame` gives the body's measures, and where a saddle sits.
- **The randomness:** the `Random` follows the creature's seed, so the same creature always looks the same.
- **How boxes sit:** VoidHeart sets every box slightly proud of where you place it, so no two faces ever fight.
- **Upright bodies:** an upright body's torso is a beast's stood on end, so a box on the back lands on its back without any change. Its length runs up the body, its front end at the shoulders.

## Frame forms (experimental)

A form is what a frame is made of, beside Flesh, Earth and Metal:

```java
registrar.frameForm("coral", new FormDefinition(brine, new FormStats(1.4, 1.1, 0.85, 2, 0.004, 0.2, 1, 0.9),
        () -> Items.PRISMARINE_SHARD, Blocks.PRISMARINE::defaultBlockState,
        new FormVoice(SoundEvents.GUARDIAN_AMBIENT, SoundEvents.GUARDIAN_HURT, SoundEvents.GUARDIAN_DEATH, SoundEvents.CORAL_BLOCK_STEP),
        Identifier.fromNamespaceAndPath(MOD_ID, "coral")));
```

**What a form gives:**
- **Essence:** the essence a making of it draws through the organ's relays.
- **`FormStats`:** how it bends the body's numbers. This includes how much of its health it mends a second, and how much fire, magic and other blows hurt it.
- **Remains:** what its bodies leave when they die.
- **Burst block:** the block its body bursts into when it takes its player's death.
- **Voice:** its four sounds.
- **Score (optional):** the piece the organ plays for it.

**Frame items:** VoidHeart registers a frame of the form in each size: `<modid>:small_<path>_frame`, `medium_` and `large_`. Your addon supplies their item models, their names (`item.<modid>.<size>_<path>_frame`) and the altar recipes that bind them. The form itself is named by `<modid>.abomination.form.<path>`.

**Skins and wounds:** these are found by the form's id, so they need no code. Lay them out as VoidHeart's own sheets, the eye pits and mouth of upright bodies at (0,176) and (8,176) included; left clear, upright bodies have no face:
- `assets/<modid>/textures/entity/abomination/<path>.png` for the maker's blood;
- `<path>_quickened.png` and `<path>_ichor.png` for the other bloods;
- `wounds/<path>_1.png` to `_3.png` for the three stages of wounds.

**Trims:** the trims along the body's back are registered on the client with `registrar.abominationForm`, in the same way as a part's look.

**The score** is a file at `data/<modid>/voidheart/organ_score/<path>.json`:
- **Where it's read from:** the addon's own jar, never a datapack, so a client and its server always play the same notes.
- **Notes:** written in LilyPond's absolute notation, where `c'` is middle C, `fis` is F sharp, `bes` is B flat, a number after a note is its length and `~` ties.
- **Lengths:** `pickup`, `bar` and `length` are counted in thirty-second notes.
- **Ways:** the organ plays the way whose tempo comes nearest `ticks_a_quarter` for the frame's size.
- **Without a score:** the organ plays the hymn it writes from the making's seed.

```json
{
  "bar": 32,
  "length": 256,
  "ticks_a_quarter": 12.5,
  "parts": [
    { "voice": "flute", "from_ranks": 1, "shift": 0, "notes": ["d''4 f''4 e''4 d''4 |", "..."] },
    { "voice": "pedal", "from_ranks": 1, "shift": 0, "notes": ["d,1 |", "..."] }
  ],
  "ways": [
    [[0, 256, 16]],
    [[0, 256], [0, 256, 16]],
    [[0, 256], [0, 256], [0, 256, 16]]
  ]
}
```

In this format:
- **Voices:** `pedal`, `bass` or `flute`.
- **`from_ranks`:** how many ranks of pipes must stand before that part sounds.
- **Spans:** each span in a way is `[from, to]` or `[from, to, hold]`, where `hold` lets the last note ring on.

VoidHeart holds at most 256 forms, its own three included.

## Glebe genes (experimental, since 1.1.0)

A Glebe strain carries a gene at each of seven places. An addon can add to two of them: tempers, how a strain treats creatures, and yields, what its ripe cells give.

```java
registrar.glebeTemper("brackish", new TemperDefinition(2, Identifier.fromNamespaceAndPath(MOD_ID, "tide_lore"),
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "brackish_mutagens")), 0x3FA7A0, new Brackish()));
registrar.glebeYield("pearl_dew", new YieldDefinition(2, Identifier.fromNamespaceAndPath(MOD_ID, "tide_lore"),
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "pearl_dew_mutagens")), 0xCFE8E4, new PearlDew()));
```

**What both give:**
- **Weight:** what the gene weighs against its strain's vigour while it shows. VoidHeart's own weigh 1 to 3.
- **Research:** what a player needs before a strain showing the gene takes for them.
- **Mutagens:** an item tag. Its items force the gene at the Grafting Bench. VoidHeart's own mutagens keep their meaning, and REI doesn't list an addon's.
- **Colour:** marks the gene in the strain's sketch, and a temper in its spore clouds and on the plant.

**Dominance:** an addon's gene is recessive to all of VoidHeart's own at its place, so a strain shows it only once it carries nothing else there. Sports, rare weeds and a Strand of Creation can also give it.

**`TemperEffect.touch`** is told who was touched, whether they are on the planter's side, whether the cell is ripe, and what touched them:
- **`CELL`:** they stand in a cell. This comes every tick, once for each cell, so lay effects that renew and keep your own pace for harm.
- **`SPORES`:** a ripe Spores cell puffed over them.
- **`STRIKE`:** an Armed head struck them. `strength` is higher for a great plant.
- **`GRAFT`:** a creature with the strain grafted on its back struck them.

VoidHeart never calls it for anyone the strain may not harm, such as a player where PvP is off, nor for players in creative or spectator.

**`YieldAbilities`** has two methods, both optional:
- **`ripe`:** called every glebe step, eight seconds, for each ripe cell whose feed is met.
- **`harvest`:** a player used an item or an empty hand on a ripe cell. The items you return drop there and the cell has to ripen again. Return nothing to leave it ripe.

**Look:** ripe cells of every addon's yield share one look, pale puffballs. Plants with an addon's temper bear small knobs on their stems, in its colour.

**Text:** `<modid>.glebe.allele.<path>` is the gene's name and `<modid>.glebe.trait.<path>` is what it does, shown on a scion. `<modid>.glebe.hint.<path>` is optional: one line saying where the gene might be found, which the Herbal shows a player who hasn't met it yet. Without it, the Herbal says nothing tells where it grows.

**Taking the addon out:** strains that carried its genes keep growing, with the plain gene of that place instead.

VoidHeart holds at most 256 genes, its own included.
