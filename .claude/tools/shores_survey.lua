-- Draws the atelier's maker's survey marks on the Shores: the cairns' piled shore stones, a sheet holding the ranging rods' banded strip, their end
-- grain and the two rags, and the cairn's item icon.
-- Params: out=<dir> (the textures/block/shores folder), item=<dir> (the textures/item folder), optional sample=<png> for a randomly tiled 10x10 sample
-- of the stones
local out = app.params["out"]
local itemOut = app.params["item"]
local samplePath = app.params["sample"]
local pc = app.pixelColor

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- Shore rock, as shores_textures.lua lays it, a shade or two lighter at its top for stones lying loose in the light
local ROCK = { hex("#18131D"), hex("#1F1925"), hex("#271F2E"), hex("#2F2637"), hex("#382E41"), hex("#41364B"), hex("#4B3F56"), hex("#574A63"),
  hex("#625570") }
-- Ash settled on the stones' tops
local DUST = { hex("#5C5A5E"), hex("#6B696C") }
-- Weathered dark wood, and the rods' paint: a faded rust and a bleached buff
local WOOD = { hex("#21170F"), hex("#2D2016"), hex("#3A2A1C"), hex("#4A3626"), hex("#5A4430") }
local RUST = { hex("#5A2F25"), hex("#6E3B2C"), hex("#82483A"), hex("#93564A") }
local BUFF = { hex("#7B7468"), hex("#898274"), hex("#968F80"), hex("#A39C8C") }
-- The field canvas the rags are torn from, as shores_camp.lua weaves it
local CLOTH = { hex("#4E4A43"), hex("#5D5850"), hex("#6C665C"), hex("#7B7468"), hex("#898274"), hex("#968F80"), hex("#A39C8C"), hex("#B0A998") }
local CLEAR = pc.rgba(0, 0, 0, 0)

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(ramp, index) return ramp[clamp(math.floor(index + 0.5), 1, #ramp)] end

-- Dry stones: a jittered grid of stones wrapping at the edges, each its own shade, lit at its top, parted by dark joints
local function stones()
  reseed(4127)
  local img = Image(16, 16, ColorMode.RGB)
  local cells = {}
  for j = 0, 3 do
    for i = 0, 3 do
      local wide = (j % 2 == 0) and 0 or 2
      cells[#cells + 1] = { x = i * 4 + 2 + wide + (rand() - 0.5) * 2.2, y = j * 4 + 2 + (rand() - 0.5) * 1.6, shade = 4 + rand() * 3.2 }
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local first, second, near = 1e9, 1e9, nil
      for _, c in ipairs(cells) do
        for oy = -16, 16, 16 do
          for ox = -16, 16, 16 do
            -- Stones are wider than tall, as stones laid flat on a pile are
            local dx, dy = (x + 0.5 - c.x - ox) * 0.8, (y + 0.5 - c.y - oy) * 1.15
            local d = math.sqrt(dx * dx + dy * dy)
            if d < first then second = first; first = d; near = { c = c, dy = dy }
            elseif d < second then second = d end
          end
        end
      end
      local c
      if second - first < 0.7 then
        c = ROCK[1 + (rand() < 0.3 and 1 or 0)]
      else
        local lift = near.dy < -0.8 and 1.1 or (near.dy > 1.0 and -1.0 or 0)
        local index = near.c.shade + lift + (rand() - 0.5) * 1.1
        c = col(ROCK, index)
        if near.dy < -1.2 and rand() < 0.22 then c = DUST[rand() < 0.6 and 1 or 2] end
      end
      img:drawPixel(x, y, c)
    end
  end
  return img
end

-- The rods' sheet: the banded strip down its first two columns, the end grain beside its top, and the rags torn from canvas
local function rods()
  reseed(733)
  local img = Image(16, 16, ColorMode.RGBA)
  img:clear(CLEAR)
  for y = 0, 15 do
    local band = (y // 4) % 2 == 0 and RUST or BUFF
    for x = 0, 1 do
      local index = (x == 0 and 3 or 2) + (rand() - 0.5) * 0.9
      local c = col(band, index)
      -- Paint worn back to the wood here and there, more toward the foot
      if rand() < 0.12 + y * 0.012 then c = col(WOOD, (x == 0 and 4 or 3) + (rand() - 0.5)) end
      img:drawPixel(x, y, c)
    end
  end
  for y = 0, 1 do
    for x = 2, 3 do
      img:drawPixel(x, y, col(WOOD, 3 + (rand() - 0.5) * 1.4))
    end
  end

  -- A rag, its tied edge at its left gathered dark at the knot, its tail torn into ragged ends
  local function rag(u, w, h, tears)
    for y = 0, h - 1 do
      local reach = w - (tears[y + 1] or 0)
      for x = 0, w - 1 do
        if x < reach then
          local index = 5.2 + ((x + y) % 2 == 0 and 0.45 or -0.45) + (rand() - 0.5) * 0.9 - (y == h - 1 and 1 or 0)
          if x == 0 then index = index - 2 end
          img:drawPixel(u + x, y, col(CLOTH, index))
        end
      end
    end
  end
  rag(4, 5, 5, { 0, 1, 0, 2, 1 })
  rag(10, 4, 3, { 0, 1, 2 })
  return img
end

-- The item: a cairn of five stones, the rod standing out of it and its rag streaming off to the right
local function icon()
  reseed(91)
  local img = Image(16, 16, ColorMode.RGBA)
  img:clear(CLEAR)
  local function stone(x0, y0, w, h, shade)
    for y = y0, y0 + h - 1 do
      for x = x0, x0 + w - 1 do
        local corner = (x == x0 or x == x0 + w - 1) and (y == y0 or y == y0 + h - 1)
        if not corner then
          local edge = x == x0 or x == x0 + w - 1 or y == y0 + h - 1
          local top = y == y0
          local index = shade + (top and 1.4 or 0) + (rand() - 0.5) * 0.8
          img:drawPixel(x, y, edge and ROCK[2] or col(ROCK, index))
        end
      end
    end
  end
  -- The rod first, so the capstone sits over its foot
  for y = 1, 10 do
    local band = ((y - 1) // 3) % 2 == 0 and RUST or BUFF
    img:drawPixel(7, y, col(band, 3))
    img:drawPixel(8, y, col(band, 2))
  end
  for y = 0, 3 do
    local reach = ({ 5, 4, 5, 3 })[y + 1]
    for x = 0, reach - 1 do
      img:drawPixel(9 + x, 1 + y, col(CLOTH, 5.4 + ((x + y) % 2 == 0 and 0.5 or -0.5) - (x == 0 and 2 or 0)))
    end
  end
  -- The pile's dark joints under its stones, so no gap shows through it
  local halves = { [7] = 3, [8] = 3, [9] = 5, [10] = 5, [11] = 5, [12] = 7, [13] = 7, [14] = 7, [15] = 7 }
  for y, half in pairs(halves) do
    for x = 8 - half, 7 + half do
      img:drawPixel(x, y, ROCK[1])
    end
  end
  stone(1, 12, 6, 4, 4.5)
  stone(7, 12, 8, 4, 5.3)
  stone(3, 9, 5, 3, 5.8)
  stone(8, 9, 5, 3, 4.8)
  stone(5, 7, 6, 3, 6.2)
  return img
end

local function save(img, path)
  local sprite = Sprite(img.width, img.height, img.colorMode)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end

local stoneImg = stones()
save(stoneImg, out .. "/survey_stones.png")
save(rods(), out .. "/survey_rod.png")
save(icon(), itemOut .. "/survey_cairn.png")

if samplePath then
  local sample = Image(160, 160, ColorMode.RGB)
  for ty = 0, 9 do
    for tx = 0, 9 do
      sample:drawImage(stoneImg, Point(tx * 16, ty * 16))
    end
  end
  save(sample, samplePath)
end
