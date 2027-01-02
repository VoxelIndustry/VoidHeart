-- Draws Firstlight, a ragged pane with a piece of a hauled world's sky in it: its first gold low down, a cloud over that and the blue above.
-- HaulDatagen cuts the item's model out of this picture, so rerun datagen after changing its outline.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures" --script .claude/tools/firstlight.lua

local dir = app.params["dir"]
local pc = app.pixelColor

local PALETTE = {
  W = "F4FBFF", B = "5FA8E6", b = "9FD0F2", C = "FFFFFF", p = "F3EAD2", y = "FFDD98", Y = "FFF3C8", o = "FFB765",
}

local PANE = {
  "...........WW...",
  "..........WBW...",
  ".....W...WBBBW..",
  "....WbW.WBBBBW..",
  "....WbbWBBBBBBW.",
  "...WbbbbbBBBBW..",
  "...WbCCbbbBBBW..",
  "..WbCCCCCbbbW...",
  "..WppbCCCCbbW...",
  ".WpppppppbbbbW..",
  ".WyyyypppppppW..",
  "..WyYYyyyyppW...",
  "..WoyyyyyyyW....",
  "...WoooyyWWW....",
  "....WWooW.......",
  "......WW........",
}

local img = Image(16, 16, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))
for y, row in ipairs(PANE) do
  for x = 1, 16 do
    local hex = PALETTE[row:sub(x, x)]
    if hex then
      img:drawPixel(x - 1, y - 1, pc.rgba(tonumber(hex:sub(1, 2), 16), tonumber(hex:sub(3, 4), 16), tonumber(hex:sub(5, 6), 16), 255))
    end
  end
end

local sprite = Sprite(16, 16, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveCopyAs(dir .. "/item/firstlight.png")
sprite:close()
