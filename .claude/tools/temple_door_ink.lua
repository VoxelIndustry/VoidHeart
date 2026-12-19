-- Draws the wraith ink the faithful left on the way through a temple's mosaic and cuts it into overlays for the door's tiles, fresh and faded.
-- Run from the repo root with Aseprite:
--   --script-param "out=src/main/resources/assets/voidheart/textures/block/underway/mosaic" --script .claude/tools/temple_door_ink.lua
-- Writes <out>/ink_<n>.png and <out>/ink_<n>_faded.png for each tile n of the door: picture columns 6 to 8, rows 5 to 7 (MosaicDoor), counted as the
-- mosaic's tiles are, row by row from the top left. With --script-param "view=<png>" and "mosaic=<mosaic_full.png from temple_mosaic.lua>" it also writes
-- the door's part of the picture under each ink, enlarged, to review.
--
-- The ink: hands pressed flat on the picture and dragged down, daubs along the door's sides and over its top, and drips running from them. Fresh ink is
-- near black with a dark violet rim and a wet violet glint; faded ink is a dull grey crust with holes worn through it. Every pixel is opaque or clear,
-- since a partly clear one would turn the block translucent.
local out = app.params["out"]
local view = app.params["view"]
local mosaicFile = app.params["mosaic"]
local pc = app.pixelColor
local SIZE = 48
local FIRST_COLUMN, TOP_ROW, COLUMNS = 6, 5, 15

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

-- How much ink lies on each pixel: 0 none, 1 a thin film, 2 thick
local ink = {}
for i = 0, SIZE * SIZE - 1 do ink[i] = 0 end
local function put(x, y, amount)
  x, y = math.floor(x + 0.5), math.floor(y + 0.5)
  if x < 0 or y < 0 or x >= SIZE or y >= SIZE then return end
  local i = y * SIZE + x
  if amount > ink[i] then ink[i] = amount end
end

local function segmentDistance(px, py, ax, ay, bx, by)
  local dx, dy = bx - ax, by - ay
  local t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)
  t = math.max(0, math.min(1, t))
  local cx, cy = ax + dx * t, ay + dy * t
  return math.sqrt((px - cx) ^ 2 + (py - cy) ^ 2), t
end

