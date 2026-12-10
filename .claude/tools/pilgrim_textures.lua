-- Draws the pilgrims' textures: the blood veil that seals a throne hall, the Weeper's lace veil laid on the free corner of the figure's sheet, and the stain and
-- falling slug of the Weeper's tears.
-- The blood veil is a block-wide sheet of black blood pouring down, each column with its own streaks, some falling a pixel a tick and some two, so the
-- whole loop closes in eight frames. The lace is a lattice of black thread over clear holes, a solid band at the brow embroidered in red, its hem ragged,
-- with two tracks of blood running down from where the eyes would be. The stain spreads in six frames, ragged and wet at its rim, at a pixel a sixteenth
-- of a block across its three blocks. The slug is a column of beads falling behind one large drop.
-- The Ferryman's oar is driftwood with a blade stained in the tide's starry dark, on a sheet of its own.
-- The Weeper's Veil, its relic, is the same lace worn over a player's face with a track of blood under each eye, its icon the veil hanging from its band,
-- and the relic slot's icon a pilgrim's hood in the faint white of the other slots' icons.
-- Params: blocks=<dir> (textures/block/shores), entity=<dir> (textures/entity/shores/pilgrim), items=<dir> (textures/item),
-- slots=<dir> (textures/gui/sprites/container/slots), optional sample=<png> (a 10x10 wall of veil, frame 0)
local blocks = app.params["blocks"]
local entity = app.params["entity"]
local items = app.params["items"]
local slots = app.params["slots"]
local sample = app.params["sample"]
local pc = app.pixelColor

local seed = 47
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function randInt(low, high) return low + math.floor(rand() * (high - low + 1)) end

local function hex(h, alpha)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), alpha or 255)
end

-- Black blood, deepest to its red cast, as the Weeping's pools; its meniscus, a deeper red and the gloss
local BLOOD = { "#0B0608", "#10070A", "#15090D" }
local MENISCUS = "#2A0E14"
local RED = "#3A1218"
local GLOSS = { "#3F303B", "#56444F" }
-- The figure's thread, as its robe's darkest shades
local THREAD = { "#0E0B12", "#17121C", "#221C2A" }

-- The blood veil: 16 columns, each a loop of streaks over the deep blood, falling one or two pixels a frame
local FRAMES = 8
local function bloodVeil()
  local img = Image(16, 16 * FRAMES, ColorMode.RGB)
  for x = 0, 15 do
    local speed = rand() < 0.45 and 1 or 2
    local period = speed * FRAMES
    local column = {}
    local shade = randInt(1, 3)
    for y = 0, period - 1 do
      if rand() < 0.12 then shade = randInt(1, 3) end
      column[y] = BLOOD[shade]
    end
    -- Now and then a streak of the red cast, a long one in a fast column, sometimes headed by a glint
    if rand() < 0.7 then
      local start, length = randInt(0, period - 1), period > 8 and randInt(4, 8) or randInt(2, 3)
      for i = 0, length - 1 do column[(start + i) % period] = i == length - 1 and rand() < 0.35 and GLOSS[1] or MENISCUS end
    end
    for frame = 0, FRAMES - 1 do
      for y = 0, 15 do
        local source = (y - frame * speed) % period
        img:drawPixel(x, frame * 16 + y, hex(column[source]))
      end
    end
  end
  return img
end

