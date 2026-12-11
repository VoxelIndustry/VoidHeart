-- Draws the Marshal's texture and its three lights, and the block texture of its lamp, the trophy it drops.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Each box of MarshalModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- The lights: the rubrum behind a glazed port in its cuirass burns while its section has power; the glyphs round its cuirass, skirts and arms light as
-- it wakes; the lens of its lamp shines amber once it moves.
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

local IRON = { 74, 72, 76 }
local IRON_DARK = { 46, 45, 50 }
local SOOT = { 30, 29, 32 }
local BRASS = { 176, 138, 70 }
local BRASS_DARK = { 120, 88, 44 }
local PATINA = { 92, 140, 118 }
local STEEL = { 160, 166, 172 }
local STEEL_EDGE = { 214, 220, 224 }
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

-- Rivets along a row of the four sides of a box, every few pixels.
local function rivets(u, v, w, d, row, every)
  for x = u + 1, u + 2 * (w + d) - 2, every do rivet(x, v + d + row) end
end

-- The cuirass: dark iron edged in brass, a brass ridge down its breast, a glazed port over the rubrum cell it carries, glyphs round its waist and a
-- grille over its back.
local cx, cy = box(0, 0, 10, 16, 8, IRON, 1, 0, 0.15)
band(0, 0, 10, 8, 0, 0, BRASS, 2)
band(0, 0, 10, 8, 15, 15, BRASS, 3)
rivets(0, 0, 10, 8, 2, 3)
glyphBand(0, 0, 10, 8, 12, 4)
for y = 8, 14 do put(cx + 4, cy + y, shade(BRASS, -6)) put(cx + 5, cy + y, shade(BRASS, -20)) end
-- The port: a brass ring round thick glass, the rubrum glowing behind it
for y = 2, 7 do
  for x = 2, 7 do
    local ring = x == 2 or x == 7 or y == 2 or y == 7
    local corner = (x == 2 or x == 7) and (y == 2 or y == 7)
    if corner then
      put(cx + x, cy + y, IRON)
    elseif ring then
      put(cx + x, cy + y, shade(BRASS, (y == 2) and 16 or -10))
    else
      put(cx + x, cy + y, mix(GLASS, RUBRUM_OFF, hash(x, y, 5) * 0.7))
      local heat = 1 - math.abs(x - 4.5) / 2.5 * 0.6 - math.abs(y - 4.5) / 2.5 * 0.4
      light(rubrum, cx + x, cy + y, mix(RUBRUM, RUBRUM_HOT, math.max(0, math.min(1, heat + (hash(x, y, 6) - 0.5) * 0.3))))
    end
  end
end
-- The grille on its back, where its heat leaves it
local bx = 0 + 8 + 10 + 8
for y = 3, 10 do
  for x = 2, 7 do put(bx + x, cy + y, (y % 2 == 0) and SOOT or IRON_DARK) end
end

-- Its collar, brass, ringed with rivets.
box(68, 15, 6, 2, 6, BRASS, 10)
rivets(68, 15, 6, 6, 0, 2)

-- The lamp: a dark iron housing with brass corners and vents along its back; its face mostly hidden by the bezel.
local lx, ly = box(80, 0, 7, 6, 7, IRON_DARK, 12)
for _, face in ipairs({ 80, 87, 94, 101 }) do
  for y = 7, 12 do put(face, y, shade(BRASS, -18)) end
end
for y = 8, 11 do
  for x = 102, 106, 2 do put(x, y, SOOT) end
end
for y = 1, 4 do
  for x = 1, 5 do
    put(lx + x, ly + y, LENS_OFF)
    light(eye, lx + x, ly + y, shade(LENS, -40))
  end
end

-- Its hood: brass with a raised rim and a ridge across its crown.
box(36, 15, 8, 1, 8, BRASS, 14, 0.12)
for x = 44, 51 do put(x, 19, shade(BRASS, 26)) end

-- The bezel: a brass rim round its lens, the lens dark amber glass that shines once it moves.
local ex, ey = box(92, 13, 6, 5, 1, BRASS, 16)
for y = 1, 3 do
  for x = 1, 4 do
    put(ex + x, ey + y, mix(LENS_OFF, GLASS, hash(x, y, 17) * 0.4))
    local hot = (x == 2 or x == 3) and y == 2
    light(eye, ex + x, ey + y, hot and LENS_HOT or LENS)
  end
end

-- Its shutters: brass slats, their edges catching the light.
box(92, 19, 7, 2, 1, BRASS_DARK, 18)
for x = 93, 99 do put(x, 20, shade(BRASS, 8)) end

-- Pauldrons of brass, trimmed dark, with a row of rivets; arms of iron with brass at shoulder and elbow and glyphs under it; iron gauntlets.
box(0, 44, 5, 4, 7, BRASS, 20, 0.08)
band(0, 44, 5, 7, 3, 3, BRASS_DARK, 21)
rivets(0, 44, 5, 7, 1, 3)
box(112, 0, 3, 12, 3, IRON, 22)
band(112, 0, 3, 3, 0, 0, BRASS, 23)
band(112, 0, 3, 3, 6, 6, BRASS, 24)
glyphBand(112, 0, 3, 3, 8, 25)
box(66, 44, 4, 4, 4, IRON_DARK, 26)
for _, p in ipairs({ { 0, 0 }, { 3, 0 }, { 0, 3 }, { 3, 3 } }) do rivet(70 + p[1], 48 + p[2]) end

