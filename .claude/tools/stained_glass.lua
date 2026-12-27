-- Draws the stained glass windows, each one picture of 16 pixels a block: a rose of the heart, the watcher's eye, the armillary over its bubbles, the
-- rider with a crown of eight flames, a thistle of the glebe, a star in its nursery, the seven pilgrims each with its emblem, the athanor at work, the
-- three principles between their serpents, and the great tree, whose fruits bear the constellations' sigils as the research atlas draws them.
-- A window is laid as a glazier would: shapes are set one over another, each its own glass, and the lead runs wherever two pieces meet or a cut is drawn
-- across one. Every piece then takes a tone of its glass by chance, darker along its lead and brighter where the window's light gathers. What is finer
-- than a piece of glass, as a pupil or a flame's core, is painted on last with no lead round it.
-- Beside each window goes its light, the same picture with its lead in shadow and a softer one for afar, which StainedGlassLightRender lays on the floor; and with them the
-- plain leaded glass, its pane's edge and the lead bar round a window.
-- "C:/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script .claude/tools/stained_glass.lua
-- Params: optional out=<dir> for everything flat in one place, textures=<the mod's textures dir>, optional only=<name>
local only = app.params["only"]
local textures = app.params["textures"] or "src/main/resources/assets/voidheart/textures"
local out = app.params["out"]
local windowsDir = out or textures .. "/block/stained_glass"
local lightDir = out or textures .. "/misc/stained_glass"
local blockDir = out or textures .. "/block"
app.fs.makeAllDirectories(windowsDir)
app.fs.makeAllDirectories(lightDir)
-- How much of what lies behind it a pane hides; lead and paint hide it all
local GLASS_ALPHA = 208
-- How much deeper a window's colours are in the light it throws
local LIGHT_DEPTH = 1.7
local pc = app.pixelColor

local function hash(x, y, salt)
  local h = x * 374761393 + y * 668265263 + salt * 2246822519
  h = (h ~ (h >> 13)) * 1274126177
  h = h ~ (h >> 16)
  h = (h ~ (h >> 7)) * 2654435761
  h = h ~ (h >> 15)
  return (h & 0xFFFFFF) / 0x1000000
end

local function ramp(s)
  local list = {}
  for h in s:gmatch("%x%x%x%x%x%x") do
    list[#list + 1] = { tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16) }
  end
  return list
end

-- Each glass from its darkest tone to its brightest
local GLASS = {
  night = ramp("1C1436 281C4C 352664 44327E 56429A"),
  dusk = ramp("381A56 4C2474 643496 7E48B4 9C66CE"),
  violet = ramp("431A80 5B22A8 7534CE 8F52EA B284FA"),
  lilac = ramp("7A62B0 9A84CC B8A4E4 D0C0F4 E8DEFF"),
  teal = ramp("0E3A2E 145037 1F6E56 2F9A7E 4CC4A8"),
  ley = ramp("1F7C68 2BA48C 40CCB2 74E4CE B4F8EA"),
  deep = ramp("10303F 164255 1E566E 2A6E8A 3C8CA8"),
  ruby = ramp("3C0C16 5A1220 7E1A2A A62A38 CC4A50"),
  gold = ramp("5E3A12 8A5A1C B4802C D8A844 F4D074"),
  bone = ramp("6E6658 928874 B4AA92 D2C8AE EEE6CE"),
  smoke = ramp("0C0A10 13101A 1B1724 252030 322C40"),
  ash = ramp("3A3546 4C465A 625A72 7A718C 968CA8"),
  leaf = ramp("16301C 224626 325F30 48803E 68A450"),
  flame = ramp("2E7A12 4FB81E 7EE83A A8F85C D8FFA0"),
  rose = ramp("5A1A44 7E2860 A83E80 CC629E EC96C2"),
  umber = ramp("2E1C10 442A18 5E3C22 7A5230 966C44"),
  ember = ramp("6A2410 963614 C2521C E67C30 FAB45C"),
  bark = ramp("3E3032 544042 6E5654 8A706A A89084"),
}
local LEAD, LEAD_LIT = { 18, 14, 22 }, { 48, 42, 56 }

-- Shapes ---------------------------------------------------------------------------------------------------------------------------------------------
local function disc(cx, cy, r) return function(x, y) return (x - cx) ^ 2 + (y - cy) ^ 2 <= r * r end end
local function ellipse(cx, cy, rx, ry) return function(x, y) return ((x - cx) / rx) ^ 2 + ((y - cy) / ry) ^ 2 <= 1 end end
local function ring(cx, cy, a, b)
  return function(x, y) local d = (x - cx) ^ 2 + (y - cy) ^ 2 return d > a * a and d <= b * b end
end
local function box(x0, y0, x1, y1) return function(x, y) return x >= x0 and x <= x1 and y >= y0 and y <= y1 end end
local function poly(...)
  local p = { ... }
  local n = #p // 2
  return function(x, y)
    local inside, j = false, n
    for i = 1, n do
      local xi, yi, xj, yj = p[2 * i - 1], p[2 * i], p[2 * j - 1], p[2 * j]
      if (yi > y) ~= (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi) + xi then inside = not inside end
      j = i
    end
    return inside
  end
end
local function almond(cx, cy, half, tall)
  local r = (half * half + tall * tall) / (2 * tall)
  return function(x, y) return (x - cx) ^ 2 + (y - cy - r + tall) ^ 2 <= r * r and (x - cx) ^ 2 + (y - cy + r - tall) ^ 2 <= r * r end
end
local function both(a, b) return function(x, y) return a(x, y) and b(x, y) end end
local function less(a, b) return function(x, y) return a(x, y) and not b(x, y) end end
-- A petal pointing along an angle: an almond stood on its tip at a distance from the middle
local function petal(cx, cy, angle, from, to, half)
  local ca, sa = math.cos(angle), math.sin(angle)
  local mid, long = (from + to) / 2, (to - from) / 2
  local shape = almond(0, 0, long, half)
  return function(x, y)
    local dx, dy = x - cx, y - cy
    return shape(dx * ca + dy * sa - mid, -dx * sa + dy * ca)
  end
end
-- An arched opening, its sides upright and its head a pointed arch
local function arch(x0, x1, top, spring, bottom)
  local w = x1 - x0
  local rise = spring - top
  local r = (rise * rise + w * w / 4) / w
  return function(x, y)
    if x < x0 or x > x1 or y > bottom then return false end
    if y >= spring then return true end
    return (x - x0 - r) ^ 2 + (y - spring) ^ 2 <= r * r and (x - x1 + r) ^ 2 + (y - spring) ^ 2 <= r * r
  end
end
-- A thick line through points
local function stroke(width, ...)
  local p = { ... }
  return function(x, y)
    for i = 1, #p - 3, 2 do
      local ax, ay, bx, by = p[i], p[i + 1], p[i + 2], p[i + 3]
      local dx, dy = bx - ax, by - ay
      local t = math.max(0, math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)))
      if (x - ax - dx * t) ^ 2 + (y - ay - dy * t) ^ 2 <= width * width / 4 then return true end
    end
    return false
  end
end

-- A window -------------------------------------------------------------------------------------------------------------------------------------------
local Window = {}
Window.__index = Window

local function window(name, blocksWide, blocksTall, salt)
  local w = setmetatable({ name = name, w = blocksWide * 16, h = blocksTall * 16, salt = salt, id = {}, glass = {}, cuts = {}, paint = {}, next = 1 }, Window)
  for y = 0, w.h - 1 do
    w.id[y], w.cuts[y], w.paint[y] = {}, {}, {}
    for x = 0, w.w - 1 do w.id[y][x] = 0 end
  end
  w.cx, w.cy = (w.w - 1) / 2, (w.h - 1) / 2
  -- Where a drawing's own corner lies in its window
  w.ox, w.oy = 0, 0
  return w
