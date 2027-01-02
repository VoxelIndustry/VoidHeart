-- Draws what a line's tiles are skinned with: entity/conquest/line.png, sixteen-pixel tiles cut from the mod's own blocks with a pricked hide and a length of
-- chain, block/conquest/score_hide.png and the blank skins bodies come out of the press in.
-- Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/conquest_line.lua

local out = app.params["out"]
local pc = app.pixelColor
math.randomseed(41)

local function hex(value, alpha)
  return pc.rgba(tonumber(value:sub(1, 2), 16), tonumber(value:sub(3, 4), 16), tonumber(value:sub(5, 6), 16), alpha or 255)
end

local function read(path)
  local sprite = app.open(out .. "/" .. path .. ".png")
  local image = Image(sprite.width, sprite.height, ColorMode.RGB)
  image:drawSprite(sprite, 1)
  sprite:close()
  return image
end

local sheet = Image(64, 64, ColorMode.RGB)
local function tile(column, row, path, share)
  share = share or 100
  local from = read(path)
  for y = 0, 15 do
    for x = 0, 15 do
      local v = from:getPixel(x, y)
      sheet:drawPixel(column * 16 + x, row * 16 + y, pc.rgba(pc.rgbaR(v) * share // 100, pc.rgbaG(v) * share // 100, pc.rgbaB(v) * share // 100, 255))
    end
  end
end
tile(0, 0, "block/voidstone_polished")
-- Lead gone dull with handling, so that the bodies stay the brightest thing on the line
tile(2, 0, "block/cut_listless_lead", 66)
tile(3, 0, "block/listless_lead_block", 78)
tile(0, 1, "block/rib_bone_0")
tile(1, 1, "block/green_bronze")
tile(3, 1, "block/font_quickened")

-- Skin scraped thin: pale, blotched, with the pricks of the score and a seam
local HIDE = { "8C735C", "9C8168", "A88C70", "B4987B", "BEA386" }
local hide = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local blotch = math.sin(x * 0.39 * 2) + math.cos(y * 0.39 * 2 + 1.1) + math.sin((x + y) * 0.39)
    local shade = 3 + blotch * 0.55 + (math.random() - 0.5) * 1.3
    hide:drawPixel(x, y, hex(HIDE[math.max(1, math.min(5, math.floor(shade + 0.5)))]))
  end
end
for y = 0, 15 do
  hide:drawPixel(0, y, hex("77604C"))
  if y % 4 < 2 then
    hide:drawPixel(1, y, hex("5E4636"))
  end
end
for _, prick in ipairs({ { 4, 2 }, { 7, 2 }, { 11, 4 }, { 5, 6 }, { 13, 7 }, { 9, 9 }, { 4, 11 }, { 12, 12 }, { 7, 14 } }) do
  hide:drawPixel(prick[1], prick[2], hex("3A2A2C"))
  hide:drawPixel(prick[1], prick[2] + 1, hex("C9AF92"))
end
sheet:drawImage(hide, Point(32, 16))
hide:saveAs(out .. "/block/conquest/score_hide.png")

-- Links seen from the side by turns flat and on edge
local CHAIN = { "LLLLL...", "L...LMMM", "DDDDD..." }
local METAL = { L = "716C7E", M = "55505F", D = "3A3645" }
for row, line in ipairs(CHAIN) do
  for x = 0, 15 do
    local at = x % 8 + 1
    local metal = METAL[line:sub(at, at)]
    if metal then
      sheet:drawPixel(x, 32 + row - 1, hex(metal))
    end
  end
end

-- The kiln's bed: coals gone out, four frames of what glows in them, the light it throws up its walls in flat steps and what shows through its seams
local function speck(column, row, pick)
  for y = 0, 15 do
    for x = 0, 15 do
      sheet:drawPixel(column * 16 + x, row * 16 + y, pick(x, y))
    end
  end
end
local COAL = { "141218", "1C1922", "26222D", "322D3A" }
local lumps = {}
for i = 1, 16 do
  lumps[i] = { x = ((i - 1) % 4) * 4 + math.random(0, 3), y = ((i - 1) // 4) * 4 + math.random(0, 3), heat = math.random(), beat = math.random() * 6.28 }
end
-- The lump a pixel lies in, wrapping round the tile, and how far it is from that lump's edge
local function lump(x, y)
  local near, next, of = 99, 99, nil
  for _, one in ipairs(lumps) do
    local dx, dy = math.abs(x - one.x), math.abs(y - one.y)
    local far = math.sqrt(math.min(dx, 16 - dx) ^ 2 + math.min(dy, 16 - dy) ^ 2)
    if far < near then
      near, next, of = far, near, one
    elseif far < next then
      next = far
    end
  end
  return of, next - near
end
speck(1, 0, function(x, y)
  local of, edge = lump(x, y)
  return hex(COAL[edge < 0.7 and 1 or math.min(4, 2 + math.floor(of.heat * 2 + (edge > 2.5 and 1 or 0)))])
end)
speck(1, 2, function(x, y)
  return hex(math.random() < 0.18 and "1D1A24" or "131118")
end)
local EMBER = { "2F6B45", "5FD889", "9CF6B5", "D6FFE2" }
for frame = 0, 3 do
  speck(frame, 3, function(x, y)
    local of, edge = lump(x, y)
    local heat = of.heat * 2.2 + math.sin(of.beat + frame * 1.571) * 0.6 + math.min(edge, 3) * 0.45 - 0.4
    if edge < 0.7 or heat < 0.6 then
      return hex("000000", 0)
    end
    return hex(EMBER[math.min(4, math.floor(heat + 0.4))])
  end)
end
speck(2, 2, function(x, y)
  local ALPHA = { 0, 14, 30, 48, 70, 96, 124, 150 }
  local wander = math.floor(math.sin(x * 0.785) * 0.8 + math.sin(x * 0.39 + 1) * 0.9)
  return hex("5FD889", ALPHA[math.max(1, math.min(8, (y + wander) // 2 + 1))])
end)
speck(3, 2, function(x, y)
  return hex(math.random() < 0.3 and "D6FFE2" or "9CF6B5")
end)
sheet:saveAs(out .. "/entity/conquest/line.png")

for _, form in ipairs({ "flesh", "earth", "metal", "wraith" }) do
  local skin = read("entity/abomination/" .. form)
  for y = 0, skin.height - 1 do
    for x = 0, skin.width - 1 do
      local v = skin:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        local light = math.min(255, 70 + (pc.rgbaR(v) * 3 + pc.rgbaG(v) * 5 + pc.rgbaB(v) * 2) // 10)
        skin:drawPixel(x, y, pc.rgba(light, light * 94 // 100, light * 84 // 100, pc.rgbaA(v)))
      end
    end
  end
  skin:saveAs(out .. "/entity/abomination/blank/" .. form .. ".png")
end

-- A soldier's score: a hide on two bone rods, ruled with staves and pricked with the notes a drum plays
local SCORE = {
  "................",
  ".bB..........bB.",
  ".oBBBBBBBBBBBBo.",
  "..oddddddddddo..",
  "...lmmhhmmmmk...",
  "...ssnssssnsk...",
  "...mmmmnmmmmd...",
  "...hmmmmmmhmk...",
  "...snsssnsssd...",
  "...mmmnmmmmmk...",
  "...mhmmmmmmk....",
  "...ssssnssnk....",
  "...mmnmmmmmmk...",
  "..oddddddddddo..",
  ".oBBBBBBBBBBBBo.",
  ".bB..........bB.",
}
local SCORE_INK = { b = "8F8468", B = "D8CCAA", o = "3A2A22", d = "5E4030", l = "B98E66", m = "A67C56", h = "BC946C", k = "7A573D", s = "7C5A40", n = "2A1620" }
local score = Sprite(16, 16, ColorMode.RGB)
local drawn = score.cels[1].image
for y, row in ipairs(SCORE) do
  for x = 1, 16 do
    local ink = SCORE_INK[row:sub(x, x)]
    if ink then
      drawn:drawPixel(x - 1, y - 1, hex(ink))
    end
  end
end
score:saveAs(out .. "/item/soldier_score.png")
