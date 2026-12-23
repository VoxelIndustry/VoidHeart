-- Draws the Footman: entity/palatine/footman.png, a 128x64 skin of ink under a mantle of the halls' steel; footman_mask.png, its blank pale mask, and
-- footman_mask_glow.png, the faint light the mask keeps in the dark; and its spawn egg. The boxes follow FootmanModel's and FootmanMaskModel's texOffs.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/footman_textures.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + (salt or 0) * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

-- The keepers' ramps, dark to light, as gisant_textures.lua has them
local INK   = { hex("#0C0910"), hex("#130E19"), hex("#1A1423"), hex("#221A2E"), hex("#2C223B"), hex("#382B4C") }
local EDGE  = { hex("#43325E"), hex("#554078"), hex("#6A5193") }
local BONE  = { hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local STEEL = { hex("#0B0D0F"), hex("#111417"), hex("#171B1F"), hex("#1E2328"), hex("#262C32"), hex("#30383F"), hex("#3E4851"), hex("#56626C"), hex("#7D8B95") }
local CLEAR = pc.rgba(0, 0, 0, 0)

local function canvas(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

local function pick(ramp, x, y, salt, base)
  local n = hash(x, y, salt)
  local i = base
  if n < 0.2 then i = i - 1 elseif n > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

-- Calls fill(x, y, z, face, px, py) on every texel of a box at texOffs (u, v) sized (w, h, d), x, y and z counted from its low corner, y downward
local function box(img, u, v, w, h, d, fill)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "right" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "left" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        local face = f[5]
        local x, y, z
        if face == "top" or face == "bottom" then x, y, z = lx, face == "top" and 0 or h - 1, d - 1 - ly
        elseif face == "right" then x, y, z = 0, ly, d - 1 - lx
        elseif face == "left" then x, y, z = w - 1, ly, lx
        elseif face == "front" then x, y, z = lx, ly, 0
        else x, y, z = w - 1 - lx, ly, d - 1 end
        local px, py = f[1] + lx, f[2] + ly
        if px < img.width and py < img.height then img:drawPixel(px, py, fill(x, y, z, face, px, py)) end
      end
    end
  end
end

local skin = canvas(128, 64)

-- The hood: folds running down from its crown, an edged brow, nothing within
box(skin, 0, 0, 7, 8, 7, function(x, y, z, face, px, py)
  if face == "front" then
    local rim = x == 0 or x == 6 or y == 0
    if rim then return pick(EDGE, px, py, 1, y == 0 and 2 or 1) end
    if y == 7 then return pick(INK, px, py, 2, 3) end
    return pick(INK, px, py, 3, (x == 1 or x == 5 or y == 1) and 2 or 1)
  end
  if face == "bottom" then return INK[1] end
  if face == "top" then return x == 3 and pick(EDGE, px, py, 4, 1) or pick(INK, px, py, 5, 5) end
  local along = face == "back" and x or z
  local fold = (along + math.floor(y / 3)) % 3
  if y == 0 then return pick(EDGE, px, py, 6, 1) end
  return pick(INK, px, py, 7, (fold == 0 and 3 or 5) - (y > 5 and 1 or 0))
end)
box(skin, 30, 0, 5, 7, 2, function(x, y, z, face, px, py)
  if face == "top" then return pick(EDGE, px, py, 8, 1) end
  return pick(INK, px, py, 9, (x % 2 == 0 and 4 or 3) - (y > 4 and 1 or 0))
end)

-- A narrow chest, ribs either side of a seam, cinched by a belt of steel
box(skin, 0, 18, 6, 12, 3, function(x, y, z, face, px, py)
  if face == "top" or face == "bottom" then return pick(INK, px, py, 11, 2) end
  if y == 9 then return pick(STEEL, px, py, 12, 7) end
  if y == 10 then return pick(STEEL, px, py, 12, 5) end
  local off = (face == "front" or face == "back") and math.abs(x - 2.5) or 2.5
  if y > 3 and y < 9 and (y + math.floor(off)) % 2 == 0 and off > 0.6 then return pick(EDGE, px, py, 13, 1) end
  return pick(INK, px, py, 14, off < 1 and 2 or 4)
end)

-- The mantle: two courses of the halls' plate, lit along the top and dark under each lap, riveted at its corners
box(skin, 20, 18, 10, 4, 6, function(x, y, z, face, px, py)
  if face == "bottom" then return INK[1] end
  if face == "top" then
    local rim = x == 0 or x == 9 or z == 0 or z == 5
    if x >= 2 and x <= 7 and z >= 1 and z <= 4 then return pick(INK, px, py, 21, 2) end
    return pick(STEEL, px, py, 22, rim and 8 or 6)
  end
  local along = (face == "front" or face == "back") and x or z
  local wide = (face == "front" or face == "back") and 10 or 6
  if y == 0 then return pick(STEEL, px, py, 23, 9) end
  if y == 3 then return along % 5 == 2 and STEEL[8] or pick(STEEL, px, py, 24, 4) end
  if along == 0 or along == wide - 1 then return pick(STEEL, px, py, 25, 7) end
  if (along + (y == 2 and 2 or 0)) % 5 == 0 then return STEEL[3] end
  return pick(STEEL, px, py, 26, y == 1 and 7 or 5)
end)

-- The skirt's strips, each torn to a length of its own
local function strips(u, v, w, h, salt, back)
  for x = 0, w - 1 do
    local n = math.floor(x / 2)
    local hem = h - 1 - math.floor(hash(n, 1, salt) * 5) - (x % 2 == 0 and 1 or 0)
    for y = 0, h - 1 do
      local color = CLEAR
      if y <= hem then
        color = y == hem and pick(EDGE, x, y, salt + 1, 1) or pick(INK, u + x, v + y, salt + 2, x % 2 == 0 and 3 or 5)
        if y > 5 and x % 2 == 1 and hash(x, 3, salt) > 0.6 then color = CLEAR end
      end
      -- A flat box's back lies right after its front on the sheet
      skin:drawPixel(u + (back and w or 0) + x, v + y, color)
    end
  end
end
strips(56, 18, 6, 10, 31, false)
strips(56, 30, 6, 12, 41, true)

-- Arms bound at the wrist, over a long dark hand, and legs like drawn wire
box(skin, 0, 36, 2, 13, 2, function(x, y, z, face, px, py)
  if y == 7 or y == 9 then return pick(STEEL, px, py, 51, 8) end
  if y > 10 then return pick(INK, px, py, 52, 6) end
  return pick(INK, px, py, 53, (face == "front" or face == "right") and 5 or 3)
end)
box(skin, 10, 36, 2, 12, 2, function(x, y, z, face, px, py)
  if y == 3 then return pick(EDGE, px, py, 54, 1) end
  if y > 9 then return pick(INK, px, py, 55, 2) end
  return pick(INK, px, py, 56, (face == "front" or face == "right") and 5 or 3)
end)

-- The glaive: a dark shaft bound now and then, a socket, and a blade bright along its edge, which faces forward
box(skin, 100, 0, 1, 26, 1, function(x, y, z, face, px, py)
  if y % 7 == 3 or y == 25 then return pick(STEEL, px, py, 61, 8) end
  return pick(INK, px, py, 62, y % 2 == 0 and 5 or 4)
end)
box(skin, 104, 0, 1, 2, 2, function(x, y, z, face, px, py) return pick(STEEL, px, py, 63, y == 0 and 8 or 6) end)
local function blade(x, y, z, face, px, py)
  if face == "front" or z == 0 then return y == 0 and BONE[4] or BONE[3] end
  if face == "back" or face == "top" or face == "bottom" then return pick(STEEL, px, py, 64, 6) end
  if z == 1 then return pick(STEEL, px, py, 65, 9) end
  return pick(STEEL, px, py, 66, 7)
end
box(skin, 110, 0, 1, 9, 3, blade)
box(skin, 118, 0, 1, 2, 2, blade)
box(skin, 118, 4, 1, 1, 1, blade)

-- The mask: blank, no eyes nor mouth, only the hollows where they would be, a shade darker, and one hair of a crack
local mask, glow = canvas(32, 32), canvas(32, 32)
local FACE = {
  "45566554",
  "55666655",
  "54466445",
  "43355334",
  "54465445",
  "55566555",
  "45566554",
  "45544554",
}
local function bone(x, y, face, px, py, front)
  if face == "back" then return pick(INK, px, py, 71, 3) end
  if face ~= "front" then return pick(BONE, px, py, 72, face == "top" and 4 or 2) end
  return front
end
local function lit(px, py, alpha)
  glow:drawPixel(px, py, pc.rgba(0xC9, 0xBE, 0xDA, alpha))
end
box(mask, 0, 0, 8, 8, 1, function(x, y, z, face, px, py)
  local shade = tonumber(FACE[y + 1]:sub(x + 1, x + 1))
  if face == "front" then lit(px, py, 26 + shade * 11) end
  if face == "front" and x == 5 and y < 2 then return BONE[2] end
  return bone(x, y, face, px, py, BONE[shade])
end)
local function rim(v, w, h, shade)
  box(mask, 0, v, w, h, 1, function(x, y, z, face, px, py)
    if face == "front" then lit(px, py, 26 + shade * 11) end
    return bone(x, y, face, px, py, (x == 0 or x == w - 1) and BONE[shade - 1] or BONE[shade])
  end)
end
rim(10, 6, 1, 5)
rim(12, 6, 2, 4)
rim(15, 3, 1, 4)

app.fs.makeAllDirectories(out .. "/entity/palatine")
skin:saveAs(out .. "/entity/palatine/footman.png")
mask:saveAs(out .. "/entity/palatine/footman_mask.png")
glow:saveAs(out .. "/entity/palatine/footman_mask_glow.png")

-- The egg keeps the Wraith Scarab's shape, its shades ranked onto the ink and its spots turned to the mask's bone
local sprite = app.open(out .. "/item/wraith_scarab_spawn_egg.png")
local src = Image(sprite.width, sprite.height, ColorMode.RGB)
src:drawSprite(sprite, 1)
sprite:close()
local shades, seen = {}, {}
local function light(v) return pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v) end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 and not seen[v] then seen[v] = true shades[#shades + 1] = v end
end
table.sort(shades, function(a, b) return light(a) < light(b) end)
local ramp = { INK[1], INK[2], INK[4], INK[6], EDGE[1], BONE[3], BONE[6] }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[1 + math.floor((i - 1) * (#ramp - 1) / math.max(1, #shades - 1) + 0.5)] end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then px(rank[v]) end
end
src:saveAs(out .. "/item/footman_spawn_egg.png")
