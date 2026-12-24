-- Draws the palatine halls' forge: the dark its doors stand open onto (passage), the coals its fire burns on, cold and with their cracks alight
-- (coals, coals_cold, coals_glow), and two tongues of that fire, black within and pale at the edge, each a strip of frames climbing without a seam
-- (fire_<k>).
-- Params: out=<dir> (textures/block/palatine)
local out = app.params["out"]
local pc = app.pixelColor

local function hash(x, y, s)
  local h = (x * 374761393 + y * 668265263 + s * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return ((h ~ (h >> 16)) % 65536) / 65536
end
local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local function ramp(list)
  local r = {}
  for i, h in ipairs(list) do r[i] = hex(h) end
  return r
end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(r, index) return r[clamp(math.floor(index + 0.5), 1, #r)] end
local function smooth(t) return t * t * (3 - 2 * t) end

-- Value noise wrapping every px by py cells
local function noise(x, y, cx, cy, px, py, s)
  local fx, fy = x / cx, y / cy
  local x0, y0 = math.floor(fx), math.floor(fy)
  local tx, ty = smooth(fx - x0), smooth(fy - y0)
  local function at(i, j) return hash(i % px, j % py, s) end
  local a = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * tx
  local b = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * tx
  return a + (b - a) * ty
end

local function save(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end
local function meta(path, text)
  local file = io.open(path, "wb")
  file:write(text)
  file:close()
end

local DARK = ramp({ "#010102", "#020204", "#030306", "#050409" })
local COAL = ramp({ "#0A090D", "#100E14", "#17141C", "#1F1B25", "#292430", "#35303D" })
local PALE = ramp({ "#5C566E", "#8C86A0", "#BDB8CC", "#E8E5F0" })

local passage = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do passage:drawPixel(x, y, col(DARK, 1 + noise(x, y, 4, 4, 4, 4, 5) * 2.6 + hash(x, y, 9) * 0.6)) end
end
save(passage, out .. "/passage.png")

-- Lumps, each a shade of its own, parted by cracks two lumps leave between them
local coals, glow = Image(16, 16, ColorMode.RGB), Image(16, 16, ColorMode.RGB)
glow:clear(pc.rgba(0, 0, 0, 0))
local lumps = {}
for i = 0, 3 do
  for j = 0, 3 do lumps[#lumps + 1] = { x = (i + 0.2 + hash(i, j, 21) * 0.6) * 4, y = (j + 0.2 + hash(i, j, 22) * 0.6) * 4, s = hash(i, j, 23) } end
end
for y = 0, 15 do
  for x = 0, 15 do
    local first, second, lump = 99, 99, nil
    for _, l in ipairs(lumps) do
      local dx, dy = math.abs(x + 0.5 - l.x), math.abs(y + 0.5 - l.y)
      dx, dy = math.min(dx, 16 - dx), math.min(dy, 16 - dy)
      local d = math.sqrt(dx * dx + dy * dy)
      if d < first then first, second, lump = d, first, l elseif d < second then second = d end
    end
    local edge = second - first
    local shade = 2.2 + lump.s * 2 + (lump.y - y) * 0.25 + (hash(x, y, 31) < 0.3 and 0.8 or 0)
    if edge < 0.9 then shade = 1 end
    coals:drawPixel(x, y, col(COAL, shade))
    if edge < 0.9 then
      local heat = noise(x, y, 4, 4, 4, 4, 41)
      if heat > 0.3 then glow:drawPixel(x, y, col(PALE, (heat - 0.3) * 6)) end
    end
  end
end
save(coals, out .. "/coals.png")
save(coals, out .. "/coals_cold.png")
save(glow, out .. "/coals_glow.png")
meta(out .. "/coals_glow.png.mcmeta", '{\n  "texture": {\n    "mipmap_strategy": "mean"\n  }\n}\n')

local SIZE, FRAMES = 32, 16
for k = 0, 1 do
  local img = Image(SIZE, SIZE * FRAMES, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for f = 0, FRAMES - 1 do
    -- How deep inside the flame each pixel lies: noise climbing two pixels a frame, thinned upward and outward
    local function depth(x, y)
      if x < 0 or x >= SIZE or y < 0 then return -1 end
      local up = (SIZE - 1 - y) / SIZE
      local rise = y + f * 2
      local n = noise(x, rise, 4, 16, 8, 2, 51 + k * 7) * 0.7 + noise(x, rise, 2, 8, 16, 4, 52 + k * 7) * 0.3
      local lean = math.sin((f / FRAMES + up) * 2 * math.pi + k * 2) * 2.4 * up
      local off = math.abs(x + 0.5 - SIZE / 2 - lean) / (SIZE / 2)
      return n * 1.9 - 0.03 - up * 1.15 - off * off * 1.1 * (0.35 + up)
    end
    for y = 0, SIZE - 1 do
      for x = 0, SIZE - 1 do
        local d = depth(x, y)
        if d > 0.12 then
          local rim = depth(x - 1, y) <= 0.12 or depth(x + 1, y) <= 0.12 or depth(x, y - 1) <= 0.12
          local colour
          if rim then colour = col(PALE, 3.4 - (SIZE - y) / SIZE * 1.6 + hash(x, y + f * 2, 61) * 0.8)
          elseif d < 0.24 then colour = hex("#4A4459")
          elseif d < 0.38 then colour = hex("#221C2E")
          elseif d < 0.52 then colour = hex("#110D18")
          else colour = col(DARK, 1 + (1 - d) * 4) end
          img:drawPixel(x, f * SIZE + y, colour)
        end
      end
    end
  end
  save(img, out .. "/fire_" .. k .. ".png")
  meta(out .. "/fire_" .. k .. ".png.mcmeta", '{\n  "animation": {\n    "frametime": 2\n  }\n}\n')
end
print("Drew the forge's blocks into " .. out)
