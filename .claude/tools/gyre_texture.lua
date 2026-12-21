-- Draws the gyre's skin and its glow, 64 x 32, on the box layout of GyreModel: rings of pale, faintly green-white gold, their rims lit and their
-- broad faces engraved with fine lines, darker gold at every edge; eyes set in them, white with gold irises and dark pupils; a great eye whose iris is a
-- deep gold ring; and pearly eggs with faint pink veins. The irises and a few glints on the gilt alone glow. Its spawn egg is the large eye maw's
-- recoloured onto the same gold and egg-white.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<textures dir>"] --script ".claude/tools/gyre_texture.lua"
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Gold, darkest edge to highlight, pale and leaning a little green-white at the top
local GOLD = { hex("5A4214"), hex("8A6A24"), hex("B8943A"), hex("D8BC5C"), hex("ECDC8E"), hex("F8F4CC") }
local ENGRAVE = hex("745420")
local SCLERA = { hex("C8BEAA"), hex("E2DACA"), hex("F2ECDE") }
local VEIN = hex("D49A98")
local IRIS = { hex("8A5A10"), hex("B88020"), hex("E0B040"), hex("F4D070") }
local PUPIL = hex("140E08")
local SHELL = { hex("CEC2B2"), hex("E4DACC"), hex("F2ECE0"), hex("FFFBF0") }
local SHELL_VEIN = hex("E2B2B2")
local GLINT = hex("FFF6C8")
-- What the glow adds over the gilt's rims, the great eye's white and the eggs, so the gyre reads as lit from within in a dark bubble
local RIM_GLOW = hex("5C4818")
local SCLERA_GLOW = hex("3E3A32")
local SHELL_GLOW = hex("2E2A26")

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
-- the -x side, the front (-z), the +x side and the back.
local function box(img, u, v, w, h, d, paint)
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

-- A ramp step for a pixel: speckled a step up or down about two in five, every upright face lit along its top and darkened along its bottom, tops lit
-- and undersides dark
local function step(ramp, base, face, px, py, fy, fh, salt)
  local i = base
  local roll = hash(px, py, salt)
  if roll < 200 then i = i - 1 elseif roll > 800 then i = i + 1 end
  if face == "up" then i = i + 1
  elseif face == "down" then i = i - 2
  elseif fy == 0 then i = i + 1
  elseif fy == fh - 1 then i = i - 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

