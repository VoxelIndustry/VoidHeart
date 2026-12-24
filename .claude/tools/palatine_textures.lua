-- Draws the palatine halls' materials: dark granular ashlar in an 8x4 block module (ashlar_<column>_<row>), the dressed stone carvings are cut in,
-- a frieze of the halls' own glyphs (glyph_<k>, upright glyph_col_<k>, each with a _glow overlay of its lit strokes), raised bands outlined by lit
-- grooves for every join of a face (carved_<ports>, ports 1 left, 2 right, 4 top, 8 bottom, with carved_<ports>_glow), the same bands cut
-- dark (carved_dark_<ports>), a stele's climbing script (script_<k>, animated), reeded stone, malachite in a 4x4 module, steel in 2x2 panels, three mosaics in four variants each, the socket in its
-- lit cartouche and its hollow kindled (socket_kindled, laid over it by the client), a lampadarium's lamp kindled (lamp_kindled, a 48x48 face of its whole body, laid over its glass by the client), the light strips for every join of a face (light_<ports>, a filament in dark glass, with light_<ports>_glow), obsidian glass and
-- the conduits'.
-- Params: out=<dir> (textures/block/palatine), optional boards=<dir> for 10x10 samples, a wall elevation and a floor, each lit and in the dark
local out = app.params["out"]
local boards = app.params["boards"]
local pc = app.pixelColor

local seed = 7
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local function ramp(list)
  local r = {}
  for i, h in ipairs(list) do r[i] = hex(h) end
  return r
