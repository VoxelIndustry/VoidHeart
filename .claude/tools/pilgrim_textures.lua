-- Draws the pilgrims' textures: the blood veil that seals a throne hall, the Weeper's lace veil laid on the free corner of the figure's sheet, and the stain and
-- falling slug of the Weeper's tears.
-- The blood veil is a block-wide sheet of black blood pouring down, each column with its own streaks, some falling a pixel a tick and some two, so the
-- whole loop closes in eight frames. The lace is a lattice of black thread over clear holes, a solid band at the brow embroidered in red, its hem ragged,
-- with two tracks of blood running down from where the eyes would be. The stain spreads in six frames, ragged and wet at its rim, at a pixel a sixteenth
-- of a block across its three blocks. The slug is a column of beads falling behind one large drop.
-- The Ferryman's oar is driftwood with a blade stained in the tide's starry dark, on a sheet of its own.
-- The Tallyman's ledger hangs shut on a chain, near-black leather boards over bone page edges, a count cut in its front board that glows green.
-- Its mark is a count of glowing green strokes, the near-white line struck across it, and the long stroke that falls when it runs out.
-- The Tallyman's Ledger, its relic, is a small book of the same leather slung at the small of the back, its icon the ledger hanging from its chain.
-- The Almoner's purse hangs from a gold cord, coins heaped in its mouth and a sigil stitched on its belly that glows green; its biting coin is a
-- gold coin struck with a hood, hiding a red mouth ringed with teeth; its hall's drifts are heaps of the same coins.
-- The Almoner's Purse, its relic, is a small purse of the same leather hung at the hip, its icon the purse hanging from its cord.
-- The Thurifer's censer is tarnished gold on a chain, its lid pierced over glowing embers; its rings of false light are rays of pale gold over a band.
-- The Precentor's Baton, its relic, is a short black rod like its staff, banded in iron inlaid with glowing green, thrust through the belt; its beat is
-- a ring of four arcs closing on the crosshair.
-- The Lamplighter's lantern is a cage of verdigrised bronze round a pale green-white flame, on a sheet of its own, and its nave lamps the same bronze over a
-- wick, their flames tongues of the same fire in four heights, the least guttering; the dark of its hall is a smoky near-black sheet that tiles.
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

-- The Lamplighter's lantern, on a sheet of its own the figure's lantern part takes its faces from: a cage of verdigrised bronze, its bail, cap, roof, four
-- posts and base each lit along their top row and dark along their bottom one, green patina gathered low, and the flame between them pale green-white at
-- its heart, greener and thinner toward its tip, for the glowing pass alone. Its own seed
local BRONZE = { "#2A2620", "#3C352A", "#4F4636", "#6E6148" }
local PATINA = { "#2F4F45", "#3F6B5C", "#5A8C78" }
local FLAME = { "#F2FFE8", "#D8F0C4", "#A8D8A0", "#6FB089", "#3F7E6A" }
local LANTERN_BOXES = {
  bail = { 0, 0, 1, 4, 1 }, cap = { 8, 0, 3, 1, 3 }, roof = { 0, 8, 6, 1, 6 },
  post = { 24, 0, 1, 6, 1 }, base = { 0, 16, 6, 1, 6 }, flame = { 32, 0, 2, 4, 2 },
}
-- One cage face's pixel: a shade of bronze, lit on the top row and dark on the bottom, with patina now and then and more of it low down
local function cageShade(face, x, y, w, h)
  local r = rand()
  if face ~= "up" and face ~= "down" then
    if y == 0 and h > 1 then return BRONZE[4] end
    if y == h - 1 and h > 1 then return BRONZE[1] end
    if r < 0.08 + 0.25 * (y / math.max(1, h - 1)) then return PATINA[randInt(1, 3)] end
  elseif face == "down" then
    if r < 0.3 then return PATINA[randInt(1, 2)] end
    return BRONZE[2]
  end
  if r < 0.2 then return BRONZE[2] elseif r < 0.4 then return BRONZE[4] end
  return BRONZE[3]
end
local function lantern()
  local saved = seed
  seed = 2030
  local img = Image(128, 128, ColorMode.RGB)
  local function box(b, paint)
    local u, v, w, h, d = b[1], b[2], b[3], b[4], b[5]
    local faces = {
      { "down", u + d, v, w, d }, { "up", u + d + w, v, w, d },
      { "west", u, v + d, d, h }, { "north", u + d, v + d, w, h }, { "east", u + d + w, v + d, d, h }, { "south", u + d + w + d, v + d, w, h },
    }
    for _, face in ipairs(faces) do
      for y = 0, face[5] - 1 do
        for x = 0, face[4] - 1 do
          local color, alpha = paint(face[1], x, y, face[4], face[5])
          if color then img:drawPixel(face[2] + x, face[3] + y, hex(color, alpha)) end
        end
      end
    end
  end
  for _, name in ipairs({ "bail", "cap", "roof", "post", "base" }) do box(LANTERN_BOXES[name], cageShade) end
  -- The flame: its sides white-green low, thinning to green at the tip; its ends the heart's colour. Alpha in a few flat steps, for the glowing pass
  box(LANTERN_BOXES.flame, function(face, x, y, w, h)
    if face == "up" then return FLAME[3], 170 end
    if face == "down" then return FLAME[2], 255 end
    if y == 0 then return FLAME[4], 120 end
    if y == 1 then return FLAME[3], 200 end
    if y == h - 1 then return FLAME[2], 230 end
    return FLAME[1], 255
  end)
  seed = saved
  return img
end

-- The nave lamps' cage, a block of verdigrised bronze each box of the lamp takes the part under it from: courses of bronze shades with patina running down
-- in streaks from where rain would sit. Its own seed
local function naveLampFrame()
  local saved = seed
  seed = 2031
  local img = Image(16, 16, ColorMode.RGB)
  local streak = {}
  for x = 0, 15 do streak[x] = rand() < 0.3 and randInt(4, 15) or -1 end
  for y = 0, 15 do
    for x = 0, 15 do
      local color
      if streak[x] >= y then color = PATINA[randInt(1, 3)]
      else
        local r = rand()
        if r < 0.2 then color = BRONZE[2] elseif r < 0.35 then color = BRONZE[4] elseif r < 0.4 then color = BRONZE[1] else color = BRONZE[3] end
      end
      img:drawPixel(x, y, hex(color))
    end
  end
  seed = saved
  return img
end

-- The wick, charred dark with a spark of ember at its tip
local function naveLampWick()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local color = (x + y) % 3 == 0 and "#2A2420" or "#1A1614"
      if y < 4 and (x + y) % 2 == 0 then color = "#6A4A2A" end
      img:drawPixel(x, y, hex(color))
    end
  end
  return img
end

-- A nave lamp's flame at one of its flames, in frames a block tall stacked down the sheet: a tongue of pale green-white standing on the bottom rows
-- between columns 4 and 11, as tall as that flame stands, swaying a column side to side and its tip flickering a row up and down. Every pixel fully
-- clear or fully opaque, so the lamp stays cutout. Guttering, it is small and sunk to its green-blue base
local LAMP_FRAMES = 4
-- How wide the flame is at each height up it, as a share of its widest: narrow on the wick, widest a quarter up, coming to a point at the tip
local function flameProfile(up)
  if up < 0.25 then return 0.55 + up / 0.25 * 0.45 end
  return math.max(0, (1 - up) / 0.75) ^ 0.7
