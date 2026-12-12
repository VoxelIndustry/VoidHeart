-- Draws allicium, the crystal that draws the void in, from the plain azurium shard and bundle sprites: their light is turned inside out,
-- so the faces that catch light on azurium are the darkest here, under a dusky mauve rim with a few pale lilac glints at the tips.
-- The bundles are smoked glass (partial alpha, so they draw translucent) with a denser rim; the shard stays opaque so it reads in a slot.
-- Run from the repository root:
--   Aseprite.exe -b --script-param "src=src/main/resources/assets/voidheart/textures" --script .claude/tools/allicium_textures.lua
-- Params: src = textures folder holding block/ and item/; out = where to write them, src by default.
local pc = app.pixelColor
local SRC = app.params["src"]
local OUT = app.params["out"] ~= nil and app.params["out"] ~= "" and app.params["out"] or SRC

local AZURIUM = { 0x223A99, 0x2C56B8, 0x3D7ED9, 0x68BBF7, 0x9EECFF, 0xCCFFF2, 0xFFFFE0 }

local function rgb(hex) return { (hex >> 16) & 0xFF, (hex >> 8) & 0xFF, hex & 0xFF } end
local function mix(a, b, f) return { a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f, a[3] + (b[3] - a[3]) * f } end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function hash(x, y, s)
  local n = (x * 374761393 + y * 668265263 + s * 982451653) & 0xFFFFFFFF
  n = ((n ~ (n >> 13)) * 1274126177) & 0xFFFFFFFF
  n = n ~ (n >> 16)
  return (n & 0xFFFF) / 65536
end

-- Body by azurium step, inverted: azurium's brightest step is the blackest core
local BODY = {
  rgb(0x4C2C62), rgb(0x3C2050), rgb(0x2C163E), rgb(0x1E0E2C), rgb(0x140820), rgb(0x0C0414), rgb(0x06020A),
}
-- Body alpha by step: the core is densest, the shaded faces thinnest
local BODY_ALPHA = { 120, 125, 135, 150, 165, 180, 190 }
-- Rim, also turned inside out: brightest where azurium is shaded, and its alpha
local RIM_DARK, RIM_LIT = rgb(0x5C3676), rgb(0x9A6CB2)
local RIM_ALPHA = { 225, 245 }
-- Glints on the tips and the odd rim pixel
local GLINT, GLINT_DIM = rgb(0xE6D6F2), rgb(0xB898D0)

local function analyse(path, flip)
  local sprite = app.open(path)
  local w, h = sprite.width, sprite.height
  local img = Image(w, h, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  local px = {}
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local v = img:getPixel(flip and (w - 1 - x) or x, y)
      if pc.rgbaA(v) > 0 then px[y * w + x] = { r = pc.rgbaR(v), g = pc.rgbaG(v), b = pc.rgbaB(v) } end
    end
  end
  return px, w, h
end

local function nearestIndex(p)
  local best, bestD = 0, math.huge
  for i, hex in ipairs(AZURIUM) do
    local c = rgb(hex)
    local d = (c[1] - p.r) ^ 2 + (c[2] - p.g) ^ 2 + (c[3] - p.b) ^ 2
    if d < bestD then best, bestD = i - 1, d end
  end
  return best
end

-- Steps to the nearest clear pixel, so 1 is the rim
local function distances(px, w, h)
  local dist = {}
  local queue, head = {}, 1
  local dirs = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local k = y * w + x
      if px[k] then
        for _, d in ipairs(dirs) do
          local nx, ny = x + d[1], y + d[2]
          if nx < 0 or ny < 0 or nx >= w or ny >= h or not px[ny * w + nx] then dist[k] = 1 end
        end
        if dist[k] then queue[#queue + 1] = k end
      end
    end
  end
  while head <= #queue do
    local k = queue[head]; head = head + 1
    local x, y = k % w, k // w
    for _, d in ipairs(dirs) do
      local nx, ny = x + d[1], y + d[2]
      local nk = ny * w + nx
      if nx >= 0 and ny >= 0 and nx < w and ny < h and px[nk] and not dist[nk] then
        dist[nk] = dist[k] + 1
        queue[#queue + 1] = nk
      end
    end
  end
  return dist
end

local function above(px, w, x, y)
  local n, yy = 0, y - 1
  while yy >= 0 and px[yy * w + x] do n = n + 1; yy = yy - 1 end
  return n
end

local function write(srcPath, outPath, opaque, flip)
  local px, w, h = analyse(srcPath, flip)
  local dist = distances(px, w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local k = y * w + x
      local p = px[k]
      if p then
        local idx = nearestIndex(p)
        local t = idx / 6
        local c, a
        if dist[k] == 1 then
          c = mix(RIM_LIT, RIM_DARK, t)
          a = RIM_ALPHA[t >= 0.5 and 1 or 2]
          if above(px, w, x, y) == 0 and idx >= 3 then
            c, a = GLINT, 255
          elseif idx >= 4 and hash(x, y, 81) < 0.22 then
            c, a = GLINT_DIM, 245
          end
        else
          c = BODY[idx + 1]
          a = BODY_ALPHA[idx + 1]
          -- A faint mauve haze where the body meets the rim, so the hole has a lip
          if dist[k] == 2 then c = mix(c, RIM_DARK, 0.3) end
        end
        if opaque then a = 255 end
        img:drawPixel(x, y, pc.rgba(math.floor(clamp(c[1], 0, 255)), math.floor(clamp(c[2], 0, 255)), math.floor(clamp(c[3], 0, 255)), a))
      end
    end
  end
  img:saveAs(outPath)
  print(outPath)
end

for _, size in ipairs({ "small", "medium", "large" }) do
  write(SRC .. "/block/" .. size .. "_azurium_bundle.png", OUT .. "/block/" .. size .. "_allicium_bundle.png", false, true)
end
write(SRC .. "/item/azurium_shard.png", OUT .. "/item/allicium_shard.png", true, false)