end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(r, index) return r[clamp(math.floor(index + 0.5), 1, #r)] end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Basalt: a dark greywacke, cool and faintly green, granular, with pale flecks
local B = ramp({ "#060809", "#0A0D0E", "#0E1213", "#121718", "#161C1D", "#1B2223", "#212929", "#283131", "#303A3A", "#3A4545", "#475353" })
local BASE = 5
-- The glow in carved channels, dim to bright: a low, mossy green that reads as light in the dark without glaring
local G = ramp({ "#0B3122", "#0F422E", "#14563B", "#1A6B49", "#228257", "#3A9A6E" })
-- A light strip's filament, dim to bright, and the dark glass it is threaded through
local FILAMENT = ramp({ "#0C3626", "#124A34", "#1A6447", "#227E59", "#2E966B" })
local HOUSING = ramp({ "#020504", "#040A08", "#06100D", "#0A1915", "#0F241D" })
-- Malachite, deep to vivid
local M = ramp({ "#021A0C", "#042513", "#07321A", "#0B4123", "#10552E", "#176C3B", "#20884B", "#2FA65E" })
-- Gunmetal, the living metal of trims and jambs
local GM = ramp({ "#0B0D0F", "#111417", "#171B1F", "#1E2328", "#262C32", "#30383F", "#3E4851", "#56626C", "#7D8B95" })
-- Mosaic tesserae
local TB = ramp({ "#0A0D0E", "#101415", "#161B1C", "#1C2323", "#232B2B", "#2C3535" })
local TS = ramp({ "#1B2323", "#222B2B", "#293333", "#313C3C", "#3A4646", "#465353" })
local TG = ramp({ "#08402A", "#0C5536", "#126C45", "#198656", "#22A26A", "#36C083" })
local GROUT = hex("#030404")
local GLASS = ramp({ "#020404", "#040908", "#07120F", "#0B1D18", "#123128" })

local T = {}   -- textures by name
local E = {}   -- their glowing pixels, if any

local function newImage(w, h, fill)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(fill or CLEAR)
  return img
end

local function save(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end

-- Smooth value noise wrapping every pw by ph pixels
local function noise(pw, ph, cell)
  local nx, ny = pw // cell, ph // cell
  local lattice = {}
  for j = 0, ny - 1 do
    lattice[j] = {}
    for i = 0, nx - 1 do lattice[j][i] = rand() end
  end
  local function at(i, j) return lattice[j % ny][i % nx] end
  return function(x, y)
    local fx, fy = x / cell, y / cell
    local i0, j0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i0, fy - j0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

-- Granular stone shade at a pixel: a slow cloud, grain, and pale flecks and dark pits now and then
local function grainy(cloud, grain, x, y, base)
  local i = base + (cloud(x, y) - 0.5) * 0.9 + (grain(x, y) - 0.5) * 0.7 + (rand() - 0.5) * 0.55
  local r = rand()
  if r < 0.022 then i = i + 2.4 elseif r < 0.036 then i = i - 1.8 end
  return i
end

local function tileOf(source, column, row)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do img:drawPixel(x, y, source:getPixel(column * 16 + x, row * 16 + y)) end
  end
  return img
end

-- Ashlar: courses two blocks high, stones of five and three blocks then four and four in the next course, an 8x4 block module whose tile a block
-- picks from its position. Each stone has its own tone; edges are dressed, lit along the top and left.
local function ashlar()
  reseed(101)
  local W, H = 128, 64
  local img = newImage(W, H)
  local cloud = noise(W, H, 16)
  local grain = noise(W, H, 2)
  local courses = { { j1 = 0, j2 = 80, tones = { 0.15, -0.5 } }, { j1 = 40, j2 = 104, tones = { 0.45, -0.2 } } }
  for y = 0, H - 1 do
    local course = courses[y < 32 and 1 or 2]
    local dy = y % 32
    for x = 0, W - 1 do
      local stone, dx, len
      if x >= course.j1 and x < course.j2 then
        stone, dx, len = 1, x - course.j1, course.j2 - course.j1
      else
        stone, dx, len = 2, (x - course.j2) % W, W - (course.j2 - course.j1)
      end
      local i = grainy(cloud, grain, x, y, BASE + course.tones[stone])
      if dy == 0 or dx == 0 then
        i = 1
      elseif dy == 1 then
        i = i + 1.4
      elseif dx == 1 then
        i = i + 0.8
      elseif dy == 31 then
        i = i - 1.3
      elseif dx == len - 1 then
        i = i - 0.9
      end
      img:drawPixel(x, y, col(B, i))
    end
  end
  for row = 0, 3 do
    for column = 0, 7 do T["ashlar_" .. column .. "_" .. row] = tileOf(img, column, row) end
  end
  return img
end

-- Dressed stone with no joint, the ground the carvings are cut in, as shade indexes
local function dressed(s)
  reseed(s)
  local cloud = noise(16, 16, 8)
  local grain = noise(16, 16, 2)
  local grid = {}
  for y = 0, 15 do
    grid[y] = {}
    for x = 0, 15 do grid[y][x] = grainy(cloud, grain, x, y, BASE + 0.3) end
  end
  return grid
end

local function paint(grid, glow)
  local img = newImage(16, 16)
  local lit = glow and newImage(16, 16) or nil
  for y = 0, 15 do
    for x = 0, 15 do
      local v = grid[y][x]
      if type(v) == "number" then
        img:drawPixel(x, y, col(B, v))
      else
        img:drawPixel(x, y, v[1])
        if lit and v.glow then lit:drawPixel(x, y, v[1]) end
      end
    end
  end
  return img, lit
end

-- Glyphs of the halls' own script, seven wide and eight tall: stems, cups, eyes, steps and combs
local GLYPHS = {
  { "#.....#", "#.....#", ".#...#.", "..###..", "...#...", "...#...", "...#...", ".#####." },
  { "...#...", "..#.#..", ".#.#.#.", "..#.#..", "...#...", "...#...", "..###..", "...#..." },
  { "#######", "#.....#", "#.###.#", "#.#.#.#", "#.###.#", "#.....#", "#######", "...#..." },
  { "#.#.#..", "#.#.#..", "#.#.#..", "#######", "....#..", "....#..", "....#..", "..###.." },
  { "#.....#", ".#...#.", "..#.#..", "...#...", "#.....#", ".#...#.", "..#.#..", "...#..." },
  { "...#...", "..###..", "..#.#..", ".##.##.", ".#...#.", "##...##", "#.....#", "#######" },
  { "..###..", ".#...#.", ".#...#.", "..###..", "...#...", ".#####.", "...#...", "...#..." },
  { "#######", "......#", ".####.#", ".#..#.#", ".#....#", ".######", ".......", "#######" },
  { "..###..", ".#...#.", "#.....#", "#..#..#", "...#...", "..###..", "...#...", "...#..." },
  { "#######", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#######", "......." },
  { "...#...", ".#.#.#.", "...#...", ".#.#.#.", "...#...", ".#.#.#.", "...#...", ".#####." },
  { "##...##", "#.#.#.#", "#..#..#", "#.....#", "#.....#", ".#...#.", "..#.#..", "...#..." },
  { "...#...", "...#...", "#######", "...#...", "..#.#..", ".#...#.", "#.....#", "......." },
  { ".#####.", "#.....#", "#.#.#.#", "#.....#", ".#####.", "...#...", ".#.#.#.", "...#..." },
}

local function isStroke(g, x, y)
  local gx, gy = x - 4, y - 4
  if gy < 0 or gy > 7 or gx < 0 or gx > 6 then return false end
  return g[gy + 1]:sub(gx + 1, gx + 1) == "#"
end

-- A block of a glyph frieze: an incised line along its top and foot that runs on across the band, one glyph cut between them, its strokes lit
local function glyphTile(g, s, lit, vertical)
  local grid = dressed(s)
  for k = 0, 15 do
    local function at(a, v)
      if vertical then grid[k][a] = v(grid[k][a]) else grid[a][k] = v(grid[a][k]) end
    end
    at(0, function(v) return v - 0.6 end)
    at(1, function() return 1 end)
    at(2, function(v) return v + 1.2 end)
    at(13, function(v) return v - 0.6 end)
    at(14, function() return 1 end)
    at(15, function(v) return v + 1.2 end)
  end
  if g then
    for y = 2, 13 do
      for x = 2, 13 do
        if not isStroke(g, x, y) then
          local near = false
          for oy = -1, 1 do
            for ox = -1, 1 do
              if isStroke(g, x + ox, y + oy) then near = true end
            end
          end
          if near then grid[y][x] = grid[y][x] - 1.6 end
          if isStroke(g, x - 1, y - 1) and not lit then grid[y][x] = grid[y][x] + 2.6 end
        end
      end
    end
    for y = 3, 12 do
      for x = 0, 15 do
        if isStroke(g, x, y) then
          if lit then
            local n = 0
            for _, o in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
              if isStroke(g, x + o[1], y + o[2]) then n = n + 1 end
            end
            grid[y][x] = { col(G, n >= 3 and 5 or 3.6 + (rand() < 0.2 and 1 or 0)), glow = true }
          else
            grid[y][x] = 0.6
          end
        end
      end
    end
  end
  return paint(grid, lit)
end

-- Distance from a pixel's centre to a segment, and its offset from the nearest point
local function segment(px, py, ax, ay, bx, by)
  local vx, vy = bx - ax, by - ay
  local t = clamp(((px - ax) * vx + (py - ay) * vy) / (vx * vx + vy * vy), 0, 1)
  local dx, dy = px - (ax + t * vx), py - (ay + t * vy)
  return math.sqrt(dx * dx + dy * dy), dx, dy
end

-- A carved band tile: a raised band from the middle of each open side to the middle, chamfered at a bend, rounded where it ends, outlined by a
-- groove each side, so bands run on from block to block and outline each other where they meet. Ports: 1 left, 2 right, 4 top, 8 bottom. Lit,
-- the outlining grooves glow.
local PORT = { [1] = { 0, 8, -1, 0 }, [2] = { 16, 8, 1, 0 }, [4] = { 8, 0, 0, -1 }, [8] = { 8, 16, 0, 1 } }
local BAND = 3.4
local function channelTile(ports, s, lit)
  local grid = dressed(s)
  local open = {}
  for _, bit in ipairs({ 1, 2, 4, 8 }) do
    if ports & bit ~= 0 then open[#open + 1] = bit end
  end
  if #open == 0 then return paint(grid, lit) end
  local paths = {}
  local straight = (ports == 3) or (ports == 12)
  if #open == 2 and not straight then
    local a, b = PORT[open[1]], PORT[open[2]]
    paths[1] = { { a[1], a[2] }, { 8 + 3 * a[3], 8 + 3 * a[4] }, { 8 + 3 * b[3], 8 + 3 * b[4] }, { b[1], b[2] } }
  else
    for _, bit in ipairs(open) do
      local a = PORT[bit]
      paths[#paths + 1] = { { a[1], a[2] }, { 8, 8 } }
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5, y + 0.5
      local best, bdx, bdy = 99, 0, 0
      for _, path in ipairs(paths) do
        for k = 1, #path - 1 do
          local d, dx, dy = segment(px, py, path[k][1], path[k][2], path[k + 1][1], path[k + 1][2])
          if d < best then best, bdx, bdy = d, dx, dy end
        end
      end
      local facing = 0
      if best > 0.01 then facing = (-bdx - bdy) / best end
      local edge = best - BAND
      if math.abs(edge) < 0.75 then
        if lit then
          grid[y][x] = { col(G, 2.6 + (rand() < 0.15 and 1 or 0)), glow = true }
        else
          grid[y][x] = 0.7 + (edge > 0 and facing < 0 and 1.0 or 0)
        end
      elseif edge < 0 then
        grid[y][x] = grid[y][x] + 0.9 + (edge > -1.6 and facing * 0.9 or 0)
      elseif edge < 1.6 then
        grid[y][x] = grid[y][x] - 0.5
      end
    end
  end
  return paint(grid, lit)
end

-- Reeded stone: four reeds a block, each lit on its left flank, streaked along its length
local function reeded()
  reseed(201)
  local streak = noise(16, 16, 8)
  local img = newImage(16, 16)
  local shade = { 2.0, 7.0, 5.8, 4.2 }
  for y = 0, 15 do
    for x = 0, 15 do
      local i = shade[x % 4 + 1] + (streak(x * 4, y // 1) - 0.5) * 0.8 + (rand() - 0.5) * 0.5
      if rand() < 0.015 then i = i + 1.8 end
      img:drawPixel(x, y, col(B, i))
    end
  end
  T.reeded = img
end

-- Malachite: banded green stone in a 4x4 block module, its bands bending round eyes
local function malachite()
  reseed(301)
  local W = 64
  local img = newImage(W, W)
  local n1 = noise(W, W, 32)
  local n2 = noise(W, W, 16)
  local n3 = noise(W, W, 8)
  for y = 0, W - 1 do
    for x = 0, W - 1 do
      -- each band fades from a dark hairline to its pale edge, as malachite's growth rings do, every third one a little paler
      local f = n1(x, y) * 1.0 + n2(x, y) * 0.45 + n3(x, y) * 0.12
      local t = f * 22
      local band = math.floor(t)
      local fr = t - band
      local i = 1.6 + fr * 3.6 + (band % 3 == 0 and 0.8 or 0) + (rand() - 0.5) * 0.3
      if fr < 0.1 then i = 1 end
      img:drawPixel(x, y, col(M, i))
    end
  end
  for row = 0, 3 do
    for column = 0, 3 do T["malachite_" .. column .. "_" .. row] = tileOf(img, column, row) end
  end
end

-- Gunmetal: plates two blocks square, a recessed seam, a bright edge on the lit side, a few slots
local function gunmetal()
  reseed(401)
  local W = 32
  local img = newImage(W, W)
  local brush = noise(W, W, 4)
  for y = 0, W - 1 do
    for x = 0, W - 1 do
      local i = 4.4 + (brush(x, y * 0.25) - 0.5) * 0.7 + (rand() - 0.5) * 0.3 + (x + y) / W * 0.6
      if x == 0 or y == 0 then
        i = 1
      elseif x == 1 or y == 1 then
        i = 8.4
      elseif x == W - 1 or y == W - 1 then
        i = 2.6
      end
      img:drawPixel(x, y, col(GM, i))
    end
  end
  for row = 0, 1 do
    for column = 0, 1 do T["metal_" .. column .. "_" .. row] = tileOf(img, column, row) end
  end
end

-- Mosaic: square tesserae three pixels across with a grout line, on a 4-pixel grid that runs on from block to block, each tessera its own
-- tone, a corner chipped now and then, a gloss pixel at its lit corner
local function mosaic(name, r, base, s, split)
  reseed(s)
  -- the grout is a shade under the darkest tessera, so a floor reads as one surface from afar rather than a field of dots
  local g = r[1]
  local img = newImage(16, 16, pc.rgba(pc.rgbaR(g) * 2 // 3, pc.rgbaG(g) * 2 // 3, pc.rgbaB(g) * 2 // 3, 255))
  for ty = 0, 3 do
    for tx = 0, 3 do
      local chip = rand() < 0.3 and math.floor(rand() * 4) or -1
      local tone = base + (rand() - 0.5) * 1.1
      local greenTone = 3 + (rand() - 0.5) * 1.1
      for py = 0, 2 do
        for px = 0, 2 do
          local corner = (px == 0 and py == 0 and 0) or (px == 2 and py == 0 and 1) or (px == 0 and py == 2 and 2) or (px == 2 and py == 2 and 3) or -1
          local x, y = tx * 4 + px, ty * 4 + py
          local useRamp, t = r, tone
          local draw = corner ~= chip
          if split then
            -- green below the diagonal from top left to bottom right, black above, the tesserae on it cut in two
            if tx < ty or (tx == ty and px < py) then useRamp, t = TG, greenTone end
            if tx == ty and px == py then draw = false end
          end
          if draw then
            local i = t + (rand() - 0.5) * 0.5
            if px == 0 and py == 0 then i = i + 0.5 elseif px == 2 and py == 2 then i = i - 0.4 end
            img:drawPixel(x, y, col(useRamp, i))
          end
        end
      end
    end
  end
  T[name] = img
end

-- The empty socket in a cartouche: a rounded groove, lit, round a faceted hollow
local function socket()
  local grid = dressed(501)
  local FACET = ramp({ "#030505", "#06100D", "#0A1C16", "#103024", "#1A4A37" })
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5 - 8, y + 0.5 - 8
      local ex, ey = math.max(0, math.abs(px) - 3.0), math.max(0, math.abs(py) - 4.0)
      local ring = math.sqrt(ex * ex + ey * ey)
      if ring > 2.3 and ring < 3.6 then
        grid[y][x] = { col(G, 3.5), glow = true }
      elseif ring > 1.7 and ring <= 2.3 or ring >= 3.6 and ring < 4.3 then
        grid[y][x] = grid[y][x] - 1.4
      end
      local d = math.abs(px) + math.abs(py) * 0.8
      if d <= 4.6 then
        local index
        if d > 3.9 then
          index = 5
        elseif d < 1.6 then
          index = 1
        else
          local litSide = (px < 0 and 1 or 0) + (py < 0 and 1 or 0)
          index = 1.5 + litSide + (d - 1.6) / 3
        end
        grid[y][x] = { col(FACET, index) }
      end
    end
  end
  T.socket, E.socket = paint(grid, true)
  -- the facets are not lit, only the ring
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5 - 8, y + 0.5 - 8
      if math.abs(px) + math.abs(py) * 0.8 <= 4.6 then E.socket:drawPixel(x, y, CLEAR) end
    end
  end
  -- Kindled: the hollow filled with light from deep inside, laid additively over the socket while a shard of what sat in it is near. The heart is
  -- brightest, the facets on its lit side next, each dimming toward the rim, and nothing outside the hollow
  local KINDLE = ramp({ "#0B3122", "#0F422E", "#14563B", "#1A6B49", "#228257", "#3A9A6E", "#4FAF82" })
  local kindled = Image(16, 16, ColorMode.RGB)
  kindled:clear(CLEAR)
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5 - 8, y + 0.5 - 8
      local d = math.abs(px) + math.abs(py) * 0.8
      if d <= 4.6 then
        local index
        if d < 1.6 then
          index = 7
        else
          local litSide = (px < 0 and 1 or 0) + (py < 0 and 1 or 0)
          index = 3.4 + litSide * 0.8 - (d - 1.6) / 3.0 * 2.4
        end
        kindled:drawPixel(x, y, col(KINDLE, index))
      end
    end
  end
  T.socket_kindled = kindled
end

-- A light strip: a slot of dark glass with a fine filament threaded from the middle of each side that joins another strip to the middle, bent
-- round a corner and ending in a bead where it stops. A face with a run straight through it takes the joins across it for strips laid beside it,
-- so a wide strip draws parallel lines, and a face with runs through it both ways lies inside a field of strips and is dark glass alone, so a
-- field draws its outline. Ports: 1 left, 2 right, 4 top, 8 bottom.
local FILAMENT_CORE = 1.05
local FILAMENT_HALO = 2.1
local function strip(ports)
  reseed(1000 + ports)
  local img = newImage(16, 16)
  local lit = newImage(16, 16)
  local cloud = noise(16, 16, 8)
  local across, along = ports & 3 == 3, ports & 12 == 12
  local paths = {}
  local open = {}
  for _, bit in ipairs({ 1, 2, 4, 8 }) do
    if ports & bit ~= 0 then open[#open + 1] = bit end
  end
  if across and along then
    open = {}
  elseif across then
    paths[1] = { { 0, 8 }, { 16, 8 } }
  elseif along then
    paths[1] = { { 8, 0 }, { 8, 16 } }
  elseif #open == 2 then
    local a, b = PORT[open[1]], PORT[open[2]]
    paths[1] = { { a[1], a[2] }, { 8 + 3 * a[3], 8 + 3 * a[4] }, { 8 + 3 * b[3], 8 + 3 * b[4] }, { b[1], b[2] } }
  elseif #open == 1 then
    local a = PORT[open[1]]
    paths[1] = { { a[1], a[2] }, { 8, 8 } }
  end
  local bead = not across and not along and #open <= 1
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5, y + 0.5
      local d = 99
      for _, path in ipairs(paths) do
        for k = 1, #path - 1 do
          d = math.min(d, (segment(px, py, path[k][1], path[k][2], path[k + 1][1], path[k + 1][2])))
        end
      end
      if bead then d = math.min(d, math.sqrt((px - 8) ^ 2 + (py - 8) ^ 2) - 0.6) end
      if d < FILAMENT_CORE then
        local c = col(FILAMENT, 3.6 + (rand() < 0.12 and 1 or 0) - (rand() < 0.1 and 1 or 0))
        img:drawPixel(x, y, c)
        lit:drawPixel(x, y, c)
      elseif d < FILAMENT_HALO then
        img:drawPixel(x, y, col(FILAMENT, 1))
      else
        local streak = ((x + 2 * y) % 11 == 0) and 1 or 0
        img:drawPixel(x, y, col(HOUSING, 2 + (cloud(x, y) - 0.5) * 2 + streak))
      end
    end
  end
  T["light_" .. ports], E["light_" .. ports] = img, lit
end

-- Obsidian glass: black and glossy, faintly translucent, a green depth in long diagonal streaks that run on across a pane of many blocks; the
-- conduits' is darker and ribbed
local CONDUIT_GLASS = ramp({ "#020605", "#04100C", "#071C15", "#0D2E22", "#165038" })
local function glass(name, r, alpha, streakEvery, ribs)
  reseed(23)
  local img = newImage(16, 16)
  local cloud = noise(16, 16, 8)
  for y = 0, 15 do
    for x = 0, 15 do
      local streak = ((x + 2 * y) % streakEvery == 0) and 1 or 0
      local rib = ribs and ((x % 4 == 0) and -0.8 or (x % 4 == 2 and 0.5 or 0)) or 0
      local c = col(r, 2 + (cloud(x, y) - 0.5) * 1.2 + streak * 1.6 + rib)
      img:drawPixel(x, y, pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), clamp(alpha + streak * 18 + math.floor(rib * 10), 0, 255)))
    end
  end
  T[name] = img
end

-- A lampadarium's lamp kindled: one face of its body, three blocks wide, as a lamp hung lit shows it, a filament round it half a block in, over dark
-- glass in which a light has woken, in flat steps from its heart out whose edges wander
local WOKEN = ramp({ "#040908", "#06120E", "#091C15", "#0D291E", "#123829", "#184A36", "#1F5F45", "#28795A" })
local function lampKindled()
  reseed(41)
  local size = 48
  local img = newImage(size, size)
  local cloud = noise(size, size, 8)
  for y = 0, size - 1 do
    for x = 0, size - 1 do
      local px, py = x + 0.5 - size / 2, y + 0.5 - size / 2
      -- A square ring with its corners rounded by 3
      local qx, qy = math.abs(px) - 13, math.abs(py) - 13
      local d = math.abs(math.sqrt(math.max(qx, 0) ^ 2 + math.max(qy, 0) ^ 2) + math.min(math.max(qx, qy), 0) - 3)
      if d < FILAMENT_CORE then
        img:drawPixel(x, y, col(FILAMENT, 4.4 + (rand() < 0.14 and 1 or 0) - (rand() < 0.1 and 1 or 0)))
      elseif d < FILAMENT_HALO then
        img:drawPixel(x, y, col(FILAMENT, 2))
      else
        local r = math.sqrt(px * px + py * py) + (cloud(x, y) - 0.5) * 7
        local streak = ((x + 2 * y) % 9 == 0) and 0.6 or 0
        img:drawPixel(x, y, col(WOKEN, 8.4 - r / 3.3 + streak))
      end
    end
  end
  T.lamp_kindled = img
end

-- Draw everything

ashlar()
for i = 1, 4 do T["dressed_" .. i] = paint(dressed(600 + i)) end
for k, g in ipairs(GLYPHS) do
  T["glyph_" .. k], E["glyph_" .. k] = glyphTile(g, 700 + k, true)
  T["glyph_col_" .. k], E["glyph_col_" .. k] = glyphTile(g, 700 + k, true, true)
end
T.glyph_blank = glyphTile(nil, 799, false)
T.glyph_col_blank = glyphTile(nil, 798, false, true)
for ports = 0, 15 do
  T["carved_" .. ports], E["carved_" .. ports] = channelTile(ports, 800 + ports, ports ~= 0)
  T["carved_dark_" .. ports] = channelTile(ports, 800 + ports, false)
end
reeded()
malachite()
gunmetal()
for v = 1, 4 do
  mosaic("mosaic_black_" .. v, TB, 3, 900 + v)
  mosaic("mosaic_slate_" .. v, TS, 3, 910 + v)
  mosaic("mosaic_green_" .. v, TG, 3, 920 + v)
end
socket()
for ports = 0, 15 do strip(ports) end
glass("glass", GLASS, 214, 9, false)
glass("conduit", CONDUIT_GLASS, 200, 13, true)
lampKindled()

local function lit(img)
  for px in img:pixels() do
    if pc.rgbaA(px()) > 0 then return true end
  end
  return false
end
-- A glow overlay is drawn translucent (its models force it) and mipmapped by the mean rather than as a cutout, so a lit line seen from afar fades
-- with the share of the pixel it covers instead of breaking into texels that flicker in and out as the camera moves. Its clear texels take the
-- colour of the nearest lit one, so the mean darkens a line only by its alpha.
local GLOW_META = '{\n  "texture": {\n    "mipmap_strategy": "mean"\n  }\n}\n'
local function saveGlow(img, path)
  local filled = Image(img.width, img.height, ColorMode.RGB)
  for y = 0, img.height - 1 do
    for x = 0, img.width - 1 do
      local v = img:getPixel(x, y)
      if pc.rgbaA(v) == 0 then
        local best, bestD = nil, math.huge
        for ly = 0, img.height - 1 do
          for lx = 0, img.width - 1 do
            local l = img:getPixel(lx, ly)
            local d = math.abs(lx - x) + math.abs(ly - y)
            if pc.rgbaA(l) > 0 and d < bestD then best, bestD = l, d end
          end
        end
        v = pc.rgba(pc.rgbaR(best), pc.rgbaG(best), pc.rgbaB(best), 0)
      end
      filled:drawPixel(x, y, v)
    end
  end
  save(filled, path)
  local meta = assert(io.open(path .. ".mcmeta", "wb"))
  meta:write(GLOW_META)
  meta:close()
end
for name, img in pairs(T) do
  save(img, out .. "/" .. name .. ".png")
  if E[name] and lit(E[name]) then saveGlow(E[name], out .. "/" .. name .. "_glow.png") end
end
mosaic("mosaic_split", TB, 3, 930, true)

-- A stele's script, climbing: one strip of glyphs and blanks SCRIPT_CELLS blocks long, every block of a column showing its own block of it, counted
-- up from the strip's foot (script_1 the lowest), and each frame the whole strip a pixel higher, so the glyphs run on from block to block without a
-- seam. Only the lit strokes are drawn, laid over the still stone.
local SCRIPT_CELLS = 16
local SCRIPT_FRAME_TICKS = 4
local SCRIPT_ORDER = { 6, 2, 11, 0, 4, 13, 8, 1, 10, 7, 3, 0, 14, 5, 9, 12 }
local function script()
  reseed(47)
  local length = SCRIPT_CELLS * 16
  local color, alpha = {}, {}
  for y = 0, length - 1 do
    local g = GLYPHS[SCRIPT_ORDER[y // 16 + 1]]
    color[y], alpha[y] = {}, {}
    for x = 0, 15 do
      if g and isStroke(g, x, y % 16) then
        local n = 0
        for _, o in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
          if isStroke(g, x + o[1], y % 16 + o[2]) then n = n + 1 end
        end
        color[y][x], alpha[y][x] = col(G, n >= 3 and 5 or 3.6 + (rand() < 0.2 and 1 or 0)), 255
      end
    end
  end
  -- Clear texels take the nearest stroke's colour, as the other glows' do
  local filled = {}
  for y = 0, length - 1 do
    filled[y] = {}
    for x = 0, 15 do
      local best, bestD = color[y][x], color[y][x] and 0 or math.huge
      if not best then
        for oy = -20, 20 do
          for lx = 0, 15 do
            local l = color[(y + oy) % length][lx]
            local d = math.abs(lx - x) + math.abs(oy)
            if l and d < bestD then best, bestD = l, d end
          end
        end
      end
      best = best or G[4]
      filled[y][x] = pc.rgba(pc.rgbaR(best), pc.rgbaG(best), pc.rgbaB(best), alpha[y][x] or 0)
    end
  end
  for cell = 1, SCRIPT_CELLS do
    local img = newImage(16, 16 * length)
    for frame = 0, length - 1 do
      for y = 0, 15 do
        local row = ((SCRIPT_CELLS - cell) * 16 + frame + y) % length
        for x = 0, 15 do img:drawPixel(x, frame * 16 + y, filled[row][x]) end
      end
    end
    local path = out .. "/script_" .. cell .. ".png"
    save(img, path)
    local meta = assert(io.open(path .. ".mcmeta", "wb"))
    meta:write('{\n  "animation": {\n    "frametime": ' .. SCRIPT_FRAME_TICKS .. '\n  },\n  "texture": {\n    "mipmap_strategy": "mean"\n  }\n}\n')
    meta:close()
  end
end
script()

if not boards then return end

-- Boards: block grids composed from the tiles, drawn as seen lit and in the halls' dark (glowing pixels kept, the rest dimmed)

local function rotate(img, quarter)
  local r = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local sx, sy = x, y
      for _ = 1, quarter do sx, sy = sy, 15 - sx end
      r:drawPixel(x, y, img:getPixel(sx, sy))
    end
  end
  return r
end

local function board(w, h, pick)
  local img = newImage(w * 16, h * 16)
  local glow = newImage(w * 16, h * 16)
  for by = 0, h - 1 do
    for bx = 0, w - 1 do
      local name, quarter = pick(bx, by)
      local t, e = T[name], E[name]
      assert(t, "no tile " .. tostring(name))
      if quarter and quarter > 0 then
        t = rotate(t, quarter)
        if e then e = rotate(e, quarter) end
      end
      img:drawImage(t, Point(bx * 16, by * 16))
      if e then glow:drawImage(e, Point(bx * 16, by * 16)) end
    end
  end
  return img, glow
end

local function dark(img, glow, factor)
  local d = newImage(img.width, img.height)
  for y = 0, img.height - 1 do
    for x = 0, img.width - 1 do
      local g = glow:getPixel(x, y)
      if pc.rgbaA(g) > 0 then
        d:drawPixel(x, y, g)
      else
        local c = img:getPixel(x, y)
        d:drawPixel(x, y, pc.rgba(math.floor(pc.rgbaR(c) * factor), math.floor(pc.rgbaG(c) * factor), math.floor(pc.rgbaB(c) * factor), 255))
      end
    end
  end
  return d
end

local function scaled(img, s)
  local r = newImage(img.width * s, img.height * s)
  for y = 0, img.height - 1 do
    for x = 0, img.width - 1 do
      local c = img:getPixel(x, y)
      for oy = 0, s - 1 do
        for ox = 0, s - 1 do r:drawPixel(x * s + ox, y * s + oy, c) end
      end
    end
  end
  return r
end

local function hash(...)
  local h = 2166136261
  for _, v in ipairs({ ... }) do
    h = (h ~ (v & 0xFFFFFFFF)) * 16777619 % 4294967296
    h = (h ~ (h >> 13)) * 1274126177 % 4294967296
  end
  return h / 4294967296
end

-- Edge bits of the carved channels from the block's position: a boundary between two blocks along x carries a line with chance px, along y py
local function channelPorts(bx, by, px, py)
  local p = 0
  if hash(1, bx, by) < px then p = p | 1 end
  if hash(1, bx + 1, by) < px then p = p | 2 end
  if hash(2, bx, by) < py then p = p | 4 end
  if hash(2, bx, by + 1) < py then p = p | 8 end
  return p
end

local function glyphAt(bx, by)
  local h = hash(3, bx, by)
  if h < 0.08 then return "glyph_blank" end
  return "glyph_" .. (math.floor(hash(4, bx, by) * #GLYPHS) + 1)
end

local function mosaicAt(kind, bx, by)
  return "mosaic_" .. kind .. "_" .. (math.floor(hash(5, bx, by) * 4) + 1)
end

-- Light strips as the halls lay them: a line turning a corner, a strip two wide, a lamp's face, a line running up into it, and one ending alone
local stripCells = {}
for x = 1, 8 do stripCells[x .. ":1"] = true end
for y = 1, 4 do stripCells["8:" .. y] = true end
for x = 1, 6 do stripCells[x .. ":3"] = true; stripCells[x .. ":4"] = true end
for x = 5, 8 do for y = 6, 8 do stripCells[x .. ":" .. y] = true end end
for y = 6, 9 do stripCells["2:" .. y] = true end
stripCells["3:7"] = true
local function stripAt(x, y)
  if not stripCells[x .. ":" .. y] then return mosaicAt("black", x, y) end
  local p = 0
  if stripCells[(x - 1) .. ":" .. y] then p = p | 1 end
  if stripCells[(x + 1) .. ":" .. y] then p = p | 2 end
  if stripCells[x .. ":" .. (y - 1)] then p = p | 4 end
  if stripCells[x .. ":" .. (y + 1)] then p = p | 8 end
  return "light_" .. p
end

-- Ten by ten samples
local samples = {
  { "ashlar", function(x, y) return "ashlar_" .. (x % 8) .. "_" .. (y % 4) end },
  { "carved", function(x, y) return "carved_" .. channelPorts(x, y, 0.55, 0.3) end },
  { "carved_dark", function(x, y) return "carved_dark_" .. channelPorts(x, y, 0.55, 0.3) end },
  { "glyph_wall", function(x, y) return glyphAt(x, y) end },
  { "mosaic_black", function(x, y) return mosaicAt("black", x, y) end },
  { "malachite", function(x, y) return "malachite_" .. (x % 4) .. "_" .. (y % 4) end },
  { "reeded", function() return "reeded" end },
  { "gunmetal", function(x, y) return "metal_" .. (x % 2) .. "_" .. (y % 2) end },
  { "strips", stripAt },
}
local sheet = newImage(4 * 168 + 8, 3 * 168 + 8, hex("#FF00FF"))
local sheetDark = newImage(4 * 168 + 8, 3 * 168 + 8, hex("#FF00FF"))
for k, s in ipairs(samples) do
  local img, glow = board(10, 10, s[2])
  local ox, oy = 8 + ((k - 1) % 4) * 168, 8 + ((k - 1) // 4) * 168
  sheet:drawImage(img, Point(ox, oy))
  sheetDark:drawImage(dark(img, glow, 0.4), Point(ox, oy))
end
save(scaled(sheet, 2), boards .. "/samples.png")
save(scaled(sheetDark, 2), boards .. "/samples_dark.png")

-- Carved bands drawn on the block grid: edges between blocks that a band crosses, and each block's ports read from them
local function bandGrid()
  local edges = {}
  local g = {}
  function g.h(x0, x1, y) for x = x0, x1 - 1 do edges["h" .. x .. ":" .. y] = true end end
  function g.v(x, y0, y1) for y = y0, y1 - 1 do edges["v" .. x .. ":" .. y] = true end end
  function g.rect(x0, y0, x1, y1) g.h(x0, x1, y0); g.h(x0, x1, y1); g.v(x0, y0, y1); g.v(x1, y0, y1) end
  function g.ports(x, y)
    local p = 0
    if edges["h" .. (x - 1) .. ":" .. y] then p = p | 1 end
    if edges["h" .. x .. ":" .. y] then p = p | 2 end
    if edges["v" .. x .. ":" .. (y - 1)] then p = p | 4 end
    if edges["v" .. x .. ":" .. y] then p = p | 8 end
    return p
  end
  return g
end

-- A wall elevation, 32 wide and 22 tall: an ashlar plinth, a light line, a lit glyph frieze, reeded pilasters every eight blocks with panels of
-- carved bands between, nested frames locked by a key, sockets in cartouches at their hearts, a battered obsidian portal framed in gunmetal and
-- malachite between columns of glyphs, another frieze, a malachite torus, the reeded gorge of a cornice and its ashlar crown
local W, H = 32, 22
local bands = bandGrid()
for _, px in ipairs({ 1, 25 }) do
  bands.rect(px, 6, px + 5, 14)
  bands.rect(px + 1, 8, px + 4, 12)
  bands.v(px + 1, 6, 8)
  bands.v(px + 4, 12, 14)
end
-- beside the portal, a meander climbing in steps
bands.h(9, 11, 6); bands.v(11, 6, 8); bands.h(9, 11, 8); bands.v(9, 8, 10); bands.h(9, 11, 10); bands.v(11, 10, 12); bands.h(9, 11, 12); bands.v(9, 12, 14); bands.h(9, 11, 14)
bands.h(20, 22, 6); bands.v(20, 6, 8); bands.h(20, 22, 8); bands.v(22, 8, 10); bands.h(20, 22, 10); bands.v(20, 10, 12); bands.h(20, 22, 12); bands.v(22, 12, 14); bands.h(20, 22, 14)
local function elevation(bx, by)
  if by == 0 then return "ashlar_" .. (bx % 8) .. "_" .. (by % 4) end
  if by == 1 or by == 2 then return "reeded" end
  if by == 3 then return "malachite_" .. (bx % 4) .. "_" .. (by % 4) end
  if by == 4 or by == 16 then return glyphAt(bx, by) end
  if by == 17 then return "light_3" end
  if by >= 18 then return "ashlar_" .. (bx % 8) .. "_" .. (by % 4) end
  local half = 5 - (15 - by) // 4
  local d = math.abs(bx - 15.5)
  if by >= 6 and d < half - 1.5 then return "glass" end
  if by >= 6 and d < half - 0.5 then return "metal_" .. (bx % 2) .. "_" .. (by % 2) end
  if by >= 6 and d < half + 0.5 then return "malachite_" .. (bx % 4) .. "_" .. (by % 4) end
  if by == 5 and d < half + 0.5 then return "metal_" .. (bx % 2) .. "_" .. (by % 2) end
  if bx == 7 or bx == 8 or bx == 23 or bx == 24 then return "reeded" end
  if bx == 0 or bx == 31 then return "reeded" end
  if (bx == 12 or bx == 19) and by >= 6 then return "glyph_col_" .. (math.floor(hash(6, bx, by) * #GLYPHS) + 1) end
  if (bx == 3 or bx == 27) and by == 10 then return "socket" end
  -- the meanders cut dark beside the lit frames, as the halls lay them
  if (bx >= 9 and bx <= 11) or (bx >= 20 and bx <= 22) then return "carved_dark_" .. bands.ports(bx, by) end
  return "carved_" .. bands.ports(bx, by)
end
local elev, elevGlow = board(W, H, elevation)
save(scaled(elev, 2), boards .. "/elevation.png")
save(scaled(dark(elev, elevGlow, 0.35), 2), boards .. "/elevation_dark.png")

-- A floor seen from above, 28 by 18: a light line along each edge, a slate border with green chevrons cut on the diagonal, a black field with a
-- slate lozenge outlined in green
local FW, FH = 28, 18
local function floorAt(bx, by)
  if by == 0 or by == FH - 1 then return "light_3" end
  if by == 1 or by == FH - 2 then return mosaicAt("slate", bx, by) end
  if by == 2 or by == FH - 3 then
    -- chevrons: a green tooth every four blocks, cut on both diagonals
    local m = bx % 4
    local top = by == 2
    if m == 1 then return "mosaic_split", top and 1 or 0 end
    if m == 2 then return "mosaic_split", top and 2 or 3 end
    return mosaicAt("slate", bx, by)
  end
  if by == 3 or by == FH - 4 then return mosaicAt("green", bx, by) end
  local cx, cy = (FW - 1) / 2, (FH - 1) / 2
  local d = math.abs(bx - cx) / 2 + math.abs(by - cy)
  if d < 4 then return mosaicAt("slate", bx, by) end
  if d < 5 then return mosaicAt("green", bx, by) end
  return mosaicAt("black", bx, by)
end
local fl, flGlow = board(FW, FH, floorAt)
save(scaled(fl, 2), boards .. "/floor.png")
save(scaled(dark(fl, flGlow, 0.35), 2), boards .. "/floor_dark.png")
