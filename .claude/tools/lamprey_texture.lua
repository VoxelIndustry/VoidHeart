-- Draws the lamprey's skin, 64 x 32, on the box layout of LampreyModel: slick grey-red flesh darker along its back and pale along its belly, its round
-- mouth's face ringed in pale crooked teeth round a dark throat, a pale veined sac along its belly and a dark ribbed fin on its tail.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<file>"] [--script-param "preview=<file>"] \
--     --script ".claude/tools/lamprey_texture.lua"
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/entity/lamprey.png"
local PREVIEW = app.params["preview"]
local pc = app.pixelColor

local function hex(h) return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255) end
local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h) end
  return colors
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
local r = random(31)

-- The breach's flesh palette, cooled toward grey for a slick sea-thing, from its dark back to its pale belly
local BACK  = ramp({ "1C1216", "26181E", "322026", "3C272E", "462E36" })
local FLANK = ramp({ "4A2A32", "56323A", "623A42", "6E424A", "7A4C54" })
local BELLY = ramp({ "7A5058", "8A5E64", "9A6C70", "AA7C7E", "BA8E8E" })
local SAC   = ramp({ "8C5A5E", "A06E70", "B48486", "C49898", "D4ACAA" })
local VEIN  = hex("5E1028")
local GUM   = ramp({ "3A0A14", "5A1420", "7A2030", "94303E" })
local TOOTH = ramp({ "B8A888", "CCBEA0", "E0D4B8", "F0E8D4" })
local THROAT = ramp({ "08040A", "140810", "220C16" })
local SHINE = hex("B8909A")

local img = Image(64, 32, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))

local function pick(pal, t)
  t = math.max(0, math.min(0.999, t))
  return pal[math.floor(t * #pal) + 1]
end

-- A face filled from one palette, lighter by `lean`, with grain and now and then a wet glint
local function face(x0, y0, w, h, pal, lean, glints)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local color = pick(pal, lean + (r() - 0.5) * 0.45)
      if glints and r() < glints then color = SHINE end
      img:drawPixel(x, y, color)
    end
  end
end

-- A side face running from the back at its top to the belly at its bottom
local function flank(x0, y0, w, h)
  for y = y0, y0 + h - 1 do
    local t = (y - y0 + 0.5) / h
    for x = x0, x0 + w - 1 do
      local pal = t < 0.3 and BACK or t < 0.75 and FLANK or BELLY
      local color = pick(pal, 0.5 + (r() - 0.5) * 0.5)
      if t < 0.5 and r() < 0.03 then color = SHINE end
      img:drawPixel(x, y, color)
    end
  end
end

-- A box's six faces in the layout a model gives them: back on top, belly underneath, flanks on its four sides
local function cube(u, v, w, h, d)
  w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
  face(u + d, v, w, d, BACK, 0.5, 0.04)
  face(u + d + w, v, w, d, BELLY, 0.5)
  flank(u, v + d, d, h)
  flank(u + d, v + d, w, h)
  flank(u + d + w, v + d, d, h)
  flank(u + d + w + d, v + d, w, h)
end

cube(0, 0, 5, 5, 4)
cube(0, 10, 4, 4, 6)
cube(20, 10, 3.6, 3.6, 6)
cube(40, 10, 3, 3, 5)
cube(0, 22, 2, 2, 5)

-- Segment rings: a dark crease across each body's back and flanks every few pixels
for _, band in ipairs({ { 0, 16, 20, 4 }, { 20, 16, 20, 4 }, { 40, 15, 16, 3 } }) do
  for x = band[1], band[1] + band[3] - 1 do
    if (x - band[1]) % 3 == 0 then
      for y = band[2], band[2] + band[4] - 1 do img:drawPixel(x, y, BACK[1]) end
    end
  end
end

-- The mouth: a disc 6 x 6 by 1, its face a dark throat ringed in teeth inside a gummy lip
do
  local u, v, w, h, d = 20, 0, 6, 6, 1
  face(u + d, v, w, d, GUM, 0.6)
  face(u + d + w, v, w, d, GUM, 0.4)
  for _, side in ipairs({ { u, v + d, d, h }, { u + d + w, v + d, d, h }, { u + d + w + d, v + d, w, h } }) do
    face(side[1], side[2], side[3], side[4], GUM, 0.5)
  end
  local fx, fy = u + d, v + d
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local dx, dy = x - 2.5, y - 2.5
      local dist = math.sqrt(dx * dx + dy * dy)
      local color
      if dist < 1.0 then color = pick(THROAT, r())
      elseif dist < 1.9 then color = (x + y) % 2 == 0 and pick(TOOTH, 0.4 + r() * 0.5) or pick(GUM, 0.2)
      elseif dist < 2.8 then color = (x * 3 + y) % 2 == 0 and pick(TOOTH, 0.6 + r() * 0.4) or pick(GUM, 0.5)
      else color = pick(GUM, 0.7 + (r() - 0.5) * 0.3) end
      img:drawPixel(fx + x, fy + y, color)
    end
  end
end

-- The sac: stretched pale, laced with a few veins
do
  local u, v, w, h, d = 36, 0, 4, 3, 5
  face(u + d, v, w, d, SAC, 0.4)
  face(u + d + w, v, w, d, SAC, 0.7, 0.05)
  for _, side in ipairs({ { u, v + d, d, h }, { u + d, v + d, w, h }, { u + d + w, v + d, d, h }, { u + d + w + d, v + d, w, h } }) do
    face(side[1], side[2], side[3], side[4], SAC, 0.6, 0.03)
  end
  for _ = 1, 6 do
    local x, y = u + r(18), v + r(8)
    for _ = 1, 3 + r(3) do
      img:drawPixel(math.min(53, x), math.min(7, y), VEIN)
      x = x + (r(2) == 0 and 1 or 0)
      y = y + (r(3) == 0 and 1 or 0)
    end
  end
end

-- The fin: 0.8 wide, 5.2 tall, 5 long; dark flesh ribbed with paler rays running back
do
  local u, v = 14, 22
  for y = v, v + 10 do
    for x = u, u + 11 do
      if x < 64 and y < 32 then
        local color = (x - u) % 2 == 0 and pick(FLANK, 0.6 + r() * 0.3) or pick(BACK, 0.5 + r() * 0.4)
        img:drawPixel(x, y, color)
      end
    end
  end
end

local sprite = Sprite(64, 32, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveAs(OUT)
sprite:close()
if PREVIEW then
  local big = Image(img)
  big:resize(512, 256)
  local preview = Sprite(512, 256, ColorMode.RGB)
  preview.cels[1].image = big
  preview:saveAs(PREVIEW)
  preview:close()
end
