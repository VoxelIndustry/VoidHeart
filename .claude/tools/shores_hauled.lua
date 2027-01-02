-- Draws the world hauled in on the Shores' horizon: a taken world torn out whole and held aloft, seen far off as a dark mass against the sunset haze.
-- Its land on top, with the shapes of what stood on it, and under it the world's own layers, banded and tapering to a torn point, a few clods and roots
-- hanging from it. Three worlds, a row each: a dungeon's ruins with a broken tower, a Daedalus district's stepped blocks, and overworld hills with trees
-- and a house. Then one for each land of a conquest, in the order of its enum: frozen, volcanic, drowned, verdant, highland and arid, told apart by their
-- outline first and their colours after, and without a lit window on any of them.
-- Three sheets of the same layout: the body, blended over the sky in its far colours (the game darkens it while it is near); its light, added over it,
-- a few lit windows and the low sun catching its east edges (screen left, as the strand faces south); and the mask, whose alpha says when each texel
-- comes out of the haze, its heart first and its torn edges last, so it fades from its edges. And a bank of haze it rises out of, and a chain's links.
-- Params: out=<dir> (textures/environment), optional preview=<png> for the three bodies with their light added, over the sky's colour
local out = app.params["out"]
local previewPath = app.params["preview"]
local pc = app.pixelColor

local W, H = 128, 64
local WORLDS, LANDS = 3, 6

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

-- Each land's own colours, as far off and as hazed
local function ramp(...) local t = {} for i, h in ipairs({ ... }) do t[i] = hex(h) end return t end
local OWN = {
  [3] = { land = ramp("#7C8799", "#8893A4", "#96A1B0"), soil = ramp("#5E687B", "#687285"), rock = ramp("#566178", "#647088", "#748198", "#8894A8"),
          layers = { ramp("#4B5468", "#525B70"), ramp("#586378", "#616C82"), ramp("#444C60", "#4B5468"), ramp("#606B80", "#69748A") }, raw = ramp("#6F7C92", "#7C899E"),
          hangs = ramp("#7C8AA2", "#909DB3"), snow = ramp("#9DABBD", "#AEBBCA") },
  [4] = { land = ramp("#2A2428", "#302A2D", "#373033"), soil = ramp("#2C2225", "#33272A"), rock = ramp("#272126", "#2E272B", "#352D31", "#3D3438"),
          layers = { ramp("#2E262B", "#342B30"), ramp("#3A2C2F", "#413235"), ramp("#282126", "#2E272B"), ramp("#402E2F", "#473435") }, raw = ramp("#4E3030", "#583634"),
          hangs = ramp("#332A2E", "#3A3034"), fire = ramp("#A84A28", "#C45C2C") },
  [5] = { land = ramp("#33505F", "#3A5968", "#426272"), soil = ramp("#2C4452", "#324C5A"), rock = ramp("#3C4450", "#444C58", "#4C5460", "#545C68"),
          layers = { ramp("#2F4250", "#354958"), ramp("#3A4450", "#414C58"), ramp("#2B3A48", "#314150"), ramp("#434C56", "#4A545E") }, raw = ramp("#4A5660", "#535F69"),
          hangs = ramp("#3A5A50", "#42645A"), falls = ramp("#5A7C8C", "#6C8E9C", "#82A2AE") },
  [6] = { land = ramp("#33422F", "#3A4A34", "#42533A"), soil = ramp("#3A3530", "#423C35"), rock = ramp("#2C3B2A", "#35462F", "#3F5236", "#4A5F3E"),
          layers = { ramp("#453C3E", "#4D4344"), ramp("#524746", "#5A4E4C"), ramp("#3E373A", "#463E40"), ramp("#5A4C48", "#62534E") }, raw = ramp("#54463F", "#5C4E46"),
          hangs = ramp("#3C4F34", "#465B3C"), wood = ramp("#3E3430", "#463B35") },
  [7] = { land = ramp("#5A5454", "#635C5B", "#6C6563"), soil = ramp("#4C4446", "#544B4D"), rock = ramp("#4E484C", "#585154", "#635B5D", "#6E6667"),
          layers = { ramp("#4A4246", "#52494D"), ramp("#5A5153", "#63595B"), ramp("#443C41", "#4C4448"), ramp("#61575A", "#6A6062") }, raw = ramp("#645758", "#6D6061"),
          hangs = ramp("#4C4446", "#564D4F"), snow = ramp("#A09A9E", "#B0AAAC") },
  [8] = { land = ramp("#8A6C4C", "#957656", "#A08160"), soil = ramp("#7A5A44", "#84634B"), rock = ramp("#744E3E", "#805845", "#8C634C", "#987056"),
          layers = { ramp("#6E4A3E", "#775144"), ramp("#87624A", "#906A51"), ramp("#63443C", "#6C4B41"), ramp("#956F52", "#9E785A") }, raw = ramp("#8A604A", "#946A52"),
          hangs = ramp("#70503F", "#7A5846"), falls = ramp("#8E7052", "#9C7E5E", "#AA8C6A") },
}

