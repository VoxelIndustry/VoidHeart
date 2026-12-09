-- Essence icons, 16x16 GUI sprites: four drawn options for each essence, the chosen one written as <essence>.png.
-- Params: dir= output folder, such as src/main/resources/assets/voidheart/textures/gui/sprites/essence
--         sheet= optional path of a review sheet showing every option, a row per essence, enlarged and at 1x and 2x
--         font= optional path of the font strip holding the picked icons, src/main/resources/assets/voidheart/textures/font/essences.png
local pc = app.pixelColor
local dir = app.params["dir"]
local sheetPath = app.params["sheet"]

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local PAL = {
  fiery      = { o = "#3A1408", ["1"] = "#C94A2A", ["2"] = "#FF8A3D", ["3"] = "#FFC15E", ["4"] = "#FFE9A0", r = "#3B353E", d = "#261B29" },
  stillness  = { o = "#0E2340", ["1"] = "#2E5FA8", ["2"] = "#7FB8FF", ["3"] = "#BFE0FF", ["4"] = "#F2FAFF" },
  suffering  = { o = "#2A0A0E", ["1"] = "#7A1420", ["2"] = "#C0182F", ["3"] = "#D8606A", ["4"] = "#F2A6A8", w = "#E8E0D0", k = "#1A0709" },
  contravoid = { o = "#1E1530", ["1"] = "#6A4FA0", ["2"] = "#B48CE6", ["3"] = "#DCC8F8", ["4"] = "#FFFFFF", v = "#3A2860" },
  void       = { o = "#050308", ["1"] = "#2D1F45", ["2"] = "#5B22A8", ["3"] = "#9A7AE8", ["4"] = "#D9C8FF", k = "#0B0712" },
  offering   = { o = "#2A1E08", ["1"] = "#8A6A1E", ["2"] = "#C9A440", ["3"] = "#E8C46A", ["4"] = "#FFF2B0", g = "#B8E05A", k = "#3A2A0C" },
}

local function grid()
  local g = {}
  for y = 0, 15 do
    g[y] = {}
    for x = 0, 15 do g[y][x] = "." end
  end
  return g
end

