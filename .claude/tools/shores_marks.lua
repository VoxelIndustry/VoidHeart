-- Draws the pilgrims' marks on the Shores' open land, in the pilgrims' pale stone, and the pale urn every mark keeps.
-- The Weeper's: the rough unworked stone of its menhirs, four plain looks and a weathered top, the face cut with two hollow eyes and black runnels from
-- them, the runnels running on down the courses under it, and the stain they leave at the stone's foot; and the dry crust of the hollow they weep into,
-- dried black blood cracked over the ash.
-- The urn: its sides, banded and cut with runes round its belly, its ledges' tops, its lid with a knob, and its open mouth.
-- The Ferryman's: the stone oars run out beside its barques, the dressed pale stone worn smooth, a faint vein along it and a chip here and there. The
-- barques themselves are the citadel's pale ashlar and flagstone.
-- The Lamplighter's: the fluted dressed stone of its avenues' lamp-posts and their tops, and the lantern cage on each, the pale stone sooted black from the
-- roof down where its flame has burned. The shrines are the citadel's pale ashlar and flagstone, and the flames are the hall's lamps'.
-- The Tallyman's: the dressed stone of its stelae, three plain looks and a top, each face cut with 1 to 10 tally notches, a five to a row in two rows, four
-- strokes and the one across them; and the ledger stone's open book, one picture of two pages of tallied rows cut into six tiles.
-- The Almoner's: the dressed stone of its dais's table and bowls, the table's top worn smooth along its front where alms changed hands and its sides
-- cut by where they stand in the block (the top's edge, a shadow under it, the body set back), and the bowls' stone and their darker insides. The coin
-- heaped in the bowls is the hall's drifts' (shores_textures.lua's coin_drift).
-- The Thurifer's: the great censer hung over each court, the pale stone sooted near black from its lid down, its bowl pierced with a band of crosses
-- and its lid with a ring of holes, and the embers glowing through them laid on a sheet of their own. The court itself is the citadel's pale ashlar and
-- flagstone, and the chain vanilla's.
-- The Precentor's: the great bell hung in each frame, drawn whole on one entity sheet of its renderer's boxes, sooted bronze darkest at its crown with
-- green streaks run down from under its shoulder and a band of square notes on four ridged lines round its waist, its mouth dark inside a worn rim, and
-- its headstock and clapper dark iron; a small bronze and its mouth for its item; and the bell's rope, pale weathered hemp twisted in three strands, with
-- its sally, the striped woollen grip, at its foot. The frame is the citadel's pale ashlar, flagstone and rune-cut ashlar.
-- Params: out=<dir> (a textures/block/shores folder), entity=<dir> (a textures/entity/shores folder, the bell's sheet)
local out = app.params["out"]
local entityOut = app.params["entity"]
local pc = app.pixelColor

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

-- The pilgrims' pale stone, dark joint to lit edge, as shores_citadel.lua has it
local PALE = { hex("#6C675C"), hex("#86806F"), hex("#9F998A"), hex("#B4AE9E"), hex("#C4BEAE"), hex("#D1CBBB"), hex("#DCD7C8"), hex("#E7E3D5"), hex("#F1EEE2") }
-- Rough stone sits a shade under the dressed stone
local ROUGH = 5
-- The black blood, as shores_weeping.lua has it, and the stain it leaves soaked into the stone
local BLOOD = { hex("#0B0608"), hex("#10070A"), hex("#15090D") }
local GLOSS = { hex("#2C2029"), hex("#3F303B") }
local STAIN = { hex("#4E4247"), hex("#6A5D5E"), hex("#857A76") }
local HOLLOW = { hex("#141012"), hex("#1E1A1A"), hex("#2C2724"), hex("#3E3832") }
-- The ash under the crust, as shores_textures.lua has it
local ASH = { hex("#3F3B43"), hex("#4C4850"), hex("#59555D"), hex("#66626A") }
local CRUST = { hex("#140A0E"), hex("#1B0E13"), hex("#231319"), hex("#2D1920"), hex("#3A2329") }
local CUT = { hex("#3D4A40"), hex("#56655A") }

local function clampi(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function pale(i) return PALE[clampi(i, 1, #PALE)] end

local function newImage() return Image(16, 16, ColorMode.RGB) end
local function put(img, x, y, c) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
local function save(img, name) img:saveAs(out .. "/" .. name .. ".png") end

-- Smooth value noise over a wrapping 16 grid, so a stone's weathering runs on across the block's edges
local function smooth(t) return t * t * (3 - 2 * t) end
local function noise(x, y, cell, seed)
  local gx, gy = x // cell, y // cell
  local fx, fy = smooth((x % cell) / cell), smooth((y % cell) / cell)
  local n = 16 // cell
  local function at(cx, cy) return hash(cx % n, cy % n, seed) end
  local top = at(gx, gy) * (1 - fx) + at(gx + 1, gy) * fx
  local bottom = at(gx, gy + 1) * (1 - fx) + at(gx + 1, gy + 1) * fx
  return top * (1 - fy) + bottom * fy
end

-- Rough unworked stone: broad soft patches a shade apart, speckled, with pits and the odd vertical weathering streak, no joints
local function rough(img, seed)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = ROUGH
      local broad = noise(x, y, 8, seed)
      if broad < 0.3 then i = i - 1 elseif broad > 0.72 then i = i + 1 end
      local r = hash(x, y, seed + 1)
      if r < 0.14 then i = i - 1 elseif r > 0.9 then i = i + 1 end
      put(img, x, y, pale(i))
    end
  end
  -- Pits: a dark pixel with its lower lip lit
  for p = 0, 3 do
    local px = math.floor(hash(p, 1, seed + 2) * 16)
    local py = math.floor(hash(p, 2, seed + 2) * 15)
    put(img, px, py, pale(ROUGH - 3))
    put(img, px, (py + 1) % 16, pale(ROUGH + 2))
  end
  -- A weathering streak runs down from the top edge, wrapping, so it carries on into the course below
  if hash(seed, 3, 9) < 0.6 then
    local sx = math.floor(hash(seed, 4, 9) * 16)
    for y = 0, 15 do
      if hash(sx, y, seed + 5) < 0.8 then put(img, sx, y, pale(ROUGH - 1)) end
    end
  end
end

-- The two eyes' runnels, each a black line drifting a pixel aside now and then, swelling to two where it pools a little, a gloss here and there, and a
-- faint soaked shade along one side
local EYES = { 5, 11 }
local function runnel(img, x0, fromY, toY, seed)
  for y = fromY, toY do
    local x = x0 + (noise(x0 * 5, y, 8, seed) > 0.6 and 1 or 0)
    local wide = noise(x0 * 5 + 3, y, 4, seed + 7) > 0.62
    if noise(x0 * 5 + 1, y, 4, seed + 9) > 0.45 and x - 1 >= 0 then put(img, x - 1, y, STAIN[3]) end
    put(img, x, y, BLOOD[1 + (y + x0) % 3])
    if wide and x + 1 <= 15 then put(img, x + 1, y, BLOOD[2]) end
    if hash(x, y, seed + 8) < 0.12 then put(img, x, y, GLOSS[1]) end
  end
end

local weights = 4
for v = 0, weights - 1 do
  local img = newImage()
  rough(img, 20 + v)
  save(img, "weeping_menhir_" .. v)
end

-- Its top: weathered flat, pitted more, the stone's lit shade
local top = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = ROUGH + 1
    local r = hash(x, y, 31)
    if noise(x, y, 4, 32) < 0.3 then i = i - 1 end
    if r < 0.12 then i = i - 2 elseif r > 0.88 then i = i + 1 end
    put(top, x, y, pale(i))
  end
end
save(top, "weeping_menhir_top")

-- The eyes: two rounded hollows under a shadowed brow, deepest at their middles, narrowing into the runnels they weep down
local eye = newImage()
rough(eye, 40)
local EYE_ROW = 6
for _, cx in ipairs(EYES) do
  for x = cx - 2, cx + 2 do put(eye, x, EYE_ROW - 1, pale(ROUGH - 1)) end
  put(eye, cx - 1, EYE_ROW, HOLLOW[3])
  put(eye, cx, EYE_ROW, HOLLOW[2])
  put(eye, cx + 1, EYE_ROW, HOLLOW[3])
  put(eye, cx - 1, EYE_ROW + 1, HOLLOW[2])
  put(eye, cx, EYE_ROW + 1, HOLLOW[1])
  put(eye, cx + 1, EYE_ROW + 1, HOLLOW[2])
  put(eye, cx - 1, EYE_ROW + 2, HOLLOW[4])
  put(eye, cx, EYE_ROW + 2, HOLLOW[1])
  put(eye, cx + 1, EYE_ROW + 2, HOLLOW[4])
  -- The cheek under it catches the light, but where the runnel leaves
  put(eye, cx - 2, EYE_ROW + 2, pale(ROUGH + 1))
  put(eye, cx + 2, EYE_ROW + 2, pale(ROUGH + 1))
  runnel(eye, cx, EYE_ROW + 3, 15, 41)
end
save(eye, "weeping_menhir_eye")

-- The runnels on down the courses under the eyes, from edge to edge so they meet whatever course they run on to
local runnels = newImage()
rough(runnels, 50)
for _, cx in ipairs(EYES) do runnel(runnels, cx, 0, 15, 51) end
save(runnels, "weeping_menhir_runnel")

-- The foot: the runnels come down into a dark stain soaking up from the ground, worst at the bottom
local foot = newImage()
rough(foot, 60)
for _, cx in ipairs(EYES) do runnel(foot, cx, 0, 11, 61) end
for y = 8, 15 do
  for x = 0, 15 do
    local near = math.min(math.abs(x - EYES[1]), math.abs(x - EYES[2]))
    local soak = (y - 8) * 0.55 + (3 - math.min(near, 3)) * 0.7 + noise(x, y, 4, 62) * 2.2
    if soak > 4.6 then put(foot, x, y, BLOOD[1 + (x + y) % 3])
    elseif soak > 3.6 then put(foot, x, y, STAIN[1])
    elseif soak > 2.8 then put(foot, x, y, STAIN[2])
    elseif soak > 2.2 and hash(x, y, 63) < 0.5 then put(foot, x, y, STAIN[3]) end
  end
end
save(foot, "weeping_menhir_foot")

-- The tarn's crust: dried black blood in plates, cracked between them down to the grey ash, the plates' edges curling up lighter
local function crust(img, seed, cracks)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = 2
      local broad = noise(x, y, 8, seed)
      if broad < 0.35 then i = 1 elseif broad > 0.7 then i = 3 end
      if hash(x, y, seed + 1) > 0.9 then i = i + 1 end
      put(img, x, y, CRUST[clampi(i, 1, #CRUST)])
    end
  end
  -- Cracks: short walks that wrap round the edges, the ash showing in them and the plate lifting beside them
  for c = 1, cracks do
    local x = math.floor(hash(c, 1, seed + 2) * 16)
    local y = math.floor(hash(c, 2, seed + 2) * 16)
    local dx, dy = 1, 0
    if hash(c, 3, seed + 2) < 0.5 then dx, dy = 0, 1 end
    for step = 0, 6 + math.floor(hash(c, 4, seed + 2) * 6) do
      put(img, x % 16, y % 16, ASH[1 + math.floor(hash(x, y, seed + 3) * 3)])
      put(img, (x + dy) % 16, (y + dx) % 16, CRUST[5])
      if hash(step, c, seed + 4) < 0.3 then dx, dy = dy, dx end
      x, y = x + dx, y + dy
    end
  end
  -- A last glossy flake or two, still a little wet in the dark
  for g = 0, 1 do
    local gx = math.floor(hash(g, 5, seed) * 16)
    local gy = math.floor(hash(g, 6, seed) * 16)
    put(img, gx, gy, GLOSS[1])
  end
end
local crustCracks = { 4, 5, 3, 6 }
for v = 0, #crustCracks - 1 do
  local img = newImage()
  crust(img, 70 + v * 3, crustCracks[v + 1])
  save(img, "tarn_crust_" .. v)
end

-- The urn's side, its rows as the model's boxes stand: the lip at row 2, neck rows 3 to 4, shoulder 5 to 6, belly 7 to 11, lower belly 12 to 13, foot 14
-- to 15. Lit along each ledge's top edge, shadowed under it, and a band of runes cut round the belly.
local URN_BASE = 6
local function urnStone(img, seed)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = URN_BASE
      local r = hash(x, y, seed)
      if r < 0.14 then i = i - 1 elseif r > 0.88 then i = i + 1 end
      put(img, x, y, pale(i))
    end
  end
end
local side = newImage()
urnStone(side, 80)
for x = 0, 15 do
  put(side, x, 2, pale(URN_BASE + 2))
  put(side, x, 3, pale(URN_BASE - 2))
  put(side, x, 5, pale(URN_BASE + 1))
  put(side, x, 7, pale(URN_BASE + 2))
  put(side, x, 11, pale(URN_BASE - 1))
  put(side, x, 12, pale(URN_BASE - 2))
  put(side, x, 14, pale(URN_BASE - 1))
  put(side, x, 15, pale(URN_BASE - 2))
  -- The band's ruling lines
  put(side, x, 8, CUT[2])
  put(side, x, 10, CUT[2])
end
-- The runes between, a short stroke shape each with a gap after it
local rx, glyph = 0, 0
while rx < 16 do
  local w = 1 + math.floor(hash(glyph, 1, 81) * 2)
  for gx = rx, math.min(15, rx + w - 1) do
    if hash(gx, 9, 82 + glyph) < 0.7 then put(side, gx, 9, CUT[1]) end
  end
  rx = rx + w + 1
  glyph = glyph + 1
end
save(side, "pale_urn_side")

-- Its ledges' tops, worn smooth and lit
local ledge = newImage()
urnStone(ledge, 90)
for y = 0, 15 do
  for x = 0, 15 do
    if hash(x, y, 91) < 0.3 then put(ledge, x, y, pale(URN_BASE + 1)) end
  end
end
save(ledge, "pale_urn_top")

-- Its lid: a rosette of cut lines round the knob's place, the knob's top lit
local lid = newImage()
urnStone(lid, 100)
for y = 5, 10 do
  for x = 5, 10 do
    local edge = x == 5 or x == 10 or y == 5 or y == 10
    if edge then put(lid, x, y, CUT[2]) end
  end
end
for _, d in ipairs({ { 7, 4 }, { 8, 4 }, { 7, 11 }, { 8, 11 }, { 4, 7 }, { 4, 8 }, { 11, 7 }, { 11, 8 } }) do put(lid, d[1], d[2], CUT[1]) end
for y = 7, 8 do for x = 7, 8 do put(lid, x, y, pale(URN_BASE + 2)) end end
save(lid, "pale_urn_lid")

-- Its open mouth, seen from over it: the lip's ring of stone round the dark it opens on
local mouth = newImage()
urnStone(mouth, 110)
for y = 6, 9 do
  for x = 6, 9 do
    local inner = x > 6 and x < 9 and y > 6 and y < 9
    put(mouth, x, y, HOLLOW[inner and 1 or 2])
  end
end
for x = 6, 9 do put(mouth, x, 5, pale(URN_BASE - 2)) end
save(mouth, "pale_urn_mouth")

-- The Ferryman's oars: dressed stone a shade under the urn's, soft patches, a faint vein running the oar's length and a few chips with a lit lip
local OAR_BASE = 5
local oar = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = OAR_BASE
    local broad = noise(x, y, 4, 120)
    if broad < 0.28 then i = i - 1 elseif broad > 0.76 then i = i + 1 end
    local r = hash(x, y, 121)
    if r < 0.1 then i = i - 1 elseif r > 0.93 then i = i + 1 end
    put(oar, x, y, pale(i))
  end
end
local vein = 3 + math.floor(hash(1, 1, 122) * 10)
for y = 0, 15 do
  if hash(vein, y, 123) < 0.75 then put(oar, vein, y, pale(OAR_BASE - 1)) end
  if hash(y, 7, 124) < 0.2 then vein = clampi(vein + (hash(y, 8, 124) < 0.5 and -1 or 1), 1, 14) end
end
for c = 0, 2 do
  local cx = math.floor(hash(c, 1, 125) * 16)
  local cy = math.floor(hash(c, 2, 125) * 15)
  put(oar, cx, cy, pale(OAR_BASE - 3))
  put(oar, cx, cy + 1, pale(OAR_BASE + 2))
end
save(oar, "barque_oar")

-- The Lamplighter's lamp-posts: dressed stone fluted in two-pixel ribs, each rib lit on one side and shadowed on the other, so any slice of the block
-- the shaft's model takes shows them, with soft patches and the odd chip
local POST_BASE = 6
local post = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = POST_BASE
    if x % 3 == 0 then i = i - 2 elseif x % 3 == 2 then i = i + 1 end
    local broad = noise(x, y, 4, 130)
    if broad < 0.25 then i = i - 1 elseif broad > 0.8 then i = i + 1 end
    if hash(x, y, 131) < 0.06 then i = i - 1 end
    put(post, x, y, pale(i))
  end
end
save(post, "lamp_post")
-- Its top and foot, the ribs' ends round a plain middle
local postTop = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = POST_BASE + 1
    local edge = math.min(x, y, 15 - x, 15 - y)
    if edge == 0 then i = POST_BASE - 1 elseif edge < 3 and (x + y) % 3 == 0 then i = POST_BASE - 1 end
    if hash(x, y, 132) < 0.08 then i = i - 1 end
    put(postTop, x, y, pale(i))
  end
end
save(postTop, "lamp_post_top")

-- The lantern cage: the pale stone, sooted black at the rows its roof and cap take and streaked down the posts from there, lighter toward the plate
local SOOT = { hex("#1A1716"), hex("#25211F"), hex("#332E2A"), hex("#45403A") }
local cage = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = POST_BASE - 1 + (hash(x, y, 140) < 0.12 and -1 or 0)
    local c = pale(i)
    -- Soot thickest at the roof's rows, thinning downward in streaks
    local streak = noise(x, 0, 2, 141)
    local soot = y <= 6 and 1 or math.max(0, 1 - (y - 6) / (4 + streak * 7))
    if hash(x, y, 142) < soot * 0.95 then
      local s = soot > 0.85 and 1 + math.floor(hash(x, y, 143) * 2) or 2 + math.floor(hash(x, y, 143) * 3)
      c = SOOT[clampi(s, 1, #SOOT)]
    end
    put(cage, x, y, c)
  end
end
save(cage, "avenue_lamp")

-- The Tallyman's stelae: dressed stone a shade over the menhirs' rough, soft patches, a fine grain and a chip here and there
local STELA_BASE = 6
-- `plain` leaves out the two chips, for a piece one texture repeats along, where they would grid up
local function dressed(img, seed, ox, oy, plain)
  ox = ox or 0
  oy = oy or 0
  for y = 0, img.height - 1 do
    for x = 0, img.width - 1 do
      local i = STELA_BASE
      local broad = noise((x + ox) % 16, (y + oy) % 16, 8, seed)
      if broad < 0.27 then i = i - 1 elseif broad > 0.75 then i = i + 1 end
      local r = hash(x + ox, y + oy, seed + 1)
      if r < 0.08 then i = i - 1 elseif r > 0.95 then i = i + 1 end
      put(img, x, y, pale(i))
    end
  end
  for c = 0, plain and -1 or 1 do
    local cx = math.floor(hash(c, 1, seed + 2) * img.width)
    local cy = math.floor(hash(c, 2, seed + 2) * (img.height - 1))
    put(img, cx, cy, pale(STELA_BASE - 3))
    put(img, cx, cy + 1, pale(STELA_BASE + 2))
  end
end

for v = 0, 2 do
  local img = newImage()
  dressed(img, 150 + v * 7)
  save(img, "tally_stela_" .. v)
end
local stelaTop = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = STELA_BASE + 1
    local edge = math.min(x, y, 15 - x, 15 - y)
    if edge == 0 then i = STELA_BASE end
    local r = hash(x, y, 171)
    if r < 0.1 then i = i - 1 elseif r > 0.92 then i = i + 1 end
    put(stelaTop, x, y, pale(i))
  end
end
save(stelaTop, "tally_stela_top")

-- A notch: a groove one pixel wide, dark, its lower lip catching the light, so the stone between two strokes shows
local GROOVE = 2
local function groove(img, x, y)
  if x < 0 or x > 15 or y < 0 or y > 15 then return end
  put(img, x, y, pale(GROOVE + (hash(x, y, 180) < 0.3 and -1 or 0)))
end
local function lip(img, x, y)
  if x < 0 or x > 15 or y < 0 or y > 15 then return end
  put(img, x, y, pale(STELA_BASE + 2))
end

-- A five to a row, two rows a face, spaced so a count reads from a few blocks off: each stroke a vertical groove a little ragged at its ends, two pixels
-- of stone between two, the fifth a slash rising across the four
local ROWS = { 1, 9 }
local ROW_H = 6
local GROUP_X = 3
local STROKE_GAP = 3
local function notches(img, n, seed)
  for k = 0, n - 1 do
    local row, stroke = k // 5, k % 5
    local top, ox = ROWS[row + 1], GROUP_X
    local bottom = top + ROW_H - 1
    if stroke < 4 then
      local x = ox + stroke * STROKE_GAP
      local from = top + (hash(k, 1, seed) < 0.35 and 1 or 0)
      local to = bottom - (hash(k, 2, seed) < 0.35 and 1 or 0)
      for y = from, to do groove(img, x, y) end
      lip(img, x, to + 1)
    else
      -- From under the first stroke's foot to over the fourth's head
      local x0, x1 = ox - 2, ox + 3 * STROKE_GAP + 2
      for x = x0, x1 do
        local t = (x - x0) / (x1 - x0)
        local y = math.floor(bottom + 0.5 - t * (ROW_H - 1))
        groove(img, x, y)
        lip(img, x, y + 1)
      end
    end
  end
end

for n = 1, 10 do
  local img = newImage()
  dressed(img, 150 + (n % 3) * 7)
  notches(img, n, 200 + n)
  save(img, "tally_stela_notches_" .. n)
end

-- The ledger stone's book: a recessed panel framed by a cut line, two pages bowing from a sunk spine, raised and lit from the top left, each page ruled
-- with rows of small tallies; drawn whole, then cut into six tiles, the top row first
local book = Image(48, 32, ColorMode.RGB)
dressed(book, 190)
local function bput(x, y, c) if x >= 0 and x < 48 and y >= 0 and y < 32 then book:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
-- The panel: a cut frame, its inside a shade down
for y = 3, 28 do
  for x = 3, 44 do
    local i = STELA_BASE - 1 + (hash(x, y, 191) < 0.08 and -1 or 0)
    bput(x, y, pale(i))
  end
end
for x = 2, 45 do bput(x, 2, pale(GROOVE)); bput(x, 29, pale(STELA_BASE + 2)) end
for y = 2, 29 do bput(2, y, pale(GROOVE)); bput(45, y, pale(STELA_BASE + 2)) end
-- The pages: each a raised leaf whose top bows down toward the spine
local function pageTop(x)
  local fromSpine = math.abs(x - 23.5)
  return 6 + (fromSpine < 4 and 2 or fromSpine < 9 and 1 or 0)
end
for x = 5, 42 do
  if x ~= 23 and x ~= 24 then
    local top = pageTop(x)
    local bottom = 26 + (math.abs(x - 23.5) < 4 and 1 or 0)
    for y = top, bottom do
      local i = STELA_BASE + 1
      if x == 5 or x == 25 then i = STELA_BASE + 2 end
      if hash(x, y, 192) < 0.07 then i = i - 1 end
      bput(x, y, pale(i))
    end
    bput(x, top - 1, pale(STELA_BASE + 3))
    bput(x, bottom + 1, pale(GROOVE + 1))
  end
end
-- The far edges' shadow and the spine sunk between the leaves
for y = pageTop(42), 27 do bput(43, y, pale(GROOVE + 1)) end
for y = 8, 27 do bput(23, y, pale(GROOVE)); bput(24, y, pale(GROOVE + 1)) end
-- The leaves' tallied rows, small fives three pixels tall, a row cut short here and there
for page = 0, 1 do
  local left = page == 0 and 7 or 27
  for row = 0, 4 do
    local top = 10 + row * 3 + (row > 1 and 1 or 0)
    local count = 10 - math.floor(hash(page, row, 193) * 4)
    for k = 0, count - 1 do
      local ox = left + (k // 5) * 8
      local stroke = k % 5
      if stroke < 4 then
        for y = top, top + 1 do bput(ox + stroke * 2, y, pale(GROOVE + 1)) end
      else
        bput(ox - 1, top + 1, pale(GROOVE + 1))
        for x = ox, ox + 6 do bput(x, top + (x < ox + 4 and 1 or 0), pale(GROOVE + 1)) end
      end
    end
  end
end
for tile = 0, 5 do
  local img = newImage()
  local ox, oy = (tile % 3) * 16, (tile // 3) * 16
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, book:getPixel(ox + x, oy + y))
    end
  end
  save(img, "ledger_book_" .. tile)
end

-- The Almoner's alms tables: dressed stone a shade under the stelae's
local alms = newImage()
dressed(alms, 260, 0, 0, true)
save(alms, "alms_stone")
-- Its top, worn smooth and a little lighter along its front edge, the top four rows as the model lays it, fading back into the grain
local almsTop = newImage()
dressed(almsTop, 270, 0, 0, true)
for y = 0, 4 do
  for x = 0, 15 do
    local worn = y <= 2 or hash(x, y, 271) < 0.5
    if worn then put(almsTop, x, y, pale(STELA_BASE + 1 + (hash(x, y, 272) < 0.12 and 1 or 0))) end
  end
end
save(almsTop, "alms_table_top")
-- Its side by where each part stands in the block: the top's edge in the top four rows, lit at its top and shadowed at its lip, the body under it
local almsSide = newImage()
dressed(almsSide, 280, 0, 0, true)
for x = 0, 15 do
  put(almsSide, x, 0, pale(STELA_BASE + 2))
  put(almsSide, x, 3, pale(STELA_BASE - 2))
  put(almsSide, x, 4, pale(STELA_BASE - 3))
  put(almsSide, x, 5, pale(STELA_BASE - 1))
end
save(almsSide, "alms_table_side")
-- The bowls: their walls stand in rows 11 to 14 of a side, a rim lit along its top and a groove turned round under it, the foot in the last row
local bowl = newImage()
dressed(bowl, 290, 7, 3)
for x = 0, 15 do
  put(bowl, x, 11, pale(STELA_BASE + 2))
  put(bowl, x, 13, pale(STELA_BASE - 3 + (hash(x, 13, 291) < 0.25 and 1 or 0)))
  put(bowl, x, 15, pale(STELA_BASE - 2))
end
save(bowl, "alms_bowl")
local inside = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = 3
    local r = hash(x, y, 295)
    if r < 0.15 then i = 2 elseif r > 0.85 then i = 4 end
    put(inside, x, y, pale(i))
  end
end
save(inside, "alms_bowl_inside")

-- The Thurifer's censer. Its side by where each part stands in the block: the ring it hangs by in rows 0-1, its lid's two steps in rows 2-5, its bowl
-- in rows 6-12 with a lit rim and a groove under its piercings, and its foot in rows 13-14
local EMBER = { hex("#8E3418"), hex("#D0662A"), hex("#FFB656") }
local HOLE = hex("#120D0B")
-- Dressed stone darkened down a ramp running from the pale stone into soot: fully sooted to row `from`, thinning over `depth` rows below, in soft
-- patches rather than speckle
local RAMP = { SOOT[1], SOOT[2], SOOT[3], SOOT[4], PALE[1], PALE[2], PALE[3], PALE[4], PALE[5], PALE[6], PALE[7], PALE[8], PALE[9] }
local function sooted(img, seed, from, depth)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = STELA_BASE
      local broad = noise(x, y, 8, seed)
      if broad < 0.27 then i = i - 1 elseif broad > 0.75 then i = i + 1 end
      local r = hash(x, y, seed + 1)
      if r < 0.08 then i = i - 1 elseif r > 0.95 then i = i + 1 end
      local reach = depth + noise(x, 0, 4, seed + 2) * 3
      local soot = y <= from and 1 or math.max(0, 1 - (y - from) / reach)
      local shift = math.floor(soot * 8 + (noise(x, y, 4, seed + 3) - 0.5) * 2 + 0.5)
      put(img, x, y, RAMP[clampi(4 + i - math.max(0, shift), 1, #RAMP)])
    end
  end
end
local censerSide = newImage()
sooted(censerSide, 301, 3, 8)
for x = 0, 15 do
  put(censerSide, x, 6, RAMP[clampi(4 + STELA_BASE - 3, 1, #RAMP)])
  put(censerSide, x, 12, RAMP[clampi(4 + STELA_BASE - 3, 1, #RAMP)])
end
local censerSideGlow = newImage()
-- A band of pierced crosses round the bowl, embers bright at their hearts and dull at their arms
for _, cx in ipairs({ 4, 8, 12 }) do
  for _, p in ipairs({ { 0, 0, 3 }, { -1, 0, 2 }, { 1, 0, 2 }, { 0, -1, 2 }, { 0, 1, 1 } }) do
    put(censerSide, cx + p[1], 9 + p[2], HOLE)
    put(censerSideGlow, cx + p[1], 9 + p[2], EMBER[p[3]])
  end
end
-- A ring of holes under the lid's lower lip
for _, hx in ipairs({ 5, 8, 11 }) do
  put(censerSide, hx, 5, HOLE)
  put(censerSideGlow, hx, 5, EMBER[2])
end
save(censerSide, "hung_censer_side")
save(censerSideGlow, "hung_censer_side_glow")
-- Its top: the ring's and the lid's tops, sooted all over, the lower lid's band pierced with a ring of holes
local censerTop = newImage()
-- Evenly sooted: thinning so slowly from far above that it lies the same across
sooted(censerTop, 306, -100, 340)
local censerTopGlow = newImage()
for _, h in ipairs({ { 4, 4 }, { 11, 4 }, { 4, 11 }, { 11, 11 }, { 7, 3 }, { 8, 12 }, { 3, 8 }, { 12, 7 } }) do
  put(censerTop, h[1], h[2], HOLE)
  put(censerTopGlow, h[1], h[2], EMBER[3 - (h[1] + h[2]) % 2])
end
save(censerTop, "hung_censer_top")
save(censerTopGlow, "hung_censer_top_glow")
local censerBottom = newImage()
sooted(censerBottom, 311, -100, 200)
save(censerBottom, "hung_censer_bottom")

-- The Precentor's great bell. Its sheet holds each of its renderer's boxes laid out as an entity model's are: its top and bottom in the first rows, then its
-- four sides in a strip, each side's rows standing at their own height on the bell
local BRONZE = { hex("#1E1712"), hex("#2B2017"), hex("#3A2C1E"), hex("#4C3A26"), hex("#604A2F"), hex("#765C39"), hex("#8C6E45"), hex("#A3845A") }
local VERDIGRIS = { hex("#33473D"), hex("#46604F"), hex("#5A7A64") }
local IRON = { hex("#141416"), hex("#1E1E21"), hex("#29292D"), hex("#36363B"), hex("#46464C") }
local MOUTH = { hex("#0C0907"), hex("#130F0C"), hex("#1A1510") }
local function bronze(i) return BRONZE[clampi(i, 1, #BRONZE)] end
local sheet = Image(128, 128, ColorMode.RGB)
local function sput(x, y, c) sheet:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
-- How sooted a height on the bell is, in pixels under its lintel: black at the crown, clearing down its waist
local function sootAt(height) return clampi(math.floor((22 - height) / 6 + 0.5), 0, 3) end
-- Each box: its sheet corner, size across, tall and deep, the height its top stands at, and whether it is iron
local BOXES = {
  { u = 0, v = 0, w = 24, h = 4, d = 4, y = 0, iron = true },
  { u = 56, v = 0, w = 4, h = 3, d = 6, y = 4 },
  { u = 76, v = 0, w = 2, h = 7, d = 2, y = 23, iron = true },
  { u = 84, v = 0, w = 5, h = 4, d = 5, y = 29, iron = true },
  { u = 0, v = 9, w = 14, h = 2, d = 14, y = 7 },
  { u = 56, v = 9, w = 16, h = 7, d = 16, y = 9 },
  { u = 0, v = 32, w = 20, h = 7, d = 20, y = 16, band = true },
  { u = 0, v = 59, w = 26, h = 5, d = 26, y = 23, ridge = true },
  { u = 0, v = 90, w = 32, h = 3, d = 32, y = 28, lip = true },
}
for index, box in ipairs(BOXES) do
  local seed = 700 + index * 13
  local perimeter = 2 * (box.d + box.w)
  -- Top and bottom: the top sooted with the box's own height, the bottom the dark inside, a worn rim round the lip's
  for y = 0, box.d - 1 do
    for x = 0, box.w - 1 do
      local r = hash(x, y, seed)
      if box.iron then
        sput(box.u + box.d + x, box.v + y, IRON[r < 0.2 and 2 or r > 0.9 and 4 or 3])
        sput(box.u + box.d + box.w + x, box.v + y, IRON[r < 0.3 and 1 or 2])
      else
        local i = 5 - sootAt(box.y) + (r < 0.15 and -1 or r > 0.9 and 1 or 0)
        sput(box.u + box.d + x, box.v + y, bronze(i))
        local rim = math.min(x, y, box.w - 1 - x, box.d - 1 - y)
        local under = MOUTH[r < 0.3 and 1 or r > 0.85 and 3 or 2]
        if box.lip and rim < 3 then under = bronze(rim == 0 and 7 or 5 - rim + (r > 0.8 and 1 or 0)) end
        sput(box.u + box.d + box.w + x, box.v + y, under)
      end
    end
  end
  -- Sides, round the box in one strip: soot by height, a green streak now and then run down from its top, and its band or ridge
  for col = 0, perimeter - 1 do
    local streak = not box.iron and hash(col, 3, seed) < 0.12
    local streakTo = math.floor(hash(col, 4, seed) * box.h * 1.5)
    for row = 0, box.h - 1 do
      local r = hash(col, row, seed + 1)
      local c
      if box.iron then
        c = IRON[row == 0 and 5 or r < 0.2 and 2 or r > 0.88 and 4 or 3]
      else
        local height = box.y + row
        local i = 6 - sootAt(height)
        local broad = noise(col % 16, row, 4, seed + 2)
        if broad < 0.3 then i = i - 1 elseif broad > 0.75 then i = i + 1 end
        if r < 0.1 then i = i - 1 elseif r > 0.94 then i = i + 1 end
        -- The lip's lowest row and the sound bow's top worn bright where hands and weather have rubbed it
        if box.lip and row == box.h - 1 then i = 8 end
        if box.ridge and row == 0 then i = i + 2 end
        if box.ridge and row == 1 then i = i - 2 end
        c = bronze(i)
        if streak and row <= streakTo then c = VERDIGRIS[row == 0 and 3 or r < 0.5 and 1 or 2] end
        -- The band of the Precentor's notes: four ridged lines, square notes standing on and between them
        if box.band and row >= 1 and row <= 5 then
          if row == 1 or row == 5 then
            c = bronze(7)
          else
            local beat = col % 5
            local pitch = 2 + math.floor(hash(col // 5, 7, seed) * 3)
            if beat == 1 and row == pitch then c = bronze(8)
            elseif beat == 2 and row == pitch then c = bronze(7)
            elseif row == 3 and beat ~= 1 and beat ~= 2 and hash(col, 9, seed) < 0.25 then c = bronze(6)
            else c = bronze(3 + (r > 0.7 and 1 or 0)) end
          end
        end
      end
      sput(box.u + col, box.v + box.d + row, c)
    end
  end
end
sheet:saveAs(entityOut .. "/great_bell.png")

-- Its item and particles: the same bronze, and its mouth
local bellItem = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = 6 - sootAt(y + 8) + (hash(x, y, 801) < 0.15 and -1 or hash(x, y, 801) > 0.9 and 1 or 0)
    local c = bronze(i)
    if y == 15 then c = bronze(8) end
    if (x == 4 or x == 11) and y >= 4 and y <= 4 + math.floor(hash(x, 1, 802) * 6) then c = VERDIGRIS[2] end
    put(bellItem, x, y, c)
  end
end
save(bellItem, "great_bell")
local bellMouth = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local rim = math.min(x, y, 15 - x, 15 - y)
    put(bellMouth, x, y, rim == 0 and bronze(7) or rim == 1 and bronze(5) or MOUTH[hash(x, y, 803) < 0.4 and 1 or 2])
  end
end
save(bellMouth, "great_bell_mouth")

-- Its rope: pale weathered hemp, three strands leaning round it, the grooves between them dark and each strand's crown lit
local HEMP = { hex("#3B342B"), hex("#544A3D"), hex("#6B604F"), hex("#827663"), hex("#9A8D77") }
local rope = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local along = (y + x * 2) % 6
    local i = along == 0 and 1 or along == 1 and 2 or along == 5 and 2 or along == 3 and 5 or 4
    if hash(x, y, 811) < 0.12 then i = math.max(1, i - 1) end
    put(rope, x, y, HEMP[i])
  end
end
save(rope, "bell_rope")
-- Its sally: bands of faded red and bone wool, thick and soft, the rope's end frayed out under it
local WOOL = { hex("#4A1C1C"), hex("#642727"), hex("#7E3631") }
local BONE = { hex("#8F8676"), hex("#AAA190"), hex("#C3BBA9") }
local sally = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local band = (y // 2) % 3
    local r = hash(x, y, 821)
    local shade = r < 0.3 and 1 or r > 0.8 and 3 or 2
    put(sally, x, y, band == 1 and BONE[shade] or WOOL[shade])
  end
end
save(sally, "bell_rope_knot")
