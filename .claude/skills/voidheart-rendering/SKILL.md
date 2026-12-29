---
name: voidheart-rendering
description: Render conventions and known failure modes for the VoidHeart mod on Minecraft 26.3. Use before writing or changing anything that draws, including block entity and entity renderers, particles, previews, holograms, overlays, item models, GeckoLib models and GUI screens, even for a small tweak. Also use whenever the user reports flicker, z-fighting, flashing, mirrored or misplaced visuals, wrong transparency, ignored clicks in a screen, or a render slowing the game.
---

# VoidHeart rendering

Most VoidHeart fix commits since the 26.3 port are rendering bugs that compiled and passed unit tests. This skill is for choosing correctly before coding. It doesn't prove anything works, so finish with the `verify-in-game` skill.

## Before writing code

Read the closest existing renderer below, then state three things in a few lines:

1. **Render type and why.** What it does for depth writes, blending and culling, and what happens where its geometry overlaps itself.
2. **Layering.** What else can occupy the same surface, and how they stay apart.
3. **Per-frame cost.** How many quads or GUI elements are rebuilt each frame at the worst realistic size, and what is cached.

These three decisions caused the flicker, z-fighting and slowdowns listed below, and they are much cheaper to settle here than after an in-game review.

Keep sizes, colors, alphas and timings in named constants at the top of the class, as `TravelMapScreen` does with `MOTE_ALPHA`. Feedback like "too dull" or "too visible" then only needs a value change.

## Choosing how to draw

| Need | Use | Read first |
|---|---|---|
| Additive glow that overlaps itself: ribbons, waypoints, lines | `VoidHeartRenderTypes.GLOW` | `AnchorWaypointRender`, `LeyDebugRender` |
| Colored quads that must keep their hue on bright backgrounds | `VoidHeartRenderTypes.MARKER` | `OculusMarkers`, `OculusLeyLayer` |
| Textured additive glow in the world that must not wash out to white by day | `VoidHeartRenderTypes.radiant` layers over a dark `tint` sheath of the same shape, plus `radiantThrough` for what shows behind walls | `LeyDiviningRender` |
| Textured beams and veils | `RenderTypes.beaconBeam(texture, true)` | `VoidBeamRender` |
| Ghost or preview blocks | `RenderTypes.translucentMovingBlock()` | `ForgePreviewRender`, `PillarPlacementRender` |
| Geometry that ignores world light | `RenderTypes.entityTranslucentEmissive(...)` | `GeometryParticle`, `BarrierMosaicRender` |
| Glowing parts of a model | `RenderTypes.eyes(...)` | `BeholderRender`, `ShoulderEyeRender` |
| Large, mostly static geometry | Cached GPU meshes built off-thread | `client/render/oculus/OculusRenderer` |
| Flesh, teeth or eyes on a screen or the HUD | Two-unit blocks in `MawFlesh`'s palette and dither, outlined dark, never smooth gradients | `MawFlesh`, `HymnMesh` |
| Expensive, unchanging GUI content | Bake once into a texture and blit it | `TravelMapScreen` |
| A block item that shows its GeckoLib block model | Special item model and `GeoItemRenderer` | `RavenousCollectorItemRender` |
| An item that is 3D in the world but flat in screens | Item model `select` on `display_context` with only `gui` flat, as `ModelsProvider.generateFlask` does. The `FIXED` context then draws the 3D model in block entity renderers | `PlacedFlasksRender`, `AthanorRender` |
| A vanilla item drawn with a mod model in one renderer only | Copy the stack and set `DataComponents.ITEM_MODEL` to a mod `items/` definition, so vanilla's own model stays untouched | `FlaskModels.forDisplay` |
| Particles in a research scene | A `SceneEmitter` on the script with `scene.particles` or `scene.puff`, ready-made ones in `SceneFx`. Never the particle engine: a scene is worked out from its tick alone, so each particle's place comes from its number | `SceneFx`, `SceneParticlesRender` |
| A rod-shaped item with its own model in the hand | A hand-written upright model with `display` transforms, flat only in `gui` through the same `select`. Vanilla's handheld rotation `[0, -90, 55]` suits a sprite drawn corner to corner, so an upright model needs 45 less on Z to point the same way; a negative Z from there tips its top up toward the arm. Changing the rotation moves the grip, so re-derive the translation and check idle and first person in screenshots | `klein_star_staff.json` (removed with the Klein Star item; see git history), `MixinHumanoidModelKleinStaff` |
| A pass over the whole finished frame, with values that change every frame | A `post_effect` chain run from a mixin at the tail of `GameRenderer.applyPostEffects`, since no Fabric event fires that late. Vanilla bakes a pass's uniforms once, so swap its uniform buffer through accessors each frame. Skipped under Iris | `KleinDim`, `klein_dim.fsh` |
| A block item drawn like its block entity renderer | `SpecialModelRenderer` with a record argument, one new draw state per submit since geometry is built later in the frame. Slots cache what they first drew, so it stays still | `MalignantTormenterItemRender` |