local function ascii(rows)
  local g = grid()
  for y = 1, #rows do
    local s = rows[y]
    for x = 1, math.min(16, #s) do
      local c = s:sub(x, x)
      if c ~= "." and c ~= " " then g[y - 1][x - 1] = c end
    end
  end
  return g
end

local function set(g, x, y, c)
  x = math.floor(x + 0.5); y = math.floor(y + 0.5)
  if x >= 0 and x < 16 and y >= 0 and y < 16 then g[y][x] = c end
end

local function each(g, fn)
  for y = 0, 15 do
    for x = 0, 15 do
      local c = fn(x, y, g[y][x])
      if c then g[y][x] = c end
    end
  end
end

local function line(g, x0, y0, x1, y1, c)
  local n = math.max(math.abs(x1 - x0), math.abs(y1 - y0))
  for i = 0, n do
    local t = n == 0 and 0 or i / n
    set(g, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, c)
  end
end

-- Lit from the top left: 4 brightest, 1 darkest
local function lit(dx, dy, r)
  local t = (dx + dy) / (2 * r)
  if t < -0.35 then return "4" elseif t < 0.05 then return "3" elseif t < 0.4 then return "2" else return "1" end
end

local function outline(g, keep)
  local add = {}
  for y = 0, 15 do
    for x = 0, 15 do
      if g[y][x] == "." then
        for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
          local nx, ny = x + d[1], y + d[2]
          if nx >= 0 and nx < 16 and ny >= 0 and ny < 16 and g[ny][nx] ~= "." and g[ny][nx] ~= "o" then
            add[#add + 1] = { x, y }
            break
          end
        end
      end
    end
  end
  for _, p in ipairs(add) do g[p[2]][p[1]] = "o" end
  return g
end

local function drop(g, cx, cy, r, tip)
  each(g, function(x, y, c)
    local dx, dy = x - cx, y - cy
    local inside
    if y >= cy then inside = dx * dx + dy * dy <= r * r
    elseif y >= tip then inside = math.abs(dx) <= r * math.sqrt((y - tip + 0.5) / (cy - tip + 0.5)) - 0.3
    end
    if inside then return lit(dx, dy + 1, r) end
  end)
end

-- The option chosen for each essence, counting from 1 in the order drawn below
local PICK = { fiery = 4, stillness = 3, suffering = 3, contravoid = 1, void = 1, offering = 2 }

local ICONS = {}
local function icon(essence, g) ICONS[#ICONS + 1] = { essence = essence, grid = g } end

------------------------------------------------------------------ Fiery
icon("fiery", ascii({
  "................",
  ".......3........",
  ".......3........",
  "......32........",
  "......321.......",
  ".....3221.......",
  ".....32221......",
  "....3222221.....",
  "....32234221....",
  "...3223443221...",
  "...2234443221...",
  "...2234443221...",
  "....22344321....",
  "....12233221....",
  ".....111111.....",
}))
icon("fiery", ascii({
  "................",
  "................",
  ".....rrrrrr.....",
  "...rrrdrrrrrr...",
  "..rrr2rrrdrrrr..",
  "..rr23rrrr2rrd..",
  ".rrrr34rr23rrrr.",
  ".rdrrr3423rrrrr.",
  ".rr2rrr43rrr2rr.",
  ".rr32rrr3rr23dr.",
  "..rr3rrr2rr3rr..",
  "..rrrrrr2rrrrr..",
  "...rrdrrrrrdr...",
  ".....rrrrrr.....",
}))
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7, y - 7
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 3.3 then return d <= 1.6 and "4" or lit(dx, dy, 3.3) == "1" and "2" or "3" end
  end)
  for k = 0, 7 do
    local a = k * math.pi / 4
    local r0, r1 = 5, k % 2 == 0 and 7 or 6
    line(g, 7 + math.cos(a) * r0, 7 + math.sin(a) * r0, 7 + math.cos(a) * r1, 7 + math.sin(a) * r1, k % 2 == 0 and "2" or "1")
  end
  icon("fiery", g)
end
icon("fiery", ascii({
  "................",
  ".......3........",
  ".......3....2...",
  "......343.......",
  "......343.......",
  ".....32423......",
  "....3244423.....",
  ".3333444443333..",
  "....3244423.....",
  ".....32423......",
  "......343.......",
  "......343.......",
  "..2....3........",
  ".......3........",
}))

------------------------------------------------------------------ Stillness
icon("stillness", ascii({
  "................",
  ".......4........",
  "......333.......",
  "...3...3...3....",
  "....3..3..3.....",
  ".....3.3.3......",
  "..3...333...3...",
  ".3333334333333..",
  "..3...333...3...",
  ".....3.3.3......",
  "....3..3..3.....",
  "...3...3...3....",
  "......333.......",
  ".......4........",
}))
do
  local g = grid()
  for x = 2, 12 do set(g, x, 2, "4"); set(g, x, 3, x % 4 == 1 and "2" or "3") end
  for _, ic in ipairs({ { 3, 6 }, { 7, 11 }, { 11, 7 } }) do
    local c, len = ic[1], ic[2]
    for i = 0, len - 1 do
      local y = 4 + i
      if i < len * 0.45 then set(g, c - 1, y, "4"); set(g, c, y, "3"); set(g, c + 1, y, "2")
      else set(g, c, y, i == len - 1 and "4" or "3") end
    end
  end
  icon("stillness", g)
end
icon("stillness", ascii({
  "................",
  "..44444444444...",
  "...322222223....",
  "....3222223.....",
  ".....32223......",
  "......323.......",
  ".......3........",
  ".......3........",
  "......3.3.......",
  ".....3...3......",
  "....3..2..3.....",
  "...3.22222.3....",
  "..44444444444...",
}))
icon("stillness", ascii({
  "................",
  "................",
  "......333.......",
  ".....34443......",
  "....3444443.....",
  "....3444442.....",
  ".....34442......",
  "......322.......",
  "................",
  "..22222222222...",
  "................",
  "....1222221.....",
  "................",
  "......121.......",
}))

------------------------------------------------------------------ Suffering
do
  local g = grid()
  drop(g, 7.5, 9, 4.6, 1)
  set(g, 6, 7, "4"); set(g, 5, 8, "4"); set(g, 5, 9, "4")
  icon("suffering", g)
end
do
  local g = grid()
  each(g, function(x, y)
    local l = (x - 4.8) ^ 2 + (y - 5.0) ^ 2 <= 3.3 ^ 2
    local r = (x - 10.2) ^ 2 + (y - 5.0) ^ 2 <= 3.3 ^ 2
    local v = y >= 5 and math.abs(x - 7.5) <= 6.1 * (13.2 - y) / 8.2
    if l or r or v then return lit(x - 7.5, y - 6.5, 6) end
  end)
  line(g, 1, 10, 14, 4, "k")
  for _, p in ipairs({ { 3, 8 }, { 6, 8 }, { 9, 6 }, { 12, 6 } }) do set(g, p[1], p[2] + (p[1] % 2 == 0 and 2 or 0), "k") end
  set(g, 3, 10, "k"); set(g, 9, 4, "k"); set(g, 6, 10, "k"); set(g, 12, 4, "k")
  icon("suffering", g)
end
do
  local g = grid()
  for i = 0, 2 do
    local x0 = 6 + i * 3
    for t = 0, 8 do
      local x, y = x0 - t * 0.5, 2 + t + (i == 1 and 0 or 1)
      set(g, x, y, t < 2 and "3" or "2")
      set(g, x + 1, y, "1")
    end
  end
  for _, d in ipairs({ { 3, 12 }, { 6, 11 }, { 9, 12 } }) do
    set(g, d[1], d[2], "2"); set(g, d[1], d[2] + 1, "3")
  end
  drop(g, 6.5, 14, 1.0, 12)
  icon("suffering", g)
end
do
  local g = grid()
  each(g, function(x, y)
    local h = 3.4 * math.sin(math.pi * (x - 0.5) / 15)
    if h > 0 and math.abs(y - 6.5) <= h then return "w" end
  end)
  each(g, function(x, y, c)
    if c ~= "w" then return end
    local dx, dy = x - 7.5, y - 6.5
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 1.0 then return "k" elseif d <= 2.6 then return dy < 0 and "3" or "2" end
  end)
  drop(g, 5, 13, 1.3, 10)
  icon("suffering", g)
end

------------------------------------------------------------------ Contravoid
icon("contravoid", ascii({
  "................",
  "........4.......",
  ".......344......",
  "......34421.....",
  "......34421.....",
  "......34421.....",
  "......34421.....",
  "..3...34421.....",
  "..34..34421.....",
  "..342.34421.....",
  "..342.34421..2..",
  "...42.34421.32..",
  "...2..34421.21..",
  "......3442......",
  ".......32.......",
}))
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7.5, y - 7.5
    local d = math.sqrt(dx * dx + dy * dy)
    if math.abs(d - 5.4) < 0.9 then return "v" end
  end)
  each(g, function(x, y)
    local dx, dy = math.abs(x - 7.5), math.abs(y - 7.5)
    if dx + dy <= 1.5 then return "4" end
    if (dx <= 0.5 and dy <= 7) or (dy <= 0.5 and dx <= 7) then return dx + dy <= 4 and "4" or "3" end
    if dx + dy <= 2.5 then return "3" end
  end)
  icon("contravoid", g)
end
do
  local g = grid()
  -- A hexagon: flat sides left and right, by its distance in hexagonal norm
  local function hex(x, y)
    local dx, dy = math.abs(x - 7.5), math.abs(y - 7.5)
    return math.max(dx * 0.866 + dy * 0.5, dy)
  end
  each(g, function(x, y)
    local h = hex(x, y)
    if h <= 6.4 and h > 5.2 then return y < 7.5 and "3" or "2" end
    if h <= 3.4 then return h <= 1.2 and "4" or (x + y < 15 and "3" or "2") end
    if h <= 5.2 and h > 3.4 then return "v" end
  end)
  icon("contravoid", g)
end
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7.5, y - 7.5
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 5.6 then return d > 4.6 and "1" or "v" end
  end)
  each(g, function(x, y)
    local s = (x - 7.5) + (y - 7.5)
    if math.abs(s) <= 1.0 and x >= 1 and x <= 14 then return s < 0 and "4" or "3" end
  end)
  icon("contravoid", g)
