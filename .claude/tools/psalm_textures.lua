-- Decay drawn over a player skin, in the 64x64 skin layout, on base-layer faces only.
-- Params: out=path.png, slim=true|false
local slim = app.params["slim"] == "true"
local img = Image(64, 64, ColorMode.RGB)
local pc = app.pixelColor
img:clear(pc.rgba(0, 0, 0, 0))

local function hex(h, a)
  local r = tonumber(h:sub(1, 2), 16)
  local g = tonumber(h:sub(3, 4), 16)
  local b = tonumber(h:sub(5, 6), 16)
  return pc.rgba(r, g, b, a or 255)
end

local VOID   = hex("1F0D0F")
local WOUND  = hex("2E1215")
local DARK   = hex("4A1C1D")
local FLESH  = hex("72302B")
local RAW    = hex("93473C")
local BONE   = hex("D3CAAE")
local BONE_S = hex("A59C83")
local BONE_D = hex("7B735F")
local ROT_D  = hex("3B4733")
local ROT    = hex("536048")
local ROT_L  = hex("68775A")
local BLOOD  = hex("3A1518")

local function px(x, y, c) img:drawPixel(x, y, c) end

local seed = 7
local function rnd()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end

-- A wound patch: ragged edge of flesh around a dark hollow, given as rows of {x0, x1}
local function wound(rows, y0)
  for i, r in ipairs(rows) do
    local y = y0 + i - 1
    for x = r[1], r[2] do px(x, y, WOUND) end
  end
  -- edges
  for i, r in ipairs(rows) do
    local y = y0 + i - 1
    px(r[1] - 1, y, rnd() < 0.5 and FLESH or DARK)
    px(r[2] + 1, y, rnd() < 0.5 and FLESH or RAW)
  end
  local first, last = rows[1], rows[#rows]
  for x = first[1], first[2] do px(x, y0 - 1, rnd() < 0.6 and FLESH or RAW) end
  for x = last[1], last[2] do px(x, y0 + #rows, rnd() < 0.6 and DARK or FLESH) end
end

local function speck(x0, y0, x1, y1, count, colors)
  for _ = 1, count do
    local x = x0 + math.floor(rnd() * (x1 - x0 + 1))
    local y = y0 + math.floor(rnd() * (y1 - y0 + 1))
    px(x, y, colors[1 + math.floor(rnd() * #colors)])
  end
end

-- Body front 20..27 x 20..31: the chest torn open on the ribs
wound({{22, 25}, {21, 26}, {21, 26}, {21, 26}, {21, 26}, {22, 26}, {22, 25}, {23, 25}}, 21)
for _, y in ipairs({22, 24, 26}) do
  px(21, y, BONE_S) px(22, y, BONE) px(25, y, BONE) px(26, y, BONE_S)
  px(21, y + 1, VOID) px(22, y + 1, VOID) px(25, y + 1, VOID) px(26, y + 1, VOID)
end
-- Sternum
for y = 21, 27 do px(23, y, y % 2 == 0 and BONE_S or BONE) px(24, y, y % 2 == 0 and BONE or BONE_S) end
px(23, 28, VOID) px(24, 28, VOID)
speck(20, 29, 27, 31, 5, {BLOOD, DARK, ROT})

-- Body back 32..39 x 20..31: the spine through torn flesh
wound({{35, 36}, {34, 37}, {34, 37}, {34, 37}, {35, 37}, {35, 36}, {35, 36}}, 22)
for y = 22, 28 do
  px(35, y, y % 2 == 0 and BONE or BONE_S)
  px(36, y, y % 2 == 0 and BONE_S or BONE_D)
end
speck(32, 20, 39, 31, 7, {ROT, ROT_D, BLOOD})

-- Body sides
speck(16, 22, 19, 30, 3, {ROT, ROT_L, DARK})
speck(28, 22, 31, 30, 3, {ROT, ROT_D, BLOOD})

-- Head front 8..15 x 8..15: sunken eyes and a torn cheek showing the teeth
px(9, 13, WOUND) px(14, 13, WOUND) px(10, 13, DARK)
px(9, 11, ROT_D) px(14, 11, ROT_D)
px(12, 14, VOID) px(13, 14, BONE) px(14, 14, BONE_S) px(15, 14, BONE)
px(12, 15, FLESH) px(13, 15, WOUND) px(14, 15, BONE_D) px(15, 15, WOUND)
px(13, 13, RAW) px(15, 13, FLESH)
px(9, 9, ROT) px(10, 9, ROT_L) px(9, 10, ROT_D)
-- Head sides, top and back
speck(0, 8, 7, 15, 4, {ROT, ROT_D, DARK})
speck(16, 8, 23, 15, 4, {ROT, ROT_L, BLOOD})
speck(8, 0, 15, 7, 5, {ROT, ROT_D, ROT_L})
wound({{27, 28}, {26, 28}}, 10)
px(27, 10, BONE_S) px(27, 11, BONE)
speck(24, 8, 31, 15, 4, {ROT, ROT_D})

-- Arms: x of top, bottom, right side, front, left side, back faces, and their widths
local w = slim and 3 or 4
local function arm(right, front, left, back, y0, bare)
  -- Forearm torn to the bone on the front and outer side
  local fy = y0 + 6
  for y = fy, fy + 3 do
    px(front, y, (y == fy) and FLESH or WOUND)
    px(front + 1, y, (y % 2 == 0) and BONE or BONE_S)
    if w == 4 then px(front + 2, y, (y == fy + 3) and FLESH or WOUND) end
  end
  px(front + w - 1, fy - 1, RAW)
  for y = fy + 1, fy + 2 do px(bare, y, (y % 2 == 0) and BONE_S or WOUND) px(bare + 1, y, FLESH) end
  speck(right, y0, right + 3, y0 + 11, 3, {ROT, ROT_D, BLOOD})
  speck(back, y0, back + w - 1, y0 + 11, 3, {ROT, ROT_L, DARK})
  speck(front, y0, front + w - 1, y0 + 4, 2, {ROT, ROT_D})
end
-- Right arm, upper half of the sheet
arm(40, 44, 44 + w, 44 + w + 4, 20, 40)
-- Left arm, lower half
arm(32, 36, 36 + w, 36 + w + 4, 52, 36 + w)

-- Right leg 0..15 x 20..31: torn trousers over a raw knee
wound({{5, 6}, {4, 6}}, 23)
speck(0, 20, 15, 31, 5, {ROT, ROT_D, BLOOD})
-- Left leg 16..31 x 52..63: the shin to the bone
wound({{21, 22}, {20, 22}, {20, 22}, {21, 22}}, 57)
for y = 57, 60 do px(21, y, (y % 2 == 0) and BONE or BONE_S) end
speck(16, 52, 31, 63, 5, {ROT, ROT_L, DARK})

img:saveAs(app.params["out"])
