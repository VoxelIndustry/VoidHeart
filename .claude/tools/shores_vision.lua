-- Draws the vision over the Shores' sea: the great throne seen from the strand, close and huge, in the pilgrims' pale stone dimmed by dusk.
-- A dais of three steps rising out of the haze, a seat whose hollow lies in shadow, armrests, and a back pierced with lancets rising into three heads,
-- the faint three-peaked shape's peaks: on the left a wheel set with small eyes round one great eye, fanned with wings of small bodies; in the middle,
-- the tallest, a mass of flesh split by a mouth of crooked teeth, eyes scattered over it and strands hanging from its jaw; on the right a head under a
-- dark veil, faceless.
-- Three sheets of the same size: the body, blended over the sky, its foot dithered away into the haze; its light, added over it, the low sun catching
-- its west edges (screen right, as the strand faces south) and the eyes, teeth and the veil's edge; and the mask, whose alpha says when each texel
-- comes out of the haze as it parts, the middle head's top first and the foot's ends last. And a bank of the haze that parts on it.
-- Params: out=<dir> (textures/environment), optional preview=<png> for the body with its light added, over the sky's colour
local out = app.params["out"]
local previewPath = app.params["preview"]
local pc = app.pixelColor

local W, H = 224, 120

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end
local function hash(x, y, s)
  local v = (x * 374761393 + y * 668265263 + s * 2147483647) % 4294967296
  v = ((v ~ (v >> 13)) * 1274126177) % 4294967296
  return (v ~ (v >> 16)) % 65536 / 65536
end

-- Smooth noise, for the foot's fade, the mask's fronts and the haze's banks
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

-- The pilgrims' pale stone at dusk, shadow to lit
local STONE  = { hex("#34302F"), hex("#3F3A37"), hex("#4B4541"), hex("#57504A"), hex("#645C54"), hex("#71685E"), hex("#7F7569"), hex("#8C8174") }
local HOLLOW = { hex("#1E1B1E"), hex("#262226"), hex("#2E292C") }
-- The middle head's flesh, muted wine
local FLESH  = { hex("#2A1F23"), hex("#34262B"), hex("#3F2D33"), hex("#4A353C"), hex("#553E45"), hex("#60474E") }
local MOUTH  = { hex("#140D11"), hex("#1C1217"), hex("#25181E") }
local TOOTH  = { hex("#7E7666"), hex("#968C7A"), hex("#ABA08C") }
-- The wheel's ivory and verdigris, and the small bodies of its wings
local IVORY  = { hex("#4E4A42"), hex("#5E594F"), hex("#6E685C"), hex("#7F786A"), hex("#908878"), hex("#A09886") }
local VERDI  = { hex("#3C564E"), hex("#4A665C"), hex("#58766A") }
-- The veil, dark cloth with a violet cast in its folds
local VEIL   = { hex("#120E15"), hex("#18131C"), hex("#1F1924"), hex("#27202D"), hex("#302838") }
local SOCKET = hex("#18141A")
-- How opaque the body is, a little of the sky showing through, as a vision should
local BODY_ALPHA = 220
-- What the body fades into at its foot
local HAZE   = hex("#3A2C36")

-- Light added over the body
local RIM    = hex("#E2A574")
local RIM_VEIL = hex("#8A6AB8")
local EYE    = hex("#6FE0A0")
local GOLD   = hex("#E8CC84")
local TEETH_LIGHT = hex("#CDBB98")

-- Material map, then shade
local mat = {}
for y = 0, H - 1 do mat[y] = {} end
local function set(x, y, m)
  if x >= 0 and x < W and y >= 0 and y < H then mat[y][x] = m end
end
local function get(x, y)
  if x < 0 or x >= W or y < 0 or y >= H then return nil end
  return mat[y][x]
end
local function rect(x0, y0, x1, y1, m)
  for y = y0, y1 do for x = x0, x1 do set(x, y, m) end end
end

