-- Draws the Foreman's texture, its two glow frames, and the Banked Ember it may drop.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes foreman.png, foreman_glow_a.png, foreman_glow_b.png and banked_ember.png.
-- Each box of ForemanModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- The glow frames are white on clear: the renderer colours them by heat and weights one against the other, so a seam lit in one frame and not the
-- other flickers on its own beat. Unlit texels must stay clear, since the eyes pass paints whatever is opaque over the iron.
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
local glowA = Image(W, H, ColorMode.RGB)
local glowB = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do for x = 0, W - 1 do
  img:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
  glowA:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
  glowB:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
end end

local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function lit(layer, x, y, v) local g = clamp(v * 255) layer:drawPixel(x, y, pc.rgba(g, g, g, 255)) end
-- Lit in both frames, each a little apart, so the light wavers without going out
local function glow(x, y, v, seed)
  lit(glowA, x, y, v * (0.75 + 0.25 * hash(x, y, seed)))
  lit(glowB, x, y, v * (0.75 + 0.25 * hash(x, y, seed + 9)))
end
-- Lit in one frame or the other, so it flickers
local function flicker(x, y, v, seed)
  if hash(x, y, seed) < 0.5 then lit(glowA, x, y, v) else lit(glowB, x, y, v) end
end

local IRON = { 64, 61, 64 }
local IRON_DARK = { 42, 40, 44 }
local SOOT = { 30, 28, 30 }
local COPPER = { 150, 98, 68 }
local COPPER_DARK = { 104, 66, 48 }
local RIVET = { 128, 122, 116 }
local TEMPER = { 78, 64, 86 }
local EMBER_DARK = { 96, 34, 18 }
local BAR = { 34, 31, 33 }

-- Iron blackened by the works: grain a shade up or down, soot gathered in patches.
local function metal(x0, y0, w, h, c, seed, soot)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local base = c
      if soot > 0 and hash(x // 2, y // 2, seed + 100) < soot then base = mix(c, SOOT, 0.6) end
      local d = 0
      local r = hash(x, y, seed)
      if r < 0.2 then d = -8 elseif r > 0.8 then d = 7 end
      put(x, y, shade(base, d))
    end
  end
end

-- The six faces of a box, each upright face lit along its top row and darkened along its bottom one. Returns where its front face starts.
local function box(u, v, w, h, d, c, seed, soot)
  soot = soot or 0
  metal(u + d, v, w, d, shade(c, 14), seed, soot)
  metal(u + d + w, v, w, d, shade(c, -24), seed + 1, soot)
  metal(u, v + d, d, h, shade(c, -8), seed + 2, soot)
  metal(u + d, v + d, w, h, c, seed + 3, soot)
  metal(u + d + w, v + d, d, h, shade(c, -8), seed + 4, soot)
  metal(u + d + w + d, v + d, w, h, shade(c, -14), seed + 5, soot)
  for x = u, u + 2 * (w + d) - 1 do
    local top = img:getPixel(x, v + d)
    put(x, v + d, shade({ pc.rgbaR(top), pc.rgbaG(top), pc.rgbaB(top) }, 12))
    local bottom = img:getPixel(x, v + d + h - 1)
    put(x, v + d + h - 1, shade({ pc.rgbaR(bottom), pc.rgbaG(bottom), pc.rgbaB(bottom) }, -12))
  end
  return u + d, v + d
end

-- A band around the four sides of a box, rows counted from the top of its sides.
local function band(u, v, w, d, row0, row1, c, seed)
  metal(u, v + d + row0, 2 * (w + d), row1 - row0 + 1, c, seed, 0)
end

local function rivet(x, y) put(x, y, RIVET) put(x + 1, y + 1, shade(SOOT, -6)) end

-- Trunk: riveted iron plates banded in copper at the shoulders and the waist, the stack's soot drifting down its back.
local fx, fy = box(0, 0, 18, 18, 12, IRON, 1, 0.15)
band(0, 0, 18, 12, 0, 1, COPPER_DARK, 7)
band(0, 0, 18, 12, 15, 16, COPPER, 8)
for _, row in ipairs({ 3, 9 }) do
  for x = 0, 2 * (18 + 12) - 1, 5 do rivet(x + 1, 12 + row) end
end
-- Heat tempering in a ring round where the firebox sits
for y = fy + 1, fy + 14 do for x = fx + 2, fx + 15 do
  if hash(x, y, 30) < 0.3 then put(x, y, mix(IRON, TEMPER, 0.6)) end
end end

-- Grate: dark bars across a bed of coals that show dull red unlit and glow white-hot lit.
fx, fy = box(60, 15, 12, 12, 2, BAR, 40, 0)
for y = 0, 11 do
  for x = 0, 11 do
    local bar = (x % 3 == 0) or y == 0 or y == 11
    if bar then
      put(fx + x, fy + y, shade(BAR, (hash(x, y, 41) - 0.5) * 10))
    else
      local heat = 0.55 + 0.45 * hash(x, y, 42)
      put(fx + x, fy + y, mix(EMBER_DARK, { 150, 60, 24 }, hash(x, y, 43) * 0.5))
      glow(fx + x, fy + y, heat, 44)
    end
  end
end

-- Plates: thick iron, a rivet at each end, tempered blue-violet toward the seams where the heat leaks; their edges glow.
for i = 0, 2 do
  local u, v = 88, 15 + i * 5
  fx, fy = box(u, v, 14, 4, 1, shade(IRON, 4), 50 + i, 0.1)
  rivet(fx + 1, fy + 1) rivet(fx + 11, fy + 1)
  for x = 0, 13 do
    if hash(x, i, 55) < 0.5 then put(fx + x, fy + 3, mix(IRON, TEMPER, 0.7)) end
    if hash(x, i, 56) < 0.35 then put(fx + x, fy, mix(IRON, TEMPER, 0.5)) end
    -- The seams: the plate's bottom edge leaks the fire under it
    flicker(fx + x, fy + 3, 0.55 + 0.45 * hash(x, i, 57), 58 + i)
    if hash(x, i, 59) < 0.4 then flicker(fx + x, fy, 0.35 + 0.3 * hash(x, i, 60), 61 + i) end
  end
  -- Its top and bottom faces, which show across the seam
  for x = u + 1, u + 28 do glow(x, v, 0.8, 62 + i) end
  -- Its ends
  for y = v + 1, v + 4 do glow(u, y, 0.7, 65 + i) glow(u + 15, y, 0.7, 68 + i) end
end

-- Head: a riveted helm, a copper brow, a slit visor with the fire behind it.
fx, fy = box(60, 0, 8, 7, 8, IRON, 70, 0.1)
band(60, 0, 8, 8, 0, 1, COPPER_DARK, 71)
for x = 1, 6 do
  put(fx + x, fy + 3, { 22, 12, 10 })
  flicker(fx + x, fy + 3, 0.75 + 0.25 * hash(x, 3, 72), 73)
end
rivet(fx, fy + 5) rivet(fx + 6, fy + 5)

-- Stack: sooty iron, its mouth dark with a glow deep in it.
box(92, 0, 4, 9, 4, IRON_DARK, 80, 0.5)
for y = 1, 2 do for x = 97, 98 do put(x, y, { 18, 12, 12 }) glow(x, y, 0.5, 81) end end

-- Arms: iron with copper at the elbow and a heavy cuff.
for _, u in ipairs({ 0, 54 }) do
  box(u, 30, 5, 14, 6, IRON, 90 + u, 0.12)
  band(u, 30, 5, 6, 0, 1, COPPER_DARK, 91 + u)
  band(u, 30, 5, 6, 6, 6, COPPER, 92 + u)
  band(u, 30, 5, 6, 12, 13, IRON_DARK, 93 + u)
  for x = u, u + 21, 4 do rivet(x + 1, 38) end
end

-- Hammer: a block of forged iron, tempered toward its striking face, which carries the heat of every blow.
fx, fy = box(22, 30, 8, 7, 8, shade(IRON, -6), 100, 0.05)
for y = 0, 6 do
  local t = y / 6
  for x = 22, 22 + 31 do
    local c = img:getPixel(x, 38 + y)
    put(x, 38 + y, mix({ pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) }, { 110, 52, 34 }, t * 0.6))
    glow(x, 38 + y, 0.15 + 0.85 * t * t, 101)
  end
