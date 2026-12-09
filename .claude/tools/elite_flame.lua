-- Draws the flame an elite carries over its brow, one per dungeon mob family, from the Dullahan's funerary fireball:
-- every frame keeps its shape and each of its seven shades, darkest heart to whitest core, takes the family's own.
-- Run from the repository root after changing the fireball or a ramp:
--   Aseprite.exe -b --script .claude/tools/elite_flame.lua
local root = "src/main/resources/assets/voidheart/textures/block/"
local pc = app.pixelColor

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

-- The fireball's shades, darkest first
local SOURCE = { "#0C1408", "#14240C", "#2E7A12", "#4FB81E", "#7EE83A", "#C8FF70", "#EDFFC0" }

local RAMPS = {
  -- Skeletons, ghouls and wraiths: the void's violet
  generic = { "#0E0814", "#1C1028", "#4A2478", "#7A3CC0", "#A466E8", "#D2A8FF", "#F2E4FF" },
  -- Crabs and barnacles: raw, infected crimson
  pest = { "#140406", "#2A080C", "#7A1420", "#C02434", "#E84858", "#FF9AA0", "#FFE4E4" },
  -- The Fallen: a tarnished gold
  fallen = { "#120E06", "#261E0C", "#6E5418", "#B08A2A", "#DDB848", "#FFE690", "#FFF8DC" },
  -- Eyes of the depths: a cold cyan
  eye = { "#04100E", "#0A201E", "#125A60", "#1E94A0", "#3CCCD8", "#94F2FF", "#E2FDFF" },
  -- The Grand Theatre's marionettes: the orange of its footlights
  marionette = { "#140804", "#2A1006", "#7A2E0C", "#C24E14", "#F07A28", "#FFB870", "#FFEEDC" },
  -- The Palace's sentinels: the blue faience of their trim
  sentinel = { "#04081A", "#0A1230", "#1A3478", "#2A56B8", "#4C86EC", "#9CC4FF", "#E6F0FF" },
}

local sprite = app.open(root .. "funerary_fireball.png")
local base = Image(sprite.width, sprite.height, ColorMode.RGB)
base:drawSprite(sprite, 1)
sprite:close()

for family, ramp in pairs(RAMPS) do
  local map = {}
  for i, s in ipairs(SOURCE) do map[hex(s)] = hex(ramp[i]) end

  local img = base:clone()
  for px in img:pixels() do
    local v = px()
    if pc.rgbaA(v) > 0 then
      local to = map[pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), 255)]
      if to == nil then error("Unknown fireball shade at " .. px.x .. "," .. px.y) end
      px(to)
    end
  end

  local name = "elite_flame_" .. family
  img:saveAs(root .. name .. ".png")
  local meta = io.open(root .. name .. ".png.mcmeta", "w")
  meta:write('{\n  "animation": {\n    "frametime": 2\n  }\n}\n')
  meta:close()
  print(name .. " " .. img.width .. "x" .. img.height)
end
