-- Draws the grains of a Suitor's dust. Run from the repository root:
-- Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/particle" --script .claude/tools/suitor_textures.lua
local pc = app.pixelColor
local GOLD = { pc.rgba(246, 214, 122, 255), pc.rgba(214, 160, 62, 255), pc.rgba(150, 98, 38, 255), pc.rgba(255, 240, 184, 255) }
-- Each four pixels a side, never a plain square: grains, not sparks
local GRAINS = {
  { ".12.", "1412", "2123", ".23." },
  { ".1..", "141.", "2122", ".233" },
  { "....", ".12.", ".143", "..3." },
}
for i, rows in ipairs(GRAINS) do
  local image = Image(4, 4, ColorMode.RGB)
  for y, row in ipairs(rows) do
    for x = 1, 4 do
      local shade = tonumber(row:sub(x, x))
      if shade then image:drawPixel(x - 1, y - 1, GOLD[shade]) end
    end
  end
  image:saveAs(app.params["out"] .. "/suitor_dust_" .. (i - 1) .. ".png")
end