end
-- Its striking face, underneath, white-hot when the rest is
for y = 30, 37 do for x = 38, 45 do put(x, y, { 120, 58, 36 }) glow(x, y, 0.85 + 0.15 * hash(x, y, 102), 103) end end
-- Its top, dimly
for y = 30, 37 do for x = 30, 37 do glow(x, y, 0.12, 104) end end

-- Wrist and jaws: dark iron, the jaws' tips scorched.
box(22, 45, 4, 3, 4, IRON_DARK, 110, 0)
for _, u in ipairs({ 76, 82 }) do
  box(u, 30, 1, 9, 2, IRON_DARK, 111 + u, 0)
  for x = u, u + 5 do put(x, 40, { 92, 48, 32 }) end
end

-- Legs: thick iron columns, a copper knee band, heavy feet.
box(88, 30, 6, 14, 6, IRON, 120, 0.18)
band(88, 30, 6, 6, 4, 5, COPPER_DARK, 121)
band(88, 30, 6, 6, 11, 13, IRON_DARK, 122)
for x = 88, 88 + 23, 4 do rivet(x + 1, 37) end

img:saveAs(out .. "/foreman.png")
glowA:saveAs(out .. "/foreman_glow_a.png")
glowB:saveAs(out .. "/foreman_glow_b.png")

-- Banked Ember: a lump of clinker with a coal still burning in its cracks.
local ember = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do for x = 0, 15 do ember:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
local cx, cy = 7.5, 8.5
for y = 0, 15 do
  for x = 0, 15 do
    local dx, dy = (x - cx) / 6.2, (y - cy) / 5.4
    local r = dx * dx + dy * dy + (hash(x, y, 200) - 0.5) * 0.25
    if r < 1 then
      local c = mix({ 58, 52, 54 }, { 26, 22, 24 }, math.min(1, (y - 3) / 11))
      if hash(x, y, 201) < 0.25 then c = shade(c, 10) end
      if r > 0.8 then c = shade(c, -10) end
      ember:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
    end
  end
end
-- The cracks, hottest at the heart
local cracks = { { 5, 7 }, { 6, 8 }, { 7, 8 }, { 8, 9 }, { 9, 9 }, { 10, 8 }, { 7, 9 }, { 7, 10 }, { 6, 11 }, { 9, 7 }, { 10, 6 }, { 4, 9 } }
for _, p in ipairs(cracks) do
  local d = math.abs(p[1] - 7.5) + math.abs(p[2] - 8.5)
  local c = d < 2 and { 255, 226, 150 } or (d < 3 and { 248, 150, 60 } or { 190, 70, 30 })
  ember:drawPixel(p[1], p[2], pc.rgba(c[1], c[2], c[3], 255))
end
ember:saveAs(out .. "/banked_ember.png")