end

------------------------------------------------------------------ Void
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7.5, y - 7.5
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 3.0 then return "k" elseif d <= 4.2 then return (dy < -1 or dx < -1) and "4" or "3"
    elseif d <= 5.2 then return dy < 0 and "2" or "1"
    elseif d <= 6.4 and (x + y) % 2 == 0 then return "1" end
  end)
  icon("void", g)
end
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7.5, y - 7.5
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 6.4 then return d > 5.6 and "1" or "k" end
  end)
  for arm = 0, 1 do
    for i = 0, 80 do
      local t = i / 80
      local a = arm * math.pi + t * 2.2 * math.pi
      local r = 0.5 + t * 5.0
      local c = t < 0.25 and "4" or t < 0.6 and "3" or "2"
      set(g, 7.5 + math.cos(a) * r, 7.5 + math.sin(a) * r, c)
      if t > 0.3 then set(g, 7.5 + math.cos(a) * (r - 0.8), 7.5 + math.sin(a) * (r - 0.8), "2") end
    end
  end
  icon("void", g)
end
do
  local g = grid()
  each(g, function(x, y)
    if y < 1 or y > 14 then return end
    local w = 3.6 * math.sin(math.pi * (y - 0.5) / 14)
    local dx = x - 7.5
    if math.abs(dx) <= w then
      if math.abs(dx) <= w - 1.3 then return "k" end
      return dx < 0 and (math.abs(y - 7) < 3 and "4" or "3") or "2"
    end
  end)
  icon("void", g)
