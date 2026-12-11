-- Draws the Gunlayer's texture and its three lights, and the block texture of its rangefinder, the trophy it drops.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Each box of GunlayerModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- The lights: the rubrum behind a glazed port in the boiler on its back burns while its section has power; the glyphs round its frame, arms and legs light
-- as it wakes; the three lenses of its rangefinder shine amber once it moves.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 128, 64

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end

local img = Image(W, H, ColorMode.RGB)
local eye = Image(W, H, ColorMode.RGB)
local glyphs = Image(W, H, ColorMode.RGB)
local rubrum = Image(W, H, ColorMode.RGB)

local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function light(layer, x, y, c) layer:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end

local IRON = { 70, 70, 76 }
local IRON_DARK = { 44, 44, 50 }
local SOOT = { 28, 28, 32 }
local BRASS = { 172, 134, 68 }
local BRASS_DARK = { 116, 86, 44 }
local PATINA = { 90, 136, 116 }
local BLUED = { 52, 58, 72 }
local BLUED_EDGE = { 118, 128, 146 }
local WOOD = { 92, 60, 40 }
local WOOD_DARK = { 64, 40, 28 }
local GLASS = { 20, 16, 18 }
local LENS_OFF = { 86, 56, 22 }
local LENS = { 255, 176, 64 }
local LENS_HOT = { 255, 226, 150 }
local GLYPH_OFF = { 54, 62, 58 }
local GLYPH = { 54, 197, 176 }
local RUBRUM_OFF = { 70, 20, 26 }
local RUBRUM = { 226, 48, 58 }
local RUBRUM_HOT = { 255, 150, 128 }

