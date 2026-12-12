-- The Shores folio item: three loose leaves bound with a cord, the back two peeking out right and below.
-- Usage: Aseprite -b --script-param "out=src/main/resources/assets/voidheart/textures/item/folio.png" --script .claude/tools/shores_folio.lua
local pc = app.pixelColor
local img = Image(16, 16, ColorMode.RGB)
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end
local function rect(x0, y0, x1, y1, c)
  for y = y0, y1 do
    for x = x0, x1 do img:drawPixel(x, y, c) end
  end
end

local BACK, BACK_EDGE = hex("#9C9070"), hex("#7E7458")
local MID, MID_EDGE = hex("#B3A683"), hex("#958A6A")
local PAPER, LIGHT, SHADE = hex("#CBBD97"), hex("#E3D8B5"), hex("#A89B78")
local INK = hex("#3A2414")
local CORD, CORD_LIGHT = hex("#5A3E2A"), hex("#7A5A3A")

rect(4, 3, 14, 15, BACK)
rect(14, 3, 14, 15, BACK_EDGE)
rect(4, 15, 14, 15, BACK_EDGE)
rect(3, 2, 13, 14, MID)
rect(13, 2, 13, 14, MID_EDGE)
rect(3, 14, 13, 14, MID_EDGE)
rect(2, 1, 12, 13, PAPER)
rect(2, 1, 12, 1, LIGHT)
rect(2, 1, 2, 13, LIGHT)
rect(12, 2, 12, 13, SHADE)
rect(3, 13, 12, 13, SHADE)

local lines = { { 6, 3, 10 }, { 6, 5, 8 }, { 10, 5, 11 }, { 6, 7, 11 }, { 6, 9, 9 }, { 6, 11, 7 } }
for _, l in ipairs(lines) do rect(l[1], l[2], l[3], l[2], INK) end
for _, p in ipairs({ { 11, 9 }, { 9, 12 }, { 3, 10 }, { 10, 2 } }) do img:drawPixel(p[1], p[2], SHADE) end

-- The cord, twisted, with its knot
for y = 0, 15 do img:drawPixel(4, y, (y % 2 == 0) and CORD or CORD_LIGHT) end
rect(3, 7, 5, 8, CORD)
img:drawPixel(4, 7, INK)
img:drawPixel(3, 9, CORD_LIGHT)
img:drawPixel(5, 9, CORD)

img:saveAs(app.params["out"])
