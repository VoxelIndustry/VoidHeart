---
name: effect-brief
description: Agree on how a VoidHeart visual effect should look before writing it. Use when the user asks for a new or reworked effect, animation, particle, beam, glow, hologram or other visual whose look isn't fully specified, or after feedback shows an effect reads as the wrong thing, such as "it looks like a shield". Skip it for a precise instruction or a value change like "make it fainter".
---

# Effect brief

An effect that misses the intended look costs a full build and in-game review, and words leave a lot of room. "Barrier assembling itself" first came out as growing tiles, then as an energy shield. A few lines agreed up front are much cheaper.

## When to use it

- **Write a brief** when the look is open: a new effect, a rework, or an effect that reads as the wrong thing.
- **Skip it** when the user has already decided. "Add a soft halo behind each glyph" or "the beam should disappear a bit slower" should just be done, because a brief would only add a round trip. If they've specified part of an effect, treat that part as settled and only raise what's open.

## The brief

Before writing code, read what already exists nearby, then reply with this. Keep it short enough to answer at a glance:

```markdown
**Reads as:** the one idea a player should take from it, such as "the barrier assembling itself".
**Must not read as:** the nearest wrong idea, such as "an energy shield".
**Motion:** where it starts, how it spreads, how it ends, and how long each part takes in ticks.
**Color and light:** colors, opacity, and whether it glows in the dark or takes world light.
**Prominence:** whether it's the focus or a background, and what must stay readable through it.
**Irregularity:** what varies, so it doesn't look mechanical.
**Draws on:** the closest existing effect, and what differs from it.
**Cost:** a rough idea of what's rebuilt per frame at the largest realistic size.
```

If the direction itself is open, offer two or three directions that are clearly different, not variations of one idea, each described in those terms with your recommendation first. Then wait for the user's answer before writing the effect.

## What past feedback teaches

Check each brief against these, since they're what the user has sent back before:

