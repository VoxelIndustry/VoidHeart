-- Draws the Glebe's textures: every habit's cells through their three stages, the weed, the Trellis, the scion, the sickle and the constellation's sigil.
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

-- A carpet stage: tufts clumped by a coarse noise, covering more as it ripens
local function carpet(stage)
  local img = Image(16, 16, ColorMode.RGB)
  local cover = ({ 0.36, 0.7, 0.92 })[stage + 1]
  for y = 0, 15 do
    for x = 0, 15 do
      local coarse = (hash(x // 3, y // 3, 7 + stage) + hash(x, y, 11)) / 2
      if coarse < cover then
        local shade = hash(x, y, 23 + stage)
        local i = 2 + math.floor(shade * 3)
        if hash(x, y - 1, 7) > cover then i = math.min(5, i + 1) end
        if shade < 0.12 then i = 1 end
        img:drawPixel(x, y, PLUM[i])
        if stage >= 1 and hash(x, y, 41) < 0.05 then img:drawPixel(x, y, GLINT) end
        if stage == 2 and hash(x, y, 53) < 0.045 then img:drawPixel(x, y, SEED) end
      end
    end
  end
  img:saveAs(out .. "/block/glebe_carpet_" .. stage .. ".png")
end
for stage = 0, 2 do carpet(stage) end

-- A stalk stage: a jointed stem with leaves at its nodes, more of them as it ripens, seed heads when ripe
local function stalk(stage)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    local x = 7 + ((y // 5) % 2)
    img:drawPixel(x, y, PLUM[3 + (y % 5 == 0 and 1 or 0)])
    img:drawPixel(x + 1, y, PLUM[2])
  end
  local leaves = ({ 2, 4, 6 })[stage + 1]
  for n = 0, leaves - 1 do
    local y0 = 14 - n * 2 - (n % 2)
    local dir = (n % 2 == 0) and -1 or 1
    local x0 = dir < 0 and 7 or 8
    for i = 1, 4 do
      local x = x0 + dir * i
      local y = y0 - math.floor(i * 0.6)
      if x >= 0 and x <= 15 and y >= 0 then img:drawPixel(x, y, PLUM[math.min(5, 3 + i // 2)]) end
    end
    if stage >= 1 and hash(n, y0, 61) < 0.5 then img:drawPixel(x0 + dir * 4, y0 - 3, GLINT) end
  end
  if stage == 2 then
    for _, p in ipairs({ { 7, 0 }, { 8, 0 }, { 6, 1 }, { 9, 1 }, { 7, 1 } }) do img:drawPixel(p[1], p[2], SEED) end
  end
  img:saveAs(out .. "/block/glebe_stalk_" .. stage .. ".png")
end
for stage = 0, 2 do stalk(stage) end

-- A creeper stage: a mat of clinging tufts with tendrils hanging from it, thicker as it ripens
local function creeper(stage)
  local img = Image(16, 16, ColorMode.RGB)
  local cover = ({ 0.3, 0.55, 0.78 })[stage + 1]
  for y = 0, 15 do
    for x = 0, 15 do
      local coarse = (hash(x // 4, y // 3, 71 + stage) + hash(x, y, 13)) / 2
      if coarse < cover then
        local i = 2 + math.floor(hash(x, y, 29 + stage) * 3)
        img:drawPixel(x, y, PLUM[i])
        if stage >= 1 and hash(x, y, 43) < 0.04 then img:drawPixel(x, y, GLINT) end
        if stage == 2 and hash(x, y, 57) < 0.035 then img:drawPixel(x, y, SEED) end
      end
    end
  end
  for x = 0, 15 do
    if hash(x, 0, 83 + stage) < 0.3 then
      local len = 2 + math.floor(hash(x, 1, 89) * (3 + stage * 2))
      local top = math.floor(hash(x, 2, 97) * 10)
      for y = top, math.min(15, top + len) do img:drawPixel(x, y, PLUM[2]) end
    end
  end
  img:saveAs(out .. "/block/glebe_creeper_" .. stage .. ".png")
end
for stage = 0, 2 do creeper(stage) end

-- A canopy stage: a roof of overlapping leaves with gaps that close as it ripens
local function canopy(stage)
  local img = Image(16, 16, ColorMode.RGB)
  local cover = ({ 0.55, 0.75, 0.9 })[stage + 1]
  for y = 0, 15 do
    for x = 0, 15 do
      local coarse = (hash(x // 2, y // 2, 101 + stage) * 2 + hash(x, y, 17)) / 3
      if coarse < cover then
        local shade = hash(x // 2, y // 2, 103)
        local i = 2 + math.floor(shade * 3)
        if (x + y) % 4 == 0 then i = math.min(5, i + 1) end
        img:drawPixel(x, y, PLUM[i])
        if stage >= 1 and hash(x, y, 47) < 0.035 then img:drawPixel(x, y, GLINT) end
        if stage == 2 and hash(x, y, 59) < 0.04 then img:drawPixel(x, y, SEED) end
      end
    end
  end
  img:saveAs(out .. "/block/glebe_canopy_" .. stage .. ".png")
end
for stage = 0, 2 do canopy(stage) end

-- A root stage: dirt threaded with pale violet roots, more as it ripens, and on top a bulb once ripe
local DIRT = { hex("#593D29"), hex("#6C4A32"), hex("#79553A"), hex("#866043"), hex("#966C4A") }
local ROOT = { hex("#5A3663"), hex("#7A4E82"), hex("#B58ABB") }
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
      img:drawPixel(x % 16, y % 16, ROOT[1 + (step % 2)])
      if hash(n, step, salt + 1) < 0.5 then x = x + 1 else y = y + 1 end
    end
  end
end
for stage = 0, 2 do
  local side = Image(16, 16, ColorMode.RGB)
  dirt(side, 131)
  threads(side, 3 + stage * 3, 137 + stage)
  side:saveAs(out .. "/block/glebe_root_side_" .. stage .. ".png")
  local top = Image(16, 16, ColorMode.RGB)
  dirt(top, 139)
  threads(top, 2 + stage * 2, 149 + stage)
  if stage == 2 then
    for y = 4, 11 do
      for x = 4, 11 do
        local dx, dy = x - 7.5, y - 7.5
        local d = dx * dx + dy * dy
        if d <= 13 then top:drawPixel(x, y, d < 4 and ROOT[3] or (dx + dy < 0 and PLUM[5] or PLUM[4])) end
      end
    end
    top:drawPixel(6, 6, GLINT)
    top:drawPixel(7, 3, PLUM[3]); top:drawPixel(8, 2, PLUM[4])
  end
  top:saveAs(out .. "/block/glebe_root_top_" .. stage .. ".png")
end

-- The weed: a few arching blades with a pale bud at the tallest
local weed = Image(16, 16, ColorMode.RGB)
local blades = { { 7, 15, 3, 0 }, { 9, 14, 5, 1 }, { 5, 13, 7, -1 }, { 11, 12, 8, 2 }, { 3, 11, 9, -2 } }
for _, b in ipairs(blades) do
  local x0, top, lean = b[1], b[3], b[4]
  for y = 15, top, -1 do
    local t = (15 - y) / (15 - top)
    local x = math.floor(x0 + lean * t * t + 0.5)
    local i = 2 + math.floor(t * 3)
    weed:drawPixel(x, y, PLUM[math.min(5, i)])
    if t < 0.12 and hash(x, y, 5) < 0.5 then weed:drawPixel(x + 1, y, PLUM[2]) end
  end
end
weed:drawPixel(7, 2, GLINT)
weed:drawPixel(7, 3, hex("#6FD6C4"))
weed:drawPixel(8, 3, GLINT)
weed:saveAs(out .. "/block/void_weed.png")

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
local sap = Image(16, 16, ColorMode.RGB)
for y = 1, 3 do for x = 6, 9 do sap:drawPixel(x, y, (y == 1) and hex("#7D5934") or GLASS[3]) end end
for y = 4, 5 do for x = 5, 10 do sap:drawPixel(x, y, (x == 5 or x == 10) and GLASS[3] or GLASS[1]) end end
for y = 6, 14 do
  for x = 3, 12 do
    local edge = x == 3 or x == 12 or y == 14
    if edge then sap:drawPixel(x, y, GLASS[3])
    elseif y >= 7 then sap:drawPixel(x, y, SAP[(y >= 12) and 1 or ((x < 6) and 3 or 2)])
    else sap:drawPixel(x, y, GLASS[1]) end
  end
end
sap:drawPixel(4, 8, GLASS[2]); sap:drawPixel(4, 9, GLASS[2]); sap:drawPixel(9, 7, SEED)
sap:saveAs(out .. "/item/glebe_sap.png")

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
