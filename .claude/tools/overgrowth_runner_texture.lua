-- The sheet a Monstrance's runners are drawn with: textures/entity/overgrowth/runner.png, 64 x 64.
--   0,0   16 x 32  the stolon, four sides of 4 pixels, two blocks along
--   16,0  11 x 14  a leaf of three on its stalk, grey, tinted by the strain's feed as it is drawn
--   32,0  16 x 12  the bud on its tip, four sides of 4 pixels, foot at the top, grey likewise
--   16,16 12 x 12  the rootlets where it touches the ground
-- Run from the repository root: Aseprite -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/overgrowth" --script .claude/tools/overgrowth_runner_texture.lua
local pc = app.pixelColor
local img = Image(64, 64, ColorMode.RGB)

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 1274126177) & 0xFFFFFFFF
  h = ((h ~ (h >> 13)) * 1103515245) & 0xFFFFFFFF
  return ((h ~ (h >> 16)) & 0xFFFF) / 65536
end

local function put(x, y, hex)
  img:drawPixel(x, y, pc.rgba((hex >> 16) & 0xFF, (hex >> 8) & 0xFF, hex & 0xFF, 255))
end

-- Dark to light, a brown gone pink where the sun was on it
local STOLON = { 0x4E2A2E, 0x643639, 0x7C4545, 0x935652, 0xAA6A61, 0xC28577 }
for side = 0, 3 do
  for x = 0, 3 do
    for y = 0, 31 do
      -- Its fibres run along it, each a few pixels long
      local fibre = hash(side * 4 + x, (y + (x * 5 + side * 3)) // 5, 1)
      local shade = 3 + (side == 0 and 1 or side == 2 and -1 or 0)
      if fibre > 0.72 then shade = shade + 1 elseif fibre < 0.26 then shade = shade - 1 end
      if (x == 0 or x == 3) and hash(x + side, y // 3, 5) > 0.35 then shade = shade - 1 end
      -- A scale lies round it now and then
      local ring = (y + side) % 16
      if ring == 9 then shade = shade - 1 elseif ring == 10 then shade = shade + 1 end
      put(side * 4 + x, y, STOLON[math.max(1, math.min(6, shade))])
    end
  end
end

-- Three toothed leaflets on a stalk; its foot is at the bottom
local LEAF = {
  "....354....",
  "...35664...",
  "...36564...",
  "...35653...",
  "353.363.343",
  "3664364.553",
  "35654535643",
  ".356646653.",
  "..3354533..",
  "....343....",
  ".....3.....",
  ".....2.....",
  ".....3.....",
  ".....2.....",
}
local GREY = { 0x000000, 0x6E6E6E, 0x8C8C8C, 0xA8A8A8, 0xC4C4C4, 0xE0E0E0 }
for y, row in ipairs(LEAF) do
  for x = 1, #row do
    local c = row:sub(x, x)
    if c ~= "." then put(15 + x, y - 1, GREY[tonumber(c)]) end
  end
end

-- Scales closing over its tip, pink where they part
for side = 0, 3 do
  for x = 0, 3 do
    for y = 0, 11 do
      local lap = (y + (side % 2) * 3 + (x == 0 and 1 or x == 3 and 1 or 0)) % 5
      local shade = lap == 0 and 2 or lap == 1 and 6 or lap == 4 and 3 or 4 + (hash(x + side * 4, y, 9) > 0.6 and 1 or 0)
      put(32 + side * 4 + x, y, GREY[shade])
    end
  end
end

-- Rootlets, hanging
local ROOTS = {
  ".3..4..3.4..",
  ".4.34.33.43.",
  "33.3..4...3.",
  "3..4..3...43",
  "3.33..34...3",
  "..3....3...3",
  "..2...33....",
  ".22...2.....",
  ".2....2.....",
  "......22....",
  ".......2....",
  "............",
}
local ROOT = { 0, 0x5B4038, 0x7E5C4C, 0xA17F66 }
for y, row in ipairs(ROOTS) do
  for x = 1, #row do
    local c = row:sub(x, x)
    if c ~= "." then put(15 + x, 15 + y, ROOT[tonumber(c)]) end
  end
end

img:saveAs(app.params["out"] .. "/runner.png")
print("runner.png")