-- The dais, three steps out of the haze
rect(10, 114, 213, 119, "stone")
rect(20, 109, 203, 113, "stone")
rect(30, 104, 193, 108, "stone")
-- The seat, low and wide, its front in shadow under the lip of its top
rect(52, 88, 171, 103, "stone")
rect(54, 92, 169, 103, "front")
-- Armrests standing forward of the seat, a groove down each
rect(36, 80, 55, 103, "stone")
rect(168, 80, 187, 103, "stone")
set(36, 80, nil); set(55, 80, nil); set(168, 80, nil); set(187, 80, nil)
rect(45, 84, 46, 103, "front")
rect(177, 84, 178, 103, "front")
-- The back behind the seat, a screen between the spires, pinnacles at its corners
-- Its top rises from the side spires to the middle head in a gable, crockets along it
for x = 56, 167 do
  local top = 60 - math.floor(15 * math.max(0, 1 - math.abs(x - 112) / 54) + 0.5)
  if x % 6 == 0 then top = top - 1 end
  for yy = top, 87 do set(x, yy, "stone") end
end
-- The side spires that bear the side heads, and the middle head's pillar
rect(49, 52, 63, 87, "stone")
rect(161, 52, 175, 87, "stone")
rect(98, 40, 126, 87, "stone")
-- Lancets through the screen, as the citadels' windows, three each side and a rose under the middle head
local function lancet(x0, top, w, h)
  for y = top, top + h - 1 do
    for x = x0, x0 + w - 1 do
      local into = y - top
      local mid = x0 + (w - 1) / 2
      if into >= 2 or math.abs(x - mid) <= into * 0.75 then set(x, y, "hollow") end
    end
  end
end
for _, x in ipairs({ 69, 77, 85, 133, 141, 149 }) do lancet(x, 63, 4, 19) end
for yy = 52, 66 do
  for xx = 104, 120 do
    local d = math.sqrt((xx - 112) ^ 2 + (yy - 59) ^ 2)
    if d <= 6.4 and (d < 2 or d > 4.6 or (math.floor(math.deg(math.atan(yy - 59, xx - 112)) + 360) % 60) < 22) then set(xx, yy, "hollow") end
  end
end

-- The left head: a wheel set with eyes, a second wheel crossing it, one great eye at its hub, wings of small bodies fanned behind
local WX, WY = 56, 44
-- Wings first, so the wheel lies over them
reseed(31)
for _, side in ipairs({ -1, 1 }) do
  for f = 0, 5 do
    local angle = math.rad(side < 0 and (200 + f * 13) or (340 - f * 13))
    local len = 15 + f * 2 + math.floor(rand() * 3)
    for t = 6, len do
      local cx = WX + math.cos(angle) * t
      local cy = WY + 6 + math.sin(angle) * t * 0.9
      local half = t < len - 2 and 1.6 or 0.8
      for oy = -2, 2 do
        for ox = -2, 2 do
          if ox * ox + oy * oy <= half * half + 0.5 then
            local px, py = math.floor(cx + ox + 0.5), math.floor(cy + oy + 0.5)
            if get(px, py) == nil then set(px, py, "wing") end
          end
        end
      end
    end
  end
end
for y = WY - 16, WY + 16 do
  for x = WX - 16, WX + 16 do
    local dx, dy = x - WX, y - WY
    local d = math.sqrt(dx * dx + dy * dy)
    if d >= 11.5 and d <= 15.2 then set(x, y, "wheel") end
    -- The crossing wheel, tilted
    local a = math.rad(35)
    local u = (dx * math.cos(a) + dy * math.sin(a)) / 13.5
    local v = (-dx * math.sin(a) + dy * math.cos(a)) / 6
    local e = u * u + v * v
    if e > 0.78 and e < 1.22 then set(x, y, "verdi") end
    if d <= 5.4 then set(x, y, (math.abs(dx) <= 0.6 and math.abs(dy) <= 3.2) and "pupil" or "great") end
  end
