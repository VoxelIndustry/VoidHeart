-- The friezes over the Shores' way gates: for each pilgrim, the world it came from and the world it brought down, carved in pale stone.
-- Each strip is 11 blocks by 2, drawn as a height field and shaded as relief lit from the top left, then cut into 16x16 tiles.
-- Usage: Aseprite -b --script-param "out=src/main/resources/assets/voidheart/textures/block/shores/relief" [--script-param "sheet=preview.png"]
--        --script .claude/tools/shores_reliefs.lua
-- Tiles are named <picture>_<tile>: picture is the pilgrim's order in ShoresPilgrim times two, plus one for the world it brought down; tile counts
-- the top row's 11 from the west, then the bottom row's.
local pc = app.pixelColor
local W, H = 176, 32
local COLUMNS, ROWS = 11, 2

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end
local SHADE = { hex("#7E786B"), hex("#8F897B"), hex("#9F998A"), hex("#ABA595"), hex("#B8B2A2"), hex("#C4BEAE"), hex("#D1CBBB"), hex("#DCD7C8"), hex("#E7E3D5") }
-- The shade index each height sits at before lighting
local BASE = { [-1] = 3, [0] = 4, [1] = 5, [2] = 7, [3] = 8 }

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end

local m
local function clear()
  m = {}
  for y = 0, H - 1 do
    m[y] = {}
    for x = 0, W - 1 do m[y][x] = 0 end
  end
end
local function put(x, y, h)
  x, y = math.floor(x + 0.5), math.floor(y + 0.5)
  if x >= 2 and x < W - 2 and y >= 2 and y < H - 2 then m[y][x] = h end
end
local function rect(x0, y0, x1, y1, h)
  for y = y0, y1 do for x = x0, x1 do put(x, y, h) end end
end
local function disc(cx, cy, r, h)
  for y = math.floor(cy - r), math.ceil(cy + r) do
    for x = math.floor(cx - r), math.ceil(cx + r) do
      if (x - cx) ^ 2 + (y - cy) ^ 2 <= r * r + 0.3 then put(x, y, h) end
    end
  end
end
local function ring(cx, cy, r, h, inner)
  for y = math.floor(cy - r), math.ceil(cy + r) do
    for x = math.floor(cx - r), math.ceil(cx + r) do
      local d = (x - cx) ^ 2 + (y - cy) ^ 2
      if d <= r * r + 0.3 and d > (r - 1) ^ 2 - 0.3 then put(x, y, h) elseif inner and d <= (r - 1) ^ 2 then put(x, y, inner) end
    end
  end
end
local function line(x0, y0, x1, y1, h, width)
  local steps = math.max(math.abs(x1 - x0), math.abs(y1 - y0), 1)
  local w = (width or 1) - 1
  for i = 0, steps do
    local x = x0 + (x1 - x0) * i / steps
    local y = y0 + (y1 - y0) * i / steps
    for dx = 0, w do for dy = 0, w do put(x + dx - w / 2, y + dy - w / 2, h) end end
  end
end
local function tri(ax, ay, bx, by, cx, cy, h)
  local function side(px, py, qx, qy, rx, ry) return (px - rx) * (qy - ry) - (qx - rx) * (py - ry) end
  for y = math.floor(math.min(ay, by, cy)), math.ceil(math.max(ay, by, cy)) do
    for x = math.floor(math.min(ax, bx, cx)), math.ceil(math.max(ax, bx, cx)) do
      local d1, d2, d3 = side(x, y, ax, ay, bx, by), side(x, y, bx, by, cx, cy), side(x, y, cx, cy, ax, ay)
      local neg = d1 < 0 or d2 < 0 or d3 < 0
      local pos = d1 > 0 or d2 > 0 or d3 > 0
      if not (neg and pos) then put(x, y, h) end
    end
  end
end

