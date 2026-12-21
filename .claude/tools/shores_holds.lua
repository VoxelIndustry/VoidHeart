-- Draws a border hold's toll box: a single dressed stone of the pilgrims' pale ashlar set in the foot of the gate's post, a chiselled margin round its
-- face (toll_box_face), and the small offering box standing out of it (toll_box), whose sheet holds its front, top and sides: the front carved with three
-- small marks, a fold of cloth, a drop and a shard, for the three things it takes, and the top cut with a dark slot worn pale at its lips.
--   toll_box: front at x 3..12, y 5..12; top at x 3..12, y 0..2; side at x 0..2, y 5..12
-- Params: out=<dir> (a textures/block/shores folder)
local out = app.params["out"]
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

-- The pilgrims' pale stone, as shores_citadel.lua draws it
local PALE = { hex("#6C675C"), hex("#86806F"), hex("#9F998A"), hex("#B4AE9E"), hex("#C4BEAE"), hex("#D1CBBB"), hex("#DCD7C8"), hex("#E7E3D5"), hex("#F1EEE2") }
local BASE = 6
local SLOT = { hex("#0E0C10"), hex("#1A171C"), hex("#2A262B") }

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(index) return PALE[clamp(math.floor(index + 0.5), 1, #PALE)] end

local function newImage()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function save(img, name)
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

-- A dressed patch: soft shade with a few pores, lit a little toward its top
local function dressed(img, x0, y0, x1, y1, base)
  for y = y0, y1 do
    for x = x0, x1 do
      local index = base + (rand() - 0.5) * 0.8 - (y - y0) / math.max(1, y1 - y0) * 0.5
      local roll = rand()
      if roll < 0.05 then index = index - 1 elseif roll > 0.97 then index = index + 0.8 end
      img:drawPixel(x, y, col(index))
    end
  end
end

-- The stone in the post: its face dressed, a chiselled margin a pixel in, shadowed under its top and right and lit on its left and foot
local function face()
  reseed(401)
  local img = newImage()
  dressed(img, 0, 0, 15, 15, BASE)
  for i = 1, 14 do
    img:drawPixel(i, 1, col(3))
    img:drawPixel(14, i, col(3.5))
    img:drawPixel(1, i, col(8))
    img:drawPixel(i, 14, col(7.5))
  end
  -- Joints round the stone, as the ashlar's
  for i = 0, 15 do
    img:drawPixel(i, 15, col(3))
    img:drawPixel(0, i, col(3))
  end
  save(img, "toll_box_face")
end

-- Three marks cut in the box's front: a fold of cloth, a drop and a shard
local MARKS = {
  { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, 2 }, { 1, 2 } },
  { { 0, 0 }, { 0, 1 }, { 1, 1 }, { 0, 2 }, { 1, 2 } },
  { { 1, 0 }, { 0, 1 }, { 1, 1 }, { 0, 2 } },
}

local function box()
  reseed(409)
  local img = newImage()
  -- Front
  dressed(img, 3, 5, 12, 12, BASE)
  for x = 3, 12 do
    img:drawPixel(x, 5, col(8.5))
    img:drawPixel(x, 12, col(3.5))
  end
  for y = 6, 11 do
    img:drawPixel(3, y, col(7.5))
    img:drawPixel(12, y, col(4))
  end
  for index, mark in ipairs(MARKS) do
    local x0 = 4 + (index - 1) * 3
    for _, p in ipairs(mark) do
      local x, y = x0 + p[1], 8 + p[2]
      if x <= 11 then
        img:drawPixel(x, y, col(2.5))
        -- the cut's lower lip catches the light
        if y + 1 <= 11 then
          local under = img:getPixel(x, y + 1)
          if under ~= col(2.5) then img:drawPixel(x, y + 1, col(7.5)) end
        end
      end
    end
  end
  -- Top, the slot cut through it, its lips worn pale by hands
  dressed(img, 3, 0, 12, 2, BASE + 1)
  for x = 5, 10 do
    img:drawPixel(x, 1, SLOT[x % 2 == 0 and 1 or 2])
    img:drawPixel(x, 0, col(8.5))
    img:drawPixel(x, 2, col(8))
  end
  img:drawPixel(4, 1, SLOT[3])
  img:drawPixel(11, 1, SLOT[3])
  -- Side
  dressed(img, 0, 5, 2, 12, BASE - 0.8)
  for y = 5, 12 do img:drawPixel(2, y, col(4)) end
  for x = 0, 2 do img:drawPixel(x, 12, col(3)) end
  save(img, "toll_box")
end

face()
box()
