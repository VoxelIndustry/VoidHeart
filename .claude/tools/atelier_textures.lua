-- Draws the Kernacian Atelier's block textures and their variants into textures/block/atelier.
-- Every stone face shares one module, courses 8 high of stones 16 long in running bond, so walls, floors and piers
-- never set stones of different sizes side by side. A stone of the lower course runs across two blocks, so its tone
-- is the same in every variant and only its wear changes; the upper course's stones, wholly inside a block, change tone too.
-- The blockstates pick variants at random by weight (AtelierModels), which keeps a wall or a floor from repeating.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --     [--script-param "preview=<folder>"] --script ".claude/tools/atelier_textures.lua"
-- out writes elsewhere; preview also draws 10 x 10 block samples of each surface, its variants laid at random by weight.
-- Each --script-param must come before --script, or the script runs without it.

local pc = app.pixelColor
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/block/atelier"
local PREVIEW = app.params["preview"]

local function hex(h)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
end

local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h) end
  return colors
end

-- A small deterministic generator, so each texture comes out the same on every run
local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end

local STONE = ramp({ "1E1520", "261B29", "2D262F", "312C38", "37303A", "3B353E", "3E3C45", "45464B" })
local FLAG = ramp({ "1A1520", "201A27", "26202D", "2C2633", "322C39", "37313E", "3D3744", "443E4B" })
local NAVY = ramp({ "0B0A17", "0F0E1F", "131327", "17172F", "1B1B37", "202040", "25264A", "2B2D54" })
local STEEL = ramp({ "1E1E26", "26262E", "2E2E38", "35353F", "3B3B45", "42424C", "4A4A54", "54545E" })
local WALNUT = ramp({ "1E130B", "26180E", "2E1E12", "372516", "402C1B", "4A3320", "543B26", "5F442C" })
local VIOLET = ramp({ "130B1B", "180E22", "1D1129", "231531", "291938", "2F1D40", "352148", "3C2650" })
local BRASS = ramp({ "3A2716", "4A3220", "5A3D26", "6A4A2E", "7C5734", "8E653C", "A27646", "B68A56", "C99E68" })

local MORTAR = hex("18111A")
local INLAY = hex("4A3220")
local INLAY_GLINT = hex("6A4A2E")
local STEEL_JOINT = hex("17171D")
local BOARD_GAP = hex("140C07")

local function clamp(value, low, high)
  if value < low then return low end
  if value > high then return high end
  return value
end

local function saved(img, path)
  if not img:saveAs(path) then error("Could not write " .. path) end
end

local function save(img, name)
  saved(img, OUT .. "/" .. name .. ".png")
end

-- Where a place of the module lies: its course, the row in it, and how far along its stone, from 1 after the joint to 15
local function module(x, y)
  local course = y // 8
  local jointX = course == 0 and 0 or 8
  return course, y % 8, (x - jointX) % 16
end

local function isJoint(x, y)
  local _, row, along = module(x, y)
  return row == 7 or along == 0
end

