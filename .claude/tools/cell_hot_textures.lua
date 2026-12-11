-- Draws the Underway's cell cases red-hot, as they cook off, from their cold textures so each keeps its own grain:
--   cell_hot: the cases' lead, copper and brass heated to a dull red, brightest where the cold metal catches light;
--   rubrum_hot: the cells in a rack, their rubrum glowing toward orange-white.
-- The models give both a light of their own, so they read in the dark without a glow layer.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/block/underway" --script .claude/tools/cell_hot_textures.lua
local pc = app.pixelColor
local dir = app.params["dir"]

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end

-- Heat ramps from the darkest grain of the cold texture to its brightest
local METAL = { hex("#2A0806"), hex("#4E0E0A"), hex("#7A160E"), hex("#A82814"), hex("#E0602A") }
local CELL = { hex("#7A1E10"), hex("#C2441C"), hex("#EE7A2E"), hex("#FFB25A"), hex("#FFE6A8") }

local function load(name)
  local sprite = app.open(dir .. "/" .. name .. ".png")
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function luma(v)
  return 0.299 * pc.rgbaR(v) + 0.587 * pc.rgbaG(v) + 0.114 * pc.rgbaB(v)
end

-- Spreads the texture's own range of light over the ramp, so its darkest grain is the ramp's first step and its brightest the last
local function heat(source, ramp, out)
  local img = load(source)
  local low, high = 255, 0
  for px in img:pixels() do
    local l = luma(px())
    if l < low then low = l end
    if l > high then high = l end
  end
  for px in img:pixels() do
    local t = (luma(px()) - low) / math.max(1, high - low)
    local at = t * (#ramp - 1)
    local i = math.min(#ramp - 2, math.floor(at))
    local f = at - i
    local a, b = ramp[i + 1], ramp[i + 2]
    px(pc.rgba(math.floor(a[1] + (b[1] - a[1]) * f + 0.5), math.floor(a[2] + (b[2] - a[2]) * f + 0.5), math.floor(a[3] + (b[3] - a[3]) * f + 0.5), 255))
  end
  img:saveAs(dir .. "/" .. out .. ".png")
end

heat("lead", METAL, "cell_hot")
heat("rubrum", CELL, "rubrum_hot")
