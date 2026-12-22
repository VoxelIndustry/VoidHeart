-- The automatons felled about the Shores' sealed throne: the Kernacian Mess's own sheet tarnished and burnt (so rerun this after kernacian_mess.lua), the
-- block's dust and icon, and the cracks a hulk broke round itself in the citadel's ashlar, one picture of 11 by 15 blocks cut into tiles.
-- The hollow's ellipse, the picture's size and the hulk's place in it are MessImpact's; keep them the same.
-- Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/shores_felled_mess.lua"
-- Params: optional sample=<png> for the whole picture of cracks

local pc = app.pixelColor
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures"

local function hex(h) return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255) end

local state = 1
local function reseed(s) state = s * 7919 % 2147483648; for _ = 1, 3 do state = (state * 1103515245 + 12345) % 2147483648 end end
local function rand() state = (state * 1103515245 + 12345) % 2147483648; return (state // 256) / 8388608 end

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function noise(cell, size)
  local lattice, n = {}, size // cell
  for i = 0, n * n - 1 do lattice[i] = rand() end
  local function at(i, j) return lattice[(j % n) * n + i % n] end
  return function(x, y)
    local fx, fy = x / cell, y / cell
    local i, j = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i, fy - j
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    local a = at(i, j) + (at(i + 1, j) - at(i, j)) * tx
    local b = at(i, j + 1) + (at(i + 1, j + 1) - at(i, j + 1)) * tx
    return a + (b - a) * ty
  end
end

-- ---- The sheet

-- How dark each swatch has gone, and what grows on it: { shade, stain, how much of it }
local SWATCHES = {
  ["0,0"] = { 0.8, "2A2630", 0.25 }, ["64,0"] = { 0.62, "3F6A5A", 0.5 }, ["128,0"] = { 0.85, "5A3424", 0.4 }, ["192,0"] = { 0.7, "2C2A2C", 0.3 },
  ["0,64"] = { 0.62, "6A4030", 0.38 }, ["64,64"] = { 0.7, "1A1512", 0.4 }, ["128,64"] = { 0.9, "1A1512", 0.3 }, ["192,64"] = { 0.8, "0A0710", 0.2 },
  ["0,128"] = { 0.66, "5E4236", 0.3 }, ["64,128"] = { 0.7, "5A3424", 0.4 }, ["128,128"] = { 0.5, "0A0710", 0.5 },
}
local SOOT = hex("1C191E")

local function mix(a, b, t)
  return pc.rgba(math.floor(pc.rgbaR(a) + (pc.rgbaR(b) - pc.rgbaR(a)) * t + 0.5), math.floor(pc.rgbaG(a) + (pc.rgbaG(b) - pc.rgbaG(a)) * t + 0.5),
    math.floor(pc.rgbaB(a) + (pc.rgbaB(b) - pc.rgbaB(a)) * t + 0.5), 255)
end

local sheet = load(OUT .. "/entity/kernacian_mess.png")
local seeds = 0
for sy = 0, 128, 64 do
  for sx = 0, 192, 64 do
    local swatch = SWATCHES[sx .. "," .. sy]
    seeds = seeds + 1
    if swatch then
      reseed(500 + seeds)
      local stains, burns = noise(4, 64), noise(8, 64)
      local stain = hex(swatch[2])
      for y = 0, 63 do
        for x = 0, 63 do
          local c = sheet:getPixel(sx + x, sy + y)
          c = mix(hex("000000"), c, swatch[1])
          -- Stains in blots with ragged edges, two steps deep, and soot laid over all in larger ones
          local s = stains(x, y) + (rand() - 0.5) * 0.18
          if s > 1 - swatch[3] then c = mix(c, stain, 0.7) elseif s > 0.9 - swatch[3] then c = mix(c, stain, 0.35) end
          local b = burns(x, y) + (rand() - 0.5) * 0.14
          if b > 0.76 then c = mix(c, SOOT, 0.65) elseif b > 0.66 then c = mix(c, SOOT, 0.3) end
          sheet:drawPixel(sx + x, sy + y, c)
        end
      end
    end
  end
end
sheet:saveAs(OUT .. "/entity/shores/felled_mess.png")

-- The dust and icon: a riveted plate off it
do
  local plate = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local c = sheet:getPixel(20 + x, 134 + y)
      if x == 0 or y == 0 then c = mix(c, hex("B2B9C0"), 0.35) elseif x == 15 or y == 15 then c = mix(c, SOOT, 0.6) end
      plate:drawPixel(x, y, c)
    end
  end
  for _, at in ipairs({ { 2, 2 }, { 13, 2 }, { 2, 13 }, { 13, 13 } }) do plate:drawPixel(at[1], at[2], hex("A88038")) end
  plate:saveAs(OUT .. "/block/shores/felled_mess.png")
end

-- ---- The cracks

local COLUMNS, ROWS, MIDDLE, FOOT = 11, 15, 5, 3
local HALF_WIDTH, HALF_HEIGHT, CENTRE = 2.5 * 16, 4.4 * 16, 3.6
local W, H = COLUMNS * 16, ROWS * 16
local CX, CY = MIDDLE * 16 + 8, H - ((FOOT + CENTRE) * 16 + 8)

local PALE = { hex("6C675C"), hex("86806F"), hex("9F998A"), hex("B4AE9E"), hex("C4BEAE"), hex("D1CBBB"), hex("DCD7C8"), hex("E7E3D5"), hex("F1EEE2") }
local DEEP, CRACK, HAIR = hex("1E1A18"), hex("38332D"), hex("6C675C")

local picture = Image(W, H, ColorMode.RGB)
reseed(41)
local stones = {}
for course = 0, 1 do
  stones[course] = {}
  for variant = 0, 3 do stones[course][variant] = load(OUT .. "/block/shores/pale_ashlar_c" .. course .. "_" .. variant .. ".png") end
end
for row = 0, ROWS - 1 do
  for column = 0, COLUMNS - 1 do
    -- The hulk's feet stand at an even height
    local roll = rand() * 24
    local variant = roll < 10 and 0 or roll < 18 and 1 or roll < 22 and 2 or 3
    picture:drawImage(stones[(row + FOOT) % 2][variant], Point(column * 16, (ROWS - 1 - row) * 16))
  end
end

local function reach(x, y) return math.sqrt(((x - CX) / HALF_WIDTH) ^ 2 + ((y - CY) / HALF_HEIGHT) ^ 2) end

local depth = {}
local function cut(x, y, d)
  x, y = math.floor(x + 0.5), math.floor(y + 0.5)
  if x >= 0 and y >= 0 and x < W and y < H then
    local i = y * W + x
    depth[i] = math.max(depth[i] or 0, d)
  end
end

-- One crack out from a point, wandering a pixel at a time about its heading, thinning as it goes and forking
local function crack(x, y, angle, length, width, forks)
  local heading, wander = angle, 0
  for step = 1, length do
    if step % 5 == 0 then wander = (rand() - 0.5) * 1.5 end
    heading = angle + wander
    x, y = x + math.cos(heading), y + math.sin(heading)
    local left = 1 - step / length
    local w = width * left
    cut(x, y, w > 0.9 and 3 or w > 0.35 and 2 or 1)
    if w > 1.3 then cut(x + 1, y, 3) end
    if w > 2.2 then cut(x, y + 1, 3) end
    if forks > 0 and left > 0.25 and rand() < 0.045 then
      crack(x, y, angle + (rand() < 0.5 and -1 or 1) * (0.5 + rand() * 0.5), math.floor(length * left * 0.6), w * 0.7, forks - 1)
    end
  end
end

reseed(97)
local RAYS = 17
for ray = 0, RAYS - 1 do
  local around = (ray + (rand() - 0.5) * 0.7) / RAYS * math.pi * 2
  local x, y = CX + math.cos(around) * HALF_WIDTH * 0.75, CY + math.sin(around) * HALF_HEIGHT * 0.75
  local out = math.atan(math.sin(around) * HALF_HEIGHT, math.cos(around) * HALF_WIDTH)
  crack(x, y, out, 40 + math.floor(rand() * 42), 2 + rand() * 1.4, 2)
end
-- Broken arcs round the hollow, from ray to ray
for _, ring in ipairs({ { 1.12, 0.75 }, { 1.36, 0.5 }, { 1.62, 0.3 } }) do
  local on, r = true, ring[1]
  for step = 0, 899 do
    if step % 45 == 0 then on = rand() < ring[2] end
    if step % 7 == 0 then r = math.max(ring[1] - 0.05, math.min(ring[1] + 0.05, r + (rand() - 0.5) * 0.05)) end
    local around = step / 900 * math.pi * 2
    if on then cut(CX + math.cos(around) * HALF_WIDTH * r, CY + math.sin(around) * HALF_HEIGHT * r, ring[1] < 1.2 and 2 or 1) end
  end
end
-- Behind the hulk the stone is crushed: a close web of cracks
for _ = 1, 70 do
  local around, out = rand() * math.pi * 2, math.sqrt(rand()) * 0.95
  crack(CX + math.cos(around) * HALF_WIDTH * out, CY + math.sin(around) * HALF_HEIGHT * out, rand() * math.pi * 2, 8 + math.floor(rand() * 14), 1.6, 1)
end

-- Stone shaded down a step or two toward and inside the hollow, then the cracks, each catching light along its lower edge
reseed(11)
local bruise = noise(8, 256)
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local r = reach(x, y) + (bruise(x, y) - 0.5) * 0.35
    local c = picture:getPixel(x, y)
    if r < 0.8 then c = mix(c, PALE[1], 0.5) elseif r < 1.05 then c = mix(c, PALE[1], 0.3) elseif r < 1.3 then c = mix(c, PALE[2], 0.18) end
    picture:drawPixel(x, y, c)
  end
end
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local d = depth[y * W + x]
    if d then
      picture:drawPixel(x, y, d == 3 and DEEP or d == 2 and CRACK or HAIR)
    elseif y > 0 and (depth[(y - 1) * W + x] or 0) >= 2 and reach(x, y) > 0.9 then
      picture:drawPixel(x, y, PALE[8])
    end
  end
end

-- Tiles by column and by row from the foot, as ImpactAshlarBlock counts them
app.fs.makeAllDirectories(OUT .. "/block/shores/impact")
for row = 0, ROWS - 1 do
  for column = 0, COLUMNS - 1 do
    local tile = Image(picture, Rectangle(column * 16, (ROWS - 1 - row) * 16, 16, 16))
    tile:saveAs(OUT .. "/block/shores/impact/" .. column .. "_" .. row .. ".png")
  end
end
if app.params["sample"] then picture:saveAs(app.params["sample"]) end
