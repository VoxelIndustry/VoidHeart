-- Draws a keep's worn and corrupted masonry and paving into textures/block/keep.
-- Each starts from the Daedalus's own voidstone bricks or small tiles, so the keep's stairs, rails and walls of plain voidstone sit beside it
-- unchanged: the same 16 x 8 courses in running bond, the same tiles, only their wear and corruption differing. Wear stays inside a stone, clear
-- of the block's edges where a stone runs on into the next block, so nothing shows a seam.
-- The blockstates pick variants at random by weight (KeepModels), the same weights the samples are drawn with, so no wall repeats.
-- Nothing glows: the keep is dark until its lamps light.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] [--script-param "preview=<folder>"] --script ".claude/tools/keep_textures.lua"
-- out writes elsewhere; preview also draws 10 x 10 block samples of each surface, its variants laid at random by weight.
-- Each --script-param must come before --script, or the script runs without it.

local pc = app.pixelColor
local BLOCKS = "src/main/resources/assets/voidheart/textures/block"
local OUT = app.params["out"] or (BLOCKS .. "/keep")
local PREVIEW = app.params["preview"]

local function hex(h)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
end

local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h) end
  return colors
end

-- A small deterministic generator, so each texture comes out the same on every run
local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end

-- Voidstone, dark to light, as the bricks and tiles are drawn, with two deeper shades for pits and cracks
local STONE = ramp({ "18111A", "1E1520", "261B29", "2D262F", "312C38", "37303A", "3B353E", "3E3C45", "45464B" })
local MORTAR = hex("261B29")
-- Soot settled out of the dark, and rust bled from the iron cramps the masons set in the joints
local RUST = ramp({ "2E211F", "382723", "432E27", "4E352B" })
local IRON = ramp({ "2A2C33", "3A3D46", "4C5460" })
-- Stone the breach has fused: black glass with a dull ember seam that has long gone out
local GLASS = ramp({ "0E0A12", "15101B", "1E1826", "3A3348" })
local EMBER = ramp({ "33201A", "3F271C" })

local function clamp(value, low, high)
  if value < low then return low end
  if value > high then return high end
  return value
end

local function saved(img, path)
  if not img:saveAs(path) then error("Could not write " .. path) end
end

local function load(name)
  local sprite = app.open(BLOCKS .. "/" .. name .. ".png")
  if not sprite then error("Could not read " .. name) end
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

-- Where a colour sits on the stone ramp, so wear can step it darker or lighter
local function toneOf(colour)
  local best, bestDistance = 1, math.huge
  for i, c in ipairs(STONE) do
    local d = math.abs(pc.rgbaR(c) - pc.rgbaR(colour)) + math.abs(pc.rgbaG(c) - pc.rgbaG(colour)) + math.abs(pc.rgbaB(c) - pc.rgbaB(colour))
    if d < bestDistance then best, bestDistance = i, d end
  end
  return best
end

