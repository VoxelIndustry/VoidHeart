-- Draws the Wreck-engine, a siege hulk lashed together from the blocks of taken worlds: every face a patchwork of cobble, planks, steel plate and the
-- pilgrims' pale ashlar, iron bands riveted round it, a green rune set in the open back of its hull and two slits lit in its head; and its spawn egg.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/shores/wreck_engine.png and wreck_engine_glow.png, and item/wreck_engine_spawn_egg.png. Each box of WreckEngineModel is painted where its
-- texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 128, 128

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

local COBBLE = hex("6E6C6A")
local MORTAR = hex("3A3836")
local PLANK = hex("8A6C44")
local PLANK_SEAM = hex("4A3622")
local STEEL = hex("545A62")
local STEEL_LIGHT = hex("7A828C")
local ASHLAR = hex("B4AE9E")
local ASHLAR_JOINT = hex("7E786A")
local IRON = hex("2E2C30")
local RIVET = hex("8C8A86")
local HOLLOW = hex("0E0C10")
local HOLLOW_RIM = hex("221E24")
local RUNE = hex("3E9C7A")
local RUNE_LIGHT = hex("8AF0BC")

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = blank(W, H)
local glow = blank(W, H)
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
local function lit(x, y, a) glow:drawPixel(x, y, pc.rgba(RUNE_LIGHT[1], RUNE_LIGHT[2], RUNE_LIGHT[3], a)) end

local function speckle(c, x, y, seed)
  local r = hash(x, y, seed)
  if r < 0.2 then return shade(c, -9) elseif r > 0.8 then return shade(c, 8) end
  return c
end

