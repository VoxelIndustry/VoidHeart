-- Draws harvested ground, what a breach's harvest leaves of the land: pale grey ash cracked into dry plates, each plate lit a shade on its upper left and
-- shadowed under, dark seams between, a fleck of bone here and there. Four drawings, picked at random by weight, each tiling with any other since the
-- cracks wrap round the tile and every edge pixel is a plate's middle grey or a seam. Keep the weights matching InvasionDatagen.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] [--script-param "preview=<folder>"] \
--     --script ".claude/tools/harvested_ground.lua"
-- preview also draws a 10 x 10 sample of the variants laid at random by weight.
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/block"
local PREVIEW = app.params["preview"]
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
end

local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end

-- Ash, dark to light: the seam, then the plates' shades
local SEAM = hex("5A5550")
local SEAM_EDGE = hex("736E67")
local ASH = { hex("8C8780"), hex("958F88"), hex("9D9890"), hex("A59F97"), hex("ADA79E") }
local BONE = hex("C9C0AE")
local BONE_SHADE = hex("A79E8C")

-- Plates: jittered points on the 16 pixel torus; a pixel belongs to its nearest point's plate, and lies on a crack where the nearest two are nearly
-- as near as each other
local function draw(name, seed, plates, bones)
  local r = random(seed)
  local points = {}
  for i = 1, plates do points[i] = { r() * 16, r() * 16, r(3) } end
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local best, second, index = 99, 99, 1
      for i, p in ipairs(points) do
        local dx = math.abs(x + 0.5 - p[1]); dx = math.min(dx, 16 - dx)
        local dy = math.abs(y + 0.5 - p[2]); dy = math.min(dy, 16 - dy)
        local d = math.sqrt(dx * dx + dy * dy)
        if d < best then second = best; best = d; index = i elseif d < second then second = d end
      end
      local gap = second - best
      local color
      if gap < 0.32 then
        color = SEAM
      elseif gap < 0.75 then
        color = SEAM_EDGE
      else
        -- Lit toward the upper left of its plate, shadowed toward the lower right, each plate a shade of its own
        local p = points[index]
        local dx = x + 0.5 - p[1]; if dx > 8 then dx = dx - 16 elseif dx < -8 then dx = dx + 16 end
        local dy = y + 0.5 - p[2]; if dy > 8 then dy = dy - 16 elseif dy < -8 then dy = dy + 16 end
        local lit = -(dx + dy) / 9
        local shade = 2 + p[3] + (lit > 0.5 and 1 or (lit < -0.6 and -1 or 0))
        if r(14) == 0 then shade = shade + (r(2) == 0 and 1 or -1) end
        shade = math.max(1, math.min(#ASH, shade))
        color = ASH[shade]
      end
      img:drawPixel(x, y, color)
    end
  end
  -- Flecks of bone, two pixels, lit over shaded
  for _ = 1, bones do
    local x, y = r(15), r(15)
    img:drawPixel(x, y, BONE)
    img:drawPixel(x + 1, y, BONE_SHADE)
  end
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
  return img
end

local drawn = {
  { img = draw("harvested_ground_0", 301, 4, 0), weight = 3 },
  { img = draw("harvested_ground_1", 313, 3, 0), weight = 3 },
  { img = draw("harvested_ground_2", 337, 4, 1), weight = 2 },
  { img = draw("harvested_ground_3", 359, 3, 2), weight = 1 },
}

if PREVIEW then
  local r = random(77)
  local total = 0
  for _, d in ipairs(drawn) do total = total + d.weight end
  local sheet = Image(160, 160, ColorMode.RGB)
  for by = 0, 9 do
    for bx = 0, 9 do
      local roll = r(total)
      local pick = drawn[1]
      for _, d in ipairs(drawn) do
        if roll < d.weight then pick = d break end
        roll = roll - d.weight
      end
      sheet:drawImage(pick.img, Point(bx * 16, by * 16))
    end
  end
  sheet:resize(480, 480)
  local sprite = Sprite(480, 480, ColorMode.RGB)
  sprite.cels[1].image = sheet
  sprite:saveAs(PREVIEW .. "/harvested_ground_sample.png")
  sprite:close()
end