end
local function naveLampFlame(height, guttering)
  local saved = seed
  seed = 2032 + height
  local img = Image(16, 16 * LAMP_FRAMES, ColorMode.RGB)
  local sway = { 0, 1, 0, -1 }
  local tall = { 0, -1, 0, 0 }
  local widest = guttering and 1.2 or 2.1
  for f = 0, LAMP_FRAMES - 1 do
    local h = height + tall[f + 1]
    for y = 16 - h, 15 do
      -- How far up the flame this row is, 0 at its base and 1 just over its tip
      local up = (15 - y) / h
      local half = widest * flameProfile(up)
      local middle = 7.5 + sway[f + 1] * up
      for x = 4, 11 do
        local off = math.abs(x - middle)
        if off <= half + 0.01 then
          local color
          if guttering then color = up < 0.5 and FLAME[5] or FLAME[4]
          elseif up < 0.15 then color = FLAME[5]
          elseif off > half - 1 or up > 0.7 then color = FLAME[3]
          elseif off <= half * 0.5 and up < 0.55 then color = FLAME[1]
          else color = FLAME[2] end
          img:drawPixel(x, f * 16 + y, hex(color))
        end
      end
    end
  end
  seed = saved
  return img
end

-- The dark the Lamplighter's hall falls into beyond its lamps' light, a sheet laid over its floor: smoky near-black with a violet cast, wisps a shade
-- lighter, its alpha thinning a little where the wisps are so the floor shows faintly through. Value noise on a grid that wraps, two octaves, so it tiles
-- without seams. Its own seed
local DARK = { 5, 4, 9 }
local WISP = { 17, 15, 26 }
local function dark()
  local saved = seed
  seed = 2040
  local size = 64
  local img = Image(size, size, ColorMode.RGB)
  local function grid(cells)
    local g = {}
    for i = 0, cells * cells - 1 do g[i] = rand() end
    return function(x, y)
      local step = size / cells
      local gx, gy = x / step, y / step
      local x0, y0 = math.floor(gx), math.floor(gy)
      local fx, fy = gx - x0, gy - y0
      fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
      local function at(cx, cy) return g[(cy % cells) * cells + (cx % cells)] end
      local top = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * fx
      local bottom = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * fx
      return top + (bottom - top) * fy
    end
  end
  -- Octaves fine enough that no one wisp stands out as the sheet repeats every few blocks; the steps cut at shares of the sheet, not values, so
  -- the wisps cover the same share whatever the seed
  local middle, fine = grid(8), grid(16)
  local values, sorted = {}, {}
  for y = 0, size - 1 do
    for x = 0, size - 1 do
      local n = middle(x, y) * 0.6 + fine(x, y) * 0.4
      values[y * size + x] = n
      sorted[#sorted + 1] = n
    end
  end
  table.sort(sorted)
  local function share(p) return sorted[math.floor(#sorted * p)] end
  local faint, mid, bright = share(0.66), share(0.82), share(0.93)
  for y = 0, size - 1 do
    for x = 0, size - 1 do
      local n = values[y * size + x]
      local w = n > bright and 1 or n > mid and 0.6 or n > faint and 0.3 or 0
      local alpha = w == 1 and 215 or w >= 0.6 and 228 or 240
      img:drawPixel(x, y, pc.rgba(math.floor(DARK[1] + (WISP[1] - DARK[1]) * w), math.floor(DARK[2] + (WISP[2] - DARK[2]) * w),
        math.floor(DARK[3] + (WISP[3] - DARK[3]) * w), alpha))
    end
  end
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

-- The Lamplighter's Snuffer as worn, on a sheet of its own its model's boxes take their faces from: a long rod of the lantern's bronze blackened by smoke,
-- a knob at its grip, and at its end a small bell, cap, body and rim, patina gathered on it and its mouth sooty round a last green ember. Its own seed
local SOOT = { "#0B0A0C", "#141216", "#1C1A1E" }
local SNUFFER_BOXES = {
  rod = { 0, 0, 1, 11, 1 }, knob = { 4, 0, 2, 2, 2 }, cap = { 12, 0, 2, 1, 2 }, bell = { 0, 16, 3, 2, 3 }, rim = { 12, 16, 4, 1, 4 },
}
local function paintBox(img, b, paint)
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
local function snuffer()
  local saved = seed
  seed = 2050
  local img = Image(32, 32, ColorMode.RGB)
  -- The rod: blackened bronze, a shade lighter now and then where the smoke wore off, its ends dark
  paintBox(img, SNUFFER_BOXES.rod, function(face, x, y, w, h)
    if face == "up" or face == "down" then return BRONZE[1] end
    local r = rand()
    if r < 0.18 then return BRONZE[2] elseif r < 0.3 then return SOOT[3] end
    return BRONZE[1]
  end)
  paintBox(img, SNUFFER_BOXES.knob, cageShade)
  paintBox(img, SNUFFER_BOXES.cap, cageShade)
  paintBox(img, SNUFFER_BOXES.bell, cageShade)
  -- The rim: bronze round the mouth, soot inside it and an ember at its heart, on both ends since the body hides the one toward the cap
  paintBox(img, SNUFFER_BOXES.rim, function(face, x, y, w, h)
    if face == "up" or face == "down" then
      if x == 0 or y == 0 or x == w - 1 or y == h - 1 then return BRONZE[randInt(2, 3)] end
      if x == 1 and y == 2 then return FLAME[5] end
      return SOOT[randInt(1, 2)]
    end
    return rand() < 0.3 and PATINA[randInt(1, 2)] or BRONZE[3]
  end)
  seed = saved
  return img
end

-- The Tallyman's ledger, on a sheet of its own the figure's ledger part takes its faces from: a chain of dark iron, boards of near-black leather lit along
-- their top row and dark along their bottom one with bronze at their corners, the pages' edges in lines of bone, and on the front board a count of four
-- strokes and the one across them, cut dark, which the glowing plate over it lights green. Its own seed
local LEATHER = { "#161011", "#1F1719", "#2A1F21", "#382A2B" }
local PAGE = { "#8E8774", "#A8A08C", "#BDB6A2", "#CFC8B4" }
local TALLY_CUT = "#0B0809"
local TALLY_GLOW = { "#5FD889", "#9CF6B5", "#D6FFE2" }
local LEDGER_BOXES = {
  chain = { 0, 0, 1, 5, 1 }, back = { 0, 8, 8, 11, 1 }, pages = { 20, 8, 7, 10, 2 }, front = { 0, 24, 8, 11, 1 }, spine = { 40, 8, 1, 11, 4 },
}
-- The count on the front board, in its face's pixels from its top left: four strokes and the slash across them, eight wide and eight tall from its
-- second row, where the glowing plate lies
local function ledgerTally()
  local marks = {}
  for _, x in ipairs({ 1, 3, 5, 7 }) do
    for y = 1, 6 do marks[y * 8 + x] = true end
  end
  for step = 0, 7 do marks[(6 - math.floor(step * 5 / 7 + 0.5)) * 8 + step] = true end
  return marks
end
local function ledger()
  local saved = seed
  seed = 2060
  local img = Image(128, 128, ColorMode.RGB)
  local function leather(face, x, y, w, h)
    if (x == 0 or x == w - 1) and (y == 0 or y == h - 1) and w > 2 and h > 2 then return BRONZE[3] end
    if face ~= "up" and face ~= "down" then
      if y == 0 then return LEATHER[4] end
      if y == h - 1 then return LEATHER[1] end
    end
    local r = rand()
    if r < 0.2 then return LEATHER[3] elseif r < 0.32 then return LEATHER[1] end
    return LEATHER[2]
  end
  paintBox(img, LEDGER_BOXES.chain, function(face, x, y)
    return (y % 2 == 0) and IRON[3] or IRON[1]
  end)
  paintBox(img, LEDGER_BOXES.back, leather)
  paintBox(img, LEDGER_BOXES.spine, leather)
  -- The pages' edges: a line of bone for each few leaves, lighter toward the top
  paintBox(img, LEDGER_BOXES.pages, function(face, x, y, w, h)
    if face == "up" or face == "down" then return (x % 2 == 0) and PAGE[3] or PAGE[2] end
    local shade = (y % 2 == 0) and 3 or 2
    if rand() < 0.15 then shade = shade + (rand() < 0.5 and -1 or 1) end
    return PAGE[math.max(1, math.min(#PAGE, shade))]
  end)
  -- The front board, its count cut dark into its face
  local tally = ledgerTally()
  paintBox(img, LEDGER_BOXES.front, function(face, x, y, w, h)
    if face == "north" and y >= 1 and y <= 8 and tally[(y - 1) * 8 + x] then return TALLY_CUT end
    return leather(face, x, y, w, h)
  end)
  -- The glowing plate over the count: only the cut pixels, brightest where the slash crosses a stroke
  local u, v = 0, 40
  for y = 0, 7 do
    for x = 0, 7 do
      if tally[y * 8 + x] then
        local crossing = tally[(y - 1) * 8 + x] and tally[(y + 1) * 8 + x] and (tally[y * 8 + x - 1] or tally[y * 8 + x + 1])
        local stroke = tally[(y - 1) * 8 + x] or tally[(y + 1) * 8 + x]
        img:drawPixel(u + x, v + y, hex(crossing and TALLY_GLOW[3] or stroke and TALLY_GLOW[2] or TALLY_GLOW[1], 255))
      end
    end
  end
  seed = saved
  return img
end

-- The Snuffer's icon: the rod corner to corner from its knob at the bottom left, a hook at its tip and the bell hanging from it, lit on its left, its rim
-- darker and patina low on it. Brighter than the worn rod, so it reads on a slot
local SHINE = "#8C7D5E"
local SNUFFER_ICON = {
  "................",
  "................",
  "................",
  "..........HHh...",
  ".........R...h..",
  "........Rr..Bb..",
  ".......Rr..BBbd.",
  "......Rr...Bpbd.",
  ".....Rr...BbbppD",
  "....Rr..........",
  "...Rr...........",
  "..Rr............",
  ".KK.............",
  "Kkk.............",
  "kk..............",
  "................",
}
local function snufferIcon()
  local saved = seed
  seed = 2051
  local img = Image(16, 16, ColorMode.RGB)
  local colors = {
    K = SHINE, k = BRONZE[3], H = BRONZE[4], h = BRONZE[3], B = SHINE, b = BRONZE[4], d = BRONZE[3], D = BRONZE[2], p = PATINA[3],
  }
  for y = 1, 16 do
    for x = 1, 16 do
      local c = SNUFFER_ICON[y]:sub(x, x)
      local color = colors[c]
      if c == "R" then color = rand() < 0.3 and BRONZE[4] or BRONZE[3] end
      if c == "r" then color = rand() < 0.3 and BRONZE[1] or BRONZE[2] end
      if color then img:drawPixel(x - 1, y - 1, hex(color)) end
    end
  end
  seed = saved
  return img
end

-- The Tallyman's mark, on a sheet of its own: a stroke of the count three pixels wide and ten tall, lit along its left edge and shaded along its right;
-- the line a player strikes across their count at a stone, two pixels thick and nearly white; and the stroke that falls when a count runs out, eight wide
-- and forty-eight tall on its face, four on its sides, with chisel-cut shading down its length and its ends a shade darker. Its own seed
local TALLY_STRIKE = { "#F2FFF6", "#BDF7CF" }
local function tallyMark()
  local saved = seed
  seed = 2070
  local img = Image(64, 64, ColorMode.RGB)
  local function glow(i) return hex(TALLY_GLOW[i], 255) end
  local function speckled(i)
    local r = rand()
    if r < 0.2 and i > 1 then return glow(i - 1) end
    if r > 0.85 and i < 3 then return glow(i + 1) end
    return glow(i)
  end
  -- A count's stroke at (0, 0)
  for y = 0, 9 do
    local ends = y == 0 or y == 9
    img:drawPixel(0, y, ends and glow(2) or speckled(3))
    img:drawPixel(1, y, ends and glow(2) or speckled(2))
    img:drawPixel(2, y, glow(1))
  end
  -- The struck line at (8, 0), rising from its bottom left to its top right
  for x = 0, 23 do
    local y = 12 - math.floor(x * 12 / 23 + 0.5)
    img:drawPixel(8 + x, y, hex(TALLY_STRIKE[1], 255))
    img:drawPixel(8 + x, y + 1, hex(TALLY_STRIKE[2], 255))
  end
  -- The falling stroke's face at (32, 0)
  local shades = { 1, 2, 3, 3, 3, 3, 2, 1 }
  for y = 0, 47 do
    local ends = y < 2 or y > 45
    for x = 0, 7 do
      local shade = shades[x + 1]
      if ends then shade = math.max(1, shade - 1) end
      img:drawPixel(32 + x, y, (x >= 2 and x <= 5 and not ends) and speckled(shade) or glow(shade))
    end
  end
  -- Its sides at (40, 0), and its ends at (44, 0)
  for y = 0, 47 do
    local ends = y < 2 or y > 45
    for x = 0, 3 do img:drawPixel(40 + x, y, glow((x == 0 or x == 3 or ends) and 1 or 2)) end
  end
  for y = 0, 3 do
    for x = 0, 7 do img:drawPixel(44 + x, y, glow((x == 0 or x == 7 or y == 0 or y == 3) and 1 or 2)) end
  end
  seed = saved
  return img
end
-- The Tallyman's Ledger as carried, on a sheet of its own: a small book five wide, six tall and two deep slung at the small of the back from a short chain,
-- its outer board cut with three strokes and the green one across them, its spine banded in bronze, its top, bottom and fore-edge in lines of bone
local LEDGER_WORN_BOXES = { chain = { 0, 0, 1, 2, 1 }, book = { 0, 4, 5, 6, 2 } }
local function ledgerWorn()
  local saved = seed
  seed = 2080
  local img = Image(32, 32, ColorMode.RGB)
  local function leather(x, y, w, h)
    if (x == 0 or x == w - 1) and (y == 0 or y == h - 1) then return BRONZE[3] end
    if y == 0 then return LEATHER[4] end
    if y == h - 1 then return LEATHER[1] end
    local r = rand()
    if r < 0.2 then return LEATHER[3] elseif r < 0.32 then return LEATHER[1] end
    return LEATHER[2]
  end
  paintBox(img, LEDGER_WORN_BOXES.chain, function(face, x, y) return (y % 2 == 0) and IRON[3] or IRON[1] end)
  paintBox(img, LEDGER_WORN_BOXES.book, function(face, x, y, w, h)
    if face == "up" or face == "down" then
      if x == 0 or x == w - 1 then return LEATHER[2] end
      return (x % 2 == 0) and PAGE[3] or PAGE[2]
    end
    if face == "east" then return (y % 2 == 0) and PAGE[3] or PAGE[2] end
    if face == "west" then return (y == 1 or y == h - 2) and BRONZE[3] or leather(x, y, w, h) end
    if face == "south" then
      local stroke = (x == 1 or x == 2 or x == 3) and y >= 1 and y <= 4
      local slash = y == 4 - x + 1 and x >= 1 and x <= 3
      if slash then return TALLY_GLOW[stroke and 3 or 2] end
      if stroke and x ~= 2 then return TALLY_CUT end
    end
    return leather(x, y, w, h)
  end)
  seed = saved
  return img
end
-- Its icon: the ledger shut, hanging from a loop of chain, its board lit along its top and left, the count cut in it glowing, bone pages down its fore-edge.
-- Lighter than the worn one, so it reads on a slot
local ICON_LEATHER = { "#2A1F21", "#382A2B", "#4A3839", "#5E4A49" }
local function ledgerIcon()
  local saved = seed
  seed = 2081
  local img = Image(16, 16, ColorMode.RGB)
  for _, link in ipairs({ { 6, 1, 2 }, { 7, 1, 3 }, { 5, 2, 2 }, { 8, 2, 3 }, { 6, 3, 3 }, { 7, 3, 2 }, { 7, 4, 3 } }) do
    img:drawPixel(link[1], link[2], hex(IRON[link[3]]))
  end
  for y = 5, 14 do
    for x = 3, 11 do
      local color
      if (x == 3 or x == 11) and (y == 5 or y == 14) then color = SHINE
      elseif y == 5 then color = ICON_LEATHER[4]
      elseif y == 14 or x == 11 then color = ICON_LEATHER[1]
      elseif x == 3 then color = ICON_LEATHER[3]
      else
        local r = rand()
        color = r < 0.2 and ICON_LEATHER[3] or r < 0.3 and ICON_LEATHER[1] or ICON_LEATHER[2]
      end
      img:drawPixel(x, y, hex(color))
    end
    if y >= 6 then img:drawPixel(12, y, hex((y % 2 == 0) and PAGE[4] or PAGE[2])) end
  end
  local strokes = { [5] = true, [7] = true, [9] = true }
  for x = 5, 9, 2 do
    for y = 7, 12 do img:drawPixel(x, y, hex(TALLY_GLOW[y == 7 and 3 or 2])) end
  end
  for step = 0, 6 do
    local x, y = 4 + step, 12 - math.floor(step * 4 / 6 + 0.5)
    img:drawPixel(x, y, hex(strokes[x] and TALLY_GLOW[3] or TALLY_GLOW[2]))
  end
  seed = saved
  return img
end
-- The Almoner's purse, on a sheet of its own the figure's purse part takes its faces from: a cord of tarnished gold thread, a frill of dark leather over
-- the neck its gold drawstring gathers, gold coins showing in its mouth, a belly lit along its top row and dark along its bottom one with gold stitches
-- down its corners, and on its front a sigil stitched dark, a coin's ring round a dot, which the glowing plate over it lights green. Its own seed
local GOLD = { "#3E2C0E", "#5E4516", "#86651F", "#AE872E", "#D4AC45", "#F0D06E", "#FBE9A6" }
local PURSE_LEATHER = { "#24120F", "#341A14", "#46241B", "#5A3024" }
local PURSE_BOXES = {
  cord = { 0, 0, 1, 3, 1 }, frill = { 8, 0, 4, 1, 4 }, neck = { 24, 0, 3, 1, 3 }, upper = { 0, 8, 5, 1, 5 }, belly = { 0, 16, 7, 5, 7 },
  bottom = { 32, 8, 5, 1, 5 },
}
-- The sigil on the belly's front, five by five: a coin's ring and the dot at its heart
local PURSE_SIGIL = { ".###.", "#...#", "#.#.#", "#...#", ".###." }
local function sigilAt(x, y)
  local row = PURSE_SIGIL[y + 1]
  return row ~= nil and x >= 0 and x < 5 and row:sub(x + 1, x + 1) == "#"
end
local function almonerPurse()
  local saved = seed
  seed = 2090
  local img = Image(128, 128, ColorMode.RGB)
  local function leather(face, x, y, w, h)
    if face ~= "up" and face ~= "down" then
      if y == 0 and h > 1 then return PURSE_LEATHER[4] end
      if y == h - 1 and h > 1 then return PURSE_LEATHER[1] end
    end
    local r = rand()
    if r < 0.2 then return PURSE_LEATHER[3] elseif r < 0.32 then return PURSE_LEATHER[1] end
    return PURSE_LEATHER[2]
  end
  paintBox(img, PURSE_BOXES.cord, function(face, x, y)
    return (y % 2 == 0) and GOLD[4] or GOLD[2]
  end)
  -- The frill: ruffled leather round, and coins heaped in its mouth on top
  paintBox(img, PURSE_BOXES.frill, function(face, x, y, w, h)
    if face == "down" then
      if x == 0 or y == 0 or x == w - 1 or y == h - 1 then return (rand() < 0.5) and GOLD[4] or PURSE_LEATHER[1] end
      return GOLD[randInt(5, 7)]
    end
    if face == "up" then return PURSE_LEATHER[2] end
    return (x % 2 == 0) and PURSE_LEATHER[4] or PURSE_LEATHER[2]
  end)
  -- The drawstring wound round the neck
  paintBox(img, PURSE_BOXES.neck, function(face, x, y)
    return (x % 2 == 0) and GOLD[5] or GOLD[3]
  end)
  paintBox(img, PURSE_BOXES.upper, leather)
  paintBox(img, PURSE_BOXES.bottom, function(face, x, y, w, h)
    local r = rand()
    return r < 0.25 and PURSE_LEATHER[2] or PURSE_LEATHER[1]
  end)
  -- The belly: stitches of gold thread down its corners, and the sigil stitched dark into its front
  paintBox(img, PURSE_BOXES.belly, function(face, x, y, w, h)
    if face == "north" and x >= 1 and x <= 5 and sigilAt(x - 1, y) then return TALLY_CUT end
    if face ~= "up" and face ~= "down" and (x == 0 or x == w - 1) and y % 2 == 1 then return GOLD[3] end
    return leather(face, x, y, w, h)
  end)
  -- The glowing plate over the sigil: only its stitches, brightest at the dot
  for y = 0, 4 do
    for x = 0, 4 do
      if sigilAt(x, y) then
        local heart = x == 2 and y == 2
        local lit = y == 0 or x == 0
        img:drawPixel(x, 40 + y, hex(heart and TALLY_GLOW[3] or lit and TALLY_GLOW[2] or TALLY_GLOW[1], 255))
      end
    end
  end
  seed = saved
  return img
end

-- The Almoner's biting coin, a sheet its faces, milled edge and glint take from, twelve pixels across as its renderer lays them: its gold face struck
-- with a pilgrim's hood inside a raised rim; the roof and floor of the mouth it hides, red, ringed with teeth and the floor's tongue paler; its back
-- beaded round a dot; a strip of milled edge; and a white star of a glint for the glowing pass. Its round is worked out as the renderer works it out.
-- Its own seed
local FLESH = { "#1C060A", "#34100F", "#511A1C", "#702629", "#93393A" }
local TEETH = { "#7E7663", "#B7AE95", "#DCD4BC", "#F2ECD8" }
local COIN = 12
local function coinRound(i, j)
  if i < 0 or j < 0 or i >= COIN or j >= COIN then return false end
  local x, z = i + 0.5 - COIN / 2, j + 0.5 - COIN / 2
  return x * x + z * z <= (COIN / 2) * (COIN / 2)
end
local function coinRim(i, j)
  return coinRound(i, j) and not (coinRound(i - 1, j) and coinRound(i + 1, j) and coinRound(i, j - 1) and coinRound(i, j + 1))
end
-- The hood struck on its face: an arch rising to a point, its opening dark
local HOOD = {
  "............",
  "............",
  ".....##.....",
  "....#oo#....",
  "....#oo#....",
  "...#oooo#...",
  "...#oooo#...",
  "...#oooo#...",
  "...######...",
  "............",
  "............",
  "............",
}
local function bitingCoin()
  local saved = seed
  seed = 2100
  local img = Image(64, 32, ColorMode.RGB)
  local function each(u, paint)
    for j = 0, COIN - 1 do
      for i = 0, COIN - 1 do
        if coinRound(i, j) then img:drawPixel(u + i, j, hex(paint(i, j))) end
      end
    end
  end
  -- The face: a raised rim lit toward the top left, a field speckled, the hood struck in it lit on its upper left edges and shadowed on its lower right
  each(0, function(i, j)
    if coinRim(i, j) then return (i + j < COIN - 1) and GOLD[5] or GOLD[3] end
    local mark = HOOD[j + 1]:sub(i + 1, i + 1)
    if mark == "#" then return (i < COIN / 2 and j < 8) and GOLD[6] or GOLD[2] end
    if mark == "o" then return (rand() < 0.3) and GOLD[1] or GOLD[2] end
    local r = rand()
    return r < 0.22 and GOLD[5] or r < 0.36 and GOLD[3] or GOLD[4]
  end)
  -- The mouth's roof and floor: teeth round the rim, every other one and a long fang at each quarter; the roof ridged, the floor a tongue
  -- The fangs, a pixel in from the rim at the middle of each side
  local fangs = { ["1,5"] = true, ["10,6"] = true, ["6,1"] = true, ["5,10"] = true }
  local function tooth(i, j)
    if coinRim(i, j) then return (i + j) % 2 == 0 end
    return fangs[i .. "," .. j] == true
  end
  local function teeth(i, j)
    if tooth(i, j) then
      local edge = coinRim(i, j)
      return edge and TEETH[3 + ((i * 7 + j) % 2)] or TEETH[2]
    end
    if coinRim(i, j) then return FLESH[1] end
    return nil
  end
  each(16, function(i, j)
    local t = teeth(i, j)
    if t then return t end
    local x, z = i + 0.5 - COIN / 2, j + 0.5 - COIN / 2
    local d = math.sqrt(x * x + z * z)
    if d < 1.6 then return FLESH[1] end
    if j % 2 == 0 then return FLESH[4] end
    return (rand() < 0.3) and FLESH[2] or FLESH[3]
  end)
  each(32, function(i, j)
    local t = teeth(i, j)
    if t then return t end
    local x, z = i + 0.5 - COIN / 2, j + 0.5 - COIN / 2
    -- The tongue, a long oval down the middle with a groove along it
    if (x * x) / 6 + (z * z) / 14 <= 1 then
      if math.abs(x) < 0.6 then return FLESH[3] end
      return (rand() < 0.25) and FLESH[4] or FLESH[5]
    end
    return (rand() < 0.3) and FLESH[1] or FLESH[2]
  end)
  -- The back: a ring of beads inside the rim round a dot
  each(48, function(i, j)
    if coinRim(i, j) then return (i + j < COIN - 1) and GOLD[5] or GOLD[3] end
    local x, z = i + 0.5 - COIN / 2, j + 0.5 - COIN / 2
    local d = math.sqrt(x * x + z * z)
    if d > 3.6 and d < 4.6 then return ((i + j) % 2 == 0) and GOLD[6] or GOLD[3] end
    if d < 1 then return GOLD[6] end
    local r = rand()
    return r < 0.22 and GOLD[5] or r < 0.36 and GOLD[3] or GOLD[4]
  end)
  -- The milled edge
  local rim = { GOLD[4], GOLD[5], GOLD[4], GOLD[4] }
  for k = 0, 3 do img:drawPixel(k, 16, hex(rim[k + 1])) end
  -- The glint: a white heart, arms of pale gold fading out
  local glint = {
    { 2, 2, "#FFFFFF", 255 }, { 2, 1, "#FFF6D2", 255 }, { 2, 3, "#FFF6D2", 255 }, { 1, 2, "#FFF6D2", 255 }, { 3, 2, "#FFF6D2", 255 },
    { 2, 0, "#F5D67A", 170 }, { 2, 4, "#F5D67A", 170 }, { 0, 2, "#F5D67A", 170 }, { 4, 2, "#F5D67A", 170 },
  }
  for _, p in ipairs(glint) do img:drawPixel(8 + p[1], 16 + p[2], hex(p[3], p[4])) end
  seed = saved
  return img
end
-- The coin drifts of the Almoner's hall: a top of coins heaped over one another, the gaps between them deep in shadow, each coin's rim lit toward the top
-- left and dark toward the bottom right, some tipped so they show as ovals, now and then a glint; coins run over the edges and come back on the far side,
-- so the tops join whichever way each is turned. Three tops, each with its own seed, and a side of coins edge on in rows. Every pixel opaque
local function wrapPixel(img, x, y, color)
  img:drawPixel(x % 16, y % 16, hex(color))
end
local function coinDriftTop(index)
  local saved = seed
  seed = 2110 + index
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do img:drawPixel(x, y, hex((rand() < 0.3) and GOLD[1] or GOLD[2])) end
  end
  for coin = 1, 14 do
    local cx, cy = rand() * 16, rand() * 16
    local rx = 2.1 + rand() * 0.9
    local ry = (rand() < 0.35) and rx * (0.55 + rand() * 0.2) or rx
    local struck = rand() < 0.5
    for y = math.floor(cy - ry) - 1, math.ceil(cy + ry) + 1 do
      for x = math.floor(cx - rx) - 1, math.ceil(cx + rx) + 1 do
        local dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
        local d = dx * dx + dy * dy
        if d <= 1 then
          local color
          if d > 0.55 then
            color = (dx + dy < -0.2) and GOLD[6] or (dx + dy > 0.3) and GOLD[3] or GOLD[5]
          elseif struck and d < 0.12 then
            color = GOLD[3]
          else
            local r = rand()
            color = r < 0.25 and GOLD[5] or r < 0.35 and GOLD[3] or GOLD[4]
          end
          wrapPixel(img, x, y, color)
        end
      end
    end
  end
  for glint = 1, 1 + index % 2 do
    wrapPixel(img, randInt(0, 15), randInt(0, 15), GOLD[7])
  end
  seed = saved
  return img
end
local function coinDriftSide()
  local saved = seed
  seed = 2120
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    local x = randInt(0, 3)
    for gap = 0, 15 do img:drawPixel(gap, y, hex(GOLD[1])) end
    while x < 20 do
      local length = randInt(3, 6)
      for along = 0, length - 1 do
        local color = (along == 0 or along == length - 1) and GOLD[3] or ((rand() < 0.3) and GOLD[5] or GOLD[4])
        wrapPixel(img, x + along, y, color)
      end
      x = x + length + randInt(0, 1)
    end
  end
  seed = saved
  return img
end
-- The Almoner's Purse as carried, on a sheet of its own: a gold cord, a drawstring wound round its neck, and a belly four wide, three tall and three deep
-- of the purse's oxblood leather, lit along its top row and dark along its bottom one, gold stitches down its corners, a coin stitched on its front and
-- coins showing gold at its mouth. Its own seed
local PURSE_WORN_BOXES = { cord = { 0, 0, 1, 2, 1 }, neck = { 4, 0, 2, 1, 2 }, belly = { 0, 4, 4, 3, 3 } }
local function purseWorn()
  local saved = seed
  seed = 2130
  local img = Image(32, 32, ColorMode.RGB)
  paintBox(img, PURSE_WORN_BOXES.cord, function(face, x, y) return (y % 2 == 0) and GOLD[4] or GOLD[2] end)
  paintBox(img, PURSE_WORN_BOXES.neck, function(face, x, y, w, h)
    if face == "up" then return GOLD[randInt(5, 6)] end
    return (x % 2 == 0) and GOLD[5] or GOLD[3]
  end)
  paintBox(img, PURSE_WORN_BOXES.belly, function(face, x, y, w, h)
    if face == "up" then return (x == 0 or y == 0 or x == w - 1 or y == h - 1) and PURSE_LEATHER[4] or GOLD[randInt(4, 6)] end
    if face == "down" then return (rand() < 0.25) and PURSE_LEATHER[2] or PURSE_LEATHER[1] end
    if face == "north" and y == 1 and (x == 1 or x == 2) then return (x == 1) and GOLD[6] or GOLD[4] end
    if (x == 0 or x == w - 1) and y == 1 then return GOLD[3] end
    if y == 0 then return PURSE_LEATHER[4] end
    if y == h - 1 then return PURSE_LEATHER[1] end
    local r = rand()
    if r < 0.2 then return PURSE_LEATHER[3] elseif r < 0.32 then return PURSE_LEATHER[1] end
    return PURSE_LEATHER[2]
  end)
  seed = saved
  return img
end
-- Its icon: the purse hanging from a loop of gold cord, its frill ruffled over a drawstring, coins showing in its mouth, its belly round and lit along
-- its upper left, gold stitches down its sides and the sigil on its front glowing green. Lighter than the worn one, so it reads on a slot
local ICON_PURSE = { "#3A1D16", "#4E2A1F", "#653628", "#7E4632" }
local function purseIcon()
  local saved = seed
  seed = 2131
  local img = Image(16, 16, ColorMode.RGB)
  for _, p in ipairs({ { 7, 0, 4 }, { 8, 0, 4 }, { 6, 1, 3 }, { 9, 1, 3 }, { 7, 2, 5 }, { 8, 2, 4 } }) do
    img:drawPixel(p[1], p[2], hex(GOLD[p[3]]))
  end
  -- The frill, with coins in its mouth
  for x = 5, 10 do
    img:drawPixel(x, 3, hex((x == 5 or x == 10) and ICON_PURSE[4] or GOLD[(x % 2 == 0) and 6 or 5]))
    img:drawPixel(x, 4, hex((x % 2 == 0) and ICON_PURSE[4] or ICON_PURSE[2]))
  end
  img:drawPixel(7, 3, hex(GOLD[7]))
  -- The drawstring
  for x = 6, 9 do img:drawPixel(x, 5, hex((x % 2 == 0) and GOLD[5] or GOLD[3])) end
  -- The belly: rounded, lit at its upper left and dark at its lower right
  local rows = { { 5, 10 }, { 4, 11 }, { 3, 12 }, { 3, 12 }, { 3, 12 }, { 3, 12 }, { 3, 12 }, { 4, 11 }, { 5, 10 } }
  for i, row in ipairs(rows) do
    local y = 5 + i
    for x = row[1], row[2] do
      local color
      if x == row[1] or y == 6 then color = ICON_PURSE[4]
      elseif x == row[2] or y == 14 then color = ICON_PURSE[1]
      elseif (x == row[1] + 1 or x == row[2] - 1) and y % 2 == 0 then color = GOLD[4]
      else
        local r = rand()
        color = r < 0.2 and ICON_PURSE[3] or r < 0.3 and ICON_PURSE[1] or ICON_PURSE[2]
      end
      img:drawPixel(x, y, hex(color))
    end
  end
  -- The sigil, a coin's ring round a dot
  for _, p in ipairs({ { 7, 8 }, { 8, 8 }, { 6, 9 }, { 9, 9 }, { 6, 10 }, { 9, 10 }, { 7, 11 }, { 8, 11 } }) do
    img:drawPixel(p[1], p[2], hex(TALLY_GLOW[p[2] == 8 and 3 or 2]))
  end
  img:drawPixel(7, 10, hex(TALLY_GLOW[3]))
  seed = saved
  return img
end
-- The Thurifer's censer, on a sheet of its own the figure's censer part takes its faces from: a chain of tarnished gold links, a finial, a lid lit along
-- its top row and pierced round its band with a row of holes, a bowl beaded round its middle over a darker foot; and for the glowing pass only the
-- embers showing through the lid's holes, everything else clear. Its own seed
local CENSER_BOXES = {
  chain = { 0, 0, 1, 7, 1 }, finial = { 4, 0, 2, 1, 2 }, lidTop = { 0, 8, 4, 1, 4 }, lid = { 0, 16, 6, 2, 6 }, bowl = { 0, 26, 7, 3, 7 },
  foot = { 28, 8, 4, 1, 4 }, embers = { 0, 40, 6, 2, 6 },
}
local CENSER_HOLE = "#140D06"
local EMBER = { "#E8892E", "#FFC05A", "#FFE9A6" }
local function censerMetal(face, x, y, w, h)
  if face ~= "up" and face ~= "down" and h > 1 then
    if y == 0 then return GOLD[5] end
    if y == h - 1 then return GOLD[2] end
  end
  local r = rand()
  if r < 0.2 then return GOLD[4] elseif r < 0.32 then return GOLD[2] end
  return GOLD[3]
end
local function censerHole(face, x, y)
  return face ~= "up" and face ~= "down" and y == 1 and x % 2 == 1
end
local function thuriferCenser()
  local saved = seed
  seed = 2140
  local img = Image(64, 64, ColorMode.RGBA)
  paintBox(img, CENSER_BOXES.chain, function(face, x, y) return (y % 2 == 0) and GOLD[4] or GOLD[2] end)
  paintBox(img, CENSER_BOXES.finial, function(face) return face == "up" and GOLD[3] or GOLD[5] end)
  paintBox(img, CENSER_BOXES.lidTop, censerMetal)
  paintBox(img, CENSER_BOXES.lid, function(face, x, y, w, h)
    if censerHole(face, x, y) then return CENSER_HOLE end
    if face == "down" then return (x == 0 or y == 0 or x == w - 1 or y == h - 1) and GOLD[4] or GOLD[2] end
    return censerMetal(face, x, y, w, h)
  end)
  paintBox(img, CENSER_BOXES.bowl, function(face, x, y, w, h)
    if face == "down" then return (x == 0 or y == 0 or x == w - 1 or y == h - 1) and GOLD[4] or CENSER_HOLE end
    if face ~= "up" and y == 1 then return (x % 2 == 0) and GOLD[6] or GOLD[2] end
    return censerMetal(face, x, y, w, h)
  end)
  paintBox(img, CENSER_BOXES.foot, function(face, x, y, w, h)
    return (rand() < 0.3) and GOLD[1] or GOLD[2]
  end)
  -- The embers: only where the lid is pierced, the rest clear
  paintBox(img, CENSER_BOXES.embers, function(face, x, y)
    if censerHole(face, x, y) then return EMBER[randInt(1, 3)] end
    return nil
  end)
  seed = saved
  return img
end
-- A ring of the Thurifer's false light, a sheet its renderer wraps round the ring: in its top twelve rows rays of pale gold rising from a bright foot to
-- their own heights, each fading in a few flat steps; in its bottom four the band it lays on the floor, brightest down its middle. Light and alpha both
-- carry it, as the light is added over a tint of the same sheet. Its own seed
local RAY = { "#C99A3E", "#F6D88A", "#FFF6DA" }
local function hymnRing()
  local saved = seed
  seed = 2150
  local img = Image(32, 16, ColorMode.RGBA)
  local function put(x, y, color, alpha)
    img:drawPixel(x, y, hex(color, alpha))
  end
  -- A low glow along the foot of the wall, thinning upward
  for x = 0, 31 do
    put(x, 11, RAY[3], 230)
    put(x, 10, RAY[2], 140)
    put(x, 9, RAY[2], 70)
  end
  -- Thin straight rays rising from it, a few pixels apart, in a few flat steps of alpha
  local x = randInt(0, 2)
  while x < 32 do
    local height = randInt(4, 8)
    if rand() < 0.3 then height = randInt(9, 12) end
    for up = 0, height - 1 do
      local y = 11 - up
      local through = up / height
      if through < 0.4 then put(x, y, RAY[3], 235)
      elseif through < 0.75 then put(x, y, RAY[3], 160)
      else put(x, y, RAY[2], 95) end
    end
    x = x + randInt(3, 5)
  end
  for x = 0, 31 do
    put(x, 12, RAY[2], 110)
    put(x, 13, RAY[3], (rand() < 0.2) and 200 or 240)
    put(x, 14, RAY[3], (rand() < 0.2) and 200 or 240)
    put(x, 15, RAY[2], 110)
  end
  seed = saved
  return img
end
-- Puffs of the Thurifer's incense, four in a sheet, each a lumpy bank of a few overlapping rounds, lighter on top, in flat steps of alpha
local SMOKE = { "#A8A49C", "#CDCAC2", "#EAE7E0" }
local function incensePuff()
  local saved = seed
  seed = 2160
  local img = Image(64, 64, ColorMode.RGBA)
  for puff = 0, 3 do
    local ox, oy = (puff % 2) * 32, (puff // 2) * 32
    local rounds = {}
    for round = 1, randInt(3, 5) do
      rounds[round] = { x = randInt(9, 22), y = randInt(11, 21), r = randInt(6, 9) }
    end
    for y = 0, 31 do
      for x = 0, 31 do
        local deepest = 0
        for _, round in ipairs(rounds) do
          local d = math.sqrt((x + 0.5 - round.x) ^ 2 + (y + 0.5 - round.y) ^ 2)
          deepest = math.max(deepest, 1 - d / round.r)
        end
        if deepest > 0 then
          local alpha = deepest > 0.55 and 120 or deepest > 0.25 and 80 or 40
          local shade = y < 13 and 3 or y < 21 and 2 or 1
          if rand() < 0.2 then shade = math.max(1, math.min(3, shade + (rand() < 0.5 and 1 or -1))) end
          img:drawPixel(ox + x, oy + y, hex(SMOKE[shade], alpha))
        end
      end
    end
  end
  seed = saved
  return img
end
-- The Thurifer's Censer as carried, on a sheet of its own: a short chain of gold links, a cap, a lid pierced with a hole on each side and a wider bowl
-- beaded round its middle, lit along its top rows and dark along its bottom ones; and, on a sheet of the same layout for the glowing pass, only the
-- lid's holes, lit with embers. Its own seed
local CENSER_WORN_BOXES = { chain = { 0, 0, 1, 3, 1 }, cap = { 6, 0, 2, 1, 2 }, lid = { 0, 6, 3, 1, 3 }, bowl = { 0, 12, 4, 2, 4 } }
local function censerWorn(glow)
  local saved = seed
  seed = glow and 2171 or 2170
  local img = Image(32, 32, ColorMode.RGBA)
  local function holed(face, x) return face ~= "up" and face ~= "down" and x == 1 end
  if glow then
    paintBox(img, CENSER_WORN_BOXES.lid, function(face, x) return holed(face, x) and EMBER[randInt(2, 3)] or nil end)
    seed = saved
    return img
  end
  paintBox(img, CENSER_WORN_BOXES.chain, function(face, x, y) return (y % 2 == 0) and GOLD[5] or GOLD[3] end)
  paintBox(img, CENSER_WORN_BOXES.cap, function(face) return face == "up" and GOLD[3] or GOLD[6] end)
  paintBox(img, CENSER_WORN_BOXES.lid, function(face, x, y, w, h)
    if holed(face, x) then return CENSER_HOLE end
    if face == "down" then return (x == 1 and y == 1) and GOLD[4] or GOLD[5] end
    return (rand() < 0.3) and GOLD[4] or GOLD[5]
  end)
  paintBox(img, CENSER_WORN_BOXES.bowl, function(face, x, y, w, h)
    if face == "down" then return (x == 0 or y == 0 or x == w - 1 or y == h - 1) and GOLD[5] or CENSER_HOLE end
    if face == "up" then return (rand() < 0.3) and GOLD[1] or GOLD[2] end
    if y == 0 then return (x % 2 == 0) and GOLD[6] or GOLD[4] end
    return (rand() < 0.25) and GOLD[2] or GOLD[3]
  end)
  seed = saved
  return img
end
-- Its icon: the censer hanging from a loop of chain, its domed lid pierced with embers showing through, a wisp of smoke rising beside the chain, its
-- bowl round and lit along its upper left over a narrow foot. Lighter than the worn one, so it reads on a slot
local function censerIcon()
  local saved = seed
  seed = 2172
  local img = Image(16, 16, ColorMode.RGBA)
  local function put(x, y, color) img:drawPixel(x, y, hex(color)) end
  -- The chain, a loop at its top
  for _, p in ipairs({ { 7, 0, 5 }, { 8, 0, 5 }, { 6, 1, 4 }, { 9, 1, 4 }, { 7, 2, 6 }, { 8, 3, 4 }, { 7, 4, 6 } }) do put(p[1], p[2], GOLD[p[3]]) end
  -- A wisp of smoke
  for _, p in ipairs({ { 10, 2 }, { 11, 3 }, { 11, 4 }, { 10, 5 } }) do put(p[1], p[2], SMOKE[(p[2] % 2 == 0) and 3 or 2]) end
  -- The finial and the domed lid, pierced
  put(7, 5, GOLD[6]); put(8, 5, GOLD[4])
  for x = 6, 9 do put(x, 6, (x == 6) and GOLD[6] or GOLD[5]) end
  for x = 5, 10 do
    if x == 6 or x == 9 then put(x, 7, CENSER_HOLE) elseif x == 7 or x == 8 then put(x, 7, EMBER[x - 6]) else put(x, 7, (x == 5) and GOLD[6] or GOLD[4]) end
  end
  for x = 5, 10 do put(x, 8, (x == 5) and GOLD[5] or (x == 10) and GOLD[2] or GOLD[4]) end
  -- The bowl, round, beaded round its middle
  local rows = { { 4, 11 }, { 4, 11 }, { 5, 10 }, { 6, 9 } }
  for i, row in ipairs(rows) do
    local y = 8 + i
    for x = row[1], row[2] do
      local color
      if i == 2 then color = (x % 2 == 0) and GOLD[7] or GOLD[3]
      elseif x == row[1] or i == 1 then color = GOLD[6]
      elseif x == row[2] or i == #rows then color = GOLD[2]
      else color = (rand() < 0.25) and GOLD[3] or GOLD[4] end
      put(x, y, color)
    end
  end
  -- The foot
  for x = 6, 9 do put(x, 13, (x == 6) and GOLD[4] or GOLD[2]) end
  for x = 5, 10 do put(x, 14, (x == 5) and GOLD[4] or (x == 10) and GOLD[1] or GOLD[3]) end
  seed = saved
  return img
end
-- The Precentor's echo of another pilgrim's gift: the same sheet, each texel of it laid on four flat steps of pale green by how light it is against the
-- rest of the gift, its clear texels kept clear, so a dark gift still reads pale over the dark figure. No randomness, so it leaves the others' textures be
local ECHO = { hex("#6FC79E"), hex("#96DDB8"), hex("#BDEFD3"), hex("#E4FFF0") }
local function echoOf(src)
  local out = Image(src.width, src.height, ColorMode.RGB)
  local low, high = 1, 0
  local function light(v) return (0.3 * pc.rgbaR(v) + 0.59 * pc.rgbaG(v) + 0.11 * pc.rgbaB(v)) / 255 end
  for px in src:pixels() do
    if pc.rgbaA(px()) > 0 then
      low = math.min(low, light(px()))
      high = math.max(high, light(px()))
    end
  end
  for px in src:pixels() do
    local v = px()
    if pc.rgbaA(v) > 0 then
      local into = high > low and (light(v) - low) / (high - low) or 0.5
      local c = ECHO[math.min(4, 1 + math.floor(into * 4))]
      out:drawPixel(px.x, px.y, pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), pc.rgbaA(v)))
    end
  end
  return out
end
-- The Precentor's Baton as worn, on a sheet of its own its model's boxes take their faces from: a short rod as black as the Precentor's staff with a dark
-- green sheen down one side, a knob of the same tarnished iron as its two bands and its ferrule, each upright face lit along its top and darkened along its
-- bottom; and, on a sheet of the same layout for the glowing pass, only the bands' green inlay. Its own seed
local BATON = { "#090B0A", "#101412", "#171D1A", "#1F2A24" }
local BATON_SHEEN = "#24402F"
local BATON_BOXES = { rod = { 0, 0, 1, 8, 1 }, knob = { 6, 0, 2, 2, 2 }, band = { 6, 6, 2, 1, 2 }, ferrule = { 16, 0, 2, 2, 2 } }
local function batonWorn(glow)
  local saved = seed
  seed = glow and 2181 or 2180
  local img = Image(32, 32, ColorMode.RGBA)
  local upright = { west = true, north = true, east = true, south = true }
  if glow then
    paintBox(img, BATON_BOXES.band, function(face, x) return upright[face] and TALLY_GLOW[(x % 2 == 0) and 2 or 1] or nil end)
    seed = saved
    return img
  end
  paintBox(img, BATON_BOXES.rod, function(face, x, y, w, h)
    if not upright[face] then return BATON[2] end
    if y == 0 then return BATON[4] end
    if y == h - 1 then return BATON[1] end
    if face == "west" and y % 3 ~= 2 then return BATON_SHEEN end
    local r = rand()
    return (r < 0.25) and BATON[3] or (r < 0.4) and BATON[1] or BATON[2]
  end)
  paintBox(img, BATON_BOXES.knob, function(face, x, y, w, h)
    if face == "up" then return (x + y == 0) and IRON[3] or IRON[2] end
    if face == "down" then return IRON[1] end
    if y == 0 then return IRON[3] end
    return (rand() < 0.3) and IRON[2] or IRON[1]
  end)
  paintBox(img, BATON_BOXES.band, function(face, x)
    if upright[face] then return (x % 2 == 0) and IRON[3] or IRON[2] end
    return IRON[1]
  end)
  paintBox(img, BATON_BOXES.ferrule, function(face, x, y, w, h)
    if not upright[face] then return IRON[1] end
    return (y == 0) and IRON[2] or IRON[1]
  end)
  seed = saved
  return img
end
-- Its icon: the baton slanting up to the right, two pixels wide, lit along its upper left, its round knob at the top, two bands of green inlay across it
-- and its ferrule at the foot. Lighter than the worn one, so it reads on a slot
local BATON_ICON = { "#1E2622", "#2C3832", "#3E4E45", "#56695F" }
local BATON_ICON_IRON = { "#4F5E57", "#6E8078", "#93A39B", "#B9C6BF" }
local function batonIcon()
  local img = Image(16, 16, ColorMode.RGBA)
  local function put(x, y, color) img:drawPixel(x, y, hex(color)) end
  for t = 0, 7 do
    put(11 - t, 4 + t, BATON_ICON[(t % 3 == 1) and 4 or 3])
    put(12 - t, 4 + t, BATON_ICON[(t % 2 == 0) and 1 or 2])
  end
  for _, t in ipairs({ 2, 5 }) do
    put(10 - t, 3 + t, TALLY_GLOW[2]); put(11 - t, 4 + t, TALLY_GLOW[3]); put(12 - t, 4 + t, TALLY_GLOW[2]); put(13 - t, 5 + t, TALLY_GLOW[1])
  end
  -- The knob, round, lit to its upper left
  for _, p in ipairs({ { 12, 1, 3 }, { 13, 1, 2 }, { 11, 2, 3 }, { 12, 2, 4 }, { 13, 2, 2 }, { 14, 2, 1 }, { 11, 3, 2 }, { 12, 3, 2 }, { 13, 3, 1 },
    { 14, 3, 1 }, { 13, 4, 1 } }) do
    put(p[1], p[2], BATON_ICON_IRON[p[3]])
  end
  -- The ferrule
  for _, p in ipairs({ { 3, 12, 3 }, { 4, 12, 2 }, { 2, 13, 2 }, { 3, 13, 1 } }) do put(p[1], p[2], BATON_ICON_IRON[p[3]]) end
  return img
end
-- The beat the baton keeps, closing on the crosshair: a row of square cells, in each four arcs of a ring between the crosshair's arms, a pixel wide and
-- each cell's a pixel wider than the last from four across its middle to nine; then the flash on the beat, the nearest ring paler with a tick out from
-- each arc's middle. Alpha carries how faint it is when drawn
local BEAT_CELL = 20
local function batonBeat()
  local img = Image(BEAT_CELL * 7, BEAT_CELL, ColorMode.RGBA)
  local function ring(cell, radius, color, ticks)
    for y = 0, BEAT_CELL - 1 do
      for x = 0, BEAT_CELL - 1 do
        local dx, dy = x + 0.5 - BEAT_CELL / 2, y + 0.5 - BEAT_CELL / 2
        local d = math.sqrt(dx * dx + dy * dy)
        local arc = math.abs(d - radius) < 0.5 and math.min(math.abs(dx), math.abs(dy)) >= radius * 0.38
        local tick = ticks and math.abs(math.abs(dx) - math.abs(dy)) < 0.6 and d > radius + 1 and d < radius + 3
        if arc or tick then img:drawPixel(cell * BEAT_CELL + x, y, hex(color)) end
      end
    end
  end
  for cell = 0, 5 do ring(cell, 4 + cell, TALLY_GLOW[2], false) end
  ring(6, 4, TALLY_GLOW[3], true)
  return img
end
local veil = bloodVeil()
if blocks then
  veil:saveAs(blocks .. "/blood_veil.png")
  naveLampFrame():saveAs(blocks .. "/nave_lamp_frame.png")
  naveLampWick():saveAs(blocks .. "/nave_lamp_wick.png")
  for index = 0, 2 do coinDriftTop(index):saveAs(blocks .. "/coin_drift_" .. index .. ".png") end
  coinDriftSide():saveAs(blocks .. "/coin_drift_side.png")
  local heights = { 3, 6, 7, 8 }
  for flame = 1, 4 do naveLampFlame(heights[flame], flame == 1):saveAs(blocks .. "/nave_lamp_flame_" .. flame .. ".png") end
end
if entity then
  local laced = lace()
  laced:saveAs(entity .. "/weeper_veil.png")
  stain():saveAs(entity .. "/weeper_tear.png")
  slug():saveAs(entity .. "/weeper_tear_fall.png")
  worn():saveAs(entity .. "/weepers_veil_worn.png")
  local oared = oar()
  oared:saveAs(entity .. "/ferryman_oar.png")
  lantern():saveAs(entity .. "/lamplighter_lantern.png")
  dark():saveAs(entity .. "/lamplighter_dark.png")
  snuffer():saveAs(entity .. "/lamplighters_snuffer.png")
  ledger():saveAs(entity .. "/tallyman_ledger.png")
  tallyMark():saveAs(entity .. "/tally_mark.png")
  ledgerWorn():saveAs(entity .. "/tallymans_ledger.png")
  local pursed = almonerPurse()
  pursed:saveAs(entity .. "/almoner_purse.png")
  purseWorn():saveAs(entity .. "/almoners_purse.png")
  local censed = thuriferCenser()
  censed:saveAs(entity .. "/thurifer_censer.png")
  hymnRing():saveAs(entity .. "/hymn_ring.png")
  incensePuff():saveAs(entity .. "/incense_puff.png")
  censerWorn(false):saveAs(entity .. "/thurifers_censer.png")
  censerWorn(true):saveAs(entity .. "/thurifers_censer_glow.png")
  batonWorn(false):saveAs(entity .. "/precentors_baton.png")
  batonWorn(true):saveAs(entity .. "/precentors_baton_glow.png")
  batonBeat():saveAs(entity .. "/baton_beat.png")
  bitingCoin():saveAs(entity .. "/biting_coin.png")
  echoOf(laced):saveAs(entity .. "/precentor_echo_veil.png")
  echoOf(oared):saveAs(entity .. "/precentor_echo_oar.png")
  echoOf(pursed):saveAs(entity .. "/precentor_echo_purse.png")
  echoOf(censed):saveAs(entity .. "/precentor_echo_censer.png")
end
if items then
  icon():saveAs(items .. "/weepers_veil.png")
  oarIcon():saveAs(items .. "/ferrymans_oar.png")
  censerIcon():saveAs(items .. "/thurifers_censer.png")
  snufferIcon():saveAs(items .. "/lamplighters_snuffer.png")
  ledgerIcon():saveAs(items .. "/tallymans_ledger.png")
  purseIcon():saveAs(items .. "/almoners_purse.png")
  batonIcon():saveAs(items .. "/precentors_baton.png")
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
