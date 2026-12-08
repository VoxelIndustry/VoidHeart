-- The Geode Reliquary's glyph on the armillary's bubbles: a geode split open, a ring of rind round a tall crystal point and a smaller one
-- rising from its floor, white fill (tinted by the theme) in the other glyphs' dark outline. Theme id 10's cell; refuses to draw over a cell in use.
-- Usage: Aseprite.exe -b --script-param "src=src/main/resources/assets/voidheart/textures/gui/armillary.png"
--   --script-param "out=src/main/resources/assets/voidheart/textures/gui/armillary.png" --script .claude/tools/armillary_geode_glyph.lua
-- Add --script-param "force=true" to redraw over an earlier version of this glyph.
local sprite = app.open(app.params["src"])
local img = Image(sprite.width, sprite.height, ColorMode.RGB)
img:drawSprite(sprite, 1)
sprite:close()
local pc = app.pixelColor
local U, V = 160, 104
local WHITE = pc.rgba(255, 255, 255, 255)
local DARK = pc.rgba(0x0B, 0x08, 0x10, 255)

if app.params["force"] ~= "true" then
  for y = 0, 15 do
    for x = 0, 15 do
      if pc.rgbaA(img:getPixel(U + x, V + y)) ~= 0 then error("cell at " .. U .. "," .. V .. " is not empty") end
    end
  end
end

-- o fill, from x = 2 and y = 3. The rind's ring, thick at the top, and the points inside, kept apart from it by a dark gap.
local GLYPH = {
  "...oooooo...",
  ".oooooooooo.",
  "ooo......ooo",
  "oo...o....oo",
  "oo...o....oo",
  "oo..ooo.o.oo",
  "oo..ooo.o.oo",
  "oo.ooooooooo",
  "oooooooooooo",
  ".oooooooooo.",
  "...oooooo...",
}
local mask = {}
for row, line in ipairs(GLYPH) do
  for col = 1, #line do
    if line:sub(col, col) == "o" then mask[(row + 2) * 16 + col + 1] = true end
  end
end

for y = 0, 15 do
  for x = 0, 15 do
    if mask[y * 16 + x] then
      img:drawPixel(U + x, V + y, WHITE)
    else
      local edge = false
      for dy = -1, 1 do
        for dx = -1, 1 do
          local nx, ny = x + dx, y + dy
          if nx >= 0 and nx < 16 and ny >= 0 and ny < 16 and mask[ny * 16 + nx] then edge = true end
        end
      end
      img:drawPixel(U + x, V + y, edge and DARK or pc.rgba(0, 0, 0, 0))
    end
  end
end
img:saveAs(app.params["out"])
