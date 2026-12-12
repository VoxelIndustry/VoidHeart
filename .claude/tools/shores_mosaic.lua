-- Draws the Shores mosaic: the mural (3x4 blocks at 16 pixels each), the mask of what the renderer lights once the mosaic is whole, and the fragment item
-- cut from the mural.
-- The picture: a bay at dusk seen from the strand. The sea of nothing lies black between two lines of headlands stepping away to the horizon, a pale surf
-- at its foot, bone sand and black glass in front. On each headland stands a tall pale throne, eight in all, the nearest on the right bound in chains. Each
-- throne's seat holds an eye, and the eyes are all the mask holds: its alpha says how brightly each glows, the chained one brightest.
-- It is drawn as a scene of regions, then laid in tesserae: cells about three pixels across in running rows that never straddle two regions, each one
-- colour, with a darker joint on their right and lower sides, as on the temple mosaic.
-- Params: out=<dir> for the mural and mask, item=<dir> for the fragment's item texture
local out = app.params["out"]
local itemOut = app.params["item"]

local W, H = 48, 64
local HORIZON = 32

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end
local function hash(x, y, salt)
  local h = x * 374761393 + y * 668265263 + salt * 2246822519
  h = (h ~ (h >> 13)) * 1274126177
  h = h ~ (h >> 16)
  h = (h ~ (h >> 7)) * 2654435761
  h = h ~ (h >> 15)
  return (h & 0xFFFFFF) / 0x1000000
end

local SKY = { hex("#110B17"), hex("#170F1F"), hex("#1F1328"), hex("#2A1730"), hex("#381B37"), hex("#4A213C"), hex("#5E2A40"), hex("#723644"), hex("#854646"), hex("#93594C") }
local STAR = hex("#B8B0C8")
local SEA = { hex("#08070B"), hex("#0D0B11"), hex("#120F17") }
local SURF = { hex("#E8E4D8"), hex("#C8C2B2"), hex("#9A9486") }
local SAND = { hex("#CFC5AC"), hex("#C2B79D"), hex("#B3A78B"), hex("#A39679") }
local GLASS = { hex("#15141C"), hex("#22212C") }
-- The headlands, lighter and more violet the farther they stand, as dusk haze takes them
local CLIFF = {
  near = { hex("#221D27"), hex("#29232F"), hex("#302937") },
  mid = { hex("#302937"), hex("#38313F"), hex("#3F3746") },
  far = { hex("#433A4C"), hex("#4C4254"), hex("#564A5C") },
}
local CLIFF_TOP = { hex("#7E7668"), hex("#6A6258") }
local BONE = { hex("#E2DAC6"), hex("#D6CDB6"), hex("#C8BEA5") }
local BONE_SHADE = { hex("#A89D84"), hex("#968B72") }
local CHAIN = { hex("#1C1A20"), hex("#4A4650") }
local EYE = hex("#1E3A26")
local EYE_CHAINED = hex("#25472F")
local RIM = { hex("#D9D0BA"), hex("#C6BCA3"), hex("#B3A88E"), hex("#8F856E"), hex("#6F6654") }
local BED = hex("#141017")
local OUTLINE = hex("#0B080D")

-- Each pixel's region and, where a region is one flat colour or picks per pixel, its colour
local region = {}
local fixed = {}
local function key(x, y) return y * W + x end
local function set(x, y, name, colour)
  if x >= 3 and y >= 3 and x < W - 3 and y < H - 3 then
    region[key(x, y)] = name
    fixed[key(x, y)] = colour
  end
end

-- The sky and the sea
local function surfY(x) return 50 + math.floor(math.sin(x * 0.55) * 0.9 + hash(x, 0, 7) * 0.9) end
for y = 3, H - 4 do
  for x = 3, W - 4 do
    if y < HORIZON then set(x, y, "sky")
    elseif y < surfY(x) then set(x, y, "sea")
    elseif y == surfY(x) then set(x, y, "surf")
    elseif y == surfY(x) + 1 and hash(x, y, 3) < 0.5 then set(x, y, "surf")
    else set(x, y, "sand") end
  end
end

-- The headlands, far to near, each a mass with its sea-facing side stepping out as it falls to the water
local headlands = {
  -- side, top row, the foot where it meets the sea, the sea edge at the top, how many rows each step outward takes, the throne's height and width, eye weight
  { side = "R", top = 30, foot = 33, edge = 26, step = 3, throne = 2, width = 1, weight = 160 },
  { side = "L", top = 30, foot = 33, edge = 20, step = 3, throne = 2, width = 1, weight = 160 },
  { side = "R", top = 28, foot = 36, edge = 29, step = 4, throne = 3, width = 3, weight = 170 },
  { side = "L", top = 28, foot = 36, edge = 17, step = 4, throne = 3, width = 3, weight = 170 },
  { side = "R", top = 25, foot = 41, edge = 33, step = 6, throne = 5, width = 3, weight = 185 },
  { side = "L", top = 26, foot = 40, edge = 13, step = 6, throne = 4, width = 3, weight = 180 },
  { side = "L", top = 23, foot = 48, edge = 9, step = 7, throne = 7, width = 5, weight = 205 },
  { side = "R", top = 21, foot = 54, edge = 37, step = 7, throne = 10, width = 6, weight = 255, chained = true },
}
local eyes = {}