-- The lace, drawn into the free corner of the figure's sheet where the veil's face takes its texture: ten wide, fifteen long
local VEIL_U, VEIL_V, VEIL_W, VEIL_H = 100, 100, 10, 15
local function lace()
  local img = Image(128, 128, ColorMode.RGB)
  local hem = {}
  for x = 0, VEIL_W - 1 do hem[x] = randInt(VEIL_H - 3, VEIL_H - 1) end
  for y = 0, VEIL_H - 1 do
    for x = 0, VEIL_W - 1 do
      local color
      if y < 2 then
        -- The band at the brow, a running stitch of red along it
        color = (y == 1 and x % 2 == 0) and hex(MENISCUS) or hex(THREAD[y == 0 and 3 or 2])
      elseif y <= hem[x] then
        local a, b = (x + y) % 3, (x - y) % 3
        if a == 0 or b == 0 then
          color = hex(THREAD[(a == 0 and b == 0) and 3 or randInt(1, 2)])
        end
      end
      if color then img:drawPixel(VEIL_U + x, VEIL_V + y, color) end
    end
  end
  -- Tears of blood soaked down the lace from under each eye, and dripping past its hem
  for _, eye in ipairs({ 2, 7 }) do
    local x = eye
    for y = 3, hem[x] + 1 do
      if y <= VEIL_H - 1 then img:drawPixel(VEIL_U + x, VEIL_V + y, hex(y > hem[x] and MENISCUS or RED)) end
      if rand() < 0.2 then x = math.max(0, math.min(VEIL_W - 1, x + (rand() < 0.5 and -1 or 1))) end
    end
  end
  return img
end

-- The stain: six frames, each a step further spread, the ragged outline keeping its shape as it grows
local STAIN, STAIN_FRAMES = 48, 6
local RADII = { 5, 9, 13, 16, 19, 22 }
local function stain()
  local img = Image(STAIN, STAIN * STAIN_FRAMES, ColorMode.RGB)
  local waves = {}
  for i = 1, 4 do waves[i] = { phase = rand() * math.pi * 2, depth = 0.03 + rand() * 0.04, count = i + 2 } end
  local function edge(angle, radius)
    local r = 1
    for _, w in ipairs(waves) do r = r + w.depth * math.sin(angle * w.count + w.phase) end
    return radius * r
  end
  local glossX, glossY = randInt(-5, -2), randInt(-5, -2)
  local grain = {}
  for i = 0, STAIN * STAIN - 1 do grain[i] = rand() < 0.55 and 1 or (rand() < 0.6 and 2 or 3) end
  local spatter = {}
  for i = 1, 14 do spatter[i] = { angle = rand() * math.pi * 2, out = 1 + rand() * 4, from = randInt(3, STAIN_FRAMES) } end
  local middle = STAIN / 2 - 0.5
  for frame = 1, STAIN_FRAMES do
    local radius = RADII[frame]
    for y = 0, STAIN - 1 do
      for x = 0, STAIN - 1 do
        local dx, dy = x - middle, y - middle
        local distance = math.sqrt(dx * dx + dy * dy)
        local reach = edge(math.atan(dy, dx), radius)
        if distance <= reach then
          local color
          if reach - distance < 1.6 then
            color = hex(MENISCUS, 200)
          elseif frame >= 3 and math.abs(dy - glossY) < 0.5 and dx - glossX >= 0 and dx - glossX < 3 then
            color = hex(GLOSS[dx - glossX < 1 and 2 or 1], 235)
          else
            color = hex(BLOOD[grain[x + y * STAIN]], 235)
          end
          img:drawPixel(x, (frame - 1) * STAIN + y, color)
        end
      end
    end
    for _, s in ipairs(spatter) do
      if frame >= s.from then
        local r = edge(s.angle, radius) + s.out
        local x, y = math.floor(middle + math.cos(s.angle) * r + 0.5), math.floor(middle + math.sin(s.angle) * r + 0.5)
        if x >= 0 and x < STAIN and y >= 0 and y < STAIN then img:drawPixel(x, (frame - 1) * STAIN + y, hex(MENISCUS, 200)) end
      end
    end
  end
  return img
end

-- The falling slug: eight wide and thirty-two long, its head at the top thinning to a thread, one large drop leading at the foot
local function slug()
  local img = Image(8, 32, ColorMode.RGB)
  local y = 31
  -- The leading drop, round at its foot
  local drop = { { 3, 4 }, { 2, 5 }, { 2, 5 }, { 2, 5 }, { 3, 4 }, { 3, 4 } }
  for i, span in ipairs(drop) do
    for x = span[1], span[2] do img:drawPixel(x, y - i + 1, hex(BLOOD[randInt(1, 2)])) end
    if i == 1 then img:drawPixel(span[1], y, hex(MENISCUS)) end
  end
  img:drawPixel(4, y - 3, hex(GLOSS[2]))
  y = y - #drop
  -- Beads trailing behind, smaller and further apart toward the head
  while y > 1 do
    local gap = randInt(1, 2) + (y < 14 and 1 or 0)
    y = y - gap
    local length = y > 14 and randInt(2, 3) or randInt(1, 2)
    local wide = y > 10
    for i = 0, length - 1 do
      if y - i >= 0 then
        img:drawPixel(4, y - i, hex(BLOOD[randInt(1, 3)], y < 8 and 190 or 255))
        if wide then img:drawPixel(3, y - i, hex(i == 0 and MENISCUS or BLOOD[2], 255)) end
      end
    end
    y = y - length
  end
  return img
