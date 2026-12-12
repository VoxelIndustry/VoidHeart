-- Draws the Weeping: its black rain with a red cast, and the pools of black blood it leaves on the strand.
-- A pool is one block's film, cut to a ragged rim on each side with no pool beside it and rounded where two such sides meet, so a blob of them reads as
-- one puddle. Its sixteen joinings (north 1, east 2, south 4, west 8) come in three variants each, two plain with their own faint swirl and a third
-- catching the light in a short smear, kept rare by its weight in ShoresModels. The rain is thin streaks on clear, as vanilla's, tiling down.
-- Params: blocks=<dir> (textures/block/shores), env=<dir> (textures/environment), optional sample=<png> (a puddle field on bone sand, 8x per pixel)
local blocks = app.params["blocks"]
local env = app.params["env"]
local sample = app.params["sample"]
local pc = app.pixelColor

local seed = 11
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function randInt(low, high) return low + math.floor(rand() * (high - low + 1)) end

local function hex(h, alpha)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), alpha or 255)
end

-- Black blood, deepest to its red cast, the meniscus at its rim, and the gloss
local BLOOD = { "#0B0608", "#10070A", "#15090D" }
local MENISCUS = "#2A0E14"
local GLOSS = { "#2C2029", "#3F303B", "#56444F" }
local VARIANTS, GLOSSY = 3, 2

-- A field of soft noise on a lattice of 4, new for each variant, so the faint swirl differs block to block
local lattice
local function reseed()
  lattice = {}
  for i = 0, 24 do lattice[i] = rand() end
end
local function at(gx, gy) return lattice[gx + gy * 5] end
local function smooth(t) return t * t * (3 - 2 * t) end
local function field(x, y)
  local gx, gy = math.floor(x / 4), math.floor(y / 4)
  local fx, fy = smooth((x % 4) / 4), smooth((y % 4) / 4)
  local top = at(gx, gy) * (1 - fx) + at(gx + 1, gy) * fx
  local bottom = at(gx, gy + 1) * (1 - fx) + at(gx + 1, gy + 1) * fx
  return top * (1 - fy) + bottom * fy
end

-- A rim's depth along a side, one to four pixels, wandering at most a step every two pixels
local function rim()
  local depths = {}
  local depth = randInt(1, 3)
  for i = 0, 15 do
    depths[i] = depth
    if i % 2 == 1 then
      local step = rand()
      if step < 0.3 then depth = math.max(1, depth - 1) elseif step > 0.7 then depth = math.min(4, depth + 1) end
    end
  end
  return depths
end

local CORNER = 7

local function pool(mask, variant)
  local north, east, south, west = mask & 1 ~= 0, mask & 2 ~= 0, mask & 4 ~= 0, mask & 8 ~= 0
  local rims = { n = rim(), e = rim(), s = rim(), w = rim() }
  local wet = {}
  for y = 0, 15 do
    wet[y] = {}
    for x = 0, 15 do
      local dry = (not north and y < rims.n[x]) or (not south and 15 - y < rims.s[x])
          or (not west and x < rims.w[y]) or (not east and 15 - x < rims.e[y])
      local function corner(cx, cy)
        local dx, dy = cx - x, cy - y
        return dx * dx + dy * dy > CORNER * CORNER
      end
      if not north and not west and x < CORNER and y < CORNER and corner(CORNER - 0.5, CORNER - 0.5) then dry = true end
      if not north and not east and x > 15 - CORNER and y < CORNER and corner(15.5 - CORNER, CORNER - 0.5) then dry = true end
      if not south and not west and x < CORNER and y > 15 - CORNER and corner(CORNER - 0.5, 15.5 - CORNER) then dry = true end
      if not south and not east and x > 15 - CORNER and y > 15 - CORNER and corner(15.5 - CORNER, 15.5 - CORNER) then dry = true end
      wet[y][x] = not dry
    end
  end

  local img = Image(16, 16, ColorMode.RGB)
  local function isWet(x, y)
    -- Past a joined side the pool runs on into its neighbour
    if x < 0 then return west and wet[y][0] end
    if x > 15 then return east and wet[y][15] end
    if y < 0 then return north and wet[0][x] end
    if y > 15 then return south and wet[15][x] end
    return wet[y][x]
  end
  for y = 0, 15 do
    for x = 0, 15 do
      if wet[y][x] then
        local edge = not isWet(x - 1, y) or not isWet(x + 1, y) or not isWet(x, y - 1) or not isWet(x, y + 1)
        if edge then
          img:drawPixel(x, y, hex(MENISCUS))
        else
          local shade = math.min(3, 1 + math.floor(field(x, y) * 3.2))
          img:drawPixel(x, y, hex(BLOOD[shade]))
        end
      end
    end
  end

  -- The glossy variant catches the dull light in a short level smear, well inside the rim
  if variant == GLOSSY then
    for _ = 1, 30 do
      local x, y = randInt(4, 7), randInt(4, 10)
      if wet[y][x] and wet[y][x + 4] and wet[y + 1][x + 1] and wet[y + 1][x + 3] then
        img:drawPixel(x, y, hex(GLOSS[1]))
        img:drawPixel(x + 1, y, hex(GLOSS[2]))
        img:drawPixel(x + 2, y, hex(GLOSS[3]))
        img:drawPixel(x + 3, y, hex(GLOSS[2]))
        img:drawPixel(x + 4, y, hex(GLOSS[1]))
        img:drawPixel(x + 2, y + 1, hex(GLOSS[1]))
        break
      end
    end
  end
  return img, wet
