-- Draws the world hauled in on the Shores' horizon: a taken world torn out whole and held aloft, seen far off as a dark mass against the sunset haze.
-- Its land on top, with the shapes of what stood on it, and under it the world's own layers, banded and tapering to a torn point, a few clods and roots
-- hanging from it. Three worlds, a row each: a dungeon's ruins with a broken tower, a Daedalus district's stepped blocks, and overworld hills with trees
-- and a house.
-- Three sheets of the same layout: the body, blended over the sky in its far colours (the game darkens it while it is near); its light, added over it,
-- a few lit windows and the low sun catching its east edges (screen left, as the strand faces south); and the mask, whose alpha says when each texel
-- comes out of the haze, its heart first and its torn edges last, so it fades from its edges. And a bank of haze it rises out of, and a chain's links.
-- Params: out=<dir> (textures/environment), optional preview=<png> for the three bodies with their light added, over the sky's colour
local out = app.params["out"]
local previewPath = app.params["preview"]
local pc = app.pixelColor

local W, H = 128, 64
local WORLDS = 3

local function hash(x, y, s)
  local v = (x * 374761393 + y * 668265263 + s * 2147483647) % 4294967296
  v = ((v ~ (v >> 13)) * 1274126177) % 4294967296
  return (v ~ (v >> 16)) % 65536 / 65536
end
local function vnoise(fx, fy, s)
  local x0, y0 = math.floor(fx), math.floor(fy)
  local tx, ty = fx - x0, fy - y0
  tx = tx * tx * (3 - 2 * tx)
  ty = ty * ty * (3 - 2 * ty)
  local a = hash(x0, y0, s) + (hash(x0 + 1, y0, s) - hash(x0, y0, s)) * tx
  local b = hash(x0, y0 + 1, s) + (hash(x0 + 1, y0 + 1, s) - hash(x0, y0 + 1, s)) * tx
  return a + (b - a) * ty