-- A robed figure standing on a line, its hood or head on top. opts: h, tall, bow (head forward, px), arm = {dx, dy} from the shoulder,
-- arm2, kneel, thin, crown, hood
local function figure(x, foot, opts)
  local h = opts.h or 2
  local tall = opts.tall or 18
  if opts.kneel then tall = math.floor(tall * 0.7) end
  local top = foot - tall
  local thin = opts.thin
  local r = thin and 2 or 2.5
  local neck = top + math.floor(r * 2) + 1
  local shoulder = thin and 2 or 3
  local hem = thin and 3 or 5
  local bow = opts.bow or 0
  for y = neck, foot do
    local t = (y - neck) / math.max(1, foot - neck)
    local w = shoulder + (hem - shoulder) * t
    local lean = bow * 0.4 * (1 - t)
    rect(math.floor(x + lean - w + 0.5), y, math.floor(x + lean + w + 0.5), y, h)
  end
  local hx = x + bow
  local hy = top + r
  if opts.hood then
    disc(hx, hy + 0.5, r + 0.5, h)
    tri(hx - r, hy, hx + r, hy, hx + bow * 0.3, top - 2, h)
    disc(hx + (bow >= 0 and 1 or -1), hy + 1, 1, h - 2)
  else
    disc(hx, hy, r, h)
  end
  if opts.crown then
    rect(hx - 2, top - 1, hx + 2, top - 1, h + 1)
    for dx = -2, 2, 2 do put(hx + dx, top - 2, h + 1) end
  end
  local sy = neck + 1
  local width = thin and 1 or 2
  if opts.arm then line(x + shoulder - 1, sy, x + shoulder - 1 + opts.arm[1], sy + opts.arm[2], h + 1, width) end
  if opts.arm2 then line(x - shoulder + 1, sy, x - shoulder + 1 + opts.arm2[1], sy + opts.arm2[2], h + 1, width) end
  if not thin then line(x, neck + 2, x + bow * 0.3, foot - 1, h - 1) end
end
local GROUND = 27
local function ground(h)
  rect(2, GROUND + 1, W - 3, H - 3, h or 1)
end
local function hills(y0, amp, period, phase, h)
  for x = 2, W - 3 do
    local top = math.floor(y0 - amp * (0.5 + 0.5 * math.sin((x + phase) / period)))
    for y = top, GROUND do put(x, y, h) end
  end
end
local function tower(x, w, top, h, roof)
  rect(x, top, x + w - 1, GROUND, h)
  if roof == "point" then tri(x - 1, top, x + w, top, x + (w - 1) / 2, top - math.floor(w * 0.8), h)
  elseif roof == "dome" then disc(x + (w - 1) / 2, top, w / 2, h) end
end
local function waves(y, h, period)
  for x = 2, W - 3 do
    local top = y + math.floor(1.5 * math.sin(x / (period or 4)))
    for yy = top, H - 3 do put(x, yy, h) end
    put(x, top, h + 1)
  end
  for x = 4, W - 3, 7 do line(x, y + 4 + (x % 2), x + 3, y + 3 + (x % 2), h - 1) end
end
local function rain(x0, x1, y0, y1)
  for x = x0, x1, 6 do
    local y = y0 + math.floor(rand() * 8)
    while y < y1 - 2 do
      line(x, y, x - 1, y + 2, -1)
      y = y + 9
    end
  end
end
local function coin(x, y, h, mouth)
  disc(x, y, 2, h)
  if mouth then line(x - 1, y, x + 1, y, h - 2) end
end
local function tally(x, y)
  for i = 0, 3 do line(x + i * 2, y, x + i * 2, y + 5, 3) end
  line(x - 1, y + 4, x + 7, y + 1, 3)
end
local function sun(cx, cy, r, h, rays)
  disc(cx, cy, r, h)
  if rays then
    for i = 0, 7 do
      local a = i * math.pi / 4
      line(cx + math.cos(a) * (r + 2), cy + math.sin(a) * (r + 2), cx + math.cos(a) * (r + 4), cy + math.sin(a) * (r + 4), h)
    end
  end
end

local scenes = {}

-- ShoresPilgrim order: ALMONER, THURIFER, FERRYMAN, TALLYMAN, WEEPER, LAMPLIGHTER, PRECENTOR, SEALED

