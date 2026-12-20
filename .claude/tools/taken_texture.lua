-- Draws the Taken: the same pale hood, mantle and tattered tabard over the gear of the world each was taken from, one texture per origin, and its spawn egg;
-- and in each origin's free corner the bare head and wrist cord of its captives, who wear the same gear under no hood, with their spawn egg.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/taken/<origin>.png for every TakenOrigin, entity/shores/herald.png, entity/shores/standard.png, standard_glow.png and standard_snuffed.png, and
-- item/taken_spawn_egg.png, item/captive_spawn_egg.png, item/herald_spawn_egg.png and item/standard_spawn_egg.png. Each box of TakenModel is painted
-- where its texOffs unwraps it:
-- top and bottom side by side, then right, front, left and back in a row. Only the tabard, a flat plate, may hold clear texels.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 128, 64

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

-- The pilgrims' cloth: pale, ash-grey linen gone yellow at its folds
local CLOTH = hex("B4AE9E")
local CLOTH_DARK = hex("8A8476")
local SHADOW = hex("0C0A0D")
local SHADOW_RIM = hex("1E1A20")
local SKIN = hex("6E6C68")
local BLOOD = hex("1A0E10")
-- A captive's skin, pallid but not yet the Taken's grey, its hair one of a few, and the cord round its wrists
local PALLID = hex("8E857A")
local HAIRS = { hex("3A2A20"), hex("1E1A1C"), hex("7A766E"), hex("5A3020"), hex("8A7A5A") }
local CORD = hex("4A3C2E")
-- A carrier's burden: a crate's dark boards and the sooted iron binding them, and a sack's hessian
local CRATE = hex("4E3E2E")
local IRON = hex("2A2826")
local HESSIAN = hex("857A66")
-- The shielding rune: a green cut into the cloth, and the light it gives
local RUNE = hex("3E9C7A")
local RUNE_LIGHT = hex("8AF0BC")
-- The same rune snuffed by a Covenant Banner: gone to ash in the cloth, unlit
local RUNE_ASH = hex("6A665E")
-- The rune on a banner's 9-wide cloth, by row from its top: an eye over a stave forking at its foot
local BANNER_RUNE = {
  [3] = "....#....", [4] = "...#.#...", [5] = "..#...#..", [6] = "...#.#...", [7] = "....#....", [8] = "....#....",
  [9] = ".#..#..#.", [10] = "..#.#.#..", [11] = "...###...", [12] = "....#....", [13] = "....#....",
}

-- Sin metals, as their sins' colours run darker on a blade
local ARROGANT = hex("A9B6C8")
local SEETHING = hex("B8503C")
local RAVENOUS = hex("C9A040")
local LISTLESS = hex("7E7F98")
local COVETOUS = hex("B87048")

