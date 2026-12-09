-- World Trawler textures: the loose cage blocks, the formed cage's stone, the crown's glint, the anchor's six states, a harvest's thread and kernel,
-- the seam a hauled bubble's blocks show before they go and the grain of a harvest's globe.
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

-- A harvest's World Thread: a spool of the torn world's dark thread between voidstone flanges, its loose end trailing to a violet glint
local THREAD = {
  "................",
  "..############..",
  "..#aAAAAAAAAa#..",
  "..############..",
  "...#lttttttd#...",
  "...#ldddddda#...",
  "...#lttttttd#...",
  "...#ldddddda#...",
  "...#lttttttd#...",
  "...#ldddddda#...",
  "...#lttttttdt...",
  "..###########d..",
  "..#aAAAAAAAa#.t.",
  "..###########.d.",
  "...............v",
  "...............V",
}

-- A harvest's World Kernel: what was left of a world, a dark seed split down its middle on a violet core and bound by a band of its thread
local KERNEL = {
  "................",
  ".......##.......",
  "......#Aa#......",
  ".....#AAta#.....",
  "....#AAAtaa#....",
  "....#AAAvaa#....",
  "...#AAAAvVaa#...",
  "...#ttttvVttt#..",
  "...#ddddvVddd#..",
  "...#AAAAvVaa#...",
  "...#aAAAvaaa#...",
  "....#aAAtaa#....",
  "....#aAAtaa#....",
  ".....#aAta#.....",
  "......####......",
  "................",
}

local ITEM_SOLID = {
  ["#"] = hex("#130D0E"),
  ["d"] = hex("#261B29"),
  ["t"] = hex("#3B353E"),
  ["l"] = hex("#57545E"),
  ["A"] = hex("#3E3C45"),
  ["a"] = hex("#2D262F"),
  ["v"] = VIOLET,
  ["V"] = VIOLET_LIGHT,
}

local function pixels(map, name)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y = 0, 15 do
    local row = map[y + 1]
    for x = 0, 15 do
      local c = ITEM_SOLID[row:sub(x + 1, x + 1)]
      if c then
        img:drawPixel(x, y, c)
      end
    end
  end
  img:saveAs(out .. "/item/" .. name .. ".png")
end

-- The seam a hauled bubble's block shows before it goes: four frames of a ragged split opening across the face, drawn over blocks by multiplying,
-- so only its dark pixels show. It runs in whole-pixel steps, never a smooth curve.
local SEAM_PATH = { 8, 8, 7, 7, 7, 8, 8, 8, 9, 9, 8, 8, 7, 7, 8, 8 }
local SEAM_BRANCH = { { 10, 9 }, { 10, 10 }, { 11, 11 }, { 11, 12 }, { 12, 13 } }
local SEAM_DARK = hex("#1A141C")
local SEAM_CORE = hex("#08060A")
local function seam()
  local img = Image(16, 64, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local reach = { 2, 5, 8, 8 }
  for frame = 0, 3 do
    local top = frame * 16
    for x = 0, 15 do
      if math.abs(x - 7.5) <= reach[frame + 1] then
        local y = SEAM_PATH[x + 1]
        img:drawPixel(x, top + y, frame >= 2 and SEAM_CORE or SEAM_DARK)
        if frame == 3 and math.abs(x - 7.5) < 4 then
          img:drawPixel(x, top + y + 1, SEAM_DARK)
        end
      end
    end
    if frame >= 2 then
      for i, p in ipairs(SEAM_BRANCH) do
        if frame == 3 or i <= 2 then
          img:drawPixel(p[1], top + p[2], SEAM_DARK)
        end
      end
    end
  end
  img:saveAs(out .. "/misc/haul_seam.png")
end

-- The grain of a harvest's globe: pale greys in whole pixels, tinted by the bubble's colour, one texel to each pixel cube of the globe
local GLOBE_SHADES = { hex("#FFFFFF"), hex("#F2F2F2"), hex("#E4E4E4"), hex("#E4E4E4"), hex("#D2D2D2") }
local function globe()
  local img = Image(16, 16, ColorMode.RGB)
  local seed = 7
  for y = 0, 15 do
    for x = 0, 15 do
      seed = (seed * 1103515245 + 12345) % 2147483648
      local shade = GLOBE_SHADES[(seed // 65536) % #GLOBE_SHADES + 1]
      img:drawPixel(x, y, shade)
    end
  end
  img:saveAs(out .. "/misc/haul_globe.png")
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
pixels(THREAD, "world_thread")
pixels(KERNEL, "world_kernel")
seam()
globe()
print("trawler textures written to " .. out)