local WINDOW = hex("#FFB45C")
local FIRE   = hex("#FF6A2A")
local RIM    = hex("#E2A574")

-- Materials per texel of one world, then its sheets
local function blank()
  local m = {}
  for y = 0, H - 1 do m[y] = {} end
  return m
end

-- What makes one land's outline its own, over it and hanging from it
local function own(index, s, mat, lights, surface, depth, left, right, set)
  local function on(x) return surface[clamp(x, left, right)] end
  local function under(x) return math.min(H - 2, surface[x] + depth[x]) end
  -- A peak: half so wide at its foot as told, its tip leaning, its flanks broken by noise
  local function peak(x0, half, high, lean, m, tip)
    for up = 0, high do
      local t = up / high
      local mid = x0 + lean * t
      local wide = half * (1 - t) ^ 0.9 + (vnoise(up / 3, x0, s + 20) - 0.5) * 2.2 * (1 - t)
      for x = math.floor(mid - wide + 0.5), math.floor(mid + wide + 0.5) do
        if x >= left and x <= right then set(x, on(math.floor(x0)) - up, (tip and t > tip + (hash(x, 31, s) - 0.5) * 0.14) and "snow" or m) end
      end
    end
    for x = math.floor(x0 - half), math.floor(x0 + half) do
      if x >= left and x <= right then for y = on(math.floor(x0)), on(x) do set(x, y, m) end end
    end
  end
  local function crown(cx, cy, rx, ry)
    for yy = -ry, ry do
      for xx = -rx - 1, rx + 1 do
        local wander = (hash((cx + xx) // 2, (cy + yy) // 2, s + 24) - 0.5) * 0.35
        if (xx / (rx + 0.3)) ^ 2 + (yy / (ry + 0.3)) ^ 2 <= 1 + wander then set(cx + xx, cy + yy, "rock") end
      end
    end
  end
  local function hang(x, long, m, wide)
    if x < left or x > right then return end
    for y = under(x), under(x) + long do
      local w = math.max(0, math.floor((wide or 0) * (1 - (y - under(x)) / (long + 1)) + 0.5))
      for xx = x - w, x + w do if mat[clamp(y, 0, H - 1)][clamp(xx, 0, W - 1)] == nil then set(xx, y, m) end end
    end
  end
  -- What pours over its edge, thinning as it falls
  local function pour(x0, x1, long)
    for x = x0, x1 do
      local reach = long * (0.7 + 0.3 * hash(x, 41, s))
      for y = on(x0), math.min(H - 2, math.floor(on(x0) + reach)) do
        if hash(x, y // 3, s + 42) > 0.25 + 0.75 * (y - on(x0)) / reach - 0.2 then set(x, y, "falls") end
      end
    end
  end
  if index == 3 then
    peak(30, 6, 17, 5, "rock", 0.55); peak(40, 5, 24, 4, "rock", 0.5); peak(48, 4, 13, 5, "rock", 0.5)
    peak(78, 5, 15, -4, "rock", 0.5); peak(86, 6, 20, -6, "rock", 0.5); peak(103, 4, 9, 3, "rock", 0.5); peak(64, 7, 5, 0, "rock", 0.3)
    for i = 0, 13 do hang(math.floor(left + 5 + (right - left - 10) * (i + hash(i, 7, s)) / 14), 3 + math.floor(hash(i, 8, s) * 8), "hangs", 0.9) end
  elseif index == 4 then
    peak(62, 32, 23, 0, "rock")
    for x = 57, 67 do for y = 0, H - 1 do if y < on(62) - 18 + math.abs(x - 62) // 3 then mat[y][x] = nil end end end
    for x = 58, 66 do set(x, on(62) - 18 + math.abs(x - 62) // 3, "fire"); lights[#lights + 1] = { x, on(62) - 18 + math.abs(x - 62) // 3, 230 } end
    peak(98, 9, 8, 0, "rock"); peak(24, 7, 6, 0, "rock")
    local function run(x, y, to, slope)
      while y < to do
        set(math.floor(x), y, "fire"); lights[#lights + 1] = { math.floor(x), y, 205 }
        if hash(y, math.floor(x), s) < 0.6 then set(math.floor(x) + 1, y, "fire"); lights[#lights + 1] = { math.floor(x) + 1, y, 150 } end
        x = x + slope * (0.4 + 1.1 * hash(y, 51, s)); y = y + 1
      end
    end
    run(65, on(62) - 17, on(80) + 1, 0.85); run(58, on(62) - 16, on(50) - 3, -0.7)
    for i, x in ipairs({ 40, 57, 74, 91 }) do
      local long = 5 + math.floor(hash(i, 52, s) * 6)
      hang(x, long, "fire", 0)
      for y = under(x) - 7, under(x) + long do
        if y < H - 2 and hash(x, y, s + 53) < 0.85 then set(x, y, "fire"); lights[#lights + 1] = { x, y, math.max(60, 210 - 14 * math.max(0, y - under(x))) } end
      end
    end
    for i = 0, 3 do hang(math.floor(left + 12 + 24 * i + 6 * hash(i, 9, s)), 3, "hangs", 1.2) end
  elseif index == 5 then
    -- A level sea to its edges, the tops of what it covers standing out of it aslant
    local function tower(x0, wide, high, lean)
      for up = 0, high do
        local from = x0 + math.floor(lean * up / high + 0.5)
        for x = from, from + wide do set(x, on(x0) - up, "rock") end
      end
      local top = x0 + lean
      for x = top, top + wide, 2 do set(x, on(x0) - high - 1, "rock") end
    end
    tower(34, 5, 15, 3); tower(50, 3, 8, -2); tower(84, 6, 11, -3); tower(100, 3, 5, 1)
    for x = 60, 74 do
      local t = (x - 67) / 7.5
      local y = on(x) - math.floor(9 * math.sqrt(math.max(0, 1 - t * t)) + 0.5)
      for yy = y, y + 2 do set(x, yy, "rock") end
      if x <= 61 or x >= 73 then for yy = y, on(x) do set(x, yy, "rock") end end
    end
    pour(left, left + 5, 30); pour(right - 6, right, 33); pour(left + 24, left + 26, 26); pour(76, 79, 34)
    for i = 0, 7 do hang(math.floor(left + 10 + (right - left - 20) * (i + hash(i, 7, s)) / 8), 2 + math.floor(hash(i, 8, s) * 5), "hangs", 0) end
  elseif index == 6 then
    for i = 0, 15 do
      local x = math.floor(left + 4 + (right - left - 8) * (i + 0.6 * hash(i, 61, s)) / 16)
      local r = 4 + math.floor(hash(i, 62, s) * 3)
      crown(x, on(x) - 2 - math.floor(hash(i, 63, s) * 3), r, 3 + math.floor(hash(i, 64, s) * 2))
    end
    local function great(x, high, rx, ry, thick)
      for y = on(x) - high, on(x) do for xx = x - thick, x + thick do set(xx, y, "wood") end end
      crown(x - rx // 2, on(x) - high + 1, rx * 2 // 3, ry - 1); crown(x + rx // 2, on(x) - high, rx * 2 // 3, ry - 1); crown(x, on(x) - high - 2, rx, ry)
    end
    great(56, 17, 14, 5, 1); great(92, 11, 8, 4, 1)
    for i = 0, 17 do hang(math.floor(left + 3 + (right - left - 6) * (i + hash(i, 7, s)) / 18), 3 + math.floor(hash(i, 8, s) ^ 2 * 14), "hangs", 0) end
  elseif index == 7 then
    peak(28, 11, 14, 2, "rock", 0.72); peak(46, 13, 25, -2, "rock", 0.66); peak(62, 11, 18, 3, "rock", 0.72); peak(82, 14, 22, 1, "rock", 0.68); peak(102, 9, 11, -2, "rock", 0.78)
    for i = 0, 8 do hang(math.floor(left + 8 + (right - left - 16) * (i + hash(i, 7, s)) / 9), 2 + math.floor(hash(i, 8, s) * 5), "hangs", 1.6) end
  else
    local function butte(x0, x1, high, steps)
      for up = 0, high do
        local out = (up > high - 2) and 0 or math.floor((1 - up / high) * steps + 0.5)
        for x = x0 - out, x1 + out do
          if x >= left and x <= right then for y = on((x0 + x1) // 2) - up, on(x) do if mat[y][x] == nil then set(x, y, (up % 6 < 2) and "soil" or "rock") end end end
        end
      end
    end
    butte(22, 34, 13, 4); butte(40, 45, 19, 3); butte(74, 92, 16, 5); butte(98, 102, 9, 3)
    -- An arch worn through the narrow end of the wide one
    for y = on(83) - 9, on(83) - 1 do
      local half = (y < on(83) - 7) and 1 or 3
      for x = 78 - half, 78 + half do mat[y][x] = nil end
    end
    for x = 48, 70 do
      local high = math.floor(3.5 * math.max(0, math.sin((x - 48) / 11 * math.pi)) ^ 0.8 * (x < 59 and 1 or 0) + 2.5 * math.max(0, math.sin((x - 58) / 13 * math.pi)) + 0.5)
      for y = on(x) - high, on(x) do set(x, y, "land") end
    end
    pour(left, left + 2, 20); pour(54, 55, 32); pour(right - 3, right - 2, 24); pour(70, 70, 30)
    for i = 0, 4 do hang(math.floor(left + 14 + 20 * i + 6 * hash(i, 9, s)), 2 + math.floor(hash(i, 8, s) * 3), "hangs", 1.4) end
  end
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
  if index == 5 then
    for x = left, right do surface[x] = 28 end
  elseif index >= 3 then
    for x = left, right do surface[x] = surface[x] + 2 end
  end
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
  if index >= 3 then
    own(index, s, mat, lights, surface, depth, left, right, set)
    return mat, lights, surface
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
local function sheetRows() local t = {} for y = 0, H * (WORLDS + LANDS) - 1 do t[y] = {} end return t end
body, light, mask = sheetRows(), sheetRows(), sheetRows()

for index = 0, WORLDS + LANDS - 1 do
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
        local tints = OWN[index]
        if tints ~= nil and m == "layer" then
          local into = y - surface[x] - 4 + (vnoise(x / 9, y / 6, s + 3) - 0.5) * 3
          c = tints.layers[clamp(math.floor(into / 5) % #tints.layers + 1, 1, #tints.layers)][(hash(x, y, s + 4) < 0.3) and 2 or 1]
        elseif tints ~= nil then
          local of = tints[m]
          -- Rock is lighter on the side the sun stands on, its faces a few texels broad
          local lean = (m == "rock") and ((solid(x - 3, y) and 0 or 0.8) - (solid(x + 3, y) and 0 or 0.6) + (vnoise(x / 3, y / 4, s + 8) - 0.5) * 1.6) or 0
          c = pick(of, (#of + 1) / 2 + shade * 0.6 + lean)
        elseif m == "built" then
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
        body[row + y][x] = { c[1], c[2], c[3], (m == "falls") and 170 or BODY_ALPHA }
        -- The low sun east of it catches its east edges and its tops a little, every other texel or so, so it reads as light and not an outline
        local catch = 0.6 + 0.4 * hash(x, y, s + 5)
        local lit = 0
        if not solid(x - 1, y) then lit = math.max(lit, 75 * catch) elseif not solid(x - 2, y) then lit = math.max(lit, 25 * catch) end
        if not solid(x, y - 1) and (m == "built" or m == "land" or m == "rock" or m == "snow") then lit = math.max(lit, (45 - 30 * x / W) * catch) end
        if lit > 0 then light[row + y][x] = { RIM[1], RIM[2], RIM[3], math.floor(lit) } end
      end
    end
  end
  -- Each window two texels square, so it still shows once the world is drawn smaller than its sheet, with a dim glow round it
  for _, l in ipairs(lights) do
    local x, y = l[1], l[2]
    -- A land's own fire, a texel each, with a dim glow beside it
    if l[3] ~= nil then
      for dx = -1, 1 do
        local a = dx == 0 and l[3] or l[3] // 5
        local cur = solid(x + dx, y) and light[row + y][x + dx]
        if solid(x + dx, y) and (not cur or cur[4] < a) then light[row + y][x + dx] = { FIRE[1], FIRE[2], FIRE[3], a } end
      end
      goto continue
    end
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
    ::continue::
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

local SH = H * (WORLDS + LANDS)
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
