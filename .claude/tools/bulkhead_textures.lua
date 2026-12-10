-- Draws the Daedalus's bulkheads on polished voidstone, in the strongbox's muted oxidized copper:
--   bulkhead_lintel_front_{lit,dim,dark}: the lintel's face to both sides of the doorway, a cog over a ratchet bar that runs on through the
--     lintels beside it, and a lamp lens under the bar that burns teal while the way is open, dims to amber as the gears start, and goes dark;
--   bulkhead_lintel_side, bulkhead_lintel_bottom_{lit,dim,dark}: its hidden sides, and the slot the plate comes out of, lit along its lips;
--   bulkhead_plate, bulkhead_plate_edge: a row of plate, a voidstone slat between copper bands with rivets every eight pixels, so rows and
--     columns read as one plate, and its edge, a strip eight pixels wide in the middle of the texture.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "base=src/main/resources/assets/voidheart/textures/block/voidstone_polished.png"
--     --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/bulkhead_textures.lua
local pc = app.pixelColor
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local RIM = hex("#261B29")
local DEEP = hex("#1B1017")
local VOID = hex("#130D0E")
local LIT = hex("#45464B")
local LIGHT = hex("#3E3C45")
local SHADE = hex("#312C38")
local CU_DARK = hex("#2F4943")
local CU = hex("#3A5850")
local CU_LIGHT = hex("#557A6C")
local CU_GLINT = hex("#8CC7AE")
local LAMPS = {
  lit = { hex("#277D63"), hex("#36C5B0"), hex("#6BDBC0"), hex("#B8F2E2") },
  dim = { hex("#4A2E14"), hex("#7A4E1C"), hex("#A8702A"), hex("#C9934A") },
  dark = { VOID, DEEP, RIM, SHADE },
}