end
-- Spokes from the hub to the ring
for s = 0, 5 do
  local a = math.rad(s * 60 + 15)
  for t = 6, 12 do set(math.floor(WX + math.cos(a) * t + 0.5), math.floor(WY + math.sin(a) * t + 0.5), "wheel") end
end
-- Small eyes round the ring
local ringEyes = {}
for s = 0, 11 do
  local a = math.rad(s * 30)
  local ex, ey = math.floor(WX + math.cos(a) * 13.4 + 0.5), math.floor(WY + math.sin(a) * 13.4 + 0.5)
  set(ex, ey, "ringeye")
  ringEyes[#ringEyes + 1] = { ex, ey }
end

-- The middle head: a lumpy mass of flesh, a mouth down its front lined with crooked teeth, eyes over it, strands hanging from its jaw
local MX = 112
reseed(57)
local lumps = {}
for i = 0, 50 do lumps[i] = (rand() - 0.5) * 3 end
for y = 1, 48 do
  local t = (y - 25) / 24
  local half = 27 * math.sqrt(math.max(0, 1 - t * t)) + lumps[y // 3] + math.sin(y * 0.7) * 1.2
  if y > 38 then half = math.max(half, 18 - (y - 38) * 0.6) end
  for x = math.floor(MX - half), math.ceil(MX + half) do set(x, y, "flesh") end
end
-- Lumps over its crown
for i = 0, 6 do
  local cx = MX - 20 + i * 7 + math.floor(rand() * 3)
  local cy = 3 + math.floor(math.abs(cx - MX) / 6) + math.floor(rand() * 2)
  local r = 3 + rand() * 2
  for y = math.floor(cy - r), math.ceil(cy + r) do
    for x = math.floor(cx - r), math.ceil(cx + r) do
      if (x - cx) ^ 2 + (y - cy) ^ 2 <= r * r then set(x, y, "flesh") end
    end
  end
end
-- The mouth
local teeth = {}
for y = 13, 46 do
  local open = math.sin(math.pi * (y - 13) / 33)
  local half = 7.5 * open
  if half >= 0.5 then
    for x = math.floor(MX - half + 0.5), math.floor(MX + half + 0.5) do set(x, y, "mouth") end
  end
end
-- Crooked teeth along both lips, pointing in
reseed(77)
local y = 15
while y <= 44 do
  local open = math.sin(math.pi * (y - 13) / 33)
  local half = 7.5 * open
  for _, side in ipairs({ -1, 1 }) do
    local edge = MX + side * math.floor(half + 0.5)
    local len = 2 + math.floor(rand() * 3)
    local lean = math.floor((rand() - 0.5) * 3)
    for t = 0, len - 1 do
      local px = edge - side * t
      local py = y + (t == len - 1 and lean // 2 or 0)
      set(px, py, "tooth")
      if t < len - 2 then set(px, py + 1, "tooth") end
    end
  end
  y = y + 3 + math.floor(rand() * 2)
end
-- Eyes scattered over the flesh, clear of the mouth: slits, round ones and a few shut
reseed(91)
local fleshEyes = {}
local tries = 0
while #fleshEyes < 14 and tries < 600 do
  tries = tries + 1
  local ex = MX - 24 + math.floor(rand() * 49)
  local ey = 3 + math.floor(rand() * 42)
  local ok = get(ex, ey) == "flesh" and get(ex + 2, ey) == "flesh" and get(ex - 2, ey) == "flesh" and get(ex, ey - 2) == "flesh"
    and get(ex, ey + 2) == "flesh" and math.abs(ex - MX) > 10
  for _, e in ipairs(fleshEyes) do
    if math.abs(e[1] - ex) < 6 and math.abs(e[2] - ey) < 5 then ok = false end
  end
  if ok then
    local shape = rand()
    if shape < 0.45 then
      set(ex - 1, ey, "socket"); set(ex, ey, "fleshpupil"); set(ex + 1, ey, "socket")
      fleshEyes[#fleshEyes + 1] = { ex, ey, 1 }
    elseif shape < 0.8 then
      set(ex, ey, "fleshpupil"); set(ex + 1, ey, "socket"); set(ex, ey + 1, "socket"); set(ex + 1, ey + 1, "socket")
      fleshEyes[#fleshEyes + 1] = { ex, ey, 1 }
    else
      set(ex - 1, ey, "socket"); set(ex, ey, "socket"); set(ex + 1, ey, "socket")
      fleshEyes[#fleshEyes + 1] = { ex, ey, 0 }
    end
  end
end
-- Strands from its jaw down over the back
reseed(113)
for i = 0, 6 do
  local sx = MX - 16 + i * 5 + math.floor(rand() * 3)
  local len = 8 + math.floor(rand() * 12)
  local x = sx
  for t = 0, len do
    local py = 45 + t
    if get(x, py) ~= "mouth" and get(x, py) ~= "tooth" then set(x, py, "strand") end
    if rand() < 0.3 then x = x + (rand() < 0.5 and -1 or 1) end
  end
end

-- The right head: a head under a dark veil, the cloth falling from its crown past its shoulders over the spire, its hem ragged
local VX, VY = 168, 50
reseed(151)
local hem = {}
for x = VX - 26, VX + 26 do hem[x] = 76 + math.floor(rand() * 5) - (math.abs(x - VX) > 16 and 2 or 0) end
for y = VY - 12, 82 do
  local half
  if y <= VY then
    local t = (VY - y) / 12
    half = 9.5 * math.sqrt(math.max(0, 1 - t * t))
  elseif y <= VY + 6 then
    -- Drawn in a little under the chin, where the cloth falls from the head to the shoulders
    half = 9.5 - (y - VY) * 0.25
  else
    half = 8 + (y - VY - 6) * 0.85
  end
  half = math.min(half, 24)
  for x = math.floor(VX - half + 0.5), math.floor(VX + half + 0.5) do
    if y <= (hem[x] or 76) then set(x, y, "veil") end
  end
end

-- Shade the body
local body, light, mask = {}, {}, {}
for y = 0, H - 1 do body[y] = {}; light[y] = {}; mask[y] = {} end

local function solid(x, y) return get(x, y) ~= nil end
local function rampFor(m)
  if m == "stone" then return STONE, 5 end
  if m == "hollow" then return HOLLOW, 2 end
  if m == "front" then return STONE, 3 end
  if m == "flesh" or m == "strand" then return FLESH, m == "strand" and 2.5 or 4 end
  if m == "mouth" then return MOUTH, 2 end
  if m == "tooth" then return TOOTH, 2 end
  if m == "wheel" or m == "great" then return IVORY, m == "great" and 5 or 4 end
  if m == "wing" then return IVORY, 3 end
  if m == "verdi" then return VERDI, 2 end
  if m == "veil" then return VEIL, 3 end
  return nil
end

for y = 0, H - 1 do
  for x = 0, W - 1 do
    local m = get(x, y)
    if m ~= nil then
      local c
      if m == "socket" or m == "ringeye" or m == "fleshpupil" or m == "pupil" then
        c = SOCKET
      else
        local ramp, base = rampFor(m)
        local level = base
        -- Lit from the low sun on the west, screen right; tops a shade lighter, the faces under an edge a shade darker
        level = level + (x / W - 0.5) * 1.6
        if not solid(x, y - 1) or rampFor(get(x, y - 1)) ~= ramp then level = level + 1 end
        if solid(x, y - 1) and get(x, y - 1) ~= m and m == "stone" then level = level - 1 end
        if not solid(x + 1, y) then level = level + 0.6 end
        if not solid(x - 1, y) then level = level - 0.6 end
        if m == "veil" then
          -- Folds running down the cloth
          local fold = math.sin((x - VX) * 1.1 + (y - VY) * 0.08)
          level = level + fold * 1.1 - (y - VY) * 0.02
        end
        if m == "wing" and (x + y * 2) % 3 == 0 then level = level - 1.5 end
        if m == "flesh" then level = level + math.sin(x * 0.5 + y * 0.3) * 0.6 end
        -- Two texels in five a shade up or down
        local h = hash(x, y, 3)
        if h < 0.2 then level = level - 1 elseif h > 0.8 then level = level + 1 end
        c = pick(ramp, level)
      end
      -- The foot fades into the haze, in dithered steps
      local alpha = BODY_ALPHA
      local r, g, b = c[1], c[2], c[3]
      if y >= 101 then
        local f = (y - 101) / 18
        local wander = vnoise(x / 4, y / 3, 31) - 0.5
        local steps = { BODY_ALPHA, 165, 110, 55, 0 }
        local level = f * 4 + wander * 0.9
        alpha = steps[clamp(math.floor(level + 0.5) + 1, 1, 5)]
        local toward = clamp(f * 1.2, 0, 1)
        r = math.floor(r + (HAZE[1] - r) * toward + 0.5)
        g = math.floor(g + (HAZE[2] - g) * toward + 0.5)
        b = math.floor(b + (HAZE[3] - b) * toward + 0.5)
      end
      body[y][x] = { r, g, b, alpha }
    end
  end
end

-- Its light: the sun catching its west edges and tops, the eyes, the teeth and the veil's edge
local function add(x, y, c, a)
  if x < 0 or x >= W or y < 0 or y >= H then return end
  local cur = light[y][x]
  if cur == nil or cur[4] < a then light[y][x] = { c[1], c[2], c[3], a } end
end
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local m = get(x, y)
    if m ~= nil and body[y][x][4] > 0 then
      local fade = body[y][x][4] / BODY_ALPHA
      local low = 0.55 + 0.45 * (y / H)
      local rimColor = m == "veil" and RIM_VEIL or RIM
      local rimScale = m == "veil" and 0.5 or (m == "flesh" or m == "strand") and 0.7 or 1
      -- Only every other texel of an edge or so catches it, so it reads as light on worn stone rather than a drawn outline
      local catch = 0.65 + 0.35 * hash(x, y, 17)
      if not solid(x + 1, y) then
        add(x, y, rimColor, math.floor(130 * low * fade * rimScale * catch))
      elseif not solid(x + 2, y) and m ~= "veil" then
        add(x, y, rimColor, math.floor(40 * low * fade * rimScale * catch))
      end
      if not solid(x, y - 1) and m ~= "hollow" then
        add(x, y, rimColor, math.floor((30 + 70 * x / W) * fade * rimScale * catch))
      end
      if m == "tooth" then add(x, y, TEETH_LIGHT, 90) end
      if m == "fleshpupil" then add(x, y, EYE, 230) end
      if m == "ringeye" then add(x, y, GOLD, 200) end
      if m == "great" then add(x, y, GOLD, 70) end
    end
  end
end
-- Open eyes glint a little onto the flesh over and under them
for _, e in ipairs(fleshEyes) do
  if e[3] == 1 then
    for _, o in ipairs({ { 0, -1 }, { 1, -1 } }) do
      if get(e[1] + o[1], e[2] + o[2]) == "flesh" then add(e[1] + o[1], e[2] + o[2], EYE, 40) end
    end
  end
end

-- The mask: when each texel comes out of the haze, the middle head's top first, spreading out and down along soft wandering fronts
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local d = math.abs(x + 0.5 - MX) / MX
    local t = 0.70 * d + 0.18 * (y / (H - 1)) + (vnoise(x / 9, y / 7, 5) - 0.5) * 0.22 + (vnoise(x / 3, y / 3, 9) - 0.5) * 0.05
    mask[y][x] = clamp(math.floor(t * 255 + 0.5), 3, 247)
  end
end

-- A bank of the haze, the east one as drawn; the west one is its mirror. Thick down to the sea and toward the middle, where its edge is torn, thinning
-- to its outer side and its billowed top in flat steps, its tops catching the low sun
local HW, HH = 192, 192
local HAZE_RAMP = { hex("#3A2A33"), hex("#43303A"), hex("#4C3740"), hex("#563E46"), hex("#60464C") }
local HAZE_LIT  = hex("#735652")
local HAZE_STEPS = { 0, 50, 90, 130, 165 }
-- Billows along its top, as round masses of different sizes
local billows = {}
reseed(201)
local bx = -12
while bx < HW + 12 do
  local r = 18 + rand() * 24
  billows[#billows + 1] = { bx, 64 + rand() * 24 - r * 0.3, r }
  bx = bx + r * (0.9 + rand() * 0.5)
end
-- Its levels are flat steps of alpha whose edges wander by noise, so it lies in layers rather than a dithered screen
local bank = {}
for y = 0, HH - 1 do
  bank[y] = {}
  local edge = HW - 8 - vnoise(0.5, y / 12, 21) * 36 - vnoise(1.5, y / 5, 22) * 10
  for x = 0, HW - 1 do
    local inside = 0
    for _, b in ipairs(billows) do
      local d = math.sqrt((x - b[1]) ^ 2 + ((y - b[2]) * 1.3) ^ 2)
      inside = math.max(inside, clamp((b[3] - d) / 14, 0, 1))
    end
    local under = clamp((y - 68) / 16, 0, 1)
    local density = math.max(inside, under)
    density = density * clamp((edge - x) / 28, 0, 1)
    density = density * clamp(x / 60, 0, 1)
    density = density * (0.62 + 0.38 * clamp(y / HH, 0, 1)) * (0.8 + 0.4 * vnoise(x / 22, y / 16, 25))
    local level = density * (#HAZE_STEPS - 1) + (vnoise(x / 5, y / 4, 26) - 0.5) * 0.7
    bank[y][x] = clamp(math.floor(level + 0.5), 0, #HAZE_STEPS - 1)
  end
end

local function sheet(fill)
  local img = Image(W, H, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y = 0, H - 1 do
    for x = 0, W - 1 do
      local c = fill(x, y)
      if c ~= nil then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], c[4])) end
    end
  end
  return img
end

local function save(img, name)
  local sprite = Sprite(W, H, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

save(sheet(function(x, y) return body[y][x] end), "shores_vision")
save(sheet(function(x, y) return light[y][x] end), "shores_vision_glow")
save(sheet(function(x, y) return { 255, 255, 255, mask[y][x] } end), "shores_vision_mask")

local hazeImage = Image(HW, HH, ColorMode.RGB)
hazeImage:clear(pc.rgba(0, 0, 0, 0))
for y = 0, HH - 1 do
  for x = 0, HW - 1 do
    local step = bank[y][x]
    if step > 0 then
      local c = HAZE_RAMP[clamp(step + (hash(x, y, 27) < 0.2 and -1 or 0), 1, #HAZE_RAMP)]
      if y > 0 and bank[y - 1][x] == 0 then c = HAZE_LIT end
      hazeImage:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], HAZE_STEPS[step + 1]))
    end
  end
end
local hazeSprite = Sprite(HW, HH, ColorMode.RGB)
hazeSprite.cels[1].image = hazeImage
hazeSprite:saveAs(out .. "/shores_vision_haze.png")
hazeSprite:close()

if previewPath then
  -- The body blended over the sky's colour and its light added, as the game draws it
  local SKY = hex("#2A1429")
  local img = sheet(function(x, y)
    local r, g, b = SKY[1], SKY[2], SKY[3]
    -- The sunset band low down
    local low = clamp((y - 70) / 50, 0, 1)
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
  end)
  local sprite = Sprite(W, H, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(previewPath)
  sprite:close()
end