end

function Window:set(glass, shape)
  local id = self.next
  self.next = id + 1
  self.glass[id] = glass
  for y = 0, self.h - 1 do
    for x = 0, self.w - 1 do
      if shape(x - self.ox, y - self.oy) then self.id[y][x] = id self.cuts[y][x] = nil end
    end
  end
  return id
end

-- The same shape on both sides of the window's middle
function Window:pair(glass, shape)
  self:set(glass, shape)
  self:set(glass, function(x, y) return shape(self.w - 1 - x, y) end)
end

function Window:line(x0, y0, x1, y1, within)
  x0, y0, x1, y1 = x0 + self.ox, y0 + self.oy, x1 + self.ox, y1 + self.oy
  local steps = math.max(1, math.ceil(math.max(math.abs(x1 - x0), math.abs(y1 - y0))))
  for i = 0, steps do
    local x, y = math.floor(x0 + (x1 - x0) * i / steps + 0.5), math.floor(y0 + (y1 - y0) * i / steps + 0.5)
    if x >= 0 and y >= 0 and x < self.w and y < self.h and (not within or within(x, y)) then self.cuts[y][x] = true end
  end
end

function Window:cut(x0, y0, x1, y1, ...)
  local ids = {}
  for _, id in ipairs({ ... }) do ids[id] = true end
  local within = next(ids) and function(x, y) return ids[self.id[y][x]] end or nil
  self:line(x0, y0, x1, y1, within)
end

function Window:cutPair(x0, y0, x1, y1, ...)
  self:cut(x0, y0, x1, y1, ...)
  self:cut(self.w - 1 - x0, y0, self.w - 1 - x1, y1, ...)
end

-- Cuts a glass into quarries: a lattice of diamonds
function Window:quarries(id, across, down)
  for y = 0, self.h - 1 do
    for x = 0, self.w - 1 do
      if self.id[y][x] == id then
        local u, v = (x - self.cx) / across, (y - self.cy) / down
        local a, b = u + v, u - v
        local nextA, nextB = (x + 1 - self.cx) / across + v, (x + 1 - self.cx) / across - v
        if math.floor(a) ~= math.floor(nextA) or math.floor(b) ~= math.floor(nextB) then self.cuts[y][x] = true end
      end
    end
  end
end

function Window:dot(x, y, glass, tone)
  x, y = math.floor(x + self.ox + 0.5), math.floor(y + self.oy + 0.5)
  if x >= 0 and y >= 0 and x < self.w and y < self.h then self.paint[y][x] = GLASS[glass][tone] end
end

function Window:brush(shape, glass, tone)
  for y = 0, self.h - 1 do
    for x = 0, self.w - 1 do if shape(x - self.ox, y - self.oy) then self.paint[y][x] = GLASS[glass][tone] end end
  end
end

-- A roundel with a rim of gold painted whole round it, with lead outside the rim alone
function Window:rimmed(x, y, glass, r)
  self:set(glass, disc(x, y, r + 1.2))
  self:brush(ring(x, y, r, r + 1.05), "gold", 4)
  self:brush(both(ring(x, y, r, r + 1.05), function(px, py) return px + py < x + y - r * 0.8 end), "gold", 5)
  self:brush(both(ring(x, y, r, r + 1.05), function(px, py) return px + py > x + y + r * 0.8 end), "gold", 3)
end