--- Stones in running bond.
-- tones: the upper course's base tone; the lower course always takes lowerTone.
-- bevel: how much the lit top and left edges rise and the bottom and right fall.
-- grain: chance in a hundred that a pixel steps a tone up or down.
local function masonry(colors, seed, opts)
  local r = random(seed)
  local img = Image(16, 16, ColorMode.RGB)
  local tone = {}
  for y = 0, 15 do
    tone[y] = {}
    for x = 0, 15 do
      local course, row, along = module(x, y)
      local base = course == 0 and opts.upperTone or opts.lowerTone
      local t = base
      if row == 0 then t = t + opts.bevel end
      if row == 6 then t = t - opts.bevel end
      if along == 1 then t = t + (opts.sideBevel or 0) end
      if along == 15 then t = t - (opts.sideBevel or 0) end
      if r(100) < opts.grain then t = t + (r(2) == 0 and 1 or -1) end
      tone[y][x] = t
    end
  end
  -- Soft blotches of wear, kept clear of the block's edges so a stone running into the next block shows no seam
  for _ = 1, opts.blotches or 0 do
    local cx, cy = 3 + r(10), 1 + r(14)
    local shift = r(2) == 0 and -1 or 1
    for y = cy - 1, cy + 1 do
      for x = cx - 2, cx + 2 do
        if x >= 1 and x <= 14 and y >= 0 and y <= 15 and r(100) < 70 then
          tone[y][x] = tone[y][x] + shift
        end
      end
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      if isJoint(x, y) then
        img:drawPixel(x, y, opts.joint(x, y, r))
      else
        img:drawPixel(x, y, colors[clamp(tone[y][x], 1, #colors)])
      end
    end
  end
  -- Pits and chips: a darker pixel or two, and now and then a corner knocked off into the joint
  for _ = 1, opts.pits or 0 do
    local x, y = 1 + r(14), r(16)
    if not isJoint(x, y) then
      img:drawPixel(x, y, colors[clamp(tone[y][x] - 2, 1, #colors)])
    end
  end
  if opts.chip then
    local corners = { { 1, 0 }, { 15, 6 }, { 9, 8 }, { 7, 14 } }
    local corner = corners[1 + r(#corners)]
    img:drawPixel(corner[1], corner[2], opts.joint(corner[1], corner[2], r))
  end
  return img, tone
end

local function mortar() return MORTAR end

local function inlay(x, y)
  -- A thin brass line in the joints, a touch brighter every few pixels where it catches the light
  if (x + y) % 5 == 0 then return INLAY_GLINT end
  return INLAY
end

local function steelJoint() return STEEL_JOINT end

local outputs = {}

local function emit(name, img, weight)
  save(img, name)
  outputs[#outputs + 1] = { name = name, img = img, weight = weight or 1 }
end

-- Ashlar: the walls, ceilings and shell
do
  local uppers = { 5, 4, 6, 5, 4, 5 }
  local weights = { 8, 8, 6, 5, 4, 1 }
  for v = 1, #uppers do
    local img, tone = masonry(STONE, 100 + v, { upperTone = uppers[v], lowerTone = 5, bevel = 1, sideBevel = 1, grain = 20, blotches = 1 + v % 2, pits = 2, chip = v == 3, joint = mortar })
    if v == 6 then
      -- A hairline crack across the upper stone, a shade darker than the stone it runs through
      local x = 4
      for y = 1, 5 do
        x = x + (y % 2)
        img:drawPixel(x, y, STONE[clamp(tone[y][x] - 1, 1, #STONE)])
      end
    end
    emit("ashlar_" .. (v - 1), img, weights[v])
  end
end

-- Flags: the astronomer's floors, smoother slabs with brass laid in their joints
do
  local uppers = { 5, 4, 5, 6, 5 }
  local weights = { 8, 8, 6, 4, 1 }
  for v = 1, #uppers do
    local img = masonry(FLAG, 200 + v, { upperTone = uppers[v], lowerTone = 5, bevel = 1, sideBevel = 0, grain = 12, blotches = 1, pits = 1, joint = inlay })
    if v == 5 then
      -- Rarely, a brass rivet where the joints meet
      img:drawPixel(8, 15, BRASS[8])
      img:drawPixel(7, 15, BRASS[6])
      img:drawPixel(9, 15, BRASS[6])
      img:drawPixel(8, 14, BRASS[6])
    end
    emit("flags_" .. (v - 1), img, weights[v])
  end
end

-- Star floor: the same slabs in deep blue, starred at random until the great chart is painted over it. Each tile comes four ways,
-- all drawn into its top: dark, powered (its stars brighter), and cracked by the Mess, dark or powered. Nothing is laid over a
-- tile, so nothing shimmers or fights it at a distance.
do
  local stars = {
    { { 4, 3, 3 }, { 12, 11, 1 } },
    { { 10, 2, 2 } },
    { { 3, 12, 1 }, { 13, 4, 2 }, { 6, 9, 1 } },
    {},
    { { 7, 4, 4 } },
    { { 2, 5, 1 }, { 11, 13, 2 } },
    { { 14, 9, 3 } },
    { { 5, 13, 2 }, { 9, 5, 1 } },
  }
  local dim = { hex("3A3866"), hex("5A5288"), hex("8C80B8") }
  local bright = { hex("5E5A92"), hex("8F78B8"), hex("C8B8F0") }
  local cracks = {
    { { 0, 5 }, { 3, 6 }, { 6, 5 }, { 8, 8 }, { 11, 9 }, { 15, 12 }, { 8, 8, 7, 12 }, { 7, 12, 5, 15 } },
    { { 4, 0 }, { 5, 3 }, { 8, 5 }, { 7, 9 }, { 9, 12 }, { 10, 15 }, { 8, 5, 12, 4 }, { 12, 4, 15, 2 } },
    { { 0, 11 }, { 4, 10 }, { 6, 7 }, { 10, 6 }, { 12, 3 }, { 13, 0 }, { 6, 7, 5, 3 }, { 10, 6, 14, 8 } },
  }
  local crackDark, crackLip = hex("07060C"), hex("2E2F55")
  -- The steam line under the floor shows through its cracks as a faint ember
  local crackGlow, crackEmber = hex("3E1A0C"), hex("7A3414")

  local function starred(base, list, glow)
    local img = Image(base)
    for _, star in ipairs(list) do
      local x, y, kind = star[1], star[2], star[3]
      if kind == 4 then
        img:drawPixel(x, y, glow[3])
        img:drawPixel(x - 1, y, glow[1]); img:drawPixel(x + 1, y, glow[1])
        img:drawPixel(x, y - 1, glow[1]); img:drawPixel(x, y + 1, glow[1])
      else
        img:drawPixel(x, y, glow[kind])
      end
    end
    return img
  end

  -- A jagged dark line with a paler lip under it, branching, a dim ember glowing along it
  local function cracked(img, path)
    local drawn = {}
    local function stroke(x0, y0, x1, y1)
      local steps = math.max(math.abs(x1 - x0), math.abs(y1 - y0))
      for i = 0, steps do
        local x = math.floor(x0 + (x1 - x0) * i / steps + 0.5)
        local y = math.floor(y0 + (y1 - y0) * i / steps + 0.5)
        drawn[y * 16 + x] = true
        local inner = i > 0 and i < steps
        img:drawPixel(x, y, not inner and crackDark or (i % 3 == 1 and crackEmber or crackGlow))
        if y + 1 <= 15 and not drawn[(y + 1) * 16 + x] then img:drawPixel(x, y + 1, crackLip) end
      end
    end
    local main = 0
    for i = 1, #path do if #path[i] == 2 then main = i end end
    for i = 1, main - 1 do stroke(path[i][1], path[i][2], path[i + 1][1], path[i + 1][2]) end
    for i = main + 1, #path do stroke(path[i][1], path[i][2], path[i][3], path[i][4]) end
    return img
  end

  for v = 1, #stars do
    local base = masonry(NAVY, 300 + v, { upperTone = 4 + v % 2, lowerTone = 4, bevel = 1, sideBevel = 0, grain = 14, blotches = 1, pits = 1, joint = inlay })
    local name = "star_floor_" .. (v - 1)
    emit(name, starred(base, stars[v], dim), 1)
    save(starred(base, stars[v], bright), name .. "_lit")
    local path = cracks[(v - 1) % #cracks + 1]
    save(cracked(starred(base, stars[v], dim), path), name .. "_cracked")
    save(cracked(starred(base, stars[v], bright), path), name .. "_cracked_lit")
  end
end

-- Plate: the factory's iron floor, the same module in riveted plates
do
  local uppers = { 5, 4, 5, 6 }
  local weights = { 6, 6, 4, 3 }
  for v = 1, #uppers do
    local r = random(400 + v)
    local img, tone = masonry(STEEL, 400 + v, { upperTone = uppers[v], lowerTone = 5, bevel = 1, sideBevel = 0, grain = 8, blotches = 1, pits = 0, joint = steelJoint })
    -- Brushed along the plate: whole runs a tone lighter
    for _ = 1, 3 do
      local y = r(16)
      if y % 8 ~= 7 then
        local from, length = r(12), 3 + r(6)
        for x = from, math.min(15, from + length) do
          if not isJoint(x, y) then img:drawPixel(x, y, STEEL[clamp(tone[y][x] + 1, 1, #STEEL)]) end
        end
      end
    end
    -- Rivets two pixels in from each end of every plate, halfway up it
    for _, rivet in ipairs({ { 2, 3 }, { 14, 3 }, { 10, 11 }, { 6, 11 } }) do
      img:drawPixel(rivet[1], rivet[2], STEEL[8])
      img:drawPixel(rivet[1], rivet[2] + 1, STEEL[2])
    end
    emit("plate_" .. (v - 1), img, weights[v])
  end
end

-- Walnut panelling: two upright boards a block, each with its own tone and long streaks of grain
do
  local weights = { 6, 6, 5, 3 }
  for v = 1, 4 do
    local r = random(500 + v)
    local img = Image(16, 16, ColorMode.RGB)
    for board = 0, 1 do
      local left = board * 8
      local base = 4 + r(3) - 1
      local streaks = { 2 + r(3), 5 + r(2) }
      for y = 0, 15 do
        for x = left, left + 7 do
          local at = x - left
          if at == 0 then
            img:drawPixel(x, y, BOARD_GAP)
          else
            local t = base
            if at == 1 then t = t + 1 end
            if at == 7 then t = t - 1 end
            for _, streak in ipairs(streaks) do
              -- The grain drifts a pixel aside every few rows, as a sawn board's does
              local drift = ((y + streak * 3) // 6) % 2
              if at == streak + drift then t = t - 1 end
            end
            if r(100) < 6 then t = t + (r(2) == 0 and 1 or -1) end
            img:drawPixel(x, y, WALNUT[clamp(t, 1, #WALNUT)])
          end
        end
      end
    end
    if v == 4 then
      -- A board's end, butted against the next
      for x = 9, 15 do img:drawPixel(x, 10, BOARD_GAP) end
    end
    if v == 3 then
      -- A small dark knot
      img:drawPixel(4, 6, WALNUT[2]); img:drawPixel(4, 7, WALNUT[1]); img:drawPixel(5, 7, WALNUT[3])
    end
    emit("panel_" .. (v - 1), img, weights[v])
  end
end

-- Coffer: the dome's face, dark violet flecked lighter, with a point of starlight here and there
do
  local stars = { {}, { { 5, 5, 3 } }, { { 11, 10, 2 } }, {}, { { 3, 12, 2 }, { 12, 3, 1 } }, { { 8, 8, 1 } } }
  local glow = { hex("6E5A96"), hex("8F78B8"), hex("CBB8F2") }
  for v = 1, #stars do
    local r = random(600 + v)
    local img = Image(16, 16, ColorMode.RGB)
    local field = {}
    for y = 0, 15 do
      field[y] = {}
      for x = 0, 15 do field[y][x] = 4 end
    end
    for y = 0, 15 do
      for x = 0, 15 do
        local t = field[y][x]
        if r(100) < 6 then t = t + 1 end
        img:drawPixel(x, y, VIOLET[clamp(t, 4, 6)])
      end
    end
    for _, star in ipairs(stars[v]) do img:drawPixel(star[1], star[2], glow[star[3]]) end
    emit("coffer_" .. (v - 1), img, v == 1 and 4 or 2)
  end
end

-- Brass: the dome's ribs and the door's bands, polished and quiet, brushed across
do
  for v = 1, 3 do
    local r = random(700 + v)
    local img = Image(16, 16, ColorMode.RGB)
    for y = 0, 15 do
      for x = 0, 15 do
        local t = 6
        if r(100) < 12 then t = t + (r(2) == 0 and 1 or -1) end
        img:drawPixel(x, y, BRASS[clamp(t, 2, 8)])
      end
    end
    for _ = 1, 2 do
      local x, y = r(16), r(16)
      img:drawPixel(x, y, BRASS[9])
    end
    emit("brass_" .. (v - 1), img, v == 1 and 4 or 3)
  end
end

-- Pier: the wall's own courses and stones, in a lighter stone so the hall's columns stand out from its walls
do
  local uppers = { 6, 7, 6 }
  for v = 1, 3 do
    emit("pier_" .. (v - 1), masonry(STONE, 800 + v, { upperTone = uppers[v], lowerTone = 6, bevel = 1, sideBevel = 1, grain = 18, blotches = 1, pits = 1, joint = mortar }), 1)
  end
  local r = random(810)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local edge = x == 0 or y == 0 or x == 15 or y == 15
      local t = edge and 4 or 5
      if r(100) < 16 then t = t + (r(2) == 0 and 1 or -1) end
      img:drawPixel(x, y, STONE[clamp(t, 1, #STONE)])
    end
  end
  save(img, "pier_top")
end

-- Cornice: the moulding where the hall's wall meets its dome. Over one course of the ashlar module, a brass fillet, a row of dentils and
-- a brass bead, the same all round, as a moulding is
do
  local img = masonry(STONE, 1100, { upperTone = 5, lowerTone = 5, bevel = 1, sideBevel = 1, grain = 16, blotches = 1, pits = 1, joint = mortar })
  for x = 0, 15 do
    img:drawPixel(x, 0, BRASS[8])
    img:drawPixel(x, 1, BRASS[6])
    img:drawPixel(x, 2, STONE[2])
    for y = 3, 5 do img:drawPixel(x, y, (x % 4 < 2) and STONE[y == 3 and 7 or 6] or STONE[2]) end
    img:drawPixel(x, 6, STONE[3])
    img:drawPixel(x, 7, BRASS[5])
  end
  save(img, "cornice")
end

-- Plinth: polished dark stone under a brass band, for the instruments in the hall
do
  local r = random(900)
  local side = Image(16, 16, ColorMode.RGB)
  local top = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local t = 6 - (y >= 13 and 1 or 0)
      if r(100) < 8 then t = t + (r(2) == 0 and 1 or -1) end
      local color = STONE[clamp(t, 1, #STONE)]
      if y <= 1 then color = BRASS[y == 0 and 7 or 5] end
      if y == 15 then color = STONE[3] end
      side:drawPixel(x, y, color)
      local u = 6
      if r(100) < 8 then u = u + (r(2) == 0 and 1 or -1) end
      top:drawPixel(x, y, STONE[clamp(u, 1, #STONE)])
    end
  end
  save(side, "plinth_side")
  save(top, "plinth_top")
end

-- The machines' parts, drawn by their renderers rather than laid as blocks: gunmetal tube, the astrolabe's plate, its socket and the Core in it
do
  local r = random(1000)
  local tube = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    -- Rows a shade lighter and darker along the tube, so its length reads as drawn steel
    local row = 6 + ((y % 8 == 2 or y % 8 == 3) and 1 or 0) - ((y % 8 == 6) and 1 or 0)
    for x = 0, 15 do
      local t = row
      if r(100) < 8 then t = t + (r(2) == 0 and 1 or -1) end
      tube:drawPixel(x, y, STEEL[clamp(t, 2, 8)])
    end
  end
  save(tube, "tube")

  local plate = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local d = math.sqrt(dx * dx + dy * dy)
      local t = 6
      if math.abs(d - 7) < 0.6 or math.abs(d - 4.6) < 0.55 then t = 3 end
      -- Hour marks round the rim, every eighth of a turn
      local angle = math.atan(dy, dx)
      local mark = math.abs(((angle / (math.pi / 4)) + 0.5) % 1 - 0.5)
      if d > 5.4 and d < 6.6 and mark < 0.12 then t = 4 end
      if d > 7.6 then t = 5 end
      if r(100) < 8 then t = t + (r(2) == 0 and 1 or -1) end
      plate:drawPixel(x, y, BRASS[clamp(t, 1, 9)])
    end
  end
  save(plate, "astrolabe")

  local socket = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      -- Drawn for its renderer's 6 x 6 middle at the game's scale: a brass lip, the Core's outline, the dark of the socket
      local edge = math.max(math.abs(x - 7.5), math.abs(y - 7.5))
      local color = hex("120C16")
      if edge > 2 then color = BRASS[edge > 3 and 4 or 6] elseif edge > 1 then color = hex("6E5A96") end
      socket:drawPixel(x, y, color)
    end
  end
  save(socket, "socket")

  local core = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      -- Its 4 x 4 middle shows: a violet gem lit at its heart, one facet catching the light
      local edge = math.max(math.abs(x - 7.5), math.abs(y - 7.5))
      local color = hex("6B3DB0")
      if edge < 1 then color = (x == 7 and y == 7) and hex("F4E8FF") or hex("D9C8FF") elseif edge < 2 then color = (x + y) % 3 == 0 and hex("B07CFF") or hex("8A3DF0") end
      core:drawPixel(x, y, color)
    end
  end
  save(core, "core")
end

-- Samples of each surface, ten blocks square, each block a variant drawn by weight as the game would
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
        local pick = r(total)
        local chosen = list[1]
        for _, item in ipairs(list) do
          if pick < item.weight then chosen = item; break end
          pick = pick - item.weight
        end
        sheet:drawImage(chosen.img, Point(bx * 16, by * 16))
      end
    end
    sheet:resize(640, 640)
    saved(sheet, PREVIEW .. "/sample_" .. group .. ".png")
  end
end
