-- Draws the Distilling Pit's block textures over polished voidstone: the curb's and Head's thin bronze band, the Head's plate and its widened
-- sigil, the Condensing Coil's flush, muted azurium windings and the Pit Tap's bronze-rimmed mouth.
--
-- "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b \
--   --script-param "src=src/main/resources/assets/voidheart/textures/block/voidstone_polished.png" \
--   --script-param "out=src/main/resources/assets/voidheart/textures/block" \
--   --script-param "entity=src/main/resources/assets/voidheart/textures/entity/distil" \
--   --script .claude/tools/distil_textures.lua

local pc = app.pixelColor
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local GROOVE   = hex("#261B29")
local LIP      = hex("#45464B")
local BRONZE_D = hex("#4A3220")
local BRONZE_M = hex("#6A4A2E")
local BRONZE   = hex("#8A6238")
local BRONZE_L = hex("#B48A58")
local HOLE     = hex("#130D0E")
local HOLE_RIM = hex("#1B1017")
-- Muted azurium: the vein colours of azurium_veined_voidstone, pulled toward the stone
local AZ_D     = hex("#1C2456")
local AZ_M     = hex("#26357A")
local AZ       = hex("#2F4C96")
local AZ_GLINT = hex("#5A92D0")

local function base()
  local sprite = app.open(app.params["src"])
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function save(img, name)
  img:saveAs(app.params["out"] .. "/" .. name .. ".png")
  print("wrote " .. name)
end

-- The band round the curb's outer faces: a lit lip, then a bronze inlay between two grooves, continuous from block to block
local function band(img)
  for x = 0, 15 do
    img:drawPixel(x, 0, LIP)
    img:drawPixel(x, 2, GROOVE)
    local c = BRONZE
    if x % 5 == 3 then c = BRONZE_M end
    if x % 8 == 1 then c = BRONZE_L end
    img:drawPixel(x, 3, c)
    img:drawPixel(x, 4, GROOVE)
  end
end

local function frame(img, x0, y0, size)
  for i = 0, size - 1 do
    img:drawPixel(x0 + i, y0, BRONZE)
    img:drawPixel(x0, y0 + i, BRONZE)
    img:drawPixel(x0 + i, y0 + size - 1, BRONZE_D)
    img:drawPixel(x0 + size - 1, y0 + i, BRONZE_M)
  end
  img:drawPixel(x0, y0, BRONZE_L)
  for i = -1, size do
    for _, p in ipairs({ { x0 + i, y0 - 1 }, { x0 + i, y0 + size }, { x0 - 1, y0 + i }, { x0 + size, y0 + i } }) do
      if p[1] >= 0 and p[1] < 16 and p[2] >= 0 and p[2] < 16 then img:drawPixel(p[1], p[2], GROOVE) end
    end
  end
end

-- Curb side
local curb = base()
band(curb)
save(curb, "pit_curb_side")

-- Head side: the band, and a small bronze plate set with a dim azurium eye
local headSide = base()
band(headSide)
frame(headSide, 5, 7, 6)
for y = 8, 11 do for x = 6, 9 do headSide:drawPixel(x, y, HOLE_RIM) end end
headSide:drawPixel(7, 9, AZ_M)
headSide:drawPixel(8, 9, AZ)
headSide:drawPixel(7, 10, AZ_D)
headSide:drawPixel(8, 10, AZ_M)
headSide:drawPixel(8, 9, AZ_GLINT)
save(headSide, "pit_head_side")

-- Head top: a thin bronze ring round a dim azurium eye
local function headTop()
  local img = base()
  frame(img, 3, 3, 10)
  for y = 6, 9 do for x = 6, 9 do img:drawPixel(x, y, HOLE_RIM) end end
  img:drawPixel(7, 7, AZ)
  img:drawPixel(8, 7, AZ_M)
  img:drawPixel(7, 8, AZ_M)
  img:drawPixel(8, 8, AZ_D)
  img:drawPixel(7, 7, AZ_GLINT)
  return img
