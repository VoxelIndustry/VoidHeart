-- Draws item/dominion_lens.png: the Memoriam Lens's shape in dark metal and old gold, a small land under its glass with the dark coming over one side.
-- Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/dominion_lens.lua

local out = app.params["out"]
local pc = app.pixelColor

local function rgba(hex)
  return pc.rgba(tonumber(hex:sub(1, 2), 16), tonumber(hex:sub(3, 4), 16), tonumber(hex:sub(5, 6), 16), 255)
end

local FRAME = { ["C3713F"] = "D0A552", ["6A3425"] = "3B2B49", ["A63C1C"] = "7E5C2A", ["CC5A18"] = "9C7836" }

local LAND = {
  "..vsvG..",
  ".vvfgGg.",
  "vsvfgGgg",
  "vvfgrGbb",
  "svvfgbBb",
  "vvsfggbg",
  ".vvvfgG.",
  "..svfg..",
}
local COLOURS = {
  v = "170B29", s = "8F6FD0", f = "A860FF", g = "6E9A4C", G = "A2C86C", b = "5B95DA", B = "8CBCEE", r = "D0482F",
}

local sprite = app.open(out .. "/item/memoriam_lens.png")
local src = Image(sprite.width, sprite.height, ColorMode.RGB)
src:drawSprite(sprite, 1)
sprite:close()

local lens = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local v = src:getPixel(x, y)
    if pc.rgbaA(v) > 0 then
      local key = string.format("%02X%02X%02X", pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v))
      lens:drawPixel(x, y, FRAME[key] and rgba(FRAME[key]) or v)
    end
  end
end
for row, line in ipairs(LAND) do
  for column = 1, #line do
    local colour = COLOURS[line:sub(column, column)]
    if colour then
      lens:drawPixel(column + 3, row + 3, rgba(colour))
    end
  end
end
lens:saveAs(out .. "/item/dominion_lens.png")