-- What each world's people wore: a body, its dark, sleeves, bracers, legs, boots, a trim, then the weapon's metal and haft, and how the stuff is worked
local ORIGINS = {
  { id = "overworld", body = hex("6E4E34"), dark = hex("4E3624"), sleeve = hex("5A6A7A"), bracer = hex("7A5A3C"), legs = hex("4A4E5A"), boots = hex("3E2C1E"),
    trim = hex("9A9A9A"), metal = hex("A8A8AC"), haft = hex("7A5A3A"), work = "leather" },
  { id = "daedalus", body = hex("6A707C"), dark = hex("444852"), sleeve = hex("5A606A"), bracer = hex("7E8492"), legs = hex("4C5058"), boots = hex("363A42"),
    trim = hex("3E9C8E"), metal = hex("BEC4CE"), haft = hex("4A4E58"), work = "plate" },
  { id = "cathedral", body = hex("5E4A78"), dark = hex("3E3052"), sleeve = hex("7A7680"), bracer = hex("8E8A92"), legs = hex("4A3C5E"), boots = hex("2E2836"),
    trim = hex("C8B070"), metal = ARROGANT, haft = hex("3A3040"), work = "robe" },
  { id = "foundry", body = hex("4A403A"), dark = hex("2E2824"), sleeve = hex("5A4E44"), bracer = hex("8A4A2C"), legs = hex("3A322E"), boots = hex("262020"),
    trim = hex("D07A3A"), metal = SEETHING, haft = hex("3A3230"), work = "soot" },
  { id = "palace", body = hex("8A2A34"), dark = hex("5C1A22"), sleeve = hex("9A3640"), bracer = hex("C09A4A"), legs = hex("3A2A2E"), boots = hex("2A1E20"),
    trim = hex("D8B458"), metal = RAVENOUS, haft = hex("4A2A22"), work = "velvet" },
  { id = "temple", body = hex("3E3050"), dark = hex("261E34"), sleeve = hex("4A3C5E"), bracer = hex("5A4A72"), legs = hex("2E2440"), boots = hex("1E1828"),
    trim = hex("8A6AC8"), metal = LISTLESS, haft = hex("2A2234"), work = "stone" },
  { id = "forest", body = hex("5C4630"), dark = hex("3C2C1E"), sleeve = hex("4E6034"), bracer = hex("6A5236"), legs = hex("44382A"), boots = hex("2E2418"),
    trim = hex("6E8E44"), metal = COVETOUS, haft = hex("5A4228"), work = "bark" },
  { id = "mycosis", body = hex("8E6A70"), dark = hex("62464C"), sleeve = hex("7A5E62"), bracer = hex("A88A7A"), legs = hex("5A4448"), boots = hex("3A2C30"),
    trim = hex("D8C8A8"), metal = SEETHING, haft = hex("4E3A36"), work = "fungus" },
  { id = "depths", body = hex("3E5A62"), dark = hex("263C44"), sleeve = hex("9A9282"), bracer = hex("B8AE96"), legs = hex("2E4248"), boots = hex("1E2C32"),
    trim = hex("D8D0BC"), metal = LISTLESS, haft = hex("3A4448"), work = "shell" },
  { id = "rime", body = hex("8AAAC0"), dark = hex("5E7E96"), sleeve = hex("A8C4D6"), bracer = hex("C8E0EC"), legs = hex("5A6E80"), boots = hex("3E4C5A"),
    trim = hex("EAF4FA"), metal = ARROGANT, haft = hex("4A5866"), work = "ice" },
  { id = "glassed", body = hex("A88A5A"), dark = hex("7A623E"), sleeve = hex("2A2630"), bracer = hex("3A3440"), legs = hex("8A7048"), boots = hex("4A3A26"),
    trim = hex("C8E0E8"), metal = RAVENOUS, haft = hex("5A4632"), work = "glass" },
  { id = "salt_pits", body = hex("7A6E5C"), dark = hex("564C3E"), sleeve = hex("8A7E6A"), bracer = hex("D8D2C4"), legs = hex("5E5446"), boots = hex("3E3830"),
    trim = hex("ECE8DE"), metal = COVETOUS, haft = hex("5E5040"), work = "salt" },
  { id = "geode", body = hex("6A4E8A"), dark = hex("46325E"), sleeve = hex("5A5060"), bracer = hex("9A72C8"), legs = hex("3E3446"), boots = hex("2A2230"),
    trim = hex("D8B8FA"), metal = SEETHING, haft = hex("3E3446"), work = "crystal" },
  { id = "theatre", body = hex("701E2A"), dark = hex("48121A"), sleeve = hex("1E1A1E"), bracer = hex("7A1E2A"), legs = hex("221E22"), boots = hex("161216"),
    trim = hex("D0A848"), metal = RAVENOUS, haft = hex("2A2226"), work = "velvet" },
  { id = "monastery", body = hex("B07830"), dark = hex("7E5420"), sleeve = hex("7A746A"), bracer = hex("8E8678"), legs = hex("5E5A52"), boots = hex("3E3A34"),
    trim = hex("D8C090"), metal = LISTLESS, haft = hex("5A4A36"), work = "wool" },
}

