-- Abyss Well textures: the loose blocks of the well, its heart's face, and the stone, metal and glint the formed well is laid with.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/abyss_well_textures.lua
-- Everything starts from voidstone_polished, darkened a step, with thin muted Ascended Orichalcum inlays and one small pale glint, the astras' own light.

local pc = app.pixelColor
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures/block"
local base = app.params["base"] or "src/main/resources/assets/voidheart/textures/block/voidstone_polished.png"

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local GROOVE = hex("#1B1220")
local DEEP   = { hex("#08070D"), hex("#0B0A12"), hex("#0F0D18") }
local METAL  = { hex("#5E4E35"), hex("#786340"), hex("#8C7448"), hex("#B0955A") }
local PALE   = { hex("#4A3D66"), hex("#8F78B8"), hex("#BFA9E8"), hex("#F1ECFF") }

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
    px(pc.rgba(math.floor(pc.rgbaR(v) * shade), math.floor(pc.rgbaG(v) * shade), math.floor(pc.rgbaB(v) * (shade + 0.03)), 255))
  end
  return img
end

local function metal(x, y, seed)
  local n = noise(x, y, seed)
  return METAL[n < 0.2 and 1 or n < 0.55 and 2 or n < 0.92 and 3 or 4]
end

local function save(img, name)
  img:saveAs(out .. "/" .. name .. ".png")
end

-- A square line of metal in a groove, this far in from the block's edge, from corner to corner or only at its corners
local function ring(img, inset, corners, seed)
  local far = 15 - inset
  for i = inset, far do
    local near = math.min(i - inset, far - i)
    if not corners or near < corners then
      for _, p in ipairs({ { i, inset }, { i, far }, { inset, i }, { far, i } }) do
        img:drawPixel(p[1], p[2], metal(p[1], p[2], seed))
      end
    end
  end
end

local function groove(img, inset)
  for i = inset, 15 - inset do
    img:drawPixel(i, inset, GROOVE)
    img:drawPixel(i, 15 - inset, GROOVE)
    img:drawPixel(inset, i, GROOVE)
    img:drawPixel(15 - inset, i, GROOVE)
  end
end

local function dark(img, x0, y0, x1, y1, seed)
  for y = y0, y1 do
    for x = x0, x1 do
      local n = noise(x, y, seed)
      img:drawPixel(x, y, DEEP[n < 0.5 and 1 or n < 0.86 and 2 or 3])
    end
  end
end

-- The pane while loose: black glass in a thin stone frame, a few cold pixels deep in it
local function pane()
  local img = voidstone(0.8)
  dark(img, 1, 1, 14, 14, 3)
  img:drawPixel(4, 10, PALE[1])
  img:drawPixel(11, 5, PALE[1])
  img:drawPixel(9, 12, DEEP[3])
  img:drawPixel(5, 4, PALE[2])
  return img
end

-- A casing: dressed stone, a groove round it and metal only at the groove's corners
local function casing()
  local img = voidstone(0.88)
  groove(img, 2)
  ring(img, 2, 3, 5)
  return img
end

-- A stay: a metal band let into it across its middle, between two grooves
local function stay()
  local img = voidstone(0.95)
  for x = 0, 15 do
    img:drawPixel(x, 6, GROOVE)
    img:drawPixel(x, 7, metal(x, 7, 11))
    img:drawPixel(x, 8, metal(x, 8, 12))
    img:drawPixel(x, 9, GROOVE)
  end
  return img
end

-- A dark mouth in a ring of metal, a glint at its bottom
local function mouth(img, inset, seed)
  groove(img, inset - 1)
  ring(img, inset, nil, seed)
  dark(img, inset + 1, inset + 1, 14 - inset, 14 - inset, seed)
end

local function throat()
  local img = voidstone(0.88)
  mouth(img, 4, 21)
  for _, p in ipairs({ { 7, 7, 3 }, { 8, 7, 2 }, { 7, 8, 2 }, { 8, 8, 1 } }) do
    img:drawPixel(p[1], p[2], PALE[p[3]])
  end
  return img
end

-- The heart's face: the shard standing in its dark, lit along one edge
local function heart()
  local img = voidstone(0.88)
  mouth(img, 3, 31)
  local shard = {
    { 8, 5, 3 }, { 7, 6, 2 }, { 8, 6, 4 }, { 7, 7, 1 }, { 8, 7, 3 }, { 7, 8, 1 }, { 8, 8, 2 }, { 6, 9, 1 }, { 7, 9, 1 }, { 8, 9, 2 }, { 7, 10, 1 } }
  for _, p in ipairs(shard) do
    img:drawPixel(p[1], p[2], PALE[p[3]])
  end
  return img
end

local function inlay()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, metal(x, y, 41))
    end
  end
  return img
end

local function glint()
  local img = Image(16, 16, ColorMode.RGB)
  dark(img, 0, 0, 15, 15, 51)
  -- The throat's opening is the middle eight pixels of its block
  for y = 5, 10 do
    for x = 5, 10 do
      local d = math.max(math.abs(x - 7.5), math.abs(y - 7.5))
      local n = noise(x, y, 52) * 0.8
      if d + n < 1.2 then img:drawPixel(x, y, PALE[4])
      elseif d + n < 2 then img:drawPixel(x, y, PALE[3])
      elseif d + n < 2.8 then img:drawPixel(x, y, PALE[1]) end
    end
  end
  return img
end

local function black()
  local img = Image(16, 16, ColorMode.RGB)
  dark(img, 0, 0, 15, 15, 61)
  return img
end

save(pane(), "abyssal_pane")
save(casing(), "well_casing")
save(stay(), "well_stay")
save(throat(), "well_throat")
save(heart(), "well_heart")
save(voidstone(0.8), "well_shell")
save(voidstone(0.98), "well_brace")
save(inlay(), "well_inlay")
save(glint(), "well_glint")
save(black(), "well_dark")
