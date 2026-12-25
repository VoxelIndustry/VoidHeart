-- Draws the Abominations' textures: the three sheets their generated bodies sample, the Amalgamation Organ's blocks, the small frames
-- and harvested parts it takes, and the sigil of their research constellation.
--
--   entity/abomination/flesh.png, earth.png, metal.png, wraith.png   128x192 sheets of even materials, one per region of AbominationBodyPlan.Region:
--       HIDE (0,0,128,64), LIMB (0,64,64,32), TRIM (64,64,64,32), TOOTH (0,96,4,3), CLAW (8,96,8,4), SAC (32,96,48,32),
--       WING (80,96,48,32), FIN (0,104,32,24), SADDLE (0,128,64,32), CARAPACE (64,128,56,16), HORN (64,144,16,16), SPINE (80,144,8,16),
--       GLAND (88,144,24,16), EYE (112,144,8,4), SEAM (0,160,64,16), PIT (0,176,8,4), GAPE (8,176,24,4);
--       everything else stays clear.
--       Boxes of any size sample HIDE, LIMB and TRIM anywhere, so each region is one material tiling on its own period, lit per feature
--       (a sinew, a pebble, a plate's edge) rather than per face. TOOTH and CLAW are painted face by face from their 1x2x1 and 1x1x3 unwraps.
--   block/amalgamation_organ_front.png, _side.png, _top.png   the defiled organ's console: dark wood, muted bronze, a little creeping flesh
--   block/organ_pipe.png, organ_pipe_mouth.png, organ_pipe_end.png   one 4px pipe per 4 columns (u = 0, 4, 8, 12), tiling top to bottom
--   block/organ_case.png, organ_case_cheek.png   the wooden windchest, rails and side panels joining the pipes to the console
--   block/organ_font.png, organ_font_inner.png   the font's carved voidstone basin with its bronze rim, and its stained bowl
--   block/sinewed_organ_pipe*.png, marrowed_organ_pipe*.png   the later ranks' pipes, bound in sinew and swallowed by flesh
--   block/organ_pipe_creep_*.png, amalgamation_organ_creep_*.png   the flesh the fleshier ranks spill over those before them and the console
--   block/knitted_flesh_block.png, kneaded_earth_block.png
--   item/small_flesh_frame.png, small_earth_frame.png, small_metal_frame.png, small_wraith_frame.png, listless_lead_nugget.png, hollow_femur.png,
--        severed_chela.png, ghoul_jaw.png, alms_sac.png, clutching_hand.png, the medium and large frames, knitted_flesh.png,
--        kneaded_earth.png, hooked_dactyl.png, fanned_cirrus.png, flitting_membrane.png, wraith_withers.png, knurled_horn.png,
--        barbed_elytron.png, acrid_gland.png, unlidded_eye.png, whorled_cochlea.png, tarnished_scute.png, bellowing_larynx.png
--   entity/acid_gob.png   a creature's spit in flight
--   entity/abomination/<form>_quickened.png, <form>_ichor.png   each sheet with the bottled bloods' veins over HIDE and LIMB
--   entity/abomination/ichor_glow.png   clear but for Ichor's veins, the glow pass laid over them
--   entity/abomination/wounds/<form>_1-3.png, metal_patched_1-3.png   wounds opening as a body is hurt, and the lead plates over a Metal body's rents
--   entity/abomination/raw.png   a body still knitting in the font, wet dark muscle over the sheets' painted shape
--   entity/abomination/knit_mask.png, knit_mask_raw.png   dissolve masks handing the knitting body from raw muscle to its skin in patches
--   item/quickened_blood.png, ichor.png (from item/stillwater.png), void_clot.png, gilded_clot.png
--   block/font_quickened.png, font_ichor.png   the surface of the blood standing in the font
--   particle/organ_breath_0-3.png, organ_glint.png, font_ripple_0-3.png   the hymn's breath and glint at a pipe's mouth, and the blood's shiver
--   gui/research.png   only the 9x9 sigil at (60,132); every other pixel is copied as it was
--
-- Run from the repository root:
--   "C:/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script .claude/tools/abomination_textures.lua
-- Optional: --script-param "out=<textures root to write>" and --script-param "res=<textures root to read research.png from>" (both default to the mod's).

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local res = app.params["res"] or out
local pc = app.pixelColor
local CLEAR = pc.rgba(0, 0, 0, 0)

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function ramp(...)
  local t = {}
  for i, s in ipairs({ ... }) do t[i] = hex(s) end
  return t
end

local function clamp(v, a, b)
  if v < a then return a elseif v > b then return b end
  return v
end

local function hash(x, y, salt)
  local h = (math.floor(x) * 374761393 + math.floor(y) * 668265263 + (salt or 0) * 982451653) & 0xFFFFFFFF
  h = ((h ~ (h >> 13)) * 1274126177) & 0xFFFFFFFF
  h = h ~ (h >> 16)
  return (h % 65536) / 65536
end

local BAYER = { { 0, 8, 2, 10 }, { 12, 4, 14, 6 }, { 3, 11, 1, 9 }, { 15, 7, 13, 5 } }
local function bayer(x, y)
  return (BAYER[math.floor(y) % 4 + 1][math.floor(x) % 4 + 1] + 0.5) / 16
end

local function rng(seed)
  local s = (seed * 2654435761 + 12345) & 0xFFFFFFFF
  if s == 0 then s = 0x9E3779B9 end
  local r = {}
  function r.next()
    s = s ~ ((s << 13) & 0xFFFFFFFF)
    s = s ~ (s >> 17)
    s = s ~ ((s << 5) & 0xFFFFFFFF)
    return s / 4294967296
  end
  function r.int(a, b) return a + math.floor(r.next() * (b - a + 1)) end
  return r
end

-- Value noise repeating every pw x ph pixels, on cells of cw x ch (which must divide the period)
local function vnoise(x, y, cw, ch, pw, ph, salt)
  local nx, ny = pw // cw, ph // ch
  local gx, gy = x / cw, y / ch
  local x0, y0 = math.floor(gx), math.floor(gy)
  local fx, fy = gx - x0, gy - y0
  local sx, sy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
  local function g(i, j) return hash(i % nx, j % ny, salt) end
  local a = g(x0, y0) + (g(x0 + 1, y0) - g(x0, y0)) * sx
  local b = g(x0, y0 + 1) + (g(x0 + 1, y0 + 1) - g(x0, y0 + 1)) * sx
  return a + (b - a) * sy
end

-- Three octaves, roughly -1..1
local function fbm(x, y, pw, ph, salt, big)
  big = big or 16
  local n = 0.55 * vnoise(x, y, big, big, pw, ph, salt) + 0.3 * vnoise(x, y, big // 2, big // 2, pw, ph, salt + 1)
      + 0.15 * vnoise(x, y, big // 4, big // 4, pw, ph, salt + 2)
  return (n - 0.5) * 2.6
end

local function wrapDelta(a, b, p)
  local d = (a - b) % p
  if d > p / 2 then d = d - p end
  return d
end

-- A wrapping canvas of ramp indices, with colour overrides for features in another material
local function surface(w, h)
  local s = { w = w, h = h, i = {}, o = {} }
  function s.key(x, y) return (math.floor(y) % h) * w + (math.floor(x) % w) + 1 end
  function s.get(x, y) return s.i[s.key(x, y)] end
  function s.put(x, y, v)
    local k = s.key(x, y)
    s.i[k] = v
    s.o[k] = nil
  end
  function s.add(x, y, d)
    local k = s.key(x, y)
    s.i[k] = s.i[k] + d
  end
  function s.paint(x, y, c) s.o[s.key(x, y)] = c end
  function s.painted(x, y) return s.o[s.key(x, y)] ~= nil end
  function s.blit(img, ox, oy, r)
    for y = 0, h - 1 do
      for x = 0, w - 1 do
        local k = y * w + x + 1
        img:drawPixel(ox + x, oy + y, s.o[k] or r[clamp(math.floor(s.i[k] + 0.5), 1, #r)])
      end
    end
  end
  return s
end

-- Base fill: noise around a ramp index, dithered, with two pixels in five (or the given share) a step up or down
local function ground(s, base, spread, salt, big, speckle)
  speckle = speckle or 0.4
  for y = 0, s.h - 1 do
    for x = 0, s.w - 1 do
      local v = base + fbm(x, y, s.w, s.h, salt, big) * spread + (bayer(x, y) - 0.5) * 0.9
      local i = math.floor(v + 0.5)
      local k = hash(x, y, salt + 7)
      if k < speckle / 2 then i = i - 1 elseif k > 1 - speckle / 2 then i = i + 1 end
      s.put(x, y, i)
    end
  end
end

local function mix(a, b, t)
  local function m(u, v) return math.floor(u + (v - u) * t + 0.5) end
  return pc.rgba(m(pc.rgbaR(a), pc.rgbaR(b)), m(pc.rgbaG(a), pc.rgbaG(b)), m(pc.rgbaB(a), pc.rgbaB(b)), 255)
end

-- A height field of overlapping domes around the points, lit from the top left: returns a ramp position for each pixel
local function domes(w, h, pts, fn)
  local H, gap = {}, {}
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local top, second = -0.35, -0.35
      for _, p in ipairs(pts) do
        local dx, dy = wrapDelta(x + 0.5, p.x, w), wrapDelta(y + 0.5, p.y, h)
        local q = (dx * dx + dy * dy) / (p.r * p.r)
        if q < 1 then
          local v = (1 - q) * (0.7 + p.t * 0.5)
          if v > top then
            top, second = v, top
          elseif v > second then
            second = v
          end
        end
      end
      H[y * w + x] = top
      gap[y * w + x] = top - second
    end
  end
  local function at(x, y) return H[(y % h) * w + (x % w)] end
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local gx, gy = at(x + 1, y) - at(x - 1, y), at(x, y + 1) - at(x, y - 1)
      fn(x, y, at(x, y), gx * 0.5 + gy * 0.85, gap[y * w + x])
    end
  end
end

-- Points at least minDist apart on the wrapping canvas
local function scatter(R, w, h, count, minDist, rmin, rmax)
  local pts = {}
  for _ = 1, count * 40 do
    if #pts >= count then break end
    local x, y = R.next() * w, R.next() * h
    local ok = true
    for _, p in ipairs(pts) do
      local dx, dy = wrapDelta(x, p.x, w), wrapDelta(y, p.y, h)
      if dx * dx + dy * dy < minDist * minDist then
        ok = false
        break
      end
    end
    if ok then pts[#pts + 1] = { x = x, y = y, r = rmin + R.next() * (rmax - rmin), t = R.next(), u = R.next() } end
  end
  return pts
end

-- Rounded lumps around the points: fn(x, y, point, d1, d2, dx, dy) with distances in point radii and the offset from its centre
local function lumps(s, pts, fn)
  for y = 0, s.h - 1 do
    for x = 0, s.w - 1 do
      local px, py = x + 0.5, y + 0.5
      local b1, b2, best, bdx, bdy = math.huge, math.huge, nil, 0, 0
      for _, p in ipairs(pts) do
        local dx, dy = wrapDelta(px, p.x, s.w), wrapDelta(py, p.y, s.h)
        local d = math.sqrt(dx * dx + dy * dy) / p.r
        if d < b1 then
          b2, b1, best, bdx, bdy = b1, d, p, dx, dy
        elseif d < b2 then
          b2 = d
        end
      end
      fn(x, y, best, b1, b2, bdx / best.r, bdy / best.r)
    end
  end
end

-- A wandering line: returns its pixels in order, each once
local function wander(s, R, x, y, angle, len, turn)
  local pts, seen = {}, {}
  for t = 0, len do
    local px, py = math.floor(x + 0.5), math.floor(y + 0.5)
    local k = s.key(px, py)
    if not seen[k] then
      seen[k] = true
      pts[#pts + 1] = { x = px, y = py, t = t }
    end
    x, y = x + math.cos(angle), y + math.sin(angle)
    angle = angle + (R.next() - 0.5) * turn
  end
  return pts, seen
end

local function save(img, rel)
  local path = out .. "/" .. rel
  app.fs.makeAllDirectories(app.fs.filePath(path))
  img:saveAs(path)
end

---------------------------------------------------------------------------------------------------------------------------------------
-- Creature sheets
---------------------------------------------------------------------------------------------------------------------------------------

-- MawFlesh's muted wine flesh, dark to light
local FLESH = ramp("#2A1218", "#3E1C24", "#4A2029", "#54242D", "#5E2A33", "#6B3038", "#72363F", "#7A3E46", "#844650", "#8C4C55", "#9A5A62")
local BRUISE = ramp("#3A2232", "#4A2A3A")
-- Stringy red-brown muscle
local MUSCLE = ramp("#2A0E13", "#3A141A", "#4A1A21", "#582127", "#66282D", "#743034", "#82393B", "#904443", "#A0524F", "#B26660")
-- Swollen pale growths, as the gorger's
local TUMOUR = ramp("#4A2029", "#5E2A33", "#7A3E46", "#94545C", "#A86A72", "#B8747E", "#C88A90", "#D8A0A4", "#E2B4B4")
-- Packed brown-grey earth and its pebbles
local EARTH = ramp("#1C1713", "#26201A", "#2F2820", "#383026", "#41382D", "#4A4034", "#54493C", "#5F5446", "#6A5F50")
local PEBBLE = ramp("#34322F", "#45423E", "#56534E", "#68645E", "#7A766F", "#8C877F")
local PEBBLE_WARM = ramp("#3A332C", "#4C443A", "#5E5548", "#706656", "#827866", "#948A78")
local CLAY = ramp("#15100C", "#1C1611", "#241C16", "#2C231B", "#352A20", "#3E3126", "#48392C", "#534233", "#5E4C3A", "#6E5A44")
local STONE = ramp("#1F1E1D", "#2C2A28", "#3A3836", "#484643", "#575450", "#66625E", "#75716C", "#85807A", "#95908A")
local LICHEN = { { hex("#5A6440"), hex("#76804E") }, { hex("#7A7A48"), hex("#96925A") }, { hex("#6E6640"), hex("#8E8456") } }
-- Listless Lead's dull grey-violet (its sin colour #8A8BA6, mostly darker)
local LEAD = ramp("#202130", "#2A2B3A", "#333545", "#3D3F51", "#47495C", "#515367", "#5C5E73", "#686A80", "#75778E", "#8A8BA6", "#9C9DB6", "#B0B1C8")

local function fleshSheet(img)
  -- HIDE: raw wine flesh, sinew streaks, dark dithered pores and a few bruises
  local s = surface(128, 64)
  ground(s, 6, 1.4, 101)
  for y = 0, 63 do
    for x = 0, 127 do
      local b = fbm(x, y, 128, 64, 103) * 0.5 + 0.5
      if b > 0.74 and bayer(x, y) < (b - 0.74) * 7 then
        local i = clamp(s.get(x, y) - 1, 1, #FLESH)
        s.paint(x, y, mix(FLESH[i], BRUISE[2], 0.35))
      end
    end
  end
  local R = rng(105)
  for _ = 1, 44 do
    local a = (R.next() - 0.5) * 1.1
    if R.next() < 0.5 then a = a + math.pi end
    local len = R.int(6, 16)
    local pts, seen = wander(s, R, R.next() * 128, R.next() * 64, a, len, 0.4)
    for _, p in ipairs(pts) do
      if not seen[s.key(p.x, p.y + 1)] then s.put(p.x, p.y + 1, 3) end
    end
    for _, p in ipairs(pts) do
      local tip = p.t <= 1 or p.t >= len - 1
      s.put(p.x, p.y, tip and 8 or (hash(p.x, p.y, 106) < 0.3 and 10 or 9))
    end
  end
  for _ = 1, 170 do
    local x, y = R.int(0, 127), R.int(0, 63)
    if R.next() < 0.3 then
      -- A wider pore: a dithered dark halo, its upper rim in shadow and its lower one catching the light
      for dy = -1, 1 do
        for dx = -1, 2 do
          if bayer(x + dx, y + dy) < 0.35 + (R.next() - 0.5) * 0.3 then s.add(x + dx, y + dy, -2) end
        end
      end
      s.put(x, y, 1)
      if R.next() < 0.6 then s.put(x + 1, y, 2) end
      s.put(x, y - 1, 3)
      s.put(x, y + 1, 8)
    else
      s.put(x, y, R.next() < 0.5 and 1 or 2)
      s.put(x, y + 1, 7)
    end
  end
  s.blit(img, 0, 0, FLESH)

  -- LIMB: muscle in rounded bundles running down the leg, each lit on its left and shadowed on its right, its fine strands
  -- streaked along their length; between bundles a dark parting or a pale sinew
  local m = surface(64, 32)
  local bundleAt, u = {}, 0
  local F = rng(201)
  while u < 64 do
    local b = { start = u, w = F.int(4, 7), base = 5 + F.next() * 2, edge = F.next() < 0.4 and 9 or 2 }
    if u + b.w > 64 then b.w = 64 - u end
    for k = 0, b.w - 1 do bundleAt[u + k] = b end
    u = u + b.w
  end
  for y = 0, 31 do
    for x = 0, 63 do
      local d = (vnoise(x, y, 8, 8, 64, 32, 202) - 0.5) * 3.4 + (vnoise(x, y, 4, 8, 64, 32, 207) - 0.5) * 0.6
      local uu = math.floor(x + d) % 64
      local b = bundleAt[uu]
      local at = uu - b.start
      local v
      if at == b.w - 1 and b.w > 3 then
        v = b.edge
        if b.edge == 9 and hash(x, y, 208) < 0.3 then v = 8 end
      else
        local p = at / math.max(1, b.w - 2)
        v = b.base + (0.45 - p) * 2.6
        local strand = hash(uu, 0, 203)
        if strand < 0.3 then v = v - 0.7 elseif strand > 0.75 then v = v + 0.7 end
        local seg = hash(uu, ((y + math.floor(hash(uu, 1, 203) * 32)) % 32) // 8, 204)
        if seg < 0.15 then v = v - 1 elseif seg > 0.88 then v = v + 1.3 end
        v = v + (bayer(x, y) - 0.5) * 0.6
      end
      local k = hash(x, y, 205)
      if k < 0.08 then v = v - 1 elseif k > 0.95 then v = v + 1 end
      m.put(x, y, math.floor(v + 0.5))
    end
  end
  m.blit(img, 0, 64, MUSCLE)

  -- TRIM: swollen pale growths bulging over each other, lit from the top left, wet at their crowns, dark where they press together,
  -- and crossed by a few dark veins
  local t = surface(64, 32)
  local P = rng(301)
  local pts = scatter(P, 64, 32, 34, 4.0, 3.4, 7.0)
  local crowns = {}
  domes(64, 32, pts, function(x, y, height, lit, gap)
    local v
    if height < 0 or gap < 0.06 then
      v = (hash(x, y, 304) < 0.3) and 1 or 2
    elseif gap < 0.14 then
      v = 3
    else
      v = 3.6 + height * 2.2 + lit * 3.4 + (bayer(x, y) - 0.5) * 0.8
      if height > 0.6 and lit > 0.12 then crowns[#crowns + 1] = { x, y } end
    end
    local k = hash(x, y, 303)
    if height >= 0 and k < 0.08 then v = v - 1 end
    t.put(x, y, math.floor(v + 0.5))
  end)
  -- A wet glint on some crowns
  for i = 1, #crowns, 9 do t.put(crowns[i][1], crowns[i][2], 9) end
  -- Dark veins wandering over the growths, branching once now and then
  for _ = 1, 6 do
    local vein = wander(t, P, P.next() * 64, P.next() * 32, P.next() * math.pi * 2, P.int(9, 16), 0.7)
    for _, q in ipairs(vein) do t.paint(q.x, q.y, mix(FLESH[4], BRUISE[2], 0.4)) end
    if P.next() < 0.6 then
      local q = vein[P.int(2, #vein)]
      local twig = wander(t, P, q.x, q.y, P.next() * math.pi * 2, P.int(3, 5), 0.6)
      for _, r in ipairs(twig) do t.paint(r.x, r.y, FLESH[5]) end
    end
  end
  t.blit(img, 64, 64, TUMOUR)

  -- TOOTH 1x2x1: yellowed bone, the tip (top face, upper side row) lightest, the root darker
  local BONE = ramp("#6E6250", "#8E8068", "#A89A78", "#C2B48C", "#D8CCA4")
  local tooth = { { 3, 5, 2, 3 }, { 4, 5, 3, 3 }, { 3, 4, 2, 2 } }
  for y = 0, 2 do
    for x = 0, 3 do img:drawPixel(x, 96 + y, BONE[tooth[y + 1][x + 1]]) end
  end

  -- CLAW 1x1x3: dark horn, lighter toward its tip
  local HORN = ramp("#1A1312", "#2A201C", "#3C2F28", "#54443A", "#6E5C4C")
  local claw = {
    { 2, 2, 2, 3, 2, 2, 2, 2 },
    { 2, 2, 2, 4, 3, 2, 2, 2 },
    { 2, 2, 2, 5, 4, 2, 2, 2 },
    { 2, 3, 4, 5, 4, 3, 2, 1 },
  }
  for y = 0, 3 do
    for x = 0, 7 do img:drawPixel(8 + x, 96 + y, HORN[claw[y + 1][x + 1]]) end
  end
end

local function earthSheet(img)
  -- HIDE: packed earth, hairline cracks and embedded pebbles each lit on top and casting a shadow under
  local s = surface(128, 64)
  ground(s, 5.5, 1.2, 111)
  for y = 0, 63 do
    for x = 0, 127 do
      local k = hash(x, y, 112)
      if k < 0.035 then s.put(x, y, 8) elseif k > 0.975 then s.put(x, y, 2) end
    end
  end
  local R = rng(113)
  for _ = 1, 18 do
    local pts = wander(s, R, R.next() * 128, R.next() * 64, R.next() * math.pi * 2, R.int(8, 24), 0.9)
    for _, p in ipairs(pts) do
      s.put(p.x, p.y, 1)
      if R.next() < 0.35 then s.put(p.x, p.y + 1, 7) end
    end
    if R.next() < 0.4 then
      local q = pts[R.int(1, #pts)]
      local br = wander(s, R, q.x, q.y, R.next() * math.pi * 2, R.int(3, 7), 0.9)
      for _, p in ipairs(br) do s.put(p.x, p.y, 1) end
    end
  end
  for _ = 1, 120 do
    local x, y = R.int(0, 127), R.int(0, 63)
    local pb = R.next() < 0.4 and PEBBLE_WARM or PEBBLE
    local b = R.int(2, 4)
    local size = R.next()
    if size < 0.45 then
      s.paint(x, y, pb[b + 1])
      s.put(x, y + 1, 2)
    elseif size < 0.8 then
      s.paint(x, y, pb[b + 2])
      s.paint(x + 1, y, pb[b + 1])
      s.paint(x, y + 1, pb[b])
      s.paint(x + 1, y + 1, pb[b - 1])
      s.put(x, y + 2, 2)
      s.put(x + 1, y + 2, 2)
    else
      s.paint(x + 1, y, pb[b + 2])
      s.paint(x, y + 1, pb[b + 1])
      s.paint(x + 1, y + 1, pb[b + 1])
      s.paint(x + 2, y + 1, pb[b])
      s.paint(x + 1, y + 2, pb[b - 1])
      s.paint(x + 2, y, pb[b + 1])
      s.paint(x, y + 2, pb[b])
      s.paint(x + 2, y + 2, pb[b - 1])
      s.put(x, y + 3, 2)
      s.put(x + 1, y + 3, 1)
      s.put(x + 2, y + 3, 2)
      s.put(x + 3, y + 2, 3)
    end
  end
  s.blit(img, 0, 0, EARTH)

  -- LIMB: twisted root, its bark in sinuous strands parted by dark furrows, caked over in places with dark clay lit along its upper rim
  local m = surface(64, 32)
  local strandAt, u = {}, 0
  local Q = rng(214)
  while u < 64 do
    local b = { start = u, w = Q.int(2, 5), base = 6 + Q.next() * 2 }
    if u + b.w > 64 then b.w = 64 - u end
    for k = 0, b.w - 1 do strandAt[u + k] = b end
    u = u + b.w
  end
  for y = 0, 31 do
    for x = 0, 63 do
      local d = (vnoise(x, y, 8, 8, 64, 32, 211) - 0.5) * 4.4 + (vnoise(x, y, 4, 8, 64, 32, 212) - 0.5) * 1.6
      local uu = math.floor(x + d) % 64
      local b = strandAt[uu]
      local at = uu - b.start
      local v
      if at == b.w - 1 then
        v = 2
      else
        v = b.base + (0.4 - at / math.max(1, b.w - 2)) * 2.2
        local seg = hash(uu, ((y + math.floor(hash(uu, 1, 213) * 32)) % 32) // 4, 216)
        if seg < 0.2 then v = v - 1 elseif seg > 0.9 then v = v + 1 end
      end
      local k = hash(x, y, 213)
      if k < 0.12 then v = v - 1 elseif k > 0.92 then v = v + 1 end
      m.put(x, y, math.floor(v + 0.5))
    end
  end
  -- Clay packed over the root: flat and dark, dithered at its edges, its top edge catching the light
  local caked = {}
  for y = 0, 31 do
    for x = 0, 63 do
      local c = fbm(x, y, 64, 32, 217, 16) * 0.5 + 0.5
      caked[y * 64 + x] = c > 0.6 or (c > 0.55 and bayer(x, y) < (c - 0.55) * 10)
    end
  end
  local function isCaked(x, y) return caked[(y % 32) * 64 + (x % 64)] end
  for y = 0, 31 do
    for x = 0, 63 do
      if isCaked(x, y) then
        local v = 4 + (vnoise(x, y, 4, 4, 64, 32, 218) - 0.5) * 2
        if not isCaked(x, y - 1) then v = 6.5 elseif not isCaked(x, y + 1) then v = 2.5 end
        local k = hash(x, y, 219)
        if k < 0.15 then v = v - 1 elseif k > 0.9 then v = v + 1 end
        m.put(x, y, math.floor(v + 0.5))
      end
    end
  end
  m.blit(img, 0, 64, CLAY)

  -- TRIM: grey boulders, each lit on top and dark in the cracks between, flecked with lichen on their upper sides
  local t = surface(64, 32)
  local P = rng(311)
  local pts = scatter(P, 64, 32, 30, 5, 4.2, 6.5)
  local tops = {}
  lumps(t, pts, function(x, y, p, d1, d2, dx, dy)
    local crease = d2 - d1
    local v
    if crease < 0.1 then
      v = 2
    elseif crease < 0.2 then
      v = 3
    else
      local light = -(dx * 0.5 + dy * 0.85)
      v = 5.6 + (p.t - 0.5) * 1.6 + light * 1.7 - d1 * 0.7 + (bayer(x, y) - 0.5) * 0.8
      if light > 0.35 and d1 < 0.85 then tops[#tops + 1] = { x, y } end
    end
    local k = hash(x, y, 312)
    if k < 0.15 then v = v - 1 elseif k > 0.88 then v = v + 1 end
    t.put(x, y, math.floor(v + 0.5))
  end)
  for _ = 1, 26 do
    local at = tops[P.int(1, #tops)]
    local pair = LICHEN[P.int(1, #LICHEN)]
    local x, y = at[1], at[2]
    for k = 1, P.int(2, 5) do
      t.paint(x, y, k == 1 and pair[2] or pair[1])
      local d = P.int(1, 4)
      if d == 1 then x = x + 1 elseif d == 2 then x = x - 1 elseif d == 3 then y = y + 1 else x = x + 1 end
    end
  end
  t.blit(img, 64, 64, STONE)

  -- TOOTH: a grey stone fang
  local FANG = ramp("#3E3C3A", "#555350", "#6C6A66", "#858279", "#A09C93")
  local tooth = { { 3, 5, 2, 3 }, { 4, 5, 3, 3 }, { 3, 3, 2, 2 } }
  for y = 0, 2 do
    for x = 0, 3 do img:drawPixel(x, 96 + y, FANG[tooth[y + 1][x + 1]]) end
  end

  -- CLAW: stone, paler toward the tip
  local claw = {
    { 2, 2, 2, 3, 2, 2, 2, 2 },
    { 2, 2, 2, 4, 3, 2, 2, 2 },
    { 2, 2, 2, 5, 4, 2, 2, 2 },
    { 2, 3, 4, 5, 4, 3, 2, 1 },
  }
  for y = 0, 3 do
    for x = 0, 7 do img:drawPixel(8 + x, 96 + y, STONE[claw[y + 1][x + 1] + 1]) end
  end
end

local function metalSheet(img)
  -- HIDE: dull lead plates, faint hammer dimples, a few dark seams lit along the plate below them
  -- Two courses of broad plates whose joints don't line up, each plate a shade off its neighbours, the metal smooth but for dimples
  local s = surface(128, 64)
  local bands = { { 0, 30 }, { 30, 64 } }
  local seams = { { 22, 83 }, { 51, 108 } }
  local tone = { [11] = 0, [12] = -0.6, [21] = 0.5, [22] = -0.2 }
  local R = rng(121)
  local function plate(x, y)
    local b = (y < 30) and 1 or 2
    local xs = seams[b]
    return b * 10 + ((x >= xs[1] and x < xs[2]) and 1 or 2)
  end
  for y = 0, 63 do
    for x = 0, 127 do
      local v = 6.5 + tone[plate(x, y)] + fbm(x, y, 128, 64, 122, 32) * 1.1 + (vnoise(x, y, 8, 8, 128, 64, 126) - 0.5) * 0.8
          + (hash(x, y, 127) - 0.5) * 0.7
      local i = math.floor(v + 0.5)
      local k = hash(x, y, 123)
      if k < 0.05 then i = i - 1 elseif k > 0.96 then i = i + 1 end
      s.put(x, y, i)
    end
  end
  -- Hammer dimples: a dent's upper side in shadow, its lower side lit
  for _ = 1, 150 do
    local x, y = R.int(0, 127), R.int(0, 63)
    local wide = R.next() < 0.5
    s.add(x, y, -1)
    s.add(x, y + 1, 1)
    if wide then
      s.add(x + 1, y, -1)
      s.add(x + 1, y + 1, 1)
    end
  end
  for _ = 1, 40 do s.put(R.int(0, 127), R.int(0, 63), 3) end
  for b = 1, 2 do
    local y = bands[b][1]
    for x = 0, 127 do
      s.put(x, y, hash(x, y, 124) < 0.3 and 3 or 2)
      s.add(x, y + 1, 1)
      s.add(x, y - 1, -1)
    end
    for _, sx in ipairs(seams[b]) do
      for yy = bands[b][1] + 1, bands[b][2] - 1 do
        s.put(sx, yy, hash(sx, yy, 125) < 0.3 and 3 or 2)
        s.add(sx + 1, yy, 1)
        s.add(sx - 1, yy, -1)
      end
    end
  end
  s.blit(img, 0, 0, LEAD)

  -- LIMB: darker lead drawn into a vertical grain, with a few bright scratches
  local m = surface(64, 32)
  for y = 0, 31 do
    for x = 0, 63 do
      local col = hash(x, 0, 221)
      local v = 4.6
      if col < 0.25 then v = v - 1 elseif col > 0.78 then v = v + 1 end
      local seg = hash(x, ((y + math.floor(hash(x, 1, 222) * 32)) % 32) // 8, 223)
      if seg < 0.2 then v = v - 1 elseif seg > 0.85 then v = v + 1 end
      v = v + (vnoise(x, y, 8, 16, 64, 32, 224) - 0.5) * 0.9
      local k = hash(x, y, 225)
      if k < 0.08 then v = v - 1 elseif k > 0.95 then v = v + 1 end
      m.put(x, y, math.floor(v + 0.5))
    end
  end
  local Q = rng(226)
  for _ = 1, 10 do
    local x, y = Q.int(0, 63), Q.int(0, 31)
    for k = 0, Q.int(3, 8) do m.put(x, y + k, k == 0 and 9 or 8) end
  end
  for _ = 1, 24 do m.put(Q.int(0, 63), Q.int(0, 31), 2) end
  m.blit(img, 0, 64, LEAD)

  -- TRIM: lighter riveted plate, rivets set irregularly, each domed and lit from the top left
  local t = surface(64, 32)
  ground(t, 8, 0.9, 321, 16, 0.1)
  for x = 0, 63 do
    t.put(x, 13, hash(x, 13, 322) < 0.3 and 4 or 3)
    t.add(x, 14, 1)
    t.add(x, 12, -1)
  end
  for _, sx in ipairs({ 23, 49 }) do
    local y0, y1 = 14, 31
    if sx == 49 then y0, y1 = 0, 12 end
    for y = y0, y1 do
      t.put(sx, y, 3)
      t.add(sx + 1, y, 1)
      t.add(sx - 1, y, -1)
    end
  end
  local P = rng(323)
  local rivets = scatter(P, 64, 32, 40, 5.2, 0, 0)
  for _, r in ipairs(rivets) do
    local x, y = math.floor(r.x), math.floor(r.y)
    if r.t < 0.7 then
      t.put(x, y, 11)
      t.put(x + 1, y, 9)
      t.put(x, y + 1, 8)
      t.put(x + 1, y + 1, 6)
      t.put(x + 2, y + 1, 5)
      t.put(x + 1, y + 2, 5)
      t.put(x + 2, y + 2, 4)
      t.add(x - 1, y, 1)
      t.add(x, y - 1, 1)
    else
      t.put(x, y, 10)
      t.put(x + 1, y, 8)
      t.put(x + 1, y + 1, 5)
      t.put(x, y + 1, 6)
    end
  end
  t.blit(img, 64, 64, LEAD)

  -- TOOTH: a steel spike
  local STEEL = ramp("#3E434C", "#5A606A", "#7A808A", "#9CA2AC", "#C0C6CE", "#DDE2E8")
  local tooth = { { 4, 6, 3, 4 }, { 5, 6, 4, 3 }, { 3, 4, 2, 2 } }
  for y = 0, 2 do
    for x = 0, 3 do img:drawPixel(x, 96 + y, STEEL[tooth[y + 1][x + 1]]) end
  end

  -- CLAW: sharpened steel, its edge bright toward the tip
  local claw = {
    { 2, 2, 2, 3, 2, 2, 2, 2 },
    { 2, 2, 2, 4, 3, 2, 2, 2 },
    { 2, 2, 2, 6, 5, 2, 2, 2 },
    { 2, 3, 5, 6, 5, 3, 2, 1 },
  }
  for y = 0, 3 do
    for x = 0, 7 do img:drawPixel(8 + x, 96 + y, STEEL[claw[y + 1][x + 1]]) end
  end
end

-- The Wraith's own regions, kept in one table: smoke-violet hide drawn over bone like a shroud soaked in ink, torn here and there on what it covers
local WRAITH = {
  INK = ramp("#0C0A13", "#13101C", "#1A1626", "#221D31", "#2B253D", "#352E4A", "#403859", "#4E4569"),
  BONE = ramp("#3E382E", "#5E5644", "#7E7456", "#A49A78", "#C2B892", "#D8CEA8", "#E6DEC0"),
  HORN = ramp("#1C1824", "#2A2432", "#3E3644", "#5A5058", "#7A6E6C", "#9A8E80", "#B8AC94", "#D0C6A8"),
}

-- Folds hanging down a surface, each a lit crest beside a dark hollow, swaying and dying out along their length
function WRAITH.folds(s, salt, step)
  for y = 0, s.h - 1 do
    local sway = fbm(0, y, s.w, s.h, salt, 16) * 2.2
    for x = 0, s.w - 1 do
      local at = (x + math.floor(sway + fbm(x, y, s.w, s.h, salt + 11, 16) * 1.5 + 0.5)) % step
      local strong = vnoise(x, y, 8, 8, s.w, s.h, salt + 23)
      if at == 0 and strong > 0.35 then s.add(x, y, 1) elseif at == 1 and strong > 0.45 then s.add(x, y, -2) elseif at == 2 and strong > 0.7 then s.add(x, y, -1) end
    end
  end
end

-- A tear in the shroud: a long slanting rip with a frayed lip, a rib or two crossing it over the dark, never two alike
function WRAITH.tear(s, x0, y0, w, h, salt)
  local lean = (hash(salt, 1, 5) - 0.5) * 0.9
  local gap = 4 + salt % 2
  for y = -h, h do
    local half = w * math.sqrt(1 - (y / (h + 0.6)) ^ 2)
    local left = math.floor(y * lean - half + hash(y, 2, salt) * 1.4)
    local right = math.floor(y * lean + half - hash(y, 3, salt) * 1.4)
    for x = left, right do
      -- Ribs sag from left to right, lit along the top and in shadow at the rip's edge
      local rib = (y + (x > y * lean and 1 or 0) + salt) % gap
      local c = rib == 0 and WRAITH.BONE[5] or (rib == 1 and WRAITH.BONE[3] or WRAITH.INK[1])
      if rib < 2 and (x == left or x == right) then c = WRAITH.BONE[2] end
      s.paint(x0 + x, y0 + y, c)
    end
    if left <= right then
      if not s.painted(x0 + left - 1, y0 + y) then s.put(x0 + left - 1, y0 + y, 1) end
      if not s.painted(x0 + right + 1, y0 + y) then s.put(x0 + right + 1, y0 + y, hash(y, 4, salt) < 0.7 and 7 or 4) end
    end
  end
end

function WRAITH.sheet(img)
  local INK, BONE = WRAITH.INK, WRAITH.BONE
  -- HIDE: the shroud in long hanging folds, ink run down it, a few tears on the bone beneath
  local s = surface(128, 64)
  ground(s, 4.2, 1.1, 1021, 32, 0.12)
  WRAITH.folds(s, 1031, 8)
  local R = rng(1041)
  for _ = 1, 26 do
    local x, y, len = R.int(0, 127), R.int(0, 63), R.int(5, 14)
    for k = 0, len do s.put(x, y + k, k == len and 3 or (k > len - 3 and 2 or 1)) end
  end
  for _, p in ipairs(scatter(R, 128, 64, 9, 22, 1.6, 3.2)) do WRAITH.tear(s, math.floor(p.x), math.floor(p.y), p.r, R.int(3, 6), R.int(1, 9999)) end
  s.blit(img, 0, 0, INK)

  -- LIMB: the same cloth wound tight, its turns slanting, the shank of a bone showing between two of them now and then
  local m = surface(64, 32)
  ground(m, 3.7, 0.7, 1051, 16, 0.12)
  for y = 0, 31 do
    for x = 0, 63 do
      local row = (y * 4 + x + math.floor(fbm(x, y, 64, 32, 1052, 16) * 4)) % 32
      if row < 4 then m.add(x, y, 2) elseif row >= 28 then m.add(x, y, -2) end
    end
  end
  for _, p in ipairs(scatter(R, 64, 32, 6, 11, 2, 3)) do
    local x0, y0 = math.floor(p.x), math.floor(p.y)
    for y = -2, 2 do
      for x = 0, 2 do
        if math.abs(y) < 2 or x == 1 then m.paint(x0 + x, y0 + y, BONE[({ 5, 4, 2 })[x + 1] - (y == -2 and 1 or 0)]) end
      end
      m.put(x0 - 1, y0 + y, 1)
      m.put(x0 + 3, y0 + y, 1)
    end
  end
  m.blit(img, 0, 64, INK)

  -- TRIM: bare old bone, grained along its length, hairline cracks and the ink that has soaked into it
  local t = surface(64, 32)
  ground(t, 4.9, 0.8, 1061, 16, 0.12)
  for y = 0, 31 do
    for x = 0, 63 do
      local grain = vnoise(x, y, 16, 2, 64, 32, 1062)
      if grain > 0.76 then t.add(x, y, 1) elseif grain < 0.2 then t.add(x, y, -1) end
      if fbm(x, y, 64, 32, 1063, 16) > 0.62 then t.add(x, y, -2) end
    end
  end
  for _ = 1, 9 do
    for _, q in ipairs((wander(t, R, R.next() * 64, R.next() * 32, (R.next() - 0.5) * 1.2, R.int(4, 9), 0.6))) do t.put(q.x, q.y, 1) end
  end
  t.blit(img, 64, 64, BONE)

  -- TOOTH and CLAW: long yellowed teeth, and bone talons black at the root
  local tooth = { { 5, 6, 4, 4 }, { 5, 6, 4, 3 }, { 4, 5, 3, 2 } }
  for y = 0, 2 do
    for x = 0, 3 do img:drawPixel(x, 96 + y, BONE[tooth[y + 1][x + 1]]) end
  end
  for y = 0, 3 do
    for x = 0, 7 do
      local lit = (x % 4 == 1 and 1 or 0) + y
      img:drawPixel(8 + x, 96 + y, y == 0 and INK[x % 4 == 1 and 5 or 3] or BONE[clamp(lit + 1, 1, 6)])
    end
  end
end

function WRAITH.sac(img)
  -- A bag of the same cloth, gathered at two cords and wet at the bottom of its folds
  local s = surface(48, 32)
  ground(s, 4.6, 0.8, 1071, 16, 0.12)
  WRAITH.folds(s, 1072, 6)
  for x = 0, 47 do
    for _, cord in ipairs({ 4, 20 }) do
      s.paint(x, cord, WRAITH.BONE[x % 3 == 0 and 2 or 4])
      s.put(x, cord + 1, 1)
      s.add(x, cord - 1, -1)
    end
  end
  s.blit(img, 32, 96, WRAITH.INK)
end

function WRAITH.movers(img)
  local INK, BONE = WRAITH.INK, WRAITH.BONE
  local R = rng(1101)
  -- Wing: thin ink-black gauze on long finger bones, frayed into holes that show darker
  local wing = surface(48, 32)
  ground(wing, 3.6, 1.0, 1102, 16, 0.15)
  for y = 0, 31 do
    for x = 0, 47 do
      local bone = (y + math.floor(fbm(x, 0, 48, 32, 1103, 16) * 1.4 + 0.5)) % 11
      if bone == 0 then wing.paint(x, y, BONE[x % 9 == 0 and 2 or 4]) elseif bone == 1 then wing.put(x, y, 1)
      elseif fbm(x, y, 48, 32, 1104, 8) > 0.7 then wing.put(x, y, 1) end
    end
  end
  wing.blit(img, 80, 96, INK)
  -- Fin: the same gauze drawn between close rays of bone
  local fin = surface(32, 24)
  ground(fin, 4.4, 0.7, 1112, 8, 0.15)
  for x = 0, 31 do
    for y = 0, 23 do
      if x % 5 == 0 then fin.paint(x, y, BONE[y % 7 == 0 and 2 or 4]) elseif x % 5 == 1 then fin.put(x, y, 1) end
    end
  end
  fin.blit(img, 0, 104, INK)
  -- Seat: a folded pall, a hem of bone stitches along every other fold
  local seat = surface(64, 32)
  ground(seat, 5, 0.7, 1122, 16, 0.12)
  for y = 0, 31 do
    for x = 0, 63 do
      local row = y % 8
      if row == 0 then seat.add(x, y, 2) elseif row == 7 then seat.put(x, y, 1) elseif row == 6 then seat.add(x, y, -1) end
      if y % 16 == 2 and x % 4 < 2 then seat.paint(x, y, BONE[x % 4 == 0 and 4 or 3]) end
    end
  end
  seat.blit(img, 0, 128, INK)
end

function WRAITH.parts(img)
  local INK, BONE, HORN = WRAITH.INK, WRAITH.BONE, WRAITH.HORN
  local shell, horn, spine, gland = surface(56, 16), surface(16, 16), surface(8, 16), surface(24, 16)
  -- Carapace: plates of bone lapped like a coffin's boards, ink in every joint
  ground(shell, 5, 0.7, 1201, 8, 0.15)
  for course = 0, 1 do
    for x = 0, 55 do
      shell.add(x, course * 8, 1)
      shell.put(x, course * 8 + 7, 1)
      shell.add(x, course * 8 + 6, -2)
    end
    for _, sx in ipairs(course == 0 and { 13, 37 } or { 3, 25, 49 }) do
      for y = course * 8, course * 8 + 6 do
        shell.put(sx, y, 1)
        shell.add(sx + 1, y, 1)
      end
    end
  end
  shell.blit(img, 64, 128, HORN)
  ground(horn, 5, 0.6, 1211, 8, 0.15)
  for y = 0, 15 do
    for x = 0, 15 do if y % 4 == 0 then horn.add(x, y, 1) elseif y % 4 == 3 then horn.add(x, y, -2) end end
  end
  horn.blit(img, 64, 144, HORN)
  for y = 0, 15 do
    for x = 0, 7 do spine.put(x, y, (x % 2 == 0 and 6 or 4) - (y % 6 == 5 and 2 or 0)) end
  end
  spine.blit(img, 80, 144, BONE)
  -- Gland: a knot of ink-black lumps, the violet it spits showing in their creases
  lumps(gland, scatter(rng(1221), 24, 16, 10, 4, 3.2, 5.2), function(x, y, p, d1, d2, dx, dy)
    if d2 - d1 < 0.1 then gland.put(x, y, 1) gland.paint(x, y, hex(hash(x, y, 1222) < 0.4 and "#7A55B8" or "#4C3478"))
    else gland.put(x, y, math.floor(4.8 - (dx * 0.5 + dy * 0.85) * 1.6 - d1 * 1.1 + 0.5)) end
  end)
  gland.blit(img, 88, 144, INK)
  for y = 0, 3 do
    for x = 0, 7 do img:drawPixel(112 + x, 144 + y, INK[(x + y) % 3 == 0 and 1 or 2]) end
  end
  img:drawPixel(113, 145, hex("#8468C0"))
  img:drawPixel(114, 145, hex("#5E4494"))
  img:drawPixel(113, 146, hex("#463272"))
  img:drawPixel(114, 146, hex("#0A0710"))
end

function WRAITH.seam(img)
  -- Cloth drawn shut with bone pins, ink pooled round each
  local s = surface(64, 16)
  ground(s, 3, 0.6, 1301, 8, 0.15)
  for y = 0, 15 do
    for x = 0, 63 do
      local d = x % 7
      if d == 2 then s.paint(x, y, WRAITH.BONE[y % 4 == 3 and 3 or 5]) elseif d == 3 then s.put(x, y, 1) elseif d == 5 then s.add(x, y, 1) end
    end
  end
  s.blit(img, 0, 160, WRAITH.INK)
end

-- Its eyes, and the wet spark at the bottom of a socket, laid over a body at full light
function WRAITH.glow()
  local glow = Image(128, 192, ColorMode.RGB)
  glow:clear(CLEAR)
  glow:drawPixel(113, 145, hex("#5C4690"))
  glow:drawPixel(114, 145, hex("#44306E"))
  glow:drawPixel(113, 146, hex("#302054"))
  glow:drawPixel(2, 178, hex("#5C4690"))
  glow:drawPixel(3, 179, hex("#2A1C48"))
  save(glow, "entity/abomination/wraith_glow.png")
end

-- SAC (32,96,48,32): what a pouch is slung in, one even material sampled by boxes of any size like HIDE
local function sacRegion(img, name)
  if name == "wraith" then return WRAITH.sac(img) end
  local s = surface(48, 32)
  local P = rng(401)
  if name == "flesh" then
    -- A taut, pale sac: stretched membrane faintly streaked along its length, dark veins branching over it, a wet glint here and there
    ground(s, 5.2, 1.0, 402, 16, 0.3)
    for y = 0, 31 do
      for x = 0, 47 do
        if hash(x, 0, 403) < 0.18 and hash(x, y, 404) < 0.6 then s.add(x, y, -1) end
      end
    end
    for _ = 1, 7 do
      local vein = wander(s, P, P.next() * 48, P.next() * 32, math.pi / 2 + (P.next() - 0.5) * 1.2, P.int(10, 18), 0.5)
      for _, q in ipairs(vein) do s.paint(q.x, q.y, mix(FLESH[3], BRUISE[2], 0.5)) end
      if P.next() < 0.7 then
        local q = vein[P.int(2, #vein)]
        local twig = wander(s, P, q.x, q.y, P.next() * math.pi * 2, P.int(3, 6), 0.6)
        for _, r in ipairs(twig) do s.paint(r.x, r.y, FLESH[6]) end
      end
    end
    for _ = 1, 10 do s.put(P.int(0, 47), P.int(0, 31), 9) end
    s.blit(img, 32, 96, TUMOUR)
  elseif name == "earth" then
    -- A fired clay pot: coils laid one on another, each lit along its top and shadowed under, smoothed by fingers and chipped here and there
    local POT = ramp("#24100C", "#341810", "#442015", "#54291A", "#643220", "#743C26", "#84472D", "#945235", "#A4603E")
    ground(s, 5, 0.9, 412, 16, 0.3)
    for x = 0, 47 do
      -- Each coil swells and sags a little along its length, as hands laid it
      local wob = math.floor(fbm(x, 0, 48, 32, 415, 12) * 1.6 + 0.5)
      for y = 0, 31 do
        local row = (y + wob) % 4
        if row == 0 then s.add(x, y, 2) elseif row == 1 then s.add(x, y, 1) elseif row == 3 then s.add(x, y, -2) end
        -- Soot from the firing, dithered over the clay in clouds
        local soot = fbm(x, y, 48, 32, 416, 16)
        if soot > 0.35 and bayer(x, y) < (soot - 0.35) * 3 then s.add(x, y, -2) end
      end
    end
    for _ = 1, 9 do
      local x, y = P.int(0, 47), P.int(0, 7) * 4 + 1
      s.put(x, y, 1)
      s.put(x + 1, y, 2)
      s.put(x, y + 1, 2)
    end
    s.blit(img, 32, 96, POT)
  else
    -- A lead canister: smooth plate between riveted bands, a seam down it lit along one edge
    ground(s, 6, 0.8, 422, 16, 0.15)
    for x = 0, 47 do
      for _, band in ipairs({ 2, 17 }) do
        s.put(x, band, 8)
        s.put(x, band + 1, 6)
        s.put(x, band + 2, 4)
        s.add(x, band - 1, -1)
      end
    end
    for _, band in ipairs({ 2, 17 }) do
      for x = 2, 47, 6 do
        local rx = x + ((band == 17) and 3 or 0)
        s.put(rx, band + 1, 11)
        s.put(rx + 1, band + 1, 9)
        s.put(rx, band + 2, 5)
      end
    end
    for y = 0, 31 do
      s.put(29, y, 3)
      s.add(30, y, 2)
    end
    s.blit(img, 32, 96, LEAD)
  end
end

-- WING (80,96,48,32), FIN (0,104,32,24), SADDLE (0,128,64,32): the movement parts and the seat, each one even material like HIDE
local function moverRegions(img, name)
  if name == "wraith" then return WRAITH.movers(img) end
  local P = rng(501)
  local wing, fin, seat = surface(48, 32), surface(32, 24), surface(64, 32)
  if name == "flesh" then
    -- Wing: a thin stretched membrane, darker than the hide, with paler taut patches and dark veins running out along it
    ground(wing, 4, 1.1, 502, 16, 0.3)
    for y = 0, 31 do
      for x = 0, 47 do
        local taut = fbm(x, y, 48, 32, 503, 16)
        if taut > 0.3 and bayer(x, y) < (taut - 0.3) * 2 then wing.add(x, y, 2) end
      end
    end
    for _ = 1, 9 do
      local vein = wander(wing, P, P.next() * 48, P.next() * 32, (P.next() - 0.5) * 0.8, P.int(14, 26), 0.35)
      for _, q in ipairs(vein) do wing.paint(q.x, q.y, mix(FLESH[2], BRUISE[1], 0.5)) end
    end
    wing.blit(img, 80, 96, FLESH)
    -- Fin: pale flesh webbed between dark rays a few pixels apart, lit at the web's middle
    ground(fin, 6, 0.8, 512, 8, 0.25)
    for x = 0, 31 do
      local ray = x % 4
      for y = 0, 23 do
        if ray == 0 then fin.put(x, y, 2) elseif ray == 2 then fin.add(x, y, 2) end
      end
    end
    fin.blit(img, 0, 104, TUMOUR)
    -- Seat: dark hide drawn tight over the withers, a ridge of sinew every eight rows and a sheen worn into it
    ground(seat, 4, 0.9, 522, 16, 0.3)
    for y = 0, 31 do
      for x = 0, 63 do
        local row = y % 8
        if row == 0 then seat.add(x, y, 3) elseif row == 1 then seat.add(x, y, 1) elseif row == 7 then seat.add(x, y, -2) end
        if row == 4 and (x + y) % 6 == 0 then seat.put(x, y, 8) end
      end
    end
    seat.blit(img, 0, 128, MUSCLE)
  elseif name == "earth" then
    -- Wing: thin leaves of fired clay, split by fine cracks, each leaf lit along its upper edge
    ground(wing, 5, 0.9, 532, 16, 0.3)
    for _ = 1, 12 do
      local crack = wander(wing, P, P.next() * 48, P.next() * 32, P.next() * math.pi * 2, P.int(6, 14), 0.9)
      for _, q in ipairs(crack) do
        wing.put(q.x, q.y, 1)
        wing.add(q.x, q.y - 1, 2)
      end
    end
    wing.blit(img, 80, 96, CLAY)
    -- Fin: a ridged blade of stone, each ridge lit on top
    ground(fin, 5, 0.7, 542, 8, 0.25)
    for x = 0, 31 do
      for y = 0, 23 do
        local r = (x + y // 3) % 5
        if r == 0 then fin.add(x, y, 2) elseif r == 1 then fin.add(x, y, 1) elseif r == 4 then fin.add(x, y, -2) end
      end
    end
    fin.blit(img, 0, 104, STONE)
    -- Seat: packed earth pressed into courses, a pebble set in it here and there
    ground(seat, 5, 0.8, 552, 16, 0.35)
    for y = 0, 31 do
      for x = 0, 63 do
        if y % 6 == 0 then seat.add(x, y, -2) elseif y % 6 == 1 then seat.add(x, y, 1) end
      end
    end
    for _ = 1, 22 do
      local x, y = P.int(0, 63), P.int(0, 31)
      seat.paint(x, y, PEBBLE[4])
      seat.paint(x + 1, y, PEBBLE[3])
      seat.paint(x, y + 1, PEBBLE[2])
    end
    seat.blit(img, 0, 128, EARTH)
  else
    -- Wing: lead foil beaten thin over ribs, each rib a bright line with a shadow under it, rivets along it
    ground(wing, 5, 0.7, 562, 16, 0.2)
    for y = 0, 31 do
      local rib = y % 8
      for x = 0, 47 do
        if rib == 0 then wing.put(x, y, 9) elseif rib == 1 then wing.put(x, y, 7) elseif rib == 2 then wing.add(x, y, -2) end
        if rib == 1 and x % 6 == 3 then wing.put(x, y, 11) end
      end
    end
    wing.blit(img, 80, 96, LEAD)
    -- Fin: lead blade with ribs running up it
    ground(fin, 6, 0.6, 572, 8, 0.2)
    for x = 0, 31 do
      for y = 0, 23 do
        local r = x % 5
        if r == 0 then fin.put(x, y, 9) elseif r == 1 then fin.add(x, y, -2) end
      end
    end
    fin.blit(img, 0, 104, LEAD)
    -- Seat: quilted lead plate, each pad lit at its top left and riveted at its corners
    ground(seat, 5, 0.6, 582, 16, 0.2)
    for y = 0, 31 do
      for x = 0, 63 do
        local a, b = x % 8, y % 8
        if a == 0 or b == 0 then seat.put(x, y, 2) elseif a == 1 or b == 1 then seat.add(x, y, 2) elseif a == 7 or b == 7 then seat.add(x, y, -1) end
        if a == 0 and b == 0 then seat.put(x, y, 10) end
      end
    end
    seat.blit(img, 0, 128, LEAD)
  end
end

local KERATIN = ramp("#1E1014", "#2C161C", "#3C1E24", "#4E282C", "#623436", "#764440", "#8A564C", "#A06C5E", "#B88878")
local IVORY_HORN = ramp("#3A2C22", "#4E3E2E", "#66523C", "#7E684C", "#98805E", "#B09872", "#C8B08A", "#DCC8A4")
local STEEL = ramp("#2A2E36", "#3E434C", "#5A606A", "#7A808A", "#9CA2AC", "#C0C6CE", "#DDE2E8")
local ACID = ramp("#26260E", "#3A3A14", "#52521C", "#6A6C24", "#82882C", "#9CA436", "#B4BE44", "#CAD25E", "#E0E68A")
local VERDIGRIS = ramp("#2E4238", "#3E5A4A", "#557862", "#6E967C")

-- Lit ridges across a surface every `period` rows, swaying a little along their length
local function ridges(s, period, salt, lift, drop)
  for x = 0, s.w - 1 do
    local wob = math.floor(fbm(x, 0, s.w, s.h, salt, 8) * 1.2 + 0.5)
    for y = 0, s.h - 1 do
      local row = (y + wob) % period
      if row == 0 then s.add(x, y, lift) elseif row == period - 1 then s.add(x, y, -drop) end
    end
  end
end

-- CARAPACE (64,128,56,16), HORN (64,144,16,16), SPINE (80,144,8,16), GLAND (88,144,24,16) and EYE (112,144,8,4): the weapons and senses.
-- The first four are even materials sampled by boxes of any size; EYE is a 2x2x1 box whose front face is the eye at (1..2, 1..2).
local function partRegions(img, name)
  if name == "wraith" then return WRAITH.parts(img) end
  local P = rng(701)
  local shell, horn, spine, gland = surface(56, 16), surface(16, 16), surface(8, 16), surface(24, 16)
  local lid, eye
  if name == "flesh" then
    -- Lacquered shell: dark and mottled, glossy streaks, faint growth lines and pits lit on their lower rim
    ground(shell, 4, 0.5, 702, 8, 0.2)
    for y = 0, 15 do
      for x = 0, 55 do
        local m = fbm(x, y, 56, 16, 704, 8)
        if m > 0.4 then shell.paint(x, y, mix(KERATIN[3], BRUISE[2], 0.5)) end
        if y % 5 == 0 and hash(x, y, 705) < 0.7 then shell.add(x, y, 1) end
      end
    end
    for _ = 1, 16 do
      local x, y = P.int(0, 55), P.int(0, 15)
      for k = 0, P.int(2, 4) do shell.put(x + k, y, k == 1 and 9 or 7) end
    end
    for _ = 1, 22 do
      local x, y = P.int(0, 55), P.int(0, 15)
      shell.put(x, y, 1)
      shell.put(x, y + 1, 6)
    end
    shell.blit(img, 64, 128, KERATIN)
    ground(horn, 5, 0.6, 712, 8, 0.2)
    ridges(horn, 3, 713, 2, 3)
    horn.blit(img, 64, 144, IVORY_HORN)
    for y = 0, 15 do
      for x = 0, 7 do spine.put(x, y, (y % 5 == 0) and 2 or ((x % 2 == 0) and 7 or 6)) end
    end
    for x = 0, 7 do
      spine.put(x, 1, 1)
      spine.put(x, 2, 3)
    end
    spine.blit(img, 80, 144, IVORY_HORN)
    lid, eye = FLESH[3], { hex("#F0E8D8"), hex("#B83030"), hex("#7A1A20"), hex("#140608") }
  elseif name == "earth" then
    -- Flakes of shale laid over each other in courses, of uneven length, each lit along its top and shadowed under the next
    ground(shell, 5, 0.8, 722, 8, 0.3)
    for course = 0, 3 do
      local x = P.int(0, 6)
      while x < 56 do
        local len = P.int(6, 14)
        for y = course * 4, course * 4 + 3 do
          shell.put(x, y, 2)
          shell.add(x + 1, y, -1)
        end
        x = x + len
      end
      for x2 = 0, 55 do
        shell.put(x2, course * 4 + 3, 2)
        shell.add(x2, course * 4, 2)
      end
    end
    shell.blit(img, 64, 128, STONE)
    ground(horn, 5, 0.7, 732, 8, 0.3)
    ridges(horn, 4, 733, 2, 2)
    for _ = 1, 5 do
      local pair = LICHEN[P.int(1, #LICHEN)]
      local x, y = P.int(0, 15), P.int(0, 15)
      horn.paint(x, y, pair[2])
      horn.paint(x + 1, y, pair[1])
    end
    horn.blit(img, 64, 144, STONE)
    ground(spine, 4, 0.6, 742, 4, 0.3)
    for y = 0, 15 do
      spine.add(0, y, 2)
      spine.add(3, y, -1)
    end
    spine.blit(img, 80, 144, STONE)
    lid, eye = CLAY[4], { hex("#F8E0A0"), hex("#D89030"), hex("#9A5A18"), hex("#1C120A") }
  else
    -- Tarnished plates between riveted seams, verdigris gathered in clouds
    ground(shell, 6, 0.7, 752, 8, 0.15)
    for y = 0, 15 do
      for x = 0, 55 do
        if y % 8 == 0 then shell.put(x, y, 9) elseif y % 8 == 1 then shell.add(x, y, -2) end
        if y % 8 == 0 and x % 5 == 2 then shell.put(x, y, 12) end
        local t = fbm(x, y, 56, 16, 753, 8)
        if t > 0.35 and bayer(x, y) < (t - 0.35) * 2.5 then shell.paint(x, y, VERDIGRIS[clamp(shell.get(x, y) // 3, 1, 4)]) end
      end
    end
    shell.blit(img, 64, 128, LEAD)
    ground(horn, 4, 0.6, 762, 8, 0.15)
    for y = 0, 15 do
      horn.put(1, y, 6)
      horn.add(2, y, 1)
      if y % 4 == 0 then for x = 0, 15 do horn.add(x, y, -1) end end
    end
    horn.blit(img, 64, 144, STEEL)
    for y = 0, 15 do
      for x = 0, 7 do spine.put(x, y, (x % 2 == 0) and 6 or 4) end
    end
    for x = 0, 7 do spine.put(x, 1, 7) end
    spine.blit(img, 80, 144, STEEL)
    lid, eye = LEAD[3], { hex("#E0F4F0"), hex("#6BDBC0"), hex("#277D63"), hex("#0C1A18") }
  end

  -- The spitting gland: acrid lumps pressed together under dark veins, caked with clay on earth; on metal a lead canister its acid has run down
  if name == "metal" then
    ground(gland, 6, 0.6, 781, 8, 0.15)
    for x = 0, 23 do
      gland.put(x, 0, 9)
      gland.put(x, 1, 4)
      if x % 6 == 2 then gland.put(x, 0, 11) end
      if hash(x, 0, 782) < 0.35 then
        for y = 2, 1 + P.int(3, 12) do gland.paint(x, y, ACID[clamp(8 - y // 2, 3, 8)]) end
      end
    end
    gland.blit(img, 88, 144, LEAD)
  else
    local pts = scatter(P, 24, 16, 10, 4, 3.2, 5.2)
    lumps(gland, pts, function(x, y, p, d1, d2, dx, dy)
      local light = -(dx * 0.5 + dy * 0.85)
      local v = (d2 - d1 < 0.12) and 2 or 5.2 + (p.t - 0.5) + light * 1.6 - d1 * 1.1 + (bayer(x, y) - 0.5) * 0.8
      gland.put(x, y, math.floor(v + 0.5))
    end)
    for _ = 1, 4 do
      local vein = wander(gland, P, P.next() * 24, P.next() * 16, P.next() * math.pi * 2, P.int(5, 9), 0.6)
      for _, q in ipairs(vein) do gland.paint(q.x, q.y, mix(FLESH[3], BRUISE[2], 0.5)) end
    end
    if name == "earth" then
      for y = 0, 15 do
        for x = 0, 23 do
          if fbm(x, y, 24, 16, 771, 8) < -0.2 and not gland.painted(x, y) then gland.paint(x, y, CLAY[clamp(gland.get(x, y), 1, 10)]) end
        end
      end
    end
    gland.blit(img, 88, 144, ACID)
  end

  for y = 0, 3 do
    for x = 0, 7 do img:drawPixel(112 + x, 144 + y, (x + y) % 3 == 0 and mix(lid, hex("#000000"), 0.25) or lid) end
  end
  img:drawPixel(113, 145, eye[1])
  img:drawPixel(114, 145, eye[2])
  img:drawPixel(113, 146, eye[3])
  img:drawPixel(114, 146, eye[4])
end

-- SEAM (0,160,64,16): the stitched band where a limb, the head or the tail joins the body. A band shows only a row or two of it, from wherever its box
-- unwraps, so every row carries the whole seam: sinew whip-stitches slanting over puckered flesh, a smear of wet clay dragged along it, or a weld bead
-- rippling between rivets.
local function seamRegion(img, name)
  if name == "wraith" then return WRAITH.seam(img) end
  local s = surface(64, 16)
  if name == "flesh" then
    ground(s, 4, 0.6, 731, 8, 0.25)
    for y = 0, 15 do
      for x = 0, 63 do
        local d = (x + y) % 4
        if d == 0 then s.paint(x, y, hash(x, y, 732) < 0.3 and IVORY_HORN[6] or IVORY_HORN[7])
        elseif d == 1 then s.put(x, y, 1) end
      end
    end
    s.blit(img, 0, 160, FLESH)
  elseif name == "earth" then
    ground(s, 7, 0.8, 741, 8, 0.2)
    for y = 0, 15 do
      for x = 0, 63 do
        local drag = vnoise(x, y, 12, 1, 64, 16, 742)
        if drag > 0.72 then s.add(x, y, 2) elseif drag < 0.25 then s.add(x, y, -3) end
        if hash(x, y, 743) < 0.04 then s.put(x, y, 2) end
      end
    end
    s.blit(img, 0, 160, CLAY)
  else
    for y = 0, 15 do
      for x = 0, 63 do
        local ripple = ({ 6, 5, 3 })[x % 3 + 1]
        if hash(x // 3, y, 751) < 0.2 then ripple = ripple - 1 end
        s.put(x, y, ripple)
        if x % 6 == 4 then s.put(x, y, 2) end
        if x % 6 == 3 then s.put(x, y, 7) end
      end
    end
    s.blit(img, 0, 160, STEEL)
  end
end

-- PIT (0,176,8,4) and GAPE (8,176,24,4): an upright body's face. PIT is a 3x3x1 box's unwrap, a smaller pit showing its top left corner, a socket with
-- something wet at the bottom of it. GAPE is a slack mouth of any width up to eight and two high, a few teeth left along its upper lip.
local function faceRegion(img, name)
  local C = ({
    flesh = { rim = hex("#3A1016"), deep = hex("#120308"), wet = hex("#C8A890"), dim = hex("#5A1A20"), tooth = hex("#CDB48C"), stain = hex("#8A6A4C") },
    earth = { rim = hex("#1E1610"), deep = hex("#090605"), wet = hex("#B08840"), dim = hex("#3A2A1C"), tooth = hex("#9A8A70"), stain = hex("#6A5A44") },
    metal = { rim = hex("#262A34"), deep = hex("#07080C"), wet = hex("#8FBFB4"), dim = hex("#343A48"), tooth = hex("#B4BAC4"), stain = hex("#6E7480") },
    wraith = { rim = hex("#1A1626"), deep = hex("#060409"), wet = hex("#8468C0"), dim = hex("#4C3480"), tooth = hex("#C2B892"), stain = hex("#7E7456") },
  })[name]
  for y = 176, 179 do
    for x = 0, 31 do img:drawPixel(x, y, C.rim) end
  end
  for y = 0, 2 do
    for x = 0, 2 do img:drawPixel(1 + x, 177 + y, C.deep) end
  end
  img:drawPixel(2, 178, C.wet)
  img:drawPixel(3, 179, C.dim)
  local teeth = { "tooth", nil, "stain", "tooth", nil, nil, "tooth", "stain" }
  for x = 0, 7 do
    img:drawPixel(9 + x, 177, teeth[x + 1] and C[teeth[x + 1]] or C.deep)
    img:drawPixel(9 + x, 178, x % 3 == 2 and C.dim or C.deep)
  end
end

-- The bottled bloods' veins, the same on every form's sheet: branching lines wrapping on HIDE's and LIMB's periods, so a box cut anywhere from either
-- carries whole veins. A trunk is two pixels thick, its upper or left pixel the swollen crest lit from the top left, and a branch one pixel; each
-- casts a shadow below or right of it. Returns the kind of each marked pixel by its index on the 128-wide sheet.
local VEIN_REGIONS = {
  { x = 0, y = 0, w = 128, h = 64, trunks = 9, along = 0 },
  { x = 0, y = 64, w = 64, h = 32, trunks = 5, along = math.pi / 2 },
}
local VEIN_RANK = { shadow = 1, tip = 2, branch = 3, core = 4, crest = 5 }

local function veinMask()
  local mask = {}
  local R = rng(611)
  for _, r in ipairs(VEIN_REGIONS) do
    local s = surface(r.w, r.h)
    local function mark(x, y, kind)
      local k = (r.y + y % r.h) * 128 + r.x + x % r.w
      if not mask[k] or VEIN_RANK[mask[k]] < VEIN_RANK[kind] then mask[k] = kind end
    end
    for _ = 1, r.trunks do
      local a = r.along + (R.next() - 0.5) * 1.2
      if R.next() < 0.5 then a = a + math.pi end
      local len = R.int(math.floor(r.h * 0.5), math.floor(r.h * 0.9))
      local pts = wander(s, R, R.next() * r.w, R.next() * r.h, a, len, 0.45)
      for i, p in ipairs(pts) do
        local q, n = pts[math.max(1, i - 1)], pts[math.min(#pts, i + 1)]
        -- Thick across its run: below a pixel running sideways, right of one running up or down
        local upright = math.abs(n.y - q.y) > math.abs(n.x - q.x)
        local ox, oy = upright and 1 or 0, upright and 0 or 1
        if p.t >= len - 3 then
          mark(p.x, p.y, "branch")
          mark(p.x + ox, p.y + oy, "shadow")
        else
          mark(p.x, p.y, "crest")
          mark(p.x + ox, p.y + oy, "core")
          mark(p.x + ox * 2, p.y + oy * 2, "shadow")
        end
      end
      for _ = 1, R.int(2, 3) do
        local from = pts[R.int(2, math.max(2, #pts - 4))]
        local blen = R.int(5, 12)
        local bpts = wander(s, R, from.x, from.y, a + (R.next() < 0.5 and -1 or 1) * (0.6 + R.next() * 0.6), blen, 0.5)
        for _, p in ipairs(bpts) do
          mark(p.x, p.y, p.t >= blen - 2 and "tip" or "branch")
          mark(p.x + 1, p.y + 1, "shadow")
        end
      end
    end
  end
  return mask
end

-- Quickened Blood swells dark wine-violet veins; Ichor's are a saturated gold at a fixed shade, brightened by the glow laid over them
local VEIN_QUICKENED = ramp("#120310", "#1E0618", "#300A24", "#682246", "#8A385C")
local VEIN_ICHOR = ramp("#5A3A0E", "#7E5614", "#A8761E", "#CC9A2E", "#E8BE4E")
-- What the glow pass lays over them: pale gold the renderer tints, whole on trunks and branches, half at a branch's tip
local GLOW_ICHOR = { crest = pc.rgba(255, 246, 206, 255), core = pc.rgba(255, 230, 156, 255), branch = pc.rgba(255, 226, 144, 255),
                     tip = pc.rgba(255, 226, 144, 128) }

local function bloodSheet(base, mask, veins)
  local img = base:clone()
  for k, kind in pairs(mask) do
    local x, y = k % 128, k // 128
    local c = base:getPixel(x, y)
    if pc.rgbaA(c) > 0 then
      local v
      if kind == "crest" then
        v = veins[hash(x, y, 612) < 0.25 and 5 or 4]
      elseif kind == "core" then
        v = veins[hash(x, y, 613) < 0.3 and 3 or 2]
      elseif kind == "branch" then
        v = veins[3]
      elseif kind == "tip" then
        v = mix(c, veins[3], 0.5)
      else
        v = mix(c, pc.rgba(0, 0, 0, 255), 0.3)
      end
      img:drawPixel(x, y, v)
    end
  end
  return img
end

local VEINS = veinMask()
local fleshShape
for name, paint in pairs({ flesh = fleshSheet, earth = earthSheet, metal = metalSheet, wraith = WRAITH.sheet }) do
  local img = Image(128, 192, ColorMode.RGB)
  img:clear(CLEAR)
  paint(img)
  sacRegion(img, name)
  moverRegions(img, name)
  partRegions(img, name)
  seamRegion(img, name)
  faceRegion(img, name)
  if name == "flesh" then fleshShape = img end
  save(img, "entity/abomination/" .. name .. ".png")
  save(bloodSheet(img, VEINS, VEIN_QUICKENED), "entity/abomination/" .. name .. "_quickened.png")
  save(bloodSheet(img, VEINS, VEIN_ICHOR), "entity/abomination/" .. name .. "_ichor.png")
end

WRAITH.glow()
do
  local glow = Image(128, 192, ColorMode.RGB)
  glow:clear(CLEAR)
  for k, kind in pairs(VEINS) do
    if GLOW_ICHOR[kind] then glow:drawPixel(k % 128, k // 128, GLOW_ICHOR[kind]) end
  end
  save(glow, "entity/abomination/ichor_glow.png")
end

-- Wounds, laid over a body as it is hurt: entity/abomination/wounds/<form>_<1-3>.png, each clear but for its wounds, on HIDE's and LIMB's periods so any
-- box carries whole ones. Each wound opens at a stage and worsens at every stage after it: a cut, then a wider one, then gaping. Gashes in Flesh bleed
-- wet red below a pale lip; cracks in Earth branch and lose chips, lit on the far wall; rents in Metal tear open with bright curled lips. A Metal body's
-- lead plates, metal_patched_<1-3>.png, each cover the deepest a rent of that stage or before can tear, riveted at the corners.
local WOUND_AREAS = { { u = 0, v = 0, w = 128, h = 64 }, { u = 0, v = 64, w = 64, h = 32 } }
local WOUND_SPACING = 120
local GASH = ramp("#12030A", "#2E080C", "#4A0E14", "#6A1218", "#8E1C22", "#B8343A", "#D8707A")
local CRACK = ramp("#0B0806", "#120D0A", "#1E1712", "#6E5A44", "#8A7458")
local TORN = ramp("#07080C", "#0C0D14", "#1C1F28", "#9CA2AC", "#C0C6CE", "#DDE2E8")

local function wounds(name)
  local R = rng(({ flesh = 901, earth = 902, metal = 903, wraith = 904 })[name])
  local list = {}
  for _, a in ipairs(WOUND_AREAS) do
    for _ = 1, math.floor(a.w * a.h / WOUND_SPACING) do
      local roll = R.next()
      local born = roll < 0.3 and 1 or (roll < 0.65 and 2 or 3)
      local angle = name == "earth" and R.next() * math.pi * 2 or (R.next() - 0.5) * 1.6 + (R.next() < 0.5 and 0 or math.pi)
      local w = { area = a, x = R.next() * a.w, y = R.next() * a.h, angle = angle, born = born, len = R.int(4, 6), salt = R.int(1, 99999) }
      list[#list + 1] = w
    end
  end
  return list
end

-- The pixels a wound takes at a depth of 1 to 3, as { x, y, colour } in its area, wrapping on its period
local function woundPixels(name, w, depth)
  local a = w.area
  local px = {}
  local function put(x, y, c) px[#px + 1] = { x = math.floor(x) % a.w, y = math.floor(y) % a.h, c = c } end
  local R = rng(w.salt)
  local s = surface(a.w, a.h)
  local turn = name == "earth" and 0.9 or (name == "metal" and 0.2 or (name == "wraith" and 0.25 or 0.35))
  local pts = wander(s, R, w.x, w.y, w.angle, w.len + (depth - 1) * 2, turn)
  if name == "flesh" then
    for _, p in ipairs(pts) do put(p.x, p.y - 1, depth >= 2 and GASH[7] or GASH[6]) end
    for _, p in ipairs(pts) do
      if depth >= 2 then put(p.x, p.y + 1, GASH[depth >= 3 and 3 or 4]) end
      put(p.x, p.y, GASH[depth >= 3 and 1 or 2])
    end
    if depth >= 3 then
      local low = pts[1]
      for _, p in ipairs(pts) do if p.y > low.y then low = p end end
      for d = 2, 1 + R.int(1, 3) do put(low.x, low.y + d, GASH[d == 2 and 4 or 5]) end
    end
  elseif name == "earth" then
    local all = { pts }
    if depth >= 2 then
      local fork = pts[math.max(1, #pts // 2)]
      all[#all + 1] = (wander(s, R, fork.x, fork.y, w.angle + (R.next() < 0.5 and 0.9 or -0.9), 2 + depth, 0.9))
    end
    for _, line in ipairs(all) do
      for _, p in ipairs(line) do
        if R.next() < 0.5 then put(p.x + 1, p.y + 1, CRACK[R.next() < 0.5 and 4 or 5]) end
      end
    end
    for _, line in ipairs(all) do
      for _, p in ipairs(line) do
        put(p.x, p.y, CRACK[1])
        if depth >= 3 and R.next() < 0.35 then put(p.x + 1, p.y, CRACK[2]); put(p.x, p.y + 1, CRACK[3]) end
      end
    end
  elseif name == "wraith" then
    -- The shroud comes apart in long rips: frayed lit threads above, the dark inside, and bone lying bare once it gapes
    for _, p in ipairs(pts) do
      if hash(p.x, p.y, w.salt) < 0.7 then put(p.x, p.y - 1, WRAITH.INK[8]) end
      if depth >= 2 then put(p.x, p.y + 1, depth >= 3 and WRAITH.BONE[p.t % 3 == 0 and 2 or 5] or WRAITH.INK[1]) end
      if depth >= 3 and p.t % 3 ~= 0 then put(p.x, p.y + 2, WRAITH.BONE[3]) end
      put(p.x, p.y, hex("#050308"))
    end
    if depth >= 2 then
      local from = pts[R.int(1, #pts)]
      for d = depth, depth + R.int(2, 4) do put(from.x, from.y + d, WRAITH.INK[1]) end
    end
  else
    for _, p in ipairs(pts) do
      if hash(p.x, p.y, w.salt) < 0.6 then put(p.x, p.y - 1, TORN[depth >= 2 and 6 or 5]) end
      if depth >= 2 and hash(p.x, p.y, w.salt + 1) < 0.5 then put(p.x, p.y + 1, TORN[4]) end
      if depth >= 3 and hash(p.x, p.y, w.salt + 2) < 0.25 then put(p.x, p.y - 2, TORN[5]) end
    end
    for _, p in ipairs(pts) do
      put(p.x, p.y, TORN[depth >= 3 and 1 or 2])
      if depth >= 3 and hash(p.x, p.y, w.salt + 3) < 0.5 then put(p.x + 1, p.y, TORN[3]) end
    end
  end
  return px
end

local function leadPlate(img, w, pixels)
  local a = w.area
  local x0, y0, x1, y1 = math.huge, math.huge, -math.huge, -math.huge
  -- Unwrapped, so a plate over a rent across its period's edge stays whole on both sides
  local cx, cy = math.floor(w.x), math.floor(w.y)
  for _, p in ipairs(pixels) do
    local dx = ((p.x - cx + a.w // 2) % a.w) - a.w // 2
    local dy = ((p.y - cy + a.h // 2) % a.h) - a.h // 2
    x0, y0, x1, y1 = math.min(x0, dx), math.min(y0, dy), math.max(x1, dx), math.max(y1, dy)
  end
  x0, y0, x1, y1 = x0 - 1, y0 - 1, x1 + 1, y1 + 1
  for y = y0, y1 do
    for x = x0, x1 do
      local i = 4 + math.floor((fbm(x + cx, y + cy, 128, 64, w.salt % 997, 4) + (hash(x, y, w.salt) - 0.5) * 0.6) * 1.5 + 0.5)
      if y == y0 or x == x0 then i = 8 elseif y == y1 or x == x1 then i = 1 end
      if (x == x0 + 1 or x == x1 - 1) and (y == y0 + 1 or y == y1 - 1) and x1 - x0 >= 3 and y1 - y0 >= 3 then i = 11 end
      img:drawPixel(a.u + (cx + x) % a.w, a.v + (cy + y) % a.h, LEAD[clamp(i, 1, #LEAD)])
    end
  end
end

for _, name in ipairs({ "flesh", "earth", "metal", "wraith" }) do
  local list = wounds(name)
  for stage = 1, 3 do
    local img = Image(128, 192, ColorMode.RGB)
    img:clear(CLEAR)
    for _, w in ipairs(list) do
      if w.born <= stage then
        for _, p in ipairs(woundPixels(name, w, stage - w.born + 1)) do img:drawPixel(w.area.u + p.x, w.area.v + p.y, p.c) end
      end
    end
    save(img, "entity/abomination/wounds/" .. name .. "_" .. stage .. ".png")
  end
  if name == "metal" then
    for stage = 1, 3 do
      local img = Image(128, 192, ColorMode.RGB)
      img:clear(CLEAR)
      for _, w in ipairs(list) do
        if w.born <= stage then leadPlate(img, w, woundPixels(name, w, 3 - w.born + 1)) end
      end
      save(img, "entity/abomination/wounds/metal_patched_" .. stage .. ".png")
    end
  end
end

-- A body still knitting in the font, of any form: wet dark muscle in fibres wherever the sheets are painted, glistening here and there
do
  local RAW = ramp("#16060A", "#200A0E", "#2B0D13", "#361118", "#43161D", "#521B23", "#62222A", "#742B31")
  local GLISTEN = ramp("#8E4248", "#B86E70", "#D8A2A0")
  local raw = Image(128, 192, ColorMode.RGB)
  raw:clear(CLEAR)
  for y = 0, 191 do
    for x = 0, 127 do
      if pc.rgbaA(fleshShape:getPixel(x, y)) > 0 then
        local fibre = vnoise(x, y, 16, 2, 128, 160, 811)
        local v = 4 + (fibre - 0.5) * 4 + fbm(x, y, 128, 160, 813, 32) * 1.2 + (bayer(x, y) - 0.5) * 0.9
        if fibre < 0.22 then v = 1.5 end
        local i = clamp(math.floor(v + 0.5), 1, #RAW)
        local c = RAW[i]
        -- Sheen catches along a fibre's crest in short runs, not as lone sparks
        local k = hash(x // 3, y, 817)
        if fibre > 0.68 and k < 0.07 then c = GLISTEN[(x % 3 == 1 and k < 0.03) and 3 or 2]
        elseif fibre > 0.6 and k > 0.985 then c = GLISTEN[1] end
        raw:drawPixel(x, y, c)
      end
    end
  end
  save(raw, "entity/abomination/raw.png")

  -- Dissolve masks for the skin taking over from the raw muscle in patches: a texel's alpha is the share of the hymn's close at which its skin shows.
  -- The thresholds are ranked into sixteen even steps, so each step turns as much of the body, and the inverse mask keeps the raw texels exactly
  -- where the skin's are not yet.
  local STEPS = 16
  local cells = {}
  for y = 0, 191 do
    for x = 0, 127 do
      if pc.rgbaA(fleshShape:getPixel(x, y)) > 0 then
        local v = fbm(x, y, 128, 160, 821, 16) + (hash(x, y, 823) - 0.5) * 0.35
        cells[#cells + 1] = { x = x, y = y, v = v }
      end
    end
  end
  table.sort(cells, function(a, b) return a.v < b.v end)
  local mask = Image(128, 192, ColorMode.RGB)
  local inverse = Image(128, 192, ColorMode.RGB)
  mask:clear(CLEAR)
  inverse:clear(CLEAR)
  for rank, c in ipairs(cells) do
    local step = math.floor((rank - 1) * STEPS / #cells)
    local a = math.floor((step + 0.5) / STEPS * 255 + 0.5)
    mask:drawPixel(c.x, c.y, pc.rgba(255, 255, 255, a))
    inverse:drawPixel(c.x, c.y, pc.rgba(255, 255, 255, 255 - a))
  end
  save(mask, "entity/abomination/knit_mask.png")
  save(inverse, "entity/abomination/knit_mask_raw.png")
end

---------------------------------------------------------------------------------------------------------------------------------------
-- The organ's blocks
---------------------------------------------------------------------------------------------------------------------------------------

local WOOD = ramp("#140C07", "#1C120B", "#24160E", "#2C1B11", "#342014", "#3E2617", "#462C1A", "#52341F", "#5A3A22", "#684528")
local BRONZE = ramp("#1E150B", "#2E2010", "#4A3220", "#6A4A2E", "#7E5A34", "#8A6238", "#A27A48", "#B48A58", "#C8A070")
local IVORY = ramp("#4A4238", "#6E6454", "#8E8470", "#A89C84", "#C0B498", "#D4C9AC", "#E2D8BE")
local KEYS = ramp("#0C0808", "#161011", "#221A1A", "#30262A")
local VOID = ramp("#1A1420", "#261B29", "#2D262F", "#312C38", "#37303A", "#3B353E", "#3E3C45", "#45464B", "#4E5057")
local PATINA = ramp("#3E4232", "#4E5440")
-- Organ metal: the pale tin-lead of flue pipes, a shade cooler toward Listless Lead
local TIN = ramp("#16171D", "#22242C", "#30333C", "#40434E", "#525662", "#666A77", "#7C818D", "#959AA5", "#B1B5BE", "#CDD0D6", "#E4E6EA")
local STAIN = ramp("#2C151A", "#35181E", "#3E1C23")

local function block()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

-- Wood grain steps: a across the grain, b along it
local function grain(a, b, salt)
  local v = 0
  local col = hash(a, 0, salt)
  if col < 0.25 then v = -1 elseif col > 0.8 then v = 1 end
  local seg = hash(a, (b + math.floor(hash(a, 1, salt) * 16)) // 5, salt + 1)
  if seg < 0.18 then v = v - 1 elseif seg > 0.9 then v = v + 1 end
  if hash(a, b, salt + 2) < 0.08 then v = v - 1 end
  return v
end

local function px(img, x, y, r, i) img:drawPixel(x, y, r[clamp(i, 1, #r)]) end

-- Front: the console, a wood panel of four stop knobs over two short manuals, bronze trim above and below
do
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local w = 6 + grain(y, x, 401)
      if x == 0 then w = 7 + grain(x, y, 402) // 2 elseif x == 15 then w = 4 + grain(x, y, 402) // 2 end
      px(img, x, y, WOOD, w)
    end
  end
  for x = 0, 15 do
    local b = 6
    local k = hash(x, 0, 403)
    if k < 0.15 then b = 8 elseif k > 0.8 then b = 5 end
    px(img, x, 0, BRONZE, b)
    px(img, x, 1, WOOD, 3)
    px(img, x, 15, BRONZE, hash(x, 15, 404) < 0.2 and 5 or 4)
    if x > 0 and x < 15 then
      px(img, x, 7, WOOD, 2)
      px(img, x, 10, WOOD, 2)
      px(img, x, 13, WOOD, 2)
      px(img, x, 14, WOOD, 8 + grain(14, x, 405) // 2)
    end
  end
  for _, cx in ipairs({ 2, 5, 10, 13 }) do
    px(img, cx, 3, BRONZE, 7)
    px(img, cx - 1, 4, BRONZE, 6)
    px(img, cx, 4, IVORY, 6)
    px(img, cx + 1, 4, BRONZE, 4)
    px(img, cx, 5, BRONZE, 3)
    px(img, cx + 1, 5, WOOD, 2)
    px(img, cx, 6, WOOD, 3)
  end
  local sharps = "IKIKIIIKIKIKII"
  for _, row in ipairs({ 8, 11 }) do
    for i = 1, 14 do
      local x = i
      if sharps:sub(i, i) == "K" then
        px(img, x, row, KEYS, hash(x, row, 406) < 0.3 and 3 or 2)
      else
        px(img, x, row, IVORY, 4)
      end
      px(img, x, row + 1, IVORY, (x % 2 == 0) and 5 or 6 + (row == 11 and 1 or 0))
    end
  end
  -- A swelling of flesh creeping up from the lower left corner over the cheek and the bronze, lit on its crown, a tendril above it
  local creep = {
    { 0, 11, 3 },
    { 0, 12, 6 }, { 1, 12, 3 },
    { 0, 13, 8 }, { 1, 13, 7 }, { 2, 13, 3 },
    { 0, 14, 7 }, { 1, 14, 9 }, { 2, 14, 6 }, { 3, 14, 3 },
    { 0, 15, 4 }, { 1, 15, 5 }, { 2, 15, 5 }, { 3, 15, 4 }, { 4, 15, 2 },
  }
  for _, c in ipairs(creep) do px(img, c[1], c[2], FLESH, c[3]) end
  save(img, "block/amalgamation_organ_front.png")
end

-- Side: a carved frame-and-panel, a lancet inlaid in bronze, the panel's lower corner gone to flesh
do
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local frame = x <= 1 or x >= 14 or y <= 1 or y >= 14
      local w
      if frame then
        local stile = (x <= 1 or x >= 14) and y > 1 and y < 14
        w = 7 + (stile and grain(x, y, 411) or grain(y, x, 412))
        if y == 0 then w = w + 1 elseif y == 15 then w = w - 2 end
        if x == 0 then w = w + 1 elseif x == 15 then w = w - 1 end
      else
        w = 5 + grain(x, y, 413)
        if y == 2 then w = 2 elseif x == 2 then w = 3 elseif y == 13 then w = 8 elseif x == 13 then w = 7 end
      end
      px(img, x, y, WOOD, w)
    end
  end
  for y = 6, 10 do
    for x = 6, 9 do px(img, x, y, WOOD, 3 + (hash(x, y, 414) < 0.3 and 1 or 0)) end
  end
  px(img, 7, 5, WOOD, 3)
  px(img, 8, 5, WOOD, 4)
  local lancet = { { 7, 4, 9 }, { 8, 4, 7 }, { 6, 5, 7 }, { 9, 5, 6 }, { 5, 6, 7 }, { 10, 6, 5 } }
  for y = 7, 10 do
    lancet[#lancet + 1] = { 5, y, y == 7 and 7 or 6 }
    lancet[#lancet + 1] = { 10, y, 5 }
  end
  for x = 5, 10 do lancet[#lancet + 1] = { x, 11, 4 } end
  for _, l in ipairs(lancet) do px(img, l[1], l[2], BRONZE, l[3]) end
  local creep = {
    { 14, 10, 3 }, { 14, 11, 5 },
    { 13, 11, 3 },
    { 12, 12, 3 }, { 13, 12, 7 }, { 14, 12, 4 },
    { 11, 13, 3 }, { 12, 13, 7 }, { 13, 13, 9 }, { 14, 13, 6 }, { 15, 13, 4 },
    { 11, 14, 4 }, { 12, 14, 6 }, { 13, 14, 8 }, { 14, 14, 7 }, { 15, 14, 5 },
    { 10, 15, 2 }, { 11, 15, 3 }, { 12, 15, 5 }, { 13, 15, 5 }, { 14, 15, 6 }, { 15, 15, 4 },
  }
  for _, c in ipairs(creep) do px(img, c[1], c[2], FLESH, c[3]) end
  save(img, "block/amalgamation_organ_side.png")
end

-- Top: boards along its length, the music desk's ledge across the back, bronze along both edges
do
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local w = 6 + grain(y, x, 421)
      if y <= 3 then w = w - 1 end
      if x == 0 or x == 15 then w = w - 1 end
      px(img, x, y, WOOD, w)
    end
    px(img, 0, y, WOOD, 5 + grain(y, 0, 422) // 2)
  end
  for x = 0, 15 do
    px(img, x, 0, BRONZE, hash(x, 0, 423) < 0.2 and 5 or 4)
    px(img, x, 4, WOOD, 9 + (hash(x, 4, 424) < 0.2 and 1 or 0))
    px(img, x, 5, WOOD, 2)
    px(img, x, 10, WOOD, 3)
    px(img, x, 11, WOOD, 8 + grain(11, x, 425) // 2)
    local k = hash(x, 15, 426)
    px(img, x, 15, BRONZE, k < 0.15 and 8 or (k > 0.8 and 5 or 6))
  end
  save(img, "block/amalgamation_organ_top.png")
end

-- The case joining the pipes to the console: rails in rows 0-1 and the windchest's sides in rows 11-15 under a thin bronze line, cheeks upright grain
do
  local rail = block()
  local cheek = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local w = 6 + grain(y, x, 421)
      if y == 1 or y == 2 or y == 12 then w = w - 1 elseif y == 15 then w = w - 3 end
      px(rail, x, y, WOOD, w)
      px(cheek, x, y, WOOD, 5 + grain(x, y, 422))
    end
  end
  for x = 0, 15 do
    for _, y in ipairs({ 0, 11 }) do px(rail, x, y, BRONZE, hash(x, y, 423) < 0.2 and 6 or 4) end
  end
  save(rail, "block/organ_case.png")
  save(cheek, "block/organ_case_cheek.png")
end

-- Pipes: every 4 columns one smooth metal pipe, turned by its shading alone: the left edge in half light, a sharp specular line just in from
-- it, then falling into shadow on the right. The reflection drifts a little up the length and a few dull oxide spots sit on the shaded
-- side; nothing streaks, so it never reads as grain.
local PIPE_TURN = { 4, 9, 6, 2 }

local function pipeBase(img)
  for y = 0, 15 do
    for x = 0, 15 do
      local c = x % 4
      local pipe = x // 4
      local v = PIPE_TURN[c + 1]
      -- The reflection of the room slides along the pipe, dimming the line here and there
      local glint = vnoise(pipe * 4, y, 4, 8, 16, 16, 431 + pipe)
      if c == 1 then
        if glint < 0.3 then v = v - 1 end
        if glint > 0.78 then v = v + 1 end
      elseif c == 2 and glint > 0.7 then
        v = v + 1
      end
      -- Dull oxide on the shaded side, rare
      if c >= 2 and hash(x, y, 432) < 0.07 then v = v - 1 end
      px(img, x, y, TIN, v)
    end
  end
end

do
  local img = block()
  pipeBase(img)
  save(img, "block/organ_pipe.png")

  -- Mouth: the upper lip pressed flat above a dark slit, so it catches light evenly instead of turning; the lower lip's edge bright under it
  local mouth = block()
  pipeBase(mouth)
  for p = 0, 3 do
    local a, b = p * 4 + 1, p * 4 + 2
    for y = 5, 8 do
      px(mouth, a, y, TIN, y == 5 and 8 or 7)
      px(mouth, b, y, TIN, y == 5 and 7 or 6)
    end
    px(mouth, a, 9, TIN, 9)
    px(mouth, b, 9, TIN, 8)
    for y = 10, 12 do
      mouth:drawPixel(a, y, hex("#07080B"))
      mouth:drawPixel(b, y, y == 12 and hex("#1A1C22") or hex("#0D0E12"))
    end
    px(mouth, p * 4, 10, TIN, 4)
    px(mouth, p * 4 + 3, 10, TIN, 2)
    px(mouth, a, 13, TIN, 10)
    px(mouth, b, 13, TIN, 9)
    px(mouth, a, 14, TIN, 4)
    px(mouth, b, 14, TIN, 3)
  end
  save(mouth, "block/organ_pipe_mouth.png")

  -- End: each 4x4 a thin metal rim round a dark open bore, the bore's far wall catching a little light
  local cap = block()
  local cell = {
    { "c", "t", "t", "c" },
    { "l", "1", "2", "r" },
    { "l", "2", "3", "r" },
    { "c", "b", "b", "c" },
  }
  local look = { c = TIN[4], t = TIN[9], l = TIN[8], r = TIN[5], b = TIN[4], ["1"] = hex("#060709"), ["2"] = hex("#0E0F13"), ["3"] = hex("#1E2027") }
  for y = 0, 15 do
    for x = 0, 15 do
      local ch = cell[y % 4 + 1][x % 4 + 1]
      local c = look[ch]
      if (ch == "t" or ch == "l") and hash(x, y, 434) < 0.25 then c = TIN[10] end
      if (ch == "r" or ch == "b") and hash(x, y, 435) < 0.25 then c = TIN[6] end
      cap:drawPixel(x, y, c)
    end
  end
  save(cap, "block/organ_pipe_end.png")

  -- The later ranks: the same pipes, the second bound round with bands of sinew and a strand climbing between them, the third half swallowed by
  -- flesh with knuckles of bone pushing through. The mouth's slit and lips stay clear, so every grade still sounds.
  local SINEW = ramp("#2A0E13", "#4A1A21", "#66282D", "#82393B", "#A0524F")
  local function mouthPixel(x, y) local c = x % 4 return (c == 1 or c == 2) and y >= 5 and y <= 14 end
  local function sinewed(img, mouthed)
    for p = 0, 3 do
      for _, band in ipairs({ (p * 7 + 3) % 16 }) do
        for c = 0, 3 do
          local x = p * 4 + c
          for dy = 0, 1 do
            local y = (band + dy) % 16
            if not (mouthed and mouthPixel(x, y)) then
              local i = (dy == 0) and (c == 0 and 4 or (c == 3 and 2 or 3)) or (c == 3 and 1 or 2)
              px(img, x, y, SINEW, i)
            end
          end
        end
      end
      -- On every other pipe a strand runs on up its shaded side from the band
      if p % 2 == 1 then
        local x = p * 4 + 2
        for y = (p * 7 + 5) % 16, (p * 7 + 5) % 16 + 4 do
          if not (mouthed and mouthPixel(x, y % 16)) then px(img, x, y % 16, SINEW, 2) end
        end
      end
    end
  end
  local MARROW_SWALLOW = -0.45
  local function marrowed(img, mouthed)
    sinewed(img, mouthed)
    for y = 0, 15 do
      for x = 0, 15 do
        if not (mouthed and mouthPixel(x, y)) then
          local f = fbm(x, y, 16, 16, 461, 8)
          -- Most of each pipe swallowed, so the third rank reads apart from the second's bands at a glance
          if f > MARROW_SWALLOW then
            local c = x % 4
            local i = (c == 0) and 7 or (c == 3 and 3 or 5)
            if hash(x, y, 462) < 0.2 then i = i - 1 end
            if f < MARROW_SWALLOW + 0.15 and bayer(x, y) < 0.5 then i = i - 2 end
            px(img, x, y, FLESH, i)
          end
        end
      end
    end
    -- Knuckles of bone through the flesh, lit on top
    for _, k in ipairs({ { 1, 3 }, { 9, 6 }, { 5, 12 }, { 13, 14 } }) do
      local x, y = k[1], k[2]
      if not (mouthed and (mouthPixel(x, y) or mouthPixel(x + 1, y))) then
        img:drawPixel(x, y, IVORY[6])
        img:drawPixel(x + 1, y, IVORY[4])
        img:drawPixel(x, (y + 1) % 16, IVORY[3])
        img:drawPixel(x + 1, (y + 1) % 16, IVORY[2])
      end
    end
  end
  for _, grade in ipairs({ { "sinewed", sinewed }, { "marrowed", marrowed } }) do
    local name, overlay = grade[1], grade[2]
    local shaft = block()
    shaft:drawImage(img)
    overlay(shaft, false)
    save(shaft, "block/" .. name .. "_organ_pipe.png")
    local lips = block()
    lips:drawImage(mouth)
    overlay(lips, true)
    save(lips, "block/" .. name .. "_organ_pipe_mouth.png")
    -- The bores stay open; flesh rims them on the third rank
    local bore = block()
    bore:drawImage(cap)
    if name == "marrowed" then
      for y = 0, 15 do
        for x = 0, 15 do
          local a, b = x % 4, y % 4
          if (a == 0 or a == 3 or b == 0 or b == 3) and hash(x, y, 463) < 0.55 then px(bore, x, y, FLESH, (b == 0 or a == 0) and 7 or 4) end
        end
      end
    end
    save(bore, "block/" .. name .. "_organ_pipe_end.png")
  end
end

-- Creep: the flesh spilled from the Sinewed and Marrowed ranks over the ranks before them and the console, cut out over the plain block. One pixel
-- strands of stringy muscle hang from each block's top edge and end in a knot, longer and more of them at the second level, where sinew also
-- wraps a pipe here and there. Pipes: block/organ_pipe_creep_<level>_<variant>[_mouth].png, laid on each 4-column pipe face as the pipes are,
-- lit as the pipe turns beneath and keeping clear of the mouth's slit. Console: block/amalgamation_organ_creep_<level>_<face>.png, the strands
-- coming from the back, which is the side texture's left edge and the top's bottom edge.
do
  local function strand(img, x, y, dx, dy, len, salt, lo, hi, shade)
    -- Walks along (dx, dy), stepping a pixel aside now and then within [lo, hi] across it
    for step = 0, len - 1 do
      if x < 0 or x > 15 or y < 0 or y > 15 then return end
      img:drawPixel(x, y, MUSCLE[clamp(shade(x, y) + ((hash(step, salt, 471) < 0.2) and -1 or 0), 1, #MUSCLE)])
      x, y = x + dx, y + dy
      if hash(step, salt, 472) < 0.22 then
        local side = hash(step, salt, 473) < 0.5 and -1 or 1
        if dx == 0 then x = clamp(x + side, lo, hi) else y = clamp(y + side, lo, hi) end
      end
    end
    -- A knot where it ends
    x, y = x - dx, y - dy
    if x >= 0 and x <= 15 and y >= 0 and y <= 15 then
      img:drawPixel(x, y, MUSCLE[2])
      local kx, ky = x + (dx == 0 and 1 or 0), y + (dy == 0 and 1 or 0)
      if hash(len, salt, 474) < 0.5 and kx >= lo and kx <= hi and ky <= 15 and kx <= 15 then img:drawPixel(kx, ky, MUSCLE[3]) end
    end
  end

  -- On a pipe the strand takes the pipe's turn: the left half lit, the right falling into shadow
  local TURN = { 6, 8, 5, 3 }
  local function pipeShade(x) return TURN[x % 4 + 1] end
  local function mouthPixel(x, y) local c = x % 4 return (c == 1 or c == 2) and y >= 5 and y <= 14 end

  for level = 1, 2 do
    for variant = 0, 2 do
      local img = block()
      for pipe = 0, 3 do
        local salt = 480 + level * 100 + variant * 17 + pipe * 5
        local count = level == 1 and (hash(pipe, variant, salt) < 0.7 and 1 or 0) or (hash(pipe, variant, salt) < 0.55 and 2 or 1)
        for n = 1, count do
          local x = pipe * 4 + math.floor(hash(n, salt, 475) * 4)
          local len = level == 1 and 5 + math.floor(hash(n, salt, 476) * 5) or 9 + math.floor(hash(n, salt, 477) * 8)
          strand(img, x, 0, 0, 1, len, salt + n, pipe * 4, pipe * 4 + 3, function(px_, py_) return pipeShade(px_) end)
        end
        -- Sinew wrapped round, at the second level
        if level == 2 and hash(pipe, variant, salt + 1) < 0.6 then
          local band = 3 + math.floor(hash(pipe, variant, salt + 2) * 10)
          for c = 0, 3 do
            img:drawPixel(pipe * 4 + c, band, MUSCLE[clamp(pipeShade(c) + 1, 1, #MUSCLE)])
            img:drawPixel(pipe * 4 + c, band + 1, MUSCLE[clamp(pipeShade(c) - 1, 1, #MUSCLE)])
          end
        end
      end
      save(img, "block/organ_pipe_creep_" .. level .. "_" .. variant .. ".png")
      local mouth = block()
      mouth:drawImage(img)
      for y = 0, 15 do
        for x = 0, 15 do
          if mouthPixel(x, y) then mouth:drawPixel(x, y, CLEAR) end
        end
      end
      save(mouth, "block/organ_pipe_creep_" .. level .. "_" .. variant .. "_mouth.png")
    end
  end

  local function flat() return 5 end
  for level = 1, 2 do
    local salt = 520 + level * 40
    -- Back, against the first rank: hung from the top edge across the whole face
    local back = block()
    for n = 0, (level == 1 and 5 or 9) do
      local x = math.floor(hash(n, salt, 481) * 16)
      local len = level == 1 and 5 + math.floor(hash(n, salt, 482) * 7) or 9 + math.floor(hash(n, salt, 483) * 8)
      strand(back, x, 0, 0, 1, len, salt + n, 0, 15, flat)
    end
    if level == 2 then
      for _, band in ipairs({ 4, 11 }) do
        for x = 0, 15 do
          if hash(x, band, salt) < 0.7 then back:drawPixel(x, band, MUSCLE[x % 3 == 0 and 7 or 5]) end
        end
      end
    end
    save(back, "block/amalgamation_organ_creep_" .. level .. "_back.png")

    -- Top: creeping toward the front from the back edge, the bottom of the texture
    local top = block()
    for n = 0, (level == 1 and 3 or 7) do
      local x = 1 + math.floor(hash(n, salt, 484) * 14)
      local len = level == 1 and 3 + math.floor(hash(n, salt, 485) * 4) or 6 + math.floor(hash(n, salt, 486) * 7)
      strand(top, x, 15, 0, -1, len, salt + 20 + n, 0, 15, function() return 6 end)
    end
    save(top, "block/amalgamation_organ_creep_" .. level .. "_top.png")

    -- Sides: creeping forward from the back edge, the left of the texture, and hung from the top near it
    local side = block()
    for n = 0, (level == 1 and 2 or 5) do
      local y = 1 + math.floor(hash(n, salt, 487) * 13)
      local len = level == 1 and 3 + math.floor(hash(n, salt, 488) * 4) or 6 + math.floor(hash(n, salt, 489) * 7)
      strand(side, 0, y, 1, 0, len, salt + 40 + n, 0, 15, flat)
    end
    for n = 0, (level == 1 and 1 or 3) do
      local x = math.floor(hash(n, salt, 490) * (level == 1 and 5 or 9))
      local len = level == 1 and 3 + math.floor(hash(n, salt, 491) * 4) or 5 + math.floor(hash(n, salt, 492) * 7)
      strand(side, x, 0, 0, 1, len, salt + 60 + n, 0, 15, flat)
    end
    save(side, "block/amalgamation_organ_creep_" .. level .. "_side.png")

    -- Front: untouched at first, then a few short strands over the top edge's corners
    local front = block()
    if level == 2 then
      for _, x in ipairs({ 1, 3, 13, 14 }) do
        strand(front, x, 0, 0, 1, 2 + math.floor(hash(x, salt, 493) * 3), salt + 80 + x, 0, 15, flat)
      end
    end
    save(front, "block/amalgamation_organ_creep_" .. level .. "_front.png")
  end
end

-- Font: carved voidstone under a bronze rim, an arcade of small niches round its body, a ledge and a plinth
do
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local v = 5 + (vnoise(x, y, 4, 4, 16, 16, 441) - 0.5) * 2
      local i = math.floor(v + 0.5)
      local k = hash(x, y, 442)
      if k < 0.2 then i = i - 1 elseif k > 0.8 then i = i + 1 end
      local a = x % 4
      if y == 0 then
        i = 8 - (k < 0.3 and 1 or 0)
      elseif y == 2 then
        i = 2
      elseif y >= 4 and y <= 10 then
        if a == 0 then
          i = 7
        elseif a == 3 then
          i = 4
        elseif y == 4 then
          i = 2
        elseif y == 10 then
          i = 6
        else
          i = (a == 1) and 2 or 3
          if hash(x, y, 443) < 0.2 then i = i + 1 end
        end
      elseif y == 11 then
        i = 8
      elseif y == 12 then
        i = 2
      elseif y == 15 then
        i = i - 2
      end
      px(img, x, y, VOID, i)
    end
    local k = hash(y, 1, 444)
    px(img, y, 1, BRONZE, k < 0.15 and 8 or (k > 0.8 and 5 or 6))
  end
  save(img, "block/organ_font.png")

  -- Inner: the bowl, darker stone with faint dried stains, their rims a little darker red where the water stood
  local bowl = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local v = 3 + fbm(x, y, 16, 16, 451, 8) * 0.8 + (bayer(x, y) - 0.5) * 0.8
      local i = math.floor(v + 0.5)
      local k = hash(x, y, 452)
      if k < 0.2 then i = i - 1 elseif k > 0.85 then i = i + 1 end
      local c = VOID[clamp(i, 1, 6)]
      -- A few blots of uneven size and outline, each ringed by a tide mark
      local d = math.huge
      for _, b in ipairs({ { 4.2, 4.8, 3.4 }, { 11.0, 10.6, 2.6 }, { 12.6, 2.8, 1.6 }, { 2.4, 12.4, 1.3 } }) do
        local dx, dy = wrapDelta(x + 0.5, b[1], 16), wrapDelta(y + 0.5, b[2], 16)
        local r = b[3] + (vnoise(x, y, 4, 4, 16, 16, 453) - 0.5) * 2.2
        d = math.min(d, math.sqrt(dx * dx + dy * dy) / math.max(0.6, r))
      end
      if d < 0.72 then
        if bayer(x, y) < 0.7 then c = STAIN[(hash(x, y, 454) < 0.4) and 2 or 1] end
      elseif d < 0.98 then
        c = STAIN[3]
      elseif d < 1.25 and bayer(x, y) < 0.25 then
        c = STAIN[1]
      end
      bowl:drawPixel(x, y, c)
    end
  end
  save(bowl, "block/organ_font_inner.png")
end

---------------------------------------------------------------------------------------------------------------------------------------
-- Items
---------------------------------------------------------------------------------------------------------------------------------------

local function item()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

-- Outlines every clear pixel touching a solid one: the deep colour below and right of the shape
local function outline(img, solid, o, deep)
  for y = 0, 15 do
    for x = 0, 15 do
      if not solid(x, y) and (solid(x - 1, y) or solid(x + 1, y) or solid(x, y - 1) or solid(x, y + 1)) then
        img:drawPixel(x, y, (solid(x, y - 1) or solid(x - 1, y)) and deep or o)
      end
    end
  end
end

-- The small frames: a crouched armature facing left, its skull, a cage of ribs under the spine, two folded legs and a curled tail
local FRAME = {
  "................",
  "................",
  "..............b.",
  ".............b..",
  "....jbbbbbbbj...",
  ".kkk..b.b.b..b..",
  ".kek..b.b.b..b..",
  "..kk..b.b.b.j...",
  "......b.b.b.b...",
  "......jbbbj.b...",
  ".....b.....bj...",
  ".....b.....b....",
  "....j.....bb....",
  "...bb...........",
  "................",
  "................",
}

local function frameItem(M, rel)
  local img = item()
  local pattern = M.pattern or FRAME
  local function at(x, y)
    if x < 0 or y < 0 or x > 15 or y > 15 then return "." end
    return pattern[y + 1]:sub(x + 1, x + 1)
  end
  local function solid(x, y) return at(x, y) ~= "." end
  for y = 0, 15 do
    for x = 0, 15 do
      local c = at(x, y)
      if c ~= "." then
        local up, down, left, right = not solid(x, y - 1), not solid(x, y + 1), not solid(x - 1, y), not solid(x + 1, y)
        local r = (c == "k") and M.skull or M.rod
        local color
        if c == "e" then
          color = M.eye
        elseif c == "j" then
          color = (up or left) and M.joint[1] or M.joint[2]
        elseif up and down then
          color = r[1]
        elseif left and right then
          color = (y % 2 == 0) and r[2] or r[1]
        else
          local score = (up and 1 or 0) + (left and 1 or 0) - (down and 1 or 0) - (right and 1 or 0)
          color = score > 0 and r[1] or (score < 0 and r[3] or r[2])
        end
        img:drawPixel(x, y, color)
      end
    end
  end
  if M.wrap then M.wrap(img, solid) end
  outline(img, solid, M.out, M.deep)
  save(img, rel)
end

frameItem({
  rod = ramp("#D8CFBE", "#BCB2A0", "#9C9080"),
  skull = ramp("#D8CFBE", "#BCB2A0", "#9C9080"),
  joint = ramp("#8C4C55", "#6B3038"),
  eye = hex("#1E0A10"),
  out = hex("#2A1218"),
  deep = hex("#1E0A10"),
  -- Sinew bound round the bones here and there
  wrap = function(img)
    for _, p in ipairs({ { 6, 6 }, { 10, 7 }, { 8, 4 }, { 13, 5 }, { 11, 11 }, { 5, 11 } }) do img:drawPixel(p[1], p[2], hex("#7A3E46")) end
  end,
}, "item/small_flesh_frame.png")

frameItem({
  rod = ramp("#8A6A44", "#6E5434", "#54402A"),
  skull = ramp("#9A7A5E", "#7E644C", "#634D3A"),
  joint = ramp("#9A7A5E", "#74583F"),
  eye = hex("#1C150F"),
  out = hex("#1C150F"),
  deep = hex("#120D09"),
  -- Clay packed along the sticks
  wrap = function(img)
    for _, p in ipairs({ { 8, 9 }, { 10, 5 }, { 13, 6 }, { 12, 8 } }) do img:drawPixel(p[1], p[2], hex("#7E644C")) end
  end,
}, "item/small_earth_frame.png")

frameItem({
  rod = ramp("#8894A1", "#606A77", "#4C5460"),
  skull = ramp("#8894A1", "#606A77", "#4C5460"),
  joint = ramp("#A8B2BE", "#56606C"),
  eye = hex("#14161C"),
  out = hex("#2C3039"),
  deep = hex("#252931"),
}, "item/small_metal_frame.png")

-- Old bone wound in strips of inked cloth, an end of one hanging, a spark in the socket
WRAITH.frame = {
  rod = ramp("#C2B892", "#A49A78", "#7E7456"),
  skull = ramp("#D8CEA8", "#B4AA86", "#8A8062"),
  joint = ramp("#403859", "#2B253D"),
  eye = hex("#8A6AD0"),
  out = hex("#1A1626"),
  deep = hex("#0C0A13"),
  wrap = function(img)
    for _, p in ipairs({ { 7, 4 }, { 10, 4 }, { 8, 6 }, { 8, 7 }, { 12, 9 }, { 5, 10 }, { 13, 5 }, { 11, 11 } }) do img:drawPixel(p[1], p[2], WRAITH.INK[(p[1] + p[2]) % 2 == 0 and 7 or 5]) end
  end,
}
frameItem(WRAITH.frame, "item/small_wraith_frame.png")

-- Listless lead nugget: the vanilla nugget's three lumps, in the ingot's palette
do
  local NUGGET = {
    "................",
    "................",
    ".........AAA....",
    "........ABCDA...",
    ".......ACCDEFA..",
    ".......ADDEFA...",
    "....AAA.AAAA....",
    "...ACCDA........",
    "..ACCCDEA..AA...",
    "..ACCDDEA.ACDA..",
    "..ACDDEFAABCDEA.",
    "..AEEEFFAADDEFA.",
    "...AAAAA..AFFA..",
    "...........AA...",
    "................",
    "................",
  }
  local look = { A = hex("#2C3039"), B = hex("#8894A1"), C = hex("#606A77"), D = hex("#56606C"), E = hex("#4C5460"), F = hex("#404752") }
  local img = item()
  for y = 0, 15 do
    for x = 0, 15 do
      local c = NUGGET[y + 1]:sub(x + 1, x + 1)
      if c ~= "." then
        local color = look[c]
        -- The ingot darkens its outline along the bottom and right
        if c == "A" then
          local above = NUGGET[y] and NUGGET[y]:sub(x + 1, x + 1) or "."
          local left = x > 0 and NUGGET[y + 1]:sub(x, x) or "."
          if (above ~= "." and above ~= "A") or (left ~= "." and left ~= "A") then color = hex("#252931") end
        end
        img:drawPixel(x, y, color)
      end
    end
  end
  save(img, "item/listless_lead_nugget.png")
end

-- Shapes as signed distances, shaded by their outward normal against a light from the top left
local function sdCapsule(px, py, ax, ay, bx, by, ra, rb)
  local pax, pay, bax, bay = px - ax, py - ay, bx - ax, by - ay
  local h = clamp((pax * bax + pay * bay) / (bax * bax + bay * bay), 0, 1)
  local dx, dy = pax - bax * h, pay - bay * h
  return math.sqrt(dx * dx + dy * dy) - (ra + ((rb or ra) - ra) * h)
end

local function sdCircle(px, py, cx, cy, r)
  return math.sqrt((px - cx) ^ 2 + (py - cy) ^ 2) - r
end

-- shapes: { sd = fn(px, py), mat = name }; mats[name] = ramp dark to light (5 steps)
local function sdfItem(shapes, mats, o, deep, extra)
  local img = item()
  local function field(px, py)
    local best, mat = math.huge, nil
    for _, s in ipairs(shapes) do
      local d = s.sd(px, py)
      if d < best then best, mat = d, s.mat end
    end
    return best, mat
  end
  local solidMap = {}
  for y = 0, 15 do
    for x = 0, 15 do
      local d, mat = field(x + 0.5, y + 0.5)
      if d <= 0 then
        solidMap[y * 16 + x] = true
        local e = 0.5
        local nx = field(x + 0.5 + e, y + 0.5) - field(x + 0.5 - e, y + 0.5)
        local ny = field(x + 0.5, y + 0.5 + e) - field(x + 0.5, y + 0.5 - e)
        local len = math.sqrt(nx * nx + ny * ny)
        if len > 0 then nx, ny = nx / len, ny / len end
        local lit = -(nx * 0.6 + ny * 0.8)
        local i
        if d > -1.1 then
          if lit > 0.55 then i = 5 elseif lit > 0.15 then i = 4 elseif lit > -0.35 then i = 3 elseif lit > -0.75 then i = 2 else i = 1 end
        else
          i = 3
          if lit > 0.5 then i = 4 end
        end
        local k = hash(x, y, 501)
        if k < 0.12 and i > 2 then i = i - 1 end
        img:drawPixel(x, y, mats[mat][clamp(i, 1, 5)])
      end
    end
  end
  local function solid(x, y) return x >= 0 and y >= 0 and x <= 15 and y <= 15 and solidMap[y * 16 + x] == true end
  if extra then extra(img, solid) end
  outline(img, solid, o, deep)
  return img
end

-- Hollow femur: a dark, void-touched bone, its knuckled end below and its other end snapped off above, open on the empty marrow
do
  local BONE = ramp("#2C2632", "#433A4C", "#5C5268", "#776C82", "#958AA0")
  local img = sdfItem({
    { sd = function(x, y) return sdCapsule(x, y, 4.2, 11.6, 10.8, 5.0, 1.05) end, mat = "bone" },
    { sd = function(x, y) return sdCircle(x, y, 2.9, 11.6, 1.6) end, mat = "bone" },
    { sd = function(x, y) return sdCircle(x, y, 4.4, 13.2, 1.6) end, mat = "bone" },
    { sd = function(x, y) return sdCapsule(x, y, 10.8, 5.0, 11.2, 3.0, 0.9) end, mat = "bone" },
    { sd = function(x, y) return sdCircle(x, y, 11.4, 2.5, 1.6) end, mat = "bone" },
    { sd = function(x, y) return sdCircle(x, y, 12.9, 5.2, 1.1) end, mat = "bone" },
  }, { bone = BONE }, hex("#1A1420"), hex("#0E0A12"), function(img)
    -- The head bored through to the empty marrow
    img:drawPixel(11, 2, hex("#0A070D"))
    img:drawPixel(12, 3, BONE[3])
    -- Void light seeping along a crack in the shaft
    img:drawPixel(9, 7, hex("#5B22A8"))
    img:drawPixel(8, 8, hex("#8A3DF0"))
    img:drawPixel(7, 9, hex("#5B22A8"))
  end)
  save(img, "item/hollow_femur.png")
end

-- Severed chela: a crab's claw in dark obsidian shell, its pincer open up and to the right, the cut showing wine flesh
do
  local SHELL = ramp("#140E24", "#21173A", "#30224D", "#463466", "#6A5489")
  local CUT = ramp("#3E1C24", "#5E2A33", "#7A3E46", "#A86A72", "#C88A90")
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 6.2, 9.6, 3.6) end, mat = "shell" },
    { sd = function(x, y) return sdCircle(x, y, 4.4, 11.4, 2.4) end, mat = "shell" },
    { sd = function(x, y) return sdCapsule(x, y, 7.2, 6.8, 9.4, 2.8, 1.6, 0.85) end, mat = "shell" },
    { sd = function(x, y) return sdCapsule(x, y, 9.4, 2.8, 11.8, 1.5, 0.85, 0.3) end, mat = "shell" },
    { sd = function(x, y) return sdCapsule(x, y, 9.0, 9.4, 12.4, 7.4, 1.5, 0.85) end, mat = "shell" },
    { sd = function(x, y) return sdCapsule(x, y, 12.4, 7.4, 13.8, 4.6, 0.85, 0.3) end, mat = "shell" },
    { sd = function(x, y) return sdCircle(x, y, 2.9, 13.1, 1.5) end, mat = "cut" },
  }, { shell = SHELL, cut = CUT }, hex("#06030B"), hex("#000001"), function(img)
    -- Glints on the shell
    img:drawPixel(5, 7, hex("#796099"))
    img:drawPixel(8, 4, hex("#796099"))
  end)
  save(img, "item/severed_chela.png")
end

-- Alms sac: a pale, taut sac of flesh bulging below, gathered at its neck by a dark sinew cord, veins over it
do
  local SAC = ramp("#4A2029", "#7A3E46", "#A86A72", "#C88A90", "#E2B4B4")
  local CORD = ramp("#1A0E0C", "#2A1812", "#3C241A", "#523424", "#684430")
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 8.0, 10.4, 4.6) end, mat = "sac" },
    { sd = function(x, y) return sdCircle(x, y, 6.4, 8.6, 3.2) end, mat = "sac" },
    { sd = function(x, y) return sdCapsule(x, y, 8.0, 6.0, 8.2, 4.4, 1.3, 1.0) end, mat = "cord" },
    { sd = function(x, y) return sdCircle(x, y, 7.4, 3.2, 1.3) end, mat = "sac" },
    { sd = function(x, y) return sdCircle(x, y, 9.4, 3.0, 1.1) end, mat = "sac" },
  }, { sac = SAC, cord = CORD }, hex("#1E0C10"), hex("#100608"), function(img)
    -- Veins over the bulge
    for _, p in ipairs({ { 6, 9 }, { 7, 10 }, { 7, 11 }, { 8, 12 }, { 10, 9 }, { 10, 10 }, { 11, 11 } }) do
      img:drawPixel(p[1], p[2], hex("#6B3038"))
    end
    -- The cord's knot and a loose end
    img:drawPixel(9, 5, hex("#523424"))
    img:drawPixel(10, 6, hex("#3C241A"))
    img:drawPixel(5, 8, hex("#F0D0CC"))
  end)
  save(img, "item/alms_sac.png")
end

-- Clutching hand: an ashen, long-fingered hand cut at the wrist, its three jointed fingers curled to grasp, dark nails at their tips
do
  local SKIN = ramp("#2E2830", "#463E4A", "#5E5464", "#7A6E80", "#988CA0")
  local CUT = ramp("#3E1C24", "#5E2A33", "#7A3E46", "#A86A72", "#C88A90")
  local NAIL = ramp("#0E0A0C", "#1A1316", "#2A2024", "#3C3036", "#4E4048")
  local shapes = {
    { sd = function(x, y) return sdCircle(x, y, 7.2, 9.0, 2.9) end, mat = "skin" },
    { sd = function(x, y) return sdCapsule(x, y, 4.6, 11.8, 6.4, 10.2, 1.9, 1.6) end, mat = "skin" },
    { sd = function(x, y) return sdCircle(x, y, 3.4, 13.0, 1.6) end, mat = "cut" },
    { sd = function(x, y) return sdCapsule(x, y, 4.8, 8.6, 3.6, 5.6, 0.85, 0.7) end, mat = "skin" },
  }
  for _, f in ipairs({ { 7.6, 6.6, 8.4, 3.2, 10.6, 2.6 }, { 9.4, 7.6, 11.4, 4.6, 13.2, 5.0 }, { 9.8, 9.6, 12.6, 8.4, 13.6, 10.2 } }) do
    shapes[#shapes + 1] = { sd = function(x, y) return sdCapsule(x, y, f[1], f[2], f[3], f[4], 0.9, 0.75) end, mat = "skin" }
    shapes[#shapes + 1] = { sd = function(x, y) return sdCapsule(x, y, f[3], f[4], f[5], f[6], 0.75, 0.4) end, mat = "skin" }
    shapes[#shapes + 1] = { sd = function(x, y) return sdCircle(x, y, f[5], f[6], 0.6) end, mat = "nail" }
  end
  local img = sdfItem(shapes, { skin = SKIN, cut = CUT, nail = NAIL }, hex("#120E14"), hex("#08060A"), function(img)
    -- Knuckles catching the light
    img:drawPixel(8, 4, hex("#A89CB0"))
    img:drawPixel(11, 5, hex("#A89CB0"))
  end)
  save(img, "item/clutching_hand.png")
end

-- Ghoul jaw: a grey-green lower jaw seen from the side, its pointed teeth yellowed along the top, the ramus rising behind them
do
  local JAW = ramp("#2E3429", "#454C3E", "#5C6452", "#747E66", "#8E987C")
  local TOOTH = ramp("#5E5644", "#7E7456", "#A49A78", "#C2B892", "#D8CEA8")
  local shapes = {
    { sd = function(x, y) return sdCapsule(x, y, 2.6, 10.5, 11.6, 10.4, 1.25) end, mat = "jaw" },
    { sd = function(x, y) return sdCircle(x, y, 2.4, 10.4, 1.5) end, mat = "jaw" },
    { sd = function(x, y) return sdCapsule(x, y, 12.0, 10.2, 12.4, 4.6, 1.15) end, mat = "jaw" },
    { sd = function(x, y) return sdCircle(x, y, 12.9, 3.5, 1.1) end, mat = "jaw" },
    { sd = function(x, y) return sdCapsule(x, y, 10.6, 8.0, 10.1, 5.2, 0.75, 0.25) end, mat = "jaw" },
  }
  for _, t in ipairs({ { 2.5, 7.0 }, { 4.5, 5.9 }, { 6.5, 7.2 }, { 8.5, 7.6 } }) do
    shapes[#shapes + 1] = { sd = function(x, y) return sdCapsule(x, y, t[1], 9.4, t[1], t[2], 0.5, 0.2) end, mat = "tooth" }
  end
  local img = sdfItem(shapes, { jaw = JAW, tooth = TOOTH }, hex("#141812"), hex("#0C0E0A"), function(img)
    -- The sockets along the top of the bone
    for x = 1, 9 do
      local c = img:getPixel(x, 9)
      if pc.rgbaA(c) > 0 then img:drawPixel(x, 9, (x % 2 == 0) and hex("#2E2A24") or hex("#3A3A30")) end
    end
  end)
  save(img, "item/ghoul_jaw.png")
end

---------------------------------------------------------------------------------------------------------------------------------------
-- Research sigil
---------------------------------------------------------------------------------------------------------------------------------------

-- A stitched homunculus, drawn like the other sigils (white strokes the map tints, a dark outline): a head, arms sewn on at the
-- shoulders, a seam down the torso and legs spread
local SIGIL = {
  "..AAAAA..",
  "..ACCCA..",
  "AAAACAAAA",
  "ACCACACCA",
  "AAACACAAA",
  "..ACCCA..",
  ".AACACAA.",
  ".ACAAACA.",
  ".AAA.AAA.",
}

do
  local sprite = app.open(res .. "/gui/research.png")
  assert(sprite.colorMode == ColorMode.RGB, "research.png is no longer RGB")
  local cel = sprite.cels[1]
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:clear(CLEAR)
  img:drawImage(cel.image, cel.position, 255, BlendMode.SRC)
  sprite:close()
  local look = { A = hex("#08050C"), C = hex("#FFFFFF") }
  for y = 0, 8 do
    for x = 0, 8 do
      local c = SIGIL[y + 1]:sub(x + 1, x + 1)
      local want = look[c] or CLEAR
      local have = img:getPixel(60 + x, 132 + y)
      assert(pc.rgbaA(have) == 0 or have == want, "research.png has something else at the sigil's place (" .. (60 + x) .. ", " .. (132 + y) .. ")")
      img:drawPixel(60 + x, 132 + y, want)
    end
  end
  save(img, "gui/research.png")
end

---------------------------------------------------------------------------------------------------------------------------------------
-- Wind chime and glass jar
---------------------------------------------------------------------------------------------------------------------------------------

-- Post: dark wood with its grain running up the post, a knot or two, darker toward its foot
do
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local w = 5 + grain(x, y, 501)
      if y >= 14 then w = w - 1 end
      px(img, x, y, WOOD, w)
    end
  end
  for _, k in ipairs({ { 7, 5 }, { 12, 11 }, { 2, 9 } }) do
    px(img, k[1], k[2], WOOD, 2)
    px(img, k[1] + 1, k[2], WOOD, 3)
    px(img, k[1], k[2] - 1, WOOD, 7)
  end
  save(img, "block/wind_chime_post.png")
end

-- Crook: hammered bronze, kept dark and muted, a glint here and there and a little patina in the hollows
do
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local n = vnoise(x, y, 4, 4, 16, 16, 511)
      local b = 3
      if n > 0.66 then b = 4 elseif n < 0.3 then b = 2 end
      if (x + y) % 2 == 0 and hash(x, y, 512) < 0.1 then b = b + 1 end
      px(img, x, y, BRONZE, b)
      if hash(x, y, 513) < 0.05 then px(img, x, y, PATINA, 1) end
      if hash(x, y, 514) < 0.025 then px(img, x, y, BRONZE, 6) end
    end
  end
  save(img, "block/wind_chime_crook.png")
end

-- Ring and tubes, a 32x32 sheet laid out as WindChimeModel's boxes unwrap: tin-lead as the organ's pipes, each 2px tube face turned
-- by its shading (lit left, falling to shadow right), a bright line down the front, a dark rim at the foot; the ring and its cross
-- a duller tin, the chain and cords nearly black, the clapper a bronze disc
local function boxUV(img, u, v, w, h, d, paint)
  -- Minecraft's unwrap: top and bottom over the four sides
  local faces = {
    { "top", u + d, v, w, d }, { "bottom", u + d + w, v, w, d },
    { "west", u, v + d, d, h }, { "north", u + d, v + d, w, h }, { "east", u + d + w, v + d, d, h }, { "south", u + d + w + d, v + d, w, h },
  }
  for _, f in ipairs(faces) do
    for y = 0, math.ceil(f[5]) - 1 do
      for x = 0, math.ceil(f[4]) - 1 do
        paint(img, f[2] + x, f[3] + y, f[1], x, y, math.ceil(f[4]), math.ceil(f[5]))
      end
    end
  end
end

do
  local img = Image(32, 32, ColorMode.RGB)
  img:clear(CLEAR)
  local function tinBar(i, x, y, face, fx, fy, fw, fh)
    local t = 5
    if face == "top" then t = 7 elseif face == "bottom" then t = 3 elseif fy == 0 then t = 6 elseif fy == fh - 1 then t = 4 end
    if hash(x, y, 521) < 0.1 then t = t - 1 end
    px(i, x, y, TIN, t)
  end
  boxUV(img, 0, 4, 8, 1, 1, tinBar)
  boxUV(img, 0, 6, 8, 1, 1, tinBar)
  boxUV(img, 0, 8, 1, 1, 6, tinBar)
  boxUV(img, 14, 8, 1, 1, 6, tinBar)
  boxUV(img, 0, 15, 6, 1, 1, tinBar)
  boxUV(img, 14, 15, 1, 1, 8, tinBar)

  local function dark(i, x, y, face, fx, fy)
    px(i, x, y, TIN, (face == "top" or fx == 0) and 3 or 2)
  end
  boxUV(img, 0, 0, 1, 2, 1, dark)
  boxUV(img, 28, 0, 1, 6, 1, dark)

  -- Tubes: one region shared by all five, the longest twelve pixels
  boxUV(img, 0, 18, 2, 12, 2, function(i, x, y, face, fx, fy, fw, fh)
    local t
    if face == "top" then
      t = fx == 0 and fy == 0 and 9 or 7
    elseif face == "bottom" then
      i:drawPixel(x, y, hex("#0B0C10"))
      return
    else
      local lit = { west = { 7, 6 }, north = { 9, 8 }, east = { 6, 5 }, south = { 6, 5 } }
      t = lit[face][fx + 1]
      if face == "north" and fx == 0 and vnoise(0, fy, 1, 4, 1, 16, 522) < 0.25 then t = t - 1 end
      if fy >= fh - 1 then t = t - 2 end
      if fx == 1 and hash(x, y, 523) < 0.08 then t = t - 1 end
    end
    px(i, x, y, TIN, t)
  end)

  boxUV(img, 8, 24, 3, 1, 3, function(i, x, y, face, fx, fy)
    local b = face == "top" and 6 or (face == "bottom" and 3 or 4)
    if hash(x, y, 524) < 0.15 then b = b + 1 end
    px(i, x, y, BRONZE, b)
  end)
  save(img, "entity/wind_chime.png")
end

-- Jar glass: pale and mostly clear, a bright streak down one side, its edges and foot thicker; the cork beside it
do
  local GLASS = hex("#C8DCDE")
  local function glass(a, lift)
    lift = lift or 0
    return pc.rgba(math.min(255, pc.rgbaR(GLASS) + lift), math.min(255, pc.rgbaG(GLASS) + lift), math.min(255, pc.rgbaB(GLASS) + lift), a)
  end
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local a = 46
      if x == 3 or x == 12 then a = 110 end
      if y == 15 then a = 140 elseif y == 14 then a = 90 end
      if y <= 4 then a = 90 end
      local c = glass(a)
      if x == 5 and y >= 6 and y <= 13 then c = glass(170, 30) end
      if x == 6 and y >= 7 and y <= 11 then c = glass(100, 20) end
      if x == 10 and y >= 9 and y <= 12 then c = glass(80, 10) end
      img:drawPixel(x, y, c)
    end
  end
  save(img, "item/glass_jar.png")

  local CORK = ramp("#3A2614", "#4E341C", "#644426", "#7A5530", "#8E673C", "#A27A4C")
  local cork = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local c = 4
      local n = hash(x, y, 531)
      if n < 0.18 then c = 2 elseif n < 0.3 then c = 3 elseif n > 0.88 then c = 5 end
      if hash(x, y, 532) < 0.05 then c = 1 end
      px(cork, x, y, CORK, c)
    end
  end
  save(cork, "item/glass_jar_cork.png")
end

-- Chime item: the post standing at the right, its crook reaching left, the ring hung under the hook and five tubes of uneven length
do
  local img = item()
  local solid = {}
  local function put(x, y, r, i)
    px(img, x, y, r, i)
    solid[y * 16 + x] = true
  end
  for y = 2, 14 do
    put(11, y, WOOD, 7 + grain(11, y, 541) // 2)
    put(12, y, WOOD, 4 + grain(12, y, 541) // 2)
  end
  put(10, 14, WOOD, 6)
  put(13, 14, WOOD, 3)
  for x = 10, 13 do put(x, 15, WOOD, 3) end
  for x = 4, 12 do
    put(x, 1, BRONZE, 5)
    put(x, 2, BRONZE, x == 12 and 3 or 2)
  end
  put(4, 3, BRONZE, 4)
  for x = 0, 8 do put(x, 4, TIN, x == 4 and 4 or 6) end
  -- Tubes on short cords, every other pixel, of uneven length, lit down their left; the clapper's cord among them
  local tubes = { { 0, 13 }, { 2, 10 }, { 6, 12 }, { 8, 9 } }
  for _, t in ipairs(tubes) do
    put(t[1], 5, STAIN, 1)
    for y = 6, t[2] do put(t[1], y, TIN, y == 6 and 10 or (y == t[2] and 4 or 8)) end
  end
  for y = 5, 9 do put(4, y, STAIN, 2) end
  put(4, 10, BRONZE, 5)
  outline(img, function(x, y) return x >= 0 and x < 16 and y >= 0 and y < 16 and solid[y * 16 + x] end, hex("#0E0A0C"), hex("#060406"))
  save(img, "item/wind_chime.png")
end

---------------------------------------------------------------------------------------------------------------------------------------
-- The second and third ranks: larger frames, their materials, and the movement parts' and seat's reagents
---------------------------------------------------------------------------------------------------------------------------------------

local MEDIUM_FRAME = {
  "................",
  "...............b",
  "..............b.",
  "...jbbbbbbbbbbj.",
  "kkk..b.b.b.b..b.",
  "kek..b.b.b.b..b.",
  "kkk..b.b.b.b..b.",
  ".k...b.b.b.b.j..",
  ".....jbbbbbj.b..",
  ".....b......bj..",
  ".....b......b...",
  ".....b......b...",
  "....j......bb...",
  "...bb...........",
  "................",
  "................",
}

local LARGE_FRAME = {
  "k.............b.",
  ".k...........b..",
  "kkjbbbbbbbbbbj..",
  "kkkbbbbbbbbbbb..",
  "kek.b.b.b.b.b.b.",
  "kkk.b.b.b.b.b.b.",
  ".k..b.b.b.b.b.b.",
  "....b.b.b.b.b.j.",
  "....jbbbbbbbj.b.",
  "....b........b..",
  "....b........b..",
  "....b........b..",
  "....b........j..",
  "...j........bb..",
  "..bb............",
  "................",
}

local FRAME_LOOKS = {
  flesh = {
    rod = ramp("#D8CFBE", "#BCB2A0", "#9C9080"),
    skull = ramp("#D8CFBE", "#BCB2A0", "#9C9080"),
    joint = ramp("#8C4C55", "#6B3038"),
    eye = hex("#1E0A10"),
    out = hex("#2A1218"),
    deep = hex("#1E0A10"),
    wraps = { { 6, 5 }, { 10, 6 }, { 8, 3 }, { 12, 3 }, { 12, 10 }, { 5, 10 }, { 7, 8 } },
    wrap = hex("#7A3E46"),
  },
  earth = {
    rod = ramp("#8A6A44", "#6E5434", "#54402A"),
    skull = ramp("#9A7A5E", "#7E644C", "#634D3A"),
    joint = ramp("#9A7A5E", "#74583F"),
    eye = hex("#1C150F"),
    out = hex("#1C150F"),
    deep = hex("#120D09"),
    wraps = { { 8, 8 }, { 10, 3 }, { 13, 5 }, { 12, 9 }, { 5, 11 } },
    wrap = hex("#7E644C"),
  },
  metal = {
    rod = ramp("#8894A1", "#606A77", "#4C5460"),
    skull = ramp("#8894A1", "#606A77", "#4C5460"),
    joint = ramp("#A8B2BE", "#56606C"),
    eye = hex("#14161C"),
    out = hex("#2C3039"),
    deep = hex("#252931"),
    wraps = {},
  },
  wraith = {
    rod = WRAITH.frame.rod, skull = WRAITH.frame.skull, joint = WRAITH.frame.joint, eye = WRAITH.frame.eye, out = WRAITH.frame.out, deep = WRAITH.frame.deep,
    wraps = { { 6, 3 }, { 9, 3 }, { 7, 5 }, { 7, 6 }, { 5, 9 }, { 10, 5 }, { 13, 4 }, { 12, 10 }, { 12, 11 }, { 4, 11 } },
    wrap = WRAITH.INK[6],
  },
}

for _, size in ipairs({ { "medium", MEDIUM_FRAME }, { "large", LARGE_FRAME } }) do
  for _, form in ipairs({ "flesh", "earth", "metal", "wraith" }) do
    local L = FRAME_LOOKS[form]
    frameItem({
      pattern = size[2], rod = L.rod, skull = L.skull, joint = L.joint, eye = L.eye, out = L.out, deep = L.deep,
      wrap = function(img, solid)
        for _, p in ipairs(L.wraps) do
          if solid(p[1], p[2]) then img:drawPixel(p[1], p[2], L.wrap) end
        end
      end,
    }, "item/" .. size[1] .. "_" .. form .. "_frame.png")
  end
end

-- Knitted flesh: three strips of rotten flesh laid together and bound round twice with pale string
do
  local ROT = ramp("#3A1C1C", "#5A2C28", "#7A4234", "#8E5C40", "#A27450")
  local STRING = ramp("#6E6A60", "#8E897E", "#B4AEA2", "#D2CCC0", "#E8E4DA")
  local img = sdfItem({
    { sd = function(x, y) return sdCapsule(x, y, 3.0, 11.0, 12.4, 4.2, 1.7) end, mat = "rot" },
    { sd = function(x, y) return sdCapsule(x, y, 3.8, 13.0, 13.2, 6.0, 1.4) end, mat = "rot" },
    { sd = function(x, y) return sdCapsule(x, y, 2.6, 8.6, 11.0, 2.6, 1.2) end, mat = "rot" },
    { sd = function(x, y) return sdCapsule(x, y, 5.6, 5.6, 8.4, 10.6, 0.55) end, mat = "string" },
    { sd = function(x, y) return sdCapsule(x, y, 8.8, 3.6, 11.6, 8.4, 0.55) end, mat = "string" },
  }, { rot = ROT, string = STRING }, hex("#141810"), hex("#0A0C08"), function(img)
    img:drawPixel(4, 10, hex("#5E6A48"))
    img:drawPixel(10, 7, hex("#5E6A48"))
  end)
  save(img, "item/knitted_flesh.png")
end

-- Kneaded earth: a worked lump of clay and silt, folded over on itself, flecked with gravel
do
  local LUMP = ramp("#2C231B", "#41352A", "#5A4A3A", "#74604A", "#8A745A")
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 7.4, 9.0, 4.8) end, mat = "lump" },
    { sd = function(x, y) return sdCircle(x, y, 10.6, 7.2, 3.0) end, mat = "lump" },
    { sd = function(x, y) return sdCircle(x, y, 5.0, 6.4, 2.6) end, mat = "lump" },
  }, { lump = LUMP }, hex("#140F0B"), hex("#0A0705"), function(img, solid)
    for _, p in ipairs({ { 6, 9 }, { 9, 11 }, { 11, 6 }, { 4, 7 }, { 8, 6 } }) do
      if solid(p[1], p[2]) then img:drawPixel(p[1], p[2], PEBBLE[4]) end
    end
    -- The fold, a dark crease across the lump
    for _, p in ipairs({ { 5, 10 }, { 6, 11 }, { 7, 11 }, { 8, 12 } }) do img:drawPixel(p[1], p[2], LUMP[1]) end
  end)
  save(img, "item/kneaded_earth.png")
end

-- Hooked dactyl: a crab's leg tip in dark shell, two segments bent at a joint, ending in a curled hook
do
  local SHELL = ramp("#140E24", "#21173A", "#30224D", "#463466", "#6A5489")
  local img = sdfItem({
    { sd = function(x, y) return sdCapsule(x, y, 3.0, 13.0, 7.6, 7.8, 1.5, 1.1) end, mat = "shell" },
    { sd = function(x, y) return sdCapsule(x, y, 7.6, 7.8, 11.6, 4.0, 1.1, 0.7) end, mat = "shell" },
    { sd = function(x, y) return sdCapsule(x, y, 11.6, 4.0, 13.4, 3.4, 0.7, 0.5) end, mat = "shell" },
    { sd = function(x, y) return sdCapsule(x, y, 13.4, 3.4, 13.8, 5.4, 0.5, 0.3) end, mat = "shell" },
    { sd = function(x, y) return sdCircle(x, y, 7.6, 7.8, 1.5) end, mat = "shell" },
  }, { shell = SHELL }, hex("#06030B"), hex("#000001"), function(img)
    img:drawPixel(6, 8, hex("#796099"))
    img:drawPixel(10, 4, hex("#796099"))
    img:drawPixel(3, 13, hex("#5E2A33"))
  end)
  save(img, "item/hooked_dactyl.png")
end

-- Fanned cirrus: a barnacle's feathery feeding legs, curled rays fanning from a shell-plated base
do
  local RAY = ramp("#4A4038", "#6E6050", "#968470", "#B8A68C", "#D8C8AC")
  local PLATE = ramp("#2A2A30", "#3E3E46", "#55555E", "#6E6E78", "#8A8A94")
  local shapes = { { sd = function(x, y) return sdCircle(x, y, 4.0, 12.2, 2.6) end, mat = "plate" } }
  for i = 0, 4 do
    local a = math.rad(-95 + i * 22)
    local ex, ey = 4.0 + math.cos(a) * 10.0, 12.2 + math.sin(a) * 10.0
    shapes[#shapes + 1] = { sd = function(x, y) return sdCapsule(x, y, 4.0, 12.2, ex, ey, 0.75, 0.4) end, mat = "ray" }
  end
  local img = sdfItem(shapes, { ray = RAY, plate = PLATE }, hex("#141210"), hex("#0A0908"), function(img, solid)
    -- Fine bristles along the rays
    for y = 0, 15 do
      for x = 0, 15 do
        if solid(x, y) and not solid(x + 1, y - 1) and hash(x, y, 611) < 0.4 and y < 11 then img:drawPixel(x, y, RAY[5]) end
      end
    end
  end)
  save(img, "item/fanned_cirrus.png")
end

-- Flitting membrane: a torn wing of thin wine membrane stretched between three finger bones
do
  local SKIN = ramp("#2A1218", "#3E1C24", "#5E2A33", "#7A3E46", "#9A5A62")
  local BONE = ramp("#4A4238", "#6E6454", "#8E8470", "#A89C84", "#C0B498")
  local shapes = {}
  -- The membrane, as a fan of overlapping discs between the fingers
  for _, d in ipairs({ { 6.0, 9.0, 3.6 }, { 9.0, 8.4, 3.4 }, { 11.4, 9.6, 2.8 }, { 7.6, 11.6, 2.6 }, { 10.2, 11.4, 2.4 }, { 4.6, 6.6, 2.4 } }) do
    shapes[#shapes + 1] = { sd = function(x, y) return sdCircle(x, y, d[1], d[2], d[3]) end, mat = "skin" }
  end
  for _, f in ipairs({ { 3.0, 4.0, 13.6, 8.4 }, { 3.0, 4.0, 11.4, 13.4 }, { 3.0, 4.0, 6.6, 13.8 } }) do
    shapes[#shapes + 1] = { sd = function(x, y) return sdCapsule(x, y, f[1], f[2], f[3], f[4], 0.6, 0.4) end, mat = "bone" }
  end
  shapes[#shapes + 1] = { sd = function(x, y) return sdCircle(x, y, 3.0, 4.0, 1.4) end, mat = "bone" }
  local img = sdfItem(shapes, { skin = SKIN, bone = BONE }, hex("#140810"), hex("#0A0408"), function(img, solid)
    -- A tear along its trailing edge
    for _, p in ipairs({ { 12, 12 }, { 13, 11 }, { 9, 14 } }) do img:drawPixel(p[1], p[2], CLEAR) end
  end)
  save(img, "item/flitting_membrane.png")
end

-- Wraith withers: a slab of smoky wraith hide drawn over a ridge of pale vertebrae, wisps trailing off its edges
do
  local HIDE = ramp("#151220", "#221C30", "#302842", "#433856", "#5A4C70")
  local KNOB = ramp("#5E5644", "#7E7456", "#A49A78", "#C2B892", "#D8CEA8")
  local shapes = {
    { sd = function(x, y) return sdCapsule(x, y, 3.4, 9.6, 12.6, 7.4, 3.2, 2.6) end, mat = "hide" },
  }
  for i = 0, 3 do
    local cx, cy = 4.6 + i * 2.5, 7.0 - i * 0.55
    shapes[#shapes + 1] = { sd = function(x, y) return sdCircle(x, y, cx, cy, 1.1) end, mat = "knob" }
  end
  local img = sdfItem(shapes, { hide = HIDE, knob = KNOB }, hex("#08060E"), hex("#030206"), function(img, solid)
    -- Wisps trailing from its lower edge
    for _, p in ipairs({ { 4, 13 }, { 5, 14 }, { 8, 13 }, { 9, 14 }, { 12, 11 }, { 13, 12 } }) do img:drawPixel(p[1], p[2], HIDE[4]) end
  end)
  save(img, "item/wraith_withers.png")
end

-- Tooth and Talon's and Watchful Flesh's reagents

-- Knurled horn: a curved horn rising from a cut root at the lower left, ringed with knurls across its length
do
  local HORNR = ramp("#4A3A2C", "#6E5A44", "#957E60", "#BBA27E", "#D8C49E")
  local CUT = ramp("#3E1C24", "#5E2A33", "#7A3E46", "#A86A72", "#C88A90")
  local path = { { 4.6, 13.4, 2.4 }, { 5.2, 10.0, 2.1 }, { 6.8, 6.8, 1.7 }, { 9.2, 4.2, 1.3 }, { 11.8, 2.8, 0.9 }, { 13.4, 3.6, 0.35 } }
  local shapes = { { sd = function(x, y) return sdCircle(x, y, 4.4, 14.0, 1.6) end, mat = "cut" } }
  for i = 1, #path - 1 do
    local a, b = path[i], path[i + 1]
    shapes[#shapes + 1] = { sd = function(x, y) return sdCapsule(x, y, a[1], a[2], b[1], b[2], a[3], b[3]) end, mat = "horn" }
  end
  -- How far along the horn a pixel lies, from its nearest segment, so the knurls run across it wherever it bends
  local function along(px, py)
    local best, at, walked = math.huge, 0, 0
    for i = 1, #path - 1 do
      local a, b = path[i], path[i + 1]
      local bx, by = b[1] - a[1], b[2] - a[2]
      local len = math.sqrt(bx * bx + by * by)
      local h = clamp(((px - a[1]) * bx + (py - a[2]) * by) / (len * len), 0, 1)
      local dx, dy = px - a[1] - bx * h, py - a[2] - by * h
      local d = dx * dx + dy * dy
      if d < best then best, at = d, walked + h * len end
      walked = walked + len
    end
    return at
  end
  local img = sdfItem(shapes, { horn = HORNR, cut = CUT }, hex("#1C140E"), hex("#100A06"), function(img, solid)
    for y = 0, 15 do
      for x = 0, 15 do
        if solid(x, y) and y < 13 and along(x + 0.5, y + 0.5) % 2.2 < 0.7 then img:drawPixel(x, y, HORNR[2]) end
      end
    end
  end)
  save(img, "item/knurled_horn.png")
end

-- Barbed elytron: a beetle's wing case of dark oily chitin, a sheen down its length, barbed quills along its outer edge
do
  local CHITIN = ramp("#10141A", "#1C2430", "#2A3646", "#3E4E62", "#5E7088")
  local QUILL = ramp("#6E6250", "#8E8068", "#A89A78", "#C2B48C", "#D8CCA4")
  local shapes = {
    { sd = function(x, y) return sdCapsule(x, y, 5.6, 3.6, 7.4, 11.6, 2.4, 2.0) end, mat = "chitin" },
    { sd = function(x, y) return sdCircle(x, y, 7.6, 12.6, 1.6) end, mat = "chitin" },
  }
  for _, b in ipairs({ { 8.0, 4.4, 11.2, 2.6 }, { 8.8, 7.0, 12.4, 5.8 }, { 9.4, 9.6, 13.0, 9.4 }, { 9.0, 12.0, 12.2, 13.2 } }) do
    shapes[#shapes + 1] = { sd = function(x, y) return sdCapsule(x, y, b[1], b[2], b[3], b[4], 0.75, 0.2) end, mat = "quill" }
  end
  local img = sdfItem(shapes, { chitin = CHITIN, quill = QUILL }, hex("#06080C"), hex("#020305"), function(img)
    for _, p in ipairs({ { 5, 3 }, { 5, 4 }, { 5, 5 }, { 6, 6 }, { 6, 7 } }) do img:drawPixel(p[1], p[2], hex("#7E92A8")) end
    img:drawPixel(6, 8, hex("#4E6A5E"))
    img:drawPixel(7, 10, hex("#4E6A5E"))
  end)
  save(img, "item/barbed_elytron.png")
end

-- Acrid gland: a swollen yellow-green gland under dark veins, cut from its stalk above, a bead of acid hanging under it
do
  local GLAND = ramp("#52521C", "#82882C", "#9CA436", "#CAD25E", "#E0E68A")
  local CUT = ramp("#3E1C24", "#5E2A33", "#7A3E46", "#A86A72", "#C88A90")
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 7.6, 8.8, 4.4) end, mat = "gland" },
    { sd = function(x, y) return sdCircle(x, y, 10.4, 7.2, 2.6) end, mat = "gland" },
    { sd = function(x, y) return sdCapsule(x, y, 6.4, 4.6, 5.2, 2.4, 1.2, 1.0) end, mat = "cut" },
    { sd = function(x, y) return sdCircle(x, y, 8.6, 14.0, 0.9) end, mat = "gland" },
  }, { gland = GLAND, cut = CUT }, hex("#1A1A08"), hex("#0E0E04"), function(img)
    for _, p in ipairs({ { 5, 8 }, { 6, 9 }, { 6, 10 }, { 7, 11 }, { 9, 9 }, { 10, 10 }, { 11, 9 } }) do img:drawPixel(p[1], p[2], hex("#5E2A33")) end
    img:drawPixel(8, 13, hex("#CAD25E"))
    img:drawPixel(9, 6, hex("#F2F4C0"))
  end)
  save(img, "item/acrid_gland.png")
end

-- Unlidded eye: a bare eyeball looking up and left, veined at its rim, its optic nerve trailing to the lower right
do
  local SCLERA = ramp("#6E6058", "#9C8C80", "#C4B6A8", "#DED2C4", "#F0E8DC")
  local NERVE = ramp("#3E1C24", "#5E2A33", "#7A3E46", "#A86A72", "#C88A90")
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 7.2, 7.2, 4.6) end, mat = "sclera" },
    { sd = function(x, y) return sdCapsule(x, y, 10.6, 10.6, 13.6, 13.4, 1.3, 0.7) end, mat = "nerve" },
  }, { sclera = SCLERA, nerve = NERVE }, hex("#1E1414"), hex("#120A0A"), function(img)
    for y = 4, 8 do
      for x = 4, 8 do
        local d = (x - 5.9) ^ 2 + (y - 5.9) ^ 2
        if d < 1.2 then img:drawPixel(x, y, hex("#140608"))
        elseif d < 3.4 then img:drawPixel(x, y, (x + y) % 2 == 0 and hex("#B83030") or hex("#8A2228")) end
      end
    end
    img:drawPixel(5, 5, hex("#FFF6EC"))
    for _, p in ipairs({ { 10, 5 }, { 11, 6 }, { 10, 10 }, { 9, 11 }, { 3, 9 } }) do img:drawPixel(p[1], p[2], hex("#A85058")) end
  end)
  save(img, "item/unlidded_eye.png")
end

-- Whorled cochlea: a pale coiled shell of bone, its groove winding in to the middle, the canal leaving it at the lower left
do
  local COCHLEA = ramp("#4E3E3C", "#7A6260", "#A08886", "#C4AEAA", "#E0D0CA")
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 8.6, 7.4, 5.3) end, mat = "bone" },
    { sd = function(x, y) return sdCapsule(x, y, 5.2, 11.2, 3.8, 12.8, 1.4, 1.1) end, mat = "bone" },
  }, { bone = COCHLEA }, hex("#1E1616"), hex("#120C0C"), function(img, solid)
    for t = 0, 120 do
      local a = t * 0.09
      local r = 4.6 - a * 0.42
      if r < 0.6 then break end
      local x, y = math.floor(8.6 + math.cos(a) * r), math.floor(7.4 + math.sin(a) * r)
      if solid(x, y) then
        img:drawPixel(x, y, COCHLEA[1])
        if solid(x - 1, y - 1) then img:drawPixel(x - 1, y - 1, COCHLEA[4]) end
      end
    end
    img:drawPixel(3, 13, hex("#2A1C1C"))
    img:drawPixel(4, 12, hex("#2A1C1C"))
  end)
  save(img, "item/whorled_cochlea.png")
end

-- Tarnished scute: a six-sided plate of shell gone to dull bronze, ringed with growth lines, verdigris crusted in its hollows
do
  local SCUTE = ramp("#2A1E12", "#4A3620", "#6E5232", "#94744A", "#B89868")
  local function hexagon(x, y)
    local px, py, d = x - 8, y - 8, -math.huge
    for k = 0, 5 do
      local a = k * math.pi / 3 + math.pi / 6
      d = math.max(d, px * math.cos(a) + py * math.sin(a) * 1.08 - 5.6)
    end
    return d
  end
  local img = sdfItem({ { sd = hexagon, mat = "scute" } }, { scute = SCUTE }, hex("#140E08"), hex("#0A0704"), function(img, solid)
    for y = 0, 15 do
      for x = 0, 15 do
        if solid(x, y) then
          local d = -hexagon(x + 0.5, y + 0.5)
          if math.abs(d - 1.8) < 0.5 or math.abs(d - 3.6) < 0.5 then img:drawPixel(x, y, SCUTE[1]) end
          if fbm(x, y, 16, 16, 791, 8) > 0.45 and math.abs(d - 2.7) > 0.4 then img:drawPixel(x, y, VERDIGRIS[hash(x, y, 792) < 0.4 and 3 or 2]) end
        end
      end
    end
    img:drawPixel(6, 4, hex("#D4B888"))
  end)
  save(img, "item/tarnished_scute.png")
end

-- Bellowing larynx: a knot of pale cartilage, its glottis a dark slit, a red sac of throat membrane swelling off it and the windpipe leaving it
-- at the lower left, ringed
do
  local CARTILAGE = ramp("#4A2E30", "#7A5052", "#A6787A", "#C8A0A0", "#E4C8C4")
  local SAC = ramp("#3A0E14", "#5C1A22", "#7E2A30", "#A04048", "#C0606A")
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 8.2, 8.0, 3.6) end, mat = "cartilage" },
    { sd = function(x, y) return sdCircle(x, y, 11.0, 4.8, 3.6) end, mat = "sac" },
    { sd = function(x, y) return sdCapsule(x, y, 7.6, 9.6, 3.9, 13.6, 2.0, 1.6) end, mat = "cartilage" },
  }, { cartilage = CARTILAGE, sac = SAC }, hex("#1E1012"), hex("#12080A"), function(img, solid)
    -- The windpipe's rings across it
    for _, p in ipairs({ { 6, 11 }, { 7, 10 }, { 5, 12 }, { 4, 13 } }) do
      if solid(p[1], p[2]) and solid(p[1] - 1, p[2] - 1) then img:drawPixel(p[1] - 1, p[2] - 1, CARTILAGE[2]) end
    end
    for _, p in ipairs({ { 6, 12 }, { 4, 14 } }) do if solid(p[1], p[2]) then img:drawPixel(p[1], p[2], CARTILAGE[2]) end end
    -- The glottis, and veins across the sac
    for _, p in ipairs({ { 7, 8 }, { 8, 9 }, { 8, 10 } }) do img:drawPixel(p[1], p[2], hex("#2A1418")) end
    for _, p in ipairs({ { 10, 3 }, { 11, 4 }, { 12, 5 }, { 11, 6 }, { 13, 4 } }) do if solid(p[1], p[2]) then img:drawPixel(p[1], p[2], SAC[2]) end end
    img:drawPixel(10, 2, hex("#D8848C"))
    img:drawPixel(6, 6, CARTILAGE[5])
  end)
  save(img, "item/bellowing_larynx.png")
end

-- The spit in flight: a gob of acid lit at its core, froth on it and a few flat steps of haze around, a texel to a world pixel
do
  local img = item()
  for y = 0, 15 do
    for x = 0, 15 do
      local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
      local c
      if d < 2.4 then
        c = (x + y) % 2 == 0 and hex("#E4EC7A") or hex("#CAD452")
      elseif d < 3.6 then
        c = hex("#A2B634")
      elseif d < 6.0 then
        c = pc.rgba(0x7A, 0x8E, 0x22, ({ 140, 70, 24 })[math.floor((d - 3.6) / 0.8) + 1])
      end
      if c then img:drawPixel(x, y, c) end
    end
  end
  img:drawPixel(6, 6, hex("#FAFCD8"))
  img:drawPixel(7, 6, hex("#F0F4B0"))
  img:drawPixel(9, 9, hex("#8EA42C"))
  img:drawPixel(8, 5, hex("#F0F4B0"))
  save(img, "entity/acid_gob.png")
end

-- Block of knitted flesh: strips of flesh laid in courses, each bound across with string at staggered places, so stacked blocks read as one bale
do
  local ROT = ramp("#2A1416", "#3A1C1C", "#4A2420", "#5A2C28", "#6A362E", "#7A4234", "#8E5C40", "#9A6848", "#A27450")
  local STRING = ramp("#6E6A60", "#8E897E", "#B4AEA2", "#D2CCC0")
  local s = surface(16, 16)
  ground(s, 5, 0.9, 621, 8, 0.35)
  for y = 0, 15 do
    local row = y % 4
    for x = 0, 15 do
      if row == 0 then s.add(x, y, 2) elseif row == 3 then s.add(x, y, -2) end
    end
  end
  for course = 0, 3 do
    local x = (course * 7 + 3) % 16
    for y = course * 4, course * 4 + 3 do
      s.paint(x, y, STRING[(y % 4 == 0) and 4 or 3])
      s.paint((x + 1) % 16, y, STRING[2])
    end
  end
  local P = rng(622)
  -- Green rot in its folds here and there
  for _ = 1, 7 do s.paint(P.int(0, 15), P.int(0, 15), hex("#4E5A3C")) end
  local img = block()
  s.blit(img, 0, 0, ROT)
  save(img, "block/knitted_flesh_block.png")
end

-- Block of kneaded earth: clay and silt worked into each other in swirls, gravel pressed through it
do
  local s = surface(16, 16)
  ground(s, 6, 1.1, 631, 8, 0.35)
  for y = 0, 15 do
    for x = 0, 15 do
      local swirl = math.sin((x + fbm(x, y, 16, 16, 632, 8) * 3) * 0.8 + y * 0.4)
      if swirl > 0.7 then s.add(x, y, 2) elseif swirl < -0.75 then s.add(x, y, -1) end
    end
  end
  local P = rng(633)
  for _ = 1, 9 do
    local x, y = P.int(0, 15), P.int(0, 15)
    s.paint(x, y, PEBBLE[P.int(3, 5)])
  end
  local img = block()
  s.blit(img, 0, 0, CLAY)
  save(img, "block/kneaded_earth_block.png")
end

---------------------------------------------------------------------------------------------------------------------------------------
-- The bottled bloods, their clots and the font's surface
---------------------------------------------------------------------------------------------------------------------------------------

-- The bottles: Stillwater's flask, its water swapped for blood
do
  local src = app.open(res .. "/item/stillwater.png")
  local base = Image(16, 16, ColorMode.RGB)
  base:drawSprite(src, 1)
  src:close()
  local function bottle(map, rel)
    local img = base:clone()
    for y = 0, 15 do
      for x = 0, 15 do
        local c = img:getPixel(x, y)
        local to = map[string.format("#%02X%02X%02X", pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c))]
        if pc.rgbaA(c) > 0 and to then img:drawPixel(x, y, hex(to)) end
      end
    end
    save(img, rel)
  end
  -- Water: #7FB8FF body, #3A6FA8 shade, #2B537E bottom, #E8F4FF and #FFFFFF its glints
  bottle({ ["#7FB8FF"] = "#5E0E1E", ["#3A6FA8"] = "#420816", ["#2B537E"] = "#28040C", ["#E8F4FF"] = "#9A3444", ["#FFFFFF"] = "#C8707A" },
      "item/quickened_blood.png")
  bottle({ ["#7FB8FF"] = "#D2A232", ["#3A6FA8"] = "#A07420", ["#2B537E"] = "#6E4C12", ["#E8F4FF"] = "#F6DE8A", ["#FFFFFF"] = "#FFF6D2" },
      "item/ichor.png")
end

-- The clots: a lumpy knot of thickened blood. The void's is near black with violet light caught in it, the gilded one hardened gold with dark wine
-- showing through its cracks
local function clot(mats, o, deep, extra, rel)
  local img = sdfItem({
    { sd = function(x, y) return sdCircle(x, y, 7.6, 9.0, 4.0) end, mat = "clot" },
    { sd = function(x, y) return sdCircle(x, y, 4.4, 10.8, 2.6) end, mat = "clot" },
    { sd = function(x, y) return sdCircle(x, y, 10.8, 6.2, 2.5) end, mat = "clot" },
    { sd = function(x, y) return sdCircle(x, y, 9.6, 12.2, 2.3) end, mat = "clot" },
    { sd = function(x, y) return sdCircle(x, y, 6.0, 5.4, 1.6) end, mat = "clot" },
  }, mats, o, deep, extra)
  save(img, rel)
end

clot({ clot = ramp("#14060C", "#240A14", "#36101E", "#4E1A2C", "#6A2A3C") }, hex("#0A0306"), hex("#000000"), function(img)
  img:drawPixel(6, 8, hex("#5B22A8"))
  img:drawPixel(7, 7, hex("#8A3DF0"))
  img:drawPixel(10, 5, hex("#5B22A8"))
  img:drawPixel(5, 11, hex("#3A1A6E"))
  img:drawPixel(9, 11, hex("#3A1A6E"))
end, "item/void_clot.png")

clot({ clot = ramp("#5A3A0E", "#7E5614", "#A8761E", "#CC9A2E", "#EEC85A") }, hex("#2A1A06"), hex("#140C02"), function(img)
  for _, p in ipairs({ { 6, 9 }, { 7, 10 }, { 8, 10 }, { 9, 9 }, { 10, 7 }, { 5, 11 }, { 9, 12 } }) do
    img:drawPixel(p[1], p[2], hex("#3E1220"))
  end
  img:drawPixel(6, 6, hex("#FFF2C0"))
  img:drawPixel(10, 5, hex("#FFF2C0"))
end, "item/gilded_clot.png")

-- The font's surface: slow swirls of standing blood, a few glints on it. Ichor's model lights it.
local function fontSurface(r, glint, salt, rel)
  local img = block()
  for y = 0, 15 do
    for x = 0, 15 do
      local v = 3 + fbm(x + y * 0.5, y, 16, 16, salt, 8) * 1.2 + (bayer(x, y) - 0.5) * 0.8
      local i = math.floor(v + 0.5)
      if hash(x, y, salt + 3) < 0.15 then i = i + 1 end
      img:drawPixel(x, y, r[clamp(i, 1, #r)])
    end
  end
  for _, p in ipairs({ { 5, 5 }, { 6, 5 }, { 9, 8 }, { 7, 10 }, { 10, 6 } }) do
    if hash(p[1], p[2], salt + 5) < 0.8 then img:drawPixel(p[1], p[2], glint) end
  end
  save(img, rel)
end

fontSurface(ramp("#22040C", "#320814", "#440C1C", "#581424", "#6E1E2E"), hex("#9A3A48"), 621, "block/font_quickened.png")
fontSurface(ramp("#8A6016", "#A87A22", "#C4942E", "#DAAE40", "#ECC85A"), hex("#FFF2C0"), 631, "block/font_ichor.png")

-- The hymn's breath out of a pipe's mouth, four frames from a tight puff to thin wisps, a texel to a world pixel on a half-block quad; never smoke's
-- grey column, so pale and gone in a breath. Flat alpha steps only.
do
  local CORE, EDGE = pc.rgba(236, 230, 226, 0), pc.rgba(206, 200, 200, 0)
  local frames = { { r = 1.3, core = 190, edge = 110, holes = 0 }, { r = 2.3, core = 160, edge = 90, holes = 0.12 },
                   { r = 3.0, core = 115, edge = 70, holes = 0.3 }, { r = 3.6, core = 70, edge = 45, holes = 0.55 } }
  for f, fr in ipairs(frames) do
    local img = Image(8, 8, ColorMode.RGB)
    img:clear(CLEAR)
    for y = 0, 7 do
      for x = 0, 7 do
        local d = math.sqrt(((x - 3.5) * 0.9) ^ 2 + ((y - 3.5) * 1.1) ^ 2) + (hash(x, y, 900 + f) - 0.5) * (0.2 + 0.15 * f)
        if d <= fr.r and hash(x, y, 910 + f) >= fr.holes then
          local core = d <= fr.r - 1
          local c = core and CORE or EDGE
          img:drawPixel(x, y, pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), core and fr.core or fr.edge))
        end
      end
    end
    save(img, "particle/organ_breath_" .. (f - 1) .. ".png")
  end

  local glint = Image(4, 4, ColorMode.RGB)
  glint:clear(CLEAR)
  for _, p in ipairs({ { 1, 1, "#B0303A" }, { 2, 1, "#8A1E28" }, { 1, 2, "#8A1E28" }, { 2, 2, "#5E1018" } }) do
    glint:drawPixel(p[1], p[2], hex(p[3]))
  end
  save(glint, "particle/organ_glint.png")

  -- A ring shivering out across the font's blood, a pixel wide, from the middle to the basin's edge; its far half fainter
  for f, r in ipairs({ 1.5, 2.3, 3.0, 3.7 }) do
    local img = Image(8, 8, ColorMode.RGB)
    img:clear(CLEAR)
    for y = 0, 7 do
      for x = 0, 7 do
        local d = math.sqrt((x - 3.5) ^ 2 + (y - 3.5) ^ 2)
        if d >= r - 0.5 and d < r + 0.5 then
          img:drawPixel(x, y, pc.rgba(240, 214, 204, (y < 4) and 150 or 100))
        end
      end
    end
    save(img, "particle/font_ripple_" .. (f - 1) .. ".png")
  end
end