local function paint(origin)
  local img = Image(W, H, ColorMode.RGB)
  for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
  local function clear(x, y) img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end
  local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
  local seed0 = #origin.id * 131 + origin.id:byte(1) * 7

  -- Speckled: about two texels in five a shade up or down
  local function fill(x0, y0, w, h, c, seed, spread)
    spread = spread or 8
    for y = y0, y0 + h - 1 do
      for x = x0, x0 + w - 1 do
        local d = 0
        local r = hash(x, y, seed + seed0)
        if r < 0.2 then d = -spread elseif r > 0.8 then d = spread - 1 end
        put(x, y, shade(c, d))
      end
    end
  end

  -- A box's six faces in one colour, each upright face lit along its top row and darkened along its bottom one
  local function box(u, v, w, h, d, c, seed)
    fill(u + d, v, w, d, shade(c, 12), seed)
    fill(u + d + w, v, w, d, shade(c, -22), seed + 1)
    fill(u, v + d, d, h, shade(c, -8), seed + 2)
    fill(u + d, v + d, w, h, c, seed + 3)
    fill(u + d + w, v + d, d, h, shade(c, -8), seed + 4)
    fill(u + d + w + d, v + d, w, h, shade(c, -12), seed + 5)
    for x = u, u + 2 * (w + d) - 1 do
      put(x, v + d, shade(get(x, v + d), 10))
      put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -12))
    end
  end

  -- Rows of a box's upright faces, all the way round, from row0 to row1 of its height
  local function band(u, v, w, d, row0, row1, c, seed, spread)
    fill(u, v + d + row0, 2 * (w + d), row1 - row0 + 1, c, seed, spread)
    put(u, v + d + row0, shade(c, 10))
  end

  -- How each world's stuff is worked, laid over a band of the upright faces
  local function work(u, v, w, d, row0, row1, base, seed)
    local x0, x1 = u, u + 2 * (w + d) - 1
    local y0, y1 = v + d + row0, v + d + row1
    local kind = origin.work
    for y = y0, y1 do
      for x = x0, x1 do
        local r = hash(x, y, seed + seed0 + 17)
        local c = get(x, y)
        if kind == "plate" then
          if (y - y0) % 4 == 3 then c = shade(base, -30)
          elseif (y - y0) % 4 == 0 then c = shade(base, 16)
          elseif r < 0.05 then c = origin.trim end
        elseif kind == "leather" then
          if (x - x0) % 4 == 0 and (y - y0) % 2 == 0 then c = shade(base, -24) end
        elseif kind == "soot" then
          if r < 0.25 then c = mix(c, hex("141010"), 0.6) elseif r > 0.96 then c = origin.trim end
        elseif kind == "velvet" then
          if y == y0 or y == y1 then c = origin.trim elseif (x + y) % 2 == 0 then c = shade(c, -6) end
        elseif kind == "robe" then
          if (x - x0) % 3 == 1 then c = shade(c, -10) end
          if y == y1 then c = origin.trim end
        elseif kind == "stone" then
          if r < 0.12 then c = shade(base, -22) elseif r > 0.94 then c = origin.trim end
        elseif kind == "bark" then
          if (x - x0) % 3 == 0 then c = shade(base, -20) end
          if hash(x // 2, y // 2, seed + seed0) < 0.18 then c = mix(c, origin.trim, 0.7) end
        elseif kind == "fungus" then
          if hash(x // 2, y // 2, seed + seed0 + 5) < 0.14 then c = origin.trim elseif r < 0.12 then c = shade(base, -20) end
        elseif kind == "shell" then
          if hash(x // 2, y // 2, seed + seed0 + 9) < 0.2 then c = (r < 0.5) and origin.trim or shade(origin.bracer, -18) end
        elseif kind == "ice" then
          if (x + y) % 5 == 0 then c = mix(c, origin.trim, 0.6) elseif r < 0.1 then c = shade(base, -18) end
        elseif kind == "glass" then
          if (x - y) % 6 == 0 then c = mix(c, origin.trim, 0.5) end
        elseif kind == "salt" then
          if hash(x // 2, y, seed + seed0 + 3) < 0.22 then c = mix(c, origin.trim, 0.75) end
        elseif kind == "crystal" then
          if (x + 2 * y) % 7 == 0 then c = origin.trim elseif (x + 2 * y) % 7 == 1 then c = shade(origin.bracer, 18) end
        elseif kind == "wool" then
          if (y - y0) % 2 == 0 and (x - x0) % 2 == 0 then c = shade(c, -8) end
          if y == y0 then c = origin.trim end
        end
        put(x, y, c)
      end
    end
  end

  -- Hood: a deep cowl, its face a hollow of shadow coming to a point, the cloth's edge lit round it
  box(0, 0, 9, 9, 9, CLOTH, 1)
  for x = 0, 35 do
    for y = 9, 17 do
      if hash(x, y, 4) < 0.1 then put(x, y, shade(get(x, y), -14)) end
    end
  end
  local fx, fy = 9, 9
  for y = 1, 8 do
    local inset = (y == 1) and 3 or ((y == 2) and 2 or 1)
    for x = inset, 8 - inset do
      local deep = math.min(x - inset, 8 - inset - x, 8 - y)
      put(fx + x, fy + y, deep >= 1 and SHADOW or SHADOW_RIM)
    end
  end
  for y = 1, 8 do put(fx, fy + y, shade(CLOTH, 14)) put(fx + 8, fy + y, shade(CLOTH, 14)) end
  for x = 0, 8 do put(fx + x, fy, shade(CLOTH, 18)) end
  -- Its tail and crown point
  box(36, 0, 3, 5, 2, CLOTH, 2)
  box(46, 0, 2, 2, 3, CLOTH, 3)

  -- Body: the world's gear, mostly under the tabard but showing at the sides
  box(0, 18, 8, 12, 4, origin.body, 10)
  work(0, 18, 8, 4, 0, 11, origin.body, 11)
  -- a belt
  band(0, 18, 8, 4, 8, 8, shade(origin.dark, -10), 12, 4)

  -- Mantle: the hood's cloth over the shoulders, ragged at its hem
  local mantle = origin.mantle or CLOTH
  box(24, 18, 10, 4, 6, mantle, 20)
  for x = 24, 55 do
    if hash(x, 77, 21) < 0.45 then put(x, 27, origin.mantle and shade(mantle, -36) or CLOTH_DARK) end
  end

  -- Arms: a sleeve, a bracer, a grey hand
  box(24, 28, 3, 12, 3, origin.sleeve, 30)
  work(24, 28, 3, 3, 3, 5, origin.sleeve, 31)
  band(24, 28, 3, 3, 6, 8, origin.bracer, 32, 6)
  work(24, 28, 3, 3, 6, 8, origin.bracer, 33)
  band(24, 28, 3, 3, 9, 11, SKIN, 34, 6)
  fill(30, 28, 3, 3, shade(SKIN, -16), 35)
  for x = 24, 35 do put(x, 42, shade(SKIN, -18)) end

  -- Legs: trousers or greaves, then boots
  box(36, 28, 4, 12, 4, origin.legs, 40)
  work(36, 28, 4, 4, 0, 6, origin.legs, 41)
  band(36, 28, 4, 4, 7, 11, origin.boots, 42, 6)
  for x = 36, 51 do put(x, 32 + 7, shade(origin.boots, 14)) end

  -- Tabard: the pilgrims' cloth front and back, a dark band under the mantle, a faded mark down the front, the hem torn to holes
  local tabard = origin.tabard or CLOTH
  local tabardBand = origin.tabard and shade(origin.tabard, -14) or CLOTH_DARK
  for side = 0, 1 do
    local x0 = side * 6
    fill(x0, 34, 6, 17, side == 0 and tabard or shade(tabard, -8), 50 + side)
    for x = x0, x0 + 5 do put(x, 34, tabardBand) put(x, 35, shade(tabardBand, 10)) end
    for y = 36, 50 do
      if hash(x0, y, 52) < 0.5 then put(x0, y, shade(get(x0, y), -10)) end
      if hash(x0 + 5, y, 53) < 0.5 then put(x0 + 5, y, shade(get(x0 + 5, y), -10)) end
    end
  end
  if origin.herald then
    -- a herald's mark, front and back: a pale horn curling up from its bell, faded
    for side = 0, 1 do
      local x0 = side * 6
      local horn = { {1, 46}, {2, 46}, {2, 45}, {3, 45}, {3, 44}, {3, 43}, {4, 42}, {4, 41}, {3, 40}, {2, 39} }
      for _, p in ipairs(horn) do
        if hash(x0 + p[1], p[2], 57) > 0.12 then put(x0 + p[1], p[2], shade(CLOTH, -10)) end
      end
      put(x0 + 1, 47, shade(CLOTH, -24)) put(x0 + 2, 47, shade(CLOTH, -24))
    end
  elseif origin.standard then
    -- the banner's rune, small, front and back: an eye over a stave
    for side = 0, 1 do
      local x0 = side * 6
      for _, p in ipairs({ {2, 38}, {3, 38}, {1, 39}, {4, 39}, {2, 40}, {3, 40}, {2, 41}, {3, 41}, {2, 42}, {3, 42}, {1, 43}, {4, 43}, {2, 44}, {3, 44}, {2, 45}, {3, 45} }) do
        if hash(x0 + p[1], p[2], 58) > 0.08 then put(x0 + p[1], p[2], RUNE) end
      end
    end
  else
    -- the muster's mark: a stroke with two bars, worn
    for y = 38, 46 do if hash(2, y, 54) > 0.15 then put(2, y, shade(CLOTH_DARK, -24)) put(3, y, shade(CLOTH_DARK, -18)) end end
    for x = 1, 4 do put(x, 40, shade(CLOTH_DARK, -20)) put(x, 44, shade(CLOTH_DARK, -20)) end
    -- a run of black blood from the mark, on some
    if hash(seed0, 1, 55) < 0.5 then for y = 46, 49 do put(3, y, BLOOD) end end
  end
  for side = 0, 1 do
    local x0 = side * 6
    for x = x0, x0 + 5 do
      local torn = math.floor(hash(x, side, 56) * 4)
      for k = 0, torn - 1 do clear(x, 50 - k) end
      if torn == 0 then put(x, 50, CLOTH_DARK) end
    end
  end

  if origin.herald then
    -- The horn: bone gone yellow, banded dark where it was bound, its bell's mouth a hollow; each box of HeraldModel.horn where its texOffs unwraps it
    local bone = origin.horn
    box(64, 0, 1, 1, 3, shade(bone, -10), 90)
    box(64, 4, 2, 2, 7, bone, 91)
    for y = 11, 12 do for x = 64, 81 do put(x, y, shade(bone, -16)) end end
    for x = 64, 81 do if (x - 64) % 9 == 4 or (x - 64) % 9 == 5 then for y = 11, 12 do put(x, y, shade(bone, -44)) end end end
    box(84, 0, 3, 3, 4, shade(bone, 6), 92)
    for y = 4, 6 do put(84, y, shade(bone, -40)) put(91, y, shade(bone, -40)) end
    box(98, 0, 5, 5, 2, shade(bone, 12), 93)
    -- the mouth, its north face: a dark hollow ringed in bone
    for y = 3, 5 do for x = 101, 103 do put(x, y, SHADOW) end end
    put(102, 4, hex("000000"))
    app.fs.makeAllDirectories(out .. "/entity/shores")
    img:saveAs(out .. "/entity/shores/" .. origin.id .. ".png")
    return
  end

  if origin.standard then
    -- The banner, each box of StandardModel.banner where its texOffs unwraps it: a dark pole, its crossbar capped in pale metal, a pale finial, and
    -- the cloth front and back, hemmed under the crossbar, the rune down its middle and its foot cut into a swallowtail
    local wood, cap = origin.haft, origin.finial
    box(64, 0, 1, 40, 1, wood, 94)
    for y = 1, 40 do if hash(65, y, 95) < 0.12 then for x = 64, 67 do put(x, y, shade(wood, -14)) end end end
    box(70, 0, 11, 1, 1, wood, 96)
    for _, x in ipairs({ 70, 71, 81, 82, 83, 93 }) do put(x, 1, cap) end
    put(71, 0, cap) put(81, 0, cap) put(82, 0, shade(cap, -20)) put(92, 0, shade(cap, -20))
    box(70, 4, 1, 2, 1, cap, 97)
    local glow = Image(W, H, ColorMode.RGB)
    for y = 0, H - 1 do for x = 0, W - 1 do glow:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
    for side = 0, 1 do
      local x0 = 96 + side * 9
      fill(x0, 0, 9, 18, side == 0 and CLOTH or shade(CLOTH, -6), 98 + side)
      for x = x0, x0 + 8 do put(x, 0, CLOTH_DARK) put(x, 1, shade(CLOTH, 12)) end
      for y = 2, 14 do
        if hash(x0, y, 100) < 0.5 then put(x0, y, shade(get(x0, y), -10)) end
        if hash(x0 + 8, y, 101) < 0.5 then put(x0 + 8, y, shade(get(x0 + 8, y), -10)) end
      end
      for row, line in pairs(BANNER_RUNE) do
        for k = 1, 9 do
          if line:sub(k, k) == "#" then
            put(x0 + k - 1, row, RUNE)
            glow:drawPixel(x0 + k - 1, row, pc.rgba(RUNE_LIGHT[1], RUNE_LIGHT[2], RUNE_LIGHT[3], 230))
          end
        end
      end
      -- the swallowtail, its edges frayed
      for k = 0, 2 do
        for x = 4 - k, 4 + k do clear(x0 + x, 15 + k) end
      end
      for x = x0, x0 + 8 do
        local y = 14
        while y < 18 and pc.rgbaA(img:getPixel(x, y + 1)) > 0 do y = y + 1 end
        if y < 18 then put(x, y, CLOTH_DARK) end
        if y == 17 and hash(x, 7, 102) < 0.4 then clear(x, 17) end
      end
    end
    app.fs.makeAllDirectories(out .. "/entity/shores")
    img:saveAs(out .. "/entity/shores/" .. origin.id .. ".png")
    glow:saveAs(out .. "/entity/shores/" .. origin.id .. "_glow.png")
    for side = 0, 1 do
      local x0 = 96 + side * 9
      for row, line in pairs(BANNER_RUNE) do
        for k = 1, 9 do
          if line:sub(k, k) == "#" then put(x0 + k - 1, row, shade(RUNE_ASH, math.floor((hash(x0 + k, row, 103) - 0.5) * 14))) end
        end
      end
    end
    img:saveAs(out .. "/entity/shores/" .. origin.id .. "_snuffed.png")
    return
  end

  -- Weapons: the haft of the world's wood, the head of its metal
  local metal, haft = origin.metal, origin.haft
  local function grip(u, v, h)
    -- the last rows of a haft, behind the fist, wrapped
    for x = u, u + 3 do for y = v + 1 + h - 3, v + h do put(x, y, shade(haft, -24)) end end
  end
  box(64, 0, 1, 14, 1, haft, 60)
  grip(64, 0, 14)
  box(68, 0, 1, 3, 4, metal, 61)
  -- the bit's edge, along its far end, bright
  for y = 4, 6 do put(68, y, shade(metal, 34)) put(76, y, shade(metal, 34)) end
  box(78, 0, 1, 20, 1, haft, 62)
  grip(78, 0, 20)
  box(82, 0, 5, 1, 1, metal, 63)
  box(82, 2, 1, 4, 1, metal, 64)
  for x = 82, 85 do put(x, 3, shade(metal, 30)) end
  box(68, 7, 1, 3, 1, shade(haft, -20), 65)
  box(72, 7, 1, 1, 1, shade(metal, 20), 66)
  box(82, 7, 5, 1, 1, shade(metal, -14), 67)
  box(94, 0, 1, 12, 2, metal, 68)
  for y = 2, 13 do put(96, y, shade(metal, 30)) put(99, y, shade(metal, 30)) end
  box(100, 0, 1, 18, 1, haft, 69)
  grip(100, 0, 18)
  box(104, 0, 1, 7, 3, metal, 70)
  for y = 3, 9 do put(104, y, shade(metal, 30)) end
  box(112, 0, 1, 1, 2, shade(metal, -10), 71)

  -- What a carrier takes from its barrack to its kiln, the same in every world's sheet: a crate of dark boards bound in sooted iron at its corners, and a
  -- sack of coarse ash-grey hessian, its neck bound with cord
  box(64, 42, 8, 7, 6, CRATE, 92)
  for x = 64, 91 do
    for _, row in ipairs({ 2, 4 }) do put(x, 48 + row, shade(get(x, 48 + row), -26)) end
  end
  for x = 70, 77 do if (x - 70) % 3 == 2 then put(x, 43, shade(CRATE, -24)) put(x, 45, shade(CRATE, -24)) end end
  for _, x in ipairs({ 64, 69, 70, 77, 78, 83, 84, 91 }) do for y = 48, 54 do put(x, y, shade(IRON, (y == 48) and 14 or 0)) end end
  for _, y in ipairs({ 42, 47 }) do for x = 70, 77 do put(x, y, IRON) end end
  for _, x in ipairs({ 70, 77 }) do for y = 42, 47 do put(x, y, IRON) end end
  box(96, 42, 7, 8, 6, HESSIAN, 93)
  for y = 42, 55 do
    -- the weave over the faces alone, the top and bottom faces' rows only as wide as they are
    local x0, x1 = 96, 121
    if y < 48 then x0, x1 = 102, 115 end
    for x = x0, x1 do
      if (x + y) % 2 == 0 and hash(x, y, 94) < 0.5 then put(x, y, shade(get(x, y), -10)) end
    end
  end
  for x = 96, 121 do put(x, 55, shade(HESSIAN, -30)) put(x, 54, shade(HESSIAN, -18)) end
  box(96, 56, 3, 2, 3, HESSIAN, 95)
  for x = 96, 107 do put(x, 60, CORD) end

  -- A captive's bare head: hair over its crown, back and the top of its sides, a pallid face with hollow eyes, a mouth pressed shut
  local hair = HAIRS[1 + math.floor(hash(seed0, 3, 81) * #HAIRS)]
  box(64, 24, 8, 8, 8, PALLID, 82)
  fill(72, 24, 8, 8, hair, 83, 10)
  fill(80, 24, 8, 8, shade(PALLID, -26), 84)
  for x = 0, 7 do
    -- the sides' hair falls to a ragged edge, the back's to the nape
    local side = 3 + math.floor(hash(x, 5, 85) * 2)
    for y = 0, side - 1 do put(64 + x, 32 + y, shade(hair, -6)) put(80 + x, 32 + y, shade(hair, -6)) end
    for y = 0, 6 - math.floor(hash(x, 6, 86) * 2) do put(88 + x, 32 + y, shade(hair, -10)) end
    -- a fringe over the brow
    put(72 + x, 32, hair)
    if hash(x, 7, 87) < 0.5 then put(72 + x, 33, shade(hair, 8)) end
  end
  local fx2, fy2 = 72, 32
  for _, ex in ipairs({ 1, 5 }) do
    put(fx2 + ex, fy2 + 3, SHADOW_RIM) put(fx2 + ex + 1, fy2 + 3, SHADOW)
    put(fx2 + ex, fy2 + 4, shade(PALLID, -24)) put(fx2 + ex + 1, fy2 + 4, shade(PALLID, -20))
  end
  put(fx2 + 3, fy2 + 4, shade(PALLID, 10)) put(fx2 + 4, fy2 + 4, shade(PALLID, 4))
  put(fx2 + 3, fy2 + 5, shade(PALLID, -14)) put(fx2 + 4, fy2 + 5, shade(PALLID, -14))
  for x = 2, 5 do put(fx2 + x, fy2 + 6, shade(PALLID, -36)) end
  for _, cx in ipairs({ 0, 7 }) do put(fx2 + cx, fy2 + 4, shade(PALLID, -12)) put(fx2 + cx, fy2 + 5, shade(PALLID, -12)) end
  -- The cord, twisted
  box(96, 24, 6, 2, 3, CORD, 88)
  for x = 96, 113 do
    for y = 27, 28 do
      if (x + y) % 3 == 0 then put(x, y, shade(CORD, -18)) elseif (x + y) % 3 == 1 then put(x, y, shade(CORD, 12)) end
    end
  end

  app.fs.makeAllDirectories(out .. "/entity/taken")
  img:saveAs(out .. "/entity/taken/" .. origin.id .. ".png")
end

for _, origin in ipairs(ORIGINS) do paint(origin) end

-- A herald: the pale hood over a dark mantle and tabard marked with a horn, a grey robe under it, bone bracers, and its horn of bone
local HERALD = { id = "herald", herald = true, body = hex("5A5650"), dark = hex("3E3B36"), sleeve = hex("6A665E"), bracer = hex("C8BCA0"),
  legs = hex("4A4640"), boots = hex("2E2A26"), trim = hex("3E9C7A"), work = "robe", mantle = hex("343A36"), tabard = hex("2C322E"), horn = hex("D2C6A8") }
paint(HERALD)

-- A standard bearer: the pale hood and tabard, marked with the banner's rune, over a mantle of dark green and grey plate, and its banner
local STANDARD = { id = "standard", standard = true, body = hex("4C5450"), dark = hex("323834"), sleeve = hex("5A625E"), bracer = hex("8E968E"),
  legs = hex("3E4440"), boots = hex("262A28"), trim = hex("3E9C7A"), work = "plate", mantle = hex("2A3A32"), haft = hex("3A3230"), finial = hex("C8C0A8") }
paint(STANDARD)

-- The eggs keep the shape and spots of the Legionary's, recoloured: its shades ranked onto a ramp, its outline the ramp's first, its spots two colours
local function lightOf(v) return (pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v)) / 3 end
local function isSpot(v) return math.max(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) - math.min(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) > 50 end

local function egg(name, ramp, spot, spotOther)
  local sprite = app.open(out .. "/item/legionary_spawn_egg.png")
  local src = Image(sprite.width, sprite.height, ColorMode.RGB)
  src:drawSprite(sprite, 1)
  sprite:close()

  -- The source's plain shades, darkest first: the darkest is its outline, the rest rank onto the ramp
  local shades, seen = {}, {}
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 and not isSpot(v) and not seen[v] then
        seen[v] = true
        shades[#shades + 1] = v
      end
    end
  end
  table.sort(shades, function(a, b) return lightOf(a) < lightOf(b) end)
  local rank = {}
  for i, v in ipairs(shades) do rank[v] = ramp[math.min(#ramp, i)] end

  local image = Image(src.width, src.height, ColorMode.RGB)
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      local a = pc.rgbaA(v)
      if a == 0 then
        image:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
      else
        local c
        if isSpot(v) then c = (hash(x, y, 7) < 0.6) and spot or spotOther
        else c = rank[v] end
        image:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a))
      end
    end
  end
  image:saveAs(out .. "/item/" .. name .. "_spawn_egg.png")
end

-- The Taken's: its pale cloth, spotted with hollow hoods and grey skin; the captive's: pallid skin spotted with hair and cord
egg("taken", { SHADOW_RIM, CLOTH_DARK, shade(CLOTH, -8), shade(CLOTH, 10) }, SHADOW, SKIN)
egg("captive", { SHADOW_RIM, shade(PALLID, -28), shade(PALLID, -8), shade(PALLID, 8) }, HAIRS[1], CORD)
-- The herald's: its dark tabard, spotted with its bone horn and pale hood
egg("herald", { SHADOW_RIM, shade(HERALD.tabard, -8), HERALD.tabard, shade(HERALD.tabard, 18) }, HERALD.horn, CLOTH)
-- The standard bearer's: its dark green mantle, spotted with the rune's green and its pale cloth
egg("standard", { SHADOW_RIM, shade(STANDARD.mantle, -6), STANDARD.mantle, shade(STANDARD.mantle, 20) }, RUNE, CLOTH)
