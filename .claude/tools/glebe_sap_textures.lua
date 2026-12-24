-- Recolours Glebe Sap for each temper it keeps and Rooting Oil into the other two oils brewed from it, and draws the Barbed effect's icon.
--   Aseprite.exe -b --script .claude/tools/glebe_sap_textures.lua
local OUT = "src/main/resources/assets/voidheart/textures/"
local pc = app.pixelColor
local function hex(v) return pc.rgba(v >> 16, (v >> 8) & 255, v & 255, 255) end

local function load(path)
  local sprite = app.open(OUT .. path)
  local image = Image(sprite.width, sprite.height, ColorMode.RGB)
  image:drawSprite(sprite, 1)
  sprite:close()
  return image
end

-- Swaps the liquid's colours, then lays marks on it: x, y, colour
local function recolour(from, to, colours, marks)
  local image = load(from)
  for pixel in image:pixels() do
    for old, new in pairs(colours) do
      if pixel() == hex(old) then pixel(hex(new)) break end
    end
  end
  for _, mark in ipairs(marks or {}) do image:drawPixel(mark[1], mark[2], hex(mark[3])) end
  image:saveAs(OUT .. to)
end

local function sap(temper, light, main, dark, glint, marks)
  recolour("item/glebe_sap.png", "item/glebe_sap_" .. temper .. ".png", { [0xEBC258] = light, [0xCC962E] = main, [0x8A5A18] = dark, [0xFFF2BE] = glint }, marks)
end
-- An ochre strand hanging in it, thorns afloat, a pale bloom settled on top, a warm drop, a split like a mouth
sap("snaring", 0x7E5A32, 0x5E4022, 0x3C2814, 0xD9A24A, { { 7, 7, 0xD9A24A }, { 8, 8, 0xD9A24A }, { 8, 9, 0xB07A30 }, { 9, 10, 0xD9A24A }, { 8, 11, 0xB07A30 } })
sap("thorned", 0xE0D0B8, 0xBFA88E, 0x857060, 0xF6EEDD, { { 6, 9, 0x5E4A40 }, { 7, 8, 0x5E4A40 }, { 10, 10, 0x5E4A40 }, { 11, 9, 0x5E4A40 }, { 8, 11, 0x5E4A40 } })
sap("soporific", 0xAEB7EC, 0x8791CE, 0x5661A0, 0xE4E8FF, { { 6, 7, 0xC6CEF6 }, { 7, 7, 0xC6CEF6 }, { 8, 7, 0xC6CEF6 }, { 10, 7, 0xC6CEF6 }, { 11, 7, 0xC6CEF6 } })
sap("nourishing", 0xF0B4C0, 0xD98A9C, 0xA85C74, 0xFFE8DC, { { 8, 9, 0xF0B4C0 }, { 9, 9, 0xF0B4C0 }, { 8, 10, 0xF0B4C0 } })
sap("hungry", 0xC9505F, 0x9E3347, 0x651C30, 0xF2C8A8, { { 7, 9, 0xF2E4D4 }, { 8, 9, 0x3A0E1C }, { 9, 9, 0xF2E4D4 }, { 10, 9, 0x3A0E1C }, { 7, 10, 0x3A0E1C }, { 8, 10, 0xF2E4D4 }, { 9, 10, 0x3A0E1C }, { 10, 10, 0xF2E4D4 } })

local function oil(name, light, main, shade, dark, glint, marks, skinMarks)
  local colours = { [0xC9D48A] = light, [0x8FA34A] = main, [0x6B7D34] = shade, [0x3F4A22] = dark, [0xEEF2C8] = glint }
  recolour("item/rooting_oil.png", "item/" .. name .. ".png", colours, marks)
  recolour("item/flask/rooting_oil.png", "item/flask/" .. name .. ".png", colours, skinMarks)
end
oil("barbed_oil", 0xEBDCC4, 0xC8A98A, 0x93735A, 0x573F35, 0xFBF4E6, { { 7, 9, 0x573F35 }, { 8, 10, 0x573F35 }, { 6, 12, 0x573F35 }, { 9, 8, 0x573F35 } },
  { { 4, 3, 0x573F35 }, { 5, 4, 0x573F35 }, { 7, 2, 0x573F35 }, { 8, 5, 0x573F35 } })
oil("lulling_oil", 0xD3CDF3, 0xA79FDC, 0x7268AE, 0x433B73, 0xF0EDFF)

-- One hooked thorn, blood gathering at its point
local COLOURS = { o = 0x1B1017, p = 0xFBF4E6, l = 0xEBDCC4, m = 0xC8A98A, d = 0x93735A, k = 0x5E4A40, r = 0xB8313F, s = 0x7A1C2C, h = 0xE0606A }
local ROWS = {
  "..................",
  ".ooooo............",
  "okkkddooo.........",
  "okddmmlppoo.......",
  "okddmmmllppo......",
  ".okddmmmmllpo.....",
  ".okkddmmmmllpo....",
  "..okkdddmmmllpo...",
  "...ookkddmmmllo...",
  ".....ookkddmmlpo..",
  ".......oookdmmlo..",
  "..........okdmlo..",
  "...........okdlo..",
  "...........okrho..",
  "...........orrhro.",
  "...........osrrro.",
  "............osso..",
  ".............oo...",
}
local icon = Image(18, 18, ColorMode.RGB)
for y, row in ipairs(ROWS) do
  assert(#row == 18, "row " .. y)
  for x = 1, 18 do
    local colour = COLOURS[row:sub(x, x)]
    if colour then icon:drawPixel(x - 1, y - 1, hex(colour)) end
  end
end
icon:saveAs(OUT .. "gui/sprites/mob_effect/barbed.png")