-- A stroke of the brush or a finger: thick in the middle, ragged at its edges, thinning to a film toward its end
local function stroke(points, width, seed, ragged)
  ragged = ragged or 1.1
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      for k = 1, #points - 1 do
        local a, b = points[k], points[k + 1]
        local d, t = segmentDistance(x, y, a[1], a[2], b[1], b[2])
        local along = (k - 1 + t) / (#points - 1)
        local w = width * (1 - 0.45 * along) + (hash(x, y, seed) - 0.5) * ragged
        if d <= w then
          put(x, y, (d <= w - 0.8 and along < 0.8) and 2 or 1)
        end
      end
    end
  end
end

-- A right hand pressed flat, fingers up, read row by row: X is ink
local HAND = {
  "....X.....",
  "..X.X.X...",
  "..X.X.X...",
  "..X.X.X.X.",
  "..X.X.X.X.",
  ".XXXXXXXX.",
  ".XXXXXXXX.",
  ".XXXXXXXX.X",
  ".XXXXXXXXX.",
  ".XXXXXXXX..",
  "..XXXXXXX..",
  "..XXXXXX...",
  "...XXXX....",
}

local function handInk(u, v)
  local row = HAND[v + 1]
  return row ~= nil and u >= 0 and u < #row and row:sub(u + 1, u + 1) == "X"
end

-- A hand pressed flat, turned by an angle in degrees, the left one mirrored, then dragged down a little: the drag leaves a streak below each finger
local function hand(cx, cy, angle, left, drag, seed)
  local r = math.rad(angle)
  local cs, sn = math.cos(r), math.sin(r)
  local halfU, halfV = 5, 6
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      local dx, dy = x - cx, y - cy
      local u = math.floor(dx * cs + dy * sn + halfU + 0.5)
      local v = math.floor(-dx * sn + dy * cs + halfV + 0.5)
      if left then u = 2 * halfU - u end
      if handInk(u, v) and hash(x, y, seed) > 0.05 then put(x, y, 2) end
    end
  end
  if drag > 0 then
    -- Each finger and the heel of the hand draw a streak down from the palm, as the hand went on through
    for k, u in ipairs({ 2, 4, 6, 8 }) do
      local su = (left and 2 * halfU - u or u) - halfU
      local sx, sy = cx + su * cs - (12 - halfV) * sn, cy + su * sn + (12 - halfV) * cs
      local length = drag * (0.6 + 0.4 * hash(k, 2, seed))
      stroke({ { sx, sy }, { sx, sy + length } }, 0.6, seed + 10 + k, 0.5)
    end
  end
end

-- Ink runs down from the lowest thick pixels of a few columns, ending in a bead
local function drips(seed, count)
  local made = 0
  for tries = 1, 400 do
    if made >= count then return end
    local x = math.floor(hash(tries, 3, seed) * SIZE)
    local bottom = -1
    for y = SIZE - 1, 0, -1 do
      if ink[y * SIZE + x] == 2 then bottom = y; break end
    end
    if bottom >= 0 and bottom < SIZE - 3 then
      local length = 3 + math.floor(hash(tries, 5, seed) * 9)
      for y = bottom + 1, math.min(SIZE - 1, bottom + length) do put(x, y, 2) end
      local tip = math.min(SIZE - 1, bottom + length)
      put(x, tip, 2)
      put(x + 1, tip, 1)
      if tip + 1 < SIZE then put(x, tip + 1, 1) end
      made = made + 1
    end
  end
end

-- The door's sides and top daubed along their edges, as if to mark where to go through
stroke({ { 3, 46 }, { 2, 30 }, { 4, 14 }, { 3, 4 } }, 1.7, 11)
stroke({ { 45, 47 }, { 46, 33 }, { 44, 18 }, { 45, 5 } }, 1.6, 12)
stroke({ { 6, 3 }, { 20, 2 }, { 31, 4 }, { 42, 2 } }, 1.4, 13)
-- Hands pressed where the way opens, some dragged down as the hand went through
hand(14, 17, -12, true, 9, 21)
hand(34, 13, 10, false, 0, 22)
hand(26, 32, 4, false, 10, 23)
hand(39, 38, 18, false, 0, 25)
hand(9, 38, -20, true, 0, 26)
drips(31, 14)

local FRESH_CORE = pc.rgba(5, 3, 7, 255)
local FRESH_FILM = pc.rgba(18, 10, 24, 255)
local FRESH_RIM = pc.rgba(70, 28, 110, 255)
local FRESH_SHEEN = pc.rgba(30, 17, 40, 255)
local FRESH_GLINT = pc.rgba(138, 61, 240, 255)
local FADED_CORE = pc.rgba(40, 35, 46, 255)
local FADED_FILM = pc.rgba(50, 44, 56, 255)
local FADED_RIM = pc.rgba(68, 60, 74, 255)

local function inked(x, y)
  return x >= 0 and y >= 0 and x < SIZE and y < SIZE and ink[y * SIZE + x] > 0
end

local function paint(faded)
  local img = Image(SIZE, SIZE, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      local amount = ink[y * SIZE + x]
      if amount > 0 then
        local rim = not (inked(x - 1, y) and inked(x + 1, y) and inked(x, y - 1) and inked(x, y + 1))
        local colour
        if faded then
          -- Worn through in patches, the film first and the edges most
          local wear = hash(math.floor(x / 2), math.floor(y / 2), 77) * 0.7 + hash(x, y, 78) * 0.3
          local gone = amount == 1 and 0.45 or 0.62
          if rim then gone = gone - 0.12 end
          if wear < gone then
            colour = rim and FADED_RIM or (amount == 2 and FADED_CORE or FADED_FILM)
          end
        else
          if rim then
            colour = FRESH_RIM
          elseif amount == 2 then
            -- Wet: a sheen on its upper left where the light catches it, now and then a glint
            local lit = not inked(x - 1, y - 1)
            if lit and hash(x, y, 91) < 0.2 then
              colour = FRESH_GLINT
            elseif lit or hash(x, y, 92) < 0.08 then
              colour = FRESH_SHEEN
            else
              colour = FRESH_CORE
            end
          else
            colour = FRESH_FILM
          end
        end
        if colour then img:drawPixel(x, y, colour) end
      end
    end
  end
  return img
end

local fresh, faded = paint(false), paint(true)
if app.params["whole"] then fresh:saveAs(app.params["whole"]) end
for row = 0, 2 do
  for column = 0, 2 do
    local n = (TOP_ROW + row) * COLUMNS + FIRST_COLUMN + column
    for _, version in ipairs({ { fresh, "" }, { faded, "_faded" } }) do
      local tile = Image(16, 16, ColorMode.RGB)
      tile:clear(pc.rgba(0, 0, 0, 0))
      tile:drawImage(version[1], Point(-column * 16, -row * 16))
      tile:saveAs(out .. "/ink_" .. n .. version[2] .. ".png")
    end
  end
end

if view and mosaicFile then
  local sprite = app.open(mosaicFile)
  local picture = Image(sprite.width, sprite.height, ColorMode.RGB)
  picture:drawSprite(sprite, 1)
  sprite:close()
  local SCALE = 6
  local sheet = Image((SIZE * 2 + 8) * SCALE, SIZE * SCALE, ColorMode.RGB)
  sheet:clear(pc.rgba(255, 0, 255, 255))
  for k, version in ipairs({ fresh, faded }) do
    for y = 0, SIZE - 1 do
      for x = 0, SIZE - 1 do
        local c = version:getPixel(x, y)
        if pc.rgbaA(c) == 0 then c = picture:getPixel(FIRST_COLUMN * 16 + x, TOP_ROW * 16 + y) end
        for dy = 0, SCALE - 1 do
          for dx = 0, SCALE - 1 do sheet:drawPixel(((k - 1) * (SIZE + 8) + x) * SCALE + dx, y * SCALE + dy, c) end
        end
      end
    end
  end
  sheet:saveAs(view)
end

-- With --script-param "props=<textures/block/underway folder>" it also writes ink.png and ink_faded.png, the sheets the drips on a temple's floor are cut from.
if app.params["props"] then
  for _, version in ipairs({ { false, "ink" }, { true, "ink_faded" } }) do
    local sheet = Image(16, 16, ColorMode.RGB)
    for y = 0, 15 do
      for x = 0, 15 do
        local n = hash(x, y, 131)
        local colour
        if version[1] then
          colour = n < 0.4 and FADED_CORE or n < 0.8 and FADED_FILM or FADED_RIM
        else
          colour = n < 0.55 and FRESH_CORE or n < 0.85 and FRESH_FILM or n < 0.95 and FRESH_SHEEN or n < 0.985 and FRESH_RIM or FRESH_GLINT
        end
        sheet:drawPixel(x, y, colour)
      end
    end
    sheet:saveAs(app.params["props"] .. "/" .. version[2] .. ".png")
  end
end
