-- Draws the Glebe's textures: every habit's cells through their three stages, the weed, the Trellis, the scion, its fruit, saps and ash, the sickle and the constellation's sigil.
local pc = app.pixelColor
local out = app.params["out"]
local research = app.params["research"]

local function hex(s, a)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), a or 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

local PLUM = { hex("#2A1830"), hex("#3E2446"), hex("#5A3663"), hex("#7A4E82"), hex("#9C6EA2") }
local GLINT = hex("#C99AD0")
local SEED = hex("#E6C27A")

-- Cells are drawn pale, for their feed's hue to tint; what a ripe one yields is a piece of its model, tinted by its yield. Each stage has two variants
local GREY = { hex("#464646"), hex("#626262"), hex("#808080"), hex("#A2A2A2"), hex("#C6C6C6") }
local VARIANTS = 2

local function save(img, name)
  img:saveAs(out .. "/block/" .. name .. ".png")
end

-- Writes the flat layer a cell lies on, under its growth
local function cell(habit, stage, v, draw)
  local body = Image(16, 16, ColorMode.RGB)
  draw(body, 1000 * v)
  save(body, "glebe_" .. habit .. "_" .. stage .. "_" .. v)
end

-- A carpet's litter, under its leaves: tufts clumped by a coarse noise, covering more as it ripens
for stage = 0, 2 do
  for v = 0, VARIANTS - 1 do
    cell("carpet", stage, v, function(body, salt)
      local cover = ({ 0.36, 0.7, 0.92 })[stage + 1]
      for y = 0, 15 do
        for x = 0, 15 do
          local coarse = (hash(x // 3, y // 3, 7 + stage + salt) + hash(x, y, 11 + salt)) / 2
          if coarse < cover then
            local shade = hash(x, y, 23 + stage + salt)
            local i = 2 + math.floor(shade * 3)
            if hash(x, y - 1, 7 + salt) > cover then i = math.min(5, i + 1) end
            if shade < 0.12 then i = 1 end
            body:drawPixel(x, y, GREY[i])
          end
        end
      end
    end)
  end
end

-- A creeper's moss, laid on what it clings to under its vines and leaves: a mat of clinging tufts with tendrils hanging from it, thicker as it ripens
for stage = 0, 2 do
  for v = 0, VARIANTS - 1 do
    cell("creeper", stage, v, function(body, salt)
      local cover = ({ 0.3, 0.55, 0.78 })[stage + 1]
      for y = 0, 15 do
        for x = 0, 15 do
          local coarse = (hash(x // 4, y // 3, 71 + stage + salt) + hash(x, y, 13 + salt)) / 2
          if coarse < cover then
            local i = 2 + math.floor(hash(x, y, 29 + stage + salt) * 3)
            body:drawPixel(x, y, GREY[i])
          end
        end
      end
      for x = 0, 15 do
        if hash(x, 0, 83 + stage + salt) < 0.3 then
          local len = 2 + math.floor(hash(x, 1, 89 + salt) * (3 + stage * 2))
          local top = math.floor(hash(x, 2, 97 + salt) * 10)
          for y = top, math.min(15, top + len) do body:drawPixel(x, y, GREY[2]) end
        end
      end
    end)
  end
end

-- A canopy's mat, under its fronds: a roof of overlapping leaves with gaps that close as it ripens
for stage = 0, 2 do
  for v = 0, VARIANTS - 1 do
    cell("canopy", stage, v, function(body, salt)
      local cover = ({ 0.55, 0.75, 0.9 })[stage + 1]
      for y = 0, 15 do
        for x = 0, 15 do
          local coarse = (hash(x // 2, y // 2, 101 + stage + salt) * 2 + hash(x, y, 17 + salt)) / 3
          if coarse < cover then
            local shade = hash(x // 2, y // 2, 103 + salt)
            local i = 2 + math.floor(shade * 3)
            if (x + y + v) % 4 == 0 then i = math.min(5, i + 1) end
            body:drawPixel(x, y, GREY[i])
          end
        end
      end
    end)
  end
end

-- A root: dirt, left untinted, threaded with pale roots, more as it ripens; its bulb is drawn in its model
local DIRT = { hex("#593D29"), hex("#6C4A32"), hex("#79553A"), hex("#866043"), hex("#966C4A") }
local function dirt(img, salt)
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, DIRT[1 + math.floor(hash(x, y, salt) * 5)])
    end
  end
end
local function threads(img, count, salt)
  for n = 0, count - 1 do
    local x = math.floor(hash(n, 0, salt) * 16)
    local y = math.floor(hash(n, 1, salt) * 16)
    for step = 0, 6 do
      img:drawPixel(x % 16, y % 16, GREY[3 + (step % 2)])
      if hash(n, step, salt + 1) < 0.5 then x = x + 1 else y = y + 1 end
    end
  end
end
for v = 0, VARIANTS - 1 do
  local side = Image(16, 16, ColorMode.RGB)
  dirt(side, 131 + v * 1000)
  save(side, "glebe_root_dirt_side_" .. v)
  local top = Image(16, 16, ColorMode.RGB)
  dirt(top, 139 + v * 1000)
  save(top, "glebe_root_dirt_top_" .. v)
end
for stage = 0, 2 do
  for v = 0, VARIANTS - 1 do
    local salt = v * 1000
    local side = Image(16, 16, ColorMode.RGB)
    threads(side, 3 + stage * 3, 137 + stage + salt)
    save(side, "glebe_root_side_" .. stage .. "_" .. v)
    local top = Image(16, 16, ColorMode.RGB)
    threads(top, 2 + stage * 2, 149 + stage + salt)
    save(top, "glebe_root_top_" .. stage .. "_" .. v)
  end
end

-- The growth drawn in the cells' models: sheets of sprites, each at the place GlebeFoliage reads it from, pale for the strain's feed or yield to tint.
-- Leaves are drawn tip up, their base on their bottom row: a pale midrib, veins climbing out of it, darker edges.
local MIDRIB = hex("#B4B4B4")
local function leafSprite(img, x0, y0, rows, salt)
  local h = #rows
  local w = #rows[1]
  local mid = (w - 1) / 2
  local function on(x, y)
    return x >= 0 and y >= 0 and x < w and y < h and rows[y + 1]:sub(x + 1, x + 1) == "#"
  end
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      if on(x, y) then
        local i = 4
        local dx = math.abs(x - mid)
        if w >= 3 and dx < 0.6 and y >= 1 then i = 5
        elseif w < 3 then i = (x == 0) and 5 or 4
        elseif dx >= 1 and (y + math.floor(dx)) % 3 == 0 then i = 5 end
        if w >= 3 and not (on(x - 1, y) and on(x + 1, y)) then i = 3 end
        if i == 4 and hash(x, y, salt) < 0.14 then i = 3 end
        -- Shaded toward the base, where the leaves above it overlap
        if y >= h - 2 and i > 2 then i = i - 1 end
        -- The midrib and veins only a shade paler than the blade, so a leaf reads whole rather than striped
        img:drawPixel(x0 + x, y0 + y, i == 5 and MIDRIB or GREY[i])
      end
    end
  end
end

-- The carpet's leaves: broad and lobed, wide, and the smaller ones of young rosettes
local leaves = Image(16, 16, ColorMode.RGB)
leafSprite(leaves, 0, 0, { "....#....", "...###...", "..#####..", ".#######.", ".#######.", "#########", "#########", "#########", "####.####",
  ".##...##." }, 211)
leafSprite(leaves, 9, 0, { "...#...", "..###..", ".#####.", ".#####.", "#######", "#######", "#######", "#######", ".#####.", "...#..." }, 223)
leafSprite(leaves, 0, 10, { "...#...", ".#####.", "#######", "#######", ".#####.", "...#..." }, 227)
leafSprite(leaves, 7, 10, { "..#..", ".###.", "#####", ".###.", "..#.." }, 229)
leafSprite(leaves, 12, 10, { ".#.", "###", ".#." }, 233)
save(leaves, "glebe_leaves")

-- Blades: a root's strap leaves, a stalk's long drooping frond, its cane's skin and the ring at its node
local blades = Image(16, 16, ColorMode.RGB)
local strap = { ".#.", ".#." }
for _ = 1, 9 do strap[#strap + 1] = "###" end
leafSprite(blades, 0, 0, strap, 239)
local ribbon = { "#." }
for _ = 1, 9 do ribbon[#ribbon + 1] = "##" end
leafSprite(blades, 3, 0, ribbon, 241)
local frond = { "..#..", "..#..", ".###.", ".###." }
for _ = 1, 9 do frond[#frond + 1] = "#####" end
frond[#frond + 1] = ".###."
frond[#frond + 1] = "..#.."
leafSprite(blades, 5, 0, frond, 243)
for y = 0, 15 do
  blades:drawPixel(10, y, GREY[(y % 5 == 0) and 3 or 4])
  blades:drawPixel(11, y, GREY[(y % 5 == 0) and 2 or 3])
end
for y = 0, 3 do
  for x = 0, 3 do
    local edge = x == 0 or y == 0 or x == 3 or y == 3
    blades:drawPixel(12 + x, y, GREY[edge and 2 or 3])
  end
end
save(blades, "glebe_blades")

-- Fronds: a canopy's split leaf and its pinnate palm frond, a creeper's heart leaves, its vine, and aerial roots
local fronds = Image(16, 16, ColorMode.RGB)
leafSprite(fronds, 0, 0, { "....#....", "...###...", "..#####..", ".##.#.##.", "#########", ".#######.", "##.###.##", "#########", "#.#####.#",
  ".#######.", "...###..." }, 251)
leafSprite(fronds, 9, 0, { "..#..", ".###.", "#.#.#", ".###.", "#.#.#", ".###.", "#.#.#", ".###.", "#.#.#", ".###.", "#.#.#", "..#.." }, 257)
leafSprite(fronds, 0, 11, { "...#...", "..###..", ".#####.", "#######", ".##.##." }, 263)
leafSprite(fronds, 7, 11, { ".#.", "###", "#.#" }, 269)
for y = 0, 15 do
  fronds:drawPixel(14, y, GREY[(y % 3 == 0) and 2 or 3])
  fronds:drawPixel(15, y, GREY[(y % 4 == 0) and 3 or 4])
end
save(fronds, "glebe_fronds")

-- A bulb's skin: its sides banded from a pale shoulder down to a soil-stained foot, striated; its tops ringed round a dark crown
local bulb = Image(16, 16, ColorMode.RGB)
for y = 0, 7 do
  for x = 0, 7 do
    local i = ({ 5, 5, 4, 4, 4, 3, 3, 2 })[y + 1]
    if x % 3 == 1 then i = math.max(1, i - 1) end
    if hash(x, y, 251) < 0.1 then i = math.min(5, i + 1) end
    bulb:drawPixel(x, y, GREY[i])
  end
end
for y = 0, 7 do
  for x = 8, 15 do
    local d = math.sqrt((x - 11.5) ^ 2 + (y - 3.5) ^ 2)
    local i = 5
    if d < 0.8 then i = 1 elseif d < 1.6 then i = 3 elseif d > 2.6 and d < 3.4 then i = 4 end
    bulb:drawPixel(x, y, GREY[i])
  end
end
save(bulb, "glebe_bulb")

-- What ripe strains yield, white and pale grey for their yield's tint: fruit skin lit from the top left, a lantern's glow, a crystal's facets, a
-- puffball's pores, a hooded pod's veins, a bead of sap and the green stem a lantern hangs from
local W, L, M, D = hex("#FFFFFF"), hex("#E2E2E2"), hex("#C2C2C2"), hex("#989898")
local orn = Image(16, 16, ColorMode.RGB)
local function rows(x0, y0, grid)
  for y, row in ipairs(grid) do
    for x, c in ipairs(row) do orn:drawPixel(x0 + x - 1, y0 + y - 1, c) end
  end
end
rows(0, 0, { { W, L, L, M }, { L, L, M, M }, { L, M, M, D }, { M, M, D, D } })
rows(4, 0, { { L, W, W, L }, { W, W, W, W }, { W, W, W, W }, { L, W, W, L } })
rows(8, 0, { { W, L }, { L, M }, { L, M }, { W, M }, { L, D }, { M, D } })
rows(10, 0, { { W, L, W, L }, { L, M, L, W }, { L, L, M, L }, { M, L, L, M } })
rows(0, 4, { { L, L, L, L }, { M, D, M, D }, { M, D, M, D }, { M, D, M, D }, { D, D, D, D } })
rows(4, 4, { { W, L }, { L, M } })
for y = 0, 7 do orn:drawPixel(6, 4 + y, GREY[(y % 2 == 0) and 4 or 3]) end
save(orn, "glebe_ornaments")

-- The weed: a few arching blades with a pale bud at the tallest. A charged one's blades run violet to their tips, which spark as its bud does
local CHARGED = { hex("#241436"), hex("#3A2060"), hex("#5B3494"), hex("#8450CC"), hex("#A868F6") }
local CHARGED_GLINT = hex("#E9D4FF")
local blades = { { 7, 15, 3, 0 }, { 9, 14, 5, 1 }, { 5, 13, 7, -1 }, { 11, 12, 8, 2 }, { 3, 11, 9, -2 } }
local function weed(ramp, glint, heart, sparks, name)
  local img = Image(16, 16, ColorMode.RGB)
  for _, b in ipairs(blades) do
    local x0, top, lean = b[1], b[3], b[4]
    for y = 15, top, -1 do
      local t = (15 - y) / (15 - top)
      local x = math.floor(x0 + lean * t * t + 0.5)
      local i = 2 + math.floor(t * 3)
      img:drawPixel(x, y, ramp[math.min(5, i)])
      if t < 0.12 and hash(x, y, 5) < 0.5 then img:drawPixel(x + 1, y, ramp[2]) end
    end
    if sparks then img:drawPixel(math.floor(x0 + lean + 0.5), top, glint) end
  end
  img:drawPixel(7, 2, glint)
  img:drawPixel(7, 3, heart)
  img:drawPixel(8, 3, glint)
  if sparks then
    img:drawPixel(6, 3, glint)
    img:drawPixel(7, 1, ramp[5])
    img:drawPixel(7, 4, glint)
  end
  save(img, name)
end
weed(PLUM, GLINT, hex("#6FD6C4"), false, "void_weed")
weed(CHARGED, CHARGED_GLINT, hex("#FFFFFF"), true, "void_weed_charged")

-- The Trellis: crossed laths with a top rail, gaps left open
local WOOD = { hex("#3F2B19"), hex("#5E4127"), hex("#7D5934"), hex("#9A7244") }
local trellis = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local d1 = (x + y) % 8
    local d2 = (x - y + 16) % 8
    if d1 == 0 or d2 == 0 then
      local i = 2 + math.floor(hash(x, y, 3) * 2)
      if d1 == 0 and d2 == 0 then i = 1 end
      trellis:drawPixel(x, y, WOOD[i])
    end
  end
end
for x = 0, 15 do
  trellis:drawPixel(x, 0, WOOD[4])
  trellis:drawPixel(x, 1, WOOD[2])
end
for y = 0, 15 do
  trellis:drawPixel(0, y, WOOD[3])
  trellis:drawPixel(15, y, WOOD[2])
end
trellis:saveAs(out .. "/block/trellis.png")

-- A canopy's trunk, pale for its feed to tint: bark in long vertical ridges, and its rings at the ends
local bark = Image(16, 16, ColorMode.RGB)
for x = 0, 15 do
  local ridge = (x % 3 == 0) and 1 or ((x % 3 == 1) and 3 or 4)
  for y = 0, 15 do
    local i = ridge
    local n = hash(x, y, 41)
    if n < 0.18 then i = math.max(1, i - 1) elseif n > 0.86 then i = math.min(5, i + 1) end
    if hash(x, math.floor(y / 5), 43) < 0.12 then i = 2 end
    bark:drawPixel(x, y, GREY[i])
  end
end
save(bark, "glebe_trunk_side")
local rings = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
    local i
    -- Only the middle six pixels show on the post's ends
    if d > 2.9 then i = 1 elseif d > 2.1 then i = 4 elseif d > 1.3 then i = 3 else i = 5 end
    rings:drawPixel(x, y, GREY[i])
  end
end
save(rings, "glebe_trunk_end")

-- The scion: a cutting with two leaves, its root ball bound in twine
local scion = Image(16, 16, ColorMode.RGB)
for y = 3, 10 do scion:drawPixel(8 - (y < 6 and 1 or 0), y, PLUM[3]) end
local leaves = { { 4, 4 }, { 5, 4 }, { 5, 5 }, { 6, 5 }, { 3, 3 }, { 9, 2 }, { 10, 2 }, { 10, 3 }, { 9, 3 }, { 11, 1 } }
for _, p in ipairs(leaves) do scion:drawPixel(p[1], p[2], PLUM[4]) end
scion:drawPixel(4, 3, PLUM[5]); scion:drawPixel(10, 1, PLUM[5]); scion:drawPixel(7, 2, GLINT)
local SOIL = { hex("#2A1F17"), hex("#3D2D20"), hex("#55402C") }
for y = 10, 14 do
  for x = 5, 11 do
    local dx, dy = x - 8, (y - 12) * 1.4
    if dx * dx + dy * dy <= 9.5 then
      scion:drawPixel(x, y, SOIL[1 + math.floor(hash(x, y, 9) * 3)])
    end
  end
end
for x = 5, 11 do scion:drawPixel(x, 11, hex("#B59A6A")) end
scion:drawPixel(4, 12, hex("#B59A6A")); scion:drawPixel(3, 13, hex("#B59A6A"))
scion:saveAs(out .. "/item/scion.png")

-- The fruit: a cluster of plum berries on a short stem, one catching the light
local fruit = Image(16, 16, ColorMode.RGB)
local berries = { { 6, 8, 2.6 }, { 10, 8, 2.4 }, { 8, 11, 2.7 }, { 5, 12, 2.2 }, { 11, 12, 2.2 } }
for _, b in ipairs(berries) do
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - b[1], y - b[2]
      local d = math.sqrt(dx * dx + dy * dy)
      if d <= b[3] then
        local i = 3
        if dx + dy < -1.2 then i = 4 end
        if d > b[3] - 0.8 and dx + dy > 0 then i = 2 end
        fruit:drawPixel(x, y, PLUM[i])
      end
    end
  end
  fruit:drawPixel(b[1] - 1, b[2] - 1, PLUM[5])
end
fruit:drawPixel(7, 7, GLINT)
for y = 2, 6 do fruit:drawPixel(8 + (y < 4 and 1 or 0), y, WOOD[2]) end
fruit:drawPixel(10, 2, hex("#6FD6C4")); fruit:drawPixel(11, 2, hex("#6FD6C4")); fruit:drawPixel(11, 1, hex("#6FD6C4"))
fruit:saveAs(out .. "/item/glebe_fruit.png")

-- The sap: a glass bottle of thick violet sap with a gold glint at its surface
local GLASS = { hex("#BFD4DE"), hex("#E2EEF2"), hex("#8FA8B4") }
local SAP = { hex("#3E2446"), hex("#5A3663"), hex("#7A4E82") }
local function bottle(liquid, glint, name)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 1, 3 do for x = 6, 9 do img:drawPixel(x, y, (y == 1) and hex("#7D5934") or GLASS[3]) end end
  for y = 4, 5 do for x = 5, 10 do img:drawPixel(x, y, (x == 5 or x == 10) and GLASS[3] or GLASS[1]) end end
  for y = 6, 14 do
    for x = 3, 12 do
      local edge = x == 3 or x == 12 or y == 14
      if edge then img:drawPixel(x, y, GLASS[3])
      elseif y >= 7 then img:drawPixel(x, y, liquid[(y >= 12) and 1 or ((x < 6) and 3 or 2)])
      else img:drawPixel(x, y, GLASS[1]) end
    end
  end
  img:drawPixel(4, 8, GLASS[2]); img:drawPixel(4, 9, GLASS[2]); img:drawPixel(9, 7, glint)
  img:saveAs(out .. "/item/" .. name .. ".png")
  return img
end
bottle(SAP, SEED, "glebe_sap")

-- Sour sap: the same bottle, the sap turned a murky bile green, curdled with a few pale flecks
local sour = bottle({ hex("#3A3F1A"), hex("#5E6A28"), hex("#8C9A44") }, hex("#D8E27A"), "sour_sap")
sour:drawPixel(7, 10, hex("#B8C46A")); sour:drawPixel(10, 9, hex("#B8C46A")); sour:drawPixel(6, 12, hex("#8C9A44"))
sour:saveAs(out .. "/item/sour_sap.png")

-- Rogation ash: a low heap of grey-violet ash, a charred stub of the scion still standing in it and an ember or two
local ASH = { hex("#2E2A33"), hex("#4A4552"), hex("#6B6574"), hex("#8F8898"), hex("#B4AEBC") }
local ash = Image(16, 16, ColorMode.RGB)
for y = 7, 14 do
  for x = 1, 14 do
    local dx, dy = (x - 7.5) / 6.6, (y - 14) / 6.2
    if dx * dx + dy * dy <= 1 then
      local i = 2 + math.floor(hash(x, y, 31) * 3)
      if y >= 13 then i = math.max(1, i - 1) end
      if dx < -0.15 and y < 11 then i = math.min(5, i + 1) end
      ash:drawPixel(x, y, ASH[i])
    end
  end
end
for y = 4, 9 do ash:drawPixel(8, y, (y < 6) and hex("#1B1417") or hex("#2A1F17")) end
ash:drawPixel(9, 4, hex("#1B1417")); ash:drawPixel(9, 3, hex("#2A1F17"))
ash:drawPixel(6, 11, hex("#E07A3A")); ash:drawPixel(11, 12, hex("#C24A2E")); ash:drawPixel(4, 9, ASH[5])
ash:saveAs(out .. "/item/rogation_ash.png")

-- The sickle: a hooked iron blade on a short grip
local IRON = { hex("#3B3A40"), hex("#6E6E78"), hex("#A6A7B0"), hex("#D6D7DE") }
local sickle = Image(16, 16, ColorMode.RGB)
local blade = {
  { 6, 1 }, { 7, 1 }, { 8, 1 }, { 9, 1 }, { 10, 2 }, { 11, 2 }, { 12, 3 }, { 12, 4 }, { 13, 5 }, { 13, 6 }, { 12, 7 }, { 12, 8 }, { 11, 9 }, { 10, 9 }
}
for _, p in ipairs(blade) do sickle:drawPixel(p[1], p[2], IRON[3]) end
local edge = { { 7, 2 }, { 8, 2 }, { 9, 2 }, { 10, 3 }, { 11, 3 }, { 11, 4 }, { 12, 5 }, { 12, 6 }, { 11, 7 }, { 11, 8 } }
for _, p in ipairs(edge) do sickle:drawPixel(p[1], p[2], IRON[2]) end
sickle:drawPixel(6, 1, IRON[4]); sickle:drawPixel(13, 5, IRON[4]); sickle:drawPixel(10, 10, IRON[1]); sickle:drawPixel(9, 10, IRON[2])
for i = 0, 5 do
  sickle:drawPixel(8 - i, 11 + math.floor(i * 0.8), WOOD[(i % 2 == 0) and 3 or 2])
  sickle:drawPixel(9 - i, 11 + math.floor(i * 0.8), WOOD[1])
end
sickle:drawPixel(2, 15, WOOD[1])
sickle:saveAs(out .. "/item/sickle.png")

-- The sigil: a sprout over a furrowed field, in the colour of the sigils beside it
if research then
  local sprite = app.open(research)
  local sheet = Image(sprite.width, sprite.height, ColorMode.RGB)
  sheet:drawSprite(sprite, 1)
  sprite:close()
  local ink
  for y = 132, 140 do
    for x = 60, 68 do
      local v = sheet:getPixel(x, y)
      if pc.rgbaA(v) == 255 then ink = v end
    end
  end
  local rows = {
    "....#....",
    ".##.#.##.",
    "..#####..",
    "....#....",
    "#########",
    ".........",
    "##.###.##",
    ".........",
    "#.##.##.#",
  }
  for y = 0, 8 do
    for x = 0, 8 do
      local clear = sheet:getPixel(70 + x, 132 + y)
      if pc.rgbaA(clear) ~= 0 then error("the sigil's place isn't empty at " .. (70 + x) .. "," .. (132 + y)) end
      if rows[y + 1]:sub(x + 1, x + 1) == "#" then sheet:drawPixel(70 + x, 132 + y, ink) end
    end
  end
  sheet:saveAs(app.params["research_out"])
end
