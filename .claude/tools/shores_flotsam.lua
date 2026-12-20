-- Draws what the tide of nothing leaves on the Shores' strand, each sheet dry and wet (_wet), the wet one darker, bluer and glinting with starry specks:
-- an overworld's plank crate, its planks soaked near black with battens at its corners and its rope of blackened hemp; a Daedalus case of dark steel
-- plates, riveted, rust running down from the rivets, its bands and latch; and a dungeon's sack of pale cloth, which the game dyes by its theme, under a
-- net of dark cord. Salt crusts every one at its foot, where the sheets' bottom rows stand at the ash (ShoresModels takes a side's rows from the height it
-- stands at), and on the sack it lies on the net, which the dye leaves alone.
-- Params: out=<dir> (a textures/block/shores folder)
local out = app.params["out"]
local pc = app.pixelColor

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end

-- Planks soaked near black, a little brown left in them
local WOOD  = { hex("#17130F"), hex("#1F1914"), hex("#282019"), hex("#31281F"), hex("#3B3126"), hex("#463A2E"), hex("#524437") }
-- Hemp darkened by the nothing, paler than the planks it binds
local ROPE  = { hex("#2E281F"), hex("#3D352A"), hex("#4D4436"), hex("#5E5442"), hex("#70654F") }
-- Dark steel, a little blue in it
local STEEL = { hex("#111418"), hex("#181C21"), hex("#20252B"), hex("#292F36"), hex("#333A42"), hex("#3F4750"), hex("#4D565F") }
local RUST  = { hex("#2A1610"), hex("#3D1F13"), hex("#552A16"), hex("#6E3819") }
-- The sea's salt, grey where thin to off-white where it has built up
local SALT  = { hex("#5E5D59"), hex("#7E7C75"), hex("#A19D93"), hex("#C2BEB2") }
-- Pale cloth for the dye to colour, and the net's cord
local CLOTH = { hex("#6E6E6E"), hex("#828282"), hex("#969696"), hex("#AAAAAA"), hex("#BCBCBC"), hex("#CCCCCC"), hex("#DADADA") }
local CORD  = { hex("#110F0C"), hex("#1B1814"), hex("#27231C"), hex("#34302A") }
-- The wet sheets' glints, the nothing's own starlight
local STARS = { hex("#D8E6FF"), hex("#A9BEF2"), hex("#C2AEEE") }

