-- Draws the Daedalus carving: the mural (3x4 blocks at 16 pixels each), its inscribed lines as a mask the renderer lights once the carving is whole, and the
-- fragment item cut from the mural.
-- Params: out=<dir> for the mural and lines, item=<dir> for the fragment's item texture
local out = app.params["out"]
local itemOut = app.params["item"]

local W, H = 48, 64

local seed = 20261208
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s end

local function hex(h)
  return Color{ r = tonumber(h:sub(2, 3), 16), g = tonumber(h:sub(4, 5), 16), b = tonumber(h:sub(6, 7), 16), a = 255 }
end

-- Dark voidstone, as the shroud gate's
local D = { hex("#17121B"), hex("#1C1721"), hex("#221C27"), hex("#28212D"), hex("#2E2734"), hex("#35303C"), hex("#3E3946"), hex("#48434F") }
local GROOVE = hex("#0F0B12")
local OUTLINE = hex("#0B080D")
-- What the lines light to, from their pale core
local LINE = hex("#B4F2E6")

-- Which pixels are cut into the stone
local cut = {}
local function key(x, y) return y * W + x end
local function groove(x, y)
  if x >= 0 and y >= 0 and x < W and y < H then cut[key(x, y)] = true end
end
local function isCut(x, y) return cut[key(x, y)] == true end
local function hline(x0, x1, y) for x = x0, x1 do groove(x, y) end end
local function vline(x, y0, y1) for y = y0, y1 do groove(x, y) end end

-- The frame: a groove running round inside a raised rim
hline(2, W - 3, 2); hline(2, W - 3, H - 3); vline(2, 2, H - 3); vline(W - 3, 2, H - 3)

-- The lintel: an armillary, its equator run out to either side, a star at each end
local cx, cy, r = 23.5, 8.5, 4.6
for y = 3, 14 do
  for x = 16, 31 do
    local d = math.sqrt((x - cx) ^ 2 + (y - cy) ^ 2)
    if math.abs(d - r) < 0.55 then groove(x, y) end
  end
end
hline(12, 35, 8); hline(12, 35, 9)
for x = 21, 26 do cut[key(x, 8)] = nil; cut[key(x, 9)] = nil end
groove(23, 8); groove(24, 8); groove(23, 9); groove(24, 9)
for _, sx in ipairs({ 7, 40 }) do
  groove(sx, 6); groove(sx, 11); groove(sx - 2, 8); groove(sx + 2, 9)
  groove(sx - 1, 7); groove(sx + 1, 7); groove(sx - 1, 10); groove(sx + 1, 10)
end
hline(3, W - 4, 15)

