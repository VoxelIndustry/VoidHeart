-- Star nursery textures: the loose blocks of the ring, the mouth's surface over a seed and over a star, and the seed itself.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures" --script .claude/tools/nursery_textures.lua
-- The formed nursery is laid with the Abyss Well's stone, metal and glint (abyss_well_textures.lua); these start from voidstone_polished as they do.

local pc = app.pixelColor
local dir = app.params["dir"] or "src/main/resources/assets/voidheart/textures"

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local GROOVE = hex("#1B1220")
local DEEP   = { hex("#08070D"), hex("#0B0A12"), hex("#0F0D18") }
local METAL  = { hex("#5E4E35"), hex("#786340"), hex("#8C7448"), hex("#B0955A") }
local EMBER  = { hex("#2A1420"), hex("#5A2430"), hex("#A8502E"), hex("#E89A4A") }
local BRIGHT = { hex("#B8642E"), hex("#E08A3C"), hex("#F6BE66"), hex("#FFE9B4") }

local function noise(x, y, seed)
  local n = (x * 374761393 + y * 668265263 + seed * 1442695040) % 4294967296
  n = ((n ~ (n >> 13)) * 1274126177) % 4294967296
  return ((n ~ (n >> 16)) % 1000) / 1000
end

local function voidstone(shade)
  local sprite = app.open(dir .. "/block/voidstone_polished.png")
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  for px in img:pixels() do
    local v = px()
    px(pc.rgba(math.floor(pc.rgbaR(v) * shade), math.floor(pc.rgbaG(v) * shade), math.floor(pc.rgbaB(v) * (shade + 0.03)), 255))
  end
  return img
end

local function metal(x, y, seed)
  local n = noise(x, y, seed)
  return METAL[n < 0.2 and 1 or n < 0.55 and 2 or n < 0.92 and 3 or 4]
end

local function row(img, y, x0, x1, colour)
  for x = x0, x1 do img:drawPixel(x, y, type(colour) == "function" and colour(x, y) or colour) end
end

-- A kerb: two courses, the upper let in under a thin line of metal
local function kerb()
  local img = voidstone(0.88)
  row(img, 4, 0, 15, function(x, y) return metal(x, y, 5) end)
  row(img, 5, 0, 15, GROOVE)
  row(img, 15, 0, 15, GROOVE)
  return img
end

-- A rib's limb: a groove down either side and a band across it
local function rib()
  local img = voidstone(0.98)
  for y = 0, 15 do
    img:drawPixel(3, y, GROOVE)
    img:drawPixel(12, y, GROOVE)
  end
  for y = 7, 8 do row(img, y, 2, 13, function(x) return metal(x, y, 11) end) end
  row(img, 6, 2, 13, GROOVE)
  row(img, 9, 2, 13, GROOVE)
  return img
end

-- A sluice: a dark opening in a ring of metal
local function sluice()
  local img = voidstone(0.88)
  for y = 3, 12 do
    for x = 3, 12 do
      local edge = math.min(x - 3, 12 - x, y - 3, 12 - y)
      if edge == 0 then img:drawPixel(x, y, GROOVE)
      elseif edge == 1 then img:drawPixel(x, y, metal(x, y, 21))
      else img:drawPixel(x, y, DEEP[1 + math.floor(noise(x, y, 22) * 2.99)]) end
    end
  end
  img:drawPixel(7, 8, EMBER[3])
  img:drawPixel(8, 8, EMBER[2])
  return img
end

-- The mouth's surface, plain until the star's look is made: dark glass with embers deep in it, or a mottled glow
local function seedlit()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local n = noise(x, y, 31)
      img:drawPixel(x, y, n > 0.985 and EMBER[3] or n > 0.95 and EMBER[2] or n > 0.8 and EMBER[1] or DEEP[1 + math.floor(n * 3.7)])
    end
  end
  return img
end

local function starlit()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      -- Two waves that close over the block's edges, so the mouth's blocks run into one another
      local w = math.sin((x + 2 * y) * math.pi / 8) + math.sin((2 * x - y) * math.pi / 8 + 1.3)
      local n = (w + 2) / 4 * 0.75 + noise(x, y, 41) * 0.25
      img:drawPixel(x, y, BRIGHT[n < 0.3 and 1 or n < 0.58 and 2 or n < 0.86 and 3 or 4])
    end
  end
  return img
end

-- The seed: a dark faceted husk, cracked where what is in it shows
local function seed()
  local rows = {
    "................",
    "................",
    ".......oo.......",
    "......oabo......",
    ".....oabbco.....",
    "....oaabxcco....",
    "....oabxbcco....",
    "...oaabyxcddo...",
    "...oabbxybcdo...",
    "...oabbbxcddo...",
    "....obbcxcdo....",
    "....obccycdo....",
    ".....occxdo.....",
    "......oddo......",
    ".......oo.......",
    "................",
  }
  local key = { o = hex("#0A0710"), a = hex("#5B4A6E"), b = hex("#3E3250"), c = hex("#2A2138"), d = hex("#1A1424"), x = EMBER[4], y = BRIGHT[4] }
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y, line in ipairs(rows) do
    for x = 1, 16 do
      local c = key[line:sub(x, x)]
      if c then img:drawPixel(x - 1, y - 1, c) end
    end
  end
  return img
end

local function save(img, name)
  img:saveAs(dir .. "/" .. name .. ".png")
end

save(kerb(), "block/nursery_kerb")
save(rib(), "block/nursery_rib")
save(sluice(), "block/nursery_sluice")
save(seedlit(), "block/nursery_mouth_seed")
save(starlit(), "block/nursery_mouth_star")
save(seed(), "item/star_seed")
