-- The Cathedral's hazards: a censer's anchor boss carved into the vault, the brass censer itself, a lancet's broken pane and a rack of votive candles.
-- The anchor wears the nave's stone-brick greys, the censer old brass with embers glowing through its piercings, the pane the four stained-glass colours.
--
-- "C:/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/cathedral_textures.lua

local out = app.params["out"] or "."
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local CLEAR = pc.rgba(0, 0, 0, 0)
local MORTAR = hex("#3F3F42")
local STONE_DARK = hex("#5A5A5C")
local STONE = hex("#6B6B6D")
local STONE_LIGHT = hex("#7E7E80")
local STONE_PALE = hex("#929294")
local BRASS_DEEP = hex("#2E2110")
local BRASS_DARK = hex("#4F3A1C")
local BRASS = hex("#7C5E2A")
local BRASS_LIGHT = hex("#A6823A")
local BRASS_SHINE = hex("#CDA955")
local EMBER = hex("#D2581C")
local EMBER_HOT = hex("#F5A23A")
local IRON_DEEP = hex("#1C1B1F")
local IRON_DARK = hex("#2A292E")
local IRON = hex("#3A3940")
local IRON_LIGHT = hex("#55545C")
local WAX_SHADE = hex("#C9B994")
local WAX = hex("#E2D6B4")
local WAX_LIGHT = hex("#F1E9D2")
local LEAD = hex("#24222A")
local GLASS = {
  { hex("#4A2470"), hex("#6C3A9A"), hex("#8C5BBE") },
  { hex("#6E1C1C"), hex("#962C28"), hex("#B84A3E") },
  { hex("#1E3470"), hex("#2E4E9E"), hex("#4A6EC0") },
  { hex("#8A6A14"), hex("#B8901E"), hex("#D8B440") },
}

-- A fixed scatter, so a texture comes out the same every run
local seed = 8191
local function rand(n)
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed % n
end

local function canvas()
  return Image(16, 16, ColorMode.RGB)
end

local function speckle(img, a, b, c)
  for y = 0, 15 do
    for x = 0, 15 do
      local r = rand(10)
      img:drawPixel(x, y, r < 2 and c or (r < 6 and a or b))
    end
  end
end

-- The anchor's underside: a round boss carved in the vault's stone, a bronze ring set in it and the eyelet the chain hangs from
local function anchorBottom()
  local img = canvas()
  speckle(img, STONE, STONE_DARK, STONE_LIGHT)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local d = math.sqrt(dx * dx + dy * dy)
      if d > 6.6 and d <= 7.6 then img:drawPixel(x, y, MORTAR) end
      if d <= 6.6 then
        -- Carved petals, lit from the top left
        local petal = math.floor((math.atan(dy, dx) + math.pi) / (math.pi / 4)) % 2
        img:drawPixel(x, y, petal == 0 and STONE_LIGHT or STONE)
        if dx + dy < -4 and d > 4.5 then img:drawPixel(x, y, STONE_PALE) end
        if dx + dy > 4 and d > 4.5 then img:drawPixel(x, y, STONE_DARK) end
      end
      if d > 2.4 and d <= 3.6 then img:drawPixel(x, y, (dx + dy < 0) and BRASS_LIGHT or BRASS) end
      if d <= 1.2 then img:drawPixel(x, y, BRASS_DEEP) end
    end
  end
  img:saveAs(out .. "/censer_anchor_bottom.png")
end

-- Its sides and top: the vault's stone bricks, two courses of eight
local function anchorSide()
  local img = canvas()
  for y = 0, 15 do
    for x = 0, 15 do
      local course = math.floor(y / 8)
      local joint = (y % 8 == 7) or ((x + course * 8) % 16 == 15)
      local r = rand(10)
      img:drawPixel(x, y, joint and MORTAR or (r < 2 and STONE_LIGHT or (r < 6 and STONE or STONE_DARK)))
      if not joint and y % 8 == 0 then img:drawPixel(x, y, STONE_PALE) end
    end
  end
  img:saveAs(out .. "/censer_anchor.png")
end

