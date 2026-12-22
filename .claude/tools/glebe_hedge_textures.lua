-- Draws the hedge cross's bud: its closed petals, sides then top, gold at the seam as a scion's seed is. The rest of it is grown from the glebe's leaves.
-- Run with --script-param out=src/main/resources/assets/voidheart/textures
local pc = app.pixelColor
local out = app.params["out"]
local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end

local ink = { P = hex("#F2E2C0"), G = hex("#E6C27A"), R = hex("#C99AD0"), D = hex("#7A4E82") }
local side = { "PGGP", "RPPR", "RRPR", "DRRD" }
local top = { "RPPR", "PGGP", "PGGP", "RPPR" }
local bud = Image(16, 16, ColorMode.RGB)
for y = 1, 4 do
  for x = 1, 4 do
    bud:drawPixel(x - 1, y - 1, ink[side[y]:sub(x, x)])
    bud:drawPixel(x + 3, y - 1, ink[top[y]:sub(x, x)])
  end
end
bud:saveAs(out .. "/block/hedge_cross_bud.png")