end

-- The relic worn over a player's face: nine wide and ten long from the brow, in the top corner of its own small sheet, the box's one face taking it from
-- there. A track of blood runs from under each of the wearer's eyes, which lie at its fifth row and second and sixth columns
local WORN_W, WORN_H = 9, 10
local function worn()
  local img = Image(16, 16, ColorMode.RGB)
  local hem = {}
  for x = 0, WORN_W - 1 do hem[x] = randInt(WORN_H - 2, WORN_H - 1) end
  for y = 0, WORN_H - 1 do
    for x = 0, WORN_W - 1 do
      local color
      if y < 2 then
        color = (y == 1 and x % 2 == 1) and hex(MENISCUS) or hex(THREAD[y == 0 and 3 or 2])
      elseif y <= hem[x] then
        local a, b = (x + y) % 3, (x - y) % 3
        if a == 0 or b == 0 then color = hex(THREAD[(a == 0 and b == 0) and 3 or randInt(1, 2)]) end
      end
      if color then img:drawPixel(x, y, color) end
    end
  end
  for _, eye in ipairs({ 2, 6 }) do
    for y = 5, hem[eye] do img:drawPixel(eye, y, hex(RED)) end
    if hem[eye] + 1 <= WORN_H - 1 then img:drawPixel(eye, hem[eye] + 1, hex(MENISCUS)) end
  end
  return img
end

