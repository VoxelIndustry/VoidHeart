-- Draws the Undertow's textures: a core of near-black void split by violet seams, and two cuts of voidstone shard, their outer faces chipped and lit along
-- the top, their inner faces darker with a thin seam. undertow_glow.png lights the core's seams and a hairline down each shard's outer face, for an eyes
-- layer whose strength follows the breath.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes undertow.png and undertow_glow.png.
-- Each box of UndertowModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row. A shard's
-- front faces its core, its back faces out.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 64, 64

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end

-- Voidstone, dark to light, as void_pillar_inactive measures
local STONE = { { 38, 27, 41 }, { 45, 38, 47 }, { 49, 44, 56 }, { 55, 48, 58 }, { 59, 53, 62 }, { 62, 60, 69 }, { 69, 70, 75 } }
local VOID = { 16, 10, 18 }
local VOID_DEEP = { 9, 5, 11 }
local SEAM = { 91, 34, 168 }
local SEAM_DARK = { 52, 22, 92 }
-- The glow's violets, as the beholder's eye measures
local GLOW_DIM = { 91, 34, 168 }
local GLOW = { 138, 61, 240 }
local GLOW_LIGHT = { 191, 169, 232 }
local GLOW_WHITE = { 217, 200, 255 }

local function canvas()
  local img = Image(W, H, ColorMode.RGB)
  for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = canvas()
local glow = canvas()
local function put(x, y, c) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
local function lit(x, y, c) glow:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end

-- A face filled from a ramp of stone, speckled a shade up or down, its top row lit and its bottom row darkened
local function face(x0, y0, w, h, base, seed, top, bottom)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local r = hash(x, y, seed)
      local i = base
      if r < 0.22 then i = i - 1 elseif r > 0.8 then i = i + 1 end
      if top and y == y0 then i = i + 1 end
      if bottom and y == y0 + h - 1 then i = i - 1 end
      i = math.max(1, math.min(#STONE, i))
      put(x, y, STONE[i])
    end
  end
end

-- The core: near-black, a seam wandering across every face, joined at the edges so the cracks run round it
local function coreFace(x0, y0, seed, seamAt)
  for y = y0, y0 + 5 do
    for x = x0, x0 + 5 do
      local r = hash(x, y, seed)
      put(x, y, r < 0.3 and VOID_DEEP or (r > 0.85 and shade(VOID, 6) or VOID))
    end
  end
  -- One seam down the face, stepping a pixel at a time, and a branch off it
  local sx = seamAt
  for y = y0, y0 + 5 do
    put(x0 + sx, y, SEAM)
    lit(x0 + sx, y, (y == y0 + 2 or y == y0 + 3) and GLOW_WHITE or GLOW)
    if x0 + sx + 1 <= x0 + 5 then
      put(x0 + sx + 1, y, SEAM_DARK)
      lit(x0 + sx + 1, y, GLOW_DIM)
    end
    local step = hash(x0, y, seed + 7)
    if step < 0.3 then sx = math.max(0, sx - 1) elseif step > 0.7 then sx = math.min(4, sx + 1) end
  end
  local by = y0 + 1 + math.floor(hash(x0, y0, seed + 3) * 4)
  for x = x0, x0 + 5 do
    if hash(x, by, seed + 11) < 0.55 then
      put(x, by, SEAM_DARK)
      lit(x, by, GLOW_DIM)
    end
  end
end

coreFace(6, 0, 1, 2)    -- top
coreFace(12, 0, 2, 3)   -- bottom
coreFace(0, 6, 3, 1)    -- right
coreFace(6, 6, 4, 2)    -- front
coreFace(12, 6, 5, 3)   -- left
coreFace(18, 6, 6, 2)   -- back

-- A shard: a slab three wide, six tall, two deep, with a point above and below
local function shard(v, seed, base)
  -- Top and bottom of the slab
  face(2, v, 3, 2, base + 1, seed)
  face(5, v, 3, 2, base - 1, seed + 1)
  -- Its narrow sides
  face(0, v + 2, 2, 6, base, seed + 2, true, true)
  face(5, v + 2, 2, 6, base, seed + 3, true, true)
  -- Inner face, toward the core: darker, with a thin seam that shows through as it closes
  face(2, v + 2, 3, 6, base - 2, seed + 4, false, true)
  for y = v + 3, v + 6 do
    put(3, y, SEAM_DARK)
    lit(3, y, GLOW_DIM)
  end
  -- Outer face: lit along its top, a chip or two, and a hairline of violet down it
  face(7, v + 2, 3, 6, base + 1, seed + 5, true, true)
  local line = 7 + math.floor(hash(v, 1, seed) * 3)
  for y = v + 3, v + 6 do
    if hash(line, y, seed + 9) < 0.75 then
      put(line, y, SEAM)
      lit(line, y, GLOW)
    end
  end
  put(7 + (line == 7 and 2 or 0), v + 7, STONE[1])
  -- The points: each a pixel column, lit at its tip
  for _, tip in ipairs({ 12, 16 }) do
    put(tip + 1, v, STONE[math.min(#STONE, base + 2)])
    put(tip + 2, v, STONE[base - 1])
    for i = 0, 3 do
      put(tip + i, v + 1, STONE[math.min(#STONE, base + 1)])
      put(tip + i, v + 2, STONE[base])
    end
    lit(tip + 3, v + 1, GLOW_DIM)
  end
end

shard(16, 21, 4)
shard(26, 37, 3)

img:saveAs(out .. "/undertow.png")
glow:saveAs(out .. "/undertow_glow.png")
print("wrote undertow.png and undertow_glow.png")
