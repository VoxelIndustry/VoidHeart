-- World Trawler textures: the loose cage blocks, the formed cage's stone, the crown's glint and the anchor's six states.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/trawler_textures.lua
-- Everything starts from voidstone_polished, with thin muted Ravenous Gold inlays and one small violet glint.

local pc = app.pixelColor
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local base = app.params["base"] or "src/main/resources/assets/voidheart/textures/block/voidstone_polished.png"

local function hex(s, a)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), a or 255)
end

local GROOVE     = hex("#261B29")
local GRAIN      = hex("#312C38")
local GOLD_DARK  = hex("#818F24")
local GOLD       = hex("#A5BC10")
local GOLD_GLINT = hex("#CCE817")
local VIOLET_DEEP  = hex("#5B22A8")
local VIOLET       = hex("#8A3DF0")
local VIOLET_LIGHT = hex("#D9C8FF")

local function voidstone()
  local sprite = app.open(base)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

-- The collar's loose block: a gold band laid in a groove, continuing across its neighbours so the eight read as one ring
local function collar()
  local img = voidstone()
  for x = 0, 15 do
    img:drawPixel(x, 10, GROOVE)
    img:drawPixel(x, 11, (x % 5 == 2) and GOLD_DARK or GOLD)
    img:drawPixel(x, 12, GROOVE)
  end
  img:drawPixel(4, 11, GOLD_GLINT)
  img:saveAs(out .. "/block/trawl_collar.png")
end

-- The rib's loose block: one gold inlay running corner to corner, as a rib bends
local function rib()
  local img = voidstone()
  for i = 0, 15 do
    local x, y = i, 15 - i
    img:drawPixel(x, y, (i % 6 == 3) and GOLD_DARK or GOLD)
    if y + 1 <= 15 then img:drawPixel(x, y + 1, GROOVE) end
    if x + 1 <= 15 and y - 1 >= 0 then img:drawPixel(x + 1, y, GROOVE) end
  end
  img:drawPixel(11, 4, GOLD_GLINT)
  img:saveAs(out .. "/block/trawl_rib.png")
end

-- The crown's loose block: a gold square inlay round a small violet glint
local function crown()
  local img = voidstone()
  for i = 3, 12 do
    for _, p in ipairs({ { i, 3 }, { i, 12 }, { 3, i }, { 12, i } }) do
      img:drawPixel(p[1], p[2], GOLD)
    end
  end
  for i = 2, 13 do
    for _, p in ipairs({ { i, 2 }, { i, 13 }, { 2, i }, { 13, i } }) do
      img:drawPixel(p[1], p[2], GROOVE)
    end
  end
  img:drawPixel(3, 3, GOLD_DARK)
  img:drawPixel(12, 12, GOLD_DARK)
  img:drawPixel(9, 3, GOLD_GLINT)
  for y = 6, 9 do
    for x = 6, 9 do
      local edge = x == 6 or x == 9 or y == 6 or y == 9
      img:drawPixel(x, y, edge and GROOVE or VIOLET_DEEP)
    end
  end
  img:drawPixel(7, 7, VIOLET_LIGHT)
  img:drawPixel(8, 8, VIOLET)
  img:saveAs(out .. "/block/trawler_crown.png")
end

-- The formed cage's stone: polished voidstone with a few long strokes of grain, so thin ribs read as carved, not tiled
local function cage()
  local img = voidstone()
  local strokes = { { 2, 1, 6 }, { 6, 9, 14 }, { 11, 2, 7 }, { 14, 10, 15 }, { 9, 0, 3 } }
  for _, s in ipairs(strokes) do
    for y = s[2], s[3] do
      img:drawPixel(s[1], y, GRAIN)
    end
  end
  img:saveAs(out .. "/block/trawl_cage.png")
end

-- The crown's socket glint: violet, lightest where the filament leaves it
local function glint()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, VIOLET)
    end
  end
  for y = 6, 9 do
    for x = 6, 9 do
      local edge = x == 6 or x == 9 or y == 6 or y == 9
      img:drawPixel(x, y, edge and VIOLET or VIOLET_LIGHT)
    end
  end
  img:drawPixel(6, 6, VIOLET_DEEP)
  img:drawPixel(9, 9, VIOLET_DEEP)
  img:saveAs(out .. "/block/trawler_glint.png")
end

-- The anchor: an eye of gold, five rings round its shank lit from the eye down, one more for each depth charged, and a crown of flukes
local ANCHOR = {
  "......####......",
  ".....#G..G#.....",
  ".....#g..g#.....",
  "......#GG#......",
  ".....#1111#.....",
  "......#hS#......",
  ".....#2222#.....",
  "......#hS#......",
  ".....#3333#.....",
  "......#hS#......",
  ".....#4444#.....",
  ".##...#hS#...##.",
  "#AA#.#5555#.#AA#",
  "#aAA##ahSa##AAa#",
  ".#aAAAAAAAAAAa#.",
  "..############..",
}

local SOLID = {
  ["#"] = hex("#130D0E"),
  ["G"] = GOLD,
  ["g"] = GOLD_DARK,
  ["h"] = hex("#57545E"),
  ["S"] = hex("#312C38"),
  ["A"] = hex("#3E3C45"),
  ["a"] = hex("#2D262F"),
}
local RING_DARK_EDGE = hex("#2E2440")
local RING_DARK_CORE = hex("#4A3F5E")
local RING_LIT_EDGE  = hex("#8A6CC8")
local RING_LIT_CORE  = hex("#E6DAFF")

local function anchor(depth)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y = 0, 15 do
    local row = ANCHOR[y + 1]
    for x = 0, 15 do
      local c = row:sub(x + 1, x + 1)
      local ring = tonumber(c)
      if ring then
        local lit = ring <= depth
        local edge = row:sub(x, x) == "#" or row:sub(x + 2, x + 2) == "#"
        if lit then
          img:drawPixel(x, y, edge and RING_LIT_EDGE or RING_LIT_CORE)
        else
          img:drawPixel(x, y, edge and RING_DARK_EDGE or RING_DARK_CORE)
        end
      elseif SOLID[c] then
        img:drawPixel(x, y, SOLID[c])
      end
    end
  end
  img:saveAs(out .. "/item/trawl_anchor_" .. depth .. ".png")
end

-- The needle: inside its bubble a spark circles the anchor toward its site, sixteen turns clockwise from straight ahead at the top
local NEEDLE_RADIUS = 6.5
local function needle(frame)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local turn = frame / 16 * 2 * math.pi
  local x = math.floor(7.5 + NEEDLE_RADIUS * math.sin(turn) - 0.5 + 0.5)
  local y = math.floor(7.5 - NEEDLE_RADIUS * math.cos(turn) - 0.5 + 0.5)
  x = math.max(0, math.min(14, x))
  y = math.max(0, math.min(14, y))
  img:drawPixel(x, y, RING_LIT_CORE)
  img:drawPixel(x + 1, y, RING_LIT_CORE)
  img:drawPixel(x, y + 1, RING_LIT_EDGE)
  img:drawPixel(x + 1, y + 1, RING_LIT_EDGE)
  img:saveAs(string.format("%s/item/trawl_anchor_needle_%02d.png", out, frame))
end

collar()
rib()
crown()
cage()
glint()
for depth = 0, 5 do
  anchor(depth)
end
for frame = 0, 15 do
  needle(frame)
end
print("trawler textures written to " .. out)