local function shade(img, x, y, steps)
  img:drawPixel(x, y, STONE[clamp(toneOf(img:getPixel(x, y)) + steps, 1, #STONE)])
end

local outputs = {}

local function emit(name, img, weight)
  saved(img, OUT .. "/" .. name .. ".png")
  outputs[#outputs + 1] = { name = name, img = img, weight = weight }
end

-- The bricks' module: the upper course's stone spans x 0 to 14 of rows 0 to 6, its joint at x 15; the lower course's joint is at x 8,
-- its stones running on into the blocks either side over rows 8 to 14; rows 7 and 15 are bed joints.
local function brickFace(x, y)
  if y == 7 or y == 15 then return false end
  if y < 7 then return x ~= 15 end
  return x ~= 8
end

-- The tiles' module: 8 x 8 tiles whose joints run along x 7 and 15 and rows 7 and 15, their bevels inside.
local function tileFace(x, y)
  return x % 8 ~= 7 and y % 8 ~= 7
end

local function pits(img, r, count, face)
  for _ = 1, count do
    local x, y = 1 + r(14), r(16)
    if face(x, y) then shade(img, x, y, -2) end
  end
end

-- A corner of a stone knocked off down to the mortar
local function chip(img, corners, r)
  local corner = corners[1 + r(#corners)]
  for _, p in ipairs(corner) do img:drawPixel(p[1], p[2], MORTAR) end
end

-- A hairline crack wandering from one point to another, a shade lit along its lower lip
local function crack(img, r, x0, y0, x1, y1, face, colour)
  local steps = math.max(math.abs(x1 - x0), math.abs(y1 - y0))
  for i = 0, steps do
    local x = x0 + math.floor((x1 - x0) * i / steps + 0.5)
    local y = y0 + math.floor((y1 - y0) * i / steps + 0.5)
    if i > 0 and i < steps and r(3) == 0 then y = clamp(y + (r(2) == 0 and -1 or 1), math.min(y0, y1), math.max(y0, y1)) end
    if face(x, y) then
      if colour then img:drawPixel(x, y, colour) else shade(img, x, y, -3) end
      if face(x, y + 1) and r(3) == 0 then shade(img, x, y + 1, 1) end
    end
  end
end

-- Soot run down a stone from the joint above it, thickest at the top, darkening the stone rather than painting over it
local function soot(img, r, x0, x1, y0, y1, face)
  for x = x0, x1 do
    local reach = y0 + 1 + r(y1 - y0)
    if x == x0 or x == x1 then reach = y0 + r(2) end
    for y = y0, reach do
      if face(x, y) then shade(img, x, y, (y - y0) < (reach - y0) / 2 and -2 or -1) end
    end
  end
end

-- Soot settled in a smudge on a floor tile, darkest at its heart
local function smudge(img, r, cx, cy, face)
  for y = cy - 2, cy + 2 do
    for x = cx - 3, cx + 3 do
      local d = (x - cx) * (x - cx) / 9 + (y - cy) * (y - cy) / 4
      if face(x, y) and d < 1 + (r(100) - 50) / 200 then shade(img, x, y, d < 0.35 and -2 or -1) end
    end
  end
end

-- An iron cramp set in a bed joint, and its rust bled down the stone below
local function rust(img, r, x, joint, face)
  img:drawPixel(x, joint, IRON[2])
  img:drawPixel(x + 1, joint, IRON[3])
  for dx = 0, 1 do
    local reach = joint + 2 + r(4)
    for y = joint + 1, reach do
      if face(x + dx, y) then
        local fade = (y - joint) / (reach - joint + 1)
        img:drawPixel(x + dx, y, RUST[clamp(#RUST - math.floor(fade * #RUST), 1, #RUST)])
      end
    end
  end
  if face(x - 1, joint + 1) then img:drawPixel(x - 1, joint + 1, RUST[1]) end
end

-- Part of a stone fused into black glass, ragged at its rim, a spent ember seam deep inside and one glint where the light catches its skin
local function fused(img, r, cx, cy, rx, ry, face)
  local cells = {}
  for y = cy - ry, cy + ry do
    for x = cx - rx, cx + rx do
      local d = (x - cx) * (x - cx) / (rx * rx) + (y - cy) * (y - cy) / (ry * ry)
      if face(x, y) and d < 0.8 + r(100) / 250 then
        if d > 0.75 then shade(img, x, y, -2)
        else
          img:drawPixel(x, y, GLASS[1 + r(3)])
          cells[#cells + 1] = { x, y, d }
        end
      end
    end
  end
  local seam = 0
  for _, c in ipairs(cells) do
    if c[3] < 0.3 and seam < 2 and r(2) == 0 then img:drawPixel(c[1], c[2], EMBER[1 + r(#EMBER)]); seam = seam + 1 end
  end
  for _, c in ipairs(cells) do
    if c[2] < cy and c[3] < 0.5 then img:drawPixel(c[1], c[2], GLASS[4]); break end
  end
end

-- Masonry: the keep's walls, towers and curtain
do
  local base = load("voidstone_bricks")
  local weights = { 10, 8, 4, 3, 3, 2, 1 }
  for v = 1, #weights do
    local img = base:clone()
    local r = random(400 + v)
    if v == 2 then
      pits(img, r, 5, brickFace)
      -- The upper stone a shade darker all over, so the courses don't read as printed
      for y = 0, 6 do for x = 0, 14 do shade(img, x, y, -1) end end
    elseif v == 3 then
      pits(img, r, 3, brickFace)
      chip(img, { { { 0, 0 }, { 1, 0 }, { 0, 1 } }, { { 14, 6 }, { 13, 6 }, { 14, 5 } } }, r)
      chip(img, { { { 9, 8 }, { 10, 8 }, { 9, 9 } }, { { 7, 14 }, { 6, 14 } } }, r)
    elseif v == 4 then
      crack(img, r, 3, 1, 12, 5, brickFace)
      pits(img, r, 2, brickFace)
    elseif v == 5 then
      soot(img, r, 2, 5, 8, 13, brickFace)
      soot(img, r, 10, 12, 0, 4, brickFace)
    elseif v == 6 then
      rust(img, r, 3, 7, brickFace)
      pits(img, r, 2, brickFace)
    elseif v == 7 then
      fused(img, r, 6, 3, 4, 2, brickFace)
      crack(img, r, 11, 9, 14, 13, brickFace)
    end
    emit("masonry_" .. (v - 1), img, weights[v])
  end
end

-- Paving: the courtyard, the aprons and the causeway
do
  local base = load("voidstone_tile_small")
  local weights = { 10, 7, 4, 3, 2, 1 }
  for v = 1, #weights do
    local img = base:clone()
    local r = random(500 + v)
    if v == 2 then
      pits(img, r, 6, tileFace)
    elseif v == 3 then
      chip(img, { { { 0, 0 }, { 1, 0 }, { 0, 1 } }, { { 14, 14 }, { 13, 14 }, { 14, 13 } }, { { 8, 6 }, { 9, 6 }, { 8, 5 } } }, r)
      pits(img, r, 3, tileFace)
    elseif v == 4 then
      crack(img, r, 1, 9, 6, 13, tileFace)
      crack(img, r, 9, 1, 13, 4, tileFace)
    elseif v == 5 then
      smudge(img, r, 4, 11, tileFace)
    elseif v == 6 then
      fused(img, r, 11, 10, 2, 2, tileFace)
      shade(img, 12, 13, -1)
      shade(img, 9, 12, -1)
    end
    emit("paving_" .. (v - 1), img, weights[v])
  end
end

-- Samples of each surface, ten blocks square, each block a variant drawn by weight as the game would
if PREVIEW then
  local groups = {}
  for _, out in ipairs(outputs) do
    local group = out.name:gsub("_%d+$", "")
    groups[group] = groups[group] or {}
    table.insert(groups[group], out)
  end
  for group, list in pairs(groups) do
    local total = 0
    for _, item in ipairs(list) do total = total + item.weight end
    local r = random(#group * 977)
    local sheet = Image(160, 160, ColorMode.RGB)
    for by = 0, 9 do
      for bx = 0, 9 do
        local pick = r(total)
        local chosen = list[1]
        for _, item in ipairs(list) do
          if pick < item.weight then chosen = item; break end
          pick = pick - item.weight
        end
        sheet:drawImage(chosen.img, Point(bx * 16, by * 16))
      end
    end
    sheet:resize(640, 640)
    saved(sheet, PREVIEW .. "/sample_" .. group .. ".png")
  end
end
