-- What grows on whoever has Unfinished Flesh: one sheet of every stuff their organs are made of, each where
-- OrganShape.Skin says, and the same sheet with only what glows.
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/entity/body" --script .claude/tools/unfinished_flesh_textures.lua
local pc = app.pixelColor
local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end
local function ramp(s)
  local t = {}
  for h in s:gmatch("%x+") do t[#t + 1] = hex(h) end
  return t
end

math.randomseed(91)
local SIZE, CAPS = 64, 3
local RAW = ramp("3a1018 5c1a24 7e2a30 9c423e b45c50")
local HORN = ramp("2a2224 463a36 685a4c 8c7a62 b09a7e d2c0a0")
local EAR = ramp("6c4638 7a5240 8c6048 a0735a b08668")
local EAR_IN = ramp("6a2a34 8c444a a05a58 b46c64")
local CHITIN = ramp("16101e 221a2c 352a44 4c3e60 6a5a80")
local QUILL = ramp("1a141e 2c2230 4a3c46 80705e b09e7e d8c8a6")
local FIN = ramp("4a2e58 6a4476 8c6094 a67cac")
local RAY = ramp("1c1224 302040 44305a 5c4674")
local ACID = ramp("2e4416 56761e 86a82c b4d444 dcf484")
local WHITE = ramp("b8a894 d0c0a8 e6dac4 f2e9d8")
local RED, DARK, DEEP = hex("d8401e"), hex("16060a"), hex("8c2414")
local LIT_RED, LIT_ACID, LIT_PALE = hex("ff5a2c"), hex("b6e84c"), hex("ecffa4")
local BONE = hex("c8b08e")

local sheet, lit = Image(SIZE, SIZE, ColorMode.RGB), Image(SIZE, SIZE, ColorMode.RGB)
sheet:clear(pc.rgba(0, 0, 0, 0))
lit:clear(pc.rgba(0, 0, 0, 0))

local function put(x, y, c) sheet:drawPixel(x, y, c) end
local function shade(t, at, stray)
  local i = math.floor(at * (#t - 1) + 1.5 + (math.random() - 0.5) * (stray or 1.6))
  return t[math.max(1, math.min(#t, i))]
end
local function fill(u, v, w, h, f)
  for y = 0, h - 1 do for x = 0, w - 1 do
    local c = f(x, y)
    if c then put(u + x, v + y, c) end
  end end
end

-- Raw flesh, with a strand running through it here and there
fill(0, 0, 24, 14, function(x, y)
  if (x * 5 + y * 3) % 17 == 0 then return RAW[5] end
  if (x * 7 + y) % 19 == 0 then return RAW[1] end
  return shade(RAW, 0.48, 2)
end)
-- What runs along a chain is drawn tip first, its caps over it
local function along(u, w, h, v, t, tip, root, ring)
  fill(u, v, w, h, function(_, y)
    local at = math.max(0, math.min(1, (y - CAPS) / (h - CAPS - 1)))
    local c = tip + (root - tip) * at
    if ring and y > CAPS and (y - CAPS) % 3 == 0 then c = c - 0.28 end
    return shade(t, c, 1)
  end)
end
along(24, 16, 24, 0, HORN, 1, 0.62, true)
along(40, 12, 17, 0, EAR, 0.4, 0.65)
along(52, 12, 17, 0, EAR_IN, 0.35, 0.75)
along(40, 8, 12, 17, QUILL, 1, -0.5)
-- Chitin, lighter along its upper edges
fill(0, 14, 24, 12, function(_, y) return shade(CHITIN, y < 5 and 0.55 or y == 5 and 0.8 or y > 7 and 0.2 or 0.38, 1.3) end)
-- A fin's skin, its outer edge at the left
fill(48, 17, 16, 17, function(x) return shade(FIN, x == 0 and 0.3 or x < 3 and 0.75 or 0.5, 1.2) end)
fill(0, 36, 18, 10, function(x) return shade(RAY, x == 0 and 1 or 0.45, 1.4) end)

-- The gland, paler to its bottom, veins over its front
local VEINS = { ["1,0"] = 1, ["1,1"] = 1, ["3,0"] = 1, ["3,1"] = 1, ["3,2"] = 1, ["4,0"] = 1, ["0,0"] = 1 }
local function acid(u, v, w, h, d)
  fill(u, v, 2 * (w + d), h + d, function(x, y)
    if y >= d and math.random() < 0.12 then return RAW[3] end
    return shade(ACID, y < d and 0.3 or 0.35 + 0.6 * (y - d) / math.max(1, h), 1.2)
  end)
end
acid(0, 26, 5, 4, 3)
acid(0, 33, 3, 1, 2)
for y = 0, 3 do for x = 0, 4 do
  if VEINS[x .. "," .. y] then put(3 + x, 29 + y, RAW[2 + (x + y) % 2]) end
end end
local BLOBS = { { 0, 2 }, { 1, 2 }, { 1, 3 }, { 2, 1 }, { 2, 2 }, { 2, 3 }, { 4, 2 }, { 4, 3 }, { 0, 3 }, { 3, 3 } }
for i, b in ipairs(BLOBS) do lit:drawPixel(3 + b[1], 29 + b[2], i % 3 == 0 and LIT_PALE or LIT_ACID) end
for _, b in ipairs({ { 0, 31 }, { 1, 32 }, { 2, 31 }, { 8, 32 }, { 9, 31 }, { 10, 32 }, { 1, 30 }, { 9, 30 } }) do lit:drawPixel(b[1], b[2], LIT_ACID) end
for x = 2, 4 do lit:drawPixel(x, 35, LIT_ACID) end

-- Eyes: their whites, what slides over them and what shuts them
fill(16, 26, 12, 4, function(_, y) return shade(WHITE, y < 2 and 0.5 or 0.8, 1) end)
fill(16, 30, 12, 4, function(_, y) return shade(RAW, y == 3 and 0.1 or 0.6, 1) end)
local function iris(u, v, cells)
  local w = #cells
  fill(u, v, 2 * (w + 1), 3, function() return DEEP end)
  for x, c in ipairs(cells) do for y = 1, 2 do
    put(u + x, v + y, c == "r" and RED or DARK)
    if c == "r" then lit:drawPixel(u + x, v + y, LIT_RED) end
  end end
end
iris(28, 26, { "r", "d", "r" })
iris(28, 29, { "r", "d" })
iris(34, 29, { "r" })
put(35, 31, DARK)
lit:drawPixel(35, 31, pc.rgba(0, 0, 0, 0))

-- The nape: a wound's dark lips and the bone that shows in it, on the faces turned back
local function nape(u, v, h, bones)
  fill(u, v, 10, h + 1, function() return shade(RAW, 0.35, 1.6) end)
  for y = 0, h - 1 do for x = 0, 3 do
    local edge = x == 0 or x == 3
    put(u + 6 + x, v + 1 + y, edge and shade(RAW, 0.15, 1) or shade(RAW, 0.75, 1.4))
  end end
  for _, b in ipairs(bones) do put(u + 6 + b[1], v + 1 + b[2], b[3] and RAW[1] or BONE) end
end
nape(18, 36, 2, { { 1, 1 }, { 2, 0, true } })
nape(18, 40, 3, { { 2, 0 }, { 1, 1, true }, { 1, 2 } })

sheet:saveAs(app.params["dir"] .. "/unfinished_flesh.png")
lit:saveAs(app.params["dir"] .. "/unfinished_flesh_lit.png")
