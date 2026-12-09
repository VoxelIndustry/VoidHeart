-- Draws the Seneschal's texture and the four frames of the glint that runs up its halberd's blade before a riposte.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes seneschal.png and seneschal_glint_0..3.png.
-- Each box of SeneschalModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- The glint frames are clear but for a few texels of the blade's edge: the eyes pass paints whatever is opaque over the steel.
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
for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end

local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end

local GOLD = { 196, 160, 72 }
local GOLD_LIGHT = { 232, 204, 120 }
local GOLD_DARK = { 128, 96, 40 }
local LAPIS = { 40, 70, 128 }
local LAPIS_DARK = { 26, 42, 84 }
local LINEN = { 214, 202, 160 }
local LEATHER = { 66, 44, 30 }
local WOOD = { 72, 48, 30 }
local STEEL = { 150, 156, 166 }
local STEEL_DARK = { 96, 100, 112 }
local SHADOW = { 18, 16, 22 }

-- A surface speckled a shade up or down
local function fill(x0, y0, w, h, c, seed, spread)
  spread = spread or 8
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local d = 0
      local r = hash(x, y, seed)
      if r < 0.2 then d = -spread elseif r > 0.8 then d = spread - 1 end
      put(x, y, shade(c, d))
    end
  end
end

-- The six faces of a box, each upright face lit along its top row and darkened along its bottom one. Returns where its front face starts.
local function box(u, v, w, h, d, c, seed)
  fill(u + d, v, w, d, shade(c, 14), seed)
  fill(u + d + w, v, w, d, shade(c, -24), seed + 1)
  fill(u, v + d, d, h, shade(c, -8), seed + 2)
  fill(u + d, v + d, w, h, c, seed + 3)
  fill(u + d + w, v + d, d, h, shade(c, -8), seed + 4)
  fill(u + d + w + d, v + d, w, h, shade(c, -14), seed + 5)
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 12))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -12))
  end
  return u + d, v + d
end

-- Rows of a box's four sides, counted from the top of its sides
local function band(u, v, w, d, row0, row1, c, seed)
  fill(u, v + d + row0, 2 * (w + d), row1 - row0 + 1, c, seed, 6)
end

-- Gilded scale: rows of small scales, each lit along its rounded top and shadowed under its lip, the rows offset by half a scale
local function scales(x0, y0, w, h, seed)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local row = y // 2
      local sx = (x + (row % 2) * 1) % 2
      local c = GOLD
      if y % 2 == 0 then c = sx == 0 and GOLD_LIGHT or GOLD else c = sx == 1 and GOLD_DARK or shade(GOLD, -14) end
      if hash(x0 + x, y0 + y, seed) < 0.12 then c = shade(c, -18) end
      put(x0 + x, y0 + y, c)
    end
  end
end

-- Trunk: a coat of gilded scale over the chest and back, a lapis panel down the front with a line of gold studs.
local fx, fy = box(0, 0, 10, 18, 6, GOLD, 1)
scales(0, 6, 32, 18, 2)
for y = fy, fy + 17 do
  for x = fx + 4, fx + 5 do put(x, y, shade(LAPIS, (hash(x, y, 3) - 0.5) * 12)) end
end
for y = fy + 2, fy + 15, 3 do put(fx + 4, y, GOLD_LIGHT) put(fx + 5, y + 1, GOLD_DARK) end
-- Its shoulders' tops, gold
fill(6, 0, 10, 6, shade(GOLD, 10), 4, 8)

-- Skirt: a long lapis robe in heavy folds, a gold hem, and the linen of its lining showing where it parts at the front.
fx, fy = box(32, 0, 12, 11, 8, LAPIS, 10)
for y = 8, 18 do
  for x = 32, 71 do
    local fold = (x % 3 == 0) and -10 or ((x % 3 == 1) and 4 or 0)
    put(x, y, shade(get(x, y), fold))
  end
end
band(32, 0, 12, 8, 9, 10, GOLD, 11)
for x = 32, 71, 2 do put(x, 17, GOLD_LIGHT) end
for y = fy, fy + 8 do put(fx + 5, y, mix(LINEN, LAPIS_DARK, y / 30)) put(fx + 6, y, shade(LINEN, -20)) end

-- Belt: dark leather, a gold buckle at the front.
fx, fy = box(72, 0, 13, 2, 9, LEATHER, 20)
for y = fy, fy + 1 do for x = fx + 5, fx + 7 do put(x, y, (x == fx + 6 and y == fy) and LEATHER or GOLD_LIGHT) end end

