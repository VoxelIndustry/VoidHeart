-- Draws the strands of creation, the threads spun from them, both once inert, and the plain faces of the Stasis Field, from voidstone_polished.
-- The Stasis Field's covenant looks are then drawn from those plain faces by covenant_textures.lua, so run that after this one.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures" --script .claude/tools/creation_textures.lua

local dir = app.params["dir"]
local pc = app.pixelColor

local function hex(text)
  return pc.rgba(tonumber(text:sub(1, 2), 16), tonumber(text:sub(3, 4), 16), tonumber(text:sub(5, 6), 16), 255)
end

local CLEAR = pc.rgba(0, 0, 0, 0)
local OUTLINE = hex("261B29")

-- A strand's light: a white-gold core, gold along it, and now and then a prismatic glint, as the beginning of every colour
local LIVE = { core = hex("FFF6D8"), gold = hex("F2D58A"), deep = hex("B8863A"), violet = hex("BFA9E8"), teal = hex("6BDBC0") }
-- Gone still: the same strand in voidstone greys
local DEAD = { core = hex("8A8590"), gold = hex("57545E"), deep = hex("3E3C45"), violet = hex("57545E"), teal = hex("45464B") }

local function key(x, y)
  return x .. "," .. y
end

-- Draws a path of {x, y, tone} points, tone naming a colour of the palette, outlined on its four sides where nothing else is drawn
local function strand(img, palette, paths)
  local taken = {}
  for _, path in ipairs(paths) do
    for _, p in ipairs(path) do
      taken[key(p[1], p[2])] = true
    end
  end
  for _, path in ipairs(paths) do
    for _, p in ipairs(path) do
      for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local x, y = p[1] + d[1], p[2] + d[2]
        if x >= 0 and y >= 0 and x < 16 and y < 16 and not taken[key(x, y)] then
          img:drawPixel(x, y, OUTLINE)
        end
      end
    end
  end
  for _, path in ipairs(paths) do
    for _, p in ipairs(path) do
      img:drawPixel(p[1], p[2], palette[p[3]])
    end
  end
end

local function blank()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

-- One strand, wavering from the lower left to the upper right, fraying at both ends
local STRAND = {
  { 1, 14, "deep" }, { 2, 13, "gold" }, { 3, 12, "core" }, { 3, 11, "gold" }, { 4, 10, "core" }, { 5, 10, "violet" },
  { 6, 9, "core" }, { 6, 8, "gold" }, { 7, 7, "core" }, { 8, 7, "core" }, { 9, 6, "gold" }, { 9, 5, "core" },
  { 10, 4, "teal" }, { 11, 4, "core" }, { 12, 3, "gold" }, { 13, 2, "core" }, { 14, 1, "deep" },
}

-- Three strands twisted round each other into a thread, crossing every few pixels, with a loose fibre at each end
local THREAD_A = {
  { 2, 13, "deep" }, { 3, 12, "gold" }, { 4, 12, "core" }, { 5, 11, "gold" }, { 6, 9, "core" }, { 7, 9, "gold" },
  { 8, 8, "core" }, { 9, 6, "gold" }, { 10, 6, "core" }, { 11, 5, "gold" }, { 12, 3, "core" }, { 13, 2, "deep" },
}
local THREAD_B = {
  { 3, 13, "deep" }, { 4, 11, "core" }, { 5, 10, "violet" }, { 6, 10, "gold" }, { 7, 8, "core" }, { 8, 7, "gold" },
  { 9, 7, "teal" }, { 10, 5, "gold" }, { 11, 4, "core" }, { 12, 4, "gold" }, { 13, 3, "deep" },
}
local THREAD_C = {
  { 2, 12, "deep" }, { 3, 11, "gold" }, { 4, 10, "deep" }, { 5, 9, "gold" }, { 6, 8, "deep" }, { 7, 7, "core" },
  { 8, 6, "deep" }, { 9, 5, "core" }, { 10, 4, "deep" }, { 11, 3, "gold" }, { 12, 2, "deep" },
  { 1, 14, "gold" }, { 14, 1, "gold" },
}

local function save(img, name)
  img:saveAs(dir .. "/" .. name .. ".png")
end

for _, look in ipairs({ { LIVE, "strand_of_creation", "creation_thread" }, { DEAD, "inert_strand", "inert_thread" } }) do
  local one = blank()
  strand(one, look[1], { STRAND })
  save(one, "item/" .. look[2])
  local thread = blank()
  strand(thread, look[1], { THREAD_C, THREAD_A, THREAD_B })
  save(thread, "item/" .. look[3])
end

-- The Stasis Field: polished voidstone with a thin bronze inlay, a ring on the top round a lens of stilled light and a band round the sides. The lens
-- and the side's glint are left dark here; covenant_textures.lua lights or dims them for each look.
local function load(name)
  local sprite = app.open(dir .. "/" .. name .. ".png")
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local INLAY = hex("57301F")
local INLAY_HIGH = hex("7A3F2A")
local SOCKET = hex("1B1017")

local top = load("block/voidstone_polished")
-- A ring of radius five round the middle, lit on its upper left edge
for y = 0, 15 do
  for x = 0, 15 do
    local dx, dy = x - 7.5, y - 7.5
    local r = math.sqrt(dx * dx + dy * dy)
    if r > 4.6 and r < 5.6 then
      top:drawPixel(x, y, (dx + dy < 0) and INLAY_HIGH or INLAY)
    elseif r < 2.2 then
      top:drawPixel(x, y, SOCKET)
    end
  end
end
save(top, "block/stasis_field_top")

local side = load("block/voidstone_polished")
for x = 0, 15 do
  side:drawPixel(x, 2, INLAY)
  side:drawPixel(x, 13, INLAY)
end
for x = 6, 9 do
  side:drawPixel(x, 5, SOCKET)
  side:drawPixel(x, 6, SOCKET)
end
save(side, "block/stasis_field_side")