-- The censer's sides: hammered brass pierced in two rows of crosses, embers glowing behind them
local function censerSide()
  local img = canvas()
  speckle(img, BRASS, BRASS_DARK, BRASS_LIGHT)
  for x = 0, 15 do
    img:drawPixel(x, 0, BRASS_SHINE)
    img:drawPixel(x, 1, BRASS_LIGHT)
    img:drawPixel(x, 14, BRASS_DARK)
    img:drawPixel(x, 15, BRASS_DEEP)
  end
  for _, row in ipairs({ 5, 10 }) do
    for _, cx in ipairs({ 3, 8, 13 }) do
      local cxx = cx + (row == 10 and -1 or 0)
      img:drawPixel(cxx, row, EMBER_HOT)
      img:drawPixel(cxx - 1, row, EMBER)
      img:drawPixel(cxx + 1, row, EMBER)
      img:drawPixel(cxx, row - 1, EMBER)
      img:drawPixel(cxx, row + 1, EMBER)
      img:drawPixel(cxx + 1, row + 1, BRASS_DEEP)
    end
  end
  img:saveAs(out .. "/censer.png")
end

-- Its lid and foot: a domed brass cap with the ring the chain holds
local function censerTop()
  local img = canvas()
  speckle(img, BRASS, BRASS_LIGHT, BRASS_DARK)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local d = math.sqrt(dx * dx + dy * dy)
      if d > 6 then img:drawPixel(x, y, BRASS_DARK) end
      if d < 4 and dx + dy < 0 then img:drawPixel(x, y, BRASS_SHINE) end
      if d > 1.5 and d <= 2.5 then img:drawPixel(x, y, BRASS_DEEP) end
    end
  end
  img:saveAs(out .. "/censer_top.png")
end

-- A lancet's lowest pane, broken: shards of the four glasses in their lead cames around a jagged hole
local function brokenLancet()
  local img = canvas()
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, CLEAR)
    end
  end
  -- The hole's edge, as a radius per column of angle, roughened
  local edge = {}
  for i = 0, 15 do
    edge[i] = 4.2 + rand(30) / 10
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 9
      local d = math.sqrt(dx * dx + dy * dy)
      local slot = math.floor((math.atan(dy, dx) + math.pi) / (2 * math.pi) * 16) % 16
      local frame = x == 0 or x == 15 or y == 15
      if frame then
        img:drawPixel(x, y, LEAD)
      elseif d > edge[slot] then
        -- Leaded quarries: each diamond its own glass
        local u, v = math.floor((x + y) / 5), math.floor((x - y + 16) / 5)
        local glass = GLASS[(u * 3 + v) % 4 + 1]
        local came = (x + y) % 5 == 0 or (x - y + 16) % 5 == 0
        local shade = (d < edge[slot] + 1) and glass[3] or glass[(x + y) % 3 == 0 and 1 or 2]
        img:drawPixel(x, y, came and LEAD or shade)
      end
    end
  end
  img:saveAs(out .. "/broken_lancet.png")
end

-- The rack: blackened iron, its tray scaled with old wax
local function rackIron()
  local img = canvas()
  speckle(img, IRON, IRON_DARK, IRON_DEEP)
  for x = 0, 15 do
    img:drawPixel(x, 0, IRON_LIGHT)
  end
  for i = 1, 8 do
    img:drawPixel(rand(16), rand(16), WAX_SHADE)
  end
  img:saveAs(out .. "/votive_rack.png")
end

-- The candles: worn wax, lighter where it has run down their sides
local function candle()
  local img = canvas()
  for y = 0, 15 do
    for x = 0, 15 do
      local r = rand(8)
      img:drawPixel(x, y, r == 0 and WAX_SHADE or (r < 3 and WAX_LIGHT or WAX))
    end
  end
  for x = 0, 15, 2 do
    img:drawPixel(x, 0, IRON_DEEP)
  end
  img:saveAs(out .. "/votive_candle.png")
end

anchorBottom()
anchorSide()
censerSide()
censerTop()
brokenLancet()
rackIron()
candle()
print("cathedral textures written to " .. out)