local function throne(cx, base, h, w, chained, weight)
  local left = cx - math.floor((w - 1) / 2)
  local right = left + w - 1
  local seat = math.max(1, math.floor(h / 3))
  for y = base - h + 1, base do
    for x = left, right do
      local inBack
      if w >= 5 then inBack = x > left and x < right
      elseif w >= 3 then inBack = x == cx
      else inBack = true end
      local isSeat = y > base - seat
      -- The arms stand a row over the seat at either end
      local isArm = w >= 5 and (x == left or x == right) and y == base - seat
      -- The crown of the back comes to a point
      local crown = y == base - h + 1 and w >= 5 and x ~= cx and x ~= cx + 1
      if (inBack or isSeat or isArm) and not crown then
        local shade = (x == right or y == base) and "bone_shade" or "bone"
        set(x, y, shade)
      end
    end
  end
  -- The eye sits in the back, a third of the way down, over the seat
  local eyeY = base - h + 1 + math.max(1, math.floor(h / 3))
  if h <= 2 then eyeY = base - h + 1 end
  local eyeW = chained and 2 or 1
  local eyeH = chained and 2 or 1
  local eyeX = (w >= 5) and cx or cx
  for dy = 0, eyeH - 1 do
    for dx = 0, eyeW - 1 do
      set(eyeX + dx, eyeY + dy, "eye", chained and EYE_CHAINED or EYE)
      eyes[#eyes + 1] = { x = eyeX + dx, y = eyeY + dy, weight = weight }
    end
  end
  if chained then
    -- Chains run from the back's shoulders down to stakes in the headland either side, and one across under the eye
    local function link(x0, y0, x1, y1)
      local steps = math.max(math.abs(x1 - x0), math.abs(y1 - y0))
      for s = 0, steps do
        local x = math.floor(x0 + (x1 - x0) * s / steps + 0.5)
        local y = math.floor(y0 + (y1 - y0) * s / steps + 0.5)
        set(x, y, "chain", CHAIN[(s % 2) + 1])
      end
    end
    link(left + 1, base - h + 2, left - 3, base + 1)
    link(right - 1, base - h + 2, right + 3, base + 1)
    link(left - 1, eyeY + 3, right + 1, eyeY + 3)
  end
end

for i, land in ipairs(headlands) do
  land.depth = i <= 2 and "far" or i <= 6 and "mid" or "near"
  for y = land.top, land.foot do
    local out = math.floor((y - land.top) / land.step)
    for x = 3, W - 4 do
      local inside
      if land.side == "R" then inside = x >= land.edge - out else inside = x <= land.edge + out end
      if inside and y < surfY(x) + 2 then
        if y == land.top then set(x, y, "cliff_top") else set(x, y, "cliff_" .. land.depth) end
      end
    end
  end
  -- Each throne stands near its headland's tip, so the nearer headlands never hide it
  local inset = math.floor((land.width + 1) / 2)
  local cx = land.side == "R" and land.edge + inset or land.edge - inset
  if land.chained then cx = 39 end
  throne(cx, land.top - 1, land.throne, land.width, land.chained, land.weight)
end

-- A dark line round each throne, as a mosaic sets its figures off from the ground
local outline = {}
for y = 3, H - 4 do
  for x = 3, W - 4 do
    local name = region[key(x, y)]
    if name == "sky" or name == "cliff_top" or (name and name:sub(1, 6) == "cliff_") then
      for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local other = region[key(x + d[1], y + d[2])]
        if other == "bone" or other == "bone_shade" then outline[#outline + 1] = { x, y } break end
      end
    end
  end
end
for _, at in ipairs(outline) do set(at[1], at[2], "outline", OUTLINE) end

-- Black glass where the surf licks the sand
for y = 50, H - 4 do
  for x = 3, W - 4 do
    if region[key(x, y)] == "sand" and y <= surfY(x) + 3 and hash(x, y, 11) < 0.16 then set(x, y, "glass") end
  end
end

-- Tesserae: running rows three pixels tall, three wide, each row shifted, a cell never straddling two regions
local function cellOf(x, y)
  local row = math.floor(y / 3)
  local shift = (row % 3)
  return math.floor((x + shift) / 3), row
end
local function tesseraKey(x, y)
  local c, r = cellOf(x, y)
  return (region[key(x, y)] or "rim") .. ":" .. c .. ":" .. r
end

local function pick(list, h) return list[math.min(#list, 1 + math.floor(h * #list))] end
local function colourOf(x, y)
  local name = region[key(x, y)]
  local c, r = cellOf(x, y)
  local h = hash(c, r, #(name or "") * 13)
  if fixed[key(x, y)] then return fixed[key(x, y)] end
  if name == "sky" then
    -- The dusk deepens upward, each tessera taking the band at its middle, now and then one off
    local mid = r * 3 + 1
    local band = math.floor((mid - 3) / (HORIZON - 3) * #SKY) + 1
    if h < 0.15 then band = band - 1 elseif h > 0.88 then band = band + 1 end
    band = math.max(1, math.min(#SKY, band))
    if mid < 15 and hash(x, y, 5) < 0.012 then return STAR end
    return SKY[band]
  elseif name == "sea" then return pick(SEA, h)
  elseif name == "surf" then return pick(SURF, hash(x, y, 9))
  elseif name == "sand" then return pick(SAND, h)
  elseif name == "glass" then return pick(GLASS, hash(x, y, 13))
  elseif name == "cliff_far" then return pick(CLIFF.far, h)
  elseif name == "cliff_mid" then return pick(CLIFF.mid, h)
  elseif name == "cliff_near" then return pick(CLIFF.near, h)
  elseif name == "cliff_top" then return pick(CLIFF_TOP, hash(x, y, 17))
  elseif name == "bone" then return pick(BONE, h)
  elseif name == "bone_shade" then return pick(BONE_SHADE, h)
  end
  return BED
end

-- Small shapes are set pixel by pixel, so the eyes, chains and thrones keep their outline; only the wide fields get joints
local JOINTED = { sky = 0.8, sea = 0.7, sand = 0.84, cliff_far = 0.84, cliff_mid = 0.8, cliff_near = 0.78 }

local mural = Image(W, H, ColorMode.RGB)
local function put(img, x, y, c) img:drawPixel(x, y, app.pixelColor.rgba(c[1], c[2], c[3], 255)) end
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local c
    if region[key(x, y)] then
      c = colourOf(x, y)
      local shade = JOINTED[region[key(x, y)]]
      if shade then
        local here = tesseraKey(x, y)
        local right = x + 1 < W - 3 and region[key(x + 1, y)] == region[key(x, y)] and tesseraKey(x + 1, y) ~= here
        local below = y + 1 < H - 3 and region[key(x, y + 1)] == region[key(x, y)] and tesseraKey(x, y + 1) ~= here
        if right or below then c = { math.floor(c[1] * shade), math.floor(c[2] * shade), math.floor(c[3] * shade) } end
      end
    elseif x == 2 or y == 2 or x == W - 3 or y == H - 3 then
      c = BED
    else
      -- The rim: pale tesserae, lit along its top and left, shaded along its bottom and right
      local lit = (y <= 1 or x <= 1)
      local shadow = (y >= H - 2 or x >= W - 2)
      local along = (y <= 1 or y >= H - 2) and x or y
      local t = math.floor((along + ((y <= 1 or y >= H - 2) and 0 or 1)) / 3)
      local h = hash(t, (y <= 1 or y >= H - 2) and 1 or 2, x <= 1 and 3 or 4)
      c = lit and RIM[1 + math.floor(h * 2)] or shadow and RIM[3 + math.floor(h * 2)] or RIM[2]
      if (along % 3) == 2 then c = { math.floor(c[1] * 0.78), math.floor(c[2] * 0.78), math.floor(c[3] * 0.78) } end
    end
    put(mural, x, y, c)
  end
end

local mask = Image(W, H, ColorMode.RGB)
mask:clear(app.pixelColor.rgba(0, 0, 0, 0))
for _, eye in ipairs(eyes) do
  mask:drawPixel(eye.x, eye.y, app.pixelColor.rgba(79, 200, 106, eye.weight))
end

local function save(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end

save(mural, out .. "/shores.png")
save(mask, out .. "/shores_lines.png")

-- The fragment: a chip of the left headland's throne against the dusk, its eye lit, with a broken outline
if itemOut then
  local rows = {
    [1] = { 5, 10 }, [2] = { 3, 12 }, [3] = { 2, 13 }, [4] = { 2, 14 }, [5] = { 1, 14 }, [6] = { 1, 14 }, [7] = { 2, 14 },
    [8] = { 1, 13 }, [9] = { 2, 13 }, [10] = { 2, 12 }, [11] = { 3, 13 }, [12] = { 3, 12 }, [13] = { 5, 11 }, [14] = { 6, 9 }
  }
  local function inside(x, y)
    local span = rows[y]
    return span ~= nil and x >= span[1] and x <= span[2]
  end
  local item = Image(16, 16, ColorMode.RGB)
  item:clear(app.pixelColor.rgba(0, 0, 0, 0))
  local OX, OY = 0, 12
  local LIT = hex("#4FC86A")
  for y = 0, 15 do
    for x = 0, 15 do
      if inside(x, y) then
        local edge = not (inside(x - 1, y) and inside(x + 1, y) and inside(x, y - 1) and inside(x, y + 1))
        if edge then
          put(item, x, y, OUTLINE)
        elseif region[key(OX + x, OY + y)] == "eye" then
          put(item, x, y, LIT)
        else
          item:drawPixel(x, y, mural:getPixel(OX + x, OY + y))
        end
      end
    end
  end
  save(item, itemOut .. "/shores_mosaic_fragment.png")
end
