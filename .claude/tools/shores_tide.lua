-- Draws the tide of nothing's surf: the broken foam fringe along the tide's front, and the crests that roll back out to sea over its surface, as
-- waves would played backwards. Both are bone white in a few flat alpha steps on clear, and tile across. The renderer scrolls the crests seaward.
-- Params: out=<dir> (a textures/environment folder)
local out = app.params["out"]
local pc = app.pixelColor

local seed = 7
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function randInt(low, high) return low + math.floor(rand() * (high - low + 1)) end

local function hex(h, alpha)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), alpha)
end

-- Bone, dark to light, as the strand's sand
local BONE = { "#A89F8A", "#CFC6B0", "#E6DFCB", "#F1EBDB" }
local FULL, HALF, FAINT = 235, 165, 95

local function put(img, x, y, shade, alpha)
  x = x % img.width
  if y < 0 or y >= img.height then return end
  img:drawPixel(x, y, hex(BONE[shade], alpha))
end

-- A broken line of foam along a row: runs of two to six pixels with gaps between, wrapping across
local function brokenRow(img, y, shadeLow, shadeHigh, alpha, gapLow, gapHigh)
  local x = randInt(0, 15)
  local covered = 0
  while covered < 16 do
    local run = randInt(2, 6)
    for i = 0, run - 1 do
      if covered + i < 16 then put(img, x + i, y, randInt(shadeLow, shadeHigh), alpha) end
    end
    local gap = randInt(gapLow, gapHigh)
    x = x + run + gap
    covered = covered + run + gap
  end
end

local function specks(img, y0, y1, count, alpha)
  for _ = 1, count do
    put(img, randInt(0, 15), randInt(y0, y1), randInt(1, 3), alpha)
  end
end

-- The front's fringe, its inland edge at the top: a dense broken lip, thinning to specks seaward
local edge = Image(16, 16, ColorMode.RGB)
brokenRow(edge, 0, 3, 4, FULL, 0, 1)
brokenRow(edge, 1, 3, 4, FULL, 0, 1)
brokenRow(edge, 2, 2, 4, FULL, 1, 2)
brokenRow(edge, 3, 2, 3, HALF, 1, 3)
brokenRow(edge, 5, 1, 3, HALF, 2, 5)
specks(edge, 6, 10, 10, HALF)
specks(edge, 9, 15, 7, FAINT)
edge:saveAs(out .. "/shores_surf_edge.png")

-- The crests behind it, four to a tile, each a broken line with a thinner trail on its seaward side
local crests = Image(16, 32, ColorMode.RGB)
for crest = 0, 3 do
  local y = crest * 8 + randInt(0, 2)
  brokenRow(crests, y, 3, 4, FULL, 1, 4)
  brokenRow(crests, y + 1, 2, 4, FULL, 2, 5)
  brokenRow(crests, y + 2, 1, 3, HALF, 3, 7)
  specks(crests, y + 3, y + 6, 3, FAINT)
end
crests:saveAs(out .. "/shores_surf.png")
print("wrote " .. out .. "/shores_surf_edge.png and shores_surf.png")