Block entity renderers read the world in `extractRenderState` and only draw from that state when submitting. `RavenousRelayRender` is a short example. World-level drawing goes through `LevelRenderEvents`, registered in `VoidHeartClient`.

If nothing in the table fits, copy the closest vanilla pipeline as `VoidHeartRenderTypes` does, and document in a comment why it differs.

## Known failure modes

| Symptom | Cause | Fix | Commit |
|---|---|---|---|
| Glow flickers as the camera moves | Vanilla `lightning` writes depth and its quads re-sort each frame, so overlaps hide each other in a camera-dependent order | Use `GLOW`: no depth writes, order-independent additive blending | `27f73ad` |
| Geometry jitters far from the world origin | Camera-relative position subtracted in float | Subtract in double, then cast (`LeyDebugRender.relative`) | `27f73ad` |
| Z-fighting on a double-sided quad | The particle pipeline doesn't cull back faces, so a reversed copy fights the original | Draw the face once | `f839dd1` |
| Z-fighting between layers | Coplanar surfaces, such as a hologram on its table or border | Separate them by a small offset, or stop drawing the hidden one | `b0b216a` |
| Faces flash from some angles | An effect applied to faces where it can't hold steady, like scanlines on block tops | Limit the effect to the faces where it works | `b0b216a` |
| Particle or effect blinks periodically | Respawning it rerolls its look | Keep one instance alive and update it | `f839dd1` |
| Text or overlays mirrored, or turned away | Since 26.1 the camera orientation faces the other way than 1.20's entity dispatcher rotation | Rotate 180° around Y for camera-facing geometry, around X for text and sprites | `eabe2d4` |
| A placed block renders translucent | 26.3 picks the chunk layer from texture transparency | Make the block texture opaque and apply ghost alpha when drawing | `6eaa6fe` |
| GeckoLib block item sits too high | GeckoLib centers item models, but block models stand on their bottom | Override `adjustRenderPose` | `07440ce` |
| Screen slows the game | About ten thousand GUI elements rebuilt each frame | Bake into a texture | `90eff0f` |
| Clicks in a screen are ignored | 26.3 renumbered mouse buttons, so left is no longer `0` | Compare with `InputConstants.MOUSE_BUTTON_LEFT`, never a literal | `6137f55` |
| An entity kept out of the world draws nothing or throws "Tried to access entity ID before ID assignment" | Its render state reads an id only joining a world assigns | Call `setId` on it before `createRenderState` (`TormenterHeads`) | |
| No cracks while a block entity is being mined | The game passes `breakProgress` as null to anything with `shouldRenderOffScreen()` true | Look it up in `ClientLevel.destructionProgress()` while extracting (`MalignantTormenterRender.crumbling`) | |
| Pinholes showing the sky through a model split across several blocks | `cullface` on a face between two pieces of it, which a neighbour's simplified shape hides though the neighbour's model doesn't cover it | Only put `cullface` on faces of the structure's outside (`armillary_base_corner.json`) | |
| A scene's particle near the ground shows as a sliver | Its square faces a camera looking down, so its near half dips under the floor and fails the depth test | Start it a third of a block up, as the fissure scene's ink does | |
| A mark drawn flat on the ground breaks into pieces | It passes under the model of the block that casts it, or lies at one height across blocks of other heights. Ribbons whose edges are worked out per segment also notch on curves | Keep it clear of the model's footprint, fade it over blocks whose ground differs, and share each point's edges between its two segments (`LeySeams.swirl`) | |
| A mob's flat plates or touching boxes z-fight, or show their blank back face as if inside out | Vanilla's entity cutout culls nothing since 26.3, so both faces of a flat box share a plane, and so do two boxes ending on one plane | Give a flat box one face (`ModelBoxes.FRONT`), and grow or shrink one of two meeting boxes by `ModelBoxes.GAP`. `MobModelGeometryTest` checks every mob model | |
| Hand-built geometry looks inside-out, its far inner faces showing through | Faces listed clockwise seen from outside, so a culling render type such as `entitySolid` drops the near ones. Right normals don't help | List each face's corners counter-clockwise seen from outside, as `ArmillaryRender.box` does (`ArmillaryRender.linkQuad`) | |
| Model parts drawn apart from their entity shift or twitch | Renderers share parts between entities and move them when flushing | Copy the cubes and their poses once, then compile the cubes yourself (`TormenterHeads`) | |
| Something worn on the body pokes through the face when the head turns | Body geometry above y 0 runs inside the head, which turns apart from the body | Stop parts hung on `body` at its top face, y 0 (`ApparatusWornRender`) | |
| An effect timed from a server game time starts late, or not at all in a capture | The client's game time can trail the server's by a few ticks, so `now - serverTick` is still negative when the synced change arrives | Time what follows a synced change from when the client sees it change (`PunctureRender` snaps) | |
| Water or other translucent blocks vanish behind an entity hidden from the camera | Returning false from `isBodyVisible` makes `LivingEntityRenderer` draw a 15% ghost that writes depth, so water drawn later is culled behind it | Skip submitting the body yourself when it should be hidden (`ShoulderEyeRender.submit`) | |
| A mob darkened by its model tint flashes bright red when hurt | The hurt overlay is mixed in after the tint, so it isn't darkened with the rest | Clear `hasRedOverlay` on the render state while it is dark (`MixinLivingEntityRendererSwallow`) | |
| Half the shapes of a hand-built GUI element are missing, on some screen edges or sides only | The GUI pipelines cull back faces, so quads mirrored into place (bottom or left edge, flipped frames) wind the wrong way | Emit every quad counter-clockwise on screen, or check its signed area and reverse it (`HymnMesh.rect`) | |
| A worn model or mob reads as plastic | Flat colour fills on its skin, lit evenly by the entity shader | Speckle every face a shade up or down, light its top edge and darken its bottom one, as `automaton.png` does (see `aseprite-texture`) | |
| A rounded mass of overlapping boxes shows its glow layer twice and fights at shared planes | Every box's faces are drawn, coplanar or buried ones included, and the glow layer draws on all of them | Fill whole pixels and draw only the faces where filled meets empty, merged into rectangles (`HeartShape`, checked in `HeartShapeTest`) | |
| Pale speckles on a glowing part turn grey where it is dimmed or shaded | Darkening a light, low-saturation texel through vertex colour or face shading greys it | Keep the solid texture saturated at a fixed shade, and lay the brightening over it as an `eyes` layer on the same faces whose alpha carries the glow (`VoidHeartRender` veins) | |
| A mob with an `eyes` glow layer renders near black, or its glow reads as dull paint | `eyes` blends `TRANSLUCENT` in 26.3, not additively, so opaque black texels in the glow texture paint over the model, and a glow dimmed through its RGB paints a darker colour instead of fading | Keep unlit glow texels clear, and fade or flicker a glow through its alpha with the colour left whole (`ForemanRender`) | |
| A glow laid over a dark `tint` sheath comes out grey, the sheath washing over it | The sheath can be drawn after the radiant layers, so it darkens them instead of the sky behind them | Make the dark under a glow solid (`entityCutout`), drawn in the opaque pass before any light, with the glow a little in front (`AltarRiftRender`) | |
| Part of a block model pulled out of a wall, such as an open drawer, renders black on its sides and top | 26.3 lights every face of a full-collision block's model from the block beyond that face, even faces set back inside, so they take the wall's light, which is none | Give that state a shape that includes the part, so it is no longer a full cube, and an empty occlusion shape so light enters its block; turn off ambient occlusion for that model, or the wall round it shades it dark (`CatalogueDrawerBlock`) | |
| Several submits of one model part all draw in the same place, the last one set | `submitModel` sets the model up from its state only when the frame is flushed, so changing one shared state between submits leaves every submit with the final values | Give each submit a state object of its own, made once with the render state (`PilgrimRender`'s rune states) | |
| A two-sided sheet is lit on one side and dark as a block's underside on the other | `entityTranslucent` and the other `PER_FACE_LIGHTING` entity pipelines turn the normal of a face seen from behind, so no normal suits both sides | Use `entityTranslucentCull` and draw the sheet once per side, the back wound the other way, both with the normal you want (`SandfallRender`) | |
| A jagged arc or lightning bolt looks chopped into pieces, with bright knots and gaps at its bends | Each piece drawn as its own crossed-plane ribbon, cut square at both ends, so bends overlap (additive knots) or part (gaps), and the plane standing off a face reads as a separate stick | Lay the whole arc as one strip, each joint's edge shared by both pieces and turned halfway between them, flat on the surface under it or facing the camera in the air, with a joint set where it folds over a block edge (`PulseArcsRender.strip`). `LeapingArc.ribbon`'s width is a half-width | `516576563` |
| Haze or a fade over something drawn large in the sky looks like a screen door or a checkerboard | Ordered (Bayer) dither in its texture, whose texels there are several screen pixels wide | Use flat alpha steps whose edges wander by smooth noise, and light only the outermost step's edge, or each step reads as a contour line (`shores_vision.lua`'s haze banks) | |
| Something drawn through `wraithHusk` reads as a flat black blob, its shape lost | The husk shader takes its violet sheen from the texture's brightness, so a dark texture comes out as near-black ink with no shading | Give it a mid-grey speckled texture (`gathering_hand.png`) and let the shader colour it; mark edges through the vertex colour's green flare channel | |
| Pale one-pixel seams along a texture's pixel edges in a shader that discards | `fwidth` or `dFdx` taken after a `discard`, which leaves derivatives undefined in the quad | Take every derivative before the first discard, and clamp what comes of it (`armour_void.fsh`'s `blur`) | |
| A line drawn per texel of a map, from each centre to its neighbours, pinches to nothing where it runs diagonally | The diagonal crosses the corner of two texels beside it that never draw it, so its width is cut off there | Have every texel draw each segment from the line texels in the 3x3 round it, not only its own (`armour_void.fsh`) | |
| A line drawn through texel centres runs half a texel off the middle of a face or channel an even number of texels wide | The middle of an even width falls between two texels, and the line sits on one of them | Store a half-texel shift per texel in the map's spare channel and thread the line through the shifted centres (`armour_void.fsh`'s `centreOf`) | |
| Something drawn far past the far plane by shrinking it toward the camera sways or bounces as the player walks | View bobbing's translation sits in the projection matrix, so it moves the shrunk geometry by the bob over the shrink, hundreds of blocks at the true distance | Project the true position and hold the depth in the vertex shader instead: `gl_Position.z` set to a constant gives a depth of that over the distance, which never reaches the far end of 26.3's reversed depth (`palatine_horizon.vsh`) | |
| Far geometry hidden behind terrain or nearer masses still costs a full shade per layer, tanking the frame where many layers overlap | Writing `gl_FragDepth` turns off early depth tests for the whole program, even in a branch never taken | Work the depth out in the vertex shader, and draw the nearest pieces first (`PalatineHorizon.prepare`) | |
| Thin lit lines in a block's overlay break into dots from afar that flicker as the camera turns | An overlay with clear texels is a cutout, and 26.3 mipmaps a cutout by scaling its alpha to keep the coverage, so far texels pass or fail the alpha test by turns | Force the overlay translucent in the model (`{"sprite": …, "force_translucent": true}`), mipmap it by the mean in its `.mcmeta` (`"mipmap_strategy": "mean"`) and colour its clear texels as the nearest lit one, so a far line fades by its alpha alone (`palatine_textures.lua`'s `saveGlow`) | |
| A full-screen pass that finds each pixel's place from the depth changes nothing, as if every pixel were sky | With no vanilla post effect requested, `GameRenderer.render3dHud` clears the main target's depth to draw the hand, so by `applyPostEffects` it holds only the hand | Run the pass at the head of `render3dHud`, after the world and before the hand (`MixinGameRendererPalatineBreath`), and remember the far end of 26.3's depth is 0 | |
| A beam of several textured strips looks too fine for the game, though each strip's pixels are large | The strips overlap at different angles and widths, so their pixels cut one another into slivers | Work the whole beam out on one grid of square pixels on a single sheet facing the eye, and cut each column's runs wherever its neighbours' are cut, or pinholes show (`BlessedRay.beam`) | |
| A ragged edge drawn in screen rows, such as an opening circle, reads as scan-line glitch | Each row of pixels takes its own random offset, so neighbouring rows disagree | Vary the edge smoothly with the angle round the shape, in a dozen or so eased lobes (`FallThroughLook.lobes`) | |
| Animations move in visible steps, in worlds played over a hundred hours only | `getGameTime() + partialTicks` is a float, which holds no part of a tick past 8.4 million ticks | Take the time from `GameClock.looping`, or `GameClock.exact` for what is measured from a kept game time, and subtract or wrap an exact time before casting it to a float. GeckoLib's own clock had the same flaw, mended by `MixinClientUtilGeckoClock`. `OldWorldSmoothnessClientTest` checks block entity renderers | |
| Solid full-bright cubes drawn through `entityCutout` look like dull clay, not lit | Their faces are wound clockwise seen from outside, so the shader takes them for back faces and turns their normal away from the light. Nothing is culled, so the shape still looks right | List every face counter-clockwise seen from outside (`NurseryFxRender.CUBE`) | |
| Geometry meant to hang under a surface whose shader fakes the depth beneath it is hidden | The surface is one opaque sheet that writes its own depth | Draw the geometry where it is seen but at the depth of the point of the sheet it is seen through, worked out in the vertex shader, nearest last and each a hair over the last, and leave out what the faked scene hides (`star_thread.vsh`, `FeedingThreadRender`) | |
| A ribbon facing the eye shows a dull triangle where it turns end-on | Its pieces twist there, and `entityCutout` turns the normal of the half seen from behind, whatever way the piece is wound | Draw it through `itemCutout`, which never turns a normal but culls, laying each piece both ways round (`StellarFangRender.piece`) | |
| Two blended layers of one effect, such as a dark and a light over it, look right in one launch and wrong in the next | The game batches custom geometry by render type in a `HashMap`, so render types of one order are drawn in an order that changes from launch to launch, whatever order they were submitted in | Give the layer that goes under a lower order, `collector.order(-1)` (`VoidFissureRender`'s crack) | |
| A splash or thrown sparks where a beam lands draw, yet nobody sees them | They are no wider than the beam before them, whose coats write depth and hide them from nearly every side | Have the splash reach a block past the beam's edge, and throw what flies from that edge outward rather than from the middle (`SunBeam.lands`) | |
| Something eased grows huge, or runs off its texture, once its time is past | `Mth.smoothstep` doesn't clamp: past 1 it climbs steeply | Clamp what goes into it, `Mth.smoothstep(Math.clamp(share, 0, 1))` (`BudPosture.eased`) | |
| A hollow shell built of whole lumps has pinholes where it curves | Its thickness is taken by shrinking the outline, which leaves it thinner than a lump where the axes differ | Count a lump as shell when any lump beside it, across a face or an edge, lies outside (`PodShape.deep`) | |

Run `git show <commit>` when you need the full change. If a fix teaches something new, add a row here in the same change, so the next renderer benefits from it.
| A long entity, such as a runner or a chain, vanishes once the camera is some 25 blocks from it | Vanilla draws an entity only as far as its box's average size, 64 blocks for each block of it at most | Override `shouldRenderAtSqrDistance` with the distance it should be seen from (`RunnerStretch.SEEN`) | |

## Iris

`CraftingVoidRender` has a separate path for Iris (`IrisCompat.useIris()`), so changes there need both paths updated. Treat shader-pack behavior as unverified unless it was actually run with Iris, and say so when reporting.

## After coding

Use `verify-in-game`. A single screenshot can't show flicker, so ask for a camera sweep on anything translucent, additive or layered. Also view anything camera-facing from at least two sides.
