-- Accretion Ring textures: the loose block and the stone, metal and channel the formed hoop is laid with.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/accretion_ring_textures.lua
-- Everything starts from voidstone_polished. Metal stays a thin muted line, and the only light is the channel's, white so it suits any rite's hue.

local pc = app.pixelColor
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures/block"
local base = out .. "/voidstone_polished.png"

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local GROOVE = hex("#1B1220")
local METAL  = { hex("#4E4A3C"), hex("#655F49"), hex("#7A7254"), hex("#968C66") }
local DARK   = { hex("#0B0F14"), hex("#0F161B"), hex("#152025") }
local DIM    = { hex("#1D3A38"), hex("#2A544D") }
local LIT    = { hex("#8FE9C4"), hex("#B9F5DC"), hex("#E4FFF3") }

local function noise(x, y, seed)
  local n = (x * 374761393 + y * 668265263 + seed * 1442695040) % 4294967296
  n = ((n ~ (n >> 13)) * 1274126177) % 4294967296
  return ((n ~ (n >> 16)) % 1000) / 1000
end

local function voidstone(shade)
  local sprite = app.open(base)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  for px in img:pixels() do
    local v = px()
    px(pc.rgba(math.floor(pc.rgbaR(v) * shade), math.floor(pc.rgbaG(v) * shade), math.floor(pc.rgbaB(v) * shade), 255))
  end
  return img
end

local function metal(x, y, seed)
  local n = noise(x, y, seed)
  return METAL[n < 0.2 and 1 or n < 0.55 and 2 or n < 0.92 and 3 or 4]
end

local function filled(pick)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do img:drawPixel(x, y, pick(x, y)) end
  end
  return img
end

local function save(img, name)
  img:saveAs(out .. "/" .. name .. ".png")
end

-- The loose block's side: the hoop's own courses, two rims, the metal line between them and one glint of the channel behind it
local function side()
  local img = voidstone(0.9)
  for x = 0, 15 do
    img:drawPixel(x, 2, GROOVE)
    img:drawPixel(x, 13, GROOVE)
    img:drawPixel(x, 6, GROOVE)
    img:drawPixel(x, 7, metal(x, 7, 3))
    img:drawPixel(x, 8, metal(x, 8, 4))
    img:drawPixel(x, 9, GROOVE)
  end
  for x = 6, 9 do
    img:drawPixel(x, 7, x == 6 and GROOVE or DIM[1])
    img:drawPixel(x, 8, x == 9 and GROOVE or DIM[2])
  end
  img:drawPixel(8, 7, LIT[1])
  return img
end

-- Its top: a corner of the ring let into the stone, cut in the same steps
local function top()
  local img = voidstone(0.9)
  for y = 0, 15 do
    for x = 0, 15 do
      local wide, narrow = math.max(x, y), math.min(x, y)
      local d = math.min(math.max(wide, narrow + 6), wide + 3)
      if d == 9 or d == 12 then
        img:drawPixel(x, y, GROOVE)
      elseif d >= 10 and d < 12 then
        img:drawPixel(x, y, metal(x, y, 7))
      end
    end
  end
  return img
end

save(side(), "accretion_ring_side")
save(top(), "accretion_ring_top")
save(voidstone(1.0), "accretion_ring_rim")
save(voidstone(0.72), "accretion_ring_body")
save(filled(function(x, y) return metal(x, y, 11) end), "accretion_ring_metal")
save(filled(function(x, y)
  local n = noise(x, y, 17)
  return n > 0.95 and DIM[1] or DARK[n < 0.5 and 1 or n < 0.86 and 2 or 3]
end), "accretion_ring_channel")
save(filled(function(x, y)
  local n = noise(x, y, 19)
  return LIT[n < 0.45 and 1 or n < 0.85 and 2 or 3]
end), "accretion_ring_channel_lit")

-- What its turning arcs' light and its motes are drawn with, tinted by the rite: near white, a little grained
local light = filled(function(x, y)
  local v = noise(x, y, 23) < 0.3 and 226 or 255
  return pc.rgba(v, v, v, 255)
end)
light:saveAs((app.params["entity"] or "src/main/resources/assets/voidheart/textures/entity") .. "/accretion_ring_light.png")
