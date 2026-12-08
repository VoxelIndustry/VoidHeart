-- Draws the Rime Bastion's block textures: the keep's grey ashlar and its frosted, cracked, chiseled and polished cuts, its flagstones and
-- pillar, the glacier stone it is frozen into, black void-ice and the rime crust lying on ledges.
-- Also the hazards' textures: icicles, the draft breach, the frozen effigy's shell and its cracks (in ../entity), and the hazards' particles
-- (in ../particle).
-- Params: out=<dir> (a textures/block folder)
local out = app.params["out"]
local pc = app.pixelColor

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Cold grey stone, dark to light
local S = { hex("#2E323A"), hex("#3A3F48"), hex("#464C56"), hex("#525964"), hex("#5E6672"), hex("#6B7480"), hex("#7A8490"), hex("#8A94A0") }
local MORTAR = hex("#262A31")
-- Rime, grey-blue to white
local F = { hex("#8E9DAD"), hex("#A9B8C6"), hex("#C4D2DE"), hex("#DDE8F0"), hex("#F2F8FB") }
-- Void-ice, black to its pale fracture
local I = { hex("#07090F"), hex("#0C1019"), hex("#121826"), hex("#1A2335"), hex("#263349"), hex("#3A4D6A"), hex("#6F8DB4") }