| Feedback | What it taught | Where |
|---|---|---|
| "more like a energetic shield" | Size and borders set what it reads as. Smaller tiles and discreet borders read as assembly | `BarrierMosaicRender`, `80d73b1` |
| Propagation points "should be randomized" and animate toward merging | Fronts need several random seeds that meet | `BarrierMosaicRender` |
| Ripples should be "less perfect and more disturbed" | Clean geometry looks artificial here | `oculus_hologram.fsh`, `b0b216a` |
| "Still too dull", twice | Things meant to glow should be emissive, with a halo if needed, and match the brightness of what's around them | `ShatterForgeRuneParticle`, `f839dd1` |
| Terrain and contours "too visible", "too bright" | Background layers should sit well below the foreground | `TravelMapScreen`, `134d1b9` |
| Lines should be fainter farther from a node | Fading ties an effect to its source | `TravelMapScreen`, `7ed42c8` |
| Motes "too visible", movement "not smooth" | Slow small dots show pixel stepping, so soften them or give them tails | `TravelMapScreen`, `90eff0f` |
| Beam should "form with an animation" and disappear "from the sources to the target forge" | The direction of motion carries the meaning: energy flows toward what uses it | `VoidBeamRender`, `faadddf` |
| Only the focused beam takes the attuned color, and collector strands carry theirs | Color marks what something is, so apply it selectively | `VoidBeamRender`, `EssenceStrandRender` |
| "Not right for minecraft, too detailed", then heads "more embedded" and "a huge droplet" | Smooth meshes and noisy skins read as foreign, and separate parts read as a bundle. Use plain cuboids and sink parts into one mass | `TormenterDroplet` |
| "Should be more at the level of the other effect of the mod. With textures and depth" | Untextured additive shapes in vertex colors read as a placeholder, and wash out to a white blob by day. Build an effect in layers with pixel textures: a solid textured body that writes depth, additive textured layers around it, and dark parts in front of the light | `KleinStarRender` |
| A picture's relief "too intense", "a bunch of pillars raised from the mosaic instead of something coming out" | Pixels lifted each to its own height read as columns standing on the surface. Lift one body that rises from nothing at its edge, keep steps between neighbours to a crack, and keep what glows in the cracks dim, or it becomes a net over the body | `MosaicPicture` |
| Reckoning map's lilac lines "too quiet" | A dotted line on a dark surface all but vanishes under half alpha. Keep lines joining lit parts near those parts' brightness, or the map reads as loose items | `ReckoningHologram` |
| Pocket heart veins as raised pixel cubes: should look "more like how minecraft does vines, more reach and less thickness" | Growth that creeps over things reads as vines when it has no thickness and spreads far. Paint it into the surface, hang it as crossed one-pixel strands, and lay it a tenth of a pixel over the floor as vanilla does sculk veins, reaching blocks out | `HeartForm`, `FloorVeins` |
| Rapier punctures "too detailed" | A sprite drawn finer than the world's 16 pixels a block, with soft alpha and smooth stretching, reads as a decal from another game. Size effect sprites in block pixels, keep alpha to a few flat steps and change size in whole steps | `PunctureRender` |
| Floating orbs "weird to have Minecraft fire suspended in the air", and a crown of flames "too low" with each flame "not discernable" | Fire-block flames only read standing on something; fire floating free should be a ball of fire facing the viewer. A ring of small flames needs gaps wider than each flame and a place that reads, here where a head's top would be | `FuneraryOrbRender`, `DullahanRender.CrownLayer` |
| Pocket heart "no zfighting and no mixels", after overlapping boxes and a scaled beat | An organic mass of boxes at fractional sizes, or scaled smoothly, cuts texels into slivers. Build it from whole pixels of the block and show a beat as a second shape a pixel wider | `HeartShape` |
| A grin cut as a hole in a dark shape "not scary at all", "take inspiration from the large wraith one" | A hole reads as a gap or a neck. A grin reads as one when it shows teeth: two rows of lit teeth split by a dark line, corners climbing to the eyes. Then "a shadowy palette, the grin less wide": on a dark figure keep the teeth in smoky shades and only a little wider than the face | `TitheMarks`, `StalkingWraithModel.setupMouth` |
| A reaching arm drawn as a tapered, wavering band "looks very odd", should be "more apparent that it is a limb" | A smooth taper reads as a tendril or a crack. Straight bones of near-even width bent at an elbow, and a hand with jointed, clawed fingers and a thumb, read as a limb | `TitheGesture` |
| Horns that curl down "should not drop down but stand upward", then "taller and fold slightly inward" | Horns read as menace when they rise tall and their tips lean back in; a drooping curl reads as ears or wings | `TitheFigure.hornStep` |
| A grave mound's dirt "pixels are stretched" | A block sprite laid across a face longer than a block stretches. Cut hand-built faces at the block grid and take each piece's UVs from its place in its block, so a pixel stays a sixteenth of a block | `PsalmCurse.box` |
| A swarm of dust motes "looks too much like a redstone particle", "not dense enough", then distant clouds should be "a darker mass" | Vanilla dust reads as redstone whatever its colour. A swarm reads as one when hundreds of shaped specks move as a body, each on its own path; keep them small near the eye, and draw far ones larger and darker so the cloud closes into a mass | `SwarmGnatParticle`, `SwarmClient` |
| A figure in the player's own skin should look "more zombie like, torn flesh, ribs" | A tint alone reads as a dim player. Lay a skin-layout overlay of wounds, exposed bone and rot on the same model inflated past the skin's outer layer, so it shows over clothing without fighting it | `PsalmCurse.decay`, `.claude/tools/psalm_textures.lua` |
| Firmament's power lines at a texel's width: "the stars are too fine relative to the gold lines", should have "finer details and more look like gold" | Lines beside a screen-fine starfield must be as fine, so draw them in the shader below texel size. Gold reads as metal from a profile across it, crown to dark edge, with a sheen and a slow shine, not from a flat amber | `armour_void.fsh` |
| Complex runes as bevelled glowing decals "weird for minecraft"; then flat redstone-like borders "a lot slimmer", "same glistening effect as in the UI", edges should "actually come from the complex", tinted by the runes they link, "with a motif evoking runic magic" | In-world runes should match how the screen draws them, not a new style: the screen's density and rim glint, and links that grow out of the runes they join and carry their colours, not generic wiring | `ComplexRender`, `FaceRuneImage` |
| Plant tendrils drawn as a loose curl on a flat sheet read as a scribble from afar, and bone thorns as white blooms | A thin line with gaps loses its shape at a distance. Give a curl a body, a tight coil a pixel thick with the dark between its turns filled in, on a stem that shows, but slim: two pixels thick it read as gold blocks. Keep the palest shade of a small mark to its very tip | `GlebeFoliage.tendril`, `glebe_marks.lua` |
| Essence threads as two thick strands, one paled toward white | They read as candy canes. Keep a wound thread's strands a pixel thick, open enough to see between, the second a deeper shade of the same colour, and curve its way | `FeedingThread` |
| A commanding skull "does not have a lower jaw nor a dangling spine", punched cards hang from it instead | A narrow strip hanging under the middle of a skull still reads as a spine from afar, whatever is drawn on it. Pin what dangles to one cheek, the sides and the back, in sheets of uneven length with gaps between | `PunchedSheets` |
| A seam of daylight drawn as an even lit line along a block read as an LED strip | Light coming through a crack opens and shuts along its way: vary its width, shade and glow by slow noise, keep it thin and pale, and keep it off whatever surface it would otherwise frame | `SeamLight` |
| Sky tentacle "large blocks of stretched textures that don't fit together" | A chain of separate boxes, each with its own sprite and set off the last, reads as stacked crates. Draw a limb as one body: pieces that share their corners, and one texture laid by the block along its whole length | `SkyTentacleRender` |
| Last scene's hall "way too detailed for minecraft, it does not fit its style", cut in quarters and eighths of a block with carved relief, a mirrored floor and a fine sky | A place reads as the game's when it could be built in it: whole and half blocks, the game's own block textures, its corner lighting and no reflections. Make it grand by how many blocks it takes, not by how finely they are cut, and draw a sky in pixels as large as the sun's, in a few flat shades. Gold shaded toward grey turns green, so shade it toward red | `HallPlan`, `last_sky.fsh` |
| Then its columns "too plain, they look like monochrome blocks" | Vanilla's quartz is nearly one shade, so a tall thing built of it alone reads as a blank post, all the more in the dark. Give it parts in two tones, a dark foot, a pale base, a carved band between dark rings and a wider carved capital, deepen the texture's own pattern in the shader, and let the light fall off up its height | `HallPlan.column`, `last_hall.fsh` |

These are lessons, not rules to apply everywhere. The user's request wins where they conflict. When new feedback teaches something else, add a row here.

## After agreement

1. **Use `voidheart-rendering`** to choose how to draw it.
2. **Build the smallest version that can be judged,** usually the riskiest part of the look, before polish and variants.
3. **Put every look value in a named constant** at the top of the class, so a note like "too bright" only needs a value change.
4. **Use `verify-in-game`** and capture the moments named in the brief, such as start, middle and end. Compare the frames against the brief's "Reads as" and "Must not read as" lines.
5. **Show the frames and say where it falls short.** Screenshots can't show how motion feels and the look is the user's call, so don't declare it right. Ask them to review the motion in the game.

## Handling feedback

Change what the feedback is about and leave the rest alone, so each review only has one thing to compare. If an effect comes back twice for the same reason, such as "still too dull", the value probably isn't the issue. Rethink the approach, as with the runes, which only landed once they rendered emissive with a halo behind each glyph.
