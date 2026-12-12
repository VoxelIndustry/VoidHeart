-- Draws the Armored Convoy's texture and its headlamp's glow layer.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Each box of ArmoredConvoyModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- Its plate is the Underway's steel gone to rust and soot, split at its seams with flesh showing; its limbs and growths are flesh, its teeth bone.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 256, 128

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end

local img = Image(W, H, ColorMode.RGB)
local lamp = Image(W, H, ColorMode.RGB)

local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local v = img:getPixel(x, y) return { pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v) } end

local STEEL = { 62, 62, 72 }
local STEEL_DARK = { 40, 40, 50 }
local SEAM = { 28, 28, 36 }
local RIVET = { 92, 90, 98 }
local RUST = { 112, 66, 44 }
local RUST_DARK = { 74, 42, 32 }
local SOOT = { 26, 24, 28 }
local IRON = { 46, 44, 50 }
local IRON_BRIGHT = { 120, 118, 124 }
local FLESH = { 84, 36, 45 }
local FLESH_MID = { 107, 48, 56 }
local FLESH_LIGHT = { 154, 90, 98 }
local FLESH_DARK = { 42, 18, 24 }
local VEIN = { 58, 26, 66 }
local VOID = { 91, 34, 168 }
local BONE = { 214, 202, 168 }
local BONE_DARK = { 150, 136, 104 }
local GLASS = { 48, 36, 18 }
local LIGHT = { 255, 236, 186 }
local LIGHT_RIM = { 255, 196, 96 }

