-- Draws the glutton's skin and its glow, 128 x 128, on the box layout of GluttonModel: the research map's wine-dark flesh (MawFlesh's palette) in
-- lobes parted by creases, dithered, every side lit along its top and darkened along its bottom; a gullet down the chest behind wet pink lips, its
-- throat's rings smouldering a dull red, pale bone teeth, calloused knuckles, and small sickly yellow eyes. The eyes and the throat alone glow. Its spawn egg is the Legionary's recoloured onto the same flesh.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<textures dir>"] --script ".claude/tools/glutton_texture.lua"
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- MawFlesh: crease, speck, dark, base, mid, lit, lit wet, shine
local FLESH = { hex("2A1218"), hex("3E1C24"), hex("54242D"), hex("5E2A33"), hex("6B3038"), hex("7A3E46"), hex("8C4C55"), hex("9A5A62") }
-- The lips are the pale, raw pink of the gorger's insides, veined, so the gullet stands out against the dark flesh
local LIP_WET = hex("F0A8B0")
local LIP = { hex("8C3C48"), hex("A84A58"), hex("C25E6C"), hex("D47480"), hex("E28C96") }
local LIP_VEIN = hex("9A2030")
local GULLET = { hex("0A0408"), hex("1E0A10"), hex("3A161E") }
local THROAT_GLOW = { hex("2A060C"), hex("561220") }
local BONE = { hex("A89E8A"), hex("CEC4AE"), hex("E4DCC8") }
local EYE_RIM, EYE_WHITE, EYE_IRIS, EYE_IRIS_DARK, EYE_PUPIL = hex("2A0A08"), hex("D8CC8A"), hex("C8D040"), hex("8A9420"), hex("0A0A04")
local GLOW_IRIS = hex("B8B850")
local BAYER = { { 0, 2 }, { 3, 1 } }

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

-- Calls paint(face, px, py, fx, fy, fw, fh) for every pixel of a box's unwrap, by vanilla's layout: the visual top first, then its underside, then
-- the -x side, the front (-z), the +x side and the back. Fractional sizes round up, so no texel a face samples is left clear.
local function box(img, u, v, w, h, d, paint)
  w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
  local faces = {
    { "up", u + d, v, w, d }, { "down", u + d + w, v, w, d },
    { "west", u, v + d, d, h }, { "north", u + d, v + d, w, h }, { "east", u + d + w, v + d, d, h }, { "south", u + 2 * d + w, v + d, w, h } }
  for _, f in ipairs(faces) do
    for fy = 0, f[5] - 1 do
      for fx = 0, f[4] - 1 do
        local px, py = f[2] + fx, f[3] + fy
        if px >= 0 and py >= 0 and px < img.width and py < img.height then
          local c = paint(f[1], px, py, fx, fy, f[4], f[5])
          if c then img:drawPixel(px, py, c) end
        end
      end
    end
  end
end

-- Flesh as MawFlesh lays it: rounded lumps over the whole sheet, each lit at its middle and darker toward where it meets the next, the shade
-- stepped down MawFlesh's ramp with a Bayer dither between steps, so lumps read as swellings rather than tiles. Tops take the most light and
-- undersides the least, every side lit along its top and outlined dark along its bottom; a few specks and rarer wet glints.
local RAMP = { hex("3E1C24"), hex("54242D"), hex("5E2A33"), hex("6B3038"), hex("7A3E46"), hex("8C4C55") }
local DARK, SPECK, SHINE = hex("2A1218"), hex("3E1C24"), hex("9A5A62")
local BAYER4 = { { 0, 8, 2, 10 }, { 12, 4, 14, 6 }, { 3, 11, 1, 9 }, { 15, 7, 13, 5 } }

local function lumps(salt, cell, light)
  local function point(cx, cy)
    return cx * cell + hash(cx, cy, salt) % (cell * 10) / 10, cy * cell + hash(cx, cy, salt + 1) % (cell * 10) / 10
  end
  return function(face, px, py, fx, fy, fw, fh)
    local gx, gy = px // cell, py // cell
    local f1, f2, near = 1e9, 1e9, nil
    for oy = -1, 1 do
      for ox = -1, 1 do
        local x, y = point(gx + ox, gy + oy)
        -- Stretched along the height, so the lumps run like muscle down each side
        local d = math.sqrt((px + 0.5 - x) ^ 2 + ((py + 0.5 - y) * 0.7) ^ 2)
        if d < f1 then f2 = f1; f1 = d; near = { gx + ox, gy + oy } elseif d < f2 then f2 = d end
      end
    end
    if face ~= "up" and face ~= "down" and fy == fh - 1 then return DARK end
    local speck = hash(px, py, salt + 3)
    if speck < 25 then return SPECK end
    local shade = light + (hash(near[1], near[2], salt + 2) % 100 - 50) / 600
    if face == "up" then shade = shade + 0.15
    elseif face == "down" then shade = shade - 0.25
    else shade = shade + 0.15 * (1 - fy / math.max(1, fh - 1)) - 0.05 end
    -- Round each lump: brightest over its middle, falling off toward the seam it shares with the next
    local edge = math.min(1, (f2 - f1) / (cell * 0.6))
    shade = shade + (edge - 0.5) * 0.55
    if speck > 990 and shade > 0.55 then return SHINE end
    local bayer = (BAYER4[py % 4 + 1][px % 4 + 1] + 0.5) / 16
    local step = math.floor(shade * 5 + bayer) + 1
    -- The seam itself, a step darker where two lumps press together
    if f2 - f1 < 0.45 then step = step - 1 end
    return RAMP[math.max(1, math.min(#RAMP, step))]
  end
end

local FLESH_BODY = lumps(11, 7, 0.58)
local FLESH_LIMB = lumps(12, 4, 0.52)

-- The gullet's dark down the middle of a face, its rim a step lighter, ringed every few rows like a throat
local function gulletAt(fx, fy, fw, x0, x1)
  if fx < x0 or fx > x1 then return nil end
  if fx == x0 or fx == x1 then return GULLET[3] end
  if fy % 3 == 0 then return GULLET[2] end
  return (fx == x0 + 1 or fx == x1 - 1) and GULLET[2] or GULLET[1]
end

-- A ramp shaded per face: speckled a step up or down, the top lit and the underside dark
local function ramped(ramp, salt)
  return function(face, px, py, fx, fy, fw, fh)
    local i = 2
    local roll = hash(px, py, salt)
    if roll < 220 then i = i - 1 elseif roll > 780 then i = i + 1 end
    if face == "up" then i = i + 1 elseif face == "down" then i = i - 1
    elseif fy == fh - 1 then i = i - 1 end
    return ramp[math.max(1, math.min(#ramp, i))]
  end
end

local function skin()
  local img, glow = blank(128, 128), blank(128, 128)

  -- The chest, its front split by the gullet from throat to belly: the lips cover its sides, the dark between them shows when they part
  box(img, 0, 0, 16, 18, 12, function(face, px, py, fx, fy, fw, fh)
    if face == "north" and fy >= 2 and fy <= 15 then
      local c = gulletAt(fx, fy, fw, 2, 13)
      if c then return c end
    end
    return FLESH_BODY(face, px, py, fx, fy, fw, fh)
  end)
  -- The yoke of the shoulders and the hump
  box(img, 56, 0, 20, 8, 12, FLESH_BODY)
  box(img, 56, 20, 8, 4, 7, FLESH_BODY)

  -- The throat seen between the lips: near black, ringed, the rings smouldering
  box(img, 40, 64, 8, 15, 1, function(face, px, py, fx, fy, fw, fh)
    if face == "north" then
      if fy % 3 == 0 then return GULLET[3] end
      return (fx == 0 or fx == fw - 1) and GULLET[2] or GULLET[1]
    end
    return GULLET[2]
  end)
  box(glow, 40, 64, 8, 15, 1, function(face, px, py, fx, fy, fw, fh)
    if face ~= "north" then return nil end
    if fy % 3 == 0 then return THROAT_GLOW[2] end
    if fx > 0 and fx < fw - 1 and fy % 3 == 1 then return THROAT_GLOW[1] end
    return nil
  end)

  -- A lip: swollen pink flesh outside, lit toward its inner edge, which is wet and pale where it meets the slit; the side facing the slit the gullet's
  -- red-black
  box(img, 0, 64, 6, 16, 3, function(face, px, py, fx, fy, fw, fh)
    if face == "east" then
      if fx == 0 then return LIP_WET end
      return fx == 1 and GULLET[3] or GULLET[2]
    end
    if face == "south" then return GULLET[3] end
    if face == "north" then
      if fx == fw - 1 then return (fy % 4 == 1) and FLESH[8] or LIP_WET end
      local shade = fx / (fw - 1) * 0.8 + (hash(px, py, 23) % 100) / 400
      if fy == 0 or fy == fh - 1 then shade = shade - 0.35 end
      local bayer = (BAYER[py % 2 + 1][px % 2 + 1] + 0.5) / 4
      -- A vein wanders down the lip, a pixel to either side every few rows
      if fx == 2 + (fy // 3 + hash(0, fy // 3, 29) % 2) % 2 and hash(px, py, 31) < 700 then return LIP_VEIN end
      return LIP[math.max(1, math.min(#LIP, math.floor(shade * 4 + bayer) + 1))]
    end
    if face == "up" or face == "down" then return LIP[face == "up" and 3 or 1] end
    return FLESH_BODY(face, px, py, fx, fy, fw, fh)
  end)

  -- Teeth: crooked bone, pale against the dark of the slit
  box(img, 64, 64, 2, 2, 1, ramped(BONE, 21))

  -- Eyes: a yellow iris round a dark pupil, set in a dark rim of lid
  local function eyeFace(fx, fy)
    if fx == 1 and fy == 1 then return EYE_PUPIL end
    if fx == 0 and fy == 0 then return EYE_WHITE end
    return (fx + fy) % 2 == 0 and EYE_IRIS_DARK or EYE_IRIS
  end
  local function eye(look)
    return function(face, px, py, fx, fy, fw, fh)
      if face == look then return eyeFace(fx, fy) end
      return (face == "down" or face == "up" or fy == fh - 1) and EYE_RIM or FLESH[2]
    end
  end
  local function eyeGlow(look)
    return function(face, px, py, fx, fy, fw, fh)
      if face ~= look then return nil end
      if fx == 1 and fy == 1 then return nil end
      return GLOW_IRIS
    end
  end
  box(img, 102, 20, 2, 1, 2, eye("up"))
  box(glow, 102, 20, 2, 1, 2, eyeGlow("up"))
  box(img, 110, 20, 2, 2, 1, eye("south"))
  box(glow, 110, 20, 2, 2, 1, eyeGlow("south"))

  -- Arms: the upper arm, the heavier forearm, and the fist it walks on, its knuckles calloused and its underside worn dark
  box(img, 16, 31, 5, 16, 5, FLESH_LIMB)
  box(img, 36, 31, 6, 14, 6, FLESH_LIMB)
  box(img, 60, 31, 7, 5, 8, function(face, px, py, fx, fy, fw, fh)
    if face == "down" then return hash(px, py, 31) < 300 and FLESH[2] or FLESH[1] end
    if face == "north" and fy >= fh - 2 then
      if fx % 2 == 1 then return fy == fh - 2 and BONE[1] or FLESH[1] end
      return FLESH[2]
    end
    return FLESH_LIMB(face, px, py, fx, fy, fw, fh)
  end)

  -- Legs: the thigh, the shin, and the broad foot, its sole worn dark
  box(img, 90, 34, 6, 8, 6, FLESH_LIMB)
  box(img, 36, 52, 5, 6, 5, FLESH_LIMB)
  box(img, 60, 44, 6, 2, 8, function(face, px, py, fx, fy, fw, fh)
    if face == "down" then return FLESH[1] end
    if face ~= "up" and fy == fh - 1 then return FLESH[1] end
    return FLESH_LIMB(face, px, py, fx, fy, fw, fh)
  end)

  img:saveAs(out .. "/entity/glutton.png")
  glow:saveAs(out .. "/entity/glutton_glow.png")
end

skin()

-- The egg keeps the Legionary's shape and spots: its shades ranked onto the flesh from dark to lit, its spots turned to the eyes' yellow and bone
local function egg()
  local function light(v) return pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v) end
  local function spot(v) return math.max(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) - math.min(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) > 50 end
  local sprite = app.open(out .. "/item/legionary_spawn_egg.png")
  local src = Image(sprite.width, sprite.height, ColorMode.RGB)
  src:drawSprite(sprite, 1)
  sprite:close()
  local shades, seen = {}, {}
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 and not spot(v) and not seen[v] then
        seen[v] = true
        shades[#shades + 1] = v
      end
    end
  end
  table.sort(shades, function(a, b) return light(a) < light(b) end)
  local ramp = { FLESH[1], FLESH[3], FLESH[5], FLESH[7] }
  local rank = {}
  for i, v in ipairs(shades) do rank[v] = ramp[math.min(#ramp, i)] end
  local img = blank(src.width, src.height)
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        img:drawPixel(x, y, spot(v) and (hash(x, y, 7) < 600 and EYE_WHITE or BONE[2]) or rank[v])
      end
    end
  end
  img:saveAs(out .. "/item/glutton_spawn_egg.png")
end

egg()
