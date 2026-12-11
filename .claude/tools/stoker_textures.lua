-- Draws the Stoker's texture and its three lights, and the block texture of its whistle, the trophy it drops.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Each box of StokerModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- The lights: the rubrum behind the glass of its firebox door burns while its section has power; the glyphs round its limbs light as it wakes; its lamp
-- and the embers in its firebox mouth, seen when its door hangs open, burn once it moves.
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

local IRON = { 78, 72, 70 }
local IRON_DARK = { 50, 47, 47 }
local SOOT = { 34, 31, 31 }
local COPPER = { 150, 98, 68 }
local BRASS = { 178, 142, 72 }
local PATINA = { 88, 146, 122 }
local GLASS = { 22, 18, 18 }
local LENS_OFF = { 70, 46, 18 }
local LENS = { 255, 184, 64 }
local GLYPH_OFF = { 54, 62, 58 }
local GLYPH = { 54, 197, 176 }
local FIRE_OFF = { 76, 26, 20 }
local FIRE = { 238, 84, 40 }
local FIRE_HOT = { 255, 196, 92 }
local EMBER_OFF = { 40, 16, 12 }
local EMBER = { 210, 70, 30 }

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

local function rivet(x, y) put(x, y, shade(BRASS, 20)) end

-- Rivets along a row of the four sides of a box, every few pixels.
local function rivets(u, v, w, d, row, every)
  for x = u + 1, u + 2 * (w + d) - 2, every do rivet(x, v + d + row) end
end

-- The drum: riveted iron sooted under its dome, two brass hoops, glyphs above the lower one.
local bx, by = box(0, 0, 16, 20, 14, IRON, 1, 0.04, 0.35)
band(0, 0, 16, 14, 0, 0, BRASS, 7)
band(0, 0, 16, 14, 19, 19, BRASS, 8)
rivets(0, 0, 16, 14, 2, 3)
rivets(0, 0, 16, 14, 17, 3)
glyphBand(0, 0, 16, 14, 15, 9)
-- The firebox mouth behind the door: a black grate over a bed of coals, which glow while it moves
for y = 6, 12 do
  for x = 4, 11 do
    local bar = x % 2 == 0 and y < 10
    put(bx + x, by + y, bar and IRON_DARK or SOOT)
  end
end
for y = 10, 12 do
  for x = 4, 11 do
    local hot = hash(x, y, 11) < 0.7
    put(bx + x, by + y, hot and EMBER_OFF or SOOT)
    if hot then light(eye, bx + x, by + y, mix(EMBER, FIRE_HOT, hash(x, y, 12) * 0.5)) end
  end
end
-- The door's hinge, on its left as the Stoker faces
for _, y in ipairs({ 6, 11 }) do put(bx + 3, by + y, BRASS) end
-- A pressure gauge on its right flank: a pale dial in a brass ring, the needle well up
local gx, gy = 5, 4
for y = 0, 3 do for x = 0, 3 do put(gx + x, by + gy + y, BRASS) end end
put(gx + 1, by + gy + 1, { 214, 204, 176 }) put(gx + 2, by + gy + 1, { 150, 30, 24 })
put(gx + 1, by + gy + 2, { 150, 30, 24 }) put(gx + 2, by + gy + 2, { 214, 204, 176 })

-- The dome: copper gone green in patches, a ring of rivets round its rim.
box(64, 0, 12, 3, 12, COPPER, 20, 0.22)
rivets(64, 0, 12, 12, 1, 3)
-- Its stack, black with soot, under an iron cap.
box(112, 0, 3, 7, 3, IRON_DARK, 24, 0, 0.8)
box(112, 10, 4, 1, 4, IRON, 26)
for y = 10, 13 do for x = 116, 119 do put(x, y, SOOT) end end

-- Its lamp: a brass hood over amber glass, dark until it moves.
local lx, ly = box(64, 16, 4, 2, 1, BRASS, 30)
for x = 0, 3 do
  put(lx + x, ly, LENS_OFF) put(lx + x, ly + 1, LENS_OFF)
  light(eye, lx + x, ly, LENS) light(eye, lx + x, ly + 1, shade(LENS, -30))
end

-- The firebox door: a brass frame round thick glass, the rubrum's fire behind it, a knob on its free edge; inside, sooted iron.
local dx, dy = box(76, 16, 8, 7, 1, BRASS, 34)
for y = 1, 5 do
  for x = 1, 6 do
    put(dx + x, dy + y, mix(GLASS, FIRE_OFF, hash(x, y, 35) * 0.6))
    local heat = (y - 1) / 4 + (hash(x, y, 36) - 0.5) * 0.5
    light(rubrum, dx + x, dy + y, mix(FIRE, FIRE_HOT, math.max(0, math.min(1, heat))))
  end