-- Worn metal: grain, verdigris in patches, soot gathering towards the top of a face.
local function metal(x0, y0, w, h, c, seed, verdigris, soot)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local here
      if verdigris > 0 and hash(x // 2, y // 2, seed + 100) < verdigris then
        here = shade(PATINA, (hash(x, y, seed) - 0.5) * 18)
      else
        here = shade(c, (hash(x, y, seed) - 0.5) * 12)
      end
      if soot > 0 and hash(x, y // 3, seed + 200) < soot * (1 - (y - y0) / h) then
        here = mix(here, SOOT, 0.55)
      end
      put(x, y, here)
    end
  end
end

-- A side face lit along its top edge and shaded along its bottom one, as the light falls on it.
local function side(x0, y0, w, h, c, seed, verdigris, soot)
  metal(x0, y0, w, h, c, seed, verdigris, soot)
  if h < 3 then return end
  for x = x0, x0 + w - 1 do
    local top = img:getPixel(x, y0)
    put(x, y0, shade({ pc.rgbaR(top), pc.rgbaG(top), pc.rgbaB(top) }, 14))
    local bottom = img:getPixel(x, y0 + h - 1)
    put(x, y0 + h - 1, shade({ pc.rgbaR(bottom), pc.rgbaG(bottom), pc.rgbaB(bottom) }, -16))
  end
end

-- The six faces of a box of the model. Returns where its front face starts.
local function box(u, v, w, h, d, c, seed, verdigris, soot)
  verdigris = verdigris or 0
  soot = soot or 0
  metal(u + d, v, w, d, shade(c, 12), seed, verdigris, 0)
  metal(u + d + w, v, w, d, shade(c, -26), seed + 1, verdigris, 0)
  side(u, v + d, d, h, shade(c, -8), seed + 2, verdigris, soot)
  side(u + d, v + d, w, h, c, seed + 3, verdigris, soot)
  side(u + d + w, v + d, d, h, shade(c, -8), seed + 4, verdigris, soot)
  side(u + d + w + d, v + d, w, h, shade(c, -14), seed + 5, verdigris, soot)
  return u + d, v + d
end

-- A band around the four sides of a box, rows counted from the top of its sides.
local function band(u, v, w, d, row0, row1, c, seed)
  metal(u, v + d + row0, 2 * (w + d), row1 - row0 + 1, c, seed, 0, 0)
end

-- A band of glyphs around the four sides of a box: dark marks on the body, lit on the glyph layer.
local function glyphBand(u, v, w, d, row, seed)
  for x = u, u + 2 * (w + d) - 1 do
    if hash(x, row, seed) < 0.55 then
      put(x, v + d + row, GLYPH_OFF)
      light(glyphs, x, v + d + row, GLYPH)
    end
  end
end

local function rivet(x, y) put(x, y, shade(BRASS, 34)) end

local function rivets(u, v, w, d, row, every)
  for x = u + 1, u + 2 * (w + d) - 2, every do rivet(x, v + d + row) end
end

-- Its frame: dark iron, a brass edge at the collar and waist, a brass bandolier of rounds across its chest, glyphs round its middle.
local fx, fy = box(0, 0, 8, 12, 5, IRON, 1, 0, 0.12)
band(0, 0, 8, 5, 0, 0, BRASS, 2)
band(0, 0, 8, 5, 11, 11, BRASS_DARK, 3)
rivets(0, 0, 8, 5, 1, 3)
glyphBand(0, 0, 8, 5, 8, 4)
-- The bandolier, from its left shoulder to its right hip: a strap of dark leather set with brass cases
for i = 0, 7 do
  local x, y = fx + 7 - i, fy + 1 + i
  put(x, y, WOOD_DARK)
  put(x, y + 1, (i % 2 == 0) and shade(BRASS, 20) or WOOD_DARK)
end
-- Its back, under the boiler: a row of vents
local bx = 5 + 8 + 5
for x = 1, 6 do put(bx + x, fy + 10, SOOT) end

-- The boiler on its back: dark iron in brass hoops, a gauge, and a glazed port over the rubrum cell it carries.
local tx, ty = box(26, 0, 5, 9, 3, IRON_DARK, 10, 0.06, 0.2)
band(26, 0, 5, 3, 0, 0, BRASS, 11)
band(26, 0, 5, 3, 8, 8, BRASS, 12)
-- The port is on its back, the face turned away: its back face starts after right, front and left
local px = 26 + 3 + 5 + 3
for y = 2, 6 do
  for x = 0, 4 do
    local ring = x == 0 or x == 4 or y == 2 or y == 6
    if ring then
      put(px + x, ty + y, shade(BRASS, (y == 2) and 14 or -12))
    else
      put(px + x, ty + y, mix(GLASS, RUBRUM_OFF, hash(x, y, 13) * 0.7))
      local heat = 1 - math.abs(x - 2) / 2 * 0.6 - math.abs(y - 4) / 2 * 0.4
      light(rubrum, px + x, ty + y, mix(RUBRUM, RUBRUM_HOT, math.max(0, math.min(1, heat + (hash(x, y, 14) - 0.5) * 0.3))))
    end
  end
end

-- Its hips, iron with a brass belt.
box(26, 12, 7, 3, 4, IRON, 15, 0, 0)
band(26, 12, 7, 4, 0, 0, BRASS_DARK, 16)

-- Its head: a narrow iron face with a slit for its left eye, the rangefinder's collar over its right; a brass helm with a jutting brim.
local hx, hy = box(42, 0, 5, 7, 5, IRON, 20, 0, 0.1)
put(hx + 3, hy + 2, SOOT)
put(hx + 4, hy + 2, SOOT)
for x = 1, 3 do put(hx + x, hy + 5, shade(IRON, -18)) end
box(62, 0, 6, 2, 6, BRASS, 22, 0.1)
for x = 62 + 6, 62 + 11 do put(x, 6, shade(BRASS, 24)) end

-- The rangefinder: a brass collar, and its lenses, amber glass in brass rims, lit once it moves.
box(86, 0, 3, 3, 2, BRASS_DARK, 24)
local lx, ly = box(86, 5, 3, 3, 1, BRASS, 26)
-- Its front is all amber glass, lit once it moves, hottest at the middle; its back dark glass
for dy = 0, 2 do
  for dx = 0, 2 do
    local middle = dx == 1 and dy == 1
    put(lx + dx, ly + dy, middle and LENS_OFF or mix(LENS_OFF, GLASS, 0.25))
    light(eye, lx + dx, ly + dy, middle and LENS_HOT or LENS)
    put(lx + 4 + dx, ly + dy, mix(LENS_OFF, GLASS, 0.6))
  end
end

-- The rifle: a dark wooden stock shod in brass, a blued receiver with brass fittings, a brass steam cylinder, a long blued barrel bright at its edges,
-- and a muzzle brake with its ports.
box(0, 17, 2, 3, 5, WOOD, 30)
band(0, 17, 2, 5, 2, 2, WOOD_DARK, 31)
for y = 22, 24 do put(0 + 5 + 2 + 5, y, shade(BRASS, -4)) put(0 + 5 + 2 + 5 + 1, y, shade(BRASS, -4)) end
box(14, 19, 3, 3, 7, BLUED, 32)
band(14, 19, 3, 7, 0, 0, BLUED_EDGE, 33)
rivets(14, 19, 3, 7, 2, 3)
glyphBand(14, 19, 3, 7, 1, 34)
box(34, 19, 2, 2, 8, BRASS, 35, 0.12)
band(34, 19, 2, 8, 0, 0, shade(BRASS, 22), 36)
box(0, 29, 1, 1, 16, BLUED, 37)
for x = 0, 33 do
  if x < 17 then put(x, 29 + 16 + 0, BLUED_EDGE) end
end
for y = 29 + 1, 29 + 16 do put(16, y, shade(BLUED, 20)) end
local mx, my = box(54, 19, 2, 2, 2, IRON_DARK, 38)
put(mx, my, SOOT) put(mx + 1, my + 1, SOOT)

-- Long iron arms, brass pauldrons edged dark with a rivet row, glyphs round the upper arm, dark gauntlet forearms.
box(98, 0, 3, 7, 3, IRON, 40)
glyphBand(98, 0, 3, 3, 4, 41)
box(98, 10, 4, 3, 4, BRASS, 42, 0.08)
band(98, 10, 4, 4, 2, 2, BRASS_DARK, 43)
rivets(98, 10, 4, 4, 1, 2)
box(110, 0, 3, 7, 3, IRON_DARK, 44)
band(110, 0, 3, 3, 0, 0, BRASS_DARK, 45)

-- Long iron legs banded in brass at the knee, with glyphs on the shin, on narrow dark feet.
box(114, 10, 3, 16, 3, IRON, 50, 0, 0)
band(114, 10, 3, 3, 7, 7, BRASS_DARK, 51)
glyphBand(114, 10, 3, 3, 11, 52)
box(62, 8, 4, 2, 5, IRON_DARK, 54)

img:saveAs(out .. "/entity/gunlayer.png")
eye:saveAs(out .. "/entity/gunlayer_eye.png")
glyphs:saveAs(out .. "/entity/gunlayer_glyphs.png")
rubrum:saveAs(out .. "/entity/gunlayer_rubrum.png")

-- The trophy: its rangefinder on a swivel over a voidstone foot, three amber lenses stacked before a brass collar.
-- The collar and lenses are unwrapped as a mob's boxes are, for GunlayerRangefinderRender, which turns them; the item's model and the block's swivel and
-- post, in UnderwayTrophyModels, take the same patches.
local block = Image(16, 16, ColorMode.RGB)
local function bput(x, y, c) block:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
local function bfill(x0, y0, x1, y1, c, seed)
  for y = y0, y1 - 1 do for x = x0, x1 - 1 do bput(x, y, shade(c, (hash(x, y, seed) - 0.5) * 12)) end end
end
-- Everything not named is iron, so the texture stays opaque
bfill(0, 0, 16, 16, IRON, 70)
-- The collar, 4 by 4 and 3 deep from (0, 0): brass, its sides seamed and riveted, its front a ring round a dark bore, its back a riveted plate
bfill(3, 0, 11, 3, BRASS, 71)
for x = 3, 6 do bput(x, 0, shade(BRASS, 16)) end
bfill(0, 3, 14, 7, BRASS_DARK, 72)
for x = 0, 13 do bput(x, 3, shade(BRASS, 12)) bput(x, 6, shade(BRASS, -26)) end
bput(1, 4, shade(BRASS, 34)) bput(8, 4, shade(BRASS, 34))
for y = 3, 6 do for x = 3, 6 do bput(x, y, (x == 3 or x == 6 or y == 3 or y == 6) and shade(BRASS, (y == 3) and 18 or -6) or SOOT) end end
for _, p in ipairs({ { 11, 4 }, { 12, 4 }, { 11, 5 }, { 12, 5 } }) do bput(p[1], p[2], (p[1] + p[2]) % 2 == 0 and shade(BRASS, 34) or BRASS_DARK) end
-- A lens, 3 by 3 and 1 deep from (0, 7): a brass edge, amber glass before, darker glass behind
bfill(0, 7, 8, 8, shade(BRASS, -4), 73)
bfill(0, 8, 1, 11, BRASS_DARK, 74)
bfill(4, 8, 5, 11, BRASS_DARK, 75)
for y = 8, 10 do
  for x = 1, 3 do
    local middle = x == 2 and y == 9
    bput(x, y, middle and LENS_HOT or ((x + y) % 2 == 0 and LENS or shade(LENS, -24)))
    bput(x + 4, y, mix(LENS_OFF, GLASS, 0.35))
  end
end
-- The post: dark iron, with its ends
bfill(8, 7, 10, 14, IRON_DARK, 76)
for y = 7, 13, 3 do bput(8, y, shade(BRASS, -10)) bput(9, y, shade(BRASS, -10)) end
bfill(10, 7, 12, 9, IRON, 77)
-- The swivel: a brass turntable, its rim and its top with a ring of rivets
bfill(0, 11, 5, 12, shade(BRASS, -10), 78)
bfill(11, 11, 16, 16, BRASS, 79)
for _, p in ipairs({ { 11, 11 }, { 15, 11 }, { 11, 15 }, { 15, 15 } }) do bput(p[1], p[2], shade(BRASS, 34)) end
for x = 12, 14 do bput(x, 13, shade(BRASS, -20)) end
block:saveAs(out .. "/block/gunlayer_rangefinder.png")
