-- Draws the Grand Theatre's Marionettes: the three puppets' skins, laid out as MarionetteSoldierModel, MarionetteDancerModel and MarionetteJesterModel's
-- texOffs and sizes say, the Jester's thrown knife, the three puppet head blocks and their spawn eggs. Painted wood: every face speckled a shade up or down,
-- lit along its top row and darkened along its bottom one, with paint chipped here and there to the pale wood under it.
-- Rerun it after changing a puppet's boxes.
-- Params: out=<assets/voidheart/textures dir>, egg=<an existing spawn egg to take the shape from>
local out = app.params["out"]
local eggPath = app.params["egg"]
local pc = app.pixelColor

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end

local function clamp(v)
  return math.max(0, math.min(255, math.floor(v + 0.5)))
end

local function shade(c, k)
  return { clamp(c[1] * k), clamp(c[2] * k), clamp(c[3] * k) }
end

local function hash(x, y, s)
  local h = (x * 374761393 + y * 668265263 + s * 982451653) & 0xffffffff
  h = ((h ~ (h >> 13)) * 1274126177) & 0xffffffff
  return h ~ (h >> 16)
end

local WOOD = hex("#C9A274")

local function put(img, x, y, c)
  img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
end

-- Paints one face, asking paint(x, y, w, h) for each texel's colour, then speckles it; side faces are lit on top and shaded at the bottom
local function face(img, x0, y0, w, h, paint, side, seed, chip)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local c = paint(x, y, w, h)
      if c then
        local r = hash(x0 + x, y0 + y, seed) % 10
        local k = 1
        if r < 2 then k = 0.9 elseif r < 4 then k = 1.07 end
        if side and h > 2 then
          if y == 0 then k = k * 1.12 elseif y == h - 1 then k = k * 0.8 end
        end
        if chip and hash(x0 + x, y0 + y, seed + 7) % chip == 0 then
          c = WOOD
        end
        put(img, x0 + x, y0 + y, shade(c, k))
      end
    end
  end
end

-- A box's six faces in the usual unwrap from its texOffs: paint(face, x, y, w, h) names the face as top, bottom, right, front, left or back
local function box(img, u, v, w, h, d, paint, seed, chip)
  face(img, u + d, v, w, d, function(x, y, fw, fh) return paint("top", x, y, fw, fh) end, false, seed, chip)
  face(img, u + d + w, v, w, d, function(x, y, fw, fh) return paint("bottom", x, y, fw, fh) end, false, seed, chip)
  face(img, u, v + d, d, h, function(x, y, fw, fh) return paint("right", x, y, fw, fh) end, true, seed, chip)
  face(img, u + d, v + d, w, h, function(x, y, fw, fh) return paint("front", x, y, fw, fh) end, true, seed, chip)
  face(img, u + d + w, v + d, d, h, function(x, y, fw, fh) return paint("left", x, y, fw, fh) end, true, seed, chip)
  face(img, u + 2 * d + w, v + d, w, h, function(x, y, fw, fh) return paint("back", x, y, fw, fh) end, true, seed, chip)
end

local function solid(c)
  return function() return c end
end