-- Head: a deep lapis hood, darkest in the face's hollow round the mask.
fx, fy = box(0, 24, 7, 8, 7, LAPIS_DARK, 30)
for y = fy, fy + 7 do for x = fx, fx + 6 do put(x, y, mix(SHADOW, LAPIS_DARK, (x == fx or x == fx + 6 or y == fy) and 0.7 or 0.15)) end end

-- Mask: a gilt face, smooth and still, dark slits for eyes, a ridge for a nose and a thin closed mouth.
fx, fy = box(28, 24, 5, 5, 1, GOLD, 40)
for y = 0, 4 do for x = 0, 4 do put(fx + x, fy + y, shade(GOLD_LIGHT, -y * 8 + (hash(x, y, 41) - 0.5) * 8)) end end
put(fx + 1, fy + 1, SHADOW) put(fx + 3, fy + 1, SHADOW)
put(fx + 2, fy + 2, shade(GOLD_LIGHT, 16)) put(fx + 2, fy + 1, GOLD)
put(fx + 1, fy + 3, GOLD_DARK) put(fx + 2, fy + 3, GOLD_DARK) put(fx + 3, fy + 3, GOLD_DARK)

-- Collar: a high stiff collar of gold with a lapis band.
box(40, 24, 9, 3, 8, GOLD, 50)
band(40, 24, 9, 8, 1, 1, LAPIS, 51)

-- Arms: scale over the upper arm, a linen sleeve, a dark gauntlet for a hand.
box(0, 40, 3, 16, 4, GOLD, 60)
scales(0, 44, 14, 7, 61)
band(0, 40, 3, 4, 7, 11, LINEN, 62)
band(0, 40, 3, 4, 10, 10, shade(LINEN, -24), 63)
band(0, 40, 3, 4, 12, 15, shade(LEATHER, -10), 64)
for x = 0, 13 do put(x, 52, GOLD_DARK) end

-- Pauldrons: overlapping gold lames edged in lapis.
fx, fy = box(14, 40, 5, 4, 7, GOLD, 70)
band(14, 40, 5, 7, 1, 1, GOLD_DARK, 71)
band(14, 40, 5, 7, 3, 3, LAPIS, 72)

-- Legs: dark lapis hose into dark boots, which is all that shows under the hem.
box(38, 40, 4, 13, 4, LAPIS_DARK, 80)
band(38, 40, 4, 4, 9, 12, shade(LEATHER, -16), 81)
band(38, 40, 4, 4, 9, 9, GOLD_DARK, 82)

-- Keys: a ring of brass keys.
box(54, 40, 1, 4, 3, GOLD_DARK, 90)
for y = 43, 46 do if y % 2 == 0 then for x = 54, 61 do put(x, y, shade(GOLD, 6)) end end end

-- Haft: dark wood, banded in gold every so often, a gold ferrule at its butt.
box(124, 0, 1, 41, 1, WOOD, 100)
for _, row in ipairs({ 3, 4, 14, 26, 31, 32 }) do for x = 124, 127 do put(x, 1 + row, GOLD) end end
for y = 39, 41 do for x = 124, 127 do put(x, y, GOLD_DARK) end end

-- Blade: steel, gilded where it meets the haft, an etched line along it, its edge bright.
fx, fy = box(62, 40, 1, 6, 5, STEEL, 110)
for y = 45, 50 do
  put(62, y, GOLD) put(72, y, GOLD)
  put(64, y, STEEL_DARK) put(70, y, STEEL_DARK)
  put(66, y, shade(STEEL, 30)) put(67, y, shade(STEEL, 40)) put(68, y, shade(STEEL, 30))
end
-- Spike and hook: steel.
box(74, 40, 1, 5, 2, STEEL, 111)
box(80, 40, 1, 2, 3, STEEL_DARK, 112)

img:saveAs(out .. "/seneschal.png")

-- The glint: a bright point running from the blade's root to its top along the edge and the edge's two corners
local GLINT = { { 49, 50 }, { 47, 49 }, { 46, 47 }, { 45, 45 } }
for frame = 0, 3 do
  local glint = Image(W, H, ColorMode.RGB)
  for y = 0, H - 1 do for x = 0, W - 1 do glint:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  local rows = GLINT[frame + 1]
  for y = rows[1], rows[2] do
    glint:drawPixel(67, y, pc.rgba(255, 248, 220, 255))
    glint:drawPixel(66, y, pc.rgba(255, 236, 180, 220))
    glint:drawPixel(68, y, pc.rgba(255, 236, 180, 220))
  end
  -- At the top of its run it catches the spike's tip too
  if frame == 3 then
    for y = 40, 42 do glint:drawPixel(76, y, pc.rgba(255, 248, 220, 255)) end
  end
  glint:saveAs(out .. "/seneschal_glint_" .. frame .. ".png")
end
