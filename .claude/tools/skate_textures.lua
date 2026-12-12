-- Draws the skate's skin and its roe, on the box layouts of SkateModel (64 x 32) and RoeModel (64 x 32): the skate's back mottled dark flesh with
-- paler blotches, its belly pale with a ring of teeth round a dark mouth under its head, its barb bone-pale; the roe's sacs a pale wet membrane with a
-- dark shape curled inside each, hanging from a knot of flesh on strands.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] [--script-param "preview=<folder>"] \
--     --script ".claude/tools/skate_textures.lua"
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/entity"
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
local function pick(pal, t)
  t = math.max(0, math.min(0.999, t))
  return pal[math.floor(t * #pal) + 1]
end

-- The breach's flesh cooled toward grey for a sea-thing, as the lamprey's
local BACK   = ramp({ "1C1216", "26181E", "322026", "3C272E", "462E36" })
local BLOTCH = ramp({ "4A2A32", "56323A", "623A42" })
local BELLY  = ramp({ "7A5058", "8A5E64", "9A6C70", "AA7C7E", "BA8E8E" })
local GUM    = ramp({ "3A0A14", "5A1420", "7A2030", "94303E" })
local TOOTH  = ramp({ "B8A888", "CCBEA0", "E0D4B8", "F0E8D4" })
local THROAT = ramp({ "08040A", "140810", "220C16" })
local BONE   = ramp({ "A89878", "C0B090", "D8CCB0" })
local MEMBRANE = ramp({ "8C6E70", "A08486", "B49A9A", "C8B0AE", "DCC8C4" })
local EMBRYO = ramp({ "1A0C12", "2A1420", "3A1E2A" })
local SHINE  = hex("E8DCD8")

local function face(img, r, x0, y0, w, h, pal, lean, spread)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      img:drawPixel(x, y, pick(pal, lean + (r() - 0.5) * (spread or 0.45)))
    end
  end
end

-- A box's faces in a model's layout: its top `top`, its bottom `bottom`, its four sides `side`
local function cube(img, r, u, v, w, h, d, top, bottom, side)
  w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
  face(img, r, u + d, v, w, d, top, 0.5)
  face(img, r, u + d + w, v, w, d, bottom, 0.5)
  face(img, r, u, v + d, d, h, side, 0.4)
  face(img, r, u + d, v + d, w, h, side, 0.4)
  face(img, r, u + d + w, v + d, d, h, side, 0.4)
  face(img, r, u + d + w + d, v + d, w, h, side, 0.4)
end

-- Paler blotches over a region, scattered
local function blotches(img, r, x0, y0, w, h, count)
  for _ = 1, count do
    local x, y = x0 + r(w), y0 + r(h)
    for dy = 0, 1 do
      for dx = 0, 1 + r(2) do
        if x + dx < x0 + w and y + dy < y0 + h then img:drawPixel(x + dx, y + dy, pick(BLOTCH, r())) end
      end
    end
  end
end

local function save(name, img)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
  if PREVIEW then
    local big = Image(img)
    big:resize(img.width * 8, img.height * 8)
    local preview = Sprite(big.width, big.height, ColorMode.RGB)
    preview.cels[1].image = big
    preview:saveAs(PREVIEW .. "/" .. name .. ".png")
    preview:close()
  end
end

-- The skate
do
  local r = random(53)
  local img = Image(64, 32, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  cube(img, r, 0, 0, 8, 3, 11, BACK, BELLY, BACK)
  blotches(img, r, 11, 0, 8, 11, 7)
  cube(img, r, 0, 14, 6, 2, 3, BACK, BELLY, BACK)
  -- Wings and their tips: dark above, pale below, their edges darker
  cube(img, r, 34, 14, 6, 1, 9, BACK, BELLY, BACK)
  blotches(img, r, 43, 14, 6, 9, 5)
  cube(img, r, 34, 24, 4, 0.8, 6, BACK, BELLY, BACK)
  -- The tail, dark, and its barb, bone
  cube(img, r, 0, 20, 1, 1, 9, BACK, BACK, BACK)
  cube(img, r, 20, 20, 1.4, 2, 3, BONE, BONE, BONE)
  -- The mouth under the body's front: a ring of teeth round a dark throat, gummy lip round it
  local mx, my = 21, 1
  for y = 0, 4 do
    for x = 0, 3 do
      local dx, dy = x - 1.5, y - 2
      local dist = math.sqrt(dx * dx + dy * dy)
      local color
      if dist < 0.9 then color = pick(THROAT, r())
      elseif dist < 1.8 then color = (x + y) % 2 == 0 and pick(TOOTH, 0.5 + r() * 0.5) or pick(GUM, 0.3)
      else color = pick(GUM, 0.6) end
      img:drawPixel(mx + x, my + y, color)
    end
  end
  -- Gill slits along the belly behind the mouth
  for i = 0, 2 do
    img:drawPixel(20, 6 + i * 2, GUM[1])
    img:drawPixel(25, 6 + i * 2, GUM[1])
  end
  save("skate", img)
end

-- The roe
do
  local r = random(71)
  local img = Image(64, 32, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  -- A sac's face: wet pale membrane, a dark shape curled in its middle, a glint up on its left
  local function sacFace(x0, y0, size)
    for y = 0, size - 1 do
      for x = 0, size - 1 do
        local dx, dy = x - (size - 1) / 2, y - (size - 1) / 2
        local dist = math.sqrt(dx * dx + dy * dy)
        local color = pick(MEMBRANE, 0.75 - dist / size * 0.6 + (r() - 0.5) * 0.2)
        if dist < size * 0.28 then color = pick(EMBRYO, r()) end
        if x == 0 and y == 0 or x == size - 1 or y == size - 1 then color = pick(MEMBRANE, 0.15) end
        img:drawPixel(x0 + x, y0 + y, color)
      end
    end
    if size >= 4 then img:drawPixel(x0 + 1, y0 + 1, SHINE) end
  end
  local function sac(u, v, size)
    for _, f in ipairs({ { u + size, v }, { u + size * 2, v }, { u, v + size }, { u + size, v + size }, { u + size * 2, v + size }, { u + size * 3, v + size } }) do
      sacFace(f[1], f[2], size)
    end
  end
  sac(0, 0, 5)
  sac(0, 10, 4)
  sac(0, 18, 3)
  cube(img, r, 36, 0, 5, 2, 5, BACK, BLOTCH, BLOTCH)
  for y = 8, 15 do for x = 36, 39 do img:drawPixel(x, y, pick(BLOTCH, r())) end end
  save("breach_roe", img)
end
