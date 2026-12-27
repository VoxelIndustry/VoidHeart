-- The kindling beam, the light a star throws on its nursery and the plasma it flares with. Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures" --script .claude/tools/star_fx_textures.lua
-- kindling_beam: the violet winding round cores of 2, 4 and 6 pixels, each the whole way round (24, 32 and 40 wide), then the amber core (16 wide).
-- fang_trail: a Stellar Fang's trail at four ages, the youngest first, 8 pixels high each: its dark edges, then what burns inside them.
-- fang_strike: a strike's cross at each of its five ticks, 16 wide each: its dark edge over what burns inside it. fang_glow: a soft light in flat steps.
-- sun_core, sun_jacket: a Furious Sun Mouth's beam, its solid middle and the torn fire round it, both closing over every edge with the beam running down.
-- sun_splash: where it lands at each of its four frames, 48 wide each: its edge over what burns inside it.
-- Every tile closes over its top and bottom. star_mouth.fsh works the winding out again by the same rule as winding() for the stretch under the glass.

local pc = app.pixelColor
local dir = (app.params["dir"] or "src/main/resources/assets/voidheart/textures") .. "/entity/star"
os.execute('mkdir "' .. dir:gsub("/", "\\") .. '" 2>nul')

local function hex(s, a)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), a or 255)
end

local function noise(x, y, seed)
  local n = (x * 374761393 + y * 668265263 + seed * 1442695040) % 4294967296
  n = ((n ~ (n >> 13)) * 1274126177) % 4294967296
  return ((n ~ (n >> 16)) % 1000) / 1000
end

local VIOLET = { hex("#5A22C0"), hex("#8C4CF0"), hex("#C8A0FF") }
local AMBER  = { hex("#E07A1E"), hex("#F6A83A"), hex("#FFD980"), hex("#FFF4CC") }

