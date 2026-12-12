-- Draws the sheets the litanies taught by a fight leave in the world.
-- rooting.png: Treant's Rooting, the roots spread on the ground round whoever took root, seen from above. A knot at the middle and eight roots
-- wandering out from it, each forking once or twice and thinning to its tip, in the treant's bark browns lit on one side, with a faint offering-gold
-- glint along their spines. Clear between them, so the ground shows through.
-- Params: out=<dir> (textures/entity/litany)
local out = app.params["out"]
local pc = app.pixelColor

local seed = 23
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end

local function hex(h, alpha)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), alpha or 255)
end

-- Bark from darkest to its lit edge, and the glint
local BARK = { "#1F160B", "#292011", "#311F0E", "#3E2814", "#4F3519", "#634422" }
local GLINT = "#C9A44A"
local SIZE = 32

local function rooting()
  local image = Image(SIZE, SIZE, ColorMode.RGB)
  -- Thickness and shade laid down per pixel, keeping the thickest root at each
  local width, lit = {}, {}
  local function put(x, y, w, l)
    x, y = math.floor(x + 0.5), math.floor(y + 0.5)
    if x < 0 or y < 0 or x >= SIZE or y >= SIZE then return end
    local k = x + y * SIZE
    if (width[k] or 0) < w then
      width[k] = w
      lit[k] = l
    end
  end
  local function stroke(x, y, w, l)
    local r = w / 2
    for dy = -math.ceil(r), math.ceil(r) do
      for dx = -math.ceil(r), math.ceil(r) do
        if dx * dx + dy * dy <= r * r + 0.3 then
          -- Lit toward the top left, shaded toward the bottom right
          put(x + dx, y + dy, w, l - (dx + dy) / (r + 1) * 0.5)
        end
      end
    end
  end
  local function root(x, y, angle, w, steps, depth)
    for i = 1, steps do
      angle = angle + (rand() - 0.5) * 0.35
      x = x + math.cos(angle)
      y = y + math.sin(angle)
      w = math.max(1, w - 0.13)
      stroke(x, y, w, 0.5)
      if depth < 2 and i > 3 and rand() < 0.12 then
        root(x, y, angle + (rand() < 0.5 and -1 or 1) * (0.5 + rand() * 0.4), w * 0.6, math.floor(steps * 0.5), depth + 1)
      end
    end
  end
  local mid = SIZE / 2 - 0.5
  stroke(mid, mid, 4, 0.7)
  local roots = 8
  for i = 0, roots - 1 do
    local angle = i / roots * math.pi * 2 + (rand() - 0.5) * 0.25
    root(mid, mid, angle, 2.8, 13 + math.floor(rand() * 3), 0)
  end
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      local k = x + y * SIZE
      local w = width[k]
      if w then
        local l = math.max(0, math.min(1, lit[k] + (rand() - 0.5) * 0.25))
        local shade = BARK[1 + math.floor(l * (#BARK - 1) + 0.5)]
        -- The glint runs only along the spines of the thicker roots, and rarely
        if w >= 2 and lit[k] > 0.62 and rand() < 0.07 then shade = GLINT end
        image:drawPixel(x, y, hex(shade))
      end
    end
  end
  -- A darker rim round every root, where it meets the ground
  local rimmed = image:clone()
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      if pc.rgbaA(image:getPixel(x, y)) > 0 then
        for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
          local nx, ny = x + d[1], y + d[2]
          if nx >= 0 and ny >= 0 and nx < SIZE and ny < SIZE and pc.rgbaA(image:getPixel(nx, ny)) == 0 then
            rimmed:drawPixel(nx, ny, hex("#140D06", 200))
          end
        end
      end
    end
  end
  local sprite = Sprite(SIZE, SIZE, ColorMode.RGB)
  sprite.cels[1].image = rimmed
  sprite:saveAs(out .. "/rooting.png")
  sprite:close()
end

rooting()
