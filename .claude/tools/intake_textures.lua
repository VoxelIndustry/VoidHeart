-- Draws the Daedalus cistern's intake in the bulkheads' muted oxidized copper on polished voidstone:
--   cistern_intake_top{,_stir,_draw}: a round grate set in the stone, a hub, a ring and a rim held by four spokes, its slots dark at rest, lit
--     faintly teal from below as it stirs and brighter toward the hub as it draws;
--   cistern_intake_side: the block's hidden sides, stone under a thin copper lip where the grate is set.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/intake_textures.lua
local pc = app.pixelColor
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local RIM = hex("#261B29")
local DEEP = hex("#1B1017")
local VOID = hex("#130D0E")
local LIGHT = hex("#3E3C45")
local SHADE = hex("#312C38")
local CU_DARK = hex("#2F4943")
local CU = hex("#3A5850")
local CU_LIGHT = hex("#557A6C")
local CU_GLINT = hex("#8CC7AE")
-- What shows through the slots, from the outer slots in to the hub, by phase
local GLOW = {
  [""] = { VOID, VOID, DEEP },
  ["_stir"] = { VOID, hex("#10241E"), hex("#145037") },
  ["_draw"] = { hex("#145037"), hex("#277D63"), hex("#36C5B0") },
}

-- The polished block's palette without its bevel, as the bulkheads have it, so the grate sits in the floor rather than on it
local TONES = { SHADE, LIGHT, SHADE, hex("#37303A"), SHADE, hex("#2D262F"), hex("#37303A"), SHADE }
local function stone(x, y)
  local h = (x * 73 + y * 151 + x * y * 7) % 97
  return TONES[(h % #TONES) + 1]
end

local CX, CY = 7.5, 7.5

-- The grate's parts by distance from its middle: a stone hub, inner slots, a stone ring, outer slots, a thin copper rim, then the stone it is set
-- in. Four thin diagonal bars carry the ring and hub across the slots.
local function part(x, y)
  local dx, dy = x - CX, y - CY
  local r = math.sqrt(dx * dx + dy * dy)
  local bar = math.abs(math.abs(dx) - math.abs(dy)) < 0.8
  if r < 1.6 then return "hub" end
  if r < 3.0 then return bar and "bar" or "slot_in" end
  if r < 4.0 then return "ring" end
  if r < 5.6 then return bar and "bar" or "slot_out" end
  if r < 6.5 then return "lip" end
  if r < 7.3 then return "rim" end
  return "stone"
end

local DARK_STONE = hex("#2D262F")
local MID_STONE = hex("#37303A")

local function top(phase)
  local glow = GLOW[phase]
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local p = part(x, y)
      local dx, dy = x - CX, y - CY
      local c
      if p == "stone" then
        c = stone(x, y)
      elseif p == "rim" then
        -- A thin copper ring, catching the light on its upper left
        c = dx + dy < -4 and CU or CU_DARK
      elseif p == "lip" then
        c = RIM
      elseif p == "ring" or p == "hub" then
        c = dx + dy < 0 and MID_STONE or DARK_STONE
      elseif p == "bar" then
        c = DARK_STONE
      elseif p == "slot_in" then
        c = glow[2]
      else
        c = glow[1]
      end
      img:drawPixel(x, y, c)
    end
  end
  -- The hub's bolt, the one glint
  img:drawPixel(7, 7, CU_LIGHT)
  img:drawPixel(8, 8, CU_DARK)
  -- Where the slots run deepest, under the hub's edge
  for _, at in ipairs({ { 7, 5 }, { 10, 7 }, { 8, 10 }, { 5, 8 } }) do
    if part(at[1], at[2]) == "slot_in" then img:drawPixel(at[1], at[2], glow[3]) end
  end
  return img
end

local function side()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do img:drawPixel(x, y, stone(x, y)) end
  end
  for x = 0, 15 do
    img:drawPixel(x, 0, x % 8 == 3 and CU or CU_DARK)
    img:drawPixel(x, 1, RIM)
  end
  return img
end

local out = app.params["out"]
for phase, _ in pairs(GLOW) do
  top(phase):saveAs(out .. "/cistern_intake_top" .. phase .. ".png")
end
side():saveAs(out .. "/cistern_intake_side.png")
