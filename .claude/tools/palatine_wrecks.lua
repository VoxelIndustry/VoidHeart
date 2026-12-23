-- Draws what the Kernacian machines broke in the palatine halls and what the giant one is built of. The halls' own: light strips and glyphs gone dark
-- (light_dark_<ports>, glyph_dark_<k>, glyph_dark_col_<k>, out of palatine_textures.lua's, so rerun this after it), cracked and scorched stone in four
-- variants each. The machine's: riveted plate in an 8x4 block module (plate_<column>_<row>), the same torn open in four variants, girders, a brass
-- grille and a dead lens. Then the sheet the felled machines are drawn from (entity/palatine/kernacian_wreck.png): the felled Mess's, with a run of
-- riveted plate, tank track, grille and torn metal in its free swatches, so rerun this after shores_felled_mess.lua too. Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/palatine_wrecks.lua"
-- Params: optional board=<png> for a sample wall of each
local pc = app.pixelColor
local TEXTURES = "src/main/resources/assets/voidheart/textures/block/"
local HALLS, MACHINE = TEXTURES .. "palatine/", TEXTURES .. "kernacian/"
app.fs.makeAllDirectories(MACHINE)

local seed = 7
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end
local function hex(h) return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255) end
local function ramp(list)
  local r = {}
  for i, h in ipairs(list) do r[i] = hex(h) end
  return r