-- A beam of a ring. Its rim ("up", the ring's outside) is burnished and runs with an engraved line down its middle; its broad faces carry a fine
-- engraved hatch; its ends and its inner face are darker gold. Each face's edge is darkened, so the octagon's beams read apart where they cross.
local function beam(salt)
  return function(face, px, py, fx, fy, fw, fh)
    local edge = fx == 0 or fx == fw - 1 or fy == 0 or fy == fh - 1
    if face == "up" then
      if fy == fh // 2 and fx > 0 and fx < fw - 1 and hash(fx, 0, salt) < 850 then return ENGRAVE end
      if fx == 0 or fx == fw - 1 then return GOLD[3] end
      return step(GOLD, 5, "north", px, py, fy, fh, salt)
    end
    if face == "north" or face == "south" then
      -- A fine hatch of engraving, a pixel every few, never on the lit top row
      if fy > 0 and (fx + fy * 2) % 4 == 0 then return ENGRAVE end
      if fx == 0 or fx == fw - 1 then return GOLD[2] end
      return step(GOLD, 4, face, px, py, fy, fh, salt)
    end
    if face == "down" then return step(GOLD, 3, "north", px, py, fy, fh, salt) end
    return edge and GOLD[2] or GOLD[3]
  end
end

-- A beam's rim glows softly along its length, kept from the engraved line and the ends, and catches a bright glint in a pixel or two
local function beamGlint(salt)
  return function(face, px, py, fx, fy, fw, fh)
    if face ~= "up" or fy == fh // 2 or fx == 0 or fx == fw - 1 then return nil end
    if hash(px, py, salt + 9) < 90 then return GLINT end
    return RIM_GLOW
  end
end

-- An eye set in a ring, looking out through the rim: white, a gold iris, a dark pupil; its socket of darker gold on every other side
local function ringEye(face, px, py, fx, fy, fw, fh)
  if face ~= "up" then return fy == fh - 1 and GOLD[1] or GOLD[2] end
  if fw >= 3 then
    if fx == fw // 2 then return fy == 0 and IRIS[3] or PUPIL end
    return fy == 0 and SCLERA[3] or SCLERA[2]
  end
  if fx == 0 and fy == 1 then return PUPIL end
  if fx == 1 and fy == 0 then return SCLERA[3] end
  return IRIS[3]
end
local function ringEyeGlow(face, px, py, fx, fy, fw, fh)
  if face ~= "up" then return nil end
  if fw >= 3 then
    return (fx == fw // 2 and fy == 0) and IRIS[4] or nil
  end
  return ((fx == 0 and fy == 0) or (fx == 1 and fy == 1)) and IRIS[4] or nil
end

-- The great eye: its front a white ball round a deep gold ring of iris and a dark pupil; its other sides white, veined faintly and shaded toward the back
local function greatEye(face, px, py, fx, fy, fw, fh)
  if face == "north" then
    local ring = fx >= 1 and fx <= 4 and fy >= 1 and fy <= 4
    local core = fx >= 2 and fx <= 3 and fy >= 2 and fy <= 3
    if core then return PUPIL end
    if ring then
      -- Lit from above: the iris's upper arc brighter than its lower
      if fy == 1 then return IRIS[3] end
      if fy == 4 then return IRIS[1] end
      return IRIS[2]
    end
    if fy == 0 then return SCLERA[3] end
    if fy == fh - 1 then return SCLERA[1] end
    return SCLERA[2]
  end
  if hash(px, py, 41) < 110 then return VEIN end
  if face == "south" then return SCLERA[1] end
  if face == "down" then return SCLERA[1] end
  return step(SCLERA, 2, face, px, py, fy, fh, 43)
end
local function greatEyeGlow(face, px, py, fx, fy, fw, fh)
  if face ~= "north" then return (face == "down" or face == "south") and nil or SCLERA_GLOW end
  local ring = fx >= 1 and fx <= 4 and fy >= 1 and fy <= 4
  local core = fx >= 2 and fx <= 3 and fy >= 2 and fy <= 3
  if core then return nil end
  if ring then return fy == 1 and IRIS[4] or IRIS[3] end
  return SCLERA_GLOW
end

-- An egg: pearly shell, lit along its top, a faint pink vein wandering down it
local function egg(face, px, py, fx, fy, fw, fh)
  if face ~= "up" and face ~= "down" and fx == (fy + hash(px, 0, 51) % 2) % fw and hash(px, py, 53) < 450 then return SHELL_VEIN end
  return step(SHELL, 3, face, px, py, fy, fh, 55)
end

local function skin()
  local img, glow = blank(64, 32), blank(64, 32)

  box(img, 0, 0, 6, 6, 6, greatEye)
  box(glow, 0, 0, 6, 6, 6, greatEyeGlow)

  -- The outer ring's deep and shallow beams, then the inner's
  box(img, 0, 12, 10, 2, 3, beam(61))
  box(glow, 0, 12, 10, 2, 3, beamGlint(61))
  box(img, 0, 17, 10, 2, 2, beam(62))
  box(glow, 0, 17, 10, 2, 2, beamGlint(62))
  box(img, 0, 21, 7, 2, 3, beam(63))
  box(glow, 0, 21, 7, 2, 3, beamGlint(63))
  box(img, 0, 26, 7, 2, 2, beam(64))
  box(glow, 0, 26, 7, 2, 2, beamGlint(64))

  box(img, 28, 12, 3, 2, 2, ringEye)
  box(glow, 28, 12, 3, 2, 2, ringEyeGlow)
  box(img, 28, 17, 2, 2, 2, ringEye)
  box(glow, 28, 17, 2, 2, 2, ringEyeGlow)

  box(img, 28, 22, 2, 3, 2, egg)
  box(glow, 28, 22, 2, 3, 2, function(face) return face ~= "down" and SHELL_GLOW or nil end)

  img:saveAs(out .. "/entity/gyre.png")
  glow:saveAs(out .. "/entity/gyre_glow.png")
end

skin()

-- The egg keeps the large eye maw's shape and spots: its shades ranked onto the gold from dark to lit, its spots turned to egg-white and the irises' gold
local function spawnEgg()
  local function light(v) return pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v) end
  local function spot(v) return math.max(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) - math.min(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) > 50 end
  local sprite = app.open(out .. "/item/large_eye_maw_spawn_egg.png")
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
  local ramp = { GOLD[1], GOLD[2], GOLD[3], GOLD[4], GOLD[5], GOLD[6] }
  local rank = {}
  for i, v in ipairs(shades) do
    rank[v] = ramp[math.max(1, math.min(#ramp, math.floor((i - 1) * #ramp / math.max(1, #shades)) + 1))]
  end
  local img = blank(src.width, src.height)
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        img:drawPixel(x, y, spot(v) and (hash(x, y, 7) < 600 and SHELL[4] or IRIS[3]) or rank[v])
      end
    end
  end
  img:saveAs(out .. "/item/gyre_spawn_egg.png")
end

spawnEgg()
