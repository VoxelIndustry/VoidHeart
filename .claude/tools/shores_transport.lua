-- Draws the hull of the transport wrecked in the sealed dominion: riveted iron plates 16 by 8 in running bond, lighter than the atelier's, weathered
-- by the coast's ash and salt, and the same plates burnt where the hull broke. Every variant keeps one module and one tone for the course that runs across
-- two blocks, so a wall reads as one skin; the weights are the ones ShoresModels gives the blockstates.
-- Params: out=<dir> (the textures/block/shores folder), optional sample=<png> for randomly tiled 10x10 samples of both, side by side
local out = app.params["out"]
local samplePath = app.params["sample"]
local pc = app.pixelColor

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end
local function hex(h) return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255) end
local function ramp(list) local r = {} for i, h in ipairs(list) do r[i] = hex(h) end return r end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end

local PLATE = ramp({ "2B2A30", "36353B", "424147", "4D4B51", "58565B", "636065", "6F6B6E", "7B7677" })
local BURNT = ramp({ "100E12", "17141A", "1F1B21", "282328", "322B2E", "3D3434", "4A3C38" })
local RUST = ramp({ "4A2F22", "5D3A27", "70472E" })
local JOINT, BURNT_JOINT = hex("1F1E24"), hex("0B090D")
local WEIGHTS = { 10, 8, 5, 2 }
local BURNT_WEIGHTS = { 8, 6, 3 }

-- course, row in it and place along its plate, from 0 on the joint
local function module(x, y)
  local course = y // 8
  return course, y % 8, (x - (course == 0 and 0 or 8)) % 16
end
local function isJoint(x, y)
  local _, row, along = module(x, y)
  return row == 7 or along == 0
end

local function plates(colors, joint, tones, grain)
  local img = Image(16, 16, ColorMode.RGB)
  local tone = {}
  for y = 0, 15 do
    tone[y] = {}
    for x = 0, 15 do
      local course, row, along = module(x, y)
      local t = tones[course + 1]
      if row == 0 then t = t + 1 end
      if row == 6 then t = t - 1 end
      if rand() < grain then t = t + (rand() < 0.5 and 1 or -1) end
      tone[y][x] = clamp(t, 1, #colors)
      img:drawPixel(x, y, isJoint(x, y) and joint or colors[tone[y][x]])
    end
  end
  return img, tone
end

local function rivets(img, light, dark)
  for _, at in ipairs({ { 2, 2 }, { 14, 2 }, { 10, 10 }, { 6, 10 } }) do
    img:drawPixel(at[1], at[2], light)
    img:drawPixel(at[1], at[2] + 1, dark)
  end
end

local function hull(v)
  reseed(1301 + v * 53)
  local img = plates(PLATE, JOINT, { 4 + (v % 2), 4 }, 0.12)
  rivets(img, PLATE[8], PLATE[1])
  if v >= 1 then
    -- Rust run down from a rivet or a seam, kept inside its own plate
    for _ = 1, v do
      local x, top = 1 + math.floor(rand() * 14), rand() < 0.5 and 0 or 8
      for i = 0, 2 + math.floor(rand() * 4) do
        if not isJoint(x, top + i) then img:drawPixel(x, top + i, RUST[clamp(3 - i // 2, 1, 3)]) end
      end
    end
  end
  if v == 3 then
    -- A dent, dark under its upper lip
    for _, p in ipairs({ { 5, 3, 2 }, { 6, 3, 2 }, { 7, 3, 3 }, { 5, 4, 3 }, { 6, 4, 3 }, { 7, 5, 7 }, { 6, 5, 7 } }) do img:drawPixel(p[1], p[2], PLATE[p[3]]) end
  end
  return img
end

local function burnt(v)
  reseed(2203 + v * 71)
  local img = plates(BURNT, BURNT_JOINT, { 3, 3 }, 0.3)
  rivets(img, BURNT[7], BURNT[1])
  -- Scale flaked off to a brown heat stain, in patches of a few pixels
  for _ = 1, 2 + v do
    local x, y = 1 + math.floor(rand() * 13), math.floor(rand() * 14)
    for _ = 1, 5 do
      local px, py = x + math.floor(rand() * 3), y + math.floor(rand() * 2)
      if px < 16 and py < 16 and not isJoint(px, py) then img:drawPixel(px, py, BURNT[5 + math.floor(rand() * 2)]) end
    end
  end
  return img
end

local function save(img, name)
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

local sets = { { "transport_hull", hull, WEIGHTS }, { "scorched_transport_hull", burnt, BURNT_WEIGHTS } }
local sample = Image(330, 160, ColorMode.RGB)
for column, set in ipairs(sets) do
  local images, total = {}, 0
  for v = 0, #set[3] - 1 do
    images[v + 1] = set[2](v)
    save(images[v + 1], set[1] .. "_" .. v)
    total = total + set[3][v + 1]
  end
  reseed(77)
  for ty = 0, 9 do
    for tx = 0, 9 do
      local pick, v = rand() * total, 1
      while pick > set[3][v] and v < #images do pick = pick - set[3][v]; v = v + 1 end
      sample:drawImage(images[v], Point((column - 1) * 170 + tx * 16, ty * 16))
    end
  end
end
if samplePath then
  local sprite = Sprite(330, 160, ColorMode.RGB)
  sprite.cels[1].image = sample
  sprite:resize(990, 480)
  sprite:saveAs(samplePath)
  sprite:close()
end
