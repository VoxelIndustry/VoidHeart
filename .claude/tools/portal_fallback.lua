-- Draws the fallback for a player's portal, shown where its shader surface can't run (under a shader pack) and in research scenes: near black teal void
-- with blots of ink fading in and out and a mote or two twinkling, in the surface's own palette. Six variants that share an edgeless background, so
-- blocks of a large portal mix them without seams or a grid. Each is a 16-frame vertical strip.
-- Params: out=<dir>
local out = app.params["out"]
local FRAMES = 16
local VARIANTS = 6

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end

local function rgb(r, g, b) return Color{ r = r, g = g, b = b, a = 255 } end

-- portal_surface.fsh's VOID, its sheen, INK, INK_LIGHT and MOTE
local VOID = rgb(3, 8, 8)
local SHEEN = rgb(5, 13, 13)
local INK = { rgb(5, 17, 16), rgb(8, 27, 24), rgb(11, 37, 33), rgb(14, 47, 41) }
local MOTE = { rgb(30, 72, 60), rgb(84, 179, 143) }

local function strip()
  return Image(16, 16 * FRAMES, ColorMode.RGB)
end

local function put(img, frame, x, y, c)
  img:drawPixel(x, frame * 16 + y, c)
end

local function variant(index)
  seed = 7919 * (index + 1)
  local img = strip()
  -- The background: the same speckle in every frame, never touching anything but itself across an edge
  local speck = {}
  for y = 0, 15 do
    speck[y] = {}
    for x = 0, 15 do speck[y][x] = rand() < 0.12 end
  end
  -- Blots: irregular patches grown by a short random walk, kept a pixel off the edges, each fading in and out on its own phase in whole steps
  local blots = {}
  for b = 1, 3 + math.floor(rand() * 2) do
    local x, y = 2 + math.floor(rand() * 12), 2 + math.floor(rand() * 12)
    local seen, cells = {}, {}
    for step = 1, 7 + math.floor(rand() * 8) do
      for dy = -1, 1 do
        for dx = -1, 1 do
          local px, py = x + dx, y + dy
          local key = px .. "," .. py
          if px >= 1 and px <= 14 and py >= 1 and py <= 14 and not seen[key] and (dx == 0 and dy == 0 or rand() < 0.45) then
            seen[key] = true
            cells[#cells + 1] = { x = px, y = py, core = dx == 0 and dy == 0 }
          end
        end
      end
      local dir = math.floor(rand() * 4)
      x = math.max(1, math.min(14, x + (dir == 0 and 1 or dir == 1 and -1 or 0)))
      y = math.max(1, math.min(14, y + (dir == 2 and 1 or dir == 3 and -1 or 0)))
    end
    blots[#blots + 1] = { cells = cells, phase = math.floor(rand() * FRAMES) }
  end
  local motes = {}
  for m = 1, 1 + math.floor(rand() * 2) do
    motes[#motes + 1] = { x = 1 + math.floor(rand() * 14), y = 1 + math.floor(rand() * 14), phase = math.floor(rand() * FRAMES) }
  end

  for frame = 0, FRAMES - 1 do
    for y = 0, 15 do
      for x = 0, 15 do put(img, frame, x, y, speck[y][x] and SHEEN or VOID) end
    end
    for _, blot in ipairs(blots) do
      -- Rises 1 2 3 and falls back over ten frames, then rests faint for the rest of the loop
      local t = (frame + blot.phase) % FRAMES
      local level = t < 10 and ({ 1, 2, 2, 3, 3, 3, 2, 2, 1, 1 })[t + 1] or 1
      if level >= 0 then
        for _, cell in ipairs(blot.cells) do
          local shade = cell.core and level + 1 or level
          if shade >= 1 then put(img, frame, cell.x, cell.y, INK[math.min(shade, 4)]) end
        end
      end
    end
    for _, mote in ipairs(motes) do
      local t = (frame + mote.phase) % FRAMES
      if t < 3 then put(img, frame, mote.x, mote.y, MOTE[t == 1 and 2 or 1]) end
    end
  end

  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/portal_void_" .. index .. ".png")
  sprite:close()
end

for index = 0, VARIANTS - 1 do variant(index) end
