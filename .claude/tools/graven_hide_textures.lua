-- Draws the Graven Marks cut into a creature's hide, laid over its sheet one mark at a time:
--
--   entity/abomination/graven/graven_1-3.png        the cuts of the first, second and third mark: dark grooves with a pale lip under them
--   entity/abomination/graven/graven_glow_1-3.png   the same grooves' glow, white, tinted by the mark's element in game
--
-- Each is a 128x192 overlay of the sheets in abomination_textures.lua, clear but on HIDE (0,0,128,64) and LIMB (0,64,64,32), where boxes of any size
-- sample, so the clusters wrap on each area's period and any box carries whole ones. A cluster is three glyphs cut side by side, an element, a form and a
-- trigger, a pixel a cell, as the slate lays them. The marks share one scatter dealt round in turn, so each mark's cuts spread over the whole body and
-- never land on another's.
--
-- Run from the repository root:
--   "C:/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script .claude/tools/graven_hide_textures.lua
-- Optional: --script-param "out=<textures root to write>" (defaults to the mod's).

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local CLEAR = pc.rgba(0, 0, 0, 0)

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function rng(seed)
  local r = { s = seed }
  function r.next()
    r.s = (r.s * 1103515245 + 12345) % 2147483648
    return r.s / 2147483648
  end
  function r.int(a, b) return a + math.floor(r.next() * (b - a + 1)) end
  return r
end

-- The glyphs' shapes, as BuiltInGlyph lays them
local ELEMENTS = { { "##.", ".##" }, { "##", "##" }, { ".##", "##." }, { "#..", "###" }, { "..#", "###" }, { "#.#", "###" } }
local FORMS = { { "#" }, { "###" }, { "####" }, { "##.", ".#.", ".##" }, { ".#.", "###", ".#." }, { "###", ".#.", ".#." } }
local TRIGGERS = { { "#" }, { ".#.", "###" }, { "#.", "##" } }

-- The groove, its deep floor and the pale lip the cut turns up under it
local GROOVE = hex("#14070C")
local FLOOR = hex("#260C14")
local LIP = hex("#8E6A62")

local AREAS = { { u = 0, v = 0, w = 128, h = 64 }, { u = 0, v = 64, w = 64, h = 32 } }
local MARKS = 3
local SPACING = 105
local MIN_DIST = 8

local function shapeSize(rows)
  return #rows[1], #rows
end

-- A cluster's cells, laid left to right with a cell between glyphs, its glyphs' bottoms level
local function cluster(R)
  local glyphs = { ELEMENTS[R.int(1, #ELEMENTS)], FORMS[R.int(1, #FORMS)], TRIGGERS[R.int(1, #TRIGGERS)] }
  local tall = 0
  for _, g in ipairs(glyphs) do
    local _, h = shapeSize(g)
    tall = math.max(tall, h)
  end
  local cells, x = {}, 0
  for _, g in ipairs(glyphs) do
    local w, h = shapeSize(g)
    for gy = 1, h do
      for gx = 1, w do
        if g[gy]:sub(gx, gx) == "#" then cells[#cells + 1] = { x = x + gx - 1, y = tall - h + gy - 1 } end
      end
    end
    x = x + w + 1
  end
  return cells, x - 1, tall
end

local function wrapDist(a, b, p)
  local d = math.abs(a - b) % p
  return math.min(d, p - d)
end

-- Every area's clusters, each dealt to a mark in turn
local placed = {}
local R = rng(4711)
for _, a in ipairs(AREAS) do
  local want = math.floor(a.w * a.h / SPACING)
  -- A whole number of rounds, so every mark has as many cuts in each area
  want = want - want % MARKS
  local pts, tries = {}, 0
  while #pts < want and tries < 20000 do
    tries = tries + 1
    local x, y = R.int(0, a.w - 1), R.int(0, a.h - 1)
    local ok = true
    for _, p in ipairs(pts) do
      if wrapDist(p.x, x, a.w) ^ 2 + wrapDist(p.y, y, a.h) ^ 2 < MIN_DIST ^ 2 then
        ok = false
        break
      end
    end
    if ok then pts[#pts + 1] = { x = x, y = y } end
  end
  for i, p in ipairs(pts) do
    local cells, w, h = cluster(R)
    placed[#placed + 1] = { area = a, x = p.x - w // 2, y = p.y - h // 2, cells = cells, mark = (i - 1) % MARKS + 1 }
  end
end

local function save(img, rel)
  img:saveAs(out .. "/" .. rel)
  print("wrote " .. rel)
end

for mark = 1, MARKS do
  local cut = Image(128, 192, ColorMode.RGB)
  cut:clear(CLEAR)
  local glow = Image(128, 192, ColorMode.RGB)
  glow:clear(CLEAR)
  for _, c in ipairs(placed) do
    if c.mark == mark then
      local a = c.area
      local function at(x, y) return a.u + (c.x + x) % a.w, a.v + (c.y + y) % a.h end
      local filled = {}
      for _, cell in ipairs(c.cells) do filled[cell.x .. "," .. cell.y] = true end
      -- The lip first, under every cell with no cell below it, so the grooves cut over it
      for _, cell in ipairs(c.cells) do
        if not filled[cell.x .. "," .. (cell.y + 1)] then
          local x, y = at(cell.x, cell.y + 1)
          cut:drawPixel(x, y, LIP)
        end
      end
      for _, cell in ipairs(c.cells) do
        local x, y = at(cell.x, cell.y)
        -- A cell walled above is cut deeper
        cut:drawPixel(x, y, filled[cell.x .. "," .. (cell.y - 1)] and FLOOR or GROOVE)
        glow:drawPixel(x, y, pc.rgba(255, 255, 255, filled[cell.x .. "," .. (cell.y - 1)] and 200 or 255))
      end
    end
  end
  save(cut, "entity/abomination/graven/graven_" .. mark .. ".png")
  save(glow, "entity/abomination/graven/graven_glow_" .. mark .. ".png")
end
