-- The far places' wild growths (PlaceGrowth): for each, a patch lying flat on the face it clings to and a fringe of fronds leaning out of it.
-- Run: Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/place_growths.lua
local pc = app.pixelColor
local out = app.params["out"] or "."

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function irand(n) return math.floor(rand() * n) end

-- Value noise on a 16 wrap, so a patch tiles across neighbouring blocks
local function grid(size)
  local g = {}
  for y = 0, size - 1 do
    g[y] = {}
    for x = 0, size - 1 do g[y][x] = rand() end
  end
  return g
end
local function noise(g, size, x, y, cell)
  local fx, fy = x / cell, y / cell
  local x0, y0 = math.floor(fx), math.floor(fy)
  local tx, ty = fx - x0, fy - y0
  tx = tx * tx * (3 - 2 * tx)
  ty = ty * ty * (3 - 2 * ty)
  local function at(a, b) return g[b % size][a % size] end
  local top = at(x0, y0) * (1 - tx) + at(x0 + 1, y0) * tx
  local bottom = at(x0, y0 + 1) * (1 - tx) + at(x0 + 1, y0 + 1) * tx
  return top * (1 - ty) + bottom * ty
end

local function put(img, x, y, c)
  if x < 0 or x > 15 or y < 0 or y > 15 then return end
  img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
end

-- ramp: dark to light; accent: a rare glint; cover: how much of the face the patch takes
local growths = {
  { id = "intake_algae", seed = 11, cover = 0.55, cell = 4,
    ramp = { "#1F4030", "#2F5E40", "#447E50", "#62A262", "#8CC878" }, accent = "#BDE89A", frond = "ribbon" },
  { id = "dust_moss", seed = 23, cover = 0.58, cell = 3,
    ramp = { "#2C2A24", "#45422F", "#625F43", "#827D5C", "#A8A182" }, accent = "#C9C3A6", frond = "capsule" },
  { id = "collar_verdigris", seed = 37, cover = 0.6, cell = 3,
    ramp = { "#1D4A40", "#2B6B5A", "#3F9480", "#62C2A6", "#9AE2C8" }, accent = "#8A5632", frond = "spike" },
  { id = "horn_lichen", seed = 41, cover = 0.55, cell = 3,
    ramp = { "#2E2419", "#4A3A26", "#6B5534", "#927548", "#BC9C68" }, accent = "#E0C690", frond = "cup" },
  { id = "well_fern", seed = 53, cover = 0.5, cell = 5,
    ramp = { "#1A2E16", "#28461F", "#3A662B", "#558E3A", "#7FBA52" }, accent = "#A8D876", frond = "fern" },
  { id = "condensate_moss", seed = 67, cover = 0.6, cell = 3,
    ramp = { "#1B2C28", "#2A4238", "#3D5E4C", "#567E62", "#7AA184" }, accent = "#B4DCE6", frond = "capsule" },
  { id = "strand_wrack", seed = 71, cover = 0.62, cell = 4,
    ramp = { "#1E1A16", "#352C22", "#4E4130", "#6A5A3E", "#8C7A56" }, accent = "#C8C2B0", frond = "ribbon" },
  { id = "blood_rushes", seed = 83, cover = 0.42, cell = 3,
    ramp = { "#140A0C", "#2A1216", "#45191E", "#622228", "#8A3036" }, accent = "#B8424A", frond = "spike" },
}

local function shade(ramp, v)
  local i = math.max(1, math.min(#ramp, 1 + math.floor(v * #ramp)))
  return hex(ramp[i])
end

local function patch(g)
  seed = g.seed
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local shape, tone = grid(16), grid(16)
  local accent = hex(g.accent)
  for y = 0, 15 do
    for x = 0, 15 do
      local n = noise(shape, 16, x, y, g.cell) * 0.75 + noise(shape, 16, x * 2 + 5, y * 2 + 3, g.cell) * 0.25
      -- A lone patch thins to a ragged edge short of its block's border, so it never reads as a square
      local r = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2) / 7.5
      n = n + 0.35 - 0.5 * r * r
      if n > 1 - g.cover then
        -- Darker at the clump's ragged edge, lighter in its heart, with a dither of tone
        local depth = (n - (1 - g.cover)) / g.cover
        local v = depth * 0.55 + noise(tone, 16, x, y, 2) * 0.45
        if (x + y) % 2 == 0 then v = v + 0.06 end
        local c = shade(g.ramp, v)
        if depth > 0.45 and rand() < 0.04 then c = accent end
        put(img, x, y, c)
      end
    end
  end
  return img
end

local function fringe(g)
  seed = g.seed * 7 + 3
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local ramp = g.ramp
  local accent = hex(g.accent)
  local x = irand(2)
  while x < 16 do
    local tall = 5 + irand(10)
    local top = 16 - tall
    local lean = rand() < 0.5 and -1 or 1
    for y = 15, top, -1 do
      local up = (15 - y) / tall
      local c = shade(ramp, 0.15 + up * 0.75)
      local dx = 0
      if g.frond == "ribbon" then
        dx = math.floor(math.sin((15 - y) * 0.7 + x) * 1.2 + 0.5)
      elseif g.frond == "fern" then
        dx = (up > 0.6) and lean or 0
      end
      put(img, x + dx, y, c)
      if g.frond == "fern" and (15 - y) % 2 == 1 and up > 0.2 then
        put(img, x + dx - 1, y, shade(ramp, 0.2 + up * 0.6))
        put(img, x + dx + 1, y - 1, shade(ramp, 0.3 + up * 0.6))
      end
    end
    local tip = top
    if g.frond == "capsule" then
      put(img, x, tip, accent)
      put(img, x, tip + 1, hex(ramp[#ramp]))
    elseif g.frond == "spike" then
      put(img, x, tip, hex(ramp[#ramp]))
      if rand() < 0.3 then put(img, x, tip + 2, accent) end
    elseif g.frond == "cup" then
      put(img, x - 1, tip, hex(ramp[4]))
      put(img, x + 1, tip, hex(ramp[4]))
      put(img, x, tip, accent)
    elseif g.frond == "ribbon" and rand() < 0.4 then
      put(img, x, tip, accent)
    end
    x = x + 2 + irand(3)
  end
  return img
end

for _, g in ipairs(growths) do
  patch(g):saveAs(out .. "/" .. g.id .. ".png")
  fringe(g):saveAs(out .. "/" .. g.id .. "_fringe.png")
end
print("wrote " .. #growths .. " growths to " .. out)
