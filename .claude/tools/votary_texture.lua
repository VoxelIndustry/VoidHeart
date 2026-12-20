-- Draws the votary's skin and its glow, 128 x 64, on the box layout of VotaryModel: a robe of near-black violet cloth hanging in heavy folds, each
-- crease dark and the ridge before it catching a cool sheen now and then; a band of glyphs at the hem between two thin lines of muted silver-violet
-- thread, no two neighbours alike and spaced unevenly; a hood edged in the same thread round its opening, pure dark inside but for one glint deep at
-- its back; sleeves whose mouths are edged in it and dark inside; and a halo of pale silver-violet dashes. The halo, the glyphs and the glint glow
-- violet, and the hood's and sleeves' edging faintly, so the figure reads in a dark bubble. Its spawn egg is the fallen bishop's recoloured onto the
-- cloth, its spots turned to the glyphs' violet.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<textures dir>"] --script ".claude/tools/votary_texture.lua"
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Cloth, deepest crease to the sheen on a ridge
local CLOTH = { hex("0C0912"), hex("140F1E"), hex("1A1424"), hex("2A2038"), hex("3A2E4E"), hex("4E4668") }
-- Muted silver-violet thread, dark to light
local TRIM = { hex("4E4862"), hex("6E6688"), hex("8E86A6"), hex("A8A0C0") }
local INSIDE = { hex("050307"), hex("0A070E") }
local GLYPH = hex("4A3480")
local GLINT = hex("2E1E4A")
-- The glow's violet, and how faint the edging's and the glint's are
local VIOLET = hex("9A5CFF")
local PALE = hex("B48CFF")
local EDGE_GLOW = hex("B48CFF", 46)
local GLINT_GLOW = hex("B48CFF", 150)
local MOUTH_GLOW = hex("9A5CFF", 70)

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000
end

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

-- Calls paint(face, px, py, fx, fy, fw, fh) for every pixel of a box's unwrap, by vanilla's layout: the visual top first, then its underside, then
-- the -x side, the front (-z), the +x side and the back. A side face's column nearest the front is the west face's last and the east face's first,
-- and the top's row nearest the front is its last.
local function box(img, u, v, w, h, d, paint)
  local faces = {
    { "up", u + d, v, w, d }, { "down", u + d + w, v, w, d },
    { "west", u, v + d, d, h }, { "north", u + d, v + d, w, h }, { "east", u + d + w, v + d, d, h }, { "south", u + 2 * d + w, v + d, w, h } }
  for _, f in ipairs(faces) do
    for fy = 0, f[5] - 1 do
      for fx = 0, f[4] - 1 do
        local px, py = f[2] + fx, f[3] + fy
        if px >= 0 and py >= 0 and px < img.width and py < img.height then
          local c = paint(f[1], px, py, fx, fy, f[4], f[5])
          if c then img:drawPixel(px, py, c) end
        end
      end
    end
  end
end

-- The creases of a box's side faces, walked along its unwrap so a fold runs on round a corner: three or four columns apart, never evenly
local function creases(u, span, salt)
  local set, x = {}, u + hash(u, 0, salt) % 3
  while x < u + span do
    set[x] = true
    x = x + 3 + (hash(x, 1, salt) < 450 and 1 or 0)
  end
  return set
end