end
put(dx + 7, dy + 3, shade(BRASS, 30))
metal(86, 17, 8, 7, SOOT, 37, 0, 0)

-- Shoulders of brass, arms of iron banded in brass with glyphs at the elbow, and the rams: blocks of iron battered bright on their striking faces.
box(96, 16, 6, 4, 6, BRASS, 40)
band(96, 16, 6, 6, 3, 3, shade(BRASS, -30), 41)
box(64, 26, 4, 12, 4, IRON, 42, 0, 0.2)
band(64, 26, 4, 4, 3, 3, BRASS, 43)
glyphBand(64, 26, 4, 4, 6, 44)
local fx, fy = box(80, 26, 6, 6, 6, IRON_DARK, 46)
for y = 1, 4 do for x = 1, 4 do put(fx + x, fy + y, shade(IRON, 18 + (hash(x, y, 47) - 0.5) * 20)) end end
for _, p in ipairs({ { 0, 0 }, { 5, 0 }, { 0, 5 }, { 5, 5 } }) do rivet(fx + p[1], fy + p[2]) end
-- The bottom of each ram is the face it lunges with when its arm is driven forward
for y = 27, 31 do for x = 93, 96 do put(x, y, shade(IRON, 22 + (hash(x, y, 48) - 0.5) * 20)) end end

-- Copper pipes down its back.
box(104, 26, 2, 14, 2, COPPER, 50, 0.18)

-- Legs: iron with a brass knee, glyphs under it, and broad iron feet.
box(0, 36, 6, 11, 6, IRON, 60, 0, 0.1)
band(0, 36, 6, 6, 2, 3, BRASS, 61)
glyphBand(0, 36, 6, 6, 5, 62)
rivets(0, 36, 6, 6, 8, 3)
box(24, 36, 7, 2, 8, IRON_DARK, 64)

img:saveAs(out .. "/entity/stoker.png")
eye:saveAs(out .. "/entity/stoker_eye.png")
glyphs:saveAs(out .. "/entity/stoker_glyphs.png")
rubrum:saveAs(out .. "/entity/stoker_rubrum.png")

-- The trophy: its whistle on a voidstone foot, a brass bell with a dark mouth round its foot, over an iron valve and its lever.
-- Its model, in UnderwayTrophyModels, takes each part's sides and ends from these patches.
local block = Image(16, 16, ColorMode.RGB)
local function bput(x, y, c) block:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
local function bfill(x0, y0, x1, y1, c, seed)
  for y = y0, y1 - 1 do for x = x0, x1 - 1 do bput(x, y, shade(c, (hash(x, y, seed) - 0.5) * 12)) end end
end
-- Everything not named is iron, so the texture stays opaque
bfill(0, 0, 16, 16, IRON, 70)
-- The bell's sides, rounded by shading its columns: light down its middle, dark at its edges
for y = 0, 6 do
  for x = 0, 5 do
    local round = ({ -26, -6, 14, 18, 4, -18 })[x + 1]
    local c = shade(BRASS, round + (hash(x, y, 71) - 0.5) * 10)
    if y == 0 then c = shade(c, -20) end
    if y == 4 then c = SOOT end
    if y == 5 then c = shade(c, 10) end
    bput(x, y, c)
  end
end
-- The bell's ends, a ring round a dark middle
bfill(6, 0, 12, 6, BRASS, 72)
for y = 2, 3 do for x = 8, 9 do bput(x, y, shade(BRASS, -40)) end end
-- The valve, iron with a brass ring; its stem; the cap and its finial
bfill(0, 7, 4, 10, IRON_DARK, 73)
for x = 0, 3 do bput(x, 8, shade(BRASS, -10)) end
bfill(4, 7, 6, 10, BRASS, 74)
bfill(6, 6, 10, 7, shade(BRASS, 16), 75)
bfill(0, 10, 4, 14, BRASS, 76)
bput(1, 11, shade(BRASS, 30)) bput(2, 12, shade(BRASS, -30))
bfill(6, 7, 10, 8, IRON_DARK, 77)
bfill(12, 0, 16, 4, IRON_DARK, 78)
bfill(12, 4, 14, 6, BRASS, 79)
block:saveAs(out .. "/block/stoker_whistle.png")
