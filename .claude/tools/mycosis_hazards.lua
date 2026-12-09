-- The Mycosis Hell's hazards, in the theme's own colours (the netherrack and nylium it is built of, the magma of its gills): ember mycelium in each of
-- its phases, dormant, smouldering, burning and burnt to ash, and the spore puffball, ripe and burst.
--
-- "C:/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/mycosis_hazards.lua

local out = app.params["out"] or "."
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- A fixed scatter, so a texture comes out the same every run
local seed = 9137
local function rand(n)
  seed = (seed * 1103515245 + 12345) % 2147483648
  -- The low bits of this generator repeat quickly, so draw from the high ones
  return math.floor(seed / 65536) % n
end

local function blank()
  return Image(16, 16, ColorMode.RGB)
end

local function wrap(v)
  return v % 16
end

-- Mycelium gone dark over netherrack, the ground the fungus took
local MAT = { hex("#3A2E31"), hex("#43353A"), hex("#4C3D40"), hex("#55474A"), hex("#5E4E4E") }
-- The netherrack under it
local RACK = { hex("#411616"), hex("#501B1B"), hex("#572121"), hex("#652828"), hex("#723232") }
-- Embers from the magma of the gills, dim to hot
local EMBER_DIM = hex("#6E2412")
local EMBER = hex("#A33A0E")
local EMBER_LIT = hex("#CA4E06")
local EMBER_HOT = hex("#E66410")
local FLAME = hex("#F48522")
local FLAME_HOT = hex("#F89E44")
local FLAME_WHITE = hex("#FFD685")
local CHAR = hex("#241A1A")
local SMOKE = hex("#7A7070")
-- Burnt mat: dull grey ash, the veins left as faint scorch lines rather than black
local ASH = { hex("#4F4A47"), hex("#5A5551"), hex("#66605B"), hex("#716B65"), hex("#7D7770") }
local ASH_VEIN = hex("#413B39")

