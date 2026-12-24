-- Draws the shoot that gives a sport away: leaves streaked cream and gold down one side and mauve down the other, as a real sport's are, and its stem.
-- Its model leaves them untinted, so it stands out of a strain of any feed.
-- Run with --script-param out=src/main/resources/assets/voidheart/textures
local pc = app.pixelColor
local out = app.params["out"]
local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end

local ink = { W = hex("#FBF3DC"), P = hex("#F2E2C0"), G = hex("#E6C27A"), B = hex("#B98A4C"), R = hex("#C99AD0"), M = hex("#9C6EA2"), D = hex("#7A4E82") }
local sheet = Image(16, 16, ColorMode.RGB)
local function draw(x0, y0, rows)
  for y = 1, #rows do
    for x = 1, #rows[y] do
      local c = ink[rows[y]:sub(x, x)]
      if c then sheet:drawPixel(x0 + x - 1, y0 + y - 1, c) end
    end
  end
end

-- Tip up, base on the bottom row, split down the midrib: the pale side keeps a gold edge, the other its strain's darker flesh broken by a pale streak
draw(0, 0, { "..W..", ".GWR.", ".PWM.", "GPWRM", "PPWPM", "GPWRM", "PPWRD", ".PWM.", "..G.." })
draw(5, 0, { ".W.", "PWR", "GWM", "PWR", ".G." })
for y = 0, 15 do
  sheet:drawPixel(15, y, ink[({ "P", "G", "P", "B" })[y % 4 + 1]])
end
sheet:saveAs(out .. "/block/glebe_sport.png")
