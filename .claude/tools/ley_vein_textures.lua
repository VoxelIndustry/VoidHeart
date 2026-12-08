-- Ley-veined stone: a stone face in the greys of the overworld's stone, crossed by a thin violet vein of ender light set in a dark seam.
-- Three variants, each its own course of vein, so neighbouring blocks never show the same one twice in a row.
-- Usage: Aseprite -b --script-param "out=<folder>" --script .claude/tools/ley_vein_textures.lua
-- Writes <folder>/ley_veined_stone_0.png .. _2.png

local pc = app.pixelColor
local out = app.params["out"] or "."

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- Stone greys, weighted as often as stone shows them
local STONE = { { hex("#7F7F7F"), 46 }, { hex("#747474"), 28 }, { hex("#8F8F8F"), 19 }, { hex("#686868"), 7 } }
local SEAM = { hex("#4A4450"), hex("#55505B") }
local VEIN = hex("#7A3BD6")
local VEIN_LIGHT = hex("#B48CFF")
local GLINT = hex("#E4D6FF")

-- Each variant: strokes of points, joined in order. Ends stop short of the edges so a vein never seems cut off by the next block.
local VARIANTS = {
  { { { 2, 12 }, { 5, 10 }, { 7, 10 }, { 10, 7 }, { 13, 5 } }, { { 7, 10 }, { 8, 13 } }, { { 10, 7 }, { 9, 4 } } },
  { { { 3, 3 }, { 5, 6 }, { 5, 9 }, { 8, 11 }, { 12, 12 } }, { { 5, 8 }, { 2, 10 } }, { { 8, 11 }, { 11, 9 }, { 13, 9 } } },
  { { { 12, 2 }, { 10, 5 }, { 7, 6 }, { 5, 9 }, { 5, 13 } }, { { 7, 6 }, { 4, 4 } }, { { 5, 10 }, { 9, 12 } } },
}
-- Where each variant's vein shines brightest
local GLINTS = { { { 10, 7 } }, { { 5, 7 }, { 11, 12 } }, { { 7, 6 } } }

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 982451653) % 2147483647
  h = ((h ~ (h >> 13)) * 1274126177) % 2147483647
  return (h ~ (h >> 16)) % 1000
end

local function stone(x, y, salt)
  local roll = hash(x, y, salt) % 100
  for _, entry in ipairs(STONE) do
    if roll < entry[2] then return entry[1] end
    roll = roll - entry[2]
  end
  return STONE[1][1]
end

local function line(points, mark)
  for i = 1, #points - 1 do
    local x0, y0, x1, y1 = points[i][1], points[i][2], points[i + 1][1], points[i + 1][2]
    local dx, dy = math.abs(x1 - x0), -math.abs(y1 - y0)
    local sx, sy = x0 < x1 and 1 or -1, y0 < y1 and 1 or -1
    local err = dx + dy
    while true do
      mark(x0, y0)
      if x0 == x1 and y0 == y1 then break end
      local e2 = 2 * err
      if e2 >= dy then err = err + dy; x0 = x0 + sx end
      if e2 <= dx then err = err + dx; y0 = y0 + sy end
    end
  end
end

for index, strokes in ipairs(VARIANTS) do
  local img = Image(16, 16, ColorMode.RGB)
  -- Stone runs in short streaks along each row, as the overworld's does, rather than speckling pixel by pixel
  for y = 0, 15 do
    local x = 0
    while x < 16 do
      local color = stone(x, y, index)
      local length = 1 + hash(x, y, index + 3) % 4
      for i = 0, length - 1 do
        if x + i < 16 then img:drawPixel(x + i, y, color) end
      end
      x = x + length
    end
  end

  local vein = {}
  for _, stroke in ipairs(strokes) do
    line(stroke, function(x, y) vein[y * 16 + x] = true end)
  end

  -- The seam: stone beside the vein, darkened, on the sides light falls from less (right and below) a shade darker still
  for key in pairs(vein) do
    local x, y = key % 16, key // 16
    for _, d in ipairs({ { 1, 0, 1 }, { 0, 1, 1 }, { -1, 0, 2 }, { 0, -1, 2 } }) do
      local nx, ny = x + d[1], y + d[2]
      if nx >= 0 and nx < 16 and ny >= 0 and ny < 16 and not vein[ny * 16 + nx] then
        img:drawPixel(nx, ny, SEAM[d[3]])
      end
    end
  end

  for key in pairs(vein) do
    local x, y = key % 16, key // 16
    img:drawPixel(x, y, hash(x, y, index + 7) % 3 == 0 and VEIN_LIGHT or VEIN)
  end
  for _, g in ipairs(GLINTS[index]) do
    img:drawPixel(g[1], g[2], GLINT)
  end

  img:saveAs(out .. "/ley_veined_stone_" .. (index - 1) .. ".png")
end
