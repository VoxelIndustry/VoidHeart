-- Draws the void altar's rift: the void showing through the tear, in four frames whose motes twinkle, and the grain its glowing edges, streams and ring are cut from.
-- Params: out=<dir> (src/main/resources/assets/voidheart/textures/entity)
local out = app.params["out"]

local seed = 7340021
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s end

local function hex(h, a)
  return Color{ r = tonumber(h:sub(2, 3), 16), g = tonumber(h:sub(4, 5), 16), b = tonumber(h:sub(6, 7), 16), a = a or 255 }
end

local function save(img, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

-- The void: near black pushed toward violet, darker than voidstone so the tear reads as a hole
local VOID = { hex("#06040A"), hex("#0A0612"), hex("#0F091A"), hex("#150D24") }
local VEIN = { hex("#24163A"), hex("#33204F") }
local MOTE = { hex("#2C9C6E"), hex("#5EF2A6"), hex("#CFFFE8") }

local FRAMES = 4
local SIZE = 16

-- Deep field: mostly the two darkest shades, with patches of the lighter two so it isn't flat
local function field(img, oy)
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      local r = rand()
      local c = r < 0.45 and VOID[1] or r < 0.8 and VOID[2] or r < 0.95 and VOID[3] or VOID[4]
      img:drawPixel(x, oy + y, c)
    end
  end
end

local function core()
  local img = Image(SIZE, SIZE * FRAMES, ColorMode.RGB)
  -- The same field in every frame, so only the motes move
  for frame = 0, FRAMES - 1 do
    reseed(101)
    field(img, frame * SIZE)
  end
  -- Faint violet veins drifting through the dark, the same in every frame
  reseed(202)
  for _ = 1, 3 do
    local x, y = math.floor(rand() * SIZE), math.floor(rand() * SIZE)
    for _ = 1, 4 do
      for frame = 0, FRAMES - 1 do img:drawPixel(x % SIZE, frame * SIZE + y % SIZE, VEIN[1]) end
      x = x + (rand() < 0.5 and 1 or 0)
      y = y + 1
    end
  end
  -- Motes: each has a phase, lit brightest one frame, dimmer the frames beside it, gone the frame across
  reseed(303)
  for _ = 1, 7 do
    local x, y = math.floor(rand() * SIZE), math.floor(rand() * SIZE)
    local phase = math.floor(rand() * FRAMES)
    local bright = rand() < 0.3 and 3 or 2
    for frame = 0, FRAMES - 1 do
      local d = (frame - phase) % FRAMES
      local c = d == 0 and MOTE[bright] or (d == 1 or d == 3) and MOTE[bright - 1] or nil
      if c then img:drawPixel(x, frame * SIZE + y, c) end
    end
  end
  return img
end

-- Glow grain: three flat steps of near white, tinted by the vertex color when drawn
local function glow()
  reseed(404)
  local img = Image(SIZE, SIZE, ColorMode.RGB)
  local steps = { hex("#FFFFFF"), hex("#D2E6DC"), hex("#A3BFB2") }
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      local r = rand()
      img:drawPixel(x, y, r < 0.5 and steps[1] or r < 0.85 and steps[2] or steps[3])
    end
  end
  return img
end

save(core(), "altar_rift_core")
save(glow(), "altar_rift_glow")