end
local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function pick(ramp, index) return ramp[clamp(math.floor(index + 0.5), 1, #ramp)] end

-- Its far colours, violet-grey in the haze; the layers under it a little warmer, the torn rim of raw rock warmest
local BUILT  = { hex("#3E3846"), hex("#46404E"), hex("#4E4756"), hex("#564E5E") }
local LAND   = { hex("#3A3540"), hex("#423C48"), hex("#4A4350") }
local SOIL   = { hex("#3A3034"), hex("#42363A") }
local LAYERS = {
  { hex("#463C44"), hex("#4E434A") },
  { hex("#544850"), hex("#5C4F56") },
  { hex("#40363E"), hex("#483D45") },
  { hex("#5A4A4E"), hex("#625155") },
  { hex("#4A3E46"), hex("#52454C") },
}
local RAW    = { hex("#56434A"), hex("#5E494E") }
local ROOT   = hex("#3A3236")
local BODY_ALPHA = 236

local WINDOW = hex("#FFB45C")
local RIM    = hex("#E2A574")

-- Materials per texel of one world, then its sheets
local function blank()
  local m = {}
  for y = 0, H - 1 do m[y] = {} end
  return m
end

local function world(index)
  local mat = blank()
  local lights = {}
  local function set(x, y, m)
    if x >= 0 and x < W and y >= 1 and y < H - 1 then mat[y][x] = m end
  end
  local function rect(x0, y0, x1, y1, m)
    for y = y0, y1 do for x = x0, x1 do set(x, y, m) end end
  end
  local s = 40 + index * 13
  -- Its land's top, a little uneven, and its ends broken off
  local left = 7 + math.floor(vnoise(0.5, 1, s) * 4)
  local right = W - 8 - math.floor(vnoise(1.5, 1, s) * 4)
  local surface = {}
  for x = 0, W - 1 do
    local base = 27 + (vnoise(x / 11, 0.5, s + 1) - 0.5) * 3
    if index == 2 then base = base - 4 * math.max(0, 1 - math.abs(x - 44) / 30) - 2 * math.max(0, 1 - math.abs(x - 96) / 18) end
    local fromEnd = math.min(x - left, right - x)
    if fromEnd < 4 then base = base + (4 - fromEnd) * 0.9 + hash(x // 2, 0, s) * 1.5 end
    surface[x] = math.floor(base + 0.5)
  end
  -- Its underside, tapering to a torn point off its middle, with shallower lobes either side
  local middle = W * (0.46 + 0.1 * vnoise(2.5, 2, s))
  local depth = {}
  for x = 0, W - 1 do
    if x >= left and x <= right then
      local span = (x < middle) and (middle - left) or (right - middle)
      local t = 1 - math.abs(x - middle) / span
      local d = 4 + 30 * t ^ 1.4 + 5 * math.max(0, 1 - math.abs(x - (left + 22)) / 12) + 4 * math.max(0, 1 - math.abs(x - (right - 18)) / 10)
      d = d + (vnoise(x / 4, 3, s + 2) - 0.5) * 6 + (hash(x // 3, 3, s) - 0.5) * 2.5
      depth[x] = math.max(2, math.floor(d + 0.5))
    end
  end
  for x = left, right do
    for y = surface[x], math.min(H - 2, surface[x] + depth[x]) do
      local into = y - surface[x]
      if into <= 1 then
        set(x, y, "land")
      elseif into <= 3 then
        set(x, y, "soil")
      else
        set(x, y, "layer")
      end
    end
    -- The rim where it was torn, a texel or two of raw rock along its underside
    local bottom = math.min(H - 2, surface[x] + depth[x])
    if bottom - surface[x] > 4 then set(x, bottom, "raw") end
  end
  -- Clods and roots hanging from it
  for i = 0, 6 do
    local x = math.floor(left + 10 + (right - left - 20) * hash(i, 7, s))
    if depth[x] then
      local from = surface[x] + depth[x]
      local long = 2 + math.floor(hash(i, 8, s) * 6)
      if hash(i, 9, s) < 0.45 then
        rect(x, from, x + 1, from + 1, "raw")
        set(x, from + 3, "raw")
      else
        for y = from, from + long do set(x + ((y - from) // 3) % 2, y, "root") end
      end
    end
  end

  -- What stood on it
  local function on(x) return surface[clamp(x, 0, W - 1)] end
  local function block(x0, x1, height, m)
    local top = W
    for x = x0, x1 do top = math.min(top, on(x)) end
    rect(x0, top - height, x1, top, m or "built")
    return top - height
  end
  if index == 0 then
    -- A dungeon's ruins: a broken tower, walls with arches fallen through, a stump of a second tower
    local top = block(34, 41, 17)
    for x = 34, 41, 2 do set(x, top - 1, "built") end
    rect(37, top - 2, 41, top - 1, "built")
    set(38, top - 2, nil); set(39, top - 2, nil)
    lights[#lights + 1] = { 37, top + 5 }
    lights[#lights + 1] = { 38, top + 10 }
    block(42, 66, 7)
    for x = 42, 66 do if hash(x, 11, s) < 0.3 then set(x, on(x) - 7, nil) end end
    for _, ax in ipairs({ 47, 55, 62 }) do rect(ax, on(ax) - 4, ax + 2, on(ax) - 1, nil) end
    block(20, 33, 4)
    local stump = block(84, 89, 11)
    rect(84, stump, 85, stump + 1, nil)
    lights[#lights + 1] = { 87, stump + 4 }
    block(90, 104, 5)
    for x = 92, 104, 4 do set(x, on(x) - 6, "built") end
    set(70, on(70) - 3, "built"); rect(71, on(71) - 2, 72, on(72) - 1, "built")
  elseif index == 1 then
    -- A Daedalus district: stepped blocks with flat roofs, a tower, a bridge's stub off its edge
    block(16, 27, 6)
    block(28, 37, 11)
    local tall = block(44, 51, 21)
    rect(46, tall - 2, 49, tall - 1, "built")
    block(38, 43, 8)
    block(52, 63, 13)
    block(64, 71, 9)
    block(76, 89, 15)
    block(90, 99, 7)
    block(100, 110, 10)
    rect(110, on(110) - 9, W - 3, on(110) - 8, "built")
    for x = 56, 62, 3 do set(x, on(x) - 13, nil) end
    lights[#lights + 1] = { 47, tall + 5 }
    lights[#lights + 1] = { 31, on(31) - 7 }
    lights[#lights + 1] = { 80, on(80) - 10 }
    lights[#lights + 1] = { 104, on(104) - 6 }
  else
    -- Overworld hills: trees with round crowns, a house with a pitched roof and a chimney
    local function tree(x, high, r)
      local foot = on(x)
      rect(x, foot - high, x, foot - 1, "built")
      for yy = -r, r do
        for xx = -r - 1, r + 1 do
          if (xx / (r + 1.2)) ^ 2 + (yy / (r + 0.2)) ^ 2 <= 1 then set(x + xx, foot - high - r + yy + 1, "built") end
        end
      end
    end
    tree(24, 4, 3); tree(31, 6, 3); tree(38, 5, 4); tree(54, 4, 3); tree(103, 5, 3); tree(110, 3, 2); tree(18, 2, 2)
    local house = block(72, 84, 6)
    for i = 0, 6 do rect(71 + i, house - i, 85 - i, house - i, "built") end
    rect(81, house - 6, 82, house - 3, "built")
    lights[#lights + 1] = { 75, house + 3 }
    lights[#lights + 1] = { 80, house + 3 }
    block(88, 92, 2)
  end
  return mat, lights, surface
end

local body, light, mask = blank(), blank(), blank()
local function sheetRows() local t = {} for y = 0, H * WORLDS - 1 do t[y] = {} end return t end
body, light, mask = sheetRows(), sheetRows(), sheetRows()

for index = 0, WORLDS - 1 do
  local mat, lights, surface = world(index)
  local s = 90 + index * 7
  local function solid(x, y)
    return x >= 0 and x < W and y >= 0 and y < H and mat[y][x] ~= nil
  end
  local row = index * H
  for y = 0, H - 1 do
    for x = 0, W - 1 do
      local m = mat[y][x]
      if m ~= nil then
        local c
        local h = hash(x, y, s)
        local shade = (h < 0.2 and -1 or (h > 0.8 and 1 or 0))
        if m == "built" then
          c = pick(BUILT, 2.5 + shade - (y / H))
        elseif m == "land" then
          c = pick(LAND, 2 + shade)
        elseif m == "soil" then
          c = pick(SOIL, 1.5 + shade * 0.5)
        elseif m == "raw" then
          c = pick(RAW, 1.5 + shade * 0.5)
        elseif m == "root" then
          c = ROOT
        else
          -- The layers lie in bands that follow the land's top a little and wander, each a pair of shades
          local into = y - surface[x] - 4 + (vnoise(x / 9, y / 6, s + 3) - 0.5) * 3
          local band = LAYERS[clamp(math.floor(into / 5) % #LAYERS + 1, 1, #LAYERS)]
          c = band[(hash(x, y, s + 4) < 0.3) and 2 or 1]
        end
        body[row + y][x] = { c[1], c[2], c[3], BODY_ALPHA }
        -- The low sun east of it catches its east edges and its tops a little, every other texel or so, so it reads as light and not an outline
        local catch = 0.6 + 0.4 * hash(x, y, s + 5)
        local lit = 0
        if not solid(x - 1, y) then lit = math.max(lit, 75 * catch) elseif not solid(x - 2, y) then lit = math.max(lit, 25 * catch) end
        if not solid(x, y - 1) and (m == "built" or m == "land") then lit = math.max(lit, (45 - 30 * x / W) * catch) end
        if lit > 0 then light[row + y][x] = { RIM[1], RIM[2], RIM[3], math.floor(lit) } end
      end
    end
  end
  -- Each window two texels square, so it still shows once the world is drawn smaller than its sheet, with a dim glow round it
  for _, l in ipairs(lights) do
    local x, y = l[1], l[2]
    for dy = -1, 2 do
      for dx = -1, 2 do
        if solid(x + dx, y + dy) then
          local core = dx >= 0 and dx <= 1 and dy >= 0 and dy <= 1
          local cur = light[row + y + dy][x + dx]
          local a = core and 235 or 55
          if cur == nil or cur[4] < a then light[row + y + dy][x + dx] = { WINDOW[1], WINDOW[2], WINDOW[3], a } end
        end
      end
    end
  end
  -- The mask: its heart first, its torn edges and what stands on it last, along soft wandering fronts
  for y = 0, H - 1 do
    for x = 0, W - 1 do
      if mat[y][x] ~= nil then
        local near = 7
        for r = 1, 6 do
          local found = false
          for dy = -r, r do
            for dx = -r, r do
              if (math.abs(dx) == r or math.abs(dy) == r) and not solid(x + dx, y + dy) then found = true end
            end
          end
          if found then near = r; break end
        end
        local edge = 1 - (near - 1) / 6
        local t = 0.6 * edge + 0.3 * vnoise(x / 7, y / 5, s + 6) + 0.1 * vnoise(x / 2.5, y / 2.5, s + 7)
        mask[row + y][x] = clamp(math.floor(t * 255 + 0.5), 3, 250)
      end
    end
  end
end

-- A bank of haze over its foot, thick down to the sea, its top billowing in flat steps whose edges wander, its ends thinning away, its top lit
local HW, HH = 128, 48
local HAZE_RAMP  = { hex("#3A2A33"), hex("#43303A"), hex("#4C3740"), hex("#563E46"), hex("#60464C") }
local HAZE_LIT   = hex("#735652")
local HAZE_STEPS = { 0, 45, 85, 125, 160 }
local bank = {}
for y = 0, HH - 1 do
  bank[y] = {}
  for x = 0, HW - 1 do
    local top = 14 + vnoise(x / 13, 0.5, 61) * 12 + vnoise(x / 5, 1.5, 62) * 4
    local density = clamp((y - top) / 14, 0, 1)
    density = density * clamp(x / 26, 0, 1) * clamp((HW - 1 - x) / 26, 0, 1)
    density = density * (0.85 + 0.3 * vnoise(x / 18, y / 9, 63))
    local level = density * (#HAZE_STEPS - 1) + (vnoise(x / 5, y / 4, 64) - 0.5) * 0.7
    bank[y][x] = clamp(math.floor(level + 0.5), 0, #HAZE_STEPS - 1)
  end
end

-- A chain's links seen far off, a ring face on and one edge on through it, repeating along the chain; only the ring's eye is open, so it reads as a
-- line far off
local CW, CH = 10, 4
local IRON, IRON_LIT = hex("#29232A"), hex("#3A3035")
local chain = {}
for y = 0, CH - 1 do chain[y] = {} end
for x = 1, 4 do chain[0][x] = IRON_LIT; chain[3][x] = IRON end
for x = 0, CW - 1 do
  if x < 2 or x > 3 then chain[1][x] = IRON; chain[2][x] = IRON end
end

local function save(width, height, fill, name)
  local img = Image(width, height, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y = 0, height - 1 do
    for x = 0, width - 1 do
      local c = fill(x, y)
      if c ~= nil then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], c[4])) end
    end
  end
  local sprite = Sprite(width, height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(name)
  sprite:close()
end

local SH = H * WORLDS
save(W, SH, function(x, y) return body[y][x] end, out .. "/shores_hauled.png")
save(W, SH, function(x, y) return light[y][x] end, out .. "/shores_hauled_glow.png")
save(W, SH, function(x, y) return mask[y][x] and { 255, 255, 255, mask[y][x] } or nil end, out .. "/shores_hauled_mask.png")
save(HW, HH, function(x, y)
  local step = bank[y][x]
  if step == 0 then return nil end
  local c = HAZE_RAMP[clamp(step + (hash(x, y, 65) < 0.2 and -1 or 0), 1, #HAZE_RAMP)]
  if y > 0 and bank[y - 1][x] == 0 then c = HAZE_LIT end
  return { c[1], c[2], c[3], HAZE_STEPS[step + 1] }
end, out .. "/shores_hauled_haze.png")
save(CW, CH, function(x, y) local c = chain[y][x]; return c and { c[1], c[2], c[3], 255 } or nil end, out .. "/shores_hauled_chain.png")

if previewPath then
  local SKY = hex("#2A1429")
  save(W, SH, function(x, y)
    local r, g, b = SKY[1], SKY[2], SKY[3]
    local low = clamp(((y % H) - 30) / 34, 0, 1)
    r = r + math.floor(70 * low); g = g + math.floor(30 * low); b = b + math.floor(15 * low)
    local c = body[y][x]
    if c ~= nil then
      local a = c[4] / 255
      r = r + (c[1] - r) * a; g = g + (c[2] - g) * a; b = b + (c[3] - b) * a
    end
    local l = light[y][x]
    if l ~= nil then
      local a = l[4] / 255
      r = r + l[1] * a; g = g + l[2] * a; b = b + l[3] * a
    end
    return { clamp(math.floor(r), 0, 255), clamp(math.floor(g), 0, 255), clamp(math.floor(b), 0, 255), 255 }
  end, previewPath)
end
