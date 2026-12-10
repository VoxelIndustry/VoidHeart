-- Draws a warren's speaking horn: its brass mouth set into plain voidstone, a thin bronze rim, a dark flare and a throat that runs down off centre,
-- as a horn curving away into the wall would. The throat is black while it listens and lit violet, like the warrens' crying obsidian lamps, while it
-- sounds.
--   speaking_horn_front, speaking_horn_front_sounding
-- Run from the repository root:
--   Aseprite.exe -b --script-param "base=src/main/resources/assets/voidheart/textures/block/voidstone.png"
--     --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/horn_textures.lua
local pc = app.pixelColor
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local RIM_SEAM = hex("#261B29")
local VOID = hex("#130D0E")
local DEEP = hex("#1B1017")
local FLARE = hex("#2D262F")
local FLARE_LIT = hex("#37303A")
local BRONZE_DARK = hex("#4A3220")
local BRONZE = hex("#6A4A2E")
local BRONZE_LIT = hex("#8A6238")
local GLINT = hex("#B48A58")
local THROAT = {
  [""] = { DEEP, VOID, VOID },
  ["_sounding"] = { hex("#3A1A66"), hex("#5B22A8"), hex("#8A3DF0") },
}

local base = app.open(app.params["base"])
local stone = Image(16, 16, ColorMode.RGB)
stone:drawSprite(base, 1)
base:close()

local CX, CY = 7.5, 7.5
-- The throat sits low and to the right, where the horn curves away
local TX, TY = 8.2, 8.4

local function front(state)
  local throat = THROAT[state]
  local img = Image(16, 16, ColorMode.RGB)
  img:drawImage(stone, Point(0, 0))
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - CX, y - CY
      local r = math.sqrt(dx * dx + dy * dy)
      local tx, ty = x - TX, y - TY
      local t = math.sqrt(tx * tx + ty * ty)
      local c = nil
      if r < 7.0 and r >= 6.3 then
        c = RIM_SEAM
      elseif r < 6.3 and r >= 5.4 then
        -- The rim, lit on its upper left
        if dx + dy < -5 then c = BRONZE_LIT
        elseif dx + dy > 4 then c = BRONZE_DARK
        else c = BRONZE end
      elseif r < 5.4 then
        if t < 1.6 then c = throat[3]
        elseif t < 2.7 then c = throat[2]
        elseif t < 3.8 then c = throat[1]
        else
          -- The flare, catching a little light on its upper left
          c = (dx + dy < -3) and FLARE_LIT or FLARE
        end
      end
      if c then img:drawPixel(x, y, c) end
    end
  end
  img:drawPixel(4, 3, GLINT)
  return img
end

local out = app.params["out"]
for state, _ in pairs(THROAT) do
  front(state):saveAs(out .. "/speaking_horn_front" .. state .. ".png")
end