end
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7.5, y - 7.5
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 6.2 then
      if d > 5.2 then return "1" end
      if d <= 3.4 and d > 2.0 then return dy < 0 and "3" or "2" end
      if d <= 2.0 then return math.abs(dx) <= 0.5 and "k" or "2" end
      return "k"
    end
  end)
  set(g, 6, 5, "4")
  icon("void", g)
end

------------------------------------------------------------------ Offering
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7.5, y - 8
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 5.2 then
      if d <= 3.0 and dx + dy > 0.5 then return "g" end
      return lit(dx, dy, 5.2)
    end
  end)
  for _, p in ipairs({ { 2, 2 }, { 13, 2 } }) do
    set(g, p[1], p[2], "4"); set(g, p[1] - 1, p[2], "3"); set(g, p[1] + 1, p[2], "3"); set(g, p[1], p[2] - 1, "3"); set(g, p[1], p[2] + 1, "3")
  end
  icon("offering", g)
end
icon("offering", ascii({
  "................",
  "................",
  ".....444333.....",
  "....34444433....",
  "...3444444432...",
  "...3444444432...",
  "...34kk33kk32...",
  "...34kk33kk32...",
  "...3443kk3322...",
  ".....333332.....",
  ".....3k3k32.....",
  ".....333322.....",
}))
icon("offering", ascii({
  ".......3...4....",
  "......343.......",
  "...g...3........",
  "................",
  "..33333333333...",
  "..24444444332...",
  "...244443332....",
  "....2233322.....",
  ".....12221......",
  "......121.......",
  ".......2........",
  "......121.......",
  "....1122211.....",
}))
do
  local g = grid()
  each(g, function(x, y)
    local dx, dy = x - 7.5, y - 7.5
    local d = math.sqrt(dx * dx + dy * dy)
    if d <= 5.8 then
      if d > 4.8 then return dy < 0 and "3" or "1" end
      if math.abs(d - 2.6) < 0.5 then return "1" end
      if d <= 1.0 then return "4" end
      return lit(dx, dy, 4.8) == "1" and "2" or "3"
    end
  end)
  icon("offering", g)