end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(r, index) return r[clamp(math.floor(index + 0.5), 1, #r)] end

-- The halls' basalt, soot over it, and the machines' plate, frame, brass and glass, a shade dirtier than on their feet
local B = ramp({ "#060809", "#0A0D0E", "#0E1213", "#121718", "#161C1D", "#1B2223", "#212929", "#283131", "#303A3A", "#3A4545", "#475353" })
local SOOT = ramp({ "#050505", "#080808", "#0B0B0B", "#0F0E0E", "#141312", "#1A1816", "#211E1B", "#2A2521" })
local P = ramp({ "#23272C", "#2E3339", "#3B4148", "#495058", "#575F67", "#666E76", "#767E86", "#878F97", "#9AA2A9" })
local RUST = ramp({ "#2E211A", "#3F2C20", "#523826", "#64452D" })
local V = ramp({ "#08060B", "#0E0B13", "#130F19", "#18131F", "#1E1827", "#251E2F", "#2D2438", "#362B43" })
local BR = ramp({ "#2A1F10", "#3E2C14", "#52391A", "#664820", "#7C5A28", "#926C30", "#A88038" })
local LENS = ramp({ "#08040E", "#0F0818", "#180D26", "#231437", "#301C4A", "#3F2660" })

local function load(path)
  local sprite = assert(app.open(path), path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end
local function save(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end
local function noise(pw, ph, cell)
  local nx, ny, lattice = pw // cell, ph // cell, {}
  for j = 0, ny - 1 do
    lattice[j] = {}
    for i = 0, nx - 1 do lattice[j][i] = rand() end
  end
  return function(x, y)
    local fx, fy = x / cell, y / cell
    local i0, j0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i0, fy - j0
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    local function at(i, j) return lattice[j % ny][i % nx] end
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

local made = {}
local function keep(img, dir, name)
  save(img, dir .. name .. ".png")
  made[name] = img
end

-- What was lit, cold: every glowing pixel dead glass or an empty groove, and the green cast round it gone
local function darkened(name, lit)
  local img = load(HALLS .. name .. ".png")
  local glow = app.fs.isFile(HALLS .. name .. "_glow.png") and load(HALLS .. name .. "_glow.png") or nil
  for y = 0, 15 do
    for x = 0, 15 do
      local v = img:getPixel(x, y)
      local r, g, b = pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)
      if glow and pc.rgbaA(glow:getPixel(x, y)) > 0 then
        img:drawPixel(x, y, lit(x, y))
      elseif g > r + 14 then
        local grey = math.floor((r + g + b) / 3 * 0.55)
        img:drawPixel(x, y, pc.rgba(grey, grey + 2, grey + 1, 255))
      end
    end
  end
  return img
end
reseed(11)
for ports = 0, 15 do
  keep(darkened("light_" .. ports, function() return hex(rand() < 0.25 and "#26302D" or "#1D2523") end), HALLS, "light_dark_" .. ports)
end
for _, way in ipairs({ "", "col_" }) do
  for k = 1, 14 do
    keep(darkened("glyph_" .. way .. k, function() return hex("#070A0A") end), HALLS, "glyph_dark_" .. way .. k)
  end
end

local function dressed(s, base)
  reseed(s)
  local cloud, grain, grid = noise(16, 16, 8), noise(16, 16, 2), {}
  for y = 0, 15 do
    grid[y] = {}
    for x = 0, 15 do
      local i = base + (cloud(x, y) - 0.5) * 0.9 + (grain(x, y) - 0.5) * 0.7 + (rand() - 0.5) * 0.55
      local r = rand()
      grid[y][x] = r < 0.022 and i + 2.4 or r < 0.036 and i - 1.8 or i
    end
  end
  return grid
end

-- A crack wandering from one place to another, black, its lower lip catching the light
local function crack(grid, x0, y0, x1, y1)
  local x, y, steps = x0, y0, 0
  while (math.floor(x) ~= math.floor(x1) or math.floor(y) ~= math.floor(y1)) and steps < 60 do
    local px, py = math.floor(x), math.floor(y)
    if px >= 0 and px < 16 and py >= 0 and py < 16 then
      grid[py][px] = 0.4
      if py < 15 and grid[py + 1][px] > 1 then grid[py + 1][px] = grid[py + 1][px] + 1.5 end
    end
    local dx, dy = x1 - x, y1 - y
    local far = math.max(math.abs(dx), math.abs(dy), 1)
    if rand() < 0.5 then x = x + (dx / far >= 0 and 1 or -1) * (math.abs(dx) / far > rand() and 1 or 0) + (rand() < 0.12 and (rand() < 0.5 and 1 or -1) or 0)
    else y = y + (dy / far >= 0 and 1 or -1) * (math.abs(dy) / far > rand() and 1 or 0) + (rand() < 0.12 and (rand() < 0.5 and 1 or -1) or 0) end
    steps = steps + 1
  end
end
-- Every variant's cracks leave its sides at the same places, so they run on from block to block; the first is only chipped
local ENDS = { { 0, 5 }, { 15, 5 }, { 9, 0 }, { 9, 15 } }
local WAYS = { {}, { { 1, 4 } }, { { 3, 4 }, { 2, 0 } }, { { 1, 2 }, { 3, 0 }, { 4, 0 } } }
for v = 1, 4 do
  local grid = dressed(300 + v, 5.6)
  for _, way in ipairs(WAYS[v]) do
    local from = ENDS[way[1]]
    local to = way[2] == 0 and { 6 + math.floor(rand() * 5), 6 + math.floor(rand() * 5) } or ENDS[way[2]]
    crack(grid, from[1], from[2], to[1], to[2])
  end
  for _ = 1, 5 do
    local cx, cy = 1 + math.floor(rand() * 13), 1 + math.floor(rand() * 13)
    grid[cy][cx], grid[cy][cx + 1], grid[cy + 1][cx] = 1, 1.6, 7.5
  end
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do for x = 0, 15 do img:drawPixel(x, y, col(B, grid[y][x])) end end
  keep(img, HALLS, "cracked_" .. v)
end
-- Soot laid by a beam, burnt through to a warm ash grey here and there
for v = 1, 4 do
  local grid = dressed(400 + v, 3.2)
  local ash = noise(16, 16, 4)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = grid[y][x] + (ash(x, y) > 0.72 and 1.8 or 0) - (ash(x, y) < 0.25 and 1.2 or 0)
      img:drawPixel(x, y, col(SOOT, i))
    end
  end
  keep(img, HALLS, "scorched_" .. v)
end

-- The machine's plate: sheets four blocks by two, the next course half a sheet along, riveted down their edges, each its own tone, streaked with what
-- ran down from their seams
local W, H = 128, 64
reseed(501)
local plate = Image(W, H, ColorMode.RGB)
local cloud, stain = noise(W, H, 16), noise(W, H, 8)
local tones = { { 0.2, -0.5 }, { -0.1, 0.5 } }
local runs = {}
for x = 0, W - 1 do runs[x] = { rand(), rand() } end
for y = 0, H - 1 do
  local course = y // 32
  local dy = y % 32
  for x = 0, W - 1 do
    local along = (x + course * 32) % W
    local sheet, dx = along // 64, along % 64
    local i = 5 + tones[course + 1][sheet + 1] + (cloud(x, y) - 0.5) * 1.6
    local r = rand()
    if r < 0.14 then i = i - 1 elseif r < 0.26 then i = i + 1 end
    local edgeX, edgeY = math.min(dx, 63 - dx), math.min(dy, 31 - dy)
    local ran = runs[x][course + 1]
    if ran > 0.72 and dy > 1 and dy < 4 + (ran - 0.72) * 80 then i = i - 1.1 end
    local color = P
    if edgeX == 0 or edgeY == 0 then i = (dy == 0 or dx == 0) and 1 or 2
    elseif dy == 1 or dx == 1 then i = i + 1.2
    elseif dy == 30 or dx == 62 then i = i - 1
    else
      local rivet = (edgeY == 3 and dx % 8 == 4) or (edgeX == 3 and dy % 8 == 4)
      local under = (dy > 0 and (math.min(dy - 1, 32 - dy) == 3 and dx % 8 == 4)) or (edgeX == 3 and dy % 8 == 5)
      if rivet then i = i + 2.4 elseif under then i = i - 2 end
      if not rivet and stain(x, y) > 0.9 and rand() < 0.5 then color, i = RUST, 1.4 + rand() end
    end
    plate:drawPixel(x, y, col(color, i))
  end
end
for row = 0, 3 do
  for column = 0, 7 do
    local img = Image(16, 16, ColorMode.RGB)
    for y = 0, 15 do for x = 0, 15 do img:drawPixel(x, y, plate:getPixel(column * 16 + x, row * 16 + y)) end end
    keep(img, MACHINE, "plate_" .. column .. "_" .. row)
  end
end

-- What is under it where it was torn away: the frame's dark, a rib up every block and a stringer across it, so the frame runs on behind a wide tear,
-- and by variant nothing more, a cable hanging down it, a shred of the plate left on one rib, or the lip of a sheet bent in from a side
for v = 1, 4 do
  reseed(600 + v)
  local img = Image(16, 16, ColorMode.RGB)
  local shape = noise(16, 16, 8)
  for y = 0, 15 do
    for x = 0, 15 do
      local color, i = V, 1.4 + shape(x, y) * 1.6 + (rand() - 0.5) * 0.8
      if x == 3 or x == 4 then i = (x == 3 and 6.6 or 4.4) + (rand() - 0.5)
      elseif y == 11 then i = 5.2 + (rand() - 0.5)
      elseif y == 12 then i = 1 end
      if v == 2 and x == 10 + math.floor(math.sin(y / 16 * 2 * math.pi) * 1.5 + 0.5) then color, i = BR, 2.4 + (rand() - 0.5) end
      if v == 3 and y >= 3 and y <= 8 and x >= 2 and x <= 9 - math.abs(y - 5) then
        color, i = P, 3.6 + (y == 3 and 1.6 or 0) - (y >= 8 and 1.4 or 0) + (rand() - 0.5) * 1.4
      end
      if v == 4 and y < 3 + math.floor(shape(x, 0) * 4) then color, i = P, 4 - y * 0.6 + (rand() - 0.5) * 1.4 end
      img:drawPixel(x, y, col(color, i))
    end
  end
  keep(img, MACHINE, "torn_" .. v)
end

-- A girder: two flanges, and between them a zigzag of lacing over the dark
reseed(700)
local girder = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local i
    if x < 3 or x > 12 then
      local fx = x < 3 and x or 15 - x
      i = ({ 5, 7.4, 4.4 })[fx + 1] + (rand() - 0.5) * 1.4
      if fx == 1 and y % 8 == 3 then i = 8 end
    else
      local u, back = x - 3, 9 - (x - 3)
      local a, b = math.abs((y % 16) - u * 0.8), math.abs((y % 16) - (8 + back * 0.8))
      local near = math.min(a, b)
      i = near < 1 and 6.8 + (rand() - 0.5) or near < 1.8 and 4.6 or 1.4 + rand() * 0.8
    end
    girder:drawPixel(x, y, col(V, i))
  end
end
keep(girder, MACHINE, "girder")
local cap = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local edge = math.min(x, y, 15 - x, 15 - y)
    cap:drawPixel(x, y, col(V, (edge == 0 and 4 or edge < 3 and 6.6 or edge == 3 and 3 or 4.6) + (rand() - 0.5) * 1.4))
  end
end
keep(cap, MACHINE, "girder_end")

-- A grille: upright brass bars four apart, so they run on however many blocks tall
local grille = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local bar = x % 4
    if bar == 3 then grille:drawPixel(x, y, col(V, 1.4 + rand() * 0.7))
    else grille:drawPixel(x, y, col(BR, ({ 5.2, 4.2, 2.6 })[bar + 1] + (rand() - 0.5) * 1.3 - (y % 16 == 0 and 1 or 0))) end
  end
end
keep(grille, MACHINE, "grille")

-- A lens gone dark: violet glass with nothing behind it, long streaks running on across it
reseed(800)
local lens, glass = Image(16, 16, ColorMode.RGB), noise(16, 16, 8)
for y = 0, 15 do
  for x = 0, 15 do
    lens:drawPixel(x, y, col(LENS, 2.6 + (glass(x, y) - 0.5) * 2 + ((x + y) % 16 < 2 and 1.6 or 0) + (rand() - 0.5) * 0.6))
  end
end
keep(lens, MACHINE, "lens")

-- The felled machines' sheet, 256 across in swatches of 64
local ENTITY = "src/main/resources/assets/voidheart/textures/entity/"
app.fs.makeAllDirectories(ENTITY .. "palatine/")
local sheet = load(ENTITY .. "shores/felled_mess.png")
local function tile(x0, y0, across, down, pick)
  for by = 0, down - 1 do
    for bx = 0, across - 1 do sheet:drawImage(made[pick(bx, by)], Point(x0 + bx * 16, y0 + by * 16)) end
  end
end
tile(0, 192, 8, 4, function(x, y) return "plate_" .. x .. "_" .. y end)
tile(128, 192, 4, 4, function() return "grille" end)
tile(192, 192, 4, 4, function(x, y) return "torn_" .. 1 + (x * 3 + y * 5 + x * y) % 4 end)
-- Track: links eight across the belt's run, a cleat on each and a pin between, worn bright along its edges and clogged with stone dust
reseed(41)
local T = ramp({ "#0B0B0C", "#121314", "#1A1B1D", "#232528", "#2D3034", "#393D42", "#474C52", "#575D63" })
local clog = noise(64, 64, 16)
for y = 0, 63 do
  for x = 0, 63 do
    local at, side = y % 8, math.min(x % 32, 31 - x % 32)
    local shade = at == 0 and 1 or at == 1 and 6 or at <= 3 and 5 or at == 7 and 2 or 3.4
    if at >= 1 and at <= 3 and side < 2 then shade = shade + 1.5 end
    if x % 32 == 0 then shade = 1 end
    local dust = clog(x, y)
    local c = col(T, shade + (rand() - 0.5) * 1.4)
    if dust > 0.62 and at > 3 then c = col(B, 5.5 + dust * 3 + (rand() - 0.5) * 2) elseif dust < 0.24 and rand() < 0.6 then c = col(RUST, 1.5 + rand() * 2) end
    sheet:drawPixel(192 + x, 128 + y, c)
  end
end
save(sheet, ENTITY .. "palatine/kernacian_wreck.png")

-- The strongbox in the greatest one's chest: pewter plate strapped in brass, its lock before and its lid
reseed(77)
for _, name in ipairs({ "casket", "casket_front", "casket_top" }) do
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local shade = 4.4 + (rand() - 0.5) * 1.6 + (y % 5 == 0 and -1.6 or 0) + (y % 5 == 1 and 0.8 or 0)
      local c = col(P, shade)
      if x == 2 or x == 3 or x == 12 or x == 13 then c = col(BR, (x % 2 == (x < 8 and 0 or 0) and 5 or 3.6) + (rand() - 0.5) * 1.2) end
      if name ~= "casket_top" and (y == 0 or y == 15 or y == 5) then c = col(P, 1.6 + rand()) end
      if name == "casket_front" and x >= 6 and x <= 9 and y >= 6 and y <= 11 then
        c = (x == 7 or x == 8) and y >= 8 and y <= 9 and col(LENS, 1) or col(BR, 5.5 - (y - 6) * 0.5 + (rand() - 0.5))
      end
      if rand() < 0.03 then c = col(RUST, 1 + rand() * 3) end
      img:drawPixel(x, y, c)
    end
  end
  keep(img, MACHINE, name)
end

-- Items, drawn from rows of letters: a pylon's core in what is left of its cradle, and a spike with its ring and its lit head
local ITEM = "src/main/resources/assets/voidheart/textures/item/"
local INKS = {
  k = "#0E0A14", d = "#22262B", i = "#3B4148", s = "#6E767E", w = "#A6AEB5", b = "#52391A", c = "#8A6530", g = "#C39A4C",
  p = "#2A0F5C", v = "#5B22A8", l = "#8A3DF0", t = "#BFA9E8", o = "#F1E9FF",
}
local function item(name, rows)
  local img = Image(16, 16, ColorMode.RGB)
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local ink = INKS[row:sub(x, x)]
      if ink then img:drawPixel(x - 1, y - 1, hex(ink)) end
    end
  end
  save(img, ITEM .. name .. ".png")
end
item("disruption_core", {
  "................",
  ".....gcb........",
  "...ggc..bb......",
  "..gc..kk..b.....",
  "..c..kltk....d..",
  ".gc.kltovk..is..",
  ".c.klttolvk.bi..",
  ".c.kltoolvvk.c..",
  ".c.kvltolvpk.c..",
  ".bb.kvllvpk.cb..",
  "..b..kvvpk..c...",
  "..id..kpk..cb...",
  "..sid..k..cb....",
  "....bb..ccb.....",
  "......bbb.......",
  "................",
})
item("disruption_spike", {
  "................",
  "..........cg....",
  ".........c.kk...",
  "........c.klok..",
  "........bkltvkg.",
  "........kvlvk.c.",
  "........ikpk.c..",
  ".......sib.bb...",
  "......cgb.......",
  ".....sicb.......",
  "....wsi.........",
  "...wsi..........",
  "..wsi...........",
  "..si............",
  ".w..............",
  "................",
})

-- Samples: ten blocks by ten of each kind, laid as the game lays them
if app.params["board"] then
  local kinds = {
    function(x, y) return "plate_" .. x % 8 .. "_" .. y % 4 end,
    function() return "torn_" .. ({ 1, 1, 1, 1, 2, 2, 3, 4 })[1 + math.floor(rand() * 8)] end,
    function() return "cracked_" .. ({ 1, 1, 1, 2, 2, 3, 4 })[1 + math.floor(rand() * 7)] end,
    function() return "scorched_" .. 1 + math.floor(rand() * 4) end,
    function(x) return x % 3 == 0 and "girder" or x % 3 == 1 and "grille" or "lens" end,
    function(x, y) return y % 3 == 0 and "light_dark_3" or y % 3 == 1 and "glyph_dark_" .. 1 + math.floor(rand() * 14) or "cracked_1" end,
  }
  local board = Image(3 * 168, 2 * 168, ColorMode.RGB)
  board:clear(pc.rgba(255, 0, 255, 255))
  for k, pick in ipairs(kinds) do
    for by = 0, 9 do
      for bx = 0, 9 do
        board:drawImage(made[pick(bx, by)], Point(((k - 1) % 3) * 168 + bx * 16, ((k - 1) // 3) * 168 + by * 16))
      end
    end
  end
  board:resize(board.width * 3, board.height * 3)
  save(board, app.params["board"])
end