scenes[#scenes + 1] = function() -- Almoner, came from: alms at a temple door
  ground(1)
  rect(18, 6, 52, GROUND, 1)
  for x = 20, 50, 6 do rect(x, 8, x + 2, GROUND, 2) end
  tri(14, 7, 56, 7, 35, 0, 1)
  rect(30, 14, 40, GROUND, 0)
  disc(35, 14, 5, 0)
  figure(70, GROUND, { tall = 19, hood = true, arm = { 10, 2 } })
  for i = 0, 3 do coin(84 + i * 3, 21 + (i % 2) * 2, 3) end
  figure(100, GROUND, { tall = 15, bow = 3, arm = { -6, 1 }, thin = true })
  figure(126, GROUND, { tall = 14, bow = 2, thin = true })
  figure(140, GROUND, { tall = 15, bow = 2, thin = true, kneel = true })
  figure(156, GROUND, { tall = 13, bow = 3, thin = true })
end
scenes[#scenes + 1] = function() -- Almoner, brought down: a land strewn with biting coins
  ground(1)
  hills(20, 4, 16, 3, 1)
  for i = 0, 22 do coin(10 + i * 7 + math.floor(rand() * 4), 20 + math.floor(rand() * 6), 2, true) end
  tri(132, GROUND, 172, GROUND, 152, 12, 2)
  figure(152, 13, { tall = 11, hood = true, arm = { -7, -3 }, arm2 = { 6, -3 } })
  for i = 0, 5 do coin(128 + i * 4, 6 + (i % 3) * 3, 3) end
  figure(30, GROUND, { tall = 15, bow = -3, thin = true, arm = { -5, -4 } })
  figure(54, GROUND, { tall = 14, bow = -3, thin = true, arm = { -5, 3 } })
  figure(82, GROUND, { tall = 15, bow = -2, thin = true, arm2 = { -6, -2 } })
end
scenes[#scenes + 1] = function() -- Thurifer, came from: a choir under its sun, the censer swinging
  ground(1)
  sun(150, 9, 5, 2, true)
  for row = 0, 2 do
    for i = 0, 8 do figure(62 + i * 9 + row * 4, GROUND - row * 3, { tall = 10 - row, h = row == 0 and 2 or 1, thin = true }) end
  end
  figure(26, GROUND, { tall = 20, hood = true, arm = { 6, 4 } })
  line(33, 13, 40, 21, 2)
  disc(41, 22, 2, 3)
  for i = 0, 2 do disc(44 + i * 3, 19 - i * 3, 1, 1) end
end
scenes[#scenes + 1] = function() -- Thurifer, brought down: rings of false light over a city, its sun sung down
  ground(1)
  for x = 60, 170, 9 do tower(x, 6, 12 + math.floor(rand() * 8), 1, rand() < 0.5 and "point" or nil) end
  for r = 8, 56, 12 do
    for a = -60, 60, 2 do
      local rad = math.rad(a)
      put(22 + math.cos(rad) * r, GROUND - 6 + math.sin(rad) * r * 0.45, 3)
    end
  end
  figure(20, GROUND, { tall = 20, hood = true, arm = { 5, -6 } })
  disc(162, GROUND - 1, 7, 2)
  rect(154, GROUND, 170, GROUND + 2, 1)
  figure(118, GROUND, { tall = 12, bow = 4, thin = true, kneel = true })
  figure(98, GROUND, { tall = 12, bow = 3, thin = true })
end
scenes[#scenes + 1] = function() -- Ferryman, came from: rowing the drowned over the strait
  waves(22, 0)
  rect(2, 18, 30, H - 3, 2)
  rect(146, 14, 173, H - 3, 2)
  tri(132, H - 3, 146, H - 3, 146, 18, 2)
  tri(30, 18, 30, H - 3, 42, H - 3, 2)
  tri(56, 20, 104, 20, 80, 26, 2)
  rect(60, 19, 100, 21, 2)
  figure(80, 19, { tall = 16, hood = true, arm = { 12, 8 } })
  line(92, 27, 102, 22, 3)
  for i = 0, 3 do
    local hx = 110 + i * 7
    disc(hx, 24 + (i % 2), 1.5, 2)
    line(hx - 1, 23, hx - 2, 19 + (i % 2), 2)
  end
end
scenes[#scenes + 1] = function() -- Ferryman, brought down: a city hauled out past the surf
  waves(21, 1, 3)
  rect(96, 18, 168, 23, 2)
  for i = 0, 6 do
    local x = 100 + i * 9
    local top = 6 + math.floor(rand() * 5)
    for y = top, 18 do
      local lean = math.floor((18 - y) * (0.2 + i * 0.05))
      rect(x - lean, y, x - lean + 4, y, 1)
    end
    tri(x - math.floor((18 - top) * (0.2 + i * 0.05)) - 1, top, x - math.floor((18 - top) * (0.2 + i * 0.05)) + 5, top,
        x - math.floor((18 - top) * (0.2 + i * 0.05)) + 1, top - 4, 1)
  end
  tri(14, 19, 54, 19, 34, 25, 2)
  figure(34, 19, { tall = 16, hood = true, arm = { 10, 4 } })
  line(48, 15, 96, 20, 3)
  line(48, 16, 96, 21, 3)
end
scenes[#scenes + 1] = function() -- Tallyman, came from: the king's granary, counted true
  ground(1)
  tower(6, 30, 8, 1, nil)
  tri(4, 8, 38, 8, 21, 2, 1)
  for row = 0, 2 do for i = 0, 3 - row do disc(10 + i * 7 + row * 3, GROUND - 2 - row * 4, 3, 2) end end
  rect(48, 20, 62, 22, 2)
  rect(49, 23, 50, GROUND, 2)
  rect(60, 23, 61, GROUND, 2)
  figure(56, 22, { tall = 12, bow = 2, arm = { 4, 0 } })
  figure(82, GROUND, { tall = 22, crown = true, arm = { 6, 4 } })
  for i = 0, 6 do figure(104 + i * 10, GROUND, { tall = 14 + (i % 2), thin = true, bow = -1 }) end
end
scenes[#scenes + 1] = function() -- Tallyman, brought down: a people counted down in fives
  ground(1)
  for i = 0, 15 do figure(10 + i * 10, GROUND, { tall = 11 + (i % 3), thin = true, h = (i % 2 == 0) and 2 or 1 }) end
  for i = 0, 4 do tally(12 + i * 26, 5) end
  line(140, 2, 152, 20, 3, 3)
  figure(160, GROUND, { tall = 9, thin = true, kneel = true, bow = 3 })
end
scenes[#scenes + 1] = function() -- Weeper, came from: mourning on the hills of graves
  ground(1)
  hills(18, 6, 14, 0, 1)
  for i = 0, 11 do
    local x = 8 + i * 14 + math.floor(rand() * 5)
    local y = 13 + math.floor(rand() * 5)
    rect(x, y + 2, x + 3, y + 7, 2)
    disc(x + 1.5, y + 2, 1.5, 2)
  end
  figure(88, GROUND, { tall = 20, hood = true, bow = 2, arm = { 2, 6 } })
  figure(66, GROUND, { tall = 16, hood = true, kneel = true, bow = 3 })
  figure(112, GROUND, { tall = 16, hood = true, kneel = true, bow = -3 })
end
scenes[#scenes + 1] = function() -- Weeper, brought down: a city under black rain
  ground(1)
  for x = 40, 172, 8 do tower(x, 6, 9 + math.floor(rand() * 9), 1, rand() < 0.4 and "point" or (rand() < 0.5 and "dome" or nil)) end
  rain(4, 172, 2, GROUND)
  figure(20, GROUND, { tall = 22, hood = true, arm = { 4, -8 }, arm2 = { -4, -8 } })
  for i = 0, 3 do figure(70 + i * 22, GROUND, { tall = 12, bow = 3, thin = true, kneel = i % 2 == 1, h = 2 }) end
end
scenes[#scenes + 1] = function() -- Lamplighter, came from: lighting the long road
  ground(1)
  line(30, GROUND, 172, GROUND - 5, 0, 2)
  local x, tall = 44, 20
  while x < 172 and tall > 3 do
    rect(x, GROUND - tall, x, GROUND, 2)
    disc(x, GROUND - tall - 1, math.max(1, tall / 8), 3)
    x = x + math.floor(tall * 1.1)
    tall = tall - 3
  end
  figure(24, GROUND, { tall = 19, hood = true, arm = { 12, -12 } })
  line(36, 5, 42, 4, 2)
end
scenes[#scenes + 1] = function() -- Lamplighter, brought down: every light put out but the one it carries
  ground(1)
  for x = 6, 120, 12 do tower(x, 8, 15 + math.floor(rand() * 5), 1, "point") end
  for x = 12, 120, 24 do
    rect(x, 10, x, GROUND, 2)
    ring(x, 8, 2.5, 2, 0)
  end
  ring(150, 8, 5, 2, 0)
  figure(150, GROUND, { tall = 18, hood = true, arm = { 6, 2 } })
  disc(158, 19, 2, 3)
  for i = 0, 2 do
    local hx = 30 + i * 34
    line(hx, GROUND, hx - 2, GROUND - 7, 2)
    line(hx + 2, GROUND, hx + 3, GROUND - 6, 2)
    line(hx + 4, GROUND, hx + 6, GROUND - 5, 2)
  end
end
scenes[#scenes + 1] = function() -- Precentor, came from: giving the first note to seven who had no throne yet
  ground(1)
  figure(88, GROUND, { tall = 22, hood = true, arm = { 6, -10 } })
  line(95, 4, 95, GROUND, 3)
  for i = 0, 6 do
    local dx = (i - 3) * 22
    if i ~= 3 then figure(88 + dx + (dx > 0 and 4 or -4), GROUND, { tall = 16, hood = true, bow = dx > 0 and -2 or 2 }) end
  end
  figure(164, GROUND, { tall = 16, hood = true, bow = -2 })
  for x = 30, 150, 6 do put(x, 4 + math.floor(2 * math.sin(x / 5)), -1) end
end
scenes[#scenes + 1] = function() -- Precentor, brought down: the world of engines, folded like paper
  ground(1)
  tower(8, 14, 12, 1, "dome")
  line(15, 6, 26, 2, 2, 2)
  for i, x in ipairs({ 30, 42 }) do
    rect(x, 6, x + 3, GROUND, 2)
    disc(x + 2, 4, 2, 1)
  end
  tower(52, 18, 14, 1, nil)
  rect(54, 16, 68, 18, 2)
  for gx = 0, 7 do
    for gy = 0, 3 do
      local x = 96 + gx * 9 + gy * 2
      local y = 6 + gy * 6
      if (gx + gy) % 2 == 0 then rect(x, y, x + 6, y + 4, 2) else rect(x, y, x + 6, y + 4, 1) end
    end
  end
  line(76, 12, 92, 16, 3, 2)
  figure(82, 9, { tall = 8, hood = true, thin = true, arm = { 0, -4 } })
end
local function chiselled()
  for i = 0, 14 do
    local x = 8 + math.floor(rand() * 156)
    local y = 5 + math.floor(rand() * 16)
    rect(x, y, x + 4 + math.floor(rand() * 8), y + 2 + math.floor(rand() * 4), -1)
  end
  for i = 0, 70 do
    local x = 6 + math.floor(rand() * 164)
    local y = 4 + math.floor(rand() * 22)
    line(x, y, x + 2, y + 2, rand() < 0.6 and -1 or 1)
  end
  for i = 0, 4 do
    local x = 20 + i * 32 + math.floor(rand() * 8)
    rect(x, GROUND - 1, x + 2, GROUND, 2)
    rect(x + 4, GROUND - 1, x + 6, GROUND, 2)
  end
end
scenes[#scenes + 1] = function() -- The sealed pilgrim's, came from: chiselled away
  ground(1)
  chiselled()
end
scenes[#scenes + 1] = function() -- The sealed pilgrim's, brought down: chiselled away
  ground(1)
  chiselled()
  chiselled()
end

local function frame()
  for x = 0, W - 1 do m[0][x] = 2; m[1][x] = 2; m[H - 1][x] = 2; m[H - 2][x] = 2 end
  for y = 0, H - 1 do m[y][0] = 2; m[y][1] = 2; m[y][W - 1] = 2; m[y][W - 2] = 2 end
end

local function height(x, y)
  if x < 0 or y < 0 or x >= W or y >= H then return 2 end
  return m[y][x]
end

local function shade(picture)
  local img = Image(W, H, ColorMode.RGB)
  seed = 4049 + picture * 7919
  for y = 0, H - 1 do
    for x = 0, W - 1 do
      local h = m[y][x]
      local index = BASE[h]
      local lit = height(x - 1, y - 1)
      if lit > h then index = index - math.min(3, 1 + (lit - h)) elseif lit < h then index = index + 1 end
      local dark = height(x + 1, y + 1)
      if dark < h and lit <= h then index = index - 1 end
      local roll = rand()
      if roll < 0.05 then index = index - 1 elseif roll > 0.97 then index = index + 1 end
      index = math.max(1, math.min(#SHADE, index))
      img:drawPixel(x, y, SHADE[index])
    end
  end
  return img
end

local out = app.params["out"]
local sheetPath = app.params["sheet"]
local sheet = sheetPath and Image(W, #scenes * (H + 4), ColorMode.RGB) or nil
for picture = 0, #scenes - 1 do
  seed = 101 + picture * 31
  clear()
  scenes[picture + 1]()
  frame()
  local img = shade(picture)
  if sheet then sheet:drawImage(img, Point(0, picture * (H + 4))) end
  if out then
    for row = 0, ROWS - 1 do
      for column = 0, COLUMNS - 1 do
        local tile = Image(16, 16, ColorMode.RGB)
        tile:drawImage(img, Point(-column * 16, -row * 16))
        tile:saveAs(out .. "/" .. picture .. "_" .. (row * COLUMNS + column) .. ".png")
      end
    end
  end
end
if sheet then sheet:saveAs(sheetPath) end
