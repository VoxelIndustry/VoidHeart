-- Draws the field canvas of the sealed dominion's camp: an undyed plain weave bleached grey-buff and long rained on with ash, in three weighted
-- variants whose weights are the ones ShoresModels gives the blockstate, so the sample shows what the game will.
-- Params: out=<dir> (the textures/block/shores folder), optional sample=<png> for a randomly tiled 10x10 sample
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

local CLOTH = { hex("#4E4A43"), hex("#5D5850"), hex("#6C665C"), hex("#7B7468"), hex("#898274"), hex("#968F80"), hex("#A39C8C"), hex("#B0A998") }
local PATCH = { hex("#5A5446"), hex("#666051"), hex("#736C5C"), hex("#7F7867") }
local STITCH = hex("#514B41")
local WEIGHTS = { 10, 5, 1 }

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(ramp, index) return ramp[clamp(math.floor(index + 0.5), 1, #ramp)] end
local function put(img, x, y, c) img:drawPixel(x % 16, y % 16, c) end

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

-- The weave lifts every other thread a shade, warp and weft crossing, over a soft field of wear
local function weave(base)
  local img = Image(16, 16, ColorMode.RGB)
  local wear = periodicNoise(4, 4)
  local fine = periodicNoise(2, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local thread = ((x + y) % 2 == 0) and 0.45 or -0.45
      local index = base + (wear(x, y) - 0.5) * 0.9 + (fine(x, y) - 0.5) * 0.8 + thread
      if rand() < 0.07 then index = index - 1 end
      put(img, x, y, col(CLOTH, index))
    end
  end
  return img
end

-- Ash the rain carried down the cloth: streaks darkest under a seam of it and thinning as they run
local function streaks(img, count)
  for _ = 1, count do
    local x = math.floor(rand() * 16)
    local from = math.floor(rand() * 16)
    local long = 6 + math.floor(rand() * 8)
    for i = 0, long do
      if rand() < 0.85 - i / (long * 1.6) then
        local c = img:getPixel(x, (from + i) % 16)
        put(img, x, from + i, pc.rgba(pc.rgbaR(c) * 0.8 // 1, pc.rgbaG(c) * 0.8 // 1, pc.rgbaB(c) * 0.82 // 1, 255))
      end
    end
  end
end

-- A patch sewn over a tear, a darker cloth with its stitches round it
local function patch(img)
  local x0, y0, w, h = 4 + math.floor(rand() * 5), 4 + math.floor(rand() * 5), 4, 3
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      put(img, x, y, col(PATCH, 2.5 + (((x + y) % 2 == 0) and 0.5 or -0.5) + (rand() < 0.1 and -1 or 0)))
    end
  end
  for x = x0, x0 + w - 1, 2 do
    put(img, x, y0 - 1, STITCH)
    put(img, x, y0 + h, STITCH)
  end
  for y = y0, y0 + h - 1, 2 do
    put(img, x0 - 1, y, STITCH)
    put(img, x0 + w, y, STITCH)
  end
end

local function canvas(variant)
  reseed(401 + variant * 37)
  local img = weave(5.0)
  if variant == 1 then streaks(img, 4) end
  if variant == 2 then
    streaks(img, 1)
    patch(img)
  end
  return img
end

local images = {}
for variant = 0, #WEIGHTS - 1 do
  local img = canvas(variant)
  images[variant + 1] = img
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/field_canvas_" .. variant .. ".png")
  sprite:close()
end

if samplePath then
  local total = 0
  for _, w in ipairs(WEIGHTS) do total = total + w end
  reseed(9)
  local sheet = Image(160, 160, ColorMode.RGB)
  for ty = 0, 9 do
    for tx = 0, 9 do
      local roll, pick = rand() * total, 1
      for index, w in ipairs(WEIGHTS) do
        if roll < w then pick = index break end
        roll = roll - w
      end
      sheet:drawImage(images[pick], Point(tx * 16, ty * 16))
    end
  end
  local sprite = Sprite(160, 160, ColorMode.RGB)
  sprite.cels[1].image = sheet
  sprite:saveAs(samplePath)
  sprite:close()
end
