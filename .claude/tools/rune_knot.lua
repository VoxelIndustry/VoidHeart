-- Draws the knotwork that runs inside the links of a rune complex: a two-cord plait, each cord two pixels thick zigzagging at forty-five degrees between the
-- link's edges, the two crossing every four pixels and passing over and under each other in turn. Where a cord passes beneath, it gives up its pixels
-- touching the one above, so the crossing reads as woven. Each cord is lit along its upper pixel and shaded along its lower one, like embroidered cord, on a
-- dark ground; the link's rails are drawn as lines beside it. One tile repeats along the link, its length a slate cell.
-- Where a link bends square, a corner tile of its own stands in for the plait: a ring of cord.
-- Run with Aseprite: --script-param "out=<file.png>" --script this file. Writes the 16x8 plait tile to out and the 8x8 corner tile beside it, named
-- <out>_corner.png, in white and greys; the link's colour is laid over them when drawn. The corner is entered by its left side and left by its bottom.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 16, 8

-- The upper pixel row of each cord in each column, the second the first's mirror
local A = { 1, 2, 3, 4, 5, 4, 3, 2, 1, 2, 3, 4, 5, 4, 3, 2 }
-- The columns where the cords cross, and which passes over there, in turn
local CROSSINGS = { [2] = "a", [6] = "b", [10] = "a", [14] = "b" }

local LIGHT = pc.rgba(255, 255, 255, 255)
local SHADE = pc.rgba(172, 172, 182, 255)
local GROUND = pc.rgba(34, 28, 42, 150)

local function top(cord, x)
  local row = A[(x % W) + 1]
  if cord == "b" then row = H - 2 - row end
  return row
end

local function covers(cord, x, y)
  local row = top(cord, x)
  return y == row or y == row + 1
end

-- The cord passing over near a column, if a crossing lies within a column of it
local function over(x)
  for dx = -1, 1 do
    local cord = CROSSINGS[(x + dx) % W]
    if cord then return cord end
  end
  return nil
end

local image = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local color = GROUND
    local above = over(x)
    for _, cord in ipairs({ "a", "b" }) do
      if covers(cord, x, y) then
        local other = cord == "a" and "b" or "a"
        local beneath = above == other
        -- Beneath, it gives up the pixels the cord above covers or touches
        local touched = beneath and (covers(other, x, y) or covers(other, x, y - 1) or covers(other, x, y + 1) or covers(other, x - 1, y) or covers(other, x + 1, y))
        if not touched and (color == GROUND or above == cord) then
          color = y == top(cord, x) and LIGHT or SHADE
        end
      end
    end
    image:drawPixel(x, y, color)
  end
end
image:saveAs(out)

-- The corner: a ring of cord lit along its upper half
local corner = Image(H, H, ColorMode.RGB)
local CX, CY = 3.5, 4.5
for y = 0, H - 1 do
  for x = 0, H - 1 do
    local color = GROUND
    do
      local d = math.sqrt((x + 0.5 - CX) ^ 2 + (y + 0.5 - CY) ^ 2)
      if d >= 1.4 and d < 3.1 then
        color = (y + 0.5 < CY) and LIGHT or SHADE
      end
    end
    corner:drawPixel(x, y, color)
  end
end
corner:saveAs((out:gsub("%.png$", "_corner.png")))
