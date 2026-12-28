# Notes for agents writing a VoidHeart addon

This is for coding agents, and anyone working like one, who build an addon against VoidHeart's API. [The guide](README.md) says how each part of the API works. This page says what to do, what the API won't do, and what VoidHeart's play expects of whatever an addon adds.

Read the guide and the test addon in [`src/testmod`](../../src/testmod) before writing anything. The test addon uses every part of the API and is checked in game, so copy its shapes rather than guessing.

## Working with the API

- **Depend on the API alone.** Compile against `net.voxelindustry:voidheart-api`, and import only from `net.voxelindustry.voidheart.api` and the packages under it. Everything else in VoidHeart may change in any release without notice. Don't reach into it by reflection or mixins: an addon that does breaks on the next update, and its bugs get reported against VoidHeart.
- **Check the version you build against.** `VoidHeartApi.VERSION` follows semver, apart from the mod's own version. `fabric.mod.json` can only depend on the mod's version, so depend on the VoidHeart release you tested with or later, and if your addon needs a feature from a later minor version, check `VoidHeartApi.VERSION` at start and tell the player plainly when it is too old. The `api.abomination` and `api.glebe` packages are experimental and may change in a minor version, so test again on each VoidHeart update if you use it.
- **Register from the entrypoints, and only there.** The registrar is good only during `register` and `registerClient`. Don't keep it, and don't register from events, commands or a later tick.
- **Keep client code in the client entrypoint.** A dedicated server never loads `voidheart-client`. Anything naming client classes, such as a part's or form's look, goes there.
- **Name blocks and items by tag.** Essence sources and catalysts, part reagents and carrier items are tags, because an addon's own blocks and items may not be registered when it runs. Ship the tag files as data.
- **Keep everything under your own namespace.** The registrar names what you register `<modid>:<path>`. Use your mod id for data files and text keys too, as the guide lists them.
- **Look things up through `VoidHeartApi` after the game has started.** Its `research()`, `essences()` and `runes()` answer once VoidHeart has started, not during registration.
- **Ship the text.** Every registered thing has text keys listed in the guide. A missing key shows as a raw key in the research map, the Graving Table or the organ.
- **Test in game.** Compiling proves little. Run a client with VoidHeart and your addon and use what you added: research it, grave its glyph, cast its litany, make its creature. VoidHeart's own command, `/voidheart`, has review commands for most systems, such as `/voidheart abomination spawn`.

## What the API doesn't do

Don't promise or attempt these through the API. If an addon needs one, ask for it in the issue tracker instead of working around it.

- **It opens these alone:** essences, constellations and research, glyphs and rune effects, rune carriers, cast and graven litanies, Graven Marks on tamed creatures, abomination parts, frame forms, and tempers and yields for the Glebe. There is nothing for machines, energy, dungeons and their mobs, the Daedalus, the Underway, the Shores, pockets, the hoard, curses or corruption.
- **It can't change VoidHeart's own content, but for giving a research more.** An addon adds beside it. It can't alter a built-in glyph, part, form or essence, or take one away. A `research_addition` file has an existing research give more, and only that: it can't change the research's cost, requirements or place, nor take away what it gives. Don't list recipes there that players could already use, since that locks them until the research is done.
- **Room is shared and small.** VoidHeart holds at most 64 glyphs, forty-four of them its own, and 64 abomination parts, eighteen its own. Every addon a player installs shares what is left, so register only what your addon needs. Frame forms go up to 256, and so do Glebe genes.
- **Synced registries mean matching installs.** Essences, glyphs, carriers, parts, forms and Glebe genes sync to clients by number. A server and its clients must run the same addons, and a client missing one can't join. Don't make an addon optional on one side.
- **Rune effects are a fixed set plus your own handlers.** A glyph lands the effects `RuneEffect` lists, or a `RuneEffect.Custom` that names a handler you registered. There is no way to change how a built-in effect applies.
- **Addon carriers answer only to their own triggers.** VoidHeart never fires an addon's carrier for its own triggers, such as a weapon's strike. The addon calls `VoidHeartApi.runes().fire` when its trigger happens.
- **Graven litanies only say who carries them.** VoidHeart never acts on a graven litany. The addon asks `carriesLitany` where its own effect happens, and its price is the mark's weight alone. Don't add a running cost on top of it.
- **Litanies don't override.** A rune answers as a litany by its glyphs alone, joined into one piece however they touch, so two litanies of the same glyphs clash: VoidHeart's own answers first, then the one whose id sorts first, and a warning is logged. Pick a set of glyphs no built-in litany uses, and `touches` that join them all, or the arrangement its page shows never answers.
- **Research has no position.** The research map places every research from the tree alone. You choose only what it requires. A research with very many branches is hung as a bunch, so a flat fan of dozens of research items under one parent makes the map hard to read.
- **Glebe genes go in two places only.** An addon adds tempers and yields, never habits, spreads, feeds, rivalries or steadiness. They are always recessive to VoidHeart's own, and every addon's ripe yield looks the same.
- **Organ scores come from your jar.** They are never read from a datapack, so a server and its clients always play the same notes.
- **Frames need your recipes.** VoidHeart registers your form's frame items, but your addon ships their models, names and the altar recipes that bind them.
- **One hidden constellation is out of reach.** VoidHeart keeps one late-game constellation hidden on purpose, and its look lives in code. Don't try to find, list, require or reveal it, and don't build content that depends on it.

