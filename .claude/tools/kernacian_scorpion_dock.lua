-- Draws the Scorpion Dock's plate as one picture of 48 by 48, its front to the north, cut into nine tiles and nine of what glows on it, its side, and the
-- icon of the folded scorpion. Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/kernacian_scorpion_dock.lua"

local pc = app.pixelColor
local ROOT = app.params["out"] or "src/main/resources/assets/voidheart/textures"

local function hex(h, a) return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255) end
local function ramp(list) local r = {} for i, h in ipairs(list) do r[i] = hex(h) end return r end
local function pick(c, t) return c[math.max(1, math.min(#c, t))] end

local state = 20261228
local function random(n) state = (state * 1103515245 + 12345) % 2147483648 return (state // 65536) % n end

local STONE = ramp({ "1F1622", "261B29", "2D262F", "312C38", "37303A", "3B353E", "3E3C45", "45464B" })
local BRONZE = ramp({ "3A2718", "4A3220", "6A4A2E", "8A6238", "B48A58" })
local PEWTER = ramp({ "3E444B", "4A5058", "5C636B", "6F767E", "838A92", "959CA4", "A4ABB2", "B2B9C0", "C0C6CC" })
local BRASS = ramp({ "3E2C14", "664820", "926C30", "BC9444", "DEBC68" })
local GLOW = { hex("8A3DF0"), hex("C49CFF"), hex("F0E8FF") }

local SIZE = 48
local top = Image(SIZE, SIZE, ColorMode.RGB)
local glow = Image(SIZE, SIZE, ColorMode.RGB)
glow:clear(pc.rgba(0, 0, 0, 0))
local function put(x, y, c) top:drawPixel(x, y, c) end

-- Polished voidstone, in slabs that don't fall on the blocks' own edges
for y = 0, SIZE - 1 do
  for x = 0, SIZE - 1 do
    local roll = random(100)
    put(x, y, pick(STONE, 5 + (roll < 22 and -1 or roll > 82 and 1 or 0)))
  end
end
-- Its rim
for i = 0, SIZE - 1 do
  for _, p in ipairs({ { i, 0 }, { 0, i } }) do put(p[1], p[2], pick(STONE, 8)) end
  for _, p in ipairs({ { i, SIZE - 1 }, { SIZE - 1, i } }) do put(p[1], p[2], pick(STONE, 2)) end
end

local MIDDLE = 23.5
local function polar(x, y) return math.sqrt((x - MIDDLE) ^ 2 + (y - MIDDLE) ^ 2), math.atan(x - MIDDLE, MIDDLE - y) end

for y = 0, SIZE - 1 do
  for x = 0, SIZE - 1 do
    local far, round = polar(x, y)
    -- The channel its void energy runs round in, dark between two thin lips of bronze
    if far >= 18.5 and far < 19.5 or far >= 15.5 and far < 16.5 then
      put(x, y, pick(BRONZE, random(6) == 0 and 2 or y < MIDDLE and 4 or 3))
    elseif far >= 16.5 and far < 18.5 then
      put(x, y, pick(STONE, 1 + random(2)))
      if far >= 17 and far < 18.2 and math.abs(round) > 0.16 then glow:drawPixel(x, y, GLOW[random(5) == 0 and 2 or 1]) end
    end
    -- The socket its belly rests on
    if far < 6.5 then
      put(x, y, far >= 5.5 and pick(BRONZE, y < MIDDLE and 5 or 3) or far >= 4 and pick(STONE, 2) or pick(STONE, 1))
      if far < 4 then glow:drawPixel(x, y, GLOW[far < 1.6 and 3 or far < 3 and 2 or 1]) end
    end
  end
end

-- Four runs from the socket out to the ring, and the rests its feet come down on beyond it
local function run(dx, dy)
  for i = 7, 15 do
    for side = 0, 1 do
      local x, y = math.floor(MIDDLE + dx * i + (dx == 0 and side or 0) + (dx < 0 and 1 or 0)), math.floor(MIDDLE + dy * i + (dy == 0 and side or 0) + (dy < 0 and 1 or 0))
      put(x, y, pick(STONE, 1 + side))
      if side == 0 then glow:drawPixel(x, y, GLOW[1]) end
    end
  end
end
run(1, 0) run(-1, 0) run(0, 1) run(0, -1)

local function rest(x0, y0, w, h)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local rim = x == 0 or y == 0 or x == w - 1 or y == h - 1
      local tone = 4 + (random(6) == 0 and -1 or 0)
      if y == 0 or x == 0 then tone = 6 elseif rim then tone = 2 end
      put(x0 + x, y0 + y, pick(PEWTER, tone - 1))
    end
  end
  for _, p in ipairs({ { 1, 1 }, { w - 2, 1 }, { 1, h - 2 }, { w - 2, h - 2 } }) do put(x0 + p[1], y0 + p[2], pick(PEWTER, 7)) end
end
for _, x in ipairs({ 2, SIZE - 8 }) do for _, y in ipairs({ 2, SIZE - 9 }) do rest(x, y, 6, 7) end end

-- Which way it faces: a notch of brass at the front
for i = 0, 4 do
  for x = 23 - i, 24 + i do put(x, 1 + i, (x == 23 - i or x == 24 + i) and pick(BRASS, 5 - i // 2) or pick(STONE, 3)) end
end

local function cut(img, name)
  for tile = 0, 8 do
    local piece = Image(16, 16, ColorMode.RGB)
    piece:clear(pc.rgba(0, 0, 0, 0))
    for y = 0, 15 do for x = 0, 15 do piece:drawPixel(x, y, img:getPixel(tile % 3 * 16 + x, tile // 3 * 16 + y)) end end
    piece:saveAs(ROOT .. "/block/" .. name .. tile .. ".png")
  end
end
cut(top, "scorpion_dock_")
cut(glow, "scorpion_dock_glow_")
top:saveAs(ROOT .. "/block/scorpion_dock_whole.png")

local side = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local tone = y == 13 and 7 or y == 15 and 2 or 4
    side:drawPixel(x, y, y == 14 and pick(BRONZE, 2 + random(3) // 2) or pick(STONE, tone + (random(5) == 0 and -1 or 0)))
  end
end
side:saveAs(ROOT .. "/block/scorpion_dock_side.png")

-- The icons: the scorpion folded into a bundle on its lit core, seen from its side with its tail rolled over the top, and its chassis from above,
-- empty where the core will lie
local KEY = { o = hex("17131C"), ["0"] = hex("2A2D33"), A = pick(BRASS, 2), B = pick(BRASS, 4), C = pick(BRASS, 5), V = GLOW[1], W = GLOW[2], X = GLOW[3] }
for i = 1, 9 do KEY[tostring(i)] = PEWTER[i] end
local function icon(name, art)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y, row in ipairs(art) do
    for x = 1, #row do
      local c = KEY[row:sub(x, x)]
      if c then img:drawPixel(x - 1, y - 1, c) end
    end
  end
  img:saveAs(ROOT .. "/item/" .. name .. ".png")
end

icon("folded_scorpion", {
  ".....ooooooo....",
  "...oo8876543oo..",
  "..o87ooooooo43o.",
  ".o76o......oo32o",
  ".o65o..oooo..o2o",
  "oBCAo.o8765o.o1o",
  "oACoo8877654oo2o",
  ".oVo877665543o2o",
  ".oWo76ooooo432oo",
  "..oo6oVWWVo4321o",
  ".o8oo5oVVo54321o",
  "o876oo5oo54321o.",
  "o7o5o4o54o32o2o.",
  "o6o4oo3oo3oo1oo.",
  ".oo.o2oo2oo1o...",
  "....oo.oo.oo....",
})
icon("scorpion_chassis", {
  "..ooo......ooo..",
  ".o86o......o64o.",
  ".o7o.oooooo.o4o.",
  ".o65oo7654oo43o.",
  "..o6o876543o3o..",
  "oo.o87oBBo43o.oo",
  "o6oo7oB00Ao3oo4o",
  ".oo6oBo00oAo3oo.",
  ".ooo6oB00Ao3ooo.",
  "o65o76oBAo43o43o",
  "ooo.o76oo43o.ooo",
  "..oo6o7654o3oo..",
  ".o65o.o65o.o43o.",
  ".ooo..o54o..ooo.",
  "......oBAo......",
  ".......oo.......",
})
