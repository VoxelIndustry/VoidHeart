-- The Stele Rubbing item: a sheet laid on a stele of the palatine halls and rubbed dark, two columns of its glyphs left pale in the charcoal, one corner curled.
-- Usage: Aseprite -b --script-param "out=src/main/resources/assets/voidheart/textures/item/stele_rubbing.png" --script .claude/tools/stele_rubbing.lua
local pc = app.pixelColor
local img = Image(16, 16, ColorMode.RGB)
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- E the sheet's lit edge, P bare paper, S its shaded edge, 1 to 3 charcoal, dark to light, G a glyph left pale, g its rubbed edge, C the curl, c its shadow
local COLORS = {
  E = hex("#D9D3DC"), P = hex("#B9B1BF"), S = hex("#7E7488"), ["1"] = hex("#2A2433"), ["2"] = hex("#373042"), ["3"] = hex("#463D53"),
  G = hex("#CFC8D4"), g = hex("#7F7690"), C = hex("#EDE8EE"), c = hex("#5A5068"),
}
local ROWS = {
  "................",
  "..EEEEEEEEEEEP..",
  "..E3212212321S..",
  "..E2GGG121G12S..",
  "..E1G1g21GGG1S..",
  "..E2GGG12g1G2S..",
  "..E31g1321G13S..",
  "..E12G12312g1S..",
  "..E2GGG21GGG2S..",
  "..E1G2g12G1g1S..",
  "..E3gG123GG12S..",
  "..E121231g123S..",
  "..E2GgG1213cSS..",
  "..E13G212cCP....",
  "..PSSSSSScP.....",
  "................",
}
for y, row in ipairs(ROWS) do
  for x = 1, #row do
    local c = COLORS[row:sub(x, x)]
    if c then img:drawPixel(x - 1, y - 1, c) end
  end
end
img:saveAs(app.params["out"])
