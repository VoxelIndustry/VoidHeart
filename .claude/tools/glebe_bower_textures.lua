-- Draws what a bower hangs on its Trellis: a blossom's broad petal and its small one, drawn pale for the block to tint in its bower's colour, the gold at
-- their heart, and the skin of a drop of dew, its body, its shoulder and its neck.
-- Run with --script-param out=src/main/resources/assets/voidheart/textures
local pc = app.pixelColor
local out = app.params["out"]
local sheet = Image(16, 16, ColorMode.RGB)
local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end

local function draw(x0, y0, ink, rows)
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local c = row:sub(x, x)
      if c ~= "." then sheet:drawPixel(x0 + x - 1, y0 + y - 1, hex(ink[c])) end
    end
  end
end

-- Petals tip up, their base on the bottom row: a bright rim, a midrib and a darker throat
local pale = { W = "#FFFFFF", L = "#F0F0F0", M = "#D8D8D8", D = "#A8A8A8", K = "#7C7C7C" }
draw(0, 0, pale, { ".WL.", "WLML", "LMDM", "LMDM", ".DK." })
draw(4, 0, pale, { ".W.", "LML", ".D." })

-- The heart: anthers over their cup
local gold = { Y = "#FFE9A0", G = "#E6C27A", B = "#A87C3C" }
draw(8, 0, gold, { "YG", "GY", "BG" })

-- Dew: a cold glint high on the drop, its light gathered low in it
local dew = { W = "#F4FFFC", A = "#C4EDE4", B = "#8CCFC6", C = "#5FA9A6", D = "#3E7C80" }
draw(0, 6, dew, { "BWA", "CBA", "DAW" })
draw(4, 6, dew, { "BA", "CB" })
draw(7, 6, dew, { "C", "B" })
sheet:saveAs(out .. "/block/glebe_bower.png")