local function newImage(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

-- Soldier ---------------------------------------------------------------------------------------------------------------

local RED = hex("#A8302A")
local RED_D = hex("#7A221E")
local WHITE = hex("#E4DDC8")
local GOLD = hex("#C9A13E")
local BLACK = hex("#24201F")
local NAVY = hex("#2B3150")
local SKIN = hex("#E3B898")
local CHEEK = hex("#CF5F58")
local SILVER = hex("#B9C0C6")

-- A painted face eight wide: black hair, dot eyes, red cheeks and a waxed moustache
local function soldierFace(x, y, w)
  if y <= 1 then return BLACK end
  if y == 3 and (x == 2 or x == w - 3) then return BLACK end
  if y == 5 and (x == 1 or x == w - 2) then return CHEEK end
  if y == 5 and x >= 2 and x <= w - 3 then return BLACK end
  if y == 6 and (x == 3 or x == 4) then return RED_D end
  return SKIN
end

local function soldierHead(f, x, y, w, h)
  if f == "front" then return soldierFace(x, y, w) end
  if f == "top" then return BLACK end
  if f == "bottom" then return SKIN end
  if f == "back" then return y <= 4 and BLACK or SKIN end
  return y <= 2 and BLACK or SKIN
end

local function drawSoldier()
  local img = newImage(64, 64)
  box(img, 0, 0, 8, 8, 8, soldierHead, 11)
  box(img, 32, 0, 7, 5, 7, function(f, x, y, w, h)
    if f == "top" or f == "bottom" then return BLACK end
    if y == h - 1 then return GOLD end
    -- A gold badge on its front
    if f == "front" and y >= 1 and y <= 2 and x >= 2 and x <= 4 then return (x == 3 or y == 1) and GOLD or hex("#9C7B2C") end
    return BLACK
  end, 12)
  box(img, 32, 12, 6, 1, 2, solid(BLACK), 13)
  box(img, 52, 12, 2, 2, 1, solid(RED), 14)
  box(img, 0, 16, 8, 12, 5, function(f, x, y, w, h)
    if f == "top" or f == "bottom" then return RED end
    if y == 7 or y == 8 then
      if f == "front" and (x == 3 or x == 4) then return GOLD end
      return WHITE
    end
    if y >= 10 then return RED_D end
    if f == "front" then
      -- White belts crossed over the chest, brass buttons down the middle
      if x == y or x == w - 1 - y then return WHITE end
      if (x == 3 or x == 4) and y % 2 == 1 then return GOLD end
    end
    if f == "back" and (x == y or x == w - 1 - y) then return WHITE end
    return RED
  end, 15, 37)
  for _, u in ipairs({ 26, 38 }) do
    box(img, u, 16, 3, 11, 3, function(f, x, y, w, h)
      if f == "top" then return RED end
      if f == "bottom" then return WHITE end
      if y == 7 then return GOLD end
      if y >= 8 then return WHITE end
      return RED
    end, 16 + u, 41)
  end
  box(img, 26, 30, 4, 1, 4, function(f, x, y, w, h)
    if f == "top" and x > 0 and x < w - 1 and y > 0 and y < h - 1 then return hex("#A88530") end
    return GOLD
  end, 17)
  for _, u in ipairs({ 0, 12 }) do
    box(img, u, 33, 3, 12, 3, function(f, x, y, w, h)
      if f == "top" then return NAVY end
      if f == "bottom" or y >= 9 then return BLACK end
      if (f == "right" or f == "left") and x == 1 then return RED end
      return NAVY
    end, 18 + u, 43)
  end
  box(img, 0, 48, 1, 1, 12, function(f, x, y, w, h)
    if (f == "right" or f == "left") and y == 0 then return shade(SILVER, 1.1) end
    return SILVER
  end, 19)
  box(img, 26, 48, 4, 2, 1, solid(GOLD), 20)
  img:saveAs(out .. "/entity/marionette_soldier.png")
end

-- Dancer ----------------------------------------------------------------------------------------------------------------

local PORCELAIN = hex("#EDE2CF")
local ROSE = hex("#D88E99")
local ROSE_D = hex("#A96474")
local PINK = hex("#F0C3C8")
local HAIR = hex("#3B2A24")
local STEEL = hex("#AEB6BF")
local TULLE = hex("#F3E4E6")
local INK = hex("#2A1E24")

local function dancerFace(x, y, w)
  if y == 0 then return HAIR end
  if y == 2 and (x == 1 or x == w - 2) then return INK end
  if y == 4 and (x == 0 or x == w - 1) then return ROSE end
  if y == 4 and (x == w / 2 - 1 or x == w / 2) then return ROSE_D end
  return PORCELAIN
end

local function drawDancer()
  local img = newImage(64, 64)
  box(img, 0, 0, 6, 6, 6, function(f, x, y, w, h)
    if f == "front" then return dancerFace(x, y, w) end
    if f == "top" then return HAIR end
    if f == "bottom" then return PORCELAIN end
    if f == "back" then return y <= 3 and HAIR or PORCELAIN end
    return (y <= 1 or (y <= 3 and x >= w - 2 and f == "right") or (y <= 3 and x <= 1 and f == "left")) and HAIR or PORCELAIN
  end, 21)
  box(img, 24, 0, 3, 3, 3, solid(HAIR), 22)
  box(img, 0, 12, 5, 9, 3, function(f, x, y, w, h)
    if f == "top" then return PORCELAIN end
    if f == "bottom" then return ROSE_D end
    if y <= 1 then return PORCELAIN end
    if y >= 7 then return ROSE_D end
    -- Laced down the front of the bodice
    if f == "front" and x == 2 then return y % 2 == 0 and TULLE or ROSE_D end
    return ROSE
  end, 23, 47)
  box(img, 0, 34, 7, 2, 5, function(f, x, y, w, h)
    if (x + y) % 3 == 0 then return PINK end
    return TULLE
  end, 24)
  -- The skirt's blades: bright steel, blushed pink toward the waist
  for y = 28, 32 do
    for x = 0, 15 do
      local c = (y - 28 <= 1) and shade(STEEL, 1.0) or STEEL
      if (y - 28) == 0 then c = hex("#C9A4AC") end
      if (y - 28) == 4 then c = shade(STEEL, 1.18) end
      local k = (hash(x, y, 25) % 5 == 0) and 0.92 or 1
      put(img, x, y, shade(c, k))
    end
  end
  for _, u in ipairs({ 16, 24 }) do
    box(img, u, 12, 2, 11, 2, function(f, x, y, w, h)
      if f == "bottom" then return PORCELAIN end
      if y == 9 then return ROSE end
      return PORCELAIN
    end, 26 + u, 53)
  end
  for _, u in ipairs({ 32, 40 }) do
    box(img, u, 12, 2, 14, 2, function(f, x, y, w, h)
      if f == "top" then return PINK end
      if f == "bottom" or y >= 12 then return ROSE end
      if y == 11 then return ROSE_D end
      return PINK
    end, 27 + u)
  end
  img:saveAs(out .. "/entity/marionette_dancer.png")
end

-- Jester ----------------------------------------------------------------------------------------------------------------

local PURPLE = hex("#5E2E78")
local MUSTARD = hex("#D1A43A")
local CRIMSON = hex("#A82E3A")
local CHALK = hex("#ECE6D8")
local SOOT = hex("#1E1A22")

local function jesterFace(x, y, w)
  if y == 3 and (x == 2 or x == w - 3) then return SOOT end
  if y == 4 and (x == 2 or x == w - 3) then return CRIMSON end
  if y == 5 and (x == 1 or x == w - 2) then return CRIMSON end
  if y == 6 and x >= 2 and x <= w - 3 then return CRIMSON end
  return CHALK
end

-- Halves of motley: its right side one colour, its left the other
local function motley(x, w, flip)
  local right = x < w / 2
  if flip then right = not right end
  return right and MUSTARD or PURPLE
end

local function drawJester()
  local img = newImage(64, 64)
  box(img, 0, 0, 8, 8, 8, function(f, x, y, w, h)
    if f == "front" then return jesterFace(x, y, w) end
    return CHALK
  end, 31)
  box(img, 0, 16, 9, 3, 9, function(f, x, y, w, h)
    if y == h - 1 and f ~= "top" and f ~= "bottom" and x % 2 == 0 then return MUSTARD end
    if f == "front" or f == "top" or f == "bottom" then return x < w / 2 and CRIMSON or PURPLE end
    if f == "back" then return x < w / 2 and PURPLE or CRIMSON end
    return f == "right" and CRIMSON or PURPLE
  end, 32, 59)
  box(img, 36, 16, 2, 7, 2, solid(CRIMSON), 33)
  box(img, 44, 16, 2, 7, 2, solid(PURPLE), 34)
  box(img, 52, 16, 2, 2, 2, function(f, x, y, w, h)
    if f == "bottom" and x == 0 then return hex("#5A4214") end
    return MUSTARD
  end, 35)
  box(img, 0, 28, 8, 12, 4, function(f, x, y, w, h)
    if f == "top" or f == "bottom" then return motley(x, w, false) end
    if f == "right" then return MUSTARD end
    if f == "left" then return PURPLE end
    local c = motley(x, w, f == "back")
    -- A diamond down each half
    local cx = (x < w / 2) and 1.5 or 5.5
    if math.abs(x - cx) + math.abs((y % 6) - 2.5) <= 1.5 then
      c = c == MUSTARD and PURPLE or MUSTARD
    end
    return c
  end, 36, 47)
  -- The ruff, pleated
  for y = 28, 35 do
    for x = 24, 55 do
      local c = ((x - 24) % 2 == 0) and CHALK or shade(CHALK, 0.86)
      put(img, x, y, shade(c, (hash(x, y, 37) % 5 == 0) and 0.94 or 1))
    end
  end
  for i, u in ipairs({ 24, 36 }) do
    local cloth = i == 1 and MUSTARD or PURPLE
    box(img, u, 36, 3, 11, 3, function(f, x, y, w, h)
      if f == "bottom" then return CHALK end
      if y == 7 then return CHALK end
      if y >= 8 then return CHALK end
      return cloth
    end, 38 + u, 53)
  end
  for y = 36, 42 do
    for x = 48, 61 do
      local c = STEEL
      if y >= 42 then c = shade(STEEL, 1.15) end
      if (x >= 59 and y < 42) then c = SOOT end
      put(img, x, y, shade(c, (hash(x, y, 39) % 4 == 0) and 0.9 or 1))
    end
  end
  for i, u in ipairs({ 0, 12 }) do
    local cloth = i == 1 and PURPLE or MUSTARD
    box(img, u, 44, 3, 12, 3, function(f, x, y, w, h)
      if f == "bottom" or y >= 10 then return CRIMSON end
      return cloth
    end, 40 + u, 61)
  end
  img:saveAs(out .. "/entity/marionette_jester.png")
end

-- The thrown knife, drawn corner to corner with its point up and to the right
local function drawKnife()
  local img = newImage(16, 16)
  for i = 0, 15 do
    local x, y = i, 15 - i
    if i <= 3 then
      put(img, x, y, i % 2 == 0 and SOOT or hex("#3A2E3E"))
      if y - 1 >= 0 then put(img, x, y - 1, hex("#2C2430")) end
    elseif i == 4 then
      put(img, x, y, MUSTARD)
      put(img, x - 1, y - 1, MUSTARD)
      put(img, x + 1, y + 1 <= 15 and y + 1 or y, MUSTARD)
    elseif i <= 14 then
      put(img, x, y, shade(STEEL, 1.15))
      if y - 1 >= 0 and i < 14 then put(img, x, y - 1, shade(STEEL, 0.85)) end
    end
  end
  img:saveAs(out .. "/entity/marionette_knife.png")
end

-- Head blocks: one 8x8 cube, its front at 0,0, sides at 8,0, back at 8,8 and top and bottom at 0,8
local function drawHead(name, front, side, back, top, seed)
  local img = newImage(16, 16)
  face(img, 0, 0, 8, 8, front, true, seed)
  face(img, 8, 0, 8, 8, side, true, seed + 1)
  face(img, 8, 8, 8, 8, back, true, seed + 2)
  face(img, 0, 8, 8, 8, top, false, seed + 3)
  img:saveAs(out .. "/block/" .. name .. ".png")
end

local function drawHeads()
  drawHead("marionette_soldier_head", function(x, y, w) return soldierFace(x, y, w) end,
      function(x, y) return y <= 2 and BLACK or SKIN end,
      function(x, y) return y <= 4 and BLACK or SKIN end,
      solid(BLACK), 51)
  drawHead("marionette_dancer_head", function(x, y, w)
    if y <= 1 then return HAIR end
    if y == 3 and (x == 2 or x == 5) then return INK end
    if y == 5 and (x == 1 or x == 6) then return ROSE end
    if y == 6 and (x == 3 or x == 4) then return ROSE_D end
    return PORCELAIN
  end, function(x, y) return y <= 3 and HAIR or PORCELAIN end,
      function(x, y) return y <= 5 and HAIR or PORCELAIN end,
      function(x, y) return (x >= 2 and x <= 5 and y >= 4 and y <= 7) and shade(HAIR, 0.8) or HAIR end, 61)
  drawHead("marionette_jester_head", function(x, y, w)
    if y <= 1 then return x < 4 and CRIMSON or PURPLE end
    if y == 2 and x % 2 == 0 then return MUSTARD end
    return jesterFace(x, y, w)
  end, function(x, y) if y <= 1 then return CRIMSON end return CHALK end,
      function(x, y) if y <= 1 then return x < 4 and PURPLE or CRIMSON end return CHALK end,
      function(x, y) return x < 4 and CRIMSON or PURPLE end, 71)
end

-- Spawn eggs take their shape and shading from an existing egg, recoloured to paint and its spots
local function drawEgg(name, base, spot)
  local sprite = app.open(eggPath)
  local src = Image(sprite.width, sprite.height, ColorMode.RGB)
  src:drawSprite(sprite, 1)
  sprite:close()
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        local r, g, b = pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)
        local lum = (r + g + b) / 3
        if lum < 24 then
          put(img, x, y, { r, g, b })
        elseif r > g + 60 then
          put(img, x, y, spot)
        else
          -- The source's base sits near a luminance of 76
          put(img, x, y, shade(base, lum / 76))
        end
      end
    end
  end
  img:saveAs(out .. "/item/" .. name .. "_spawn_egg.png")
end

drawSoldier()
drawDancer()
drawJester()
drawKnife()
drawHeads()
drawEgg("marionette_soldier", RED, WHITE)
drawEgg("marionette_dancer", PINK, ROSE_D)
drawEgg("marionette_jester", PURPLE, MUSTARD)