local function newImage(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end
local function put(img, x, y, c) img:drawPixel(x % img.width, y % img.height, c) end
local function get(img, x, y) return img:getPixel(x % img.width, y % img.height) end

local function save(img, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end

-- Smooth value noise on a wrapping lattice, so anything drawn from it tiles
local function periodicNoise(cw, ch, nx, ny)
  local lat = {}
  for j = 0, ny - 1 do
    lat[j] = {}
    for i = 0, nx - 1 do lat[j][i] = rand() end
  end
  local function at(i, j) return lat[j % ny][i % nx] end
  return function(x, y)
    local fx, fy = x / cw, y / ch
    local i0, j0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i0, fy - j0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

-- Stone grain: two octaves of tiling noise mapped onto the grey ramp around a base shade
local function grain(base, spread)
  local coarse = periodicNoise(8, 8, 2, 2)
  local fine = periodicNoise(2, 2, 8, 8)
  return function(x, y)
    local n = coarse(x, y) * 0.6 + fine(x, y) * 0.4 + (rand() - 0.5) * 0.35
    return S[clamp(math.floor(base + (n - 0.5) * spread * 2 + 0.5), 1, #S)]
  end
end

local function frostSpeck(img, x, y, chance, level)
  if rand() < chance then put(img, x, y, F[clamp(level + math.floor(rand() * 2), 1, #F)]) end
end

-- The glacier stone the keep is frozen into: rough cold grey with rime caught in its pores
local function rimeStone()
  reseed(11)
  local img = newImage(16, 16)
  local g = grain(4, 2.2)
  for y = 0, 15 do
    for x = 0, 15 do
      put(img, x, y, g(x, y))
      frostSpeck(img, x, y, 0.05, 1)
    end
  end
  return img
end

-- Courses of ashlar 4 high, blocks 8 long, every other course set over by half. Each block gets a shade of its own,
-- lit along its top and shaded along its foot, and rime settles on its upper edge.
local function bricks(seedValue, frostRows, frostChance, cracks)
  reseed(seedValue)
  local img = newImage(16, 16)
  local g = grain(5, 1.4)
  for course = 0, 3 do
    local offset = (course % 2) * 4
    for block = 0, 1 do
      local shade = ({ -1, 0, 0, 1 })[math.floor(rand() * 4) + 1]
      local x0 = block * 8 + offset
      for dy = 0, 2 do
        for dx = 0, 6 do
          local x, y = x0 + dx, course * 4 + dy
          local c = g(x, y)
          local idx = 1
          for k = 1, #S do if S[k] == c then idx = k end end
          idx = idx + shade
          if dy == 0 and dx < 6 and rand() < 0.7 then idx = idx + 1 end
          if dy == 2 or dx == 6 then idx = idx - 1 end
          idx = math.min(idx, 6)
          put(img, x, y, S[clamp(idx, 2, #S)])
          if dy < frostRows then frostSpeck(img, x, y, frostChance * (dy == 0 and 1 or 0.45), 2) end
        end
      end
      for dy = 0, 3 do put(img, x0 + 7, course * 4 + dy, MORTAR) end
      for dx = 0, 7 do put(img, x0 + dx, course * 4 + 3, MORTAR) end
    end
  end
  if cracks then
    for _, crack in ipairs(cracks) do
      local x, y = crack[1], crack[2]
      for _ = 1, crack[3] do
        put(img, x, y, MORTAR)
        if rand() < 0.5 then x = x + (rand() < 0.5 and -1 or 1) end
        y = y + 1
      end
    end
  end
  return img
end

-- Rime lying thick on a face: grey-blue hollows, white crystals, the odd bright glint
local function rime(seedValue, low)
  reseed(seedValue)
  local img = newImage(16, 16)
  local drift = periodicNoise(8, 8, 2, 2)
  local crystal = periodicNoise(2, 2, 8, 8)
  for y = 0, 15 do
    for x = 0, 15 do
      local n = drift(x, y) * 0.55 + crystal(x, y) * 0.45 + (rand() - 0.5) * 0.25
      local idx = clamp(math.floor(low + n * 3.2), 1, 4)
      put(img, x, y, F[idx])
      if rand() < 0.025 then put(img, x, y, F[5]) end
    end
  end
  return img
end

-- Bricks whose top course is buried in rime that hangs in short drips over the joint below
local function frostedSide()
  local img = bricks(23, 1, 0.5)
  reseed(29)
  local depth = {}
  for x = 0, 15 do depth[x] = 2 + (rand() < 0.4 and 1 or 0) + (rand() < 0.15 and 2 or 0) end
  for x = 0, 15 do
    for y = 0, depth[x] - 1 do
      local idx = y == depth[x] - 1 and 2 or (rand() < 0.3 and 4 or 3)
      put(img, x, y, F[idx])
    end
  end
  return img
end

-- The keep's ashlar cut larger: courses courseH high, blocks blockW long, every other course set over by half a block. Shares the
-- bricks' grain, mortar and light, each block lit along its top and shaded along its foot, so the cuts read as one masonry.
-- face(img, x, y, dx, dy, w, h, idx) may change a pixel's shade inside a block, where w and h are the block's face without its joints.
local function ashlar(seedValue, courseH, blockW, spread, face)
  reseed(seedValue)
  local img = newImage(16, 16)
  local g = grain(5, spread)
  for course = 0, 16 / courseH - 1 do
    local offset = (course % 2) * (blockW / 2)
    for block = 0, 16 / blockW - 1 do
      local shade = ({ -1, 0, 0, 1 })[math.floor(rand() * 4) + 1]
      local x0 = block * blockW + offset
      local w, h = blockW - 1, courseH - 1
      for dy = 0, h - 1 do
        for dx = 0, w - 1 do
          local x, y = x0 + dx, course * courseH + dy
          local c = g(x, y)
          local idx = 1
          for k = 1, #S do if S[k] == c then idx = k end end
          idx = idx + shade
          if dy == 0 and dx < w - 1 and rand() < 0.7 then idx = idx + 1 end
          if dy == h - 1 or dx == w - 1 then idx = idx - 1 end
          if face then idx = face(dx, dy, w, h, idx) end
          put(img, x, y, S[clamp(math.min(idx, 6), 2, #S)])
          if dy == 0 then frostSpeck(img, x, y, 0.3, 2) end
        end
      end
      for dy = 0, courseH - 1 do put(img, x0 + blockW - 1, course * courseH + dy, MORTAR) end
      for dx = 0, blockW - 1 do put(img, x0 + dx, course * courseH + courseH - 1, MORTAR) end
    end
  end
  return img
end

-- Square dressed blocks two courses high, each with a drafted margin around a field tooled in fine vertical strokes,
-- the keep's cut for its corners, lintels and string courses
local function chiseled()
  return ashlar(37, 8, 8, 1, function(dx, dy, w, h, idx)
    local margin = math.min(dx, dy, w - 1 - dx, h - 1 - dy)
    if margin == 1 then
      -- The sunk field's edge: lit where the light falls into it from above and the left, in shadow below and to the right
      return (dx == 1 or dy == 1) and idx - 1 or idx + 1
    elseif margin >= 2 then
      return idx - ((dx + (dy % 3 == 0 and 1 or 0)) % 2)
    end
    return idx
  end)
end

-- Long smooth blocks two courses high, dressed flat for the panels between the keep's buttresses
local function polished()
  return ashlar(41, 8, 16, 1.1, nil)
end

-- Irregular flags laid without courses: the nearest of a few wrapping seeds picks each stone, and seams run where two are about as near
local function flagstones()
  reseed(53)
  local img = newImage(16, 16)
  local seeds = {}
  for i = 1, 7 do seeds[i] = { rand() * 16, rand() * 16, ({ -1, 0, 0, 1, 1 })[math.floor(rand() * 5) + 1] } end
  local g = grain(5, 1.2)
  local warpX = periodicNoise(4, 4, 4, 4)
  local warpY = periodicNoise(4, 4, 4, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local best, second, shade = 1e9, 1e9, 0
      for _, s in ipairs(seeds) do
        for oy = -16, 16, 16 do
          for ox = -16, 16, 16 do
            local wx = x + 0.5 + (warpX(x, y) - 0.5) * 2.4
            local wy = y + 0.5 + (warpY(x, y) - 0.5) * 2.4
            local dx, dy = wx - s[1] - ox, wy - s[2] - oy
            local dist = math.sqrt(dx * dx + dy * dy)
            if dist < best then second = best; best = dist; shade = s[3]
            elseif dist < second then second = dist end
          end
        end
      end
      if second - best < 0.85 then
        put(img, x, y, MORTAR)
      else
        local c = g(x, y)
        local idx = 1
        for k = 1, #S do if S[k] == c then idx = k end end
        put(img, x, y, S[clamp(idx + shade, 2, #S)])
        frostSpeck(img, x, y, second - best < 2.2 and 0.3 or 0.02, 1)
      end
    end
  end
  return img
end

-- A round column's shaft in flutes, and its cut end in rings
local function pillarSide()
  reseed(61)
  local img = newImage(16, 16)
  local g = grain(5, 1)
  local flute = { [0] = 3, 6, 6, 5, 4, 3, 6, 5, 5, 4, 3, 6, 5, 5, 4, 3 }
  for y = 0, 15 do
    for x = 0, 15 do
      local c = g(x, y)
      local idx = 1
      for k = 1, #S do if S[k] == c then idx = k end end
      put(img, x, y, S[clamp(math.floor((idx + flute[x]) / 2 + 0.5), 2, #S)])
      if flute[x] == 6 then frostSpeck(img, x, y, 0.08, 2) end
    end
  end
  return img
end

local function pillarTop()
  reseed(67)
  local img = newImage(16, 16)
  local g = grain(5, 1)
  for y = 0, 15 do
    for x = 0, 15 do
      put(img, x, y, g(x, y))
      local r = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
      if r > 6.6 and r < 7.6 then put(img, x, y, S[3]) end
      if r > 3.6 and r < 4.5 then put(img, x, y, S[4]) end
      if r > 7.6 then put(img, x, y, S[2]) end
    end
  end
  return img
end

-- Black ice, nearly opaque, shot through with a few pale fractures and bubbles caught deep inside
local function voidIce()
  reseed(71)
  local img = newImage(16, 16)
  local depth = periodicNoise(8, 8, 2, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local n = depth(x, y) + (rand() - 0.5) * 0.2
      local idx = clamp(math.floor(1 + n * 3.4), 1, 4)
      put(img, x, y, pc.rgba(pc.rgbaR(I[idx]), pc.rgbaG(I[idx]), pc.rgbaB(I[idx]), 226))
    end
  end
  for _, f in ipairs({ { 2, 1, 7, 1 }, { 9, 6, 6, -1 }, { 4, 10, 4, 1 } }) do
    local x, y = f[1], f[2]
    for step = 1, f[3] do
      local c = step == math.floor(f[3] / 2) and I[7] or I[5 + (step % 2)]
      put(img, x, y, pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), 240))
      x = x + f[4]
      y = y + (rand() < 0.6 and 1 or 0)
    end
  end
  for _, b in ipairs({ { 12, 2 }, { 6, 13 }, { 13, 12 } }) do
    put(img, b[1], b[2], pc.rgba(pc.rgbaR(I[5]), pc.rgbaG(I[5]), pc.rgbaB(I[5]), 236))
  end
  return img
end

-- Hazards ----------------------------------------------------------------------------------------------------------

local function withAlpha(c, a) return pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), a) end

-- Icicle: pale blue-white ice with a darker core down its middle columns, streaked along its length
local CORE = { hex("#5F7EA6"), hex("#7795BC"), hex("#93AFD0") }
local function icicle(seedValue, tipFade)
  reseed(seedValue)
  local img = newImage(16, 16)
  -- Shade by column, the core in the middle, rime white at the edges
  local cols = { 3, 4, 4, 3, 3, 2, 1, 1, 1, 1, 2, 3, 3, 4, 4, 3 }
  for y = 0, 15 do
    for x = 0, 15 do
      local k = cols[x + 1] + (rand() < 0.18 and (rand() < 0.5 and -1 or 1) or 0)
      local c
      if k <= 1 then c = CORE[1 + math.floor(rand() * 2)]
      elseif k == 2 then c = CORE[3]
      else c = F[clamp(k - 1, 1, #F)] end
      -- Toward a tip the core thins out and everything whitens
      if tipFade and y >= 8 then
        local w = (y - 7) / 8
        if rand() < w then c = F[clamp(4 + math.floor(rand() * 2), 1, #F)] end
      end
      put(img, x, y, c)
    end
  end
  -- A few long streaks of air caught in the ice
  for _, sx in ipairs({ 2, 7, 12 }) do
    local y0 = math.floor(rand() * 6)
    for y = y0, y0 + 5 + math.floor(rand() * 5) do put(img, sx, y, F[5]) end
  end
  return img
end

-- A draft breach: a course of rime bricks split by a narrow black slit, frost blown out across its lips
local function breach()
  local img = bricks(17, 1, 0.35)
  reseed(83)
  for y = 2, 13 do
    for x = 7, 8 do
      put(img, x, y, (y == 2 or y == 13) and I[2] or I[1])
    end
    for _, x in ipairs({ 6, 9 }) do
      if rand() < 0.75 then put(img, x, y, F[clamp(2 + math.floor(rand() * 3), 1, #F)]) end
    end
    for _, x in ipairs({ 5, 10 }) do
      if rand() < 0.3 then put(img, x, y, F[1 + math.floor(rand() * 2)]) end
    end
  end
  return img
end

-- The effigy's shell: clear dark ice the mob shows through, faint fractures in it and frost on the rim of the pair of blocks.
-- part: "lower" frosts its foot, "upper" its head, "end" every edge.
local function effigyIce(seedValue, part)
  reseed(seedValue)
  local img = newImage(16, 16)
  local depth = periodicNoise(8, 8, 2, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local n = depth(x, y) + (rand() - 0.5) * 0.2
      local c = I[clamp(math.floor(3 + n * 3), 3, 5)]
      put(img, x, y, withAlpha(c, n > 0.55 and 132 or 112))
    end
  end
  for _, f in ipairs({ { 3, 2, 5, 1 }, { 12, 9, 4, -1 } }) do
    local x, y = f[1], f[2]
    for _ = 1, f[3] do
      put(img, x, y, withAlpha(I[6], 170))
      x = x + f[4]
      y = y + (rand() < 0.6 and 1 or 0)
    end
  end
  local function rim(x, y)
    put(img, x, y, withAlpha(F[clamp(1 + math.floor(rand() * 3), 1, #F)], 210))
  end
  for i = 0, 15 do
    rim(0, i)
    rim(15, i)
    if part ~= "upper" then rim(i, 15) end
    if part ~= "lower" then rim(i, 0) end
  end
  return img
end

-- Cracks spreading over the effigy's shell: five frames, each a block wide and two tall, stacked. Three cracks start at
-- their own points and branch as they run, so the last frame holds everything the earlier ones did.
local function effigyCracks()
  reseed(97)
  local frames = 5
  local img = newImage(16, 32 * frames)
  local paths = {}
  for _, origin in ipairs({ { 4, 9 }, { 11, 18 }, { 6, 26 }, { 12, 4 } }) do
    for branch = 1, 3 do
      local path = {}
      local x, y = origin[1], origin[2]
      local dx = branch == 1 and -1 or 1
      local dy = branch == 3 and 1 or -1
      for step = 1, 16 do
        path[#path + 1] = { x, y }
        local movedX = rand() < 0.6
        if movedX then x = x + dx end
        if rand() < 0.6 then
          -- Keep the line joined edge to edge, so it reads as one crack at a distance
          if movedX then path[#path + 1] = { x, y } end
          y = y + dy
        end
        if rand() < 0.15 then dx = -dx end
        if x < 0 or x > 15 or y < 0 or y > 31 then break end
      end
      paths[#paths + 1] = path
    end
  end
  local white = hex("#FFFFFF")
  for frame = 0, frames - 1 do
    local share = (frame + 1) / frames
    for _, path in ipairs(paths) do
      local n = math.max(1, math.floor(#path * share + 0.5))
      for i = 1, n do
        local p = path[i]
        img:drawPixel(p[1], frame * 32 + p[2], white)
      end
    end
  end
  return img
end

-- Particles: a flake, a wind streak, a puff of fine snow and a four-pointed glint, all near white since the particle tints them
local function flake()
  local img = newImage(4, 4)
  for _, p in ipairs({ { 1, 1 }, { 2, 1 }, { 1, 2 }, { 2, 2 } }) do put(img, p[1], p[2], F[5]) end
  for _, p in ipairs({ { 1, 0 }, { 3, 1 }, { 0, 2 }, { 2, 3 } }) do put(img, p[1], p[2], withAlpha(F[4], 150)) end
  return img
end

local function gust()
  local img = newImage(16, 16)
  for x = 1, 14 do
    local a = (x < 4 or x > 11) and 110 or ((x < 6 or x > 9) and 190 or 255)
    put(img, x, 7, withAlpha(F[5], a))
  end
  for x = 5, 10 do put(img, x, 8, withAlpha(F[4], 90)) end
  return img
end

local function haze()
  reseed(101)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local r = math.sqrt(dx * dx + dy * dy) / 7.5 + (rand() - 0.5) * 0.15
      local a = 0
      if r < 0.45 then a = 200
      elseif r < 0.7 then a = 140
      elseif r < 0.9 then a = ((x + y) % 2 == 0) and 90 or 0
      elseif r < 1.0 then a = ((x + y) % 4 == 0) and 60 or 0 end
      if a > 0 then put(img, x, y, withAlpha(F[5], a)) end
    end
  end
  return img
end

local function glint()
  local img = newImage(5, 5)
  put(img, 2, 2, hex("#FFFFFF"))
  for _, p in ipairs({ { 2, 1 }, { 2, 3 }, { 1, 2 }, { 3, 2 } }) do put(img, p[1], p[2], F[5]) end
  for _, p in ipairs({ { 2, 0 }, { 2, 4 }, { 0, 2 }, { 4, 2 } }) do put(img, p[1], p[2], withAlpha(F[3], 200)) end
  return img
end

local function saveTo(img, folder, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/../" .. folder .. "/" .. name .. ".png")
  sprite:close()
end


save(rimeStone(), "rime_stone")
save(bricks(17, 1, 0.35), "rime_stone_bricks")
save(bricks(19, 1, 0.3, { { 5, 0, 7 }, { 12, 6, 9 } }), "cracked_rime_stone_bricks")
save(frostedSide(), "frosted_rime_stone_bricks")
save(rime(31, 1.2), "frosted_rime_stone_bricks_top")
save(chiseled(), "chiseled_rime_stone")
save(polished(), "polished_rime_stone")
save(flagstones(), "rime_flagstones")
save(pillarSide(), "rime_stone_pillar_side")
save(pillarTop(), "rime_stone_pillar_top")
save(voidIce(), "void_ice")
save(rime(43, 1.6), "rime_crust")
save(icicle(113, false), "rime_icicle")
save(icicle(127, true), "rime_icicle_tip")
save(breach(), "rime_breach")
save(effigyIce(131, "lower"), "frozen_effigy_lower")
save(effigyIce(137, "upper"), "frozen_effigy_upper")
save(effigyIce(139, "end"), "frozen_effigy_end")
saveTo(effigyCracks(), "entity", "frozen_effigy_cracks")
saveTo(flake(), "particle", "rime_flake")
saveTo(gust(), "particle", "rime_gust")
saveTo(haze(), "particle", "rime_haze")
saveTo(glint(), "particle", "rime_glint")
print("rime textures drawn to " .. out)