end

------------------------------------------------------------------ Write
local SCALE = 6
local GAP = 4
local per = {}
local order = { "fiery", "stillness", "suffering", "contravoid", "void", "offering" }
local images = {}
for _, entry in ipairs(ICONS) do
  per[entry.essence] = (per[entry.essence] or 0) + 1
  local g = outline(entry.grid)
  local pal = PAL[entry.essence]
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  each(g, function(x, y, c)
    if c ~= "." then
      if not pal[c] then error("no colour " .. c .. " for " .. entry.essence) end
      img:drawPixel(x, y, hex(pal[c]))
    end
  end)
  if PICK[entry.essence] == per[entry.essence] then img:saveAs(dir .. "/" .. entry.essence .. ".png") end
  images[entry.essence] = images[entry.essence] or {}
  table.insert(images[entry.essence], img)
end

-- Font strip: the picked icons side by side, in the order of their glyphs in assets/minecraft/font/default.json
local fontPath = app.params["font"]
if fontPath and fontPath ~= "" then
  local strip = Image(16 * #order, 16, ColorMode.RGB)
  strip:clear(pc.rgba(0, 0, 0, 0))
  for i, essence in ipairs(order) do
    local img = images[essence][PICK[essence]]
    for y = 0, 15 do
      for x = 0, 15 do
        local v = img:getPixel(x, y)
        if pc.rgbaA(v) > 0 then strip:drawPixel((i - 1) * 16 + x, y, v) end
      end
    end
  end
  strip:saveAs(fontPath)
end

if not sheetPath or sheetPath == "" then return end

-- Review sheet: each row an essence, its four options enlarged, then the same at 1x and 2x on the slab colour
local cell = 16 * SCALE + GAP
local smallW = 4 * (16 + 2) + 4 * (32 + 2)
local W = GAP + 4 * cell + 8 + smallW + GAP
local H = GAP + #order * (16 * SCALE + GAP)
local sheet = Image(W, H, ColorMode.RGB)
sheet:clear(hex("#1B1520"))
for row, essence in ipairs(order) do
  local y0 = GAP + (row - 1) * (16 * SCALE + GAP)
  for i, img in ipairs(images[essence]) do
    local x0 = GAP + (i - 1) * cell
    for y = 0, 15 do
      for x = 0, 15 do
        local v = img:getPixel(x, y)
        if pc.rgbaA(v) > 0 then
          for sy = 0, SCALE - 1 do
            for sx = 0, SCALE - 1 do sheet:drawPixel(x0 + x * SCALE + sx, y0 + y * SCALE + sy, v) end
          end
        end
      end
    end
    local bx = GAP + 4 * cell + 8 + (i - 1) * 18
    local cx = GAP + 4 * cell + 8 + 4 * 18 + (i - 1) * 34
    for y = 0, 15 do
      for x = 0, 15 do
        local v = img:getPixel(x, y)
        if pc.rgbaA(v) > 0 then
          sheet:drawPixel(bx + x, y0 + 40 + y, v)
          for sy = 0, 1 do for sx = 0, 1 do sheet:drawPixel(cx + x * 2 + sx, y0 + 32 + y * 2 + sy, v) end end
        end
      end
    end
  end
end
sheet:saveAs(sheetPath)
print("icons " .. #ICONS)