-- The polished block's palette, without its bevelled edge, so lintels and plates side by side read as one surface: a few tones picked by a fixed
-- hash, mostly the middle one
local base = app.open(app.params["base"])
local polished = Image(16, 16, ColorMode.RGB)
polished:drawSprite(base, 1)
base:close()
local TONES = { SHADE, LIGHT, SHADE, hex("#37303A"), SHADE, hex("#2D262F"), hex("#37303A"), SHADE }
local stone = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local h = (x * 73 + y * 151 + x * y * 7) % 97
    stone:drawPixel(x, y, TONES[(h % #TONES) + 1])
  end
end

local function fresh()
  local img = Image(16, 16, ColorMode.RGB)
  img:drawImage(stone, Point(0, 0))
  return img
end

local function row(img, y, from, to, colour)
  for x = from, to do img:drawPixel(x, y, colour) end
end

-- The ratchet bar: lit on top, a pawl tooth under it every four pixels, so it runs on unbroken through the lintels beside it
local function bar(img, y)
  row(img, y, 0, 15, CU_LIGHT)
  row(img, y + 1, 0, 15, CU)
  for x = 0, 15 do
    img:drawPixel(x, y + 2, (x % 4 == 1) and CU_DARK or RIM)
  end
end

-- The ratchet: a rack of sawtooth teeth riding on the bar, running on through the lintels beside it, and a pawl dropped into one tooth
local function ratchet(img, y)
  for x = 0, 15 do
    local t = x % 4
    -- Each tooth climbs from left to right and drops sheer, lit on its slope
    if t >= 1 then img:drawPixel(x, y + 2, (t == 3) and CU_DARK or CU) end
    if t >= 2 then img:drawPixel(x, y + 1, (t == 3) and CU or CU_LIGHT) end
    if t == 3 then img:drawPixel(x, y, CU_LIGHT) end
  end
  -- The pawl: a short arm on a pin, its tip resting against a tooth's sheer face
  img:drawPixel(12, y - 4, RIM); img:drawPixel(13, y - 4, CU_LIGHT); img:drawPixel(14, y - 4, RIM)
  img:drawPixel(13, y - 3, CU); img:drawPixel(12, y - 2, CU); img:drawPixel(11, y - 1, CU_DARK)
  img:drawPixel(14, y - 3, RIM); img:drawPixel(13, y - 2, RIM)
end

local function front(lamp)
  local img = fresh()
  row(img, 0, 0, 15, RIM)
  row(img, 1, 0, 15, LIT)
  -- A rivet at each end of the housing, eight pixels apart across the row of lintels
  img:drawPixel(3, 3, CU_LIGHT); img:drawPixel(3, 4, CU_DARK)
  ratchet(img, 7)
  bar(img, 10)
  -- The lamp: a lens sunk in a dark socket under the bar, brightest at its top left
  local c = LAMPS[lamp]
  for x = 5, 10 do img:drawPixel(x, 13, RIM) end
  img:drawPixel(5, 12, RIM); img:drawPixel(10, 12, RIM)
  img:drawPixel(6, 12, c[3]); img:drawPixel(7, 12, c[4]); img:drawPixel(8, 12, c[3]); img:drawPixel(9, 12, c[2])
  img:drawPixel(6, 13, c[2]); img:drawPixel(7, 13, c[3]); img:drawPixel(8, 13, c[2]); img:drawPixel(9, 13, c[1])
  -- The lip the plate hangs from
  row(img, 14, 0, 15, SHADE)
  row(img, 15, 0, 15, DEEP)
  return img
end

local function side()
  local img = fresh()
  row(img, 0, 0, 15, RIM)
  row(img, 1, 0, 15, LIT)
  bar(img, 10)
  -- The cog's axle comes through the side
  img:drawPixel(7, 6, CU_LIGHT); img:drawPixel(8, 6, CU)
  img:drawPixel(7, 7, CU); img:drawPixel(8, 7, CU_DARK)
  row(img, 15, 0, 15, RIM)
  return img
end

-- Facing north, the bottom's rows run north to south: the slot lies across the middle eight, where the plate's half block passes. The lamp's
-- light runs along its lips, so a doorway whose lintel hides behind the next cell's arch still shows its state from below
local function bottom(lamp)
  local c = LAMPS[lamp]
  local img = fresh()
  row(img, 3, 0, 15, SHADE)
  row(img, 4, 0, 15, CU_DARK)
  for y = 5, 10 do row(img, y, 0, 15, VOID) end
  row(img, 11, 0, 15, CU_DARK)
  row(img, 12, 0, 15, LIT)
  for x = 0, 15 do
    local t = x % 4
    if lamp ~= "dark" and t ~= 0 then
      img:drawPixel(x, 5, (t == 2) and c[3] or c[2])
      img:drawPixel(x, 10, (t == 2) and c[2] or c[1])
    elseif t == 1 then
      img:drawPixel(x, 5, DEEP)
    end
  end
  return img
end

-- A row of plate: a copper band on top, the voidstone slat, its shadow on the band below. Rivets every eight pixels, so they keep their spacing
-- from one block to the next, and a little verdigris where the band meets the slat
local function plate()
  local img = fresh()
  row(img, 0, 0, 15, CU_LIGHT)
  row(img, 1, 0, 15, CU)
  row(img, 2, 0, 15, CU_DARK)
  for y = 3, 13 do
    for x = 0, 15 do
      local v = stone:getPixel(x, y)
      -- Darken the slat a step so the copper reads against it
      local r, g, b = pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)
      img:drawPixel(x, y, pc.rgba(math.floor(r * 0.82), math.floor(g * 0.82), math.floor(b * 0.82), 255))
    end
  end
  row(img, 3, 0, 15, RIM)
  row(img, 14, 0, 15, SHADE)
  row(img, 15, 0, 15, RIM)
  for _, x in ipairs({ 3, 11 }) do
    img:drawPixel(x, 1, CU_GLINT)
    img:drawPixel(x, 8, CU_LIGHT); img:drawPixel(x + 1, 8, CU_DARK)
    img:drawPixel(x, 9, CU_DARK)
  end
  img:drawPixel(6, 3, CU_DARK); img:drawPixel(14, 3, CU_DARK); img:drawPixel(9, 4, SHADE)
  return img
end

-- The plate's edge, drawn in columns 4 to 11: copper faces on either side of a voidstone core, banded every row as the face is
local function edge()
  local img = fresh()
  for y = 0, 15 do
    for x = 4, 11 do
      local colour
      if x == 4 or x == 11 then colour = CU_DARK
      elseif x == 5 or x == 10 then colour = CU
      else colour = SHADE end
      if y == 0 then colour = (x == 4 or x == 11) and CU or CU_LIGHT end
      if y == 15 then colour = RIM end
      img:drawPixel(x, y, colour)
    end
  end
  return img
end

local out = app.params["out"]
for _, lamp in ipairs({ "lit", "dim", "dark" }) do
  front(lamp):saveAs(out .. "/bulkhead_lintel_front_" .. lamp .. ".png")
  bottom(lamp):saveAs(out .. "/bulkhead_lintel_bottom_" .. lamp .. ".png")
end
side():saveAs(out .. "/bulkhead_lintel_side.png")
plate():saveAs(out .. "/bulkhead_plate.png")
edge():saveAs(out .. "/bulkhead_plate_edge.png")
print("drawn")
