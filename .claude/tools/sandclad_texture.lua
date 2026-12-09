-- Draws the Sandclad's textures: its glass skeleton whole under its coat of packed sand, the same with the glass cracked once it is bare, and the
-- glow sheet laid over both, clear but for its eyes and the ember in its rib cage.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes sandclad.png, sandclad_bare.png and sandclad_glow.png.
-- Each box of SandcladModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- The glass is the Wastes' fused glass, dark amber with pale glints; the sand is the dunes' void sand.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 128, 64

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end

local GLASS = { 122, 82, 38 }
local GLASS_DARK = { 62, 40, 24 }
local GLASS_DEEP = { 30, 20, 14 }
local GLINT = { 240, 208, 138 }
local SAND = { 214, 191, 166 }
local SAND_DARK = { 184, 156, 134 }
local SAND_LIGHT = { 227, 207, 183 }
local CRACK = { 248, 236, 206 }

-- Every glass box, as u, v, w, h, d
local GLASS_BOXES = {
  { 0, 0, 7, 3, 4 },    -- pelvis
  { 22, 0, 2, 9, 2 },   -- spine
  { 30, 0, 9, 7, 5 },   -- ribs
  { 58, 0, 6, 6, 6 },   -- skull
  { 82, 0, 2, 17, 2 },  -- arm
  { 90, 0, 3, 3, 3 },   -- fist
  { 102, 0, 2, 10, 2 }, -- leg
  { 110, 0, 3, 2, 4 },  -- foot
  { 104, 20, 2, 2, 2 }, -- vertebra
}