-- A sign given in rows, painted round a point
function Window:symbol(x, y, rows, glass, tone)
  local across = #rows[1]
  for dy = 1, #rows do
    for dx = 1, across do if rows[dy]:sub(dx, dx) == "#" then self:dot(x + dx - (across + 1) / 2, y + dy - (#rows + 1) / 2, glass, tone) end end
  end
end

-- A border of beads between two leads, in two glasses by turns, run round the whole window
function Window:border(a, b, bead)
  local width = 3
  local w, h = self.w, self.h
  local ida, idb = self.next, self.next + 1
  self.next = idb + 1
  self.glass[ida], self.glass[idb] = a, b
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local ex, ey = math.min(x, w - 1 - x), math.min(y, h - 1 - y)
      local edge = math.min(ex, ey)
      if edge < width + 1 then
        self.cuts[y][x] = nil
        if edge == 0 or edge == width then self.id[y][x] = -1
        elseif ex <= width and ey <= width then self.id[y][x] = idb
        else
          -- Counted from the middle of its side, so both ends come out alike
          local along = ex <= width and math.abs(y - (h - 1) / 2) or math.abs(x - (w - 1) / 2)
          local place = math.floor((along + bead / 2) / bead)
          self.id[y][x] = place % 2 == 0 and ida or idb
          if (along + bead / 2) % bead < 1 then self.id[y][x] = -1 end
        end
      end
    end
  end
end

function Window:finish(light)
  local w, h = self.w, self.h
  local lead = {}
  for y = 0, h - 1 do
    lead[y] = {}
    for x = 0, w - 1 do
      local id = self.id[y][x]
      local other = false
      -- The lead lies on the side toward the window's middle axis from the left and from the right alike, so a mirrored shape keeps its mirror
      local side = x < w / 2 and x + 1 or x - 1
      if side >= 0 and side < w then other = self.id[y][side] ~= id and self.id[y][side] ~= -1 end
      if y + 1 < h and self.id[y + 1][x] ~= id and self.id[y + 1][x] ~= -1 then other = true end
      lead[y][x] = other or id == -1 or self.cuts[y][x] == true
    end
  end
  -- Each piece of glass is what the lead closes off
  local piece, count = {}, 0
  for y = 0, h - 1 do piece[y] = {} end
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      if not lead[y][x] and not piece[y][x] then
        count = count + 1
        local stack, id = { { x, y } }, self.id[y][x]
        piece[y][x] = count
        while #stack > 0 do
          local p = table.remove(stack)
          for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
            local nx, ny = p[1] + d[1], p[2] + d[2]
            if nx >= 0 and ny >= 0 and nx < w and ny < h and not lead[ny][nx] and not piece[ny][nx] and self.id[ny][nx] == id then
              piece[ny][nx] = count
              stack[#stack + 1] = { nx, ny }
            end
          end
        end
      end
    end
  end
  local img = Image(w, h, ColorMode.RGB)
  local shone = {}
  local function isLead(x, y) return x < 0 or y < 0 or x >= w or y >= h or lead[y][x] end
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local c
      local alpha = 255
      if self.paint[y][x] then
        c = self.paint[y][x]
      elseif lead[y][x] then
        local joints = (isLead(x - 1, y) and 1 or 0) + (isLead(x + 1, y) and 1 or 0) + (isLead(x, y - 1) and 1 or 0) + (isLead(x, y + 1) and 1 or 0)
        c = joints >= 3 and hash(x, y, 5) < 0.12 and LEAD_LIT or LEAD
      else
        local tones = GLASS[self.glass[self.id[y][x]]]
        local tone = 2.9 + hash(piece[y][x], self.salt, 1) * 1.5 + (light and light(x, y) or 0)
        -- A shade darker under and beside its lead, a shade brighter low in the piece, where light pools in blown glass
        if isLead(x - 1, y) or isLead(x, y - 1) then tone = tone - 0.7 end
        if isLead(x, y + 1) and not isLead(x, y - 1) then tone = tone + 0.4 end
        local seed = hash(x, y, self.salt)
        if seed < 0.1 then tone = tone - 0.6 elseif seed > 0.93 then tone = tone + 0.8 end
        c = tones[math.max(1, math.min(5, math.floor(tone + 0.5)))]
        alpha = GLASS_ALPHA
      end
      img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], alpha))
      -- Lead throws no light, so its lines are left out of the light
      if not lead[y][x] or self.paint[y][x] then shone[y * w + x] = c end
    end
  end
  img:saveAs(windowsDir .. "/" .. self.name .. ".png")

  -- The sun is all but a point, so over a few blocks the light keeps the picture as sharp as the glass, its lead in shadow
  local cast = Image(w, h, ColorMode.RGB)
  local far = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local c = shone[y * w + x]
      if c then
        -- Deeper than the glass itself, or added to a pale floor it washes out
        local grey = (c[1] + c[2] + c[3]) / 3
        local function deep(value) return math.floor(math.max(0, math.min(255, grey + (value - grey) * LIGHT_DEPTH))) end
        c = { deep(c[1]), deep(c[2]), deep(c[3]) }
        shone[y * w + x] = c
        cast:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
      end
    end
  end
  -- Seen from afar its lead lines are finer than the screen's pixels and would shimmer, so there it melts together, no brighter for it
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local r, g, b = 0, 0, 0
      for ny = math.max(0, y - 1), math.min(h - 1, y + 1) do
        for nx = math.max(0, x - 1), math.min(w - 1, x + 1) do
          local c = shone[ny * w + nx]
          if c then r, g, b = r + c[1], g + c[2], b + c[3] end
        end
      end
      far:drawPixel(x, y, pc.rgba(r // 9, g // 9, b // 9, 255))
    end
  end
  cast:saveAs(lightDir .. "/" .. (out and "light_" or "") .. self.name .. ".png")
  far:saveAs(lightDir .. "/" .. (out and "light_" or "") .. self.name .. "_far.png")
end

local function glow(cx, cy, reach, strength)
  return function(x, y) return math.max(0, 1 - math.sqrt((x - cx) ^ 2 + (y - cy) ^ 2) / reach) * strength - strength * 0.35 end
end

local TAU = math.pi * 2
local windows = {}

-- The rose of the heart, 5x5: the heart in the middle, eight petals round it, sixteen lights round those
function windows.heart()
  local w = window("heart", 5, 5, 11)
  local c = w.cx
  local ground = w:set("night", box(0, 0, 80, 80))
  w:quarries(ground, 9, 9)
  w:set("smoke", disc(c, c, 36.5))
  local rim = w:set("dusk", ring(c, c, 29, 35.5))
  for i = 0, 31 do
    local a = (i + 0.5) * TAU / 32
    w:cut(c + math.cos(a) * 28, c + math.sin(a) * 28, c + math.cos(a) * 36, c + math.sin(a) * 36, rim)
  end
  for i = 0, 15 do
    local a = i * TAU / 16
    w:set(i % 2 == 0 and "ley" or "gold", disc(c + math.cos(a) * 32, c + math.sin(a) * 32, i % 2 == 0 and 3.2 or 2.3))
  end
  local field = w:set("deep", disc(c, c, 28))
  for i = 0, 7 do
    local a = (i + 0.5) * TAU / 8
    w:cut(c, c, c + math.cos(a) * 28, c + math.sin(a) * 28, field)
  end
  for i = 0, 7 do w:set(i % 2 == 0 and "violet" or "teal", petal(c, c, i * TAU / 8, 9, 28, 5.4)) end
  for i = 0, 7 do w:set(i % 2 == 0 and "lilac" or "ley", petal(c, c, i * TAU / 8, 16, 26, 2.3)) end
  w:set("gold", disc(c, c, 15.5))
  local inner = w:set("ruby", disc(c, c, 14))
  for i = 0, 11 do
    local a = (i + 0.5) * TAU / 12
    w:cut(c, c, c + math.cos(a) * 15, c + math.sin(a) * 15, inner)
  end
  -- The heart itself: vessels, two atria and a body leaning its apex aside
  w:set("lilac", stroke(3, c - 1, c - 4, c - 1, c - 11, c + 3, c - 12, c + 5, c - 8))
  w:set("dusk", stroke(3, c - 4, c - 4, c - 5, c - 10))
  local heart = w:set("violet", function(x, y)
    return ellipse(c - 4, c - 2.5, 5.2, 5)(x, y) or ellipse(c + 4, c - 2.5, 5, 5)(x, y) or poly(c - 9, c - 1, c + 9, c - 1, c + 6.5, c + 5, c + 0.5, c + 12, c - 5.5, c + 6)(x, y)
  end)
  w:cut(c + 1, c - 6, c - 1, c + 1, heart)
  w:cut(c - 1, c + 1, c + 1, c + 11, heart)
  w:cut(c - 1, c + 1, c - 9, c + 1, heart)
  w:cut(c, c + 3, c + 8, c + 1, heart)
  for _, p in ipairs({ { -5, -4 }, { -4, -4 }, { -5, -3 }, { 5, -4 }, { 4, -4 } }) do w:dot(c + p[1] + 0.5, c + p[2] + 0.5, "lilac", 5) end
  w:border("violet", "teal", 5)
  w:finish(glow(c, c, 40, 1.6))
end

-- The watcher, 3x3: one eye under a fan of rays
function windows.watcher()
  local w = window("watcher", 3, 3, 23)
  local c = w.cx
  local sky = w:set("night", box(0, 0, 48, 48))
  local halo = w:set("dusk", disc(c, c, 19.5))
  for i = 0, 15 do
    local a = (i + 0.5) * TAU / 16
    w:cut(c, c, c + math.cos(a) * 40, c + math.sin(a) * 40, sky, halo)
  end
  for i = 0, 7 do
    local a = (i + 0.5) * TAU / 8
    w:set("gold", petal(c, c, a, 8, 21.5, 2.2))
  end
  w:set("ruby", almond(c, c, 20.5, 11.5))
  local white = w:set("bone", almond(c, c, 17.5, 9))
  w:cutPair(c - 11, c - 9, c - 11, c + 9, white)
  w:set("violet", disc(c, c, 8.2))
  w:set("lilac", disc(c, c, 6.4))
  for i = 0, 11 do
    local a = (i + 0.5) * TAU / 12
    for d = 4, 6 do w:dot(c + math.cos(a) * d, c + math.sin(a) * d, "violet", d == 6 and 4 or 5) end
  end
  w:brush(function(x, y) return ((x - c) / 1.6) ^ 2 + ((y - c) / 5.6) ^ 2 <= 1 end, "smoke", 1)
  w:dot(c - 2.5, c - 3.5, "lilac", 5) w:dot(c - 3.5, c - 2.5, "lilac", 5) w:dot(c - 2.5, c - 2.5, "lilac", 5)
  -- Veins painted on the white
  for _, p in ipairs({ { -15, 0 }, { -14, 0 }, { -13, 1 }, { 14, -1 }, { 13, -1 }, { 12, 0 }, { -13, -2 }, { 13, 2 } }) do w:dot(c + p[1], c + p[2], "ruby", 4) end
  w:border("violet", "gold", 5)
  w:finish(glow(c, c, 26, 1.4))
end

-- The armillary, 3x4: rings turning round a lit core over the bubbles its roots reach down to
function windows.armillary()
  local w = window("armillary", 3, 4, 37)
  local c, y = w.cx, 21
  w:set("dusk", box(0, 0, 48, 64))
  local frame = arch(3, 44, 3, 22, 61)
  local sky = w:set("night", frame)
  w:quarries(sky, 8, 10)
  local below = w:set("deep", both(frame, box(0, 38, 48, 64)))
  w:cut(3, 47, 44, 53, below) w:cut(3, 56, 44, 45, below)
  local halo = w:set("dusk", disc(c, y, 15.5))
  for i = 0, 7 do
    local a = i * TAU / 8
    w:cut(c, y, c + math.cos(a) * 16, y + math.sin(a) * 16, halo)
  end
  -- The roots, from the core down to each bubble
  w:set("teal", stroke(2.6, c, y + 12, c, 44))
  w:pair("teal", stroke(2.6, c, y + 14, c - 5, 40, c - 11, 44))
  for _, b in ipairs({ { c - 12, 47, 5.4, "violet", "lilac" }, { c + 12, 47, 5.4, "ruby", "rose" }, { c, 52, 6.6, "teal", "ley" } }) do
    w:set("gold", disc(b[1], b[2], b[3]))
    w:set(b[4], disc(b[1], b[2], b[3] - 1.5))
    w:brush(disc(b[1] - 1.5, b[2] - 1.5, 1.1), b[5], 5)
    w:brush(disc(b[1] + 1.2, b[2] + 1.4, 0.8), b[5], 3)
  end
  -- The rings: one square on, one laid flat, one tilted each way
  local function hoop(rx, ry, angle, thick)
    local ca, sa = math.cos(angle), math.sin(angle)
    return function(px, py)
      local dx, dy = px - c, py - y
      local u, v = dx * ca + dy * sa, -dx * sa + dy * ca
      return (u / rx) ^ 2 + (v / ry) ^ 2 <= 1 and (u / (rx - thick)) ^ 2 + (v / (ry - thick)) ^ 2 > 1
    end
  end
  w:set("gold", hoop(15.5, 15.5, 0, 2.6))
  w:brush(hoop(12.6, 5, math.rad(-35), 1.3), "bone", 4)
  w:brush(hoop(12.6, 5, math.rad(35), 1.3), "gold", 5)
  w:brush(disc(c, y, 4.6), "smoke", 1)
  w:brush(disc(c, y, 3.6), "violet", 4)
  w:brush(disc(c, y, 2.3), "ley", 4)
  w:brush(disc(c - 0.5, y - 0.5, 1), "ley", 5)
  w:border("teal", "gold", 5)
  w:finish(glow(c, y, 32, 1.5))
end

-- The rider, 4x5: a headless rider on a beast of shadow, a crown of eight flames where its head should be
function windows.pale_rider()
  local w = window("pale_rider", 4, 5, 53)
  w.ox, w.oy = 8, 14
  local c = 23.5
  w:set("violet", box(-8, -14, 56, 66))
  local frame = arch(-5, 52, -11, 16, 63)
  local sky = w:set("night", frame)
  for i = 0, 13 do
    local a = i * TAU / 14 + 0.2
    w:cut(c, 38, c + math.cos(a) * 60, 38 + math.sin(a) * 80, sky)
  end
  -- A great moon low behind them, which the beast stands dark against
  w:set("gold", disc(c, 44, 26.6))
  local moon = w:set("lilac", disc(c, 44, 24.6))
  for i = 0, 9 do
    local a = (i + 0.5) * TAU / 10
    w:cut(c, 44, c + math.cos(a) * 25, 44 + math.sin(a) * 25, moon)
  end
  local ground = w:set("teal", both(frame, box(-8, 56, 56, 66)))
  for i = -2, 2 do w:cut(c + i * 10, 56, c + i * 12, 63, ground) end
  -- The cloak streaming behind the rider
  w:set("ruby", poly(26, 21, 32, 22, 39, 27, 45, 27, 42, 33, 44, 38, 36, 37, 29, 35))
  -- The beast facing left: barrel and haunch, arched neck, long head and four legs, one lifted
  w:set("smoke", stroke(2.6, 37, 38, 42, 42, 42, 51))
  w:set("smoke", function(x, y)
    return ellipse(20, 40, 6.5, 6)(x, y) or ellipse(33, 40, 6.2, 6.4)(x, y) or box(20, 36, 33, 44)(x, y)
        or poly(15, 43, 10, 34, 10, 27, 14, 24, 19, 28, 24, 37)(x, y)
        or poly(14, 24, 15, 20, 12, 23, 8, 26, 3.5, 34, 5, 37, 8, 36.5, 13, 32)(x, y)
        or stroke(3.2, 17, 43, 10, 45, 11, 51)(x, y) or stroke(3.2, 21, 43, 20, 50, 21, 56)(x, y)
        or stroke(3.2, 32, 43, 30, 49, 31, 56)(x, y) or stroke(3.2, 36, 42, 39, 49, 37, 56)(x, y)
  end)
  -- Painted on the beast: its mane, ribs and jaw
  for i, p in ipairs({ { 16, 26 }, { 18, 28 }, { 20, 31 }, { 22, 34 } }) do w:dot(p[1], p[2], "ash", 3) w:dot(p[1] + 1, p[2], "ash", 2) end
  for i = 0, 3 do for d = 0, 3 do w:dot(17 + i * 3 + (d == 3 and 1 or 0), 41 + d, "ash", 2) end end
  for x = 6, 10 do w:dot(x, 34 - (x - 6) // 2, "ash", 2) end
  -- The rider: the leg, a plated body, an arm to the reins and one raising its blade
  w:set("ash", stroke(4.4, 26, 35, 24, 41, 25, 47))
  local body = w:set("ash", poly(20, 21, 30, 21, 30, 27, 28, 36, 22, 36, 20, 27))
  w:cut(20, 29, 30, 29, body)
  w:brush(box(22, 35, 28, 35), "gold", 4)
  w:set("ash", stroke(3.4, 21, 24, 16, 31))
  w:set("bone", poly(36, 20, 35, 17, 40, 4, 42, 6, 39, 18))
  w:set("ash", stroke(3.6, 29, 23, 36, 21))
  w:brush(stroke(1.4, 34, 17, 40, 20), "gold", 5)
  w:set("gold", box(21, 19, 29, 21))
  -- The crown: eight flames in an arc over an empty collar
  for i = 0, 7 do
    local a = math.pi + (i + 0.5) * math.pi / 8
    local x, y = 25 + math.cos(a) * 9.5, 17.5 + math.sin(a) * 9.5
    w:brush(ellipse(x, y, 1.3, 1.8), "flame", 2)
    w:dot(x, y, "flame", 5) w:dot(x, y + 1, "flame", 4) w:dot(x, y - 2, "flame", 3)
  end
  w:dot(9, 29, "flame", 5) w:dot(10, 29, "flame", 4) w:dot(9, 28, "flame", 2)
  w:border("ash", "flame", 5)
  w:finish(glow(31.5, 49, 48, 1.2))
end

-- The pilgrims, 2x4 each: hooded and pale before a dark sun, a green rune at the breast, what it carries laid over it and its own ground at its feet
local function pilgrim(name, salt, look)
  local w = window(name, 2, 4, salt)
  local c = w.cx
  w:set(look.corner or "night", box(0, 0, 32, 64))
  local frame = arch(3, 28, 3, 19, 61)
  local sky = w:set(look.sky, frame)
  for i = 0, 15 do
    local a = i * TAU / 16 + TAU / 32
    w:cut(c, 17, c + math.cos(a) * 60, 17 + math.sin(a) * 60, sky)
  end
  w:set(look.halo or "gold", disc(c, 17, 11.4))
  w:set("smoke", disc(c, 17, 9.4))
  -- The robe, its hanging sleeves and its hood
  local robe = w:set(look.robe, poly(c - 5, 24, c + 5, 24, c + 9, 36, c + 11, 57, c - 11, 57, c - 9, 36))
  w:cutPair(c - 4, 30, c - 7, 57, robe)
  w:cut(c - 9, 45, c + 9, 45, robe)
  w:pair(look.hood, poly(c - 5, 25, c - 1.5, 27, c - 2, 36, c - 6, 44, c - 10, 41, c - 8.5, 33))
  w:set(look.hood, poly(c, 6.5, c + 4.5, 11, c + 6.5, 19, c + 5.5, 26, c, 28.5, c - 5.5, 26, c - 6.5, 19, c - 4.5, 11))
  w:set("bone", ellipse(c, 18.5, 3.9, 6))
  for _, s in ipairs({ -1, 1 }) do
    w:dot(c + s * 1.5, 18, "smoke", 1) w:dot(c + s * 2.5, 18, "smoke", 1)
  end
  -- Hands folded over the green rune at the breast
  w:set("bone", poly(c - 3.5, 36, c, 32, c + 3.5, 36, c, 40.5))
  w:brush(disc(c, 36, 1.3), "flame", 4)
  local ground = w:set(look.ground, both(frame, box(0, 56, 32, 64)))
  w:cutPair(c - 6, 56, c - 8, 62, ground)
  look.emblem(w, c, frame, ground)
  w:border(look.beads[1], look.beads[2], 5)
  w:finish(glow(c, 17, 40, 1.5))
end

-- The Weeper: a veil's band at its brow, black tears falling through its robe into the pool
function windows.weeper()
  pilgrim("weeper", 71, { sky = "dusk", robe = "night", hood = "violet", ground = "ruby", beads = { "ruby", "lilac" }, emblem = function(w, c)
    for dx = -3, 2 do w:dot(c + dx + 0.5, 14, "ash", 2) end
    for _, s in ipairs({ -1, 1 }) do
      for y = 19, 22 do w:dot(c + s * 1.5, y, y % 2 == 0 and "ruby" or "smoke", y % 2 == 0 and 2 or 1) end
    end
    for _, t in ipairs({ { -7, 49 }, { 7, 48 }, { -3, 51 }, { 3, 53 } }) do
      w:brush(ellipse(c + t[1], t[2], 1.2, 2), "ruby", 4)
      w:dot(c + t[1], t[2] - 2.5, "ruby", 3)
    end
  end })
end

-- The Ferryman: its oar stood upright beside it, the blade down in the tide, whose starry dark stains it
function windows.ferryman()
  pilgrim("ferryman", 73, { sky = "deep", robe = "ash", hood = "teal", ground = "deep", halo = "bone", beads = { "deep", "bone" }, emblem = function(w, c)
    w:set("bone", stroke(2.4, c + 8, 8, c + 8, 45))
    w:set("bone", box(c + 5.5, 7, c + 10.5, 9))
    w:set("night", poly(c + 7, 42, c + 9.5, 42, c + 12, 47, c + 11.5, 58, c + 5, 58, c + 4.5, 47))
    for _, p in ipairs({ { 7, 47 }, { 10, 50 }, { 7, 53 }, { 9, 55 } }) do w:dot(c + p[1] + 0.5, p[2], "lilac", 5) end
    w:set("bone", box(c + 5.5, 33, c + 10.5, 36))
    -- Surf along the tide
    for x = 3, 28 do if (x + 1) % 6 < 3 then w:dot(x, 58, "bone", 5) elseif (x + 1) % 6 == 4 then w:dot(x, 60, "ley", 4) end end
  end })
end

-- The Lamplighter: a caged lantern hanging from its hand, its light in rays over the dark
function windows.lamplighter()
  pilgrim("lamplighter", 79, { sky = "night", robe = "smoke", hood = "teal", ground = "umber", halo = "ley", corner = "teal", beads = { "teal", "gold" }, emblem = function(w, c)
    for i = 0, 7 do w:set("gold", petal(c, 46, i * TAU / 8 + TAU / 16, 4, 12.5, 1.9)) end
    w:brush(stroke(1, c, 38, c, 41), "gold", 4)
    w:set("teal", poly(c - 4.5, 42, c + 4.5, 42, c + 5.5, 52, c - 5.5, 52))
    w:brush(box(c - 3, 43.5, c + 3, 50.5), "smoke", 1)
    w:brush(ellipse(c, 47.5, 2.1, 3.2), "flame", 5)
    w:brush(ellipse(c, 48.4, 1.1, 1.8), "bone", 5)
    w:brush(box(c - 3.5, 40.5, c + 3.5, 41.5), "gold", 4)
    w:brush(box(c - 5.5, 51.5, c + 5.5, 52.5), "gold", 3)
  end })
end

-- The Tallyman: its ledger held open to be read, a count of five strokes cut in the board, standing stones at its feet
function windows.tallyman()
  pilgrim("tallyman", 83, { sky = "ash", robe = "umber", hood = "night", ground = "leaf", halo = "flame", beads = { "ash", "flame" }, emblem = function(w, c, frame)
    w:pair("bone", both(frame, box(3, 47, 6, 60)))
    w:pair("bone", both(frame, box(7, 51, 9, 60)))
    w:set("bone", box(c - 7, 33, c + 7, 47))
    w:set("ruby", box(c - 7, 32, c + 7, 45))
    w:brush(box(c - 6.5, 32.5, c + 6.5, 33.5), "gold", 3)
    for i = -2, 1 do w:brush(box(c + i * 2.5 + 0.5, 35.5, c + i * 2.5 + 1.4, 42.5), "flame", 4) end
    w:brush(stroke(1.2, c - 6, 42, c + 5.5, 36), "flame", 5)
  end })
end

-- The Almoner: a purse spilling its coins down onto a heap of them
function windows.almoner()
  pilgrim("almoner", 97, { sky = "umber", robe = "ruby", hood = "rose", ground = "gold", corner = "ruby", beads = { "gold", "ruby" }, emblem = function(w, c, frame)
    w:set("gold", both(frame, ellipse(c, 60, 13, 7)))
    w:set("umber", function(x, y) return ellipse(c, 40, 6.5, 6)(x, y) or poly(c - 3.5, 36, c - 5, 31, c + 5, 31, c + 3.5, 36)(x, y) end)
    w:brush(box(c - 3.5, 35, c + 3.5, 35.9), "gold", 5)
    w:brush(disc(c, 40.5, 2.2), "flame", 3)
    w:brush(disc(c, 40.5, 1.1), "umber", 1)
    for _, p in ipairs({ { -4, 49 }, { 3, 48 }, { 0, 51 }, { -7, 52 }, { 7, 51 } }) do
      w:brush(box(c + p[1] - 1, p[2] - 1, c + p[1] + 1, p[2] + 1), "gold", 4)
      w:dot(c + p[1] - 0.5, p[2] - 1, "gold", 5)
    end
    for x = 5, 26, 3 do w:dot(x, 58 + x % 2 * 2, "umber", 2) w:dot(x + 1, 58 + x % 2 * 2, "gold", 5) end
  end })
end

-- The Thurifer: a pierced censer swung on its chain, smoke climbing on either side of it
function windows.thurifer()
  pilgrim("thurifer", 103, { sky = "ember", robe = "dusk", hood = "ash", ground = "ember", beads = { "ember", "lilac" }, emblem = function(w, c)
    for _, s in ipairs({ -1, 1 }) do
      w:set("lilac", stroke(2.8, c + s * 5, 50, c + s * 9, 45, c + s * 7, 39, c + s * 10.5, 33, c + s * 9, 27))
    end
    for y = 38, 43 do w:dot(c + (y % 2 == 0 and 0.5 or -0.5), y, "gold", 5) end
    w:set("gold", function(x, y) return poly(c - 1, 42, c + 1, 42, c + 5, 48, c - 5, 48)(x, y) or both(ellipse(c, 48, 5.6, 5.4), box(0, 48, 32, 64))(x, y) end)
    for _, x in ipairs({ -2, 0, 2 }) do w:dot(c + x + 0.5, 46, "ember", 5) w:dot(c + x + 0.5, 47, "ember", 4) end
    w:brush(box(c - 5, 48.5, c + 5, 49.4), "gold", 5)
  end })
end

-- The Precentor: its staff held up the middle, banded in green, and in the ground the glasses of the six it leads
function windows.precentor()
  pilgrim("precentor", 107, { sky = "violet", robe = "ash", hood = "bone", ground = "smoke", halo = "lilac", corner = "dusk", beads = { "bone", "violet" }, emblem = function(w, c, frame, ground)
    w:set("smoke", stroke(2.6, c, 29, c, 56))
    w:set("bone", poly(c - 3.5, 36, c, 32, c + 3.5, 36, c, 40.5))
    w:brush(disc(c, 36, 1.3), "flame", 4)
    for _, y in ipairs({ 31, 43, 47, 51 }) do w:brush(box(c - 1, y, c + 1, y), "flame", 4) end
    for i, glass in ipairs({ "ruby", "deep", "teal", "leaf", "gold", "ember" }) do
      w:set(glass, box(3 + (i - 1) * 4.34, 57, 3 + i * 4.34, 61))
    end
  end })
end

-- The glebe, 2x4: a thistle head in flower over broad leaves, its roots in the dark
function windows.thistle()
  local w = window("thistle", 2, 4, 89)
  local c = w.cx
  w:set("night", box(0, 0, 32, 64))
  local frame = arch(3, 28, 3, 19, 61)
  local sky = w:set("deep", frame)
  w:quarries(sky, 7, 9)
  local soil = w:set("dusk", both(frame, box(0, 50, 32, 64)))
  w:cutPair(c - 5, 50, c - 9, 62, soil)
  w:pair("bone", stroke(2.2, c, 50, c - 4, 54, c - 8, 56))
  w:set("bone", stroke(2.2, c, 48, c, 60))
  local sun = w:set("teal", disc(c, 17, 11.5))
  for i = 0, 9 do
    local a = i * TAU / 10 + TAU / 20
    w:cut(c, 17, c + math.cos(a) * 12, 17 + math.sin(a) * 12, sun)
  end
  w:set("leaf", stroke(3, c, 24, c, 51))
  -- Leaves in three pairs, the lowest the broadest
  w:pair("leaf", petal(c, 49, math.rad(207), 1, 13, 3.8))
  w:pair("leaf", petal(c, 42, math.rad(218), 1, 13, 3.2))
  w:pair("leaf", petal(c, 34, math.rad(226), 1, 11, 2.6))
  -- The burr and the flower standing out of it
  for i = -3, 3 do w:set(i % 2 == 0 and "rose" or "violet", petal(c, 23, math.rad(270 + i * 19), 3, 17 - math.abs(i), 2.4)) end
  w:set("leaf", ellipse(c, 23, 5.8, 4.8))
  for _, p in ipairs({ { -3, 21 }, { 0, 21 }, { 3, 21 }, { -1.5, 23 }, { 1.5, 23 }, { -4, 23 }, { 4, 23 }, { 0, 25 }, { -3, 25 }, { 3, 25 } }) do w:dot(c + p[1], p[2], "gold", 5) end
  w:border("teal", "rose", 5)
  w:finish(glow(c, 17, 38, 1.4))
end

-- The star, 3x3: a lit star between the nursery's four ribs, its light in rays to the corners
function windows.kindled_star()
  local w = window("kindled_star", 3, 3, 101)
  local c = w.cx
  local sky = w:set("night", box(0, 0, 48, 48))
  w:quarries(sky, 8, 8)
  local field = w:set("deep", disc(c, c, 20.5))
  for i = 0, 15 do
    local a = (i + 0.5) * TAU / 16
    w:cut(c, c, c + math.cos(a) * 21, c + math.sin(a) * 21, field)
  end
  for i = 0, 3 do w:set("ruby", petal(c, c, (i + 0.5) * TAU / 4, 5, 19, 3)) end
  for i = 0, 3 do w:set("violet", petal(c, c, i * TAU / 4, 4, 20.5, 3.6)) end
  for i = 0, 3 do w:set("gold", petal(c, c, i * TAU / 4, 2, 17, 2.4)) end
  w:set("ruby", disc(c, c, 9.6))
  local corona = w:set("gold", disc(c, c, 8.2))
  for i = 0, 7 do
    local a = (i + 0.5) * TAU / 8
    w:cut(c, c, c + math.cos(a) * 9, c + math.sin(a) * 9, corona)
  end
  w:set("bone", disc(c, c, 4.6))
  w:brush(disc(c, c, 2.2), "bone", 5)
  for _, p in ipairs({ { -14, -5 }, { 13, -7 }, { -6, 14 }, { 7, 13 }, { 14, 5 }, { -13, 7 } }) do w:dot(c + p[1], c + p[2], "lilac", 5) end
  w:border("gold", "dusk", 5)
  w:finish(glow(c, c, 26, 1.8))
end

-- The great tree, 5x7: a world tree and an alchemist's in one. Sun and moon hang either side of its crown, its twelve fruits bear the constellations'
-- sigils, one fruit more is dark, and under the ground its roots hold the heart in a serpent's ring and drink from the wells of sulfur, mercury and salt.
local SYMBOLS = {
  sulfur = { "...#...", "..#.#..", ".#...#.", ".#####.", "...#...", ".#####.", "...#..." },
  mercury = { ".#...#.", "..###..", ".#...#.", "..###..", "...#...", ".#####.", "...#..." },
  salt = { "..###..", ".#...#.", "#.....#", "#######", "#.....#", ".#...#.", "..###.." },
}
function windows.world_tree()
  local w = window("world_tree", 5, 7, 131)
  local c = w.cx
  local atlas = Image{ fromFile = textures .. "/gui/research.png" }
  -- A sigil's strokes, white in the atlas inside a dark outline, set in lead over a fruit
  local function sigil(x, y, u)
    for dy = 1, 7 do
      for dx = 1, 7 do
        local p = atlas:getPixel(u + dx, 132 + dy)
        if pc.rgbaA(p) > 127 and pc.rgbaR(p) > 127 then w:dot(x + dx - 4, y + dy - 4, "smoke", 1) end
      end
    end
  end
  w:set("dusk", box(0, 0, 80, 112))
  local frame = arch(3, 76, 3, 36, 109)
  local sky = w:set("night", frame)
  w:quarries(sky, 9, 11)
  local earth = w:set("dusk", both(frame, box(0, 78, 80, 112)))
  w:cutPair(3, 86, 24, 80, earth) w:cutPair(3, 95, 30, 108, earth) w:cutPair(12, 78, 20, 109, earth)
  -- The crown of leaves, in overlapping clumps
  for _, l in ipairs({ { 0, 22, 15, "teal" }, { 15, 30, 13, "leaf" }, { 25, 43, 12, "teal" }, { 25, 57, 11, "leaf" }, { 12, 62, 12, "teal" }, { 11, 45, 13, "leaf" } }) do
    w:pair(l[4], disc(c - l[1], l[2], l[3]))
  end
  -- The trunk, its boughs and its roots
  local fruits = {
    { 40, 13, 110, "F2E6B8" }, { 25, 24, 100, "C8443E" }, { 55, 24, 120, "FFC47A" }, { 12, 39, 90, "9D7BFF" }, { 67, 39, 30, "7FB2EA" }, { 40, 30, 20, "CDB36E" },
    { 26, 43, 50, "6FD6C4" }, { 53, 43, 80, "B79CF0" }, { 12, 57, 70, "B08A5C" }, { 67, 57, 60, "A6C25A" }, { 26, 62, 0, "E08A5E" }, { 53, 62, 10, "D880C8" },
  }
  local bark = w:set("bark", function(x, y)
    if poly(c - 4.5, 60, c - 3, 28, c + 3, 28, c + 4.5, 60, c + 5, 72, c + 10, 80, c - 10, 80, c - 5, 72)(x, y) or stroke(3, c, 14, c, 30)(x, y) then return true end
    for _, f in ipairs(fruits) do
      if f[1] ~= 40 then
        local from = f[2] + 15
        local mid = (f[1] + c) / 2
        if stroke(3, c, from, mid, f[2] + 8, f[1], f[2] + 1)(x, y) then return true end
      end
    end
    return false
  end)
  w:cut(c - 1, 34, c - 2, 50, bark) w:cut(c + 1, 50, c + 2, 66, bark) w:cut(c - 2, 66, c - 4, 80, bark) w:cut(c - 5, 58, c + 5, 55, bark)
  w:pair("bark", stroke(3.4, c - 7, 78, c - 19, 83, c - 26, 92))
  w:pair("bark", stroke(2.4, c - 17, 82, c - 31, 83))
  -- The serpent biting its own tail, the heart lying in its ring
  local scales = w:set("leaf", ring(c, 93, 10.4, 13.6))
  for i = 0, 15 do
    local a = i * TAU / 16
    w:cut(c + math.cos(a) * 10, 93 + math.sin(a) * 10, c + math.cos(a) * 14, 93 + math.sin(a) * 14, scales)
  end
  local hollow = w:set("ruby", disc(c, 93, 10.4))
  for i = 0, 7 do
    local a = (i + 0.5) * TAU / 8
    w:cut(c, 93, c + math.cos(a) * 11, 93 + math.sin(a) * 11, hollow)
  end
  w:pair("bark", stroke(2.4, c - 3, 80, c - 4, 86))
  local heart = w:set("violet", function(x, y)
    return disc(c - 2.8, 90.6, 3.8)(x, y) or disc(c + 2.8, 90.6, 3.8)(x, y) or poly(c - 6.4, 92, c + 6.4, 92, c + 0.4, 100.4)(x, y)
  end)
  w:cut(c, 87, c, 100, heart)
  w:dot(c - 4, 89, "lilac", 5) w:dot(c - 3, 89, "lilac", 5) w:dot(c - 4, 90, "lilac", 5) w:dot(c + 3, 89, "lilac", 5)
  -- Its head at the foot of the ring, the tail in its jaws
  w:set("leaf", poly(c - 5, 103, c + 1, 102.5, c + 4.5, 105, c + 1, 108.5, c - 5, 107.5))
  w:dot(c + 0.5, 104.5, "gold", 5) w:dot(c + 3.5, 106, "bone", 5) w:dot(c + 2.5, 107, "bone", 5)
  -- The three wells: sulfur under one root, salt under the other, and mercury in the trunk between them all
  w:rimmed(12, 97, "ember", 6) w:symbol(12, 97, SYMBOLS.sulfur, "smoke", 1)
  w:rimmed(67, 97, "bone", 6) w:symbol(67, 97, SYMBOLS.salt, "smoke", 1)
  w:rimmed(40, 74, "deep", 6) w:symbol(40, 74, SYMBOLS.mercury, "bone", 5)
  -- Sun and moon
  for i = 0, 7 do
    w:set("gold", petal(12, 16, (i + 0.5) * TAU / 8, 3, 9, 1.8))
    w:cut(67 + math.cos(i * TAU / 8) * 6, 16 + math.sin(i * TAU / 8) * 6, 67 + math.cos(i * TAU / 8) * 13, 16 + math.sin(i * TAU / 8) * 13, sky)
  end
  w:set("ember", disc(12, 16, 5))
  w:brush(disc(12, 16, 2.6), "gold", 5)
  w:set("deep", disc(67, 16, 7.4))
  w:set("lilac", less(disc(67, 16, 6.4), disc(69.8, 14.4, 5)))
  -- The fruits, each in its constellation's own colour, and the dark one among them
  for i, f in ipairs(fruits) do
    local glass = "fruit" .. i
    local base = ramp(f[4])[1]
    GLASS[glass] = {}
    for tone, k in ipairs({ 0.62, 0.76, 0.9, 1, 1.12 }) do
      GLASS[glass][tone] = { math.min(255, math.floor(base[1] * k)), math.min(255, math.floor(base[2] * k)), math.min(255, math.floor(base[3] * k)) }
    end
    w:rimmed(f[1], f[2], glass, 5.6)
    sigil(f[1], f[2], f[3])
  end
  w:set("ash", disc(40, 50, 5.4))
  w:set("smoke", disc(40, 50, 4.2))
  w:border("gold", "violet", 6)
  w:finish(glow(c, 38, 62, 1.5))
end

-- The athanor, 2x6: the furnace between its two crucibles, the vessel on it whose arms lead what rises back into it, and a phoenix risen out of its neck
function windows.athanor()
  local w = window("athanor", 2, 6, 151)
  local c = w.cx
  w:set("dusk", box(0, 0, 32, 96))
  local frame = arch(3, 28, 3, 19, 93)
  local sky = w:set("night", frame)
  w:quarries(sky, 7, 9)
  local halo = w:set("deep", disc(c, 20, 12))
  for i = 0, 11 do
    local a = (i + 0.5) * TAU / 12
    w:cut(c, 20, c + math.cos(a) * 13, 20 + math.sin(a) * 13, halo)
  end
  local floor = w:set("umber", both(frame, box(0, 84, 32, 96)))
  w:cutPair(c - 5, 84, c - 8, 93, floor)
  -- The phoenix facing left, its wings lifted and its tail still flame in the vessel's neck
  w:set("ruby", petal(c, 25, math.rad(65), 3, 14, 2.4))
  w:set("ruby", petal(c, 25, math.rad(115), 3, 14, 2.4))
  w:set("gold", petal(c, 25, math.rad(90), 3, 15, 2.6))
  local wing = poly(c - 2, 28, c - 5, 30.5, c - 8, 29.5, c - 10.5, 26, c - 12, 21, c - 11.6, 12, c - 8.4, 16.5, c - 5, 19, c - 2, 22)
  w:pair("ember", wing)
  -- Its feathers are painted, too fine to be leaded: gold along the shoulder and red between the quills
  for _, side in ipairs({ -1, 1 }) do
    local function onWing(x, y) return wing(c + side * -1 * (x - c), y) end
    for _, q in ipairs({ { 11, 17 }, { 10.5, 22 }, { 9, 26 }, { 6, 29 } }) do
      w:brush(both(stroke(0.9, c + side * 3, 25, c + side * q[1], q[2]), onWing), "ruby", 3)
    end
    w:brush(both(stroke(2.4, c + side * 3, 22.5, c + side * 8, 18, c + side * 11, 13), onWing), "gold", 5)
  end
  w:set("gold", function(x, y)
    return poly(c - 2.6, 20, c + 2.6, 20, c + 3.4, 25, c, 31, c - 3.4, 25)(x, y) or stroke(3.4, c + 0.5, 21, c + 1.4, 17, c, 13.5)(x, y) or disc(c - 0.5, 12.5, 2.7)(x, y)
  end)
  w:brush(poly(c - 3, 11.4, c - 5.6, 13.2, c - 3, 14), "bone", 4)
  w:dot(c - 1.5, 12, "smoke", 1)
  w:brush(stroke(1.2, c + 0.5, 9, c + 3.5, 7), "ember", 5) w:brush(stroke(1.2, c + 1.5, 10.5, c + 4.5, 9), "ember", 4)
  for _, d in ipairs({ { -1, 23 }, { 1, 23 }, { 0, 25 }, { -2, 25 }, { 2, 25 }, { -1, 27 }, { 1, 27 } }) do w:dot(c + d[1], d[2], "ember", 4) end
  -- The vessel, its arms leading back into its belly
  w:pair("ley", stroke(2.6, c - 2, 41, c - 8, 40.5, c - 10.4, 44, c - 7, 49))
  w:set("violet", function(x, y) return disc(c, 48.5, 7.4)(x, y) or box(c - 2.6, 38, c + 2.6, 44)(x, y) end)
  w:brush(both(disc(c, 48.5, 6.4), box(0, 41, 32, 47)), "teal", 4)
  w:brush(box(c - 1.6, 39, c + 1.6, 43), "teal", 4)
  w:brush(both(disc(c, 48.5, 6.4), box(0, 47, 32, 48)), "lilac", 4)
  w:brush(stroke(1.2, c - 4, 46, c - 3, 44), "ley", 5)
  w:set("gold", box(c - 3.6, 36, c + 3.6, 38))
  for _, d in ipairs({ { -3, 51 }, { 2, 53 }, { 3, 50 }, { -1, 53 }, { 0, 45 }, { 1, 42 } }) do w:dot(c + d[1], d[2], "lilac", 5) end
  -- The furnace
  local stone = w:set("ash", box(c - 6.5, 58, c + 6.5, 83))
  for i = 0, 3 do
    w:cutPair(c - 6.5, 62 + i * 5, c, 62 + i * 5, stone)
    if i < 3 then w:cutPair(c - (i % 2 == 0 and 4.5 or 6), 62 + i * 5, c - (i % 2 == 0 and 5 or 6.5), 67 + i * 5, stone) end
  end
  w:cutPair(c - 2.5, 58, c - 2.5, 62, stone)
  w:set("ruby", box(c - 8.5, 56, c + 8.5, 59))
  w:set("ash", box(c - 7.5, 82, c + 7.5, 86))
  w:set("ruby", arch(c - 4.6, c + 4.6, 64, 70, 81))
  w:brush(poly(c - 3.6, 80.6, c - 3.6, 74, c - 2, 76, c - 0.6, 67.5, c + 1.6, 73, c + 2.6, 71, c + 3.6, 75, c + 3.6, 80.6), "ember", 4)
  w:brush(poly(c - 2.6, 80.6, c - 2.6, 77, c - 1, 78, c, 71, c + 1.6, 77, c + 2.6, 75, c + 2.6, 80.6), "gold", 5)
  w:brush(poly(c - 1.6, 80.6, c, 75, c + 1.6, 80.6), "bone", 5)
  -- A crucible at each side, sulfur in one and quicksilver in the other
  for _, k in ipairs({ { 6, "ember", 5 }, { 25, "lilac", 5 } }) do
    w:set("umber", poly(k[1] - 2.4, 76, k[1] + 2.4, 76, k[1] + 1.8, 85, k[1] - 1.8, 85))
    w:brush(box(k[1] - 1.4, 76, k[1] + 1.4, 77), k[2], k[3])
    w:dot(k[1], 72, k[2], 5) w:dot(k[1] - 1, 69, k[2], 4)
  end
  w:border("ember", "teal", 5)
  w:finish(function(x, y) return math.max(glow(c, 20, 26, 1.7)(x, y), glow(c, 74, 26, 1.7)(x, y)) end)
end

-- The same three signs for a window of two blocks, which has two columns in its middle
local WIDE_SYMBOLS = {
  sulfur = { "...##...", "..#..#..", "..#..#..", ".#....#.", "########", "...##...", ".######.", "...##...", "...##..." },
  mercury = { ".#....#.", "..####..", ".#....#.", ".#....#.", "..####..", "...##...", ".######.", "...##...", "...##..." },
  salt = { "..####..", ".#....#.", "#......#", "#......#", "########", "#......#", "#......#", ".#....#.", "..####.." },
}
-- The three principles, 2x6: salt in the dark, quicksilver over it and sulfur in the red, two serpents winding up round them to sun and moon made one
function windows.tria_prima()
  local w = window("tria_prima", 2, 6, 167)
  local c = w.cx
  w:set("dusk", box(0, 0, 32, 96))
  local frame = arch(3, 28, 3, 19, 93)
  local red = w:set("ruby", frame)
  local blue = w:set("deep", both(frame, box(0, 44, 32, 96)))
  local black = w:set("smoke", both(frame, box(0, 66, 32, 96)))
  for i = 0, 11 do
    local a = i * TAU / 12
    w:cut(c, 14, c + math.cos(a) * 40, 14 + math.sin(a) * 40, red)
  end
  w:cutPair(3, 55, c, 55, blue)
  w:cutPair(3, 77, c, 77, black) w:cutPair(c, 84, c - 9, 93, black)
  -- Two serpents, each passing over the other by turns, their backs barred with paint
  local function way(side, y) return c + side * 9.2 * math.cos((y - 33) * math.pi / 22) end
  local function serpent(side, from, to)
    local points = {}
    for y = from, to do points[#points + 1] = way(side, y) points[#points + 1] = y end
    return stroke(4.2, table.unpack(points))
  end
  local bodies = {
    [w:set("gold", serpent(-1, 26, 89))] = -1,
    [w:set("lilac", serpent(1, 26, 89))] = 1,
    [w:set("gold", serpent(-1, 60, 72))] = -1,
  }
  for y = 28, 89 do
    for x = 0, 31 do
      local side = bodies[w.id[y][x]]
      -- A bar every four rows down the middle of its back
      if side and y % 4 < 1 and math.abs(x - way(side, y)) < 1.3 then w:dot(x, y, side < 0 and "ember" or "violet", 4) end
    end
  end
  for _, s in ipairs({ { -1, "gold" }, { 1, "lilac" } }) do
    w:set(s[2], poly(c + s[1] * 5, 21, c + s[1] * 8, 21.5, c + s[1] * 10, 25, c + s[1] * 9, 29, c + s[1] * 5.4, 28, c + s[1] * 4, 24))
    w:dot(c + s[1] * 6.5, 24, "smoke", 1)
    w:dot(c + s[1] * 5.5, 20, "ember", 5)
  end
  w:rimmed(c, 33, "ember", 5.6) w:symbol(c, 33, WIDE_SYMBOLS.sulfur, "smoke", 1)
  w:rimmed(c, 55, "bone", 5.6) w:symbol(c, 55, WIDE_SYMBOLS.mercury, "smoke", 1)
  w:rimmed(c, 77, "teal", 5.6) w:symbol(c, 77, WIDE_SYMBOLS.salt, "bone", 5)
  -- Sun and moon, half and half in one ring
  w:set("gold", both(disc(c, 13, 6.9), box(0, 0, c, 40)))
  w:set("night", both(disc(c, 13, 6.9), box(c, 0, 40, 40)))
  w:brush(both(disc(c, 13, 3.4), box(0, 0, c, 40)), "ember", 4)
  w:brush(both(disc(c, 13, 2.2), box(0, 0, c, 40)), "gold", 5)
  w:brush(less(both(disc(c, 13, 5.9), box(c + 1, 0, 40, 40)), disc(c - 0.5, 13, 4)), "lilac", 5)
  w:border("lilac", "gold", 5)
  w:finish(glow(c, 30, 56, 1.6))
end

for name, draw in pairs(windows) do
  if not only or only == name then draw() end
end

-- Plain leaded glass: clear quarries with a breath of violet, whose diamonds run on from block to block
if not only then
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local a, b = (x + y) % 8, (x - y) % 8
      if a == 0 or b == 0 then
        local c = a == b and LEAD_LIT or LEAD
        img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
      else
        local quarry = hash((x + y) // 8 % 2 * 2 + (x - y) // 8 % 2, 3, 7)
        local tones = quarry < 0.3 and GLASS.lilac or GLASS.ash
        local c = tones[(a == 1 or b == 7) and 4 or 5]
        img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], hash(x, y, 13) < 0.08 and 150 or 112))
      end
    end
  end
  img:saveAs(blockDir .. "/leaded_glass.png")
  local top = Image(16, 16, ColorMode.RGB)
  local bar = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local c = hash(x, y, 17) < 0.3 and LEAD_LIT or { 32, 27, 38 }
      if x >= 7 and x <= 8 then top:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
      bar:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
    end
  end
  top:saveAs(blockDir .. "/leaded_glass_pane_top.png")
  bar:saveAs(windowsDir .. "/came.png")
end
