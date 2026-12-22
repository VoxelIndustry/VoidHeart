-- Lays the 3D flask skins of the bottles that share their looks with others: each is a skin already drawn, recoloured to its own item icon.
-- Run: Aseprite -b --script-param "dir=src/main/resources/assets/voidheart/textures/item/flask" --script .claude/tools/flask_skins.lua
local dir = app.params["dir"]
local pc = app.pixelColor

local function hex(text)
  return pc.rgba(tonumber(text:sub(2, 3), 16), tonumber(text:sub(4, 5), 16), tonumber(text:sub(6, 7), 16), 255)
end

-- What each source skin's colours stand for, so that a new skin only names its own
local OIL = { main = "#FF8A3D", mid = "#C94A2A", dark = "#7A302F", light = "#FFE08A", glint = "#FFF3D0", glass = "#A9C6CF", shine = "#DDEFF3", cork = "#5A3A22", corktop = "#8A5E36" }
local ELIXIR = { main = "#5C1621", mid = "#34101A", dark = "#1E0A10", light = "#A8283A", glint = "#FFFFFF", glass = "#A9C6CF", shine = "#DDEFF3", cork = "#261B29", corktop = "#45464B" }

local function recolour(source, from, to, name, flecks)
  local sprite = app.open(dir .. "/" .. source .. ".png")
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  local map = {}
  for part, colour in pairs(from) do map[hex(colour)] = hex(to[part] or colour) end
  for px in img:pixels() do
    local swapped = map[px()]
    if swapped == nil then error(source .. " holds a colour no part names") end
    px(swapped)
  end
  for _, fleck in ipairs(flecks or {}) do img:drawPixel(fleck[1], fleck[2], hex(fleck[3])) end
  img:saveAs(dir .. "/" .. name .. ".png")
end

recolour("searing_oil", OIL, { main = "#1A0B10", mid = "#10070A", dark = "#0B0608", light = "#3A121B", glint = "#6E3A46" }, "black_blood")
recolour("clotting_draught", ELIXIR, { main = "#5E0E1E", mid = "#420816", dark = "#28040C", light = "#9A3444", glint = "#C8707A" }, "quickened_blood")
recolour("clotting_draught", ELIXIR, { main = "#D2A232", mid = "#A07420", dark = "#6E4C12", light = "#F6DE8A", glint = "#FFF6D2" }, "ichor")

-- The saps' thicker glass, the violet one with a gold bead at its surface, the sour one curdled with pale flecks
local SAP_GLASS = { glass = "#BFD4DE", shine = "#E2EEF2", cork = "#7D5934", corktop = "#8A5E36" }
local function sap(colours, name, flecks)
  for part, colour in pairs(SAP_GLASS) do colours[part] = colour end
  recolour("searing_oil", OIL, colours, name, flecks)
end
sap({ main = "#5A3663", mid = "#3E2446", dark = "#3E2446", light = "#7A4E82", glint = "#E2EEF2" }, "glebe_sap", { { 5, 1, "#E6C27A" }, { 13, 13, "#E6C27A" } })
sap({ main = "#5E6A28", mid = "#3A3F1A", dark = "#3A3F1A", light = "#8C9A44", glint = "#E2EEF2" }, "sour_sap",
    { { 5, 1, "#D8E27A" }, { 3, 5, "#B8C46A" }, { 6, 3, "#B8C46A" }, { 5, 7, "#8C9A44" }, { 12, 14, "#8C9A44" } })

-- Glebe Sap keeping a temper, in its icon's colours and with its icon's mark on every side: a strand, thorns, a pale bloom, a warm drop, a split like a mouth
local function tempered(temper, light, main, dark, glint, flecks)
  local marks = { { 5, 1, glint }, { 13, 13, glint } }
  for _, fleck in ipairs(flecks) do marks[#marks + 1] = fleck end
  sap({ main = main, mid = dark, dark = dark, light = light, glint = "#E2EEF2" }, "glebe_sap_" .. temper, marks)
end
tempered("snaring", "#AE8C54", "#8A6A3A", "#5C4424", "#E8D69A", { { 3, 2, "#5C4424" }, { 4, 3, "#5C4424" }, { 4, 4, "#5C4424" }, { 5, 5, "#5C4424" }, { 6, 6, "#5C4424" } })
tempered("thorned", "#E0D0B8", "#BFA88E", "#857060", "#F6EEDD", { { 3, 4, "#5E4A40" }, { 4, 3, "#5E4A40" }, { 6, 5, "#5E4A40" }, { 7, 4, "#5E4A40" }, { 4, 6, "#5E4A40" } })
tempered("soporific", "#AEB7EC", "#8791CE", "#5661A0", "#E4E8FF", { { 2, 2, "#C6CEF6" }, { 3, 2, "#C6CEF6" }, { 4, 2, "#C6CEF6" }, { 6, 2, "#C6CEF6" }, { 7, 2, "#C6CEF6" }, { 6, 3, "#C6CEF6" } })
tempered("nourishing", "#F0B4C0", "#D98A9C", "#A85C74", "#FFE8DC", { { 4, 4, "#F0B4C0" }, { 5, 4, "#F0B4C0" }, { 4, 5, "#F0B4C0" } })
tempered("hungry", "#C9505F", "#9E3347", "#651C30", "#F2C8A8", { { 3, 4, "#F2E4D4" }, { 4, 4, "#3A0E1C" }, { 5, 4, "#F2E4D4" }, { 6, 4, "#3A0E1C" }, { 3, 5, "#3A0E1C" }, { 4, 5, "#F2E4D4" }, { 5, 5, "#3A0E1C" }, { 6, 5, "#F2E4D4" } })

recolour("insight_elixir", { main = "#8A3DF0", mid = "#5B22A8", dark = "#44197E", light = "#D9C8FF", glint = "#FFFFFF", glass = "#A9C6CF", shine = "#DDEFF3", cork = "#261B29", corktop = "#45464B" },
         { main = "#BFA9E8", mid = "#8F78B8", dark = "#44346E", light = "#E9DDFF" }, "contravoid_ampoule")
