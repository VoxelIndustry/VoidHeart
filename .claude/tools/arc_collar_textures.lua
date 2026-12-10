-- Draws the arc collar's sides from the gallery's pillar: a band of copper wound round the column at chest height, between two thin rims.
-- Three states: rest (dark muted copper), charge (a few windings glinting pale blue) and arc (the windings and rims blazing).
-- Usage: Aseprite -b --script-param "base=<voidstone_pillar_side.png>" --script-param "out=<folder>" --script arc_collar_textures.lua
local pc = app.pixelColor

local function hex(value)
  return pc.rgba((value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF, 255)
end

local SEAM = hex(0x261B29)
local BODY = { hex(0x2D262F), hex(0x312C38) }
local RIM_HIGH = hex(0x8A6238)
local RIM_LOW = hex(0x6A4A2E)
local GLINT = hex(0xB48A58)
local WIRE = hex(0x6A4A2E)
local WIRE_DARK = hex(0x4A3220)
local VERDIGRIS = hex(0x3F6A5E)

local CHARGE_WIRE = hex(0x8CC4FF)
local CHARGE_GLINT = hex(0xCFE8FF)
local ARC_WIRE = hex(0xEAF6FF)
local ARC_RIM = hex(0xBFE0FF)
local ARC_BODY = hex(0x2C2F52)
local ARC_WIRE_DIM = hex(0xA8D4FF)

-- Rows of the band, top to bottom
local TOP_SEAM, TOP_RIM, BODY_FROM, BODY_TO, BOTTOM_RIM, BOTTOM_SEAM = 4, 5, 6, 9, 10, 11

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function draw(base, state)
  local img = base:clone()
  for x = 0, 15 do
    img:drawPixel(x, TOP_SEAM, SEAM)
    img:drawPixel(x, BOTTOM_SEAM, SEAM)
    -- Rims: a lit upper one and a shaded lower one, with a glint now and then
    local upper = (x % 7 == 2) and GLINT or RIM_HIGH
    local lower = RIM_LOW
    if state == "arc" then
      upper = (x % 3 == 0) and ARC_WIRE or ARC_RIM
      lower = ARC_RIM
    elseif state == "charge" and x % 5 == 1 then
      upper = CHARGE_GLINT
    end
    img:drawPixel(x, TOP_RIM, upper)
    img:drawPixel(x, BOTTOM_RIM, lower)
    -- Windings: diagonal turns of wire every four pixels, so two blocks side by side wind on unbroken
    for y = BODY_FROM, BODY_TO do
      local wire = (x + y) % 4 == 0
      local shade = (x + y) % 4 == 1
      local color = BODY[((x * 3 + y) % 5 == 0) and 2 or 1]
      if state == "arc" then
        color = ARC_BODY
      end
      if wire then
        color = WIRE
        if state == "charge" and (x + 2 * y) % 6 == 0 then
          color = CHARGE_WIRE
        elseif state == "arc" then
          color = (y % 2 == 0) and ARC_WIRE or ARC_WIRE_DIM
        elseif (x * 5 + y) % 11 == 3 then
          color = VERDIGRIS
        end
      elseif shade and state ~= "arc" then
        color = WIRE_DARK
      end
      img:drawPixel(x, y, color)
    end
  end
  return img
end

local base = load(app.params["base"])
local out = app.params["out"]
draw(base, "rest"):saveAs(out .. "/arc_collar_side.png")
draw(base, "charge"):saveAs(out .. "/arc_collar_side_charge.png")
draw(base, "arc"):saveAs(out .. "/arc_collar_side_arc.png")
