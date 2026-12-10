-- Draws a stairwell's flight turntable, the four blocks a swinging flight turns on atop its column.
-- Its top is a bronze ring with a geared rim round a dark disc, four spokes running out to it along the diagonals and a hub in the middle, drawn once on
-- a 32 square sheet over polished voidstone and cut to its north-west quarter: the ring's middle lies at that quarter's south-east corner, so the four
-- blocks are the same quarter turned round. Its sides are the polished stone with the rim's geared band round them.
-- Usage: Aseprite -b --script-param "polished=<voidstone_polished.png>" --script-param "out=<folder>" [--script-param "sheet=<whole ring.png>"] --script flight_textures.lua
local pc = app.pixelColor

local function hex(value)
  return pc.rgba((value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF, 255)
end

local GROOVE = hex(0x1B1017)
local SHADOW = hex(0x261B29)
local DISC = hex(0x2D262F)
local DISC_LIGHT = hex(0x312C38)
local LIGHT = hex(0x45464B)
local BRONZE_HIGH = hex(0x8A6238)
local BRONZE = hex(0x6A4A2E)
local BRONZE_DARK = hex(0x4A3220)
local GLINT = hex(0xB48A58)

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local out = app.params["out"]
local polished = load(app.params["polished"])

local HUB = 2.5
local DISC_EDGE = 11
local RIM_INNER = 12
local RIM_OUTER = 14.5
local TEETH = 16
-- One tooth every this many degrees, a divisor of 90 so every quarter is the same
local TOOTH_EVERY = 15

local function ring()
  local sheet = Image(32, 32, ColorMode.RGB)
  for oy = 0, 1 do
    for ox = 0, 1 do
      sheet:drawImage(polished, Point(ox * 16, oy * 16))
    end
  end
  for y = 0, 31 do
    for x = 0, 31 do
      local dx = x + 0.5 - 16
      local dy = y + 0.5 - 16
      local r = math.sqrt(dx * dx + dy * dy)
      local angle = math.deg(math.atan(dy, dx)) % 360
      local colour = nil
      if r <= HUB then
        colour = (x == 15 and y == 15 or x == 16 and y == 16) and GLINT or BRONZE_HIGH
      elseif r <= DISC_EDGE then
        if x == y or x + y == 31 then
          colour = BRONZE
        elseif math.abs(x - y) == 1 or math.abs(x + y - 31) == 1 then
          colour = BRONZE_DARK
        else
          colour = ((x + y) % 5 == 0) and DISC_LIGHT or DISC
        end
      elseif r <= RIM_INNER then
        colour = GROOVE
      elseif r <= RIM_OUTER then
        if r > RIM_OUTER - 1 then
          colour = BRONZE_HIGH
        elseif r <= RIM_INNER + 1 then
          colour = BRONZE_DARK
        else
          colour = BRONZE
        end
      elseif r <= TEETH then
        if angle % TOOTH_EVERY < TOOTH_EVERY / 2 then
          colour = BRONZE_DARK
        else
          colour = SHADOW
        end
      end
      if colour ~= nil then
        sheet:drawPixel(x, y, colour)
      end
    end
  end
  return sheet
end

local function top()
  local quarter = Image(16, 16, ColorMode.RGB)
  quarter:drawImage(ring(), Point(0, 0))
  return quarter
end

-- The rim's band round the sides: a lit course at the head, a dark one at the foot, the band between with gaps between its teeth
local function side()
  local img = polished:clone()
  for x = 0, 15 do
    img:drawPixel(x, 0, LIGHT)
    img:drawPixel(x, 15, SHADOW)
    img:drawPixel(x, 5, BRONZE_DARK)
    img:drawPixel(x, 10, BRONZE_DARK)
    for y = 6, 9 do
      local colour = y == 6 and BRONZE_HIGH or BRONZE
      if x % 4 == 0 and y >= 7 then
        colour = GROOVE
      elseif x % 4 == 2 and y == 6 then
        colour = GLINT
      end
      img:drawPixel(x, y, colour)
    end
  end
  return img
end

top():saveAs(out .. "/flight_turntable_top.png")
side():saveAs(out .. "/flight_turntable_side.png")
if app.params["sheet"] then
  ring():saveAs(app.params["sheet"])
end
print("drew flight_turntable_top and flight_turntable_side into " .. out)