-- Cloth hanging in folds: a dark crease, the column after it in its shadow, the column before it a ridge that catches the sheen now and then. The
-- folds shift a column at a few rows' steps, and every upright face is lit along its top and darkened along its bottom. heavy deepens the creases.
local function cloth(set, salt, heavy)
  return function(face, px, py, fx, fy, fw, fh)
    local roll = hash(px, py, salt)
    if face == "up" then return CLOTH[(roll < 250) and 4 or 5] end
    if face == "down" then return CLOTH[(roll < 300) and 1 or 2] end
    local wob = (hash(fy // 3, px // 7, salt + 3) % 3) - 1
    local i = 4
    if set[px - wob] then i = heavy and 1 or 2
    elseif set[px - wob - 1] then i = 3
    elseif set[px - wob + 1] then i = (roll < 350) and 6 or 5
    elseif roll < 150 then i = 3
    elseif roll > 880 then i = 5 end
    if fy == 0 and fh > 2 then i = i + 1 elseif fy == fh - 1 and fh > 2 then i = i - 1 end
    return CLOTH[math.max(1, math.min(#CLOTH, i))]
  end
end

local function thread(px, py, salt)
  local roll = hash(px, py, salt)
  if roll < 180 then return TRIM[1] elseif roll > 820 then return TRIM[3] end
  return TRIM[2]
end

local function inside(px, py)
  return hash(px, py, 91) < 200 and INSIDE[2] or INSIDE[1]
end

-- Glyphs three rows tall, one to three columns wide
local GLYPHS = {
  { "#.#", ".#.", "#.#" }, { "##", "#.", "##" }, { "#", "#", "#" }, { ".#.", "###", ".#." }, { "#.", "##", ".#" },
  { "###", "..#", "#.." }, { "#.#", "#.#", "###" }, { "##", ".#", "#." }, { "#..", "###", "..#" }, { ".#", "#.", ".#" },
  { "###", "#.#", "#.." }, { "#.", ".#", "#." },
}

-- Lays glyphs along the band of rows top..top+2 from u over span columns, each picked so it never repeats its neighbour, with one or two columns
-- between them. Returns the set of stroke pixels, each marked bright or dim for the glow.
local function glyphBand(u, top, span, salt)
  local strokes, x, last = {}, u + 1, 0
  while x < u + span - 1 do
    local pick = hash(x, top, salt) % #GLYPHS + 1
    if pick == last then pick = pick % #GLYPHS + 1 end
    last = pick
    local g = GLYPHS[pick]
    local w = #g[1]
    if x + w > u + span then break end
    local bright = hash(x, top, salt + 1) < 220
    for r = 1, 3 do
      for c = 1, w do
        if g[r]:sub(c, c) == "#" then strokes[(x + c - 1) .. ":" .. (top + r - 1)] = bright and 2 or 1 end
      end
    end
    x = x + w + 1 + (hash(x, top, salt + 2) < 350 and 1 or 0)
  end
  return strokes
end

local function skin()
  local img, glow = blank(128, 64), blank(128, 64)

  -- The hood's roof: cloth over, its brim's front and top edge in thread, dark under
  local roof = creases(0, 42, 11)
  box(img, 0, 0, 10, 1, 11, function(face, px, py, fx, fy, fw, fh)
    if face == "down" then return inside(px, py) end
    if face == "north" or (face == "up" and fy == fh - 1) or (face == "west" and fx == fw - 1) or (face == "east" and fx == 0) then return thread(px, py, 12) end
    return cloth(roof, 13, false)(face, px, py, fx, fy, fw, fh)
  end)
  box(glow, 0, 0, 10, 1, 11, function(face, px, py, fx, fy, fw, fh)
    if face == "north" or (face == "up" and fy == fh - 1) then return EDGE_GLOW end
  end)

  -- Its sides: the opening's edge and the outer face's front column in thread, the inner face dark
  local side = creases(42, 22, 21)
  box(img, 42, 0, 1, 9, 10, function(face, px, py, fx, fy, fw, fh)
    if face == "east" then return inside(px, py) end
    if face == "north" or (face == "west" and fx == fw - 1) then return thread(px, py, 22) end
    return cloth(side, 23, true)(face, px, py, fx, fy, fw, fh)
  end)
  box(glow, 42, 0, 1, 9, 10, function(face)
    if face == "north" then return EDGE_GLOW end
  end)

  -- Its back: dark inside, where one glint sits deep at the height eyes would be; cloth behind
  local back = creases(64, 18, 31)
  box(img, 64, 0, 8, 9, 1, function(face, px, py, fx, fy, fw, fh)
    if face == "north" then
      if fx == 3 and fy == 4 then return GLINT end
      return inside(px, py)
    end
    return cloth(back, 32, true)(face, px, py, fx, fy, fw, fh)
  end)
  box(glow, 64, 0, 8, 9, 1, function(face, px, py, fx, fy)
    if face == "north" and fx == 3 and fy == 4 then return GLINT_GLOW end
  end)

  -- A halo dash: pale thread, lit through by the glow, its broad faces brightest
  box(img, 82, 0, 2, 1, 1, function(face)
    if face == "north" or face == "south" then return TRIM[4] end
    return TRIM[3]
  end)
  box(glow, 82, 0, 2, 1, 1, function(face)
    return (face == "north" or face == "south") and PALE or VIOLET
  end)

  -- The drape falling behind the shoulders, its hem ragged
  local drape = creases(88, 20, 41)
  box(img, 88, 0, 9, 7, 1, function(face, px, py, fx, fy, fw, fh)
    if face == "south" and fy >= fh - 2 and hash(px, 0, 42) < 450 then return CLOTH[1] end
    return cloth(drape, 43, true)(face, px, py, fx, fy, fw, fh)
  end)

  -- The mantle over the shoulders, a clasp of thread at its front
  local mantle = creases(0, 42, 51)
  box(img, 0, 20, 13, 3, 8, function(face, px, py, fx, fy, fw, fh)
    if face == "north" and (fx == 6 or fx == 7) and fy == 1 then return TRIM[fx == 6 and 3 or 2] end
    return cloth(mantle, 52, false)(face, px, py, fx, fy, fw, fh)
  end)

  -- The chest, the skirt and the hem, each fold deeper than the last
  box(img, 42, 20, 10, 8, 6, cloth(creases(42, 32, 61), 62, false))
  box(img, 74, 20, 11, 8, 7, cloth(creases(74, 36, 71), 72, true))

  local hemFolds = creases(0, 44, 81)
  local band = glyphBand(0, 36 + 9 + 6, 44, 83)
  box(img, 0, 36, 13, 11, 9, function(face, px, py, fx, fy, fw, fh)
    if face == "up" or face == "down" then return cloth(hemFolds, 82, true)(face, px, py, fx, fy, fw, fh) end
    if fy == 5 or fy == 9 then return thread(px, py, 84) end
    if fy == 10 then return CLOTH[hash(px, py, 85) < 400 and 1 or 2] end
    if fy >= 6 and fy <= 8 then
      if band[px .. ":" .. py] then return GLYPH end
      return CLOTH[hash(px, py, 86) < 300 and 1 or 2]
    end
    return cloth(hemFolds, 82, true)(face, px, py, fx, fy, fw, 5)
  end)
  box(glow, 0, 36, 13, 11, 9, function(face, px, py)
    if face == "up" or face == "down" then return nil end
    local s = band[px .. ":" .. py]
    if s then return s == 2 and PALE or VIOLET end
  end)

  -- The sleeves: cloth, the cuff's mouth edged in thread and dark inside, a faint violet deep in it where its thread leaves
  box(img, 44, 36, 4, 8, 4, cloth(creases(44, 16, 91), 92, true))
  box(img, 60, 36, 4, 4, 5, cloth(creases(60, 18, 93), 94, false))
  local cuff = creases(78, 18, 95)
  box(img, 78, 36, 5, 5, 4, function(face, px, py, fx, fy, fw, fh)
    if face == "north" then
      if fx == 0 or fy == 0 or fx == fw - 1 or fy == fh - 1 then return thread(px, py, 96) end
      return inside(px, py)
    end
    if (face == "west" and fx == fw - 1) or (face == "east" and fx == 0) or (face == "up" and fy == fh - 1) then
      return thread(px, py, 97)
    end
    return cloth(cuff, 98, true)(face, px, py, fx, fy, fw, fh)
  end)
  box(glow, 78, 36, 5, 5, 4, function(face, px, py, fx, fy, fw, fh)
    if face ~= "north" then return nil end
    if fx == 0 or fy == 0 or fx == fw - 1 or fy == fh - 1 then return EDGE_GLOW end
    if fx == 2 and fy == 2 then return MOUTH_GLOW end
  end)

  img:saveAs(out .. "/entity/votary.png")
  glow:saveAs(out .. "/entity/votary_glow.png")
end

skin()

-- The egg keeps the fallen bishop's shape and spots: its shades ranked onto the cloth from deepest to the sheen, its spots turned to the glyphs' violet
local function spawnEgg()
  local function light(v) return pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v) end
  local function spot(v) return math.max(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) - math.min(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) > 50 end
  local sprite = app.open(out .. "/item/fallen_bishop_spawn_egg.png")
  local src = Image(sprite.width, sprite.height, ColorMode.RGB)
  src:drawSprite(sprite, 1)
  sprite:close()
  local shades, seen = {}, {}
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 and not spot(v) and not seen[v] then
        seen[v] = true
        shades[#shades + 1] = v
      end
    end
  end
  table.sort(shades, function(a, b) return light(a) < light(b) end)
  local ramp = { CLOTH[1], CLOTH[3], CLOTH[4], CLOTH[5], CLOTH[6] }
  local rank = {}
  for i, v in ipairs(shades) do
    rank[v] = ramp[math.max(1, math.min(#ramp, math.floor((i - 1) * #ramp / math.max(1, #shades)) + 1))]
  end
  local img = blank(src.width, src.height)
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        img:drawPixel(x, y, spot(v) and (hash(x, y, 7) < 500 and PALE or VIOLET) or rank[v])
      end
    end
  end
  img:saveAs(out .. "/item/votary_spawn_egg.png")
end

spawnEgg()