-- The relic's icon: the veil hanging from its band, widening a little to a ragged hem, its thread a shade lighter than worn so it reads in a slot
local ICON_THREAD = { "#1A1420", "#251D2C", "#33293B" }
local ICON_RED = "#5E1C25"
local function icon()
  local img = Image(16, 16, ColorMode.RGB)
  local hem = {}
  for x = 0, 15 do hem[x] = randInt(12, 14) end
  for y = 2, 14 do
    local widen = y < 4 and 0 or math.min(2, (y - 4) // 3)
    for x = 4 - widen, 11 + widen do
      local color
      if y == 2 then
        color = hex(ICON_THREAD[3])
      elseif y == 3 then
        color = x % 2 == 0 and hex(ICON_RED) or hex(ICON_THREAD[2])
      elseif y <= hem[x] then
        local edge = x == 4 - widen or x == 11 + widen or y == hem[x]
        local a, b = (x + y) % 4, (x - y) % 4
        if edge or a == 0 or b == 0 then color = hex(ICON_THREAD[edge and 1 or ((a == 0 and b == 0) and 3 or 2)]) end
      end
      if color then img:drawPixel(x, y, color) end
    end
  end
  for _, eye in ipairs({ 6, 9 }) do
    for y = 6, hem[eye] do img:drawPixel(eye, y, hex(ICON_RED)) end
    img:drawPixel(eye, hem[eye] + 1, hex(MENISCUS))
  end
  return img
end

-- The Ferryman's oar, on a sheet of its own the figure's oar part takes its faces from: a shaft of silver driftwood, grained along its length and worn
-- paler where the fist holds it, a bone knob at the handle's end, a band of verdigrised iron where the blade begins, and a blade stained with the starry
-- dark of the tide it was dipped in, its rim the bare wood. Its own seed, so the other textures come out the same whatever is drawn
local DRIFT = { "#5C5850", "#6B665C", "#7A7468", "#8A8477", "#9A9486" }
local BONE = { "#8E8774", "#A8A08C", "#BDB6A2" }
local IRON = { "#252C2A", "#33403B", "#4F5E57" }
local TIDE = { "#07060D", "#0C0A16", "#120F20" }
local SPECK, STAR = "#4E4A72", "#B8BCE0"
-- Where each box's faces lie on the sheet, as the model lays them: corner, width (x), height (y), depth (z)
local OAR_BOXES = {
  knob = { 10, 0, 3, 2, 3 }, shaft = { 0, 0, 2, 54, 2 }, band = { 10, 6, 3, 1, 3 },
  neck = { 24, 0, 1, 4, 4 }, blade = { 24, 10, 1, 13, 7 }, tip = { 24, 32, 1, 1, 6 },
}
-- The rows where the fist holds the shaft, from the handle's end
local GRIP_FROM, GRIP_TO = 11, 19
local function oar()
  local saved = seed
  seed = 2026
  local img = Image(128, 128, ColorMode.RGB)
  local function shade(ramp, base)
    local r = rand()
    local i = base
    if r < 0.2 then i = base - 1 elseif r < 0.4 then i = base + 1 end
    return ramp[math.max(1, math.min(#ramp, i))]
  end
  -- Every face of a box, with its own colour for each pixel from a function of its face and place in it
  local function box(b, paint)
    local u, v, w, h, d = b[1], b[2], b[3], b[4], b[5]
    local faces = {
      { "down", u + d, v, w, d }, { "up", u + d + w, v, w, d },
      { "west", u, v + d, d, h }, { "north", u + d, v + d, w, h }, { "east", u + d + w, v + d, d, h }, { "south", u + d + w + d, v + d, w, h },
    }
    for _, face in ipairs(faces) do
      for y = 0, face[5] - 1 do
        for x = 0, face[4] - 1 do
          local color = paint(face[1], x, y, face[4], face[5])
          if color then img:drawPixel(face[2] + x, face[3] + y, hex(color)) end
        end
      end
    end
  end
  -- Driftwood grain: each column of a face keeps a shade down its length, now and then shifting, lighter at the grip
  local grain = {}
  local function wood(face, x, y, w, h, worn)
    local key = face .. x
    if not grain[key] or rand() < 0.15 then grain[key] = randInt(2, 4) end
    local base = grain[key]
    if worn then base = base + 1 end
    return shade(DRIFT, base)
  end
  box(OAR_BOXES.shaft, function(face, x, y, w, h)
    if face == "up" or face == "down" then return DRIFT[3] end
    return wood(face, x, y, w, h, y >= GRIP_FROM and y < GRIP_TO)
  end)
  box(OAR_BOXES.knob, function(face, x, y, w, h)
    if face ~= "up" and face ~= "down" and y == 0 then return BONE[3] end
    return shade(BONE, 2)
  end)
  box(OAR_BOXES.band, function(face, x, y, w, h)
    if face ~= "up" and face ~= "down" and rand() < 0.25 then return IRON[3] end
    return shade(IRON, 2)
  end)
  -- The blade's broad faces are the stained dark within a rim of bare wood; its edges and ends bare wood
  local function stained(face, x, y, w, h, rimBottom)
    local broad = face == "west" or face == "east"
    if not broad then return wood(face, x, y, w, h) end
    if x == 0 or x == w - 1 or (rimBottom and y == h - 1) then return wood(face, x, y, w, h) end
    local r = rand()
    if r < 0.03 then return STAR elseif r < 0.1 then return SPECK end
    return TIDE[randInt(1, 3)]
  end
  box(OAR_BOXES.neck, function(face, x, y, w, h)
    -- The stain climbs only partway up the neck, ragged
    if (face == "west" or face == "east") and y >= 2 + (x % 2) and x > 0 and x < w - 1 then return TIDE[randInt(1, 3)] end
    return wood(face, x, y, w, h)
  end)
  box(OAR_BOXES.blade, function(face, x, y, w, h) return stained(face, x, y, w, h, false) end)
  box(OAR_BOXES.tip, function(face, x, y, w, h) return wood(face, x, y, w, h) end)
  seed = saved
  return img
end

-- The relic slot's empty icon: a pilgrim's hood, its opening a little brighter, in the faint white of the other slots' icons
local function slotIcon()
  local img = Image(16, 16, ColorMode.RGB)
  local line, accent = pc.rgba(255, 255, 255, 90), pc.rgba(255, 255, 255, 110)
  local sides = { [1] = { 7, 8 }, [2] = { 6, 9 }, [3] = { 5, 10 }, [4] = { 4, 11 }, [5] = { 4, 11 } }
  for y, xs in pairs(sides) do
    for _, x in ipairs(xs) do img:drawPixel(x, y, line) end
  end
  for y = 6, 13 do
    img:drawPixel(3, y, line)
    img:drawPixel(12, y, line)
  end
  for x = 3, 12 do img:drawPixel(x, (x % 2 == 1) and 13 or 14, line) end
  for x = 6, 9 do
    img:drawPixel(x, 6, accent)
    img:drawPixel(x, 12, accent)
  end
  for y = 7, 11 do
    img:drawPixel(5, y, accent)
    img:drawPixel(10, y, accent)
  end
  return img
end

-- The Ferryman's Oar's icon, the oar laid corner to corner: a bone knob at the bottom left, the driftwood shaft lit along one side, the iron band, and the
-- blade at the top right stained with the tide's dark inside a rim of bare wood. Worked out per pixel from where its middle falls along the oar and across
-- it, with its own seed
local function oarIcon()
  local saved = seed
  seed = 2027
  local img = Image(16, 16, ColorMode.RGB)
  local fromX, fromY, toX, toY = 1.5, 14.5, 14.6, 1.4
  local length = math.sqrt((toX - fromX) ^ 2 + (toY - fromY) ^ 2)
  local dx, dy = (toX - fromX) / length, (toY - fromY) / length
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5 - fromX, y + 0.5 - fromY
      local along = px * dx + py * dy
      local across = px * -dy + py * dx
      local reach = math.abs(across)
      local color
      if along >= -0.4 and along < 1.6 and reach <= 1.15 then
        color = reach > 0.6 and BONE[1] or BONE[randInt(2, 3)]
      elseif along >= 1.6 and along < 9.4 and reach <= 0.8 then
        local base = across < 0 and 4 or 2
        if rand() < 0.25 then base = base + (rand() < 0.5 and -1 or 1) end
        color = DRIFT[math.max(1, math.min(#DRIFT, base))]
      elseif along >= 9.4 and along < 10.5 and reach <= 1.15 then
        color = across < 0 and IRON[3] or IRON[2]
      elseif along >= 10.5 and along <= length + 0.3 then
        local half = math.min(2.6, 0.9 + (along - 10.5) * 1.1)
        if along > length - 0.9 then half = half - (along - (length - 0.9)) * 1.2 end
        if reach <= half then
          if reach > half - 0.85 or along > length - 0.6 then
            color = DRIFT[across < 0 and 4 or 2]
          else
            local r = rand()
            color = r < 0.03 and STAR or (r < 0.11 and SPECK or TIDE[randInt(1, 3)])
          end
        end
      end
      if color then img:drawPixel(x, y, hex(color)) end
    end
  end
  seed = saved
  return img
end

local veil = bloodVeil()
if blocks then veil:saveAs(blocks .. "/blood_veil.png") end
if entity then
  lace():saveAs(entity .. "/weeper_veil.png")
  stain():saveAs(entity .. "/weeper_tear.png")
  slug():saveAs(entity .. "/weeper_tear_fall.png")
  worn():saveAs(entity .. "/weepers_veil_worn.png")
  oar():saveAs(entity .. "/ferryman_oar.png")
end
if items then
  icon():saveAs(items .. "/weepers_veil.png")
  oarIcon():saveAs(items .. "/ferrymans_oar.png")
end
if slots then slotIcon():saveAs(slots .. "/relic.png") end
if sample then
  local out = Image(160, 160, ColorMode.RGB)
  for by = 0, 9 do
    for bx = 0, 9 do
      for y = 0, 15 do
        for x = 0, 15 do out:drawPixel(bx * 16 + x, by * 16 + y, veil:getPixel(x, y)) end
      end
    end
  end
  out:saveAs(sample)
end
