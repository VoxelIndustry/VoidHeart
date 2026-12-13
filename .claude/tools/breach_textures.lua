-- Draws the block textures of a breach's flesh: raw flesh, gristle, bone growth, membrane, and its ribs' sinew and bone, each in weighted random
-- variants that tile seamlessly, in the research map's flesh palette.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] \
--     [--script-param "preview=<folder>"] --script ".claude/tools/breach_textures.lua"
-- out writes elsewhere than the mod's block textures; preview also draws 10 x 10 block samples of each surface, its variants laid at random by weight.
-- Keep the weights here matching InvasionDatagen.
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/block"
local PREVIEW = app.params["preview"]
local pc = app.pixelColor

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end
local function ramp(list, a)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h, a) end
  return colors
end

local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end

-- Value noise on a 16 pixel torus, so every texture tiles: lattice of `cells` a side, smoothly interpolated
local function torusNoise(seed, cells)
  local r = random(seed)
  local grid = {}
  for i = 0, cells * cells - 1 do grid[i] = r() end
  local size = 16 / cells
  return function(x, y)
    local fx, fy = x / size, y / size
    local x0, y0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - x0, fy - y0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local function at(gx, gy) return grid[(gx % cells) + (gy % cells) * cells] end
    local a = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * tx
    local b = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * tx
    return a + (b - a) * ty
  end
end

-- Lumps: jittered points on the torus, giving for a pixel its distance to the nearest and second nearest, and the nearest's index
local function lumps(seed, count)
  local r = random(seed)
  local points = {}
  for i = 1, count do points[i] = { r() * 16, r() * 16 } end
  return function(x, y)
    local best, second, index = 99, 99, 1
    for i, p in ipairs(points) do
      local dx = math.abs(x + 0.5 - p[1]); dx = math.min(dx, 16 - dx)
      local dy = math.abs(y + 0.5 - p[2]); dy = math.min(dy, 16 - dy)
      local d = math.sqrt(dx * dx + dy * dy)
      if d < best then second = best; best = d; index = i
      elseif d < second then second = d end
    end
    return best, second, index, points[index]
  end
end

local function pick(pal, t)
  local i = math.floor(math.max(0, math.min(0.999, t)) * #pal) + 1
  return pal[i]
end

-- A stroke wandering from (x, y) along (dx, dy), wrapping round the tile, so veins and fibres run across block edges without lining up
local function walk(img, r, x, y, length, dx, dy, wobble, color)
  for _ = 1, length do
    img:drawPixel(math.floor(x) % 16, math.floor(y) % 16, color)
    x = x + dx + (r() - 0.5) * wobble
    y = y + dy + (r() - 0.5) * wobble
  end
end

local outputs = {}
local function save(name, img, weight)
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
  table.insert(outputs, { name = name, img = img, weight = weight or 1 })
end

-- Flesh, dark to light, after MawFlesh: crease, speck, four bodies, lit, shine
local FLESH = ramp({ "2A1218", "3E1C24", "54242D", "5E2A33", "6B3038", "72363F", "7A3E46", "8C4C55" })
local SHINE = hex("A4626A")
local VEIN = hex("4A0C14")

-- Gristle, from stone: pale cartilage with fibres running across it, a darker seam here and there
local GRISTLE = ramp({ "5A3A40", "6E5056", "8A6A6C", "9C7C7C", "B08E8A", "C4A49C", "D8BCB0" })
local function gristle(name, seed, weight)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  local fibre = torusNoise(seed + 2, 4)
  local r = random(seed + 6)
  for y = 0, 15 do
    for x = 0, 15 do
      local t = 0.5 + (n(x, y) - 0.5) * 0.7 + (fibre(x, y) - 0.5) * 0.3 + (r() - 0.5) * 0.12
      img:drawPixel(x, y, pick({ GRISTLE[3], GRISTLE[4], GRISTLE[5], GRISTLE[6] }, t))
    end
  end
  -- Fibres across it, pale and dark, and now and then a seam
  for _ = 1, 5 do
    walk(img, r, r(16), r(16), 4 + r(6), 1, 0, 0.7, r(2) == 0 and GRISTLE[7] or GRISTLE[3])
  end
  if r(2) == 0 then walk(img, r, r(16), r(16), 5 + r(5), 1, (r() - 0.5) * 0.6, 0.6, GRISTLE[2]) end
  save(name, img, weight)
end

-- Bone grown from wood: ivory with a lengthwise grain, pitted with dark marrow pores
local BONE = ramp({ "5A5246", "7E766A", "948A76", "A49A88", "B4AA94", "C8BEA8" })
local MARROW = ramp({ "3A1E1E", "5A2A28" })
local function bone(name, seed, weight)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  local grain = torusNoise(seed + 1, 4)
  local r = random(seed + 7)
  local pores = {}
  for i = 1, 2 do pores[i] = { r(16), r(16), r(2) } end
  for y = 0, 15 do
    for x = 0, 15 do
      local lines = math.sin((x + grain(x, y) * 3) * 1.2) * 0.14
      local t = 0.55 + (n(x, y) - 0.5) * 0.6 + lines
      img:drawPixel(x, y, pick({ BONE[2], BONE[3], BONE[4], BONE[5], BONE[6] }, t))
    end
  end
  for _, p in ipairs(pores) do
    local x, y = p[1], p[2]
    img:drawPixel(x, y, MARROW[1])
    if p[3] == 1 then img:drawPixel(x, (y + 1) % 16, MARROW[2]) end
  end
  save(name, img, weight)
end

-- Membrane, from glass: a thin pink caul you see through, laced with veins
local CAUL = ramp({ "B8747E", "C88A90", "D8A0A4" }, 120)
local CAUL_VEIN = ramp({ "9A3440", "B04E58" }, 190)
local function membrane(name, seed, weight)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, pick(CAUL, n(x, y)))
    end
  end
  -- A vein crossing it and a thinner one branching off
  local r = random(seed + 9)
  local angle = r() * math.pi * 2
  local x, y = r(16), r(16)
  walk(img, r, x, y, 12, math.cos(angle), math.sin(angle), 0.8, CAUL_VEIN[1])
  walk(img, r, x + math.cos(angle) * 5, y + math.sin(angle) * 5, 6, math.cos(angle + 1.2), math.sin(angle + 1.2), 0.9, CAUL_VEIN[2])
  save(name, img, weight)
end

