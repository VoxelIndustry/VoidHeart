-- Draws a mooring's great chain: blackened forged iron with a faint grain along the link and hammer pocks, crusted with the sea's salt in patches;
-- the plating over a flat link's eye, darker, where the salt collects thicker; and the iron where two links pass through each other, bloomed with rust.
-- Three looks of each, the first common (ShoresModels gives it 4 against 1 for each other), all with the same tone so they mix without seams.
-- Params: out=<dir> (a textures/block/shores folder), optional sample=<png> for a 10x10 sample of the looks as the game weights them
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

-- Blackened iron, a little blue in it, from the pocks' shadow to a worn highlight
local IRON = { hex("#0F1014"), hex("#16171C"), hex("#1D1E24"), hex("#25262C"), hex("#2E2F35"), hex("#393A40"), hex("#46464B") }
-- The sea's salt, grey where thin to off-white where it has built up
local SALT = { hex("#5E5D59"), hex("#7E7C75"), hex("#A19D93"), hex("#C2BEB2") }
-- Rust, from its dark scale to the fresh bloom
local RUST = { hex("#2A1610"), hex("#3D1F13"), hex("#552A16"), hex("#6E3819"), hex("#87471F"), hex("#9C5826") }

local IRON_BASE  = 3.4
local PLATE_BASE = 2.6
local LOOKS = 3
local WEIGHTS = { 4, 1, 1 }

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(ramp, index) return ramp[clamp(math.floor(index + 0.5), 1, #ramp)] end

local function newImage() return Image(16, 16, ColorMode.RGB) end

local function save(img, name)
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

-- Smooth noise that wraps at 16 both ways, so a block's edges meet its neighbours'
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

-- Forged iron: a faint grain running along the link (down the texture), hammer pocks, and the salt crust where its patches rise past a threshold. The
-- crust is fine-grained, so no patch is as big as the block and none reads as the block's own; only the rarer looks carry a wider one.
local function iron(img, base, saltShare, saltSpecks, wideSalt)
  local fine = periodicNoise(4, 4)
  local grain = periodicNoise(2, 16)
  local crust = periodicNoise(wideSalt and 8 or 4, wideSalt and 8 or 4)
  local crustFine = periodicNoise(2, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local index = base + (fine(x, y) - 0.5) * 0.9 + (grain(x, y) - 0.5) * 0.8 + (rand() - 0.5) * 0.6
      local roll = rand()
      if roll < 0.05 then index = index - 1.4 elseif roll > 0.97 then index = index + 1.2 end
      local salt = crust(x, y) * 0.7 + crustFine(x, y) * 0.3
      if salt > 1 - saltShare then
        local depth = (salt - (1 - saltShare)) / saltShare
        img:drawPixel(x, y, col(SALT, 1 + depth * 3.2 + (rand() - 0.5) * 0.8))
      elseif rand() < saltSpecks then
        img:drawPixel(x, y, col(SALT, 1 + rand() * 1.5))
      else
        img:drawPixel(x, y, col(IRON, index))
      end
    end
  end
end

-- Rust over all the iron where the links grind, scale and bloom in fine flakes, a little of the iron showing through and the salt sparser on it
local function rust(img, wideSalt)
  iron(img, IRON_BASE, 0.06, 0.01, wideSalt)
  local bloom = periodicNoise(4, 4)
  local flake = periodicNoise(2, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local r = bloom(x, y) * 0.5 + flake(x, y) * 0.5
      if r > 0.2 then
        local index = 1.5 + (r - 0.2) / 0.8 * 4.5 + (rand() - 0.5) * 1.6
        if rand() < 0.05 then index = index - 2 end
        img:drawPixel(x, y, col(RUST, index))
      end
    end
  end
end

local images = { iron = {}, plate = {}, rust = {} }
for look = 1, LOOKS do
  local suffix = look == 1 and "" or ("_" .. (look - 1))
  reseed(101 + look * 7)
  local wide = look > 1
  local a = newImage()
  iron(a, IRON_BASE, wide and 0.16 or 0.07, 0.02, wide)
  save(a, "mooring_iron" .. suffix)
  images.iron[look] = a
  reseed(211 + look * 7)
  local b = newImage()
  iron(b, PLATE_BASE, wide and 0.28 or 0.14, 0.05, wide)
  save(b, "mooring_plate" .. suffix)
  images.plate[look] = b
  reseed(307 + look * 7)
  local c = newImage()
  rust(c, wide)
  save(c, "mooring_rust" .. suffix)
  images.rust[look] = c
end

-- A sample of a flat link's top three blocks wide, rims either side of the plated eye, and a joint's rust every sixth row, ten rows long, tiled twice
if samplePath then
  local total = 0
  for _, w in ipairs(WEIGHTS) do total = total + w end
  local function pick()
    local roll = rand() * total
    for look, w in ipairs(WEIGHTS) do
      roll = roll - w
      if roll < 0 then return look end
    end
    return 1
  end
  reseed(9)
  local sprite = Sprite(16 * 10, 16 * 10, ColorMode.RGB)
  local img = sprite.cels[1].image
  for by = 0, 9 do
    for bx = 0, 9 do
      local set = (bx % 3 == 1) and images.plate or images.iron
      if by % 6 == 0 then set = images.rust end
      img:drawImage(set[pick()], Point(bx * 16, by * 16))
    end
  end
  sprite:saveAs(samplePath)
  sprite:close()
end
