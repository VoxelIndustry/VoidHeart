-- Draws what the Kernacian Atelier gives and how it shuts: the Portolan and the leaf from the study's diary as item sprites, and the
-- brass grille that drops along the balcony at lockdown as a bars block. Every pixel is fully clear or fully drawn, so the grille renders
-- cut out and the sprites keep their edges.
--
-- Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/atelier_rewards.lua"

local pc = app.pixelColor
local ROOT = app.params["out"] or "src/main/resources/assets/voidheart/textures"

local function hex(h)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
end

local BRASS_DARK, BRASS, BRASS_LIGHT, BRASS_GLINT = hex("52391A"), hex("926C30"), hex("CEA854"), hex("ECD088")
local VELLUM_DARK, VELLUM, VELLUM_LIGHT = hex("A89B78"), hex("CBBD97"), hex("E3D8B5")
local INK, INK_FAINT = hex("3A2414"), hex("7A5A3A")
local VIOLET, VIOLET_LIGHT = hex("8A3DF0"), hex("D9C8FF")
local OUTLINE = hex("1A1110")

local function blank()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function rect(img, x0, y0, x1, y1, color)
  for y = y0, y1 do
    for x = x0, x1 do img:drawPixel(x, y, color) end
  end
end

-- The Portolan: a round brass case with a chart of coastlines under glass, a meridian ring standing over it, a violet point where the route ends
do
  local img = blank()
  for y = 0, 15 do
    for x = 0, 15 do
      local d = math.sqrt((x - 7.5) ^ 2 + (y - 8) ^ 2)
      if d <= 7.2 then img:drawPixel(x, y, OUTLINE) end
      if d <= 6.3 then img:drawPixel(x, y, y < 7 and BRASS_LIGHT or BRASS) end
      if d <= 4.8 then img:drawPixel(x, y, VELLUM) end
    end
  end
  for _, p in ipairs({ { 4, 9 }, { 5, 8 }, { 6, 9 }, { 7, 10 }, { 8, 9 }, { 9, 8 }, { 10, 7 }, { 5, 6 }, { 6, 6 } }) do img:drawPixel(p[1], p[2], INK_FAINT) end
  -- The meridian ring, a narrow upright ellipse through the middle
  for y = 1, 15 do
    local half = math.floor(2.2 * math.sqrt(math.max(0, 1 - ((y - 8) / 7.2) ^ 2)) + 0.5)
    img:drawPixel(8 - half, y, BRASS_DARK)
    img:drawPixel(8 + half, y, BRASS_GLINT)
  end
  img:drawPixel(10, 6, VIOLET)
  img:drawPixel(10, 5, VIOLET_LIGHT)
  img:drawPixel(4, 3, BRASS_GLINT)
  img:saveAs(ROOT .. "/item/portolan.png")
end

-- A leaf torn from the diary: written close in ink, its left edge ragged where it came out of the binding
do
  local img = blank()
  rect(img, 3, 1, 13, 14, VELLUM)
  for y = 1, 14 do
    img:drawPixel(13, y, VELLUM_DARK)
    if y % 3 ~= 0 then img:drawPixel(3, y, VELLUM_DARK) else img:drawPixel(3, y, pc.rgba(0, 0, 0, 0)) end
  end
  rect(img, 4, 1, 12, 1, VELLUM_LIGHT)
  rect(img, 3, 14, 13, 14, VELLUM_DARK)
  for _, row in ipairs({ 3, 5, 7, 9, 11 }) do
    local stop = row == 11 and 8 or 11
    for x = 5, stop do
      if (x + row) % 4 ~= 0 then img:drawPixel(x, row, INK) end
    end
  end
  img:drawPixel(11, 12, INK)
  img:drawPixel(10, 12, INK_FAINT)
  img:saveAs(ROOT .. "/item/study_leaf.png")
end

-- The grille: brass bars and two rails, dark along one side of each so they read against the hall
do
  local img = blank()
  for _, x in ipairs({ 1, 7, 13 }) do
    rect(img, x, 0, x + 1, 15, BRASS)
    rect(img, x, 0, x, 15, BRASS_LIGHT)
  end
  for _, y in ipairs({ 2, 13 }) do
    rect(img, 0, y, 15, y, BRASS_DARK)
    for x = 0, 15, 6 do img:drawPixel(x, y, BRASS_GLINT) end
  end
  img:saveAs(ROOT .. "/block/atelier_grille.png")
end
