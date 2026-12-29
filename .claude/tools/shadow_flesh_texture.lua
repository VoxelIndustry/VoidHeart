-- Shadow Flesh item texture: a lump of dark flesh, veined violet, whose top and back come apart into smoke.
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/item" --script .claude/tools/shadow_flesh_texture.lua
local pc = app.pixelColor
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local COLOURS = {
  O = hex("#0D0A16"), -- outline, and the deepest smoke
  s = hex("#191326"), -- shaded flesh
  F = hex("#271F3D"), -- flesh
  L = hex("#3A2E57"), -- lit flesh
  V = hex("#5B22A8"), -- vein
  W = hex("#8A3DF0"), -- vein, its glint
  G = hex("#BFA9E8"), -- wet light
}

local ROWS = {
  "..........O.....",
  "......O.....Os..",
  "....Os...OOs....",
  "...O...OOsO...O.",
  "......OsFsO.Os..",
  "....OOFLFsOOO...",
  "...OsFLLFFsO..O.",
  "..OsFLGLVFFsOO..",
  "..OFLLFVWVFsO...",
  "..OFFVVWFFVsO...",
  "..OsVWVFFFVsO...",
  "..OsFVFFFsVsO...",
  "...OsFVFFVsO....",
  "...OOssVVssO....",
  ".....OOssOO.....",
  ".......OO.......",
}

local img = Image(16, 16, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))
for y, row in ipairs(ROWS) do
  for x = 1, 16 do
    local c = COLOURS[row:sub(x, x)]
    if c then img:drawPixel(x - 1, y - 1, c) end
  end
end
img:saveAs(app.params["dir"] .. "/shadow_flesh.png")
