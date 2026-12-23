-- Draws a great bloom, the one flower a Sessile strain's clump bears its essence in: its broad outer petal, its narrow inner one, the crystals at its
-- heart and the throat they stand in. Drawn pale, as every yield is, for the block to tint with its yield's colour.
-- Run with --script-param out=src/main/resources/assets/voidheart/textures
local pc = app.pixelColor
local out = app.params["out"]
local sheet = Image(16, 16, ColorMode.RGB)

local function grey(v, warm)
  v = math.max(0, math.min(255, math.floor(v + 0.5)))
  return pc.rgba(v, math.min(255, v + (warm or 0)), v, 255)
end

-- A petal tip up, its base on the bottom row: a pale rim, darker toward its throat, a bright midrib and veins running up and out from it
local function petal(x0, y0, widths, w)
  local h = #widths
  for y = 0, h - 1 do
    local span = widths[y + 1]
    local left = (w - span) // 2
    local down = y / (h - 1)
    for x = left, left + span - 1 do
      local off = math.abs(x - (w - 1) / 2)
      local v = 246 - 92 * down * down
      if off < 0.6 then
        v = v + 14 - 10 * down
      elseif (x + (x < w / 2 and -y or y)) % 4 == 0 and y > 1 then
        v = v - 26
      end
      if x == left or x == left + span - 1 then
        v = y < h * 0.7 and v + 8 or v - 34
      end
      v = v + ((x * 7 + y * 13) % 5 - 2) * 3
      sheet:drawPixel(x0 + x, y0 + y, grey(v))
    end
  end
end

petal(0, 0, { 1, 3, 5, 7, 7, 9, 9, 9, 9, 9, 7, 7, 5, 5, 3, 3 }, 9)
petal(9, 0, { 1, 1, 3, 3, 5, 5, 5, 5, 3, 3, 3 }, 5)

-- A crystal's sides, a lit edge and a shaded one, brightest at its tip
local function crystal(x0, y0, w, h)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local v = 250 - 70 * y / (h - 1)
      if x == 0 then v = v + 10 elseif x == w - 1 then v = v - 38 end
      if (x + y * 2) % 7 == 3 then v = v - 22 end
      sheet:drawPixel(x0 + x, y0 + y, grey(v))
    end
  end
end
crystal(14, 0, 2, 9)
crystal(14, 9, 2, 7)

-- The throat, a disc of anthers round a dark middle
for y = 0, 4 do
  for x = 0, 4 do
    local off = math.max(math.abs(x - 2), math.abs(y - 2))
    local v = off > 1.5 and ((x + y) % 2 == 0 and 236 or 176) or off > 0.5 and 148 or 112
    sheet:drawPixel(9 + x, 11 + y, grey(v))
  end
end
sheet:saveAs(out .. "/block/glebe_bloom.png")