-- A rib's sinew: red muscle in fibres along the rib, a pale tendon running through
local SINEW = ramp({ "3E1220", "52182A", "6B2030", "7A2636", "8A2E3C", "A23E48" })
local TENDON = ramp({ "A88A84", "C8A098" })
local function sinew(name, seed, weight)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  local fibre = torusNoise(seed + 2, 8)
  for y = 0, 15 do
    for x = 0, 15 do
      local t = 0.5 + (n(x, y) - 0.5) * 0.6 + (fibre(x, y) - 0.5) * 0.3
      img:drawPixel(x, y, pick({ SINEW[2], SINEW[3], SINEW[4], SINEW[5] }, t))
    end
  end
  -- Fibres running along it, dark and light, and a pale tendon
  local r = random(seed + 4)
  for _ = 1, 6 do
    walk(img, r, r(16), r(16), 4 + r(7), 0, 1, 0.5, r(4) == 0 and SINEW[6] or SINEW[1])
  end
  if r(2) == 0 then
    walk(img, r, r(16), r(16), 8, (r() - 0.5) * 0.3, 1, 0.4, TENDON[1])
  end
  save(name, img, weight)
end

-- A rib's bare bone: smooth ivory with faint ridges along it
local RIB = ramp({ "7E7462", "948A76", "AEA48E", "C2B8A0", "D4CAB4", "E2D8C2" })
local function ribBone(name, seed, weight)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  local ridge = torusNoise(seed + 3, 4)
  local r = random(seed + 8)
  for y = 0, 15 do
    for x = 0, 15 do
      local lines = math.sin((x + ridge(x, y) * 3) * 1.3) * 0.16
      local t = 0.6 + (n(x, y) - 0.5) * 0.45 + lines
      img:drawPixel(x, y, pick({ RIB[2], RIB[3], RIB[4], RIB[5], RIB[6] }, t))
    end
  end
  for _ = 1, 2 do
    local x, y = r(16), r(16)
    img:drawPixel(x, y, RIB[1])
  end
  save(name, img, weight)
end

gristle("breach_gristle_0", 51, 3)
gristle("breach_gristle_1", 63, 3)
gristle("breach_gristle_2", 77, 2)
bone("breach_bone_0", 81, 3)
bone("breach_bone_1", 93, 3)
bone("breach_bone_2", 107, 2)
membrane("breach_membrane_0", 111, 2)
membrane("breach_membrane_1", 117, 2)
membrane("breach_membrane_2", 119, 1)
sinew("rib_sinew_0", 121, 2)
sinew("rib_sinew_1", 133, 2)
sinew("rib_sinew_2", 137, 1)
ribBone("rib_bone_0", 141, 2)
ribBone("rib_bone_1", 153, 2)

-- An artery, the cord a gathering breach runs from each infestation home: its top over rows 0 to 10, a swollen vessel running north and south, rounded
-- toward its edges at columns 4 and 11 and lit along its crest, ringed every few pixels by a tighter band; its flank over rows 11 to 15, the same
-- vessel seen from the side, lit along the top and shadowed where it meets the ground. Both run off the tile's ends unchanged, so arms join knots.
local ARTERY = ramp({ "2E0A12", "48101C", "621826", "78202E", "8E2A38", "A83A46", "C05058" })
local function artery(name, seed)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  local r = random(seed + 2)
  -- Bands round the cord, where it is pinched a little darker, at rows the same on every block so a run of them stays even
  local band = {}
  for y = 0, 15 do band[y] = (y % 5 == 2) end
  for y = 0, 15 do
    for x = 0, 15 do
      local t
      if y <= 10 then
        -- Across the cord, from its edge to its crest; outside its width the knot's wider box still shows it, so the whole width is cord
        local across = 1 - math.abs(x + 0.5 - 8) / 8
        t = 0.15 + across * 0.75 + (n(x, y) - 0.5) * 0.25
        if band[y] then t = t - 0.22 end
      else
        -- The flank: lit on top, dark down to the ground
        local down = (y - 11) / 4
        t = 0.85 - down * 0.7 + (n(x, y) - 0.5) * 0.2
        if band[x % 16] and x % 5 == 2 then t = t - 0.15 end
      end
      img:drawPixel(x, y, pick(ARTERY, t))
    end
  end
  -- A few thin dark vessels winding along the top
  for _ = 1, 3 do
    local x = 5 + r(6)
    for y = 0, 10 do
      if r(3) ~= 0 then img:drawPixel(x, y, ARTERY[2]) end
      x = math.max(5, math.min(10, x + r(3) - 1))
    end
  end
  -- Wet glints on the crest
  for _ = 1, 3 do img:drawPixel(7 + r(2), r(11), hex("D8707A")) end
  save(name, img, 1)
end
artery("breach_artery", 171)

-- Sheets: flesh and veins are drawn on a 64 pixel torus, four blocks a side, each face showing its part of the sheet by where it stands (SheetTiling),
-- so a stretch of them doesn't repeat every block. Each sheet has several drawings, picked at random face by face, which all keep the same two pixels
-- round every block's edge so any of them meets any other; SheetTextureTest checks they do.
local SHEET = 64
local function sheetKey(x, y) return (math.floor(x) % SHEET) + (math.floor(y) % SHEET) * SHEET end
-- How far a pixel lies inside its block: 0 on its edge, 7 at its middle
local function rim(x, y)
  local lx, ly = math.floor(x) % 16, math.floor(y) % 16
  return math.min(lx, 15 - lx, ly, 15 - ly)
end
-- Value noise on the 64 pixel torus
local function sheetNoise(seed, cells)
  local r = random(seed)
  local grid = {}
  for i = 0, cells * cells - 1 do grid[i] = r() end
  local size = SHEET / cells
  return function(x, y)
    local fx, fy = x / size, y / size
    local x0, y0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - x0, fy - y0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local function at(gx, gy) return grid[(gx % cells) + (gy % cells) * cells] end
    local a = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * tx
    local b = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * tx
    return a + (b - a) * ty
  end
end
local function mix(a, b, t)
  local function channel(f) return math.floor(f(a) + (f(b) - f(a)) * t + 0.5) end
  return pc.rgba(channel(pc.rgbaR), channel(pc.rgbaG), channel(pc.rgbaB), 255)
