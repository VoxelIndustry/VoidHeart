-- Draws the kiln crucible that stands on each muster kiln's hearth: a squat crucible of the cliffs' dark violet rock bound with an iron band, a pale ashlar
-- rim round its top, and in it a bed of green embers that glow through two slits in its sides.
--
-- Writes block/shores/kiln_crucible_{side,side_glow,top,top_glow,bottom}.png; top_glow is four frames stacked, with its .mcmeta.
-- Run: Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script ".claude/tools/shores_kiln.lua"

local out = app.params["out"]
local pc = app.pixelColor

local function hex(s)
  return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) }
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h % 1000) / 1000
end

-- The cliffs' rock, darkest to lightest, the pale stone and the runes' green
local ROCK = { hex("1F1925"), hex("271F2E"), hex("2F2637"), hex("382E41"), hex("41364B") }
local IRON = { hex("15111A"), hex("221C27"), hex("3A3340"), hex("575060") }
local PALE = { hex("9F998A"), hex("C4BEAE"), hex("D1CBBB"), hex("DCD7C8") }
local PIT  = { hex("0C0A0D"), hex("141016"), hex("1C1A1E") }
local EMBER = { hex("2F6B45"), hex("5FD889"), hex("9CF6B5"), hex("D6FFE2") }

local function img(h)
  local image = Image(16, h or 16, ColorMode.RGB)
  image:clear(pc.rgba(0, 0, 0, 0))
  return image
end

local function put(image, x, y, c, a)
  image:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255))
end

local function speckle(ramp, base, x, y, salt)
  local roll = hash(x, y, salt)
  local i = base
  if roll < 0.2 then i = base - 1 elseif roll > 0.8 then i = base + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

-- The side, as the model takes rows 5 to 15 of it: the rim's pale band on top, then the rock bound by an iron band, two ember slits through it
local SLITS = { 4, 11 }
local function slit(x, y)
  for _, sx in ipairs(SLITS) do
    if x == sx and y >= 10 and y <= 12 then return true end
  end
  return false
end

local side, sideGlow = img(), img()
for y = 0, 15 do
  for x = 0, 15 do
    local c
    if y <= 6 then
      c = speckle(PALE, 3, x, y, 11)
      if y == 5 then c = PALE[4] elseif y == 6 then c = PALE[1] end
      if y < 5 then c = ROCK[3] end
    elseif y == 8 or y == 14 then
      c = speckle(IRON, 2, x, y, 12)
      if y == 8 and x % 5 == 2 then c = IRON[4] end
    elseif y == 7 then
      c = ROCK[1]
    else
      c = speckle(ROCK, 3, x, y, 13)
      if y == 15 then c = ROCK[1] elseif y == 9 then c = ROCK[4] end
    end
    if slit(x, y) then
      c = PIT[1]
      put(sideGlow, x, y, y == 11 and EMBER[3] or EMBER[2])
    elseif slit(x, y - 1) and y == 13 then
      c = ROCK[1]
    end
    put(side, x, y, c)
  end
end

-- The top: the pale rim two pixels wide round a dark pit of embers, as the model takes columns and rows 1 to 14
local function rim(x, y)
  return x <= 2 or x >= 13 or y <= 2 or y >= 13
end

local top = img()
for y = 0, 15 do
  for x = 0, 15 do
    local c
    if rim(x, y) then
      c = speckle(PALE, 3, x, y, 21)
      if x == 2 or y == 2 then c = PALE[1] end
      if x == 1 or y == 1 then c = PALE[4] end
    else
      c = PIT[1 + math.floor(hash(x, y, 22) * 3)]
    end
    put(top, x, y, c)
  end
end

-- The embers' glow, four frames in which each ember brightens and dims on its own
local FRAMES = 4
local topGlow = img(16 * FRAMES)
for frame = 0, FRAMES - 1 do
  for y = 3, 12 do
    for x = 3, 12 do
      local seed = hash(x, y, 31)
      if seed < 0.45 then
        local phase = math.floor(seed * 100) % FRAMES
        local heat = (frame + phase) % FRAMES
        local c = EMBER[({ 1, 2, 3, 2 })[heat + 1]]
        if seed < 0.05 and heat == 2 then c = EMBER[4] end
        put(topGlow, x, y + 16 * frame, c)
      end
    end
  end
end

local bottom = img()
for y = 0, 15 do
  for x = 0, 15 do
    put(bottom, x, y, speckle(ROCK, 2, x, y, 41))
  end
end

local dir = out .. "/block/shores/"
side:saveAs(dir .. "kiln_crucible_side.png")
sideGlow:saveAs(dir .. "kiln_crucible_side_glow.png")
top:saveAs(dir .. "kiln_crucible_top.png")
topGlow:saveAs(dir .. "kiln_crucible_top_glow.png")
bottom:saveAs(dir .. "kiln_crucible_bottom.png")

local meta = io.open(dir .. "kiln_crucible_top_glow.png.mcmeta", "w")
meta:write('{\n  "animation": {\n    "frametime": 5\n  }\n}\n')
meta:close()