local function image(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function beam()
  local img = image(128, 16)
  local left = 0
  for _, side in ipairs({ 6, 8, 10 }) do
    local round = side * 4
    for u = 0, round - 1 do
      for v = 0, 15 do
        local at = (v + math.floor(u * 16 / round)) % 8
        if at < 2 then img:drawPixel(left + u, v, VIOLET[at == 0 and 3 or noise(u, v, 3) < 0.35 and 1 or 2]) end
      end
    end
    left = left + round
  end
  for x = 0, 15 do
    for y = 0, 15 do
      -- Streaks running down it, closing over the tile
      local n = noise(x, math.floor(y / 4), 7) * 0.6 + noise(x, y, 8) * 0.4
      img:drawPixel(96 + x, y, AMBER[n < 0.18 and 1 or n < 0.45 and 2 or n < 0.75 and 3 or 4])
    end
  end
  return img
end

-- Across, its alpha falls off in flat steps either side of the middle
local function glow()
  local img = image(16, 16)
  local steps = { 0, 14, 28, 46, 66, 90, 118, 150 }
  for x = 0, 15 do
    for y = 0, 15 do
      local a = steps[1 + math.min(x, 15 - x)]
      img:drawPixel(x, y, pc.rgba(255, 255, 255, a))
    end
  end
  return img
end

-- Speckled light, for whatever stone it is laid on
local function light()
  local img = image(16, 16)
  for x = 0, 15 do
    for y = 0, 15 do
      local n = noise(math.floor(x / 2), math.floor(y / 2), 9) * 0.6 + noise(x, y, 10) * 0.4
      img:drawPixel(x, y, pc.rgba(255, 255, 255, n < 0.3 and 170 or n < 0.65 and 210 or 255))
    end
  end
  return img
end

local function plasma()
  local img = image(16, 16)
  for x = 0, 15 do
    for y = 0, 15 do
      local n = noise(math.floor(x / 2), math.floor(y / 2), 13) * 0.55 + noise(x, y, 14) * 0.45
      -- Darker toward red, so no star's colour greys in it
      local g = n < 0.25 and 196 or n < 0.55 and 224 or n < 0.8 and 242 or 255
      img:drawPixel(x, y, pc.rgba(math.min(255, g + 28), g, g, 255))
    end
  end
  return img
end

local WHITE = pc.rgba(255, 255, 255, 255)

-- How wide the burning part is at each age, and how many of its pixels are eaten out of it
local TRAIL = { { 2, 0 }, { 2, 0.05 }, { 1, 0.16 }, { 1, 0.5 } }

local function trail()
  local img = image(64, 64)
  for age, stage in ipairs(TRAIL) do
    local top = (age - 1) * 16
    for x = 0, 63 do
      -- Runs of a few pixels bulge or thin on one side or the other
      local run = noise(math.floor(x / 3), age, 21)
      local over = run < 0.25 and 1 or 0
      local under = run > 0.72 and 1 or 0
      local from = 4 - math.floor((stage[1] + 1) / 2) - over
      local to = from + over + stage[1] - 1 + under
      if noise(math.floor(x / 2), age, 22) >= stage[2] then
        for y = from, to do img:drawPixel(x, top + 8 + y, WHITE) end
      end
      if noise(math.floor(x / 2), age, 23) >= stage[2] * 1.3 then
        for y = math.max(0, from - 1), math.min(7, to + 1) do img:drawPixel(x, top + y, WHITE) end
      end
    end
  end
  return img
end

-- Each frame's arms: where along them they burn, how far they reach, how far out they are three pixels thick, and how far the short ones between them reach.
-- The first is a fang's spark as it rises too, so it is the same all round; later ones have an arm or two shorter than the rest
local STRIKE = { { 0, 2, 0, 0 }, { 0, 6, 1, 3 }, { 2, 7, 0, 4 }, { 4, 7, -1, 0 }, { 6, 7, -1, 0 } }

local function strike()
  local img = image(80, 32)
  for frame, arms in ipairs(STRIKE) do
    local left = (frame - 1) * 16
    local lit = {}
    for x = 0, 14 do
      for y = 0, 14 do
        local dx, dy = math.abs(x - 7), math.abs(y - 7)
        local along, aside = math.max(dx, dy), math.min(dx, dy)
        local short = frame > 1 and ((dx > dy and x < 7) or (dy > dx and y > 7)) and 1 or 0
        local arm = aside <= (along <= arms[3] + 1 and arms[3] or 0) and along >= arms[1] and along <= arms[2] - short
        local between = dx == dy and dx >= 2 and dx <= arms[4]
        if arm or between then lit[y * 16 + x] = true end
      end
    end
    for x = 0, 15 do
      for y = 0, 15 do
        if lit[y * 16 + x] then
          img:drawPixel(left + x, 16 + y, WHITE)
          for ax = math.max(0, x - 1), math.min(15, x + 1) do
            for ay = math.max(0, y - 1), math.min(15, y + 1) do
              if ax == x or ay == y then img:drawPixel(left + ax, ay, WHITE) end
            end
          end
        end
      end
    end
  end
  return img
end

local function softLight()
  local img = image(16, 16)
  local steps = { { 2.2, 210 }, { 3.7, 130 }, { 5.3, 72 }, { 6.7, 36 }, { 7.9, 14 } }
  for x = 0, 15 do
    for y = 0, 15 do
      local away = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
      for _, step in ipairs(steps) do
        if away <= step[1] then
          img:drawPixel(x, y, pc.rgba(255, 255, 255, step[2]))
          break
        end
      end
    end
  end
  return img
end

-- Long streaks, no two beside each other alike
local function sunCore()
  local img = image(32, 32)
  for x = 0, 31 do
    local off = math.floor(noise(x, 1, 31) * 32)
    for y = 0, 31 do
      local n = noise(x, math.floor(((y + off) % 32) / 8), 32) * 0.75 + noise(x, y, 33) * 0.25
      local g = n < 0.22 and 186 or n < 0.5 and 216 or n < 0.75 and 238 or 255
      img:drawPixel(x, y, pc.rgba(math.min(255, g + 24), g, g, 255))
    end
  end
  return img
end

-- Tongues lying along the beam, each two or three pixels wide at its head and one at its tail
local function sunJacket()
  local img = image(32, 32)
  for tongue = 0, 17 do
    local left = tongue * 13 % 32
    local top = (tongue * 11 + math.floor(noise(tongue, 2, 41) * 5)) % 32
    local long = 9 + math.floor(noise(tongue, 3, 41) * 10)
    for along = 0, long do
      local wide = along < long * 0.25 and 2 or along < long * 0.6 and 3 or along < long * 0.8 and 2 or 1
      local g = 255 - math.floor(along / long * 3) * 22
      for across = 0, wide - 1 do
        img:drawPixel((left + across + (along > long * 0.7 and 1 or 0)) % 32, (top - along) % 32, pc.rgba(math.min(255, g + 20), g, g, 255))
      end
    end
  end
  return img
end

local function sunSplash()
  local img = image(192, 96)
  for frame = 0, 3 do
    for x = 0, 47 do
      for y = 0, 47 do
        local dx, dy = x - 23.5, y - 23.5
        local away = math.sqrt(dx * dx + dy * dy)
        local ray = math.floor((math.atan(dy, dx) / (2 * math.pi) + 0.5) * 26 + frame * 0.5) % 26
        local reach = 13 + noise(ray, frame, 51) * 11 * (ray % 2 == 0 and 1 or 0.3)
        if away < reach then
          img:drawPixel(frame * 48 + x, y, WHITE)
          local g = noise(math.floor(x / 2), math.floor(y / 2), 52 + frame) < 0.4 and 222 or 255
          if away < reach * 0.74 then img:drawPixel(frame * 48 + x, 48 + y, pc.rgba(255, g, g, 255)) end
        end
      end
    end
  end
  return img
end

sunCore():saveAs(dir .. "/sun_core.png")
sunJacket():saveAs(dir .. "/sun_jacket.png")
sunSplash():saveAs(dir .. "/sun_splash.png")
beam():saveAs(dir .. "/kindling_beam.png")
glow():saveAs(dir .. "/kindling_glow.png")
light():saveAs(dir .. "/star_light.png")
plasma():saveAs(dir .. "/star_plasma.png")
trail():saveAs(dir .. "/fang_trail.png")
strike():saveAs(dir .. "/fang_strike.png")
softLight():saveAs(dir .. "/fang_glow.png")