end
save(headTop(), "pit_head_top")

-- Widened: the covenant's knot in bronze, below the ring, as the hoard blocks carry theirs
local widened = headTop()
local knot = { { 7, 13 }, { 8, 13 }, { 6, 14 }, { 9, 14 }, { 7, 15 }, { 8, 15 }, { 7, 14, BRONZE_D }, { 8, 14, BRONZE_D } }
for _, p in ipairs(knot) do widened:drawPixel(p[1], p[2], p[3] or BRONZE_L) end
widened:drawPixel(6, 13, GROOVE)
widened:drawPixel(9, 13, GROOVE)
widened:drawPixel(6, 15, GROOVE)
widened:drawPixel(9, 15, GROOVE)
save(widened, "pit_head_top_covenant")

-- Coil: two flush windings across the face, each leaning a pixel as a turn does, joining the next coil's
local coil = base()
for _, row in ipairs({ 4, 11 }) do
  for x = 0, 15 do
    local y = row + (x >= 8 and 1 or 0)
    coil:drawPixel(x, y - 1, GROOVE)
    coil:drawPixel(x, y, (x % 4 == 2) and AZ or AZ_M)
    coil:drawPixel(x, y + 1, AZ_D)
  end
end
coil:drawPixel(5, 4, AZ_GLINT)
save(coil, "condensing_coil")

-- Tap front: a round mouth with a bronze rim, lit from the top left
local tap = base()
local cx, cy = 7.5, 7.5
for y = 0, 15 do
  for x = 0, 15 do
    local d = math.sqrt((x - cx) ^ 2 + (y - cy) ^ 2)
    if d < 3.2 then
      tap:drawPixel(x, y, d < 2.2 and HOLE or HOLE_RIM)
    elseif d < 4.4 then
      local lit = (x - cx) + (y - cy) < -1
      local shade = (x - cx) + (y - cy) > 1
      tap:drawPixel(x, y, lit and BRONZE or (shade and BRONZE_D or BRONZE_M))
    elseif d < 5.2 then
      tap:drawPixel(x, y, GROOVE)
    end
  end
end
tap:drawPixel(7, 12, BRONZE_D)
tap:drawPixel(8, 12, BRONZE_D)
save(tap, "pit_tap_front")

-- The haze's catalyst marks, a 16x16 sheet of four 8x8 cells for the pit's renderer, written when "entity" names its folder:
-- a fleck of salt, an ember, and a band of quicksilver sheen, in flat alpha steps
if app.params["entity"] then
  local marks = Image(16, 16, ColorMode.RGB)
  local function put(x, y, h, a)
    local c = hex(h)
    marks:drawPixel(x, y, pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), a))
  end
  -- Salt: a pale grain with a dimmer edge
  put(3, 3, "#F4F1EA", 255) put(4, 3, "#F4F1EA", 255) put(3, 4, "#F4F1EA", 255) put(4, 4, "#D8D4CC", 255)
  put(2, 3, "#D8D4CC", 120) put(5, 4, "#D8D4CC", 120) put(4, 5, "#D8D4CC", 120)
  -- Ember: a hot core, cooler round it
  put(11, 3, "#FFE08A", 255) put(12, 3, "#FFB040", 255) put(11, 4, "#FFB040", 255) put(12, 4, "#FF7A20", 255)
  put(10, 3, "#FF7A20", 150) put(13, 4, "#C24A14", 150) put(11, 2, "#FF7A20", 150) put(12, 5, "#C24A14", 150)
  -- Sheen: a horizontal band, brightest in its middle
  for x = 0, 7 do
    put(x, 10, "#C8CCD6", 90)
    put(x, 11, "#EEF0F6", (x >= 2 and x <= 5) and 200 or 140)
    put(x, 12, "#C8CCD6", 90)
  end
  marks:saveAs(app.params["entity"] .. "/pit_haze_marks.png")
  print("wrote pit_haze_marks")
end