-- How much darker and bluer a wet sheet is, and how many glints it carries
local WET_DARK  = 0.74
local WET_BLUE  = 1.12
local WET_STARS = 2

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function pick(ramp, index) return ramp[clamp(math.floor(index + 0.5), 1, #ramp)] end

-- A sheet as a grid of colours, nil where it is clear
local function sheet()
  local px = {}
  for y = 0, 15 do px[y] = {} end
  return px
end

local function save(px, name)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local c = px[y][x]
      img:drawPixel(x, y, c and pc.rgba(c[1], c[2], c[3], 255) or pc.rgba(0, 0, 0, 0))
    end
  end
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

-- The wet sheet: every colour darker and bluer, and a few glints on what is solid, more of them low down where the tide left it last
local function wet(px, stars)
  local w = sheet()
  for y = 0, 15 do
    for x = 0, 15 do
      local c = px[y][x]
      if c then
        w[y][x] = { math.floor(c[1] * WET_DARK * 0.92), math.floor(c[2] * WET_DARK * 0.96), math.floor(clamp(c[3] * WET_DARK * WET_BLUE, 0, 255)) }
      end
    end
  end
  local placed, tries = 0, 0
  while placed < (stars or WET_STARS) and tries < 200 do
    tries = tries + 1
    local x, y = math.floor(rand() * 16), math.floor(4 + rand() * rand() * 12)
    y = 15 - (y - 4)
    if w[y][x] and y >= 4 then
      w[y][x] = STARS[1 + math.floor(rand() * #STARS)]
      placed = placed + 1
    end
  end
  return w
end

-- Smooth noise that wraps at 16 both ways
local function periodicNoise(cellW, cellH)
  local nx, ny = 16 // cellW, 16 // cellH
  local lattice = {}
  for j = 0, ny - 1 do
    lattice[j] = {}
    for i = 0, nx - 1 do lattice[j][i] = rand() end
  end
  local function at(i, j) return lattice[j % ny][i % nx] end
  return function(x, y)
    local fx, fy = x / cellW, y / cellH
    local i0, j0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i0, fy - j0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

-- Salt crusting a sheet's foot: thick on its last two rows, the lower of which is sunk in the ash, thinning up from them, in patches
local function salt(px, rows, share, solidOnly)
  local crust = periodicNoise(4, 2)
  for y = 15 - rows, 15 do
    local up = math.max(0, 14 - y) / rows
    for x = 0, 15 do
      if (not solidOnly or px[y][x]) and crust(x, y) * (1 - up * 0.9) + rand() * 0.3 > 1 - share then
        px[y][x] = pick(SALT, 0.8 + (1 - up) * 2.0 + (rand() - 0.5) * 0.8)
      end
    end
  end
end

-- Planks running along the sheet, seams every four rows (or columns, across), battens at two columns with a nail each, soaked darker at the foot
local function planks(px, across, battens, base)
  local grain = across and periodicNoise(16, 2) or periodicNoise(2, 16)
  local fine = periodicNoise(4, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local along, row = across and y or x, across and x or y
      local plank = row // 4
      local seam = row % 4 == 0
      local index = base + (plank % 2 == 0 and 0.3 or -0.2) + (grain(x, y) - 0.5) * 2.2 + (fine(x, y) - 0.5) * 0.6 + (rand() - 0.5) * 0.5
      if not across then index = index - math.max(0, y - 11) * 0.35 end
      if row % 4 == 1 then index = index + 0.9 end
      if seam then index = 0.6 + rand() * 0.6 end
      if rand() < 0.04 then index = index - 1.2 end
      px[y][x] = pick(WOOD, index)
    end
  end
  for _, b in ipairs(battens) do
    for y = 0, 15 do
      for x = 0, 15 do
        local at = across and y or x
        if at == b then
          local row = across and x or y
          local index = base + 1.4 + (rand() - 0.5) * 0.7
          if not across then index = index - math.max(0, y - 11) * 0.35 end
          if row % 4 == 2 then index = 5.6 end
          px[y][x] = pick(WOOD, index)
        end
      end
    end
  end
end

-- Steel plate with a lit top edge, rivets along rows, rust run down from them and a seam
local function plate(px, top, rivetRows, rivetStep, seamColumn, base)
  local fine = periodicNoise(4, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local index = base + (fine(x, y) - 0.5) * 0.9 + (rand() - 0.5) * 0.5
      if y == top then index = base + 2 end
      if y == top + 1 then index = base + 0.8 end
      if x == seamColumn then index = 1.2 end
      if rand() < 0.03 then index = index - 1.3 end
      px[y][x] = pick(STEEL, index)
    end
  end
  for _, ry in ipairs(rivetRows) do
    for x = 1, 15, rivetStep do
      if x ~= seamColumn then
        px[ry][x] = pick(STEEL, 6.4)
        if ry + 1 <= 15 then px[ry + 1][x] = pick(STEEL, 1.4) end
        -- Rust run down from about half of them
        if rand() < 0.5 then
          local run = 1 + math.floor(rand() * 4)
          for d = 1, run do
            if ry + 1 + d <= 15 then px[ry + 1 + d][x] = pick(RUST, 4 - d * 0.8 + rand() * 0.6) end
          end
        end
      end
    end
  end
end

-- Blackened hemp twisted along the sheet: strands slanting across every column
local function rope(px)
  for y = 0, 15 do
    for x = 0, 15 do
      local twist = (x + y) % 3
      local index = (twist == 0 and 1.4 or twist == 1 and 3.0 or 4.1) + (rand() - 0.5) * 0.8
      px[y][x] = pick(ROPE, index)
    end
  end
end

-- Pale cloth in a coarse weave, folds running down it, soaked a little darker at its foot
local function cloth(px)
  local folds = periodicNoise(4, 16)
  local fine = periodicNoise(2, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local index = 4.6 + (folds(x, y) - 0.5) * 3.0 + (fine(x, y) - 0.5) * 0.8 + ((x + y) % 2 == 0 and 0.35 or -0.35) + (rand() - 0.5) * 0.4
      index = index - math.max(0, y - 11) * 0.45
      px[y][x] = pick(CLOTH, index)
    end
  end
end

-- A net of dark cord in diamonds over the cloth, knotted where its cords cross, clear between
local function net(px)
  for y = 0, 15 do
    for x = 0, 15 do
      local a, b = (x + y) % 5, (x - y + 16) % 5
      if a == 0 and b == 0 then
        px[y][x] = pick(CORD, 3.6)
      elseif a == 0 or b == 0 then
        px[y][x] = pick(CORD, 1.6 + rand() * 1.4)
      end
    end
  end
end

-- The wet sheets' glints laid over them lit, a few specks of the nothing's starlight on clear ground
local function glints()
  local px = sheet()
  local placed = 0
  while placed < 9 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    if not px[y][x] then
      px[y][x] = STARS[1 + placed % #STARS]
      placed = placed + 1
    end
  end
  return px
end

local function both(name, px, stars)
  save(px, name)
  save(wet(px, stars), name .. "_wet")
end

-- The crate: planks along its sides with battens at the corners each face shows, across its top
reseed(11)
local px = sheet(); planks(px, false, { 2, 13 }, 3.4); salt(px, 3, 0.36); both("flotsam_crate_side", px)
reseed(12)
px = sheet(); planks(px, false, { 3, 12 }, 3.2); salt(px, 3, 0.36); both("flotsam_crate_end", px)
reseed(13)
px = sheet(); planks(px, true, { 3, 12 }, 3.6); salt(px, 2, 0.12); both("flotsam_crate_top", px, 4)
reseed(14)
px = sheet(); rope(px); salt(px, 3, 0.4); both("flotsam_crate_rope", px, 3)

-- The case: plates riveted along their top and foot, a seam down the middle of its side, a latch on its end
reseed(21)
px = sheet(); plate(px, 8, { 9, 14 }, 3, 8, 3.4); salt(px, 3, 0.34); both("flotsam_case_side", px)
reseed(22)
px = sheet(); plate(px, 8, { 9 }, 3, -1, 3.2)
for y = 10, 12 do for x = 7, 8 do px[y][x] = pick(STEEL, y == 10 and 6 or 1.6) end end
px[12][7] = pick(RUST, 3); salt(px, 3, 0.34); both("flotsam_case_end", px)
reseed(23)
px = sheet(); plate(px, 4, { 5, 10 }, 3, 8, 3.6); salt(px, 2, 0.1); both("flotsam_case_top", px, 4)
reseed(24)
px = sheet(); plate(px, -1, { 9, 12, 15 }, 1, -1, 2.2); salt(px, 2, 0.4); both("flotsam_case_band", px, 3)

-- The sack: its cloth for the dye, and the net over it with the salt crusting its foot
reseed(31)
px = sheet(); cloth(px); save(px, "flotsam_bundle_cloth"); save(wet(px, 0), "flotsam_bundle_cloth_wet")
reseed(32)
px = sheet(); net(px); salt(px, 3, 0.36); both("flotsam_bundle_net", px, 7)

reseed(41)
save(glints(), "flotsam_glints")