end
local function saveSheet(name, img)
  local sprite = Sprite(SHEET, SHEET, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
end
-- Raw flesh: soft swellings lit on their upper left, only faintly creased, marbled with thin pale fat and wet glints on a few swellings, the swellings
-- the size they always were. Over the whole sheet, slow patches of bruise and of pallor several blocks across, the same in every drawing so neighbouring
-- blocks always agree in colour. Each drawing lays the swellings out its own way, which needs no matching at a block's edge since it is noise of the same
-- grain and colour, and tints a few swellings lying wholly inside a block bruised, raw or pallid, or pocks them with pores or streaks them with fat. Keep
-- the weights here matching SheetTiling.FLESH_WEIGHTS.
local FLESH_BRUISED = ramp({ "1E0E20", "2C1630", "3A1E3C", "442444", "4E2A4C", "583254", "643A5E", "784A70" })
local FLESH_PALLID = ramp({ "3E1A20", "5C2C34", "74404A", "804A52", "8C545C", "986068", "A66E76", "BA868C" })
local FLESH_RAW = ramp({ "2C0A10", "441018", "5E1822", "6C1E2A", "7A2430", "862A36", "94323E", "AC4450" })
local fleshBruise = sheetNoise(613, 2)
local fleshPallor = sheetNoise(617, 3)
local fleshTone = sheetNoise(619, 4)
local function fleshDrawing(seed, opts)
  local img = Image(SHEET, SHEET, ColorMode.RGB)
  local points = {}
  local pr = random(seed)
  for i = 1, 80 do points[i] = { pr() * SHEET, pr() * SHEET } end
  local function cell(x, y)
    local best, second, nearest = 999, 999, points[1]
    for _, p in ipairs(points) do
      local dx = math.abs(x + 0.5 - p[1]); dx = math.min(dx, SHEET - dx)
      local dy = math.abs(y + 0.5 - p[2]); dy = math.min(dy, SHEET - dy)
      local d = math.sqrt(dx * dx + dy * dy)
      if d < best then second = best; best = d; nearest = p
      elseif d < second then second = d end
    end
    return best, second, nearest
  end
  -- A few swellings well inside their block, tinted
  local tinted = {}
  if opts.accent then
    local inside = {}
    for _, p in ipairs(points) do if rim(p[1], p[2]) >= 5 then table.insert(inside, p) end end
    for _ = 1, opts.accents do
      local p = inside[1 + pr(#inside)]
      tinted[p] = 0.45 + pr() * 0.35
    end
  end
  local n = sheetNoise(seed + 3, 16)
  local fine = sheetNoise(seed + 5, 32)
  local r = random(seed + 9)
  for y = 0, SHEET - 1 do
    for x = 0, SHEET - 1 do
      local best, second, p = cell(x, y)
      local dx = x + 0.5 - p[1]; if dx > SHEET / 2 then dx = dx - SHEET elseif dx < -SHEET / 2 then dx = dx + SHEET end
      local dy = y + 0.5 - p[2]; if dy > SHEET / 2 then dy = dy - SHEET elseif dy < -SHEET / 2 then dy = dy + SHEET end
      local light = 0.45 - (dx + dy) * 0.035 + (n(x, y) - 0.5) * 0.7 + (fine(x, y) - 0.5) * 0.35 + (r() - 0.5) * 0.12
          + (fleshTone(x, y) - 0.5) * 0.3
      if second - best < 0.6 then light = light - 0.3 end
      local i = math.floor(math.max(0, math.min(0.999, light)) * 6) + 2
      local color = mix(mix(FLESH[i], FLESH_BRUISED[i], math.max(0, fleshBruise(x, y) - 0.4) * 1.6),
          FLESH_PALLID[i], math.max(0, fleshPallor(x, y) - 0.45) * 1.4)
      if tinted[p] then color = mix(color, opts.accent[i], tinted[p]) end
      if light > 0.85 and r() < (opts.shine or 0.2) then color = mix(color, SHINE, 0.8) end
      img:drawPixel(x, y, color)
    end
  end
  -- Threads of pale fat wandering across the swellings
  for _ = 1, opts.fat or 8 do
    local angle = r() * math.pi * 2
    local x, y = r(SHEET), r(SHEET)
    local color = r(2) == 0 and FLESH[7] or FLESH[8]
    for _ = 1, 3 + r(6) do
      img:drawPixel(math.floor(x) % SHEET, math.floor(y) % SHEET, color)
      x = x + math.cos(angle) + (r() - 0.5) * 0.9
      y = y + math.sin(angle) + (r() - 0.5) * 0.9
    end
  end
  -- Pores: a dark pit, lit on its lower lip
  for _ = 1, opts.pores or 0 do
    local x, y = r(SHEET), r(SHEET)
    while rim(x, y) < 2 or rim(x, y + 1) < 2 do x, y = r(SHEET), r(SHEET) end
    img:drawPixel(x, y, FLESH[1])
    if r(2) == 0 then img:drawPixel((x + 1) % SHEET, y, FLESH[1]) end
    img:drawPixel(x, (y + 1) % SHEET, FLESH[7])
  end
  return img, cell
end
local FLESH_SHEETS = {}
do
  local drawings = {
    { img = fleshDrawing(11, { fat = 10 }), weight = 4 },
    { img = fleshDrawing(23, { fat = 10, accent = FLESH_RAW, accents = 2 }), weight = 3 },
    { img = fleshDrawing(37, { accent = FLESH_BRUISED, accents = 7, fat = 6 }), weight = 2 },
    { img = fleshDrawing(41, { accent = FLESH_PALLID, accents = 5, fat = 30 }), weight = 2 },
    { img = fleshDrawing(53, { pores = 40, fat = 6 }), weight = 1 },
    { img = fleshDrawing(59, { accent = FLESH_RAW, accents = 7, shine = 0.5, fat = 6 }), weight = 1 },
  }
  for i, drawing in ipairs(drawings) do
    saveSheet("breach_flesh_" .. (i - 1), drawing.img)
    FLESH_SHEETS[i] = drawing
  end
end

-- The raft a breach lays over water: the same flesh blown up with gas into bladders three times the swellings' size, stretched thin and pale over their
-- crowns with a wet sheen on their upper left, sunk into dark creases where they press together, a few of them yellowed and clear-skinned where the gas
-- shows through. Noise of one grain over the 64 pixel torus, like the flesh, so its drawings need no matching at a block's edge. Keep the weights here
-- matching SheetTiling.BLOAT_WEIGHTS.
local BLOAT_GAS = ramp({ "3A2418", "5A3A24", "765030", "86603A", "947048", "A27E56", "B49068", "CCAA84" })
-- One layout of bladders for every drawing, so bladders crossing a block's edge always meet themselves; the drawings differ only inside their blocks
local BLOAT_LAYOUT = {}
do
  local pr = random(211)
  -- Spread evenly, a point at a time farthest from those placed among a few tries, so no stretch crowds into a feature that shows every four blocks
  for i = 1, 36 do
    local best, bestGap = nil, -1
    for _ = 1, 12 do
      local candidate = { pr() * SHEET, pr() * SHEET, 0.9 + pr() * 0.2 }
      local gap = 999
      for _, q in ipairs(BLOAT_LAYOUT) do
        local dx = math.abs(candidate[1] - q[1]); dx = math.min(dx, SHEET - dx)
        local dy = math.abs(candidate[2] - q[2]); dy = math.min(dy, SHEET - dy)
        gap = math.min(gap, dx * dx + dy * dy)
      end
      if gap > bestGap then best, bestGap = candidate, gap end
    end
    BLOAT_LAYOUT[i] = best
  end
end
local bloatNoise = sheetNoise(214, 16)
local bloatFine = sheetNoise(216, 32)
local function bloatDrawing(seed, opts)
  local img = Image(SHEET, SHEET, ColorMode.RGB)
  local points = BLOAT_LAYOUT
  local pr = random(seed)
  -- A few bladders lying wholly inside their block yellowed where the gas shows through
  local inside = {}
  for _, q in ipairs(points) do if rim(q[1], q[2]) >= 5 then table.insert(inside, q) end end
  local gassy = {}
  for _ = 1, opts.gas or 0 do gassy[inside[1 + pr(#inside)]] = 0.35 + pr() * 0.3 end
  local r = random(seed + 9)
  for y = 0, SHEET - 1 do
    for x = 0, SHEET - 1 do
      -- Nearest bladder by a distance scaled by each one's size, so some swell over their neighbours
      local best, second, p = 999, 999, points[1]
      for _, q in ipairs(points) do
        local dx = math.abs(x + 0.5 - q[1]); dx = math.min(dx, SHEET - dx)
        local dy = math.abs(y + 0.5 - q[2]); dy = math.min(dy, SHEET - dy)
        local d = math.sqrt(dx * dx + dy * dy) / q[3]
        if d < best then second = best; best = d; p = q
        elseif d < second then second = d end
      end
      local dx = x + 0.5 - p[1]; if dx > SHEET / 2 then dx = dx - SHEET elseif dx < -SHEET / 2 then dx = dx + SHEET end
      local dy = y + 0.5 - p[2]; if dy > SHEET / 2 then dy = dy - SHEET elseif dy < -SHEET / 2 then dy = dy + SHEET end
      -- How far out from its crown toward the crease, 0 to 1
      local out = math.min(1, best / math.max(0.5, (best + second) / 2))
      local light = 0.8 - out * 0.45 - (dx + dy) * 0.022 + (bloatNoise(x, y) - 0.5) * 0.18 + (bloatFine(x, y) - 0.5) * 0.16
          + (fleshTone(x, y) - 0.5) * 0.12
      local edge = rim(x, y) < 2
      if not edge then light = light + (r() - 0.5) * 0.08 end
      local crease = second - best < 0.8
      if crease then light = light - 0.28 end
      local i = math.floor(math.max(0, math.min(0.999, light)) * 7) + 1
      -- Stretched pale over the crowns, the flesh's own red in the creases
      local color = mix(FLESH[i], FLESH_PALLID[i], math.max(0, 0.8 - out) * 1.1)
      color = mix(color, FLESH_BRUISED[i], math.max(0, fleshBruise(x, y) - 0.45) * 1.2)
      if gassy[p] and not crease then color = mix(color, BLOAT_GAS[i], gassy[p]) end
      -- A wet sheen up and left of each crown
      local sx, sy = dx + 2.2 * p[3], dy + 2.2 * p[3]
      if not crease and sx * sx + sy * sy < 2.2 * p[3] and (edge or r() < (opts.shine or 0.55)) then color = mix(color, SHINE, 0.65) end
      img:drawPixel(x, y, color)
    end
  end
  -- Threads of vessel across a few crowns, inside their blocks
  for _ = 1, opts.vessels or 6 do
    local angle = r() * math.pi * 2
    local x, y = r(SHEET), r(SHEET)
    for _ = 1, 4 + r(6) do
      if rim(x, y) >= 2 then img:drawPixel(math.floor(x) % SHEET, math.floor(y) % SHEET, FLESH_RAW[3]) end
      x = x + math.cos(angle) + (r() - 0.5) * 1.1
      y = y + math.sin(angle) + (r() - 0.5) * 1.1
    end
  end
  return img
end
local BLOAT_SHEETS = {}
do
  local drawings = {
    { img = bloatDrawing(211, { gas = 0 }), weight = 4 },
    { img = bloatDrawing(223, { gas = 1, vessels = 10 }), weight = 3 },
    { img = bloatDrawing(239, { gas = 1, shine = 0.7 }), weight = 2 },
    { img = bloatDrawing(241, { gas = 0, vessels = 14 }), weight = 1 },
  }
  for i, drawing in ipairs(drawings) do
    saveSheet("breach_bloat_" .. (i - 1), drawing.img)
    BLOAT_SHEETS[i] = drawing
  end
end

-- Pus clusters' sacs: each sac is a cube a whole number of pixels wide, and each of its faces shows a sac face drawn at that size, so a big sac shows
-- the detail of a big swelling: a rounded skin lit on its upper left and darkening to its rim, capillaries creeping in from the rim, pus showing through
-- toward the middle, a pale head on the big ones and a wet glint. Young, firm and fleshy; ripe, amber skin over cream pus; primed to burst, stretched
-- pale and bright. Every size from 2 to 13 has two drawings, where PustuleSacs.face says, on a 64 pixel sheet, and each stage two palettes.
local SAC_BIG_AT = { [13] = 0, [12] = 13, [11] = 25, [10] = 36, [9] = 46, [8] = 55 }
local SAC_SMALL_AT = { [7] = 0, [6] = 7, [5] = 13, [4] = 18, [3] = 22, [2] = 25 }
local function sacSheet(name, seed, look)
  local img = Image(64, 64, ColorMode.RGB)
  img:clear(look.skin[3])
  local faces = {}
  for drawing = 0, 1 do
    for n = 2, 13 do
      local at = n >= 8 and { SAC_BIG_AT[n], drawing * 21 } or { SAC_SMALL_AT[n], drawing * 21 + 13 }
      table.insert(faces, { n = n, at = at, seed = seed + n * 7 + drawing * 131 })
    end
  end
  for _, f in ipairs(faces) do
    local n, at = f.n, f.at
    local r = random(f.seed)
    local ox, oy = at[1], at[2]
    local c, half = (n - 1) / 2, n / 2
    local function put(x, y, color)
      if x >= 0 and x < n and y >= 0 and y < n then img:drawPixel(ox + x, oy + y, color) end
    end
    for y = 0, n - 1 do
      for x = 0, n - 1 do
        local dx, dy = (x - c) / half, (y - c) / half
        local d = math.sqrt(dx * dx + dy * dy)
        local light = 0.8 - d * 0.42 - (dx + dy) * 0.14 + (r() - 0.5) * 0.1
        if d > 1.2 then light = light - 0.25 end
        local color = pick(look.skin, light)
        -- Pus showing through, a little below the middle where it pools, shaded as the skin over it
        if look.pus and n >= 4 and math.sqrt(dx * dx + (dy - 0.15) ^ 2) < 0.45 + (r() - 0.5) * 0.15 then color = pick(look.pus, light + 0.1) end
        put(x, y, color)
      end
    end
    -- Capillaries creeping in from the rim
    for _ = 1, math.floor(n / 4) do
      local side = r(4)
      local x, y
      if side == 0 then x, y = r(n), 0 elseif side == 1 then x, y = n - 1, r(n) elseif side == 2 then x, y = r(n), n - 1 else x, y = 0, r(n) end
      local angle = math.atan(c - y, c - x) + (r() - 0.5) * 1.2
      for _ = 1, 2 + r(math.max(1, math.floor(n / 2))) do
        put(math.floor(x + 0.5), math.floor(y + 0.5), look.vein)
        x, y = x + math.cos(angle), y + math.sin(angle)
        angle = angle + (r() - 0.5) * 0.8
      end
    end
    -- A soft pale head on the big ones, where the skin is stretched thinnest
    if look.head and n >= 7 then
      local hx, hy = math.floor(c + 0.5) - 1, math.floor(c - half * 0.1 + 0.5) - 1
      put(hx, hy, look.head); put(hx + 1, hy, look.head); put(hx + 1, hy + 1, look.head)
      put(hx, hy + 1, look.pus[#look.pus]); put(hx + 2, hy, look.pus[#look.pus]); put(hx + 1, hy - 1, look.pus[#look.pus])
    end
    -- A wet glint on its upper left
    if n >= 3 then
      local gx, gy = math.floor(c - half * 0.5 + 0.5), math.floor(c - half * 0.5 + 0.5)
      put(gx, gy, look.glint)
      if n >= 6 then put(gx + 1, gy, look.glint) end
      if n >= 10 then put(gx, gy + 1, look.glint); put(gx + 3, gy + 1, look.skin[#look.skin]) end
    end
  end
  local sprite = Sprite(64, 64, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
end
-- Each stage in two palettes: the first amber over cream, the second a sicklier green-yellow over a bruised skin
sacSheet("breach_pustule_young_0", 191, { skin = ramp({ "3C1218", "58202A", "72303A", "8A404A", "A0525A", "B4666C" }), vein = hex("3A0C14"),
  glint = hex("D89AA0") })
sacSheet("breach_pustule_young_1", 211, { skin = ramp({ "2E1020", "4A1A32", "622842", "7A3652", "904664", "A65A76" }), vein = hex("2A0A18"),
  glint = hex("CC94B0") })
sacSheet("breach_pustule_ripe_0", 193, { skin = ramp({ "5A2418", "864A24", "AE7A38", "C8A050", "DABC6C", "E8D48C" }),
  pus = ramp({ "C8B068", "DCC880", "E8DA98", "F2E8B4" }),
  vein = hex("9A2A36"), glint = hex("FFFBE0"), head = hex("FFF6C8") })
sacSheet("breach_pustule_ripe_1", 223, { skin = ramp({ "3E2A20", "5E4A28", "7E7034", "9C9046", "B4AA5C", "C8C072" }),
  pus = ramp({ "B4B060", "C8C678", "DAD892", "EAE8AE" }),
  vein = hex("7A2440"), glint = hex("F6FAD8"), head = hex("F0F4C4") })
sacSheet("breach_pustule_primed_0", 197, { skin = ramp({ "7A3A22", "A86A30", "CC9C48", "E0BC62", "ECD27E", "F6E6A6" }),
  pus = ramp({ "E0CC80", "F0E09C", "F8ECBA", "FFF8DA" }),
  vein = hex("C8323E"), glint = hex("FFFFFF"), head = hex("FFFFF0") })
sacSheet("breach_pustule_primed_1", 227, { skin = ramp({ "5E4A2A", "84723A", "A8A04E", "C2BC66", "D6D282", "E8E6A8" }),
  pus = ramp({ "D2D080", "E2E09C", "EEEEBA", "FAFAD8" }),
  vein = hex("B02E4C"), glint = hex("FFFFFF"), head = hex("FAFFE8") })

-- A tentacle's side: rings of muscle across it, a row of pale suckers down it; its end, the cut of a fleshy cord round a dark core
local TENTACLE = ramp({ "3E1220", "52182A", "6B2030", "7A2636", "8A2E3C" })
local SUCKER = ramp({ "A86A72", "C88A90", "5A1E28" })
local function tentacleSide(name, seed)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local ring = math.sin(y * math.pi / 4) * 0.25
      img:drawPixel(x, y, pick(TENTACLE, 0.5 + ring + (n(x, y) - 0.5) * 0.5))
    end
  end
  -- Suckers down one side, each a pale ring round a dark pit
  for y = 1, 15, 5 do
    local x = 10
    img:drawPixel(x, y, SUCKER[1]); img:drawPixel(x + 2, y, SUCKER[1])
    img:drawPixel(x + 1, y - 1, SUCKER[2]); img:drawPixel(x + 1, (y + 1) % 16, SUCKER[1])
    img:drawPixel(x + 1, y, SUCKER[3])
  end
  save(name, img, 1)
end
local function tentacleEnd(name, seed)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
      local color = pick(TENTACLE, 0.6 - d * 0.04 + (n(x, y) - 0.5) * 0.4)
      if d < 2.5 then color = FLESH[1] elseif d < 3.5 then color = TENTACLE[1] end
      img:drawPixel(x, y, color)
    end
  end
  save(name, img, 1)
end
tentacleSide("breach_tentacle_side", 161)
tentacleEnd("breach_tentacle_top", 167)

-- Veins: one network of swollen vessels on a sheet, which each vein face shows its part of by where it stands, so a swath runs on unbroken. Knots
-- joined by thick wandering trunks, branches tapering off them and forking into capillaries. Lit along their upper edge, shadowed under, darker and more
-- purple than the flesh so they read on it, and either opaque or clear so they stay a cutout. Each face shows one of several drawings of that network:
-- inside the rim they share, each joins the vessels crossing that rim up its own way, and turns their colour its own way, easing back to the shared
-- colour by the rim. A slow drift toward bruise runs over the whole sheet, the same in every drawing. Keep the weights here matching
-- SheetTiling.VEIN_WEIGHTS.
local VESSEL = ramp({ "1A0410", "3A0A1C", "5E1028", "8A1A32", "B02A3E", "D85258" })
local BRUISE = ramp({ "160418", "300A2C", "4A1444", "6A2060", "8A3478", "B05A98" })
local INFLAMED = ramp({ "24040A", "4A0A12", "7A1422", "AC2232", "D83C44", "F47A6E" })
local CLOTTED = ramp({ "0E0206", "20060C", "340A14", "4A101E", "64182A", "8A3440" })
local PUS = hex("D8C878")
local VEIN_SHEETS = {}

local function veinNetwork(seed)
  local r = random(seed)
  local body = {}
  local function dot(x, y, radius)
    if radius < 0.7 then body[sheetKey(x, y)] = true; return end
    for py = math.floor(y - radius), math.floor(y + radius) do
      for px = math.floor(x - radius), math.floor(x + radius) do
        if (px + 0.5 - x) ^ 2 + (py + 0.5 - y) ^ 2 <= radius * radius then body[sheetKey(px, py)] = true end
      end
    end
  end
  local function wrap(d) return (d + SHEET / 2) % SHEET - SHEET / 2 end
  local function distance(a, b) return math.sqrt(wrap(b[1] - a[1]) ^ 2 + wrap(b[2] - a[2]) ^ 2) end

  -- A vessel from one point to another the short way round, swaying to either side of the straight line, its samples kept for branching
  local samples = {}
  local function vessel(a, b, radius, sway)
    local dx, dy = wrap(b[1] - a[1]), wrap(b[2] - a[2])
    local length = math.sqrt(dx * dx + dy * dy)
    local nx, ny = -dy / length, dx / length
    local p1, p2 = r() * math.pi * 2, r() * math.pi * 2
    local f1, f2 = 1 + r(2), 3 + r(2)
    local steps = math.ceil(length * 3)
    for i = 0, steps do
      local t = i / steps
      local side = (math.sin(t * math.pi * f1 + p1) * 0.7 + math.sin(t * math.pi * f2 + p2) * 0.3) * sway * math.sin(t * math.pi)
      local x, y = a[1] + dx * t + nx * side, a[2] + dy * t + ny * side
      dot(x, y, radius)
      if i % 4 == 2 and t > 0.12 and t < 0.88 then table.insert(samples, { x, y, math.atan(dy, dx) }) end
    end
  end
  -- A branch wandering off from a point, thinning as it goes and now and then forking
  local function branch(x, y, angle, length, radius, forks)
    local steps = math.floor(length * 2)
    for i = 1, steps do
      dot(x, y, radius * (1 - 0.5 * i / steps))
      angle = angle + (r() - 0.5) * 0.4
      x = x + math.cos(angle) * 0.5
      y = y + math.sin(angle) * 0.5
      if forks > 0 and i > 5 and r() < 0.06 then
        local side = r(2) == 0 and 1 or -1
        branch(x, y, angle + side * (0.6 + r() * 0.6), length * 0.55, radius * 0.7, forks - 1)
        forks = forks - 1
      end
    end
  end

  -- Knots on a jittered three by three grid round the torus, so the network spreads evenly over the whole sheet, joined by a random spanning tree of
  -- links across, down and on the diagonals, some thick and some thin, and a few more so it closes in loops
  local CELLS = 3
  local cell = SHEET / CELLS
  local knots = {}
  for gy = 0, CELLS - 1 do
    for gx = 0, CELLS - 1 do
      knots[gx + gy * CELLS] = { (gx + 0.5) * cell + (r() - 0.5) * cell * 0.6, (gy + 0.5) * cell + (r() - 0.5) * cell * 0.6 }
    end
  end
  local function knot(gx, gy) return (gx % CELLS) + (gy % CELLS) * CELLS end
  local candidates = {}
  for gy = 0, CELLS - 1 do
    for gx = 0, CELLS - 1 do
      table.insert(candidates, { knot(gx, gy), knot(gx + 1, gy) })
      table.insert(candidates, { knot(gx, gy), knot(gx, gy + 1) })
      if r(3) == 0 then table.insert(candidates, { knot(gx, gy), knot(gx + (r(2) == 0 and 1 or -1), gy + 1) }) end
    end
  end
  for i = #candidates, 2, -1 do
    local j = 1 + r(i)
    candidates[i], candidates[j] = candidates[j], candidates[i]
  end
  local root = {}
  for i = 0, CELLS * CELLS - 1 do root[i] = i end
  local function find(i) while root[i] ~= i do i = root[i] end return i end
  local loops = 3
  for _, link in ipairs(candidates) do
    local a, b = find(link[1]), find(link[2])
    local width = ({ 1.3, 1.3, 0.9, 0.9, 0.9, 0.6 })[1 + r(6)]
    if a ~= b then
      root[a] = b
      vessel(knots[link[1]], knots[link[2]], width, distance(knots[link[1]], knots[link[2]]) * 0.22)
    elseif loops > 0 then
      loops = loops - 1
      vessel(knots[link[1]], knots[link[2]], math.min(width, 0.9), distance(knots[link[1]], knots[link[2]]) * 0.25)
    end
  end

  for _, s in ipairs(samples) do
    if r() < 0.12 then
      local side = r(2) == 0 and 1 or -1
      branch(s[1], s[2], s[3] + side * (0.8 + r() * 0.6), 5 + r(7), 0.8, 2)
    end
  end
  local glints = {}
  for i = 0, CELLS * CELLS - 1 do
    local k = knots[i]
    if r(3) == 0 then
      dot(k[1], k[2], 2 + r() * 0.5)
      table.insert(glints, { math.floor(k[1] - 1) % SHEET, math.floor(k[2] - 1) % SHEET })
    else
      dot(k[1], k[2], 1.4)
    end
  end
  for _ = 1, 2 do
    local s = samples[1 + r(#samples)]
    dot(s[1], s[2], 1.7)
    table.insert(glints, { math.floor(s[1] - 0.5) % SHEET, math.floor(s[2] - 0.5) % SHEET })
  end
  return body, glints
end

-- The network joined up again inside every block: its rim kept as it was, each run of vessel crossing into the block taken as a port, and the ports
-- joined another way, in pairs, through a knot, or as a branch dying out, with twigs and swellings of its own
local function reroute(base, baseGlints, seed)
  local r = random(seed)
  local body, glints = {}, {}
  for k in pairs(base) do
    if rim(k % SHEET, k // SHEET) <= 1 then body[k] = true end
  end
  for _, g in ipairs(baseGlints) do
    if rim(g[1], g[2]) <= 1 then table.insert(glints, g) end
  end
  for cy = 0, SHEET // 16 - 1 do
    for cx = 0, SHEET // 16 - 1 do
      local ox, oy = cx * 16, cy * 16
      local function mark(x, y)
        local lx, ly = math.floor(x), math.floor(y)
        if lx >= 2 and lx <= 13 and ly >= 2 and ly <= 13 then body[sheetKey(ox + lx, oy + ly)] = true end
      end
      local function dot(x, y, radius)
        if radius < 0.7 then mark(x, y); return end
        for py = math.floor(y - radius), math.floor(y + radius) do
          for px = math.floor(x - radius), math.floor(x + radius) do
            if (px + 0.5 - x) ^ 2 + (py + 0.5 - y) ^ 2 <= radius * radius then mark(px, py) end
          end
        end
      end

      local ports, seen = {}, {}
      for ly = 1, 14 do
        for lx = 1, 14 do
          if rim(lx, ly) == 1 and not seen[lx + ly * 16] and body[sheetKey(ox + lx, oy + ly)] then
            local stack, sx, sy, n = { { lx, ly } }, 0, 0, 0
            seen[lx + ly * 16] = true
            while #stack > 0 do
              local p = table.remove(stack)
              sx, sy, n = sx + p[1], sy + p[2], n + 1
              for dy = -1, 1 do
                for dx = -1, 1 do
                  local qx, qy = p[1] + dx, p[2] + dy
                  if qx >= 1 and qx <= 14 and qy >= 1 and qy <= 14 and rim(qx, qy) == 1 and not seen[qx + qy * 16]
                      and body[sheetKey(ox + qx, oy + qy)] then
                    seen[qx + qy * 16] = true
                    table.insert(stack, { qx, qy })
                  end
                end
              end
            end
            local mx, my = sx / n + 0.5, sy / n + 0.5
            table.insert(ports, { math.max(2.5, math.min(13.5, mx)), math.max(2.5, math.min(13.5, my)), math.max(0.6, math.min(1.4, n / 2)) })
          end
        end
      end

      local samples = {}
      local function curve(a, b)
        local mx, my = (a[1] + b[1]) / 2, (a[2] + b[2]) / 2
        local kx = math.max(3, math.min(13, mx + (r() - 0.5) * 8))
        local ky = math.max(3, math.min(13, my + (r() - 0.5) * 8))
        for step = 0, 60 do
          local t = step / 60
          local u = 1 - t
          local x = u * u * a[1] + 2 * u * t * kx + t * t * b[1]
          local y = u * u * a[2] + 2 * u * t * ky + t * t * b[2]
          dot(x, y, a[3] + (b[3] - a[3]) * t)
          if step % 10 == 5 then table.insert(samples, { x, y, math.atan(b[2] - a[2], b[1] - a[1]) }) end
        end
      end
      local function branch(x, y, angle, length, radius)
        local steps = length * 2
        for i = 1, steps do
          dot(x, y, radius * (1 - 0.5 * i / steps))
          angle = angle + (r() - 0.5) * 0.5
          x, y = x + math.cos(angle) * 0.5, y + math.sin(angle) * 0.5
        end
      end
      local function swelling(x, y, radius)
        dot(x, y, radius)
        table.insert(glints, { ox + math.floor(x - 0.5), oy + math.floor(y - 0.5), true })
      end

      for i = #ports, 2, -1 do
        local j = 1 + r(i)
        ports[i], ports[j] = ports[j], ports[i]
      end
      if #ports == 1 then
        local p = ports[1]
        branch(p[1], p[2], math.atan(8 - p[2], 8 - p[1]) + (r() - 0.5) * 1.2, 4 + r(4), p[3])
      elseif #ports == 2 then
        curve(ports[1], ports[2])
      elseif #ports >= 3 then
        if r(2) == 0 then
          local hub = { 4.5 + r() * 7, 4.5 + r() * 7, 1.1 }
          for _, p in ipairs(ports) do curve(p, hub) end
          swelling(hub[1], hub[2], 1.7 + r() * 0.5)
        else
          local i = 1
          while i + 1 <= #ports do
            curve(ports[i], ports[i + 1])
            i = i + 2
          end
          if i == #ports then
            local s = samples[1 + r(#samples)]
            curve(ports[i], { s[1], s[2], 0.8 })
          end
        end
      end
      if #samples > 0 then
        for _ = 1, r(3) do
          local s = samples[1 + r(#samples)]
          local side = r(2) == 0 and 1 or -1
          branch(s[1], s[2], s[3] + side * (0.9 + r() * 0.6), 3 + r(4), 0.5)
        end
        if r(3) == 0 then
          local s = samples[1 + r(#samples)]
          swelling(s[1], s[2], 1.6)
        end
      end
    end
  end
  return body, glints
end

-- The slow drift toward bruise
local drift = sheetNoise(929, 4)

local function render(name, body, glints, theme, pus)
  local img = Image(SHEET, SHEET, ColorMode.RGB)
  local function at(x, y) return body[sheetKey(x, y)] end
  local function shade(x, y, i)
    local color = mix(VESSEL[i], BRUISE[i], drift(x, y) * 0.45)
    if not theme then return color end
    return mix(color, theme[i], math.max(0, math.min(1, (rim(x, y) - 1) / 4)))
  end
  local covered = 0
  for y = 0, SHEET - 1 do
    for x = 0, SHEET - 1 do
      if at(x, y) then
        covered = covered + 1
        local i = 4
        if not at(x, y - 1) then i = 5 elseif not at(x, y + 1) then i = 3 end
        img:drawPixel(x, y, shade(x, y, i))
      elseif at(x - 1, y - 1) or at(x, y - 1) then
        img:drawPixel(x, y, shade(x, y, 1))
      end
    end
  end
  for _, g in ipairs(glints) do
    local color = shade(g[1], g[2], 6)
    if pus and g[3] then color = PUS end
    img:drawPixel(g[1], g[2], color)
  end
  print(name .. ": " .. math.floor(covered * 100 / (SHEET * SHEET)) .. "% vessel")
  local sprite = Sprite(SHEET, SHEET, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
  return img
end

local VEIN_VARIANTS = {
  { weight = 3 },
  { weight = 3, seed = 301 },
  { weight = 2, seed = 307, theme = BRUISE },
  { weight = 2, seed = 311, pus = true },
  { weight = 1, seed = 313, theme = INFLAMED },
  { weight = 1, seed = 317, theme = CLOTTED, pus = true },
}
local veinBody, veinGlints = veinNetwork(171)
for i, variant in ipairs(VEIN_VARIANTS) do
  local body, glints = veinBody, veinGlints
  if variant.seed then body, glints = reroute(veinBody, veinGlints, variant.seed) end
  VEIN_SHEETS[i] = { img = render("breach_vein_" .. (i - 1), body, glints, variant.theme, variant.pus), weight = variant.weight }
end

-- Acid: murky bile, its still surface churning slowly with bubbles rising and popping, and its flow running in streaks. Both loop seamlessly in time:
-- the churn drifts one whole tile over the animation.
local BILE = ramp({ "4E5810", "6E7A1A", "8A962A", "A2AE3A", "B8C24A", "CCD45E" }, 215)
local FOAM = hex("E4E88A", 230)
local function animated(name, size, frames, frametime, draw)
  local strip = Image(size, size * frames, ColorMode.RGB)
  for f = 0, frames - 1 do
    local frame = Image(size, size, ColorMode.RGB)
    draw(frame, f)
    strip:drawImage(frame, Point(0, f * size))
  end
  local sprite = Sprite(size, size * frames, ColorMode.RGB)
  sprite.cels[1].image = strip
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
  local meta = io.open(OUT .. "/" .. name .. ".png.mcmeta", "w")
  meta:write('{\n  "animation": {\n    "frametime": ' .. frametime .. '\n  }\n}\n')
  meta:close()
end

local stillA = torusNoise(171, 4)
local stillB = torusNoise(173, 8)
local bubbleRandom = random(179)
local bubbles = {}
for i = 1, 6 do bubbles[i] = { bubbleRandom(16), bubbleRandom(16), bubbleRandom(32) } end
animated("breach_acid_still", 16, 32, 3, function(frame, f)
  local shift = f / 2
  for y = 0, 15 do
    for x = 0, 15 do
      local t = 0.5 + (stillA((x + shift) % 16, y) - 0.5) * 0.7 + (stillB(x, (y + shift) % 16) - 0.5) * 0.4
      frame:drawPixel(x, y, pick(BILE, t))
    end
  end
  -- Each bubble swells over a few frames at its own time, then pops
  for _, b in ipairs(bubbles) do
    local age = (f - b[3]) % 32
    if age < 4 then
      frame:drawPixel(b[1], b[2], FOAM)
      if age >= 2 then
        frame:drawPixel((b[1] + 1) % 16, b[2], BILE[6]); frame:drawPixel((b[1] + 15) % 16, b[2], BILE[6])
        frame:drawPixel(b[1], (b[2] + 1) % 16, BILE[6]); frame:drawPixel(b[1], (b[2] + 15) % 16, BILE[6])
      end
    end
  end
end)

local flowA = torusNoise(181, 4)
animated("breach_acid_flow", 32, 32, 2, function(frame, f)
  for y = 0, 31 do
    for x = 0, 31 do
      local v = (y - f) % 32
      local streak = math.sin((x / 32) * math.pi * 6 + flowA(x / 2, v / 2) * 3) * 0.2
      frame:drawPixel(x, y, pick(BILE, 0.5 + streak + (flowA((x / 2 + 4) % 16, v / 2) - 0.5) * 0.5))
    end
  end
end)

-- The flesh nexus a spreader plants: a knot of flesh puckered round a wet dark mouth that glows deep red, veins running out from it to every edge
-- so they meet the flesh it turns around it. One block alone, so its single motif never grids.
local NEXUS_GLOW = ramp({ "5A0E1A", "8A1A28", "B8323C", "E06A62" })
local function nexus(name, seed)
  local img = Image(16, 16, ColorMode.RGB)
  local n = torusNoise(seed, 4)
  local r = random(seed + 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local d = math.sqrt(dx * dx + dy * dy)
      local a = math.atan(dy, dx)
      -- Folds puckering in toward the mouth
      local fold = math.sin(a * 7 + d * 0.6 + n(x, y) * 3) * 0.18
      local t = 0.25 + math.min(d, 8) / 8 * 0.45 + fold + (n(x, y) - 0.5) * 0.3 + (r() - 0.5) * 0.1
      local color = pick(FLESH, t)
      if d < 2.2 then color = pick(NEXUS_GLOW, 1 - d / 2.2 + (r() - 0.5) * 0.2)
      elseif d < 3.2 then color = FLESH[1] end
      img:drawPixel(x, y, color)
    end
  end
  -- Veins out from the rim of the mouth to the edges, glinting near it
  for i = 0, 5 do
    local a = i * math.pi / 3 + (r() - 0.5) * 0.6
    local x, y = 7.5 + math.cos(a) * 3.4, 7.5 + math.sin(a) * 3.4
    for step = 1, 7 do
      local px, py = math.floor(x), math.floor(y)
      if px < 0 or px > 15 or py < 0 or py > 15 then break end
      img:drawPixel(px, py, step < 3 and NEXUS_GLOW[2] or VEIN)
      x = x + math.cos(a) + (r() - 0.5) * 0.7
      y = y + math.sin(a) + (r() - 0.5) * 0.7
    end
  end
  for _ = 1, 3 do img:drawPixel(4 + r(8), 4 + r(8), SHINE) end
  save(name, img, 1)
end
nexus("flesh_nexus", 421)

if PREVIEW then
  local groups = {}
  for _, out in ipairs(outputs) do
    local group = out.name:gsub("_%d+$", "")
    groups[group] = groups[group] or {}
    table.insert(groups[group], out)
  end
  for group, list in pairs(groups) do
    local total = 0
    for _, item in ipairs(list) do total = total + item.weight end
    local r = random(#group * 977)
    local sheet = Image(160, 160, ColorMode.RGB)
    for by = 0, 9 do
      for bx = 0, 9 do
        local roll = r(total)
        local chosen = list[1]
        for _, item in ipairs(list) do
          if roll < item.weight then chosen = item; break end
          roll = roll - item.weight
        end
        sheet:drawImage(chosen.img, Point(bx * 16, by * 16))
      end
    end
    sheet:resize(480, 480)
    local sprite = Sprite(480, 480, ColorMode.RGB)
    sprite.cels[1].image = sheet
    sprite:saveAs(PREVIEW .. "/sample_" .. group .. ".png")
    sprite:close()
  end

  -- Veins on flesh as the game lays them, each block showing its part of the sheet by where it stands, in one of the drawings picked by weight: a
  -- swath grown together, its creeping edge to the right, and a wider stretch wholly grown over to judge how it repeats
  local function weighted(list, r)
    local total = 0
    for _, item in ipairs(list) do total = total + item.weight end
    local roll = r(total)
    for _, item in ipairs(list) do
      if roll < item.weight then return item end
      roll = roll - item.weight
    end
    return list[1]
  end
  local function part(list, r, bx, by)
    local image = Image(16, 16, ColorMode.RGB)
    image:drawImage(weighted(list, r).img, Point(-(bx % 4) * 16, -(by % 4) * 16))
    return image
  end
  for _, sample in ipairs({ { "sample_veins_on_flesh", 10, "edge" }, { "sample_veins_swath", 24, "all" }, { "sample_flesh_swath", 24, "none" },
      { "sample_bloat_swath", 24, "none", BLOAT_SHEETS }, { "sample_veins_on_bloat", 10, "edge", BLOAT_SHEETS } }) do
    local blocks = sample[2]
    local r = random(4441)
    local sheet = Image(blocks * 16, blocks * 16, ColorMode.RGB)
    for by = 0, blocks - 1 do
      for bx = 0, blocks - 1 do
        sheet:drawImage(part(sample[4] or FLESH_SHEETS, r, bx, by), Point(bx * 16, by * 16))
        if sample[3] == "all" or sample[3] == "edge" and (bx < 6 or r(10 - bx) == 0) then
          sheet:drawImage(part(VEIN_SHEETS, r, bx, by), Point(bx * 16, by * 16))
        end
      end
    end
    sheet:resize(blocks * 48, blocks * 48)
    local sprite = Sprite(blocks * 48, blocks * 48, ColorMode.RGB)
    sprite.cels[1].image = sheet
    sprite:saveAs(PREVIEW .. "/" .. sample[1] .. ".png")
    sprite:close()
  end
end
