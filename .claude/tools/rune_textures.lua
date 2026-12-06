-- Draws the rune system's block and item textures: the Graving Table, the three slates, Graving Ink and the Rune Staff.
-- Run from the repository root:
-- "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/rune_textures.lua
local pc = app.pixelColor
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local textures = "src/main/resources/assets/voidheart/textures"

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end

local OUTLINE = hex("#130D0E")
local DEEP    = hex("#1B1017")
local DARK    = hex("#261B29")
local STONE   = { hex("#2D262F"), hex("#312C38"), hex("#37303A"), hex("#3B353E"), hex("#3E3C45"), hex("#45464B") }
local LEY     = { hex("#145037"), hex("#277D63"), hex("#36C5B0"), hex("#6BDBC0"), hex("#73D1DF") }
local AMBER   = { hex("#A63C1C"), hex("#F28313"), hex("#FFB433"), hex("#FFE173") }
local DEEPV   = { hex("#5B22A8"), hex("#8A3DF0") }

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function blank()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function rect(img, x0, y0, x1, y1, color)
  for y = y0, y1 do
    for x = x0, x1 do
      img:drawPixel(x, y, color)
    end
  end
end

-- The top: polished voidstone with a sunken slate graved with a faint 3x3 grid, a thin ley inlay round it and one glint
local top = load(textures .. "/block/voidstone_polished.png")
rect(top, 3, 3, 12, 12, OUTLINE)
rect(top, 4, 4, 11, 11, DEEP)
for i = 0, 7 do
  if i ~= 2 and i ~= 5 then
    top:drawPixel(4 + i, 6, DARK)
    top:drawPixel(4 + i, 9, DARK)
    top:drawPixel(6, 4 + i, DARK)
    top:drawPixel(9, 4 + i, DARK)
  end
end
for i = 2, 13 do
  if i ~= 7 and i ~= 8 then
    top:drawPixel(i, 1, LEY[1])
    top:drawPixel(i, 14, LEY[1])
    top:drawPixel(1, i, LEY[1])
    top:drawPixel(14, i, LEY[1])
  end
end
top:drawPixel(7, 7, LEY[3])
top:drawPixel(8, 8, LEY[2])
top:drawPixel(8, 7, LEY[2])
top:drawPixel(13, 2, LEY[4])
top:saveAs(out .. "/block/graving_table_top.png")

-- The side: voidstone bricks under a thin ley inlay just below the top, with a glint
local side = load(textures .. "/block/voidstone_bricks.png")
for x = 0, 15 do
  side:drawPixel(x, 1, OUTLINE)
  side:drawPixel(x, 2, (x == 11) and LEY[4] or LEY[1])
end
side:saveAs(out .. "/block/graving_table_side.png")

-- A slate: a dark stone tablet with ley strokes graved in it and memoriam at its corners
local function slate(x0, y0, x1, y1, strokes, corner, name)
  local img = blank()
  rect(img, x0, y0, x1, y1, OUTLINE)
  rect(img, x0 + 1, y0 + 1, x1 - 1, y1 - 1, STONE[3])
  for x = x0 + 1, x1 - 1 do
    img:drawPixel(x, y0 + 1, STONE[5])
    img:drawPixel(x, y1 - 1, STONE[1])
  end
  for y = y0 + 2, y1 - 2 do
    img:drawPixel(x1 - 1, y, STONE[2])
  end
  for _, s in ipairs(strokes) do
    img:drawPixel(s[1], s[2], LEY[s[3] or 3])
  end
  for _, c in ipairs(corner) do
    img:drawPixel(c[1], c[2], c[3])
  end
  img:saveAs(out .. "/item/" .. name .. ".png")
end

slate(4, 3, 11, 12,
  { { 6, 6 }, { 7, 6, 4 }, { 7, 7 }, { 9, 8 }, { 9, 9, 2 }, { 6, 9, 2 } },
  { { 5, 4, AMBER[3] }, { 10, 11, AMBER[2] } }, "lesser_slate")
slate(3, 2, 12, 13,
  { { 5, 5 }, { 6, 5, 4 }, { 6, 6 }, { 9, 5, 2 }, { 9, 6 }, { 10, 7, 2 }, { 5, 9, 2 }, { 6, 10 }, { 7, 10, 4 }, { 10, 10 } },
  { { 4, 3, AMBER[3] }, { 11, 3, AMBER[2] }, { 4, 12, AMBER[2] }, { 11, 12, AMBER[4] } }, "greater_slate")
slate(2, 1, 13, 14,
  { { 4, 4 }, { 5, 4, 4 }, { 5, 5 }, { 8, 4, 2 }, { 8, 5 }, { 9, 6, 2 }, { 11, 5 }, { 4, 8, 2 }, { 5, 9 }, { 7, 8, 4 }, { 8, 9 },
    { 11, 9, 2 }, { 4, 12 }, { 6, 11, 2 }, { 9, 12 }, { 10, 11, 4 } },
  { { 3, 2, AMBER[4] }, { 12, 2, AMBER[3] }, { 3, 13, AMBER[3] }, { 12, 13, AMBER[4] }, { 7, 2, DEEPV[2] }, { 8, 13, DEEPV[1] } }, "supreme_slate")

-- Graving Ink: the Wraith Ink bottle, its violet turned to ley teal
local ink = load(textures .. "/item/wraith_ink.png")
for px in ink:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then
    if v == hex("#5B22A8") then px(LEY[2])
    elseif v == hex("#8A3DF0") then px(LEY[3])
    elseif v == hex("#34142E") then px(hex("#14302B"))
    elseif v == hex("#1E1128") then px(hex("#0E2220"))
    end
  end
end
ink:saveAs(out .. "/item/graving_ink.png")

-- The Rune Staff: a dark rod rising to a small slate head with a memoriam core and one ley stroke
local staff = blank()
for i = 0, 7 do
  local x, y = 2 + i, 13 - i
  staff:drawPixel(x, y, (i % 3 == 1) and STONE[5] or STONE[3])
  staff:drawPixel(x - 1, y, OUTLINE)
  staff:drawPixel(x, y + 1, OUTLINE)
end
staff:drawPixel(2, 14, OUTLINE)
rect(staff, 9, 2, 14, 7, OUTLINE)
rect(staff, 10, 3, 13, 6, STONE[3])
for x = 10, 13 do staff:drawPixel(x, 3, STONE[5]) end
staff:drawPixel(11, 4, LEY[3])
staff:drawPixel(12, 4, LEY[4])
staff:drawPixel(12, 5, LEY[2])
staff:drawPixel(10, 6, AMBER[3])
staff:drawPixel(9, 7, AMBER[2])
staff:saveAs(out .. "/item/rune_staff.png")
