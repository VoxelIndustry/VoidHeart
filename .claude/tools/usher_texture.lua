-- Draws the usher's skin and its glow, 64 x 64, on the box layout of UsherModel. Its body is drawn through the tide's starry dark in the world, so its
-- texels only show where that look isn't used: a deep blue-black speckled with faint stars. Its rod is black lacquer, a sheen running down its front
-- face and a glint now and then; its knob is pale cold silver, lit along its top, and glows a cold white-blue; its ferrule and the thin collar at its
-- neck are the same silver, duller. Its spawn egg is the fallen bishop's recoloured onto the dark, its spots turned to pale stars.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<textures dir>"] --script ".claude/tools/usher_texture.lua"
local src = app.params["src"] or "src/main/resources/assets/voidheart/textures"
local out = app.params["out"] or src
local pc = app.pixelColor

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- The dark, deepest to the faintest haze, and its stars, faint to bright
local DARK = { hex("05060E"), hex("0A0C1A"), hex("10132A"), hex("181D3C") }
local STAR = { hex("5A6AA8"), hex("9DB4FF"), hex("DCE4FF") }
-- Black lacquer, deepest to the sheen
local LACQUER = { hex("060609"), hex("0C0C12"), hex("14141C"), hex("20202A"), hex("33343F") }
-- Cold silver, dark to light
local SILVER = { hex("5E6478"), hex("828AA0"), hex("A6AEC2"), hex("C8D0DE"), hex("E8EDF6") }
-- The knob's glow, its top brightest; faded through alpha, its colour whole
local KNOB_TOP = hex("DCE6FF", 210)
local KNOB_SIDE = hex("B4C6FF", 150)
local KNOB_FOOT = hex("B4C6FF", 95)

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000
end

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

local function clamp(i, n) return math.max(1, math.min(n, i)) end

-- Fills the rectangle x0..x1, y0..y1 by paint(x, y)
local function fill(img, x0, y0, x1, y1, paint)
  for y = y0, y1 do
    for x = x0, x1 do
      local c = paint(x, y)
      if c then img:drawPixel(x, y, c) end
    end
  end
end

local function skin()
  local img, glow = blank(64, 64), blank(64, 64)

  -- The dark: every box of the body shares this patch, the chest's unwrap the widest at 16.8 x 20.2
  fill(img, 0, 0, 17, 21, function(x, y)
    local roll = hash(x, y, 11)
    if roll < 8 then return STAR[hash(x, y, 12) < 300 and 3 or 2] end
    if roll < 30 then return STAR[1] end
    if roll < 90 then return DARK[4] end
    if roll < 300 then return DARK[3] end
    if roll < 620 then return DARK[2] end
    return DARK[1]
  end)

  -- The rod, 1.2 square and 41.6 long from u 58: its ends on the first row and a bit, then its sides, the front face (u 59.2 to 60.4) carrying the
  -- sheen, the back the deepest. Two texels in five shift a shade; a glint lies on the sheen now and then.
  local profile = { [58] = 2, [59] = 4, [60] = 3, [61] = 1, [62] = 2 }
  fill(img, 58, 0, 62, 42, function(x, y)
    local roll = hash(x, y, 21)
    if y <= 1 then return LACQUER[roll < 400 and 3 or 2] end
    local i = profile[x]
    if x == 59 and roll < 90 then return LACQUER[5] end
    if roll < 200 then i = i - 1 elseif roll > 800 then i = i + 1 end
    if y == 2 then i = i + 1 elseif y == 42 then i = i - 1 end
    return LACQUER[clamp(i, 4)]
  end)

  -- The knob, 2.4 x 3 x 2.4 at (0, 48): its top and underside on rows 48 to 50, its sides below, lit along their top and dark along their foot
  fill(img, 0, 48, 9, 53, function(x, y)
    local roll = hash(x, y, 31)
    local i
    if y <= 49 then i = 5 elseif y == 50 then i = 4 elseif y == 53 then i = 2 else i = 3 end
    if roll < 200 then i = i - 1 elseif roll > 850 then i = i + 1 end
    return SILVER[clamp(i, 5)]
  end)
  fill(glow, 0, 48, 9, 53, function(x, y)
    if y <= 49 then return KNOB_TOP end
    if y == 53 then return KNOB_FOOT end
    return hash(x, y, 32) < 250 and KNOB_TOP or KNOB_SIDE
  end)

  -- The ferrule, 1.6 x 1.2 x 1.6 at (12, 48), duller than the knob
  fill(img, 12, 48, 18, 50, function(x, y)
    local roll = hash(x, y, 41)
    local i = y == 48 and 3 or (y == 50 and 1 or 2)
    if roll < 200 then i = i - 1 elseif roll > 820 then i = i + 1 end
    return SILVER[clamp(i, 4)]
  end)

  -- The collar, 2.6 x 0.8 x 2.6 at (20, 48): a thin pale band, its top faces on rows 48 to 50 and its narrow sides on the last two
  fill(img, 20, 48, 30, 51, function(x, y)
    local roll = hash(x, y, 51)
    local i = (y == 51) and 2 or (y == 50 and 4 or 3)
    if roll < 220 then i = i - 1 elseif roll > 840 then i = i + 1 end
    return SILVER[clamp(i, 5)]
  end)

  img:saveAs(out .. "/entity/usher.png")
  glow:saveAs(out .. "/entity/usher_glow.png")
end

skin()

-- The egg keeps the fallen bishop's shape and spots: its shades ranked onto the dark, its spots turned to pale stars
local function spawnEgg()
  local function light(v) return pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v) end
  local function spot(v) return math.max(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) - math.min(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) > 50 end
  local sprite = app.open(src .. "/item/fallen_bishop_spawn_egg.png")
  local egg = Image(sprite.width, sprite.height, ColorMode.RGB)
  egg:drawSprite(sprite, 1)
  sprite:close()
  local shades, seen = {}, {}
  for y = 0, egg.height - 1 do
    for x = 0, egg.width - 1 do
      local v = egg:getPixel(x, y)
      if pc.rgbaA(v) > 0 and not spot(v) and not seen[v] then
        seen[v] = true
        shades[#shades + 1] = v
      end
    end
  end
  table.sort(shades, function(a, b) return light(a) < light(b) end)
  local ramp = { DARK[1], DARK[2], DARK[3], DARK[4], hex("232A52") }
  local rank = {}
  for i, v in ipairs(shades) do
    rank[v] = ramp[clamp(math.floor((i - 1) * #ramp / math.max(1, #shades)) + 1, #ramp)]
  end
  local img = blank(egg.width, egg.height)
  for y = 0, egg.height - 1 do
    for x = 0, egg.width - 1 do
      local v = egg:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        img:drawPixel(x, y, spot(v) and (hash(x, y, 7) < 450 and STAR[3] or STAR[2]) or rank[v])
      end
    end
  end
  img:saveAs(out .. "/item/usher_spawn_egg.png")
end

spawnEgg()