-- The maze: ten by ten rooms, three pixels each between one-pixel walls
local MX, MY, PITCH, N = 4, 18, 4, 10
local east, south = {}, {}
for i = 0, N * N - 1 do east[i] = true; south[i] = true end
local seen = {}
local function at(c, r) return r * N + c end
reseed(7)
local stack = { { 0, N - 1 } }
seen[at(0, N - 1)] = true
while #stack > 0 do
  local top = stack[#stack]
  local c, r = top[1], top[2]
  local options = {}
  for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
    local nc, nr = c + d[1], r + d[2]
    if nc >= 0 and nr >= 0 and nc < N and nr < N and not seen[at(nc, nr)] then table.insert(options, { nc, nr }) end
  end
  if #options == 0 then
    table.remove(stack)
  else
    local pick = options[1 + math.floor(rand() * #options)]
    local nc, nr = pick[1], pick[2]
    if nc > c then east[at(c, r)] = false
    elseif nc < c then east[at(nc, nr)] = false
    elseif nr > r then south[at(c, r)] = false
    else south[at(nc, nr)] = false end
    seen[at(nc, nr)] = true
    table.insert(stack, { nc, nr })
  end
end
-- Its heart: the four middle rooms open into one
east[at(4, 4)] = false; east[at(4, 5)] = false; south[at(4, 4)] = false; south[at(5, 4)] = false

hline(MX, MX + N * PITCH, MY); vline(MX, MY, MY + N * PITCH)
for r = 0, N - 1 do
  for c = 0, N - 1 do
    local x0, y0 = MX + c * PITCH, MY + r * PITCH
    if east[at(c, r)] then vline(x0 + PITCH, y0, y0 + PITCH) end
    if south[at(c, r)] then hline(x0, x0 + PITCH, y0 + PITCH) end
  end
end
-- The way in, at the bottom, and a mark in the heart
for x = MX + 4 * PITCH + 1, MX + 6 * PITCH - 1 do cut[key(x, MY + N * PITCH)] = nil end
for x = 23, 24 do for y = 37, 38 do groove(x, y) end end

-- The stone
reseed(31)
local mural = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local shade = 4 + math.floor(rand() * 2.2)
    if rand() < 0.08 then shade = shade - 1 end
    mural:drawPixel(x, y, D[shade])
  end
end
-- The rim: lit along its top and left, shaded along its bottom and right
for x = 0, W - 1 do
  mural:drawPixel(x, 0, D[8]); mural:drawPixel(x, 1, D[7])
  mural:drawPixel(x, H - 1, D[2]); mural:drawPixel(x, H - 2, D[3])
end
for y = 1, H - 2 do
  mural:drawPixel(0, y, D[7]); mural:drawPixel(1, y, D[6])
  mural:drawPixel(W - 1, y, D[2]); mural:drawPixel(W - 2, y, D[3])
end
-- Grooves dark, the stone just past their lower and right lips catching light
for y = 0, H - 1 do
  for x = 0, W - 1 do
    if isCut(x, y) then
      mural:drawPixel(x, y, GROOVE)
    elseif (x > 0 and isCut(x - 1, y)) or (y > 0 and isCut(x, y - 1)) then
      mural:drawPixel(x, y, D[7])
    elseif (x < W - 1 and isCut(x + 1, y)) or (y < H - 1 and isCut(x, y + 1)) then
      mural:drawPixel(x, y, D[3])
    end
  end
end

local lines = Image(W, H, ColorMode.RGB)
lines:clear(Color{ r = 0, g = 0, b = 0, a = 0 })
for y = 0, H - 1 do
  for x = 0, W - 1 do
    if isCut(x, y) then lines:drawPixel(x, y, LINE) end
  end
end

local function save(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end

save(mural, out .. "/daedalus.png")
save(lines, out .. "/daedalus_lines.png")

-- The fragment: a chip of the maze with a broken outline
local rows = {
  [1] = { 6, 9 }, [2] = { 4, 11 }, [3] = { 3, 12 }, [4] = { 2, 13 }, [5] = { 2, 13 }, [6] = { 1, 14 }, [7] = { 1, 14 },
  [8] = { 2, 14 }, [9] = { 2, 13 }, [10] = { 3, 13 }, [11] = { 3, 12 }, [12] = { 4, 11 }, [13] = { 5, 10 }, [14] = { 7, 9 }
}
local function inside(x, y)
  local span = rows[y]
  return span ~= nil and x >= span[1] and x <= span[2]
end
local item = Image(16, 16, ColorMode.RGB)
item:clear(Color{ r = 0, g = 0, b = 0, a = 0 })
local OX, OY = 12, 11
for y = 0, 15 do
  for x = 0, 15 do
    if inside(x, y) then
      local edge = not (inside(x - 1, y) and inside(x + 1, y) and inside(x, y - 1) and inside(x, y + 1))
      if edge then
        item:drawPixel(x, y, OUTLINE)
      elseif not inside(x - 1, y - 1) or not inside(x, y - 1) then
        item:drawPixel(x, y, isCut(OX + x, OY + y) and GROOVE or D[8])
      else
        item:drawPixel(x, y, mural:getPixel(OX + x, OY + y))
      end
    end
  end
end
save(item, itemOut .. "/daedalus_carving_fragment.png")