## Respecting how VoidHeart plays

VoidHeart has rules it holds its own content to. An addon that keeps them feels like part of the mod; one that breaks them makes the rest feel wrong. Follow them unless the addon's whole point is to change one, and then say so plainly where players will read it.

### Cost and upkeep

- **No tedious upkeep.** Nothing decays and needs tending, and nothing needs repairing or topping up on a timer. Put a thing's cost in what it takes to build, the fuel it burns, the risk of getting it, or a trade-off in using it.
- **Gear changes how you play.** It doesn't add another material tier with bigger numbers. VoidHeart's Chthonian armour over netherite is the one exception, and an addon adds none. A part, glyph or form should do something different, not the same thing harder.
- **No hidden progression shown as numbers.** No XP bars, levels or percentages in tooltips or the HUD. Show progress through lore lines that change in stages, sounds or looks.
- **No two recipes in one machine share a catalyst.** A player always picks the craft by what they put in. Before choosing an essence's catalyst tag, an altar recipe's catalyst or a frame's binding recipe, check it isn't one VoidHeart or another addon already uses there. Move a shared item onto the pillars instead.

### Balance anchors

Match VoidHeart's own numbers. Don't go past them unless the cost goes up with it.

- **Glyph weight**, set against the graver's bearable strain: elements weigh 5. Forms run from 0 (Touch) through 5 (Bolt) and 10 (Chain, Beam) to 15 (Burst, Ward). Triggers weigh 0, 2 or 5, and tempers 5 to 15. A stronger glyph weighs more.
- **Glyph shape:** only weightless glyphs take a single cell. The rest grow with their weight. A shape turns on the slate but never mirrors.
- **Glebe gene weight:** VoidHeart's tempers and yields weigh 1 to 3 while they show. A gene that does more weighs more. A temper that only touches should stay weaker than a strike, and an armed strain should not become a wall of effects no foe can cross.
- **Carrier charge:** the staff holds at least 3,000 and 12 casts of its rune, a weapon at least 600 and 30 answers, and armour at least 400 and 40 answers. A weapon's answer draws what a cast of the same rune draws, an armour answer half that. Lesser slates are four cells a side, Greater five, Supreme six. Only staves take Supreme.
- **Research cost by tier:**

  | Tier | Insight | Knowledge | Knowledge a second |
  |---|---|---|---|
  | 1 | 1–2 | 15–40 | 0.25 |
  | 2 | 3–8 | 150–900 | 0.75–1.5 |
  | 3 | 16–66 | 1,400–24,000 | 1.25–3 |
  | 4 | 72–78 | 30,000–40,000 | 5 |

  The test addon's research is far cheaper so the tests run fast. Don't copy its costs.
- **Part weight:** VoidHeart's parts weigh 1, or 2 for the strongest, such as wings, a spitting gland or a carapace. `PartStats` factors stay near 1. A part that adds health, damage and armour at once is too much.
- **Form numbers:** each built-in form trades one strength for a weakness. Flesh mends 0.015 of its health a second and takes fire at 1.6. Earth hits at 1.3, moves at 0.85, takes physical blows at 0.7 and magic at 1.5. Metal has 1.2 health, 4 armour, moves at 0.8, takes physical blows at 0.6 and never mends. Wraith slips out of one blow every 5 s and crosses walls, but mends only 0.004 and strikes 1.75 times slower, at 1.25. A new form needs a weakness as clear as its strength.

### Play together, play anywhere

- **Solo is a covenant of one.** Research, repositories and pockets stay per player, and a mate's completed research only makes yours cheaper. Don't share progress across players any other way.
- **Each participant gets their own reward.** If your content gives a reward for a fight, give it to everyone who fought, as VoidHeart's bosses do.
- **Bases are anywhere, mostly the overworld.** Design for the overworld first. Never make the void pocket required for, or the best place for, something players build.
- **Pockets keep their size.** Don't grow a player's pocket. Large spaces belong to dungeons.
- **What hurts, hurts everyone.** An area effect that harms harms its user and their mates too, as lava does, unless it's plainly a ward.

### Words and looks

- **Lore lines are sparing.** Basic ingredients and intermediates get none. Machines and notable results may have one. Keep usage hints separate from lore.
- **Keep VoidHeart's secrets.** Don't reveal or name hidden late-game content, and don't describe what a curse does. Name your own content so it doesn't seem to.
- **Quiet blocks.** Machines and logistics blocks start from dark voidstone, keep metal to thin muted inlays and keep colour to a small glint.
- **Textures tile without repeating.** Give each surface one brick module, never bricks of different sizes side by side, and break up repeats with weighted random variants. Judge a texture on a randomly tiled 10x10 sample.
- **Creature looks are built from boxes.** A part's or form's look is boxes laid on the body. VoidHeart sets each box slightly proud of where you place it, so never offset boxes yourself to avoid flicker. Use the `Random` you're given, not your own, so a creature always looks the same.

## Before you call it done

- The addon builds against `voidheart-api` alone.
- A client and server with VoidHeart and the addon start, and a client can join.
- Every registered thing has its text, and none shows a raw key.
- What you added was used in game: researched, graved, cast or made.
- Its numbers sit within the anchors above, or the reason they don't is written down.
- No catalyst is shared with another recipe in the same machine.
