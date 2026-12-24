-- Draws the Handmaiden: entity/palatine/handmaiden.png, a 256x128 skin of drawn-out ink, long hands whose fingers end in thimbles of bone, a ribbed body on
-- cords, and a pale mask with its eyes cast down and its lips sewn; handmaiden_glow.png, the violet of the thread in its lips, along its pins and at its
-- fingertips; and its spawn egg.
-- The boxes follow HandmaidenModel's texOffs; faces are laid out as on a skin: top, bottom, then side, front, side, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/handmaiden_textures.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local W, H = 256, 128

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + (salt or 0) * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

-- The keepers' ramps, dark to light, as verger_textures.lua has them
local INK   = { hex("#0C0910"), hex("#130E19"), hex("#1A1423"), hex("#221A2E"), hex("#2C223B"), hex("#382B4C") }
local EDGE  = { hex("#43325E"), hex("#554078"), hex("#6A5193") }
local BAR   = { hex("#4A4058"), hex("#5E526C"), hex("#756883") }
local BONE  = { hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local RAW   = { hex("#1E1230"), hex("#2B1945"), hex("#3B225E"), hex("#4E2F7A"), hex("#6A44A8") }
local CRACK = hex("#1A1222")
local CLEAR = pc.rgba(0, 0, 0, 0)
local GLOW  = { 0x8A, 0x5C, 0xE0 }
local PALE  = { 0xD6, 0xC2, 0xFF }

local function canvas(w, h)
  local img = Image(w or W, h or H, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end
local skin, glow = canvas(), canvas()

local function pick(ramp, x, y, salt, base)
  local n = hash(x, y, salt)
  local i = base
  if n < 0.2 then i = i - 1 elseif n > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

local function put(img, x, y, color)
  if x >= 0 and y >= 0 and x < W and y < H then img:drawPixel(x, y, color) end
end

local function shine(x, y, alpha, color)
  color = color or GLOW
  put(glow, x, y, pc.rgba(color[1], color[2], color[3], alpha))
end

-- Calls fill(lx, ly, w, h, kind, px, py) on every texel of a box at texOffs (u, v) sized (w, h, d); "side" is the one to its left, "far" to its right
local function box(u, v, w, h, d, fill)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "side" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "far" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        put(skin, f[1] + lx, f[2] + ly, fill(lx, ly, f[3], f[4], f[5], f[1] + lx, f[2] + ly))
      end
    end
  end
end

-- Which row of a box's length a texel lies in: 0 at its top, whichever face
local function down(ly, h, kind) return kind == "top" and 0 or kind == "bottom" and h - 1 or ly end

-- Ink drawn out like wax: long runs down it, paler at their edges, a drop gathered here and there
local function drawn(salt, lx, ly, px, py, base)
  local n = hash(lx, 0, salt)
  local i = base + (n < 0.3 and -1 or n > 0.78 and 1 or 0)
  if n > 0.6 and (ly + math.floor(hash(lx, 1, salt) * 17)) % 17 < 3 then return pick(EDGE, px, py, salt + 1, 1) end
  return pick(INK, px, py, salt + 2, i)
end

-- Its chest: drawn ink over a pale breastbone, the hollows between its ribs raw
box(0, 0, 26, 36, 14, function(lx, ly, w, h, kind, px, py)
  if kind == "front" then
    local off = math.abs(lx - 12.5)
    if off < 1 and ly > 3 and ly < 30 then return pick(BONE, px, py, 11, ly % 5 == 0 and 1 or 3) end
    local row = (ly + math.floor(off / 4)) % 7
    if ly > 5 and ly < 32 and off < 11 then
      if row == 0 then return pick(BAR, px, py, 12, 2) end
      if row >= 3 and row <= 4 then
        if off < 5 then shine(px, py, math.floor(90 - off * 14)) end
        return pick(RAW, px, py, 13, off < 5 and 3 or 2)
      end
    end
    return drawn(14, lx, ly, px, py, 3)
  end
  if kind == "back" or kind == "top" or kind == "bottom" then return drawn(15, lx, ly, px, py, 2) end
  local row = ly % 7
  if ly > 5 and ly < 32 and row == 1 then return pick(BAR, px, py, 16, 1) end
  if ly > 5 and ly < 32 and row == 4 then return RAW[1] end
  return drawn(17, lx, ly, px, py, 3)
end)

-- What of it is still running out of the stone, below
box(80, 72, 16, 20, 10, function(lx, ly, w, h, kind, px, py)
  if kind ~= "top" and kind ~= "bottom" and ly > 8 and hash(lx, 3, 21) * 12 < ly - 8 then return INK[1] end
  return drawn(22, lx, ly, px, py, 3)
end)
box(80, 56, 30, 6, 10, function(lx, ly, w, h, kind, px, py)
  if kind == "front" and ly == 0 then return pick(EDGE, px, py, 23, 2) end
  if kind == "top" and ly % 4 == 1 then return pick(BAR, px, py, 24, 1) end
  return drawn(25, lx, ly, px, py, 4)
end)
box(80, 50, 11, 2, 2, function(lx, ly, w, h, kind, px, py)
  local t = kind == "back" and w - 1 - lx or lx
  if kind == "side" then return BONE[3] end
  return pick(BONE, px, py, 26, t > 7 and 2 or ly == 0 and 4 or 3)
end)
box(134, 72, 3, 3, 28, function(lx, ly, w, h, kind, px, py)
  if (kind == "side" or kind == "far") and ly == 1 and lx % 9 < 6 then return pick(EDGE, px, py, 27, 1) end
  return pick(INK, px, py, 28, 3)
end)

-- The bones of its arms, sinews down them. Drawn out to whatever length they span, so nothing on them is finer than two rows but across
local function arm(salt, u, v, wide, cuffs)
  box(u, v, wide, 60, wide, function(lx, ly, w, h, kind, px, py)
    if kind == "top" or kind == "bottom" then return pick(INK, px, py, salt, 2) end
    if cuffs then
      -- Rings of bone at the wrist, worn thin
      if ly >= 53 and ly <= 56 then return pick(BONE, px, py, salt + 1, ly == 53 and 5 or ly == 56 and 2 or 4) end
      if ly == 50 or ly == 51 then return pick(BONE, px, py, salt + 1, 2) end
    end
    local mid = math.floor(w / 2)
    if lx == mid and ly % 11 < 9 then return pick(EDGE, px, py, salt + 2, ly % 11 < 3 and 2 or 1) end
    if lx == mid - 1 or lx == mid + 1 then return pick(INK, px, py, salt + 3, 5) end
    return drawn(salt + 4, lx + (kind == "far" and 9 or kind == "back" and 17 or 0), ly, px, py, 3)
  end)
end
arm(31, 0, 50, 6, false)
arm(41, 24, 50, 5, true)
box(44, 50, 7, 7, 7, function(lx, ly, w, h, kind, px, py)
  local r = math.max(math.abs(lx - 3), math.abs(ly - 3))
  if r <= 1 then return pick(BAR, px, py, 51, r == 0 and 3 or 2) end
  return pick(INK, px, py, 52, r == 3 and 2 or 4)
end)

-- Its neck, a rope of cords with a ring of bone between
box(44, 64, 7, 11, 7, function(lx, ly, w, h, kind, px, py)
  if kind == "top" or kind == "bottom" then return pick(INK, px, py, 53, 2) end
  if ly == 0 or ly == 1 then return pick(BONE, px, py, 54, ly == 0 and 3 or 1) end
  local twist = (lx + math.floor(ly / 2)) % 3
  return pick(INK, px, py, 55, twist == 0 and 2 or twist == 1 and 5 or 4)
end)

-- Its head behind the mask, bound round in bands
box(80, 0, 12, 15, 12, function(lx, ly, w, h, kind, px, py)
  if kind == "front" then return pick(RAW, px, py, 61, 1) end
  if kind == "bottom" then return pick(INK, px, py, 62, 2) end
  local band = (ly + math.floor(lx / 5)) % 4
  if band == 0 then return pick(INK, px, py, 63, 2) end
  return pick(INK, px, py, 64, band == 1 and 6 or 4)
end)

-- The mask: long and narrow, a smooth high brow, lids cast down over arcs of light, a small mouth sewn shut. Its texels are counted over the whole of it, 14
-- wide and 24 high, from its left top corner
local function edge(y)
  -- How much narrower it is on each side at a row
  return y < 2 and 2 or y < 14 and 0 or y < 18 and 1 or y < 22 and 3 or 5
end
-- Which row each lid's edge lies in, from beside the nose out: bowed down like a sleeper's
local LID = { 11, 12, 12, 11 }
local function mask(x, y, px, py)
  local off = math.floor(math.abs(x - 6.5))
  local near = math.min(x, 13 - x) - edge(y)
  local lid = LID[off - 1]
  if lid then
    if y == lid then
      shine(px, py, 255, PALE)
      return hex("#B79CF0")
    end
    -- The lid, full and a little darker, under a crease
    if y > 8 and y < lid then return pick(BONE, px, py, 72, 4) end
    if y == 8 then return BONE[off == 5 and 3 or 2] end
    if y == lid + 1 then return BONE[3] end
  end
  -- Its brows, thin arcs set high
  if (off >= 2 and off <= 4 and y == 5) or (off == 5 and y == 6) then return BONE[2] end
  -- The nose, one long edge down from the brow
  if off == 0 and y > 6 and y < 15 then return x == 6 and BONE[6] or BONE[4] end
  if off <= 1 and y == 15 then return BONE[2] end
  -- The mouth, and the thread across it
  if y == 18 and off <= 2 then
    if x % 2 == 0 then shine(px, py, 255) return hex("#8A5CE0") end
    return CRACK
  end
  if (y == 17 or y == 19) and off <= 2 and x % 2 == 0 then
    shine(px, py, 200)
    return hex("#6A44A8")
  end
  -- A hairline crack from one eye down its cheek
  if x == 11 and y > 12 and y < 16 or x == 10 and y >= 16 and y < 18 then return BONE[1] end
  local i = 5
  if near == 0 then i = 4 elseif y < 5 and off < 5 then i = 6 elseif y > 19 then i = 4 end
  return pick(BONE, px, py, 74, i)
end
-- In five pieces, each where it lies on the whole of it
for _, piece in ipairs({ { 132, 0, 10, 2, 2, 0 }, { 132, 4, 14, 12, 0, 2 }, { 132, 18, 12, 4, 1, 14 }, { 160, 18, 8, 4, 3, 18 }, { 156, 0, 4, 2, 5, 22 } }) do
  box(piece[1], piece[2], piece[3], piece[4], 2, function(lx, ly, w, h, kind, px, py)
    if kind == "front" then return mask(lx + piece[5], ly + piece[6], px, py) end
    if kind == "back" then return pick(RAW, px, py, 75, 1) end
    return pick(BONE, px, py, 76, kind == "top" and 4 or 2)
  end)
end

-- Its veil, the one face it keeps: threads of ink parting toward its hem
for ly = 0, 33 do
  for lx = 0, 21 do
    local px, py = 198 + lx, ly
    local strand = math.floor(lx / 2)
    local long = 24 + hash(strand, 1, 81) * 10
    local color
    if ly > long or (ly > 14 and lx % 2 == 1 and hash(strand, 2, 81) < 0.5) then color = CLEAR
    elseif ly > long - 3 then color = pick(EDGE, px, py, 82, 1)
    else color = pick(INK, px, py, 83, lx % 2 == 0 and 5 or 3) end
    put(skin, px, py, color)
  end
end

-- The pins in its hair: bone, an eye at the head of each with thread through it. Row 0 is the outer end
box(72, 50, 2, 30, 2, function(lx, ly, w, h, kind, px, py)
  if kind == "top" or ly < 2 then shine(px, py, 255, PALE) return hex("#B79CF0") end
  if ly < 5 then shine(px, py, 230 - ly * 40) return RAW[5] end
  if ly == 5 or ly == 6 then return BONE[6] end
  return pick(BONE, px, py, 84, lx == 0 and 4 or 2)
end)

-- Its hands: long bones paler than the ink between them, the palm raw where the thread has cut it
box(80, 28, 12, 13, 5, function(lx, ly, w, h, kind, px, py)
  if kind == "front" then
    -- The palm
    if ly > 2 and ly < 12 and lx > 0 and lx < 11 and (ly * 2 + lx) % 7 < 1.5 then
      shine(px, py, 120)
      return RAW[4]
    end
    return pick(RAW, px, py, 91, (lx < 1 or lx > 10 or ly < 1) and 1 or 2)
  end
  if kind == "back" then
    -- Its back, a bone running to each finger
    local bone = lx % 3
    if bone == 1 and ly > 1 then return pick(BAR, px, py, 92, ly > 9 and 3 or 2) end
    return pick(INK, px, py, 93, bone == 0 and 3 or 5)
  end
  return pick(INK, px, py, 94, 4)
end)
box(114, 28, 3, 11, 3, function(lx, ly, w, h, kind, px, py)
  if kind == "top" or kind == "bottom" then return BAR[1] end
  if ly >= 9 then return pick(BAR, px, py, 95, 3) end
  if kind == "front" then return pick(RAW, px, py, 96, 1) end
  return pick(INK, px, py, 97, lx == 1 and 6 or 4)
end)
box(126, 28, 2, 12, 2, function(lx, ly, w, h, kind, px, py)
  if kind == "bottom" or ly == 11 then shine(px, py, 170, PALE) return BONE[6] end
  if ly > 5 then return pick(BONE, px, py, 98, ly == 6 and 5 or 4) end
  if kind == "front" then return pick(RAW, px, py, 99, 1) end
  return pick(BAR, px, py, 100, 1)
end)

app.fs.makeAllDirectories(out .. "/entity/palatine")
skin:saveAs(out .. "/entity/palatine/handmaiden.png")
glow:saveAs(out .. "/entity/palatine/handmaiden_glow.png")

-- The egg keeps the Wraith Scarab's shape, its shades ranked onto the ink and raw violet of its hands and its spots turned to the mask's bone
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
local ramp = { INK[1], RAW[1], RAW[2], EDGE[1], EDGE[3], BONE[3], BONE[6] }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[1 + math.floor((i - 1) * (#ramp - 1) / math.max(1, #shades - 1) + 0.5)] end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then px(rank[v]) end
end
src:saveAs(out .. "/item/handmaiden_spawn_egg.png")
