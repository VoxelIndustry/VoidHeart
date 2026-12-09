-- Draws the Palace's traps and guard: the seamed sandstone a trap hides under, the portcullis housing's faces, the Sentinel Statue's skin, laid out as
-- SentinelStatueModel's texOffs and sizes say, and its spawn egg. Carved sandstone: every face speckled a shade up or down, lit along its top row and
-- darkened along its bottom one, with chips and cracks here and there; trim in Ravenous Gold and blue faience.
-- Rerun it after changing the statue's boxes.
-- Params: out=<assets/voidheart/textures dir>, top=<vanilla sandstone_top.png>, gold=<cut_ravenous_gold.png>, egg=<an existing spawn egg to take the shape from>
local out = app.params["out"]
local topPath = app.params["top"]
local goldPath = app.params["gold"]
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

local function put(img, x, y, c)
  img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
end

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function rgb(v)
  return { pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v) }
end

local function newImage(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local SAND = hex("#DACFA3")
local SAND_L = hex("#E7E4BB")
local SAND_D = hex("#C6AE71")
local CARVED = hex("#8E7A4C")
local GOLD = hex("#CCE817")
local GOLD_L = hex("#FDF55F")
local GOLD_D = hex("#A5BC10")
local GOLD_DD = hex("#818F24")
local FAIENCE = hex("#2E5A9E")
local FAIENCE_D = hex("#1E3C72")
local SLOT = hex("#2A2414")
local WOOD = hex("#5A4128")

-- Paints one face, asking paint(x, y, w, h) for each texel's colour, then speckles it; side faces are lit on top and shaded at the bottom.
-- Sandstone texels may chip to a darker grain; gold and faience never do.
local function face(img, x0, y0, w, h, paint, side, seed)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local c = paint(x, y, w, h)
      if c then
        local r = hash(x0 + x, y0 + y, seed) % 10
        local k = 1
        if r < 2 then k = 0.93 elseif r < 4 then k = 1.05 end
        if side and h > 2 then
          if y == 0 then k = k * 1.08 elseif y == h - 1 then k = k * 0.85 end
        end
        if c == SAND and hash(x0 + x, y0 + y, seed + 7) % 13 == 0 then
          c = SAND_D
        end
        put(img, x0 + x, y0 + y, shade(c, k))
      end
    end
  end
end

-- A box's six faces in the usual unwrap from its texOffs: paint(face, x, y, w, h) names the face as top, bottom, right, front, left or back
local function box(img, u, v, w, h, d, paint, seed)
  face(img, u + d, v, w, d, function(x, y, fw, fh) return paint("top", x, y, fw, fh) end, false, seed)
  face(img, u + d + w, v, w, d, function(x, y, fw, fh) return paint("bottom", x, y, fw, fh) end, false, seed)
  face(img, u, v + d, d, h, function(x, y, fw, fh) return paint("right", x, y, fw, fh) end, true, seed)
  face(img, u + d, v + d, w, h, function(x, y, fw, fh) return paint("front", x, y, fw, fh) end, true, seed)
  face(img, u + d + w, v + d, d, h, function(x, y, fw, fh) return paint("left", x, y, fw, fh) end, true, seed)
  face(img, u + 2 * d + w, v + d, w, h, function(x, y, fw, fh) return paint("back", x, y, fw, fh) end, true, seed)
end

-- Statue --------------------------------------------------------------------------------------------------------------

-- A striped headcloth over the brow and down the sides, gold and faience in turn, round a carved face
local function head(f, x, y, w, h)
  if f == "top" then
    return (x % 2 == 0) and GOLD or FAIENCE
  end
  if f == "bottom" then
    return SAND_D
  end
  if f == "front" then
    if y <= 1 then return y == 0 and GOLD or FAIENCE end
    if (x == 0 or x == w - 1) and y <= 6 then return (y % 2 == 0) and GOLD or FAIENCE end
    -- Eyes: carved hollows with a faience stone set in each
    if y == 3 and (x == 1 or x == 2 or x == 5 or x == 6) then
      if x == 2 or x == 5 then return FAIENCE_D end
      return CARVED
    end
    if y == 4 and (x == 2 or x == 5) then return SAND_D end
    if y == 5 and (x == 3 or x == 4) then return SAND_D end
    if y == 6 and (x == 3 or x == 4) then return CARVED end
    -- A gold beard plaque at the chin
    if y == 7 and (x == 3 or x == 4) then return GOLD_D end
    return SAND
  end
  -- Sides and back: the headcloth's stripes run down
  if f == "back" then
    if y == h - 1 then return GOLD_D end
    return (y % 2 == 0) and GOLD or FAIENCE
  end
  if x >= w - 3 and y >= 3 then return SAND end
  if y == h - 1 then return GOLD_D end
  return (y % 2 == 0) and GOLD or FAIENCE
end

local function crest(f, x, y, w, h)
  if f == "right" or f == "left" then
    if y == 0 then return GOLD_L end
    return (x % 3 == 1) and GOLD_D or GOLD
  end
  return GOLD
end

-- A broad collar of gold and faience bands over a carved chest, a gilt belt at the waist
local function body(f, x, y, w, h)
  if f == "top" then return (x == 0 or x == w - 1) and SAND or GOLD end
  if f == "bottom" then return SAND_D end
  if y == 0 then return GOLD end
  if y == 1 then return FAIENCE end
  if y == 2 then return GOLD_D end
  if f == "front" then
    if y == 3 and x >= 2 and x <= w - 3 then return FAIENCE end
    if y == 4 and x >= 3 and x <= w - 4 then return GOLD end
    if y >= 6 and y <= 9 and (x == 4 or x == 5) and y % 2 == 0 then return SAND_D end
  end
  if y >= h - 2 then return y == h - 2 and GOLD or GOLD_D end
  return SAND
end

-- A pleated kilt, a gilt band at its top and a faience hem
local function kilt(f, x, y, w, h)
  if f == "top" then return GOLD end
  if f == "bottom" then return SAND_D end
  if y == 0 then return GOLD end
  if y == h - 1 then return FAIENCE end
  return (x % 2 == 0) and SAND_L or SAND
end

local function arm(f, x, y, w, h)
  if f == "top" then return SAND end
  if f == "bottom" then return SAND_D end
  if y == 1 then return GOLD end
  if y == 8 or y == 9 then return y == 8 and GOLD or GOLD_D end
  if y >= 10 then return SAND_D end
  return SAND
end

local function pauldron(f, x, y, w, h)
  if f == "top" then
    if x == 0 or y == 0 or x == w - 1 or y == h - 1 then return GOLD_D end
    return (x + y) % 2 == 0 and GOLD_L or GOLD
  end
  if f == "bottom" then return GOLD_DD end
  if y == 1 then return FAIENCE end
  return GOLD
end

local function leg(f, x, y, w, h)
  if f == "top" then return SAND end
  if f == "bottom" then return SAND_D end
  if y == 8 then return GOLD end
  if y == 9 then return FAIENCE end
  if y >= 10 then return y == 11 and CARVED or SAND_D end
  return SAND
end

local function shaft(f, x, y, w, h)
  if f == "top" or f == "bottom" then return GOLD end
  if y <= 1 or y % 8 == 0 or y >= h - 2 then return GOLD end
  return WOOD
end

local function blade(f, x, y, w, h)
  if f == "front" or f == "back" then return GOLD_D end
  if f == "top" or f == "bottom" then return GOLD end
  -- The cutting edge, farthest from the haft, catches the light
  local edge = (f == "right") and (x == w - 1) or (f == "left") and (x == 0)
  if edge then return GOLD_L end
  if y == 0 then return GOLD_L end
  return GOLD
end

local function finial(f)
  return f == "top" and GOLD_L or GOLD
end

local function drawStatue()
  local img = newImage(64, 64)
  box(img, 0, 0, 8, 8, 8, head, 11)
  box(img, 32, 0, 1, 4, 9, crest, 12)
  box(img, 0, 16, 10, 12, 5, body, 13)
  box(img, 0, 33, 11, 5, 6, kilt, 14)
  box(img, 32, 16, 4, 12, 4, arm, 15)
  box(img, 36, 48, 5, 3, 5, pauldron, 16)
  box(img, 0, 48, 4, 12, 4, leg, 17)
  box(img, 60, 0, 1, 34, 1, shaft, 18)
  box(img, 16, 48, 1, 7, 5, blade, 19)
  box(img, 28, 48, 1, 2, 1, finial, 20)
  img:saveAs(out .. "/entity/sentinel_statue.png")
end

-- Blocks --------------------------------------------------------------------------------------------------------------

-- The floor's own sandstone with a hairline seam round it, a shade darker, and a few gilt glints where the gold lines it
local function drawSeamed()
  local img = load(topPath)
  for y = 0, 15 do
    for x = 0, 15 do
      if x == 0 or y == 0 or x == 15 or y == 15 then
        local c = rgb(img:getPixel(x, y))
        put(img, x, y, shade(c, 0.9))
      end
    end
  end
  for _, at in ipairs({ { 4, 0 }, { 11, 0 }, { 15, 6 }, { 0, 9 }, { 7, 15 }, { 15, 13 } }) do
    put(img, at[1], at[2], GOLD_D)
  end
  img:saveAs(out .. "/block/seamed_sandstone.png")
end

-- Cut gold with the slot the bars drop from: along the front face's lowest rows, and across the bottom face's middle
local function drawHousing()
  local front = load(goldPath)
  for y = 12, 15 do
    for x = 0, 15 do
      if y == 12 then
        put(front, x, y, GOLD_DD)
      else
        -- The bars' tips wait in the slot, three to a block like the gate
        local bar = (x >= 1 and x <= 2) or (x >= 7 and x <= 8) or (x >= 13 and x <= 14)
        put(front, x, y, bar and (y == 13 and GOLD_L or GOLD_D) or SLOT)
      end
    end
  end
  front:saveAs(out .. "/block/portcullis_housing_front.png")

  local bottom = load(goldPath)
  for y = 6, 9 do
    for x = 0, 15 do
      local bar = (x >= 1 and x <= 2) or (x >= 7 and x <= 8) or (x >= 13 and x <= 14)
      if y == 6 or y == 9 then
        put(bottom, x, y, GOLD_DD)
      else
        put(bottom, x, y, bar and GOLD_D or SLOT)
      end
    end
  end
  bottom:saveAs(out .. "/block/portcullis_housing_bottom.png")
end

-- Spawn egg: the shape and shading of an existing egg, recoloured to sandstone with gold spots
local function drawEgg()
  local src = load(eggPath)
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
          put(img, x, y, GOLD)
        else
          -- The source's base sits near a luminance of 76
          put(img, x, y, shade(SAND, lum / 76))
        end
      end
    end
  end
  img:saveAs(out .. "/item/sentinel_statue_spawn_egg.png")
end

drawStatue()
drawSeamed()
drawHousing()
drawEgg()
print("palace textures drawn")