local function blank()
  local img = Image(W, H, ColorMode.RGB)
  for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local function paint(bare)
  local img = blank()
  local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
  local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end

  local function fill(x0, y0, w, h, c, seed, spread)
    spread = spread or 8
    for y = y0, y0 + h - 1 do
      for x = x0, x0 + w - 1 do
        local d = 0
        local r = hash(x, y, seed)
        if r < 0.2 then d = -spread elseif r > 0.8 then d = spread - 1 end
        put(x, y, shade(c, d))
      end
    end
  end

  local function box(u, v, w, h, d, c, seed)
    fill(u + d, v, w, d, shade(c, 12), seed)
    fill(u + d + w, v, w, d, shade(c, -22), seed + 1)
    fill(u, v + d, d, h, shade(c, -8), seed + 2)
    fill(u + d, v + d, w, h, c, seed + 3)
    fill(u + d + w, v + d, d, h, shade(c, -8), seed + 4)
    fill(u + d + w + d, v + d, w, h, shade(c, -12), seed + 5)
    for x = u, u + 2 * (w + d) - 1 do
      put(x, v + d, shade(get(x, v + d), 10))
      put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -12))
    end
    return u + d, v + d
  end

  -- Glass: dark amber, a pale glint down one edge of each face and a few in its depth
  local function glass(u, v, w, h, d, seed)
    box(u, v, w, h, d, GLASS, seed)
    for x = u, u + 2 * (w + d) - 1 do
      for y = v + d, v + d + h - 1 do
        local r = hash(x, y, seed + 9)
        if r < 0.12 then put(x, y, GLASS_DARK) elseif r > 0.965 then put(x, y, mix(GLASS, GLINT, 0.7)) end
      end
      put(x, v + d, mix(get(x, v + d), GLINT, 0.35))
    end
  end

  for i, b in ipairs(GLASS_BOXES) do glass(b[1], b[2], b[3], b[4], b[5], 10 * i) end

  -- Ribs: bars of glass with dark gaps between them, all round the cage, and a seam down the breastbone
  do
    local u, v, w, h, d = 30, 0, 9, 7, 5
    for y = v + d + 1, v + d + h - 2, 2 do
      for x = u, u + 2 * (w + d) - 1 do put(x, y, GLASS_DEEP) end
    end
    for y = v + d, v + d + h - 1 do put(u + d + 4, y, mix(GLASS, GLINT, 0.3)) end
  end
  -- Spine: knuckled, every other row darker
  for y = 2, 10, 2 do for x = 22, 29 do put(x, y, GLASS_DARK) end end
  -- Arm and leg bones: a joint ring at the elbow and the knee
  for x = 82, 89 do put(x, 2 + 8, GLASS_DEEP) put(x, 2 + 9, mix(GLASS, GLINT, 0.4)) end
  for x = 102, 109 do put(x, 2 + 5, GLASS_DEEP) end
  -- Skull: deep sockets and a seamed jaw on its front
  do
    local fx, fy = 64, 6
    for dy = 2, 3 do put(fx + 1, fy + dy, GLASS_DEEP) put(fx + 4, fy + dy, GLASS_DEEP) end
    for dx = 1, 4 do put(fx + dx, fy + 5, GLASS_DARK) end
    put(fx + 2, fy + 4, GLASS_DEEP) put(fx + 3, fy + 4, GLASS_DEEP)
  end

  if bare then
    -- Cracks running across the glass, pale where the light catches them
    for i, b in ipairs(GLASS_BOXES) do
      local u, v, w, h, d = b[1], b[2], b[3], b[4], b[5]
      local width, height = 2 * (w + d), h
      local runs = math.max(1, (width * height) // 30)
      for r = 1, runs do
        local x = u + math.floor(hash(r, i, 70) * width)
        local y = v + d + math.floor(hash(i, r, 71) * height)
        for step = 0, 5 do
          put(x, y, CRACK)
          if hash(x, y, 72) < 0.5 then x = x + 1 else y = y + 1 end
          if x >= u + width or y >= v + d + height then break end
        end
      end
    end
  end

  -- Sand: packed in thin strata, a lip of darker sand at each plate's lower edge and a fleck of glass pushed through here and there
  local SAND_BOXES = {
    { 0, 20, 11, 7, 4 },  -- chest
    { 30, 20, 10, 7, 4 }, -- back
    { 58, 20, 9, 10, 6 }, -- belly
    { 88, 20, 4, 6, 4 },  -- thigh
    { 0, 36, 5, 5, 6 },   -- pauldron
    { 22, 36, 7, 4, 7 },  -- cap
  }
  for i, b in ipairs(SAND_BOXES) do
    local u, v, w, h, d = b[1], b[2], b[3], b[4], b[5]
    box(u, v, w, h, d, SAND, 100 + 10 * i)
    for y = v + d, v + d + h - 1 do
      local stratum = ((y + i) % 3 == 0) and -10 or (((y + i) % 3 == 1) and 6 or 0)
      for x = u, u + 2 * (w + d) - 1 do
        put(x, y, shade(get(x, y), stratum))
        if hash(x, y, 140 + i) < 0.025 then put(x, y, mix(GLASS, GLINT, 0.3)) end
      end
    end
    for x = u, u + 2 * (w + d) - 1 do
      put(x, v + d + h - 1, SAND_DARK)
      if hash(x, 0, 150 + i) < 0.4 then put(x, v + d + h - 2, shade(SAND_DARK, 6)) end
    end
    -- Tops dusted lighter
    fill(u + d, v, w, d, SAND_LIGHT, 160 + i, 6)
  end
  return img
end

local function glow()
  local img = blank()
  local function put(x, y, c, a) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255)) end
  -- The eyes, deep in the sockets
  put(65, 8, { 255, 200, 110 }) put(68, 8, { 255, 200, 110 })
  put(65, 9, { 220, 140, 60 }, 180) put(68, 9, { 220, 140, 60 }, 180)
  -- An ember in the rib cage, behind the breastbone, seen once the chest is stripped
  put(39, 7, { 255, 170, 80 }, 220)
  put(39, 8, { 255, 210, 120 })
  put(39, 9, { 255, 170, 80 }, 220)
  put(38, 8, { 220, 120, 50 }, 150) put(40, 8, { 220, 120, 50 }, 150)
  return img
end

paint(false):saveAs(out .. "/sandclad.png")
paint(true):saveAs(out .. "/sandclad_bare.png")
glow():saveAs(out .. "/sandclad_glow.png")
