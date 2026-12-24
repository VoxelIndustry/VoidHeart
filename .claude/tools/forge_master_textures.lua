-- Draws the forge master: entity/palatine/forge_master.png and _glow, the 512x256 skin he, his four weapons, his hammer and what he is at work on share;
-- forge_ring.png, the ring a blow of his sends over the floor; forge_bolt.png, a bolt of his repeater; and his spawn egg.
-- The skin's boxes follow ForgeMasterModel's texOffs.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/forge_master_textures.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local W, H = 512, 256

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + (salt or 0) * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

local HIDE    = { hex("#15121A"), hex("#1D1923"), hex("#26212D"), hex("#302A38"), hex("#3B3444"), hex("#494152") }
local LEATHER = { hex("#1A1211"), hex("#261A18"), hex("#332421"), hex("#42302B"), hex("#533E37"), hex("#675046") }
local BONE    = { hex("#4C4456"), hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local CHAR    = { hex("#1B1618"), hex("#2B2426"), hex("#40373A"), hex("#5C5153"), hex("#7E7274"), hex("#A39799") }
local STEEL   = { hex("#111417"), hex("#171B1F"), hex("#1E2328"), hex("#262C32"), hex("#30383F"), hex("#3E4851"), hex("#56626C"), hex("#7D8B95") }
local WEAPON  = { hex("#0B0910"), hex("#120F18"), hex("#1A1622"), hex("#242030"), hex("#322C42"), hex("#48405E"), hex("#6C6288"), hex("#A79CC4") }
local STARRY  = { hex("#08060C"), hex("#0C0912"), hex("#130F1C"), hex("#1B1528"), hex("#271E39") }
local CLEAR   = pc.rgba(0, 0, 0, 0)
local PALE    = { 0xE9, 0xE4, 0xF4 }
local WARP    = { 0xCF, 0xB6, 0xFF }

local function canvas(w, h)
  local img = Image(w or W, h or H, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

local function pick(ramp, x, y, salt, base)
  local n = hash(x, y, salt)
  local i = math.floor(base + 0.5)
  if n < 0.2 then i = i - 1 elseif n > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

local dir = out .. "/entity/palatine/"
app.fs.makeAllDirectories(out .. "/entity/palatine")

local skin, glow = canvas(), canvas()
local function put(img, x, y, color)
  if x >= 0 and y >= 0 and x < W and y < H then img:drawPixel(x, y, color) end
end
local function shine(x, y, alpha, color)
  color = color or PALE
  put(glow, x, y, pc.rgba(color[1], color[2], color[3], math.max(0, math.min(255, math.floor(alpha)))))
end

-- Calls fill(x, y, z, face, px, py) on every texel of a box at texOffs (u, v) sized (w, h, d), counted from its low corner, y downward
local function box(u, v, w, h, d, fill)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "right" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "left" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        local name = f[5]
        local x, y, z
        if name == "top" or name == "bottom" then x, y, z = lx, name == "top" and 0 or h - 1, d - 1 - ly
        elseif name == "right" then x, y, z = 0, ly, d - 1 - lx
        elseif name == "left" then x, y, z = w - 1, ly, lx
        elseif name == "front" then x, y, z = lx, ly, 0
        else x, y, z = w - 1 - lx, ly, d - 1 end
        put(skin, f[1] + lx, f[2] + ly, fill(x, y, z, name, f[1] + lx, f[2] + ly))
      end
    end
  end
end

-- What several boxes of other sizes share: every texel of a stretch of the sheet, so that none falls on a hole in it
local function sheet(u, v, w, h, fill)
  for y = 0, h - 1 do
    for x = 0, w - 1 do put(skin, u + x, v + y, fill(x, y, u + x, v + y)) end
  end
end

-- How much lighter a texel of an upright face is for its height: its top row lit, its bottom one dark, and the box's own top and bottom
local function lit(y, h, face)
  if face == "top" then return 1 elseif face == "bottom" then return -1.4 end
  if y == 0 then return 1 elseif y >= h - 1 then return -1 end
  return 0
end

-- Hide bound in strips: each a few rows wide and drawn aslant, its lower edge in shade, the hide showing where one ends
local function bound(x, y, z, h, face, px, py, salt)
  local along = (face == "left" or face == "right") and z or x
  local strip = y + math.floor((along + salt) / 4) % 3
  local row = math.floor(strip / 4)
  local bare = hash(row, math.floor((px + salt) / 9), salt) > 0.72
  if bare then return pick(HIDE, px, py, salt + 1, 2 + lit(y, h, face)) end
  local base = 4 + lit(y, h, face)
  if strip % 4 == 3 then base = base - 2 elseif strip % 4 == 0 then base = base + 1 end
  return pick(HIDE, px, py, salt + 2, base)
end

local function leather(x, y, w, h, px, py, salt)
  local base = 3.4
  -- Scorched toward its foot and in a few splashes, stitched along its edges
  if y > h * 0.62 then base = base - (y - h * 0.62) / (h * 0.38) * 2 end
  if hash(math.floor(x / 3), math.floor(y / 3), salt) > 0.86 then base = base - 1.3 end
  if x == 1 or x == w - 2 then return y % 3 == 0 and LEATHER[6] or pick(LEATHER, px, py, salt, base - 1) end
  if x == 0 or x == w - 1 then base = base - 1 end
  if hash(x, 1, salt + 3) > 0.8 and hash(x, math.floor(y / 7), salt + 4) > 0.5 then base = base + 1 end
  return pick(LEATHER, px, py, salt + 1, base)
end

local function steel(x, y, h, face, px, py, salt)
  local base = 4 + lit(y, h, face)
  if hash(math.floor(px / 2), py, salt) > 0.9 then base = base + 1.6 end
  if hash(math.floor(px / 3), math.floor(py / 2), salt + 1) > 0.88 then base = base - 1.5 end
  return pick(STEEL, px, py, salt + 2, base)
end

-- His body

box(0, 0, 26, 30, 18, function(x, y, z, face, px, py)
  -- Straps over his back that hold the apron on
  if face == "back" and (math.abs(x - 13 - (y - 14) * 0.7) < 1.6 or math.abs(x - 13 + (y - 14) * 0.7) < 1.6) then return pick(LEATHER, px, py, 3, 4) end
  return bound(x, y, z, 30, face, px, py, 11)
end)
box(88, 0, 24, 14, 12, function(x, y, z, face, px, py) return bound(x, y, z, 14, face, px, py, 23) end)
box(242, 0, 20, 12, 14, function(x, y, z, face, px, py)
  if y < 4 and face ~= "bottom" then
    if (px + 1) % 6 < 2 and y > 0 and y < 3 then return pick(STEEL, px, py, 5, 7) end
    return pick(LEATHER, px, py, 6, y == 0 and 5 or y == 3 and 2 or 3)
  end
  return bound(x, y, z, 12, face, px, py, 31)
end)
box(310, 0, 18, 28, 1, function(x, y, z, face, px, py) return leather(x, y, 18, 54, px, py, 41) end)
box(348, 0, 18, 26, 1, function(x, y, z, face, px, py) return leather(x, y + 28, 18, 54, px, py, 41) end)
box(386, 0, 20, 24, 1, function(x, y, z, face, px, py) return leather(x, y + 20, 20, 44, px, py, 47) end)
box(392, 50, 8, 10, 8, function(x, y, z, face, px, py) return bound(x, y, z, 10, face, px, py, 53) end)
box(160, 0, 12, 14, 12, function(x, y, z, face, px, py)
  -- The mask's strap round it
  if y >= 5 and y <= 7 and face ~= "top" and face ~= "bottom" then return pick(LEATHER, px, py, 57, y == 5 and 5 or 3) end
  return pick(HIDE, px, py, 58, 2 + lit(y, 14, face))
end)

-- A smith's mask: a plate bent over his face, one slit across it, and the marks of what has flown at it
box(208, 0, 14, 18, 3, function(x, y, z, face, px, py)
  local mid = math.abs(x - 6.5)
  local base = 6 - mid * 0.45 + lit(y, 18, face)
  if face == "back" then return pick(HIDE, px, py, 61, 1) end
  if face == "front" then
    if y == 7 or y == 8 then
      if mid < 5 then
        shine(px, py, y == 7 and 255 or 210)
        if y == 8 then shine(px, py + 1, mid < 4 and 60 or 0) end
        return hex("#F4F0FA")
      end
      base = base - 2
    elseif y == 6 then base = base + 1 elseif y == 9 then base = base - 2 end
    -- A ridge down from the slit, breathing slits to either side of it, rivets at its corners
    if y > 9 and mid < 1 then base = base + 1.2 elseif y > 9 and mid < 2 then base = base - 0.8 end
    if y > 10 and y < 15 and (mid == 2.5 or mid == 4.5) then return HIDE[y == 14 and 2 or 1] end
    if (y == 1 or y == 16) and mid > 4.6 and mid < 5.6 then return BONE[2] end
    if hash(math.floor(x / 2), math.floor(y / 2), 63) > 0.86 then base = base - 1.6 end
  end
  return pick(BONE, px, py, 64, base)
end)

box(428, 0, 7, 20, 7, function(x, y, z, face, px, py)
  if face ~= "top" and face ~= "bottom" and y % 9 == 5 then return pick(STEEL, px, py, 71, 7) end
  return steel(x, y, 20, face, px, py, 72)
end)
box(456, 0, 9, 4, 9, function(x, y, z, face, px, py)
  if face == "top" then
    local off = math.max(math.abs(x - 4), math.abs(z - 4))
    if off < 3 then
      shine(px, py, off == 2 and 200 or 60, off == 2 and PALE or WARP)
      return HIDE[1]
    end
    return pick(STEEL, px, py, 73, 6)
  end
  return steel(x, y, 4, face, px, py, 74)
end)
box(456, 14, 12, 8, 12, function(x, y, z, face, px, py)
  if face ~= "top" and face ~= "bottom" and y >= 6 then return pick(STEEL, px, py, 76, y == 6 and 7 or 4) end
  if (face == "top" and (x == 2 or x == 9) and (z == 2 or z == 9)) then return STEEL[8] end
  return steel(x, y, 8, face, px, py, 77)
end)

-- His arms and legs

box(0, 50, 10, 30, 10, function(x, y, z, face, px, py) return bound(x, y, z, 30, face, px, py, 81) end)
box(40, 50, 9, 29, 9, function(x, y, z, face, px, py)
  -- Burnt toward the hand, and lit by old sparks
  if hash(px, py, 84) > 0.985 then shine(px, py, 120, PALE) return BONE[4] end
  return bound(x, y, z, 29, face, px, py, 83)
end)
box(76, 50, 11, 9, 11, function(x, y, z, face, px, py)
  if face ~= "top" and face ~= "bottom" and (y == 1 or y == 7) then return px % 4 == 0 and STEEL[8] or pick(STEEL, px, py, 85, 5) end
  return leather(x + 2, y, 30, 12, px, py, 86)
end)
box(76, 72, 8, 8, 9, function(x, y, z, face, px, py) return pick(HIDE, px, py, 87, 3 + lit(y, 8, face)) end)
box(112, 72, 2, 7, 3, function(x, y, z, face, px, py) return pick(HIDE, px, py, 88, y > 4 and 5 or 3) end)
box(122, 50, 10, 22, 10, function(x, y, z, face, px, py) return leather(x + 2, y, 30, 40, px, py, 91) end)
box(162, 50, 8, 21, 9, function(x, y, z, face, px, py) return bound(x, y, z, 21, face, px, py, 93) end)
box(196, 50, 10, 5, 16, function(x, y, z, face, px, py)
  if z < 5 then return steel(x, y, 5, face, px, py, 95) end
  return pick(LEATHER, px, py, 96, 3 + lit(y, 5, face))
end)

local function burnt(h)
  return function(x, y, z, face, px, py)
    local t = y / h
    if hash(math.floor(px / 2), math.floor(py / 3), 101) > 0.78 then return pick(CHAR, px, py, 102, 1) end
    return pick(CHAR, px, py, 103, 3 + t + lit(y, h, face))
  end
end
box(250, 50, 4, 24, 4, burnt(24))
box(268, 50, 3, 24, 3, burnt(24))
box(282, 50, 5, 5, 2, function(x, y, z, face, px, py) return (x == 1 or x == 3) and y > 1 and CHAR[1] or pick(CHAR, px, py, 104, 5) end)
box(298, 50, 1, 8, 1, function(x, y, z, face, px, py) return pick(CHAR, px, py, 105, y > 5 and 2 or 5) end)

-- What he is at work on: black through and through, stars far inside it
local function starry(px, py)
  local n = hash(px, py, 111)
  if n > 0.975 then shine(px, py, 230) return BONE[7] end
  if n > 0.945 then shine(px, py, 110, WARP) return hex("#8F82B4") end
  return pick(STARRY, px, py, 112, 2)
end
box(310, 50, 7, 30, 7, function(x, y, z, face, px, py)
  -- Bound in bands of living metal where it is finished
  if face ~= "top" and face ~= "bottom" and (y < 2 or y == 14 or y == 15) then return pick(STEEL, px, py, 113, y % 2 == 0 and 7 or 5) end
  return starry(px, py)
end)
box(340, 50, 10, 9, 8, function(x, y, z, face, px, py) return starry(px, py) end)
box(378, 50, 2, 12, 3, function(x, y, z, face, px, py)
  if y > 8 then return pick(BONE, px, py, 114, 5) end
  return starry(px, py)
end)

-- His hammer: a block of the anvil's own steel, its faces beaten bright, a rune in either side

local RUNE = { "..#..", ".#.#.", "#...#", ".#.#.", "..#..", "..#..", ".###.", "..#.." }
box(428, 50, 10, 20, 12, function(x, y, z, face, px, py)
  if face == "bottom" then return pick(STEEL, px, py, 121, 7) end
  if (face == "left" or face == "right") and y >= 6 and y < 14 and z >= 3 and z < 8 and RUNE[y - 5]:sub(z - 2, z - 2) == "#" then
    shine(px, py, 210)
    return BONE[6]
  end
  return steel(x, y, 20, face, px, py, 122)
end)
box(428, 84, 11, 3, 13, function(x, y, z, face, px, py) return pick(WEAPON, px, py, 123, 5 + lit(y, 3, face)) end)

-- His weapons' metal

local function dark(px, py, salt, base)
  if hash(math.floor(px / 5), py, salt) > 0.93 then base = base + 1.5 end
  return pick(WEAPON, px, py, salt + 1, base)
end
-- Hafts: cord wound over black wood
sheet(0, 102, 126, 63, function(x, y, px, py)
  local wound = (px + py) % 7
  if hash(math.floor(px / 21), 3, 131) > 0.55 then return pick(LEATHER, px, py, 132, wound == 0 and 1 or wound == 1 and 5 or 3) end
  return dark(px, py, 133, y == 60 and 5 or 3)
end)
sheet(126, 102, 124, 64, function(x, y, px, py) return dark(px, py, 135, y % 4 == 0 and 7 or y % 4 == 3 and 3 or 5) end)
sheet(250, 102, 74, 11, function(x, y, px, py) return dark(px, py, 137, y < 2 and 8 or y == 2 and 6 or 3.4) end)
sheet(250, 114, 78, 32, function(x, y, px, py)
  local edge = x % 9
  return dark(px, py, 139, (edge == 6 or edge == 5) and 7 or 4)
end)
sheet(250, 148, 68, 9, function(x, y, px, py) return dark(px, py, 141, y < 5 and 5 or 4) end)
box(330, 102, 6, 8, 44, function(x, y, z, face, px, py)
  if (face == "left" or face == "right") and y == 3 then return pick(WEAPON, px, py, 143, 7) end
  if z % 11 == 4 then return pick(STEEL, px, py, 144, 6) end
  return dark(px, py, 145, 3 + lit(y, 8, face))
end)
box(432, 102, 8, 10, 16, function(x, y, z, face, px, py)
  -- The ends of the bolts waiting in it
  if (face == "left" or face == "right") and z % 4 == 1 and y > 1 and y < 8 then shine(px, py, 90, WARP) return WEAPON[8] end
  return dark(px, py, 147, 4 + lit(y, 10, face))
end)
sheet(432, 130, 30, 24, function(x, y, px, py) return dark(px, py, 149, 6) end)
sheet(462, 130, 34, 17, function(x, y, px, py) return pick(STEEL, px, py, 151, y % 5 == 0 and 7 or 5) end)

-- What came back from the anvil: edges alight

local function alight(u, v, w, h)
  sheet(u, v, w, h, function(x, y, px, py)
    shine(px, py, hash(math.floor(px / 3), py, 161) > 0.3 and 255 or 190, hash(math.floor(px / 4), 1, 162) > 0.4 and WARP or PALE)
    return hex("#D9C8FF")
  end)
end
alight(0, 168, 122, 62)
alight(126, 168, 58, 3)
sheet(126, 172, 16, 8, function(x, y, px, py)
  shine(px, py, 255, (x + y) % 3 == 0 and PALE or WARP)
  return hex("#E9E4F4")
end)

skin:saveAs(dir .. "forge_master.png")
glow:saveAs(dir .. "forge_master_glow.png")

-- The ring a blow sends out: black fire's pale edge, standing up off a band on the floor

local ring = canvas(48, 40)
for x = 0, 47 do
  -- Tongues as tall as smooth noise says, wrapping at the sheet's sides
  local tall = 0
  for n, wide in ipairs({ 12, 6, 3 }) do
    local at = x / wide
    local i, t = math.floor(at), at % 1
    t = t * t * (3 - 2 * t)
    tall = tall + (hash(i % (48 // wide), n, 171) * (1 - t) + hash((i + 1) % (48 // wide), n, 171) * t) * (n == 1 and 0.5 or 0.28)
  end
  for y = 0, 23 do
    local up = (23 - y) / 24
    if up < tall then
      local a = up > tall - 0.12 and 0.95 or 0.42 * (1 - up)
      if up < 0.09 then a = 1 end
      ring:drawPixel(x, y, pc.rgba(255, 255, 255, math.floor(math.floor(a * 7 + 0.5) / 7 * 255)))
    end
  end
  for y = 24, 39 do
    local t = (y - 24) / 15
    local a = math.floor((t ^ 2 * 0.9 + 0.1 * hash(math.floor(x / 2), y, 172)) * (t > 0.95 and 0.6 or 1) * 6 + 0.5) / 6
    if a > 0 then ring:drawPixel(x, y, pc.rgba(255, 255, 255, math.floor(a * 255))) end
  end
end
ring:saveAs(dir .. "forge_ring.png")

local bolt = canvas(32, 8)
for x = 0, 31 do
  for y = 0, 7 do
    local mid = math.abs(y - 3.5)
    local v
    -- Its head first, then its shaft and a pair of vanes
    if x < 7 then if mid < (x + 1) * 0.5 then v = pick(WEAPON, x, y, 181, mid > x * 0.5 - 0.6 and 8 or 5) end
    elseif x < 25 then if mid < 1 then v = pick(WEAPON, x, y, 182, 4) end
    elseif mid < 1 or (mid > 1.4 and mid < 1.5 + (x - 24) * 0.45) then v = pick(WEAPON, x, y, 183, mid < 1 and 4 or 7) end
    if v then bolt:drawPixel(x, y, v) end
  end
end
bolt:saveAs(dir .. "forge_bolt.png")

-- The spawn egg, in his apron's leather with the mask's slit

local sprite = app.open(out .. "/item/footman_spawn_egg.png")
local egg = Image(sprite.width, sprite.height, ColorMode.RGB)
egg:drawSprite(sprite, 1)
sprite:close()
for px in egg:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then
    local light = (pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v)) / 765
    local slit = (px.y == 7 and px.x > 4 and px.x < 11)
    px(slit and hex("#F4F0FA") or LEATHER[math.max(1, math.min(6, math.floor(light * 7) + 1))])
  end
end
egg:saveAs(out .. "/item/forge_master_spawn_egg.png")