-- Plate: grain, rust creeping in patches from the seams, soot toward the top, rivet rows along its edges and seams every so often
local function steel(x0, y0, w, h, seed, opts)
  opts = opts or {}
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local lx, ly = x - x0, y - y0
      local c = shade(STEEL, (hash(x, y, seed) - 0.5) * 10)
      if hash(x // 3, y // 2, seed + 7) < 0.22 then c = mix(c, RUST, 0.35 + hash(x, y, seed + 8) * 0.4) end
      if hash(x, y // 2, seed + 9) < 0.1 then c = mix(c, RUST_DARK, 0.6) end
      if h > 3 and hash(x // 2, y, seed + 10) < 0.35 * (1 - ly / h) then c = mix(c, SOOT, 0.4) end
      local seamX = opts.seams and w > 10 and (lx % 10 == 9)
      if seamX then c = SEAM end
      if h > 4 and w > 4 and (ly == 1 or ly == h - 2) and lx % 3 == 1 then c = RIVET end
      if seamX == false and opts.seams and w > 10 and (lx % 10 == 8 or lx % 10 == 0) and ly % 3 == 1 then c = RIVET end
      put(x, y, c)
    end
  end
end

local function flesh(x0, y0, w, h, seed)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local n = hash(x, y, seed)
      local c = n < 0.35 and FLESH or (n < 0.65 and FLESH_MID or shade(FLESH, -8))
      if hash(x // 2, y // 2, seed + 3) < 0.12 then c = FLESH_DARK end
      if hash(x, y, seed + 4) < 0.05 then c = FLESH_LIGHT end
      -- Veins winding along it
      local vein = math.abs(math.sin((x + seed) * 0.7 + y * 0.31) + math.sin(y * 0.53 - x * 0.2)) < 0.12
      if vein then c = VEIN end
      if hash(x, y, seed + 5) < 0.012 then c = VOID end
      put(x, y, c)
    end
  end
end

local function iron(x0, y0, w, h, seed, polished)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local c = shade(IRON, (hash(x, y, seed) - 0.5) * 12)
      if polished and (x - x0) == math.floor(w / 2) then c = shade(IRON_BRIGHT, (hash(x, y, seed + 1) - 0.5) * 16) end
      if hash(x // 2, y // 3, seed + 2) < 0.15 then c = mix(c, RUST_DARK, 0.5) end
      put(x, y, c)
    end
  end
end

local function bone(x0, y0, w, h, seed)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local c = shade(BONE, (hash(x, y, seed) - 0.5) * 18)
      if (x - x0) == 0 or (x - x0) == w - 1 then c = BONE_DARK end
      put(x, y, c)
    end
  end
end

local PAINT = { steel = steel, flesh = flesh, iron = iron, bone = bone,
  polished = function(x, y, w, h, seed) iron(x, y, w, h, seed, true) end,
  seamed = function(x, y, w, h, seed) steel(x, y, w, h, seed, { seams = true }) end }

-- Lights a side face's top row and darkens its bottom one
local function edges(x0, y0, w, h)
  if h < 3 then return end
  for x = x0, x0 + w - 1 do
    put(x, y0, shade(get(x, y0), 12))
    put(x, y0 + h - 1, shade(get(x, y0 + h - 1), -14))
  end
end

local function box(u, v, w, h, d, material, seed)
  local paint = PAINT[material]
  paint(u + d, v, w, d, seed)
  paint(u + d + w, v, w, d, seed + 1)
  local x = u
  for i, fw in ipairs({ d, w, d, w }) do
    paint(x, v + d, fw, h, seed + 2 + i)
    edges(x, v + d, fw, h)
    x = x + fw
  end
  -- Undersides in shadow
  for y = v, v + d - 1 do
    for xx = u + d + w, u + d + 2 * w - 1 do put(xx, y, shade(get(xx, y), -12)) end
  end
end

-- A split in a plate with flesh pressing through it
local function tear(x0, y0, length, seed, upright)
  for i = 0, length - 1 do
    local wobble = math.floor(math.sin(i * 0.9 + seed) * 1.2 + 0.5)
    local x, y = x0 + (upright and wobble or i), y0 + (upright and i or wobble)
    put(x, y, FLESH_DARK)
    if hash(i, seed, 3) < 0.6 then put(x + (upright and 1 or 0), y + (upright and 0 or 1), FLESH_MID) end
    if hash(i, seed, 4) < 0.3 then put(x - (upright and 1 or 0), y - (upright and 0 or 1), FLESH_LIGHT) end
  end
end

-- An armoured car's firing slit
local function slit(x0, y0, w)
  for x = x0, x0 + w - 1 do
    put(x, y0, SOOT)
    put(x, y0 + 1, { 12, 10, 14 })
    put(x, y0 - 1, shade(get(x, y0 - 1), 14))
  end
end

-- Boxes of ArmoredConvoyModel: u, v, width, height, depth, material
local boxes = {
  { 0, 0, 26, 3, 32, "steel" },       -- roof
  { 116, 0, 24, 16, 30, "seamed" },   -- hull
  { 224, 0, 1, 4, 1, "bone" },        -- claw
  { 230, 0, 2, 4, 2, "bone" },        -- tooth
  { 240, 0, 4, 4, 3, "iron" },        -- coupler
  { 224, 8, 2, 8, 2, "polished" },    -- piston rod
  { 234, 8, 4, 10, 4, "iron" },       -- piston cylinder
  { 224, 23, 5, 2, 5, "iron" },       -- piston foot
  { 244, 23, 3, 16, 3, "flesh" },     -- limb forearm
  { 0, 36, 20, 16, 16, "seamed" },    -- boiler
  { 76, 36, 6, 6, 4, "iron" },        -- headlamp
  { 96, 36, 4, 9, 4, "iron" },        -- stack
  { 76, 50, 8, 3, 3, "flesh" },       -- brow over the lamp
  { 204, 52, 14, 2, 2, "iron" },      -- door rim, across
  { 224, 30, 2, 11, 2, "iron" },      -- door rim, upright
  { 116, 46, 18, 4, 26, "iron" },     -- frame
  { 204, 46, 10, 3, 3, "flesh" },     -- limb upper
  { 0, 70, 24, 20, 14, "seamed" },    -- cab
  { 76, 77, 22, 18, 4, "steel" },     -- smokebox
  { 128, 77, 1, 10, 12, "steel" },    -- torn plate
  { 154, 77, 12, 1, 10, "steel" },    -- peeled plate
  { 200, 77, 4, 8, 12, "flesh" },     -- flesh on the side
  { 0, 105, 22, 6, 5, "iron" },       -- cowcatcher jaw
  { 54, 105, 12, 4, 10, "flesh" },    -- flesh on the roof
  { 98, 105, 3, 6, 8, "flesh" },      -- flesh in the seam
  { 120, 105, 5, 9, 12, "flesh" },    -- flesh on the boiler
  { 154, 105, 8, 4, 8, "flesh" },     -- flesh on the cab
}
for i, b in ipairs(boxes) do box(b[1], b[2], b[3], b[4], b[5], b[6], i * 17) end

-- The hull's sides: two firing slits each and splits with flesh behind; its right side under the torn plate is opened wide
local hullRight, hullFront, hullLeft = { 116, 30 }, { 146, 30 }, { 170, 30 }
for _, side in ipairs({ { 116, 30, 30 }, { 170, 30, 30 } }) do
  slit(side[1] + 5, side[2] + 5, 6)
  slit(side[1] + 19, side[2] + 5, 6)
  tear(side[1] + 3, side[2] + 10, 9, side[1], false)
  tear(side[1] + 22, side[2] + 8, 6, side[1] + 1, true)
end
for y = 34, 43 do for x = 122, 134 do if hash(x, y, 5) < 0.7 then put(x, y, mix(FLESH_MID, FLESH_DARK, hash(x, y, 6) * 0.6)) end end end
-- The cab's windows, blind with soot, and the boiler's splits
slit(14 + 3, 70 + 14 + 4, 8)
slit(14 + 13, 70 + 14 + 4, 8)
tear(0 + 16 + 3, 36 + 16 + 6, 12, 41, false)
tear(0 + 52 + 4, 36 + 16 + 4, 10, 43, false)

-- The smokebox's front: its door torn off, the socket behind the rim raw flesh round the lamp, wet at the rim and dark in its depths,
-- veins running out from it, and flesh welling out of the rim's break at the lower right
local fx, fy, fw, fh = 76 + 4, 77 + 4, 22, 18
for y = fy, fy + fh - 1 do
  for x = fx, fx + fw - 1 do
    local lx, ly = x - fx, y - fy
    put(x, y, mix(get(x, y), SOOT, 0.25))
    if lx >= 6 and lx <= 15 and ly >= 3 and ly <= 12 then
      local dx, dy = (lx - 10.5) / 5, (ly - 7.5) / 5
      local r = math.max(math.abs(dx), math.abs(dy))
      local c = r > 0.8 and FLESH_MID or (r > 0.6 and FLESH or FLESH_DARK)
      if hash(x, y, 51) < 0.12 then c = FLESH_LIGHT end
      if math.abs(math.sin(math.atan(dy, dx) * 4)) < 0.15 and r > 0.55 then c = VEIN end
      put(x, y, c)
    end
  end
end
tear(fx + 16, fy + 11, 5, 61, true)
tear(fx + 15, fy + 13, 5, 62, false)
-- The rim's iron a shade lighter than the plate it stands on, and its rivets
for y = 52, 55 do for x = 204, 235 do put(x, y, shade(get(x, y), 18)) end end
for y = 30, 42 do for x = 224, 231 do put(x, y, shade(get(x, y), 18)) end end
for x = 204 + 2, 204 + 2 + 13 do if (x - 206) % 3 == 1 then put(x, 52 + 2, RIVET) end end
for y = 30 + 2, 30 + 2 + 10 do if (y - 32) % 3 == 1 then put(224 + 2, y, RIVET) end end
-- The brow's fold: lit along its top, shadowed where it hangs over the lamp
for x = 76 + 3, 76 + 3 + 7 do
  put(x, 50 + 3, shade(FLESH_LIGHT, -10))
  put(x, 50 + 5, FLESH_DARK)
end
-- The cowcatcher's front, its bars
for x = 0 + 5, 0 + 5 + 21 do
  if (x - 5) % 3 == 0 then for y = 105 + 5, 105 + 10 do put(x, y, shade(get(x, y), 22)) end end
end

-- The headlamp's face: dark glass in the plate, and the light it gives in its glow layer
local lx, ly = 76 + 4, 36 + 4
for y = ly, ly + 5 do
  for x = lx, lx + 5 do
    local dx, dy = x - lx - 2.5, y - ly - 2.5
    local r = math.sqrt(dx * dx + dy * dy)
    if r < 2.9 then
      put(x, y, GLASS)
      local c = r < 1.6 and LIGHT or LIGHT_RIM
      lamp:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], r < 1.6 and 255 or 200))
    end
  end
end

-- Clear what no box uses, so stray texels never show
local used = {}
for _, b in ipairs(boxes) do
  local u, v, w, h, d = b[1], b[2], b[3], b[4], b[5]
  for y = v, v + d + h - 1 do for x = u, u + 2 * (w + d) - 1 do used[y * W + x] = true end end
end
for y = 0, H - 1 do for x = 0, W - 1 do if not used[y * W + x] then img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end end

img:saveAs(out .. "/entity/armored_convoy.png")
lamp:saveAs(out .. "/entity/armored_convoy_lamp.png")
print("wrote armored_convoy.png and armored_convoy_lamp.png")