-- The sabre-lance: a blackened steel shaft with brass ferrules, a brass guard and a curved blade, bright along its edge.
box(124, 0, 1, 34, 1, IRON_DARK, 30)
for y = 1, 34, 8 do for x = 124, 127 do put(x, y, BRASS) end end
box(42, 44, 3, 1, 4, BRASS, 32)
box(56, 44, 1, 8, 2, STEEL, 34)
-- Its edge is the face it leads with, couched: the front column of each side, and its whole front
for y = 46, 53 do put(56, y, STEEL_EDGE) put(58, y, STEEL_EDGE) put(59, y, STEEL_EDGE) end
box(62, 44, 1, 3, 1, STEEL_EDGE, 36)

-- Three skirts of banded brass: each a hoop at its hem and rivets under its rim, the middle one ringed with glyphs, the lowest greened by the damp.
box(36, 0, 12, 5, 10, BRASS, 40, 0.04)
band(36, 0, 12, 10, 4, 4, BRASS_DARK, 41)
rivets(36, 0, 12, 10, 1, 3)
box(60, 24, 14, 6, 12, shade(BRASS, -6), 42, 0.08)
band(60, 24, 14, 12, 5, 5, BRASS_DARK, 43)
glyphBand(60, 24, 14, 12, 2, 44)
box(0, 24, 16, 6, 14, shade(BRASS, -14), 46, 0.16)
band(0, 24, 16, 14, 5, 5, BRASS_DARK, 47)
rivets(0, 24, 16, 14, 1, 3)

-- Legs of iron, mostly hidden, on dark iron feet.
box(112, 16, 3, 10, 3, IRON, 50)
band(112, 16, 3, 3, 7, 7, BRASS_DARK, 51)
box(24, 44, 4, 2, 5, IRON_DARK, 52)

img:saveAs(out .. "/entity/marshal.png")
eye:saveAs(out .. "/entity/marshal_eye.png")
glyphs:saveAs(out .. "/entity/marshal_glyphs.png")
rubrum:saveAs(out .. "/entity/marshal_rubrum.png")

-- The trophy: its lamp on a post over a voidstone foot, under a brass hood, its lens behind two shutters.
-- Its models, in UnderwayTrophyModels, take each part's sides and ends from these patches.
local block = Image(16, 16, ColorMode.RGB)
local function bput(x, y, c) block:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
local function bfill(x0, y0, x1, y1, c, seed)
  for y = y0, y1 - 1 do for x = x0, x1 - 1 do bput(x, y, shade(c, (hash(x, y, seed) - 0.5) * 12)) end end
end
-- Everything not named is iron, so the texture stays opaque
bfill(0, 0, 16, 16, IRON, 70)
-- The lamp's sides: dark iron in a brass frame, louvred to let its heat out
bfill(0, 0, 6, 6, IRON_DARK, 71)
for i = 0, 5 do bput(i, 0, shade(BRASS, 10)) bput(i, 5, shade(BRASS, -24)) bput(0, i, shade(BRASS, -10)) bput(5, i, shade(BRASS, -10)) end
for x = 1, 4 do bput(x, 2, SOOT) bput(x, 3, shade(IRON, 8)) end
-- The lamp's ends: iron in a brass ring round a dark vent
bfill(6, 0, 12, 6, IRON_DARK, 72)
for i = 6, 11 do bput(i, 0, BRASS) bput(i, 5, BRASS_DARK) end
for i = 0, 5 do bput(6, i, BRASS) bput(11, i, BRASS_DARK) end
for x = 8, 9 do bput(x, 2, SOOT) bput(x, 3, SOOT) end
-- Its post and the post's ends
bfill(12, 0, 14, 3, IRON_DARK, 73)
bfill(14, 0, 16, 2, IRON, 74)
-- The lens, dark and lit
for y = 6, 9 do
  for x = 0, 3 do
    local rim = x == 0 or x == 3 or y == 6 or y == 9
    bput(x, y, rim and shade(BRASS, -14) or mix(LENS_OFF, GLASS, hash(x, y, 75) * 0.4))
    local hot = (x == 1 or x == 2) and (y == 7 or y == 8)
    bput(x + 4, y, rim and shade(BRASS, 6) or (hot and LENS_HOT or LENS))
  end
end
-- The shutters: brass slats, lit along their top, their edges and ends
bfill(8, 6, 13, 8, BRASS_DARK, 76)
for x = 8, 12 do bput(x, 6, shade(BRASS, 10)) end
bfill(8, 8, 13, 9, BRASS, 77)
bfill(13, 6, 14, 8, BRASS_DARK, 78)
-- The hood: its rim, and its crown with a ridge across it
bfill(0, 10, 7, 11, BRASS, 79)
bfill(8, 9, 15, 16, BRASS, 80)
for x = 8, 14 do bput(x, 12, shade(BRASS, 24)) end
for i = 8, 14 do bput(i, 9, shade(BRASS, -18)) bput(i, 15, shade(BRASS, -18)) end
block:saveAs(out .. "/block/marshal_lamp.png")