end

local pools = {}
for mask = 0, 15 do
  pools[mask] = {}
  for variant = 0, VARIANTS - 1 do
    reseed()
    local img = pool(mask, variant)
    pools[mask][variant] = img
    if blocks then img:saveAs(blocks .. "/black_blood_pool_" .. mask .. "_" .. variant .. ".png") end
  end
end

-- The rain: streaks a few pixels long, darkest at their tails, a dull blood red at their cores
if env then
  local rain = Image(64, 256, ColorMode.RGB)
  local STREAKS = 60
  for _ = 1, STREAKS do
    local x = randInt(0, 63)
    local y0 = randInt(0, 255)
    local length = randInt(5, 16)
    local peak = randInt(170, 255)
    for i = 0, length - 1 do
      local t = (i + 0.5) / length
      local alpha = math.floor(peak * math.sin(math.pi * t) ^ 0.6)
      local colour = alpha > 190 and "#34090F" or alpha > 120 and "#1F060A" or "#100305"
      if alpha > 20 then rain:drawPixel(x, (y0 + i) % 256, hex(colour, alpha)) end
    end
  end
  rain:saveAs(env .. "/weeping_rain.png")
end

-- A field of puddles on bone sand, each blob joined as the game joins them, to judge the rims and the gloss
if sample then
  local SIZE, SCALE = 12, 8
  local map = {}
  for z = 0, SIZE - 1 do map[z] = {} end
  for _ = 1, 9 do
    local cx, cz, r = randInt(1, SIZE - 2), randInt(1, SIZE - 2), randInt(0, 2)
    for dz = -r, r do
      for dx = -r, r do
        local reach = r + 0.5 + (rand() * 2 - 1) * 0.9
        local x, z = cx + dx, cz + dz
        if x >= 0 and x < SIZE and z >= 0 and z < SIZE and dx * dx + dz * dz <= reach * reach then map[z][x] = true end
      end
    end
  end
  local out = Image(SIZE * 16 * SCALE, SIZE * 16 * SCALE, ColorMode.RGB)
  local sand = { hex("#CFC6B0"), hex("#D9D1BD"), hex("#C4BAA3") }
  for z = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      local mask = 0
      if map[z][x] then
        if z > 0 and map[z - 1][x] then mask = mask | 1 end
        if x < SIZE - 1 and map[z][x + 1] then mask = mask | 2 end
        if z < SIZE - 1 and map[z + 1][x] then mask = mask | 4 end
        if x > 0 and map[z][x - 1] then mask = mask | 8 end
      end
      local roll = rand()
      local img = map[z][x] and pools[mask][roll < 1 / 9 and GLOSSY or roll < 5 / 9 and 1 or 0]
      for py = 0, 15 do
        for px = 0, 15 do
          local colour = sand[1 + (px * 7 + py * 13 + x * 3 + z * 5) % 3]
          if img then
            local v = img:getPixel(px, py)
            if pc.rgbaA(v) > 0 then colour = v end
          end
          for sy = 0, SCALE - 1 do
            for sx = 0, SCALE - 1 do
              out:drawPixel((x * 16 + px) * SCALE + sx, (z * 16 + py) * SCALE + sy, colour)
            end
          end
        end
      end
    end
  end
  out:saveAs(sample)
end