-- Each material drawn at a texel, from where it sits in its patch
local materials = {
  -- Cobble: rounded stones three to four across, mortar dark between them
  function(x, y, px, py, seed)
    local cx, cy = math.floor((px + (py // 3 % 2) * 2) / 4), math.floor(py / 3)
    local lx, ly = (px + (py // 3 % 2) * 2) % 4, py % 3
    if lx == 3 or ly == 2 then return speckle(MORTAR, x, y, seed) end
    local tone = math.floor(hash(cx, cy, seed) * 3) * 9 - 9
    local c = shade(COBBLE, tone)
    if lx == 0 and ly == 0 then c = shade(c, 12) end
    return speckle(c, x, y, seed + 1)
  end,
  -- Planks: boards four high, a dark seam under each, grain along them and a nail at each end
  function(x, y, px, py, seed)
    if py % 4 == 3 then return PLANK_SEAM end
    local board = py // 4
    local c = shade(PLANK, math.floor(hash(board, 0, seed) * 3) * 7 - 7)
    if hash(x // 3, y, seed + 2) < 0.18 then c = shade(c, -14) end
    if (px == 1) and py % 4 == 1 then return IRON end
    return speckle(c, x, y, seed + 3)
  end,
  -- Steel plate: a dull sheet, lit along its top and riveted at its corners
  function(x, y, px, py, seed, pw, ph)
    if (px == 1 or px == pw - 2) and (py == 1 or py == ph - 2) then return RIVET end
    if py == 0 then return STEEL_LIGHT end
    if py == ph - 1 or px == pw - 1 then return shade(STEEL, -16) end
    local c = STEEL
    if hash(x, y // 2, seed) < 0.08 then c = hex("6A4A36") end
    return speckle(c, x, y, seed + 4)
  end,
  -- Pale ashlar: running bond, courses four high and blocks eight long, joints a shade down
  function(x, y, px, py, seed)
    local course = py // 4
    local offset = (course % 2) * 4
    if py % 4 == 3 or (px + offset) % 8 == 7 then return speckle(ASHLAR_JOINT, x, y, seed) end
    local c = shade(ASHLAR, math.floor(hash((px + offset) // 8, course, seed) * 3) * 5 - 5)
    return speckle(c, x, y, seed + 5)
  end,
}

-- A face cut into patches of material, each a few texels across, so no two neighbours match
local function patchwork(x0, y0, w, h, seed, weights)
  local cuts = {}
  local x = 0
  while x < w do
    local pw = math.min(w - x, 6 + math.floor(hash(x, 0, seed) * 6))
    if w - (x + pw) < 4 then pw = w - x end
    local y = 0
    while y < h do
      local ph = math.min(h - y, 5 + math.floor(hash(x, y, seed + 1) * 6))
      if h - (y + ph) < 4 then ph = h - y end
      local pick = hash(x, y, seed + 2)
      local m, acc = 1, 0
      for i, wt in ipairs(weights) do
        acc = acc + wt
        if pick <= acc then m = i break end
      end
      for py = 0, ph - 1 do
        for px = 0, pw - 1 do
          put(x0 + x + px, y0 + y + py, materials[m](x0 + x + px, y0 + y + py, px, py, seed + m * 7, pw, ph))
        end
      end
      y = y + ph
    end
    x = x + pw
  end
end

-- A box's six faces of patchwork, each upright face lit along its top row and darkened along its bottom one
local function box(u, v, w, h, d, seed, weights)
  patchwork(u + d, v, w, d, seed, weights)
  patchwork(u + d + w, v, w, d, seed + 10, weights)
  patchwork(u, v + d, d, h, seed + 20, weights)
  patchwork(u + d, v + d, w, h, seed + 30, weights)
  patchwork(u + d + w, v + d, d, h, seed + 40, weights)
  patchwork(u + d + w + d, v + d, w, h, seed + 50, weights)
  -- the bottom darker, as underside
  for y = v, v + d - 1 do for x = u + d + w, u + d + 2 * w - 1 do put(x, y, shade(get(x, y), -24)) end end
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 12))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -14))
  end
end

-- An iron band round a box's upright faces at a row, riveted
local function band(u, v, w, h, d, row, height)
  for y = v + d + row, v + d + row + height - 1 do
    for x = u, u + 2 * (w + d) - 1 do
      local c = IRON
      if y == v + d + row then c = shade(IRON, 14) end
      if (x - u) % 5 == 2 and y == v + d + row + height // 2 then c = RIVET end
      put(x, y, c)
    end
  end
end

-- The hull: a patchwork weighted to stone and plate, two bands round it
box(0, 0, 28, 22, 20, 100, { 0.3, 0.2, 0.25, 0.25 })
band(0, 0, 28, 22, 20, 5, 2)
band(0, 0, 28, 22, 20, 16, 2)
-- The open back: a hollow frame of iron with the rune set in it
local bx, by = 20 + 28 + 20 + 6, 20 + 3
for y = 0, 15 do
  for x = 0, 15 do
    local edge = x == 0 or y == 0 or x == 15 or y == 15
    put(bx + x, by + y, edge and IRON or ((x == 1 or y == 1 or x == 14 or y == 14) and HOLLOW_RIM or HOLLOW))
  end
end
-- The rune: a ring broken top and bottom, a stave through it, a chevron over and a bar across
local glyph = {}
for k = -4, 4 do glyph[#glyph + 1] = { 7, 7 + k } glyph[#glyph + 1] = { 8, 7 + k } end
for _, p in ipairs({ {5, 4}, {4, 5}, {10, 4}, {11, 5}, {6, 3}, {9, 3} }) do glyph[#glyph + 1] = p end
for x = 4, 11 do glyph[#glyph + 1] = { x, 8 } end
for _, p in ipairs({ {3, 6}, {3, 7}, {3, 9}, {3, 10}, {12, 6}, {12, 7}, {12, 9}, {12, 10}, {4, 11}, {11, 11}, {5, 12}, {10, 12} }) do glyph[#glyph + 1] = p end
for _, p in ipairs(glyph) do
  put(bx + p[1], by + p[2], RUNE)
  lit(bx + p[1], by + p[2], 235)
end
-- a dim light about it in the hollow
for y = 2, 13 do
  for x = 2, 13 do
    local c = glow:getPixel(bx + x, by + y)
    if pc.rgbaA(c) == 0 and hash(x, y, 900) < 0.25 then lit(bx + x, by + y, 50) end
  end
end

-- The head: steel plate, a visor band across with two slits lit green
box(0, 44, 12, 10, 12, 200, { 0.1, 0.05, 0.75, 0.1 })
local hx, hy = 12, 56
for x = 0, 11 do put(hx + x, hy + 3, IRON) put(hx + x, hy + 4, IRON) put(hx + x, hy + 5, shade(IRON, 10)) end
for _, x in ipairs({ 2, 3, 4, 7, 8, 9 }) do
  put(hx + x, hy + 4, RUNE)
  lit(hx + x, hy + 4, 240)
end

-- The stumps: ashlar and cobble, banded at the foot
box(48, 44, 8, 18, 8, 300, { 0.4, 0.05, 0.1, 0.45 })
band(48, 44, 8, 18, 8, 14, 2)
band(48, 44, 8, 18, 8, 3, 1)

-- The arms: planks lashed with iron
box(80, 44, 6, 24, 6, 400, { 0.05, 0.75, 0.15, 0.05 })
band(80, 44, 6, 24, 6, 4, 1)
band(80, 44, 6, 24, 6, 12, 1)
band(80, 44, 6, 24, 6, 20, 2)

-- The fists: stone, heavy and dark
box(0, 72, 10, 10, 12, 500, { 0.6, 0, 0.1, 0.3 })
band(0, 72, 10, 10, 12, 1, 1)

-- The load on its back: the most of everything, pieces it tears off to hurl
box(48, 76, 16, 8, 12, 600, { 0.3, 0.3, 0.15, 0.25 })
band(48, 76, 16, 8, 12, 3, 1)

app.fs.makeAllDirectories(out .. "/entity/shores")
img:saveAs(out .. "/entity/shores/wreck_engine.png")
glow:saveAs(out .. "/entity/shores/wreck_engine_glow.png")

-- The egg keeps the Legionary's shape and spots, recoloured: its shades ranked onto a ramp of the hull's stone, spotted with planks and the rune's green
local function lightOf(v) return (pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v)) / 3 end
local function isSpot(v) return math.max(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) - math.min(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) > 50 end
local sprite = app.open(out .. "/item/legionary_spawn_egg.png")
local src = Image(sprite.width, sprite.height, ColorMode.RGB)
src:drawSprite(sprite, 1)
sprite:close()
local shades, seen = {}, {}
for y = 0, src.height - 1 do
  for x = 0, src.width - 1 do
    local v = src:getPixel(x, y)
    if pc.rgbaA(v) > 0 and not isSpot(v) and not seen[v] then
      seen[v] = true
      shades[#shades + 1] = v
    end
  end
end
table.sort(shades, function(a, b) return lightOf(a) < lightOf(b) end)
local ramp = { IRON, shade(COBBLE, -10), COBBLE, shade(ASHLAR, -10) }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[math.min(#ramp, i)] end
local egg = Image(src.width, src.height, ColorMode.RGB)
for y = 0, src.height - 1 do
  for x = 0, src.width - 1 do
    local v = src:getPixel(x, y)
    local a = pc.rgbaA(v)
    if a == 0 then
      egg:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
    else
      local col
      if isSpot(v) then col = (hash(x, y, 7) < 0.5) and RUNE or PLANK else col = rank[v] end
      egg:drawPixel(x, y, pc.rgba(col[1], col[2], col[3], a))
    end
  end
end
egg:saveAs(out .. "/item/wreck_engine_spawn_egg.png")