-- One network of veins, drawn once and shared by every phase so a cell keeps its veins as it burns. Each vein is a wandering line that wraps round the
-- tile's edges, so neighbouring blocks' veins run on into each other
local veins = {}
local function vein(x, y, steps)
  local dx, dy = 1, 0
  if rand(2) == 0 then dx, dy = 0, 1 end
  for _ = 1, steps do
    veins[#veins + 1] = { wrap(x), wrap(y) }
    if rand(3) == 0 then
      if dx ~= 0 then dx, dy = 0, (rand(2) == 0 and 1 or -1) else dx, dy = (rand(2) == 0 and 1 or -1), 0 end
    end
    x, y = x + dx, y + dy
  end
end
vein(1, 3, 34)
vein(9, 11, 28)
vein(13, 6, 14)
local veinAt = {}
for _, v in ipairs(veins) do
  veinAt[v[2] * 16 + v[1]] = true
end
local function nearVein(x, y)
  for oy = -1, 1 do
    for ox = -1, 1 do
      if veinAt[wrap(y + oy) * 16 + wrap(x + ox)] then return true end
    end
  end
  return false
end

-- The mat's ground: speckled shades, the same every phase
local ground = {}
for i = 0, 255 do ground[i] = rand(5) + 1 end

local function emberTop(name, phase)
  local img = blank()
  for y = 0, 15 do
    for x = 0, 15 do
      local shade = ground[y * 16 + x]
      local c = MAT[shade]
      if phase == "ash" then
        c = ASH[shade]
      elseif phase == "burning" then
        c = shade <= 2 and CHAR or MAT[shade - 2]
      end
      if veinAt[y * 16 + x] then
        if phase == "dormant" then
          c = (x + y) % 3 == 0 and EMBER or EMBER_DIM
        elseif phase == "smouldering" then
          c = (x + y) % 3 == 0 and EMBER_HOT or EMBER_LIT
        elseif phase == "burning" then
          c = (x + y) % 3 == 0 and FLAME_WHITE or FLAME_HOT
        else
          c = (x * 7 + y * 3) % 5 == 0 and CHAR or ASH_VEIN
        end
      elseif nearVein(x, y) then
        if phase == "smouldering" and shade >= 4 then
          c = SMOKE
        elseif phase == "burning" then
          c = shade >= 4 and FLAME or (shade >= 2 and EMBER_LIT or c)
        elseif phase == "ash" and shade <= 2 then
          c = ASH[1]
        end
      end
      img:drawPixel(x, y, c)
    end
  end
  -- A few hot specks away from the veins: rare when dormant, many as it burns
  local specks = ({ dormant = 3, smouldering = 7, burning = 14, ash = 0 })[phase]
  for _ = 1, specks do
    local x, y = rand(16), rand(16)
    img:drawPixel(x, y, phase == "dormant" and EMBER_LIT or (phase == "smouldering" and EMBER_HOT or FLAME))
  end
  img:saveAs(out .. "/" .. name .. ".png")
end

-- The side: a ragged band of the mat over netherrack, a vein dipping into the rack here and there
local function emberSide(name, ash)
  local img = blank()
  local depth = {}
  for x = 0, 15 do depth[x] = 3 + rand(3) end
  for y = 0, 15 do
    for x = 0, 15 do
      local shade = ground[y * 16 + x]
      local c = RACK[shade]
      if y < depth[x] then
        c = ash and ASH[shade] or MAT[shade]
      elseif y == depth[x] then
        c = ash and CHAR or MAT[1]
      end
      img:drawPixel(x, y, c)
    end
  end
  if not ash then
    for _, x in ipairs({ 2, 7, 12 }) do
      for y = depth[x], depth[x] + 2 + rand(3) do
        img:drawPixel(x, y, y % 2 == 0 and EMBER or EMBER_DIM)
      end
    end
  end
  img:saveAs(out .. "/" .. name .. ".png")
end

emberTop("ember_mycelium_top", "dormant")
emberTop("ember_mycelium_top_smouldering", "smouldering")
emberTop("ember_mycelium_top_burning", "burning")
emberTop("ember_mycelium_top_ash", "ash")
emberSide("ember_mycelium_side", false)
emberSide("ember_mycelium_side_ash", true)

-- The puffball: pale skin like a mushroom's stem, warts scattered over it, lit from above and browning toward the ground it stands on. The models map
-- each box onto the part of the texture it stands in, so the whole sheet carries the shading
local SKIN = { hex("#B8A585"), hex("#C7B697"), hex("#D3C4A6"), hex("#DDD0B5"), hex("#E8DDC6") }
local WART = hex("#F4EEDF")
local WART_SHADOW = hex("#A8946F")
local BASE = hex("#8E6C55")
local BASE_DARK = hex("#6E4E3E")
local PORE = hex("#7E6A50")
local PORE_DARK = hex("#5A4836")
local HUSK = { hex("#4E3E2E"), hex("#5A4836"), hex("#6E5A44"), hex("#85705A") }
local HOLE = hex("#2A1E16")
local SPORE = hex("#C8B489")

local function puffballSide()
  local img = blank()
  for y = 0, 15 do
    for x = 0, 15 do
      -- Lighter at the top, darker low down, a ring of brown at the very foot
      local light = 5 - math.floor(y / 4) + (rand(3) == 0 and -1 or 0)
      light = math.max(1, math.min(5, light))
      local c = SKIN[light]
      if y >= 14 then c = (x + y) % 3 == 0 and BASE_DARK or BASE end
      img:drawPixel(x, y, c)
    end
  end
  for _ = 1, 14 do
    local x, y = rand(16), rand(12)
    img:drawPixel(x, y, WART)
    if y + 1 < 14 then img:drawPixel(x, y + 1, WART_SHADOW) end
  end
  img:saveAs(out .. "/spore_puffball.png")
end

local function puffballTop()
  local img = blank()
  for y = 0, 15 do
    for x = 0, 15 do
      local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
      local light = 5 - math.floor(d / 3)
      if rand(4) == 0 then light = light - 1 end
      img:drawPixel(x, y, SKIN[math.max(1, math.min(5, light))])
      if d < 1.2 then
        img:drawPixel(x, y, PORE_DARK)
      elseif d < 2.1 then
        img:drawPixel(x, y, PORE)
      end
    end
  end
  for _ = 1, 10 do
    local x, y = rand(16), rand(16)
    local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
    if d > 2.5 then
      img:drawPixel(x, y, WART)
    end
  end
  img:saveAs(out .. "/spore_puffball_top.png")
end

-- Burst: a torn brown husk dusted with the spores it let go
local function puffballSpent(name, top)
  local img = blank()
  for y = 0, 15 do
    for x = 0, 15 do
      local c = HUSK[rand(4) + 1]
      if top then
        local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
        if d < 2.2 + rand(2) * 0.6 then c = HOLE end
      end
      img:drawPixel(x, y, c)
    end
  end
  for _ = 1, top and 8 or 12 do
    img:drawPixel(rand(16), rand(16), SPORE)
  end
  img:saveAs(out .. "/" .. name .. ".png")
end

puffballSide()
puffballTop()
puffballSpent("spore_puffball_spent", false)
puffballSpent("spore_puffball_spent_top", true)
