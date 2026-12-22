-- Draws the Shores' ground: bone sand on the strand, the black glass the surf leaves where it licks it and the tide glass it soaks into, the
-- ash-grey soil inland and the dark violet rock of the cliffs, laid in level strata that run on from block to block. Each has weighted variants;
-- the weights are the same ones ShoresModels gives the blockstates, so the sample shows what the game will.
-- Params: out=<dir> (a textures/block folder), optional sample=<png> for a randomly tiled 10x10 sample of every surface
local out = app.params["out"]
local samplePath = app.params["sample"]
local pc = app.pixelColor

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- Bone sand, dark to light
local SAND = { hex("#857A68"), hex("#988D78"), hex("#AA9F88"), hex("#BBB097"), hex("#C9BEA4"), hex("#D5CBB1"), hex("#E1D8C0") }
local BONE = { hex("#9C9480"), hex("#D9D1BC"), hex("#EEE8D6") }
-- Black glass, near black with a violet depth, and its sheen
local GLASS = { hex("#0C0A10"), hex("#131017"), hex("#1A1620"), hex("#221D2A"), hex("#2C2535"), hex("#3A3146") }
local SHEEN = { hex("#4E4460"), hex("#6E6386"), hex("#9C93B4") }
-- Tide glass, the black glass the tide of nothing soaked: its starry dark, and the stars caught in it
local TIDE = { hex("#050309"), hex("#090612"), hex("#0E091A"), hex("#140D24"), hex("#1C1330") }
local STARS = { hex("#1F0F38"), hex("#4A3570"), hex("#8061B3"), hex("#C8B6EE") }
-- Ash soil, grey with a cold violet cast
local ASH = { hex("#3F3B43"), hex("#4C4850"), hex("#59555D"), hex("#66626A"), hex("#736F76"), hex("#817D84"), hex("#908C92") }
local CHAR = hex("#2C2830")
local DUST = hex("#ABA393")
-- Shore rock, dark violet, its strata a shade apart
local ROCK = { hex("#18131D"), hex("#1F1925"), hex("#271F2E"), hex("#2F2637"), hex("#382E41"), hex("#41364B"), hex("#4B3F56"), hex("#574A63") }

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(ramp, index) return ramp[clamp(math.floor(index + 0.5), 1, #ramp)] end

local function newImage() return Image(16, 16, ColorMode.RGB) end
local function put(img, x, y, c) img:drawPixel(x % 16, y % 16, c) end

local function save(img, name)
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

-- Smooth value noise on a wrapping lattice, so anything drawn from it tiles
local function periodicNoise(cellW, cellH)
  local nx, ny = 16 // cellW, 16 // cellH
  local lattice = {}
  for j = 0, ny - 1 do
    lattice[j] = {}
    for i = 0, nx - 1 do lattice[j][i] = rand() end
  end
  local function at(i, j) return lattice[j % ny][i % nx] end
  return function(x, y)
    local fx, fy = x / cellW, y / cellH
    local i0, j0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i0, fy - j0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

-- Grains: a soft field of shade with single grains a step or two off it
local function grains(ramp, base, spread, speckle)
  local img = newImage()
  local fine = periodicNoise(4, 4)
  local finer = periodicNoise(2, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local index = base + (fine(x, y) - 0.5) * spread * 0.6 + (finer(x, y) - 0.5) * spread
      local roll = rand()
      if roll < speckle then index = index - 1 - math.floor(rand() * 1.5)
      elseif roll > 1 - speckle then index = index + 1 end
      put(img, x, y, col(ramp, index))
    end
  end
  return img
end

-- Bone sand: pale grains, here and there a sliver of bone lying in it
local function boneSand(variant)
  reseed(101 + variant * 17)
  local img = grains(SAND, 4.4, 1.4, 0.2)
  if variant >= 2 then
    local shards = variant == 3 and 2 or 1
    for _ = 1, shards do
      local x, y = math.floor(rand() * 13), math.floor(rand() * 14) + 1
      local long = 2 + math.floor(rand() * 2)
      local slope = rand() < 0.5 and 0 or 1
      for i = 0, long do
        put(img, x + i, y - (slope == 1 and i // 2 or 0), i == 0 and BONE[2] or BONE[3])
        put(img, x + i, y + 1 - (slope == 1 and i // 2 or 0), BONE[1])
      end
    end
  end
  return img
end

-- Black glass: dark depth, a broken diagonal sheen and the pale arcs of where it fractured
local function blackGlass(variant)
  reseed(211 + variant * 23)
  local img = newImage()
  local depth = periodicNoise(4, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      put(img, x, y, col(GLASS, 2.4 + (depth(x, y) - 0.5) * 1.6 + (rand() < 0.08 and 1 or 0)))
    end
  end
  -- A short run of sheen, only on some
  if variant == 1 or variant == 3 then
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    local long = 3 + math.floor(rand() * 3)
    for i = 0, long do
      put(img, x + i, y - i, i == 1 and SHEEN[2] or SHEEN[1])
    end
  end
  -- Conchoidal arcs
  local arcs = variant == 0 and 0 or (variant == 3 and 2 or 1)
  for _ = 1, arcs do
    local cx, cy = math.floor(rand() * 16), math.floor(rand() * 16)
    local radius = 2 + math.floor(rand() * 3)
    local from = rand() * math.pi * 2
    for step = 0, 6 do
      local angle = from + step * 0.32
      put(img, cx + math.floor(math.cos(angle) * radius + 0.5), cy + math.floor(math.sin(angle) * radius + 0.5), step == 2 and SHEEN[3] or SHEEN[2])
    end
  end
  return img
end

local function tideGlass(variant)
  reseed(307 + variant * 29)
  local img = newImage()
  local depth = periodicNoise(4, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      put(img, x, y, col(TIDE, 2.6 + (depth(x, y) - 0.5) * 2))
    end
  end
  local stars = 3 + variant
  for i = 1, stars do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    local bright = i == 1 and 3 or (rand() < 0.3 and 2 or 1)
    if variant == 3 and i == 2 then bright = 4 end
    put(img, x, y, STARS[bright])
    if bright >= 3 then
      put(img, x + 1, y, STARS[1])
      put(img, x, y + 1, STARS[1])
    end
  end
  if variant >= 2 then
    local cx, cy = math.floor(rand() * 16), math.floor(rand() * 16)
    local radius = 2 + math.floor(rand() * 3)
    local from = rand() * math.pi * 2
    for step = 0, 5 do
      local angle = from + step * 0.32
      put(img, cx + math.floor(math.cos(angle) * radius + 0.5), cy + math.floor(math.sin(angle) * radius + 0.5), step == 2 and SHEEN[2] or SHEEN[1])
    end
  end
  return img
end

-- Ash soil: grey clods, a charred crumb here, bone dust there
local function ashSoil(variant)
  reseed(307 + variant * 29)
  local img = grains(ASH, 3.8, 2.0, 0.14)
  local crumbs = 2 + variant
  for _ = 1, crumbs do
    put(img, math.floor(rand() * 16), math.floor(rand() * 16), CHAR)
  end
  if variant >= 2 then
    for _ = 1, variant - 1 do
      local x, y = math.floor(rand() * 15), math.floor(rand() * 16)
      put(img, x, y, DUST)
      put(img, x + 1, y, col(ASH, 6))
    end
  end
  return img
end

-- Trodden ash: the ash packed darker and smoother by the droves' feet, pressed into shallow smudges, a pale scuff at a rim and a charred crumb
-- ground into it here and there
local function troddenAsh(variant)
  reseed(503 + variant * 37)
  local img = grains(ASH, 2.6, 1.1, 0.08)
  local presses = 2 + (variant >= 2 and 1 or 0)
  for _ = 1, presses do
    local cx, cy = math.floor(rand() * 16), math.floor(rand() * 16)
    local w = 2 + math.floor(rand() * 2)
    for dy = 0, 1 do
      for dx = 0, w - 1 do
        local corner = (dx == 0 or dx == w - 1) and rand() < 0.5
        if not corner then put(img, cx + dx, cy + dy, col(ASH, 1.4 + rand() * 0.7)) end
      end
    end
    if rand() < 0.6 then put(img, cx + w, cy + (rand() < 0.5 and 0 or 1), col(ASH, 4.4)) end
  end
  for _ = 1, 1 + variant do
    put(img, math.floor(rand() * 16), math.floor(rand() * 16), CHAR)
  end
  if variant == 3 then
    local x, y = math.floor(rand() * 15), math.floor(rand() * 16)
    put(img, x, y, DUST)
  end
  return img
end

-- Shore rock: level strata, each band its own shade, grained along its length, parted by dark seams; the bands sit on the same rows in every variant,
-- so a cliff reads as one run of strata
local BANDS = { { 0, 3, 4.3 }, { 4, 8, 3.8 }, { 9, 11, 4.6 }, { 12, 15, 3.7 } }
local function shoreRock(variant)
  reseed(401 + variant * 31)
  local img = newImage()
  local along = periodicNoise(8, 2)
  local patch = periodicNoise(4, 4)
  for _, band in ipairs(BANDS) do
    local shift = (rand() - 0.5) * 1.2
    for y = band[1], band[2] do
      for x = 0, 15 do
        local index = band[3] + shift * 0.6 + (along(x, y) - 0.5) * 1.6 + (patch(x, y) - 0.5) * 1.4
        if y == band[2] and rand() > 0.6 then index = index - 1.2 end
        if rand() < 0.05 then index = index - 1.5 elseif rand() < 0.04 then index = index + 1.2 end
        put(img, x, y, col(ROCK, index))
      end
    end
  end
  -- A pocket weathered into a band, on the rarer ones
  if variant >= 2 then
    local x, y = math.floor(rand() * 14), BANDS[1 + math.floor(rand() * #BANDS)][1] + 1
    for i = 0, variant - 1 do
      put(img, x + i, y, ROCK[1])
      put(img, x + i, y + 1, ROCK[2])
    end
  end
  return img
end

local SURFACES = {
  { name = "bone_sand", draw = boneSand, weights = { 10, 10, 3, 1 } },
  { name = "black_glass", draw = blackGlass, weights = { 6, 6, 4, 2 } },
  { name = "tide_glass", draw = tideGlass, weights = { 6, 6, 4, 2 } },
  { name = "ash_soil", draw = ashSoil, weights = { 10, 8, 4, 2 } },
  { name = "shore_rock", draw = shoreRock, weights = { 8, 8, 5, 3 } },
  { name = "trodden_ash", draw = troddenAsh, weights = { 10, 8, 4, 2 } },
}

local drawn = {}
for _, surface in ipairs(SURFACES) do
  drawn[surface.name] = {}
  for variant = 0, #surface.weights - 1 do
    local img = surface.draw(variant)
    drawn[surface.name][variant] = img
    save(img, "shores/" .. surface.name .. "_" .. variant)
  end
end

-- The citadels' lancet glass: the black glass let through a little, its sheen and arcs less
for variant = 0, 3 do
  local img = newImage()
  for y = 0, 15 do
    for x = 0, 15 do
      local c = drawn["black_glass"][variant]:getPixel(x, y)
      local bright = pc.rgbaB(c) > 0x46
      put(img, x, y, pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), bright and 235 or 205))
    end
  end
  save(img, "shores/citadel_glass_" .. variant)
end

if samplePath then
  local tiles = 10
  local sheet = Image(tiles * 16 * #SURFACES + (#SURFACES - 1) * 8, tiles * 16, ColorMode.RGB)
  sheet:clear(pc.rgba(255, 0, 255, 255))
  reseed(9001)
  for index, surface in ipairs(SURFACES) do
    local total = 0
    for _, weight in ipairs(surface.weights) do total = total + weight end
    for ty = 0, tiles - 1 do
      for tx = 0, tiles - 1 do
        local roll = rand() * total
        local variant = 0
        for i, weight in ipairs(surface.weights) do
          if roll < weight then variant = i - 1; break end
          roll = roll - weight
        end
        sheet:drawImage(drawn[surface.name][variant], Point((index - 1) * (tiles * 16 + 8) + tx * 16, ty * 16))
      end
    end
  end
  local sprite = Sprite(sheet.width, sheet.height, ColorMode.RGB)
  sprite.cels[1].image = sheet
  sprite:saveAs(samplePath)
  sprite:close()
end
