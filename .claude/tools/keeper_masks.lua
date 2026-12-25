-- Draws the masks the palatine keepers leave: item/<name>.png, each the face its keeper wears cut down to a player's, and
-- entity/palatine/mask/<name>_glow.png, the violet left alight in it, laid over the worn one. A worn mask is the item's own shape, so the two sheets share
-- their texels. And entity/palatine/steel_reflection.png, a player's skin in the halls' steel, which the Gisant's Mask's reflection is drawn in.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/keeper_masks.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hex(s, a)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), a or 255)
end

-- The keepers' own ramps
local BONE  = { hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local CRACK = hex("#1A1222")
local INK   = hex("#2C223B")
local STAIN = hex("#554078")
local LIT   = hex("#B79CF0")
local THREAD, DIM = hex("#8A5CE0"), hex("#6A44A8")

-- 1 to 6 the bone, dark to light; C a crack, K one with light deep in it; L a lit eye; V and T thread; b plaited beard; v a stain
local MASKS = {
  -- Blind: its eyes only hollowed, a lit crack from the crown past one of them
  pallbearers_mask = {
    "...4555...",
    "..4556K5..",
    ".455566K4.",
    ".455665K4.",
    "4222561K23",
    "41115611K3",
    "4212561233",
    ".342556C4.",
    ".34255524.",
    "..3455443.",
    "..34CC43..",
    "...3443...",
    "....33....",
  },
  -- Two long slits aslant, a seam down its brow and its mouth sewn
  vergers_mask = {
    "..45554..",
    ".4556554.",
    "4555C5554",
    "LL55C55LL",
    "41LL5LL14",
    "451161154",
    ".4556554.",
    ".3556553.",
    ".3455543.",
    "..31313..",
    "..CCCCC..",
    "..31313..",
    "...343...",
  },
  -- Broad and asleep, light under its lids, and a short hooked chin
  nightjars_mask = {
    ".45555C5554.",
    "456655C56654",
    "42244C544224",
    "442244554244",
    "L3443L5L344L",
    "3LLL34653LLL",
    "343345543343",
    ".v3445644v3.",
    "..34456443..",
    "....4563....",
    ".....54.....",
    ".....3......",
  },
  -- A king's painted eyes drawn out to the temples, and a plaited beard
  gisants_mask = {
    "..45554..",
    ".4566654.",
    "456656654",
    "433656334",
    "422454224",
    "4LL454LL4",
    "L4545454L",
    "354565453",
    "334464433",
    ".32cCc23.",
    "..34443..",
    "...2b2...",
    "...b2b...",
    "...2b2...",
  },
  -- A high brow, eyes cast down, lips sewn with violet thread
  handmaidens_mask = {
    "..566665..",
    ".56666665.",
    "4566666654",
    "4522662254",
    "4555665554",
    "4244664424",
    "4L336533L4",
    "43LL65LL34",
    ".43365334.",
    ".45522554.",
    "..4VCCV4..",
    "..4T44T4..",
    "...4444...",
  },
}

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

local function sheet()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

app.fs.makeAllDirectories(out .. "/entity/palatine/mask")
for name, rows in pairs(MASKS) do
  local face, glow = sheet(), sheet()
  local left, top = (16 - #rows[1]) // 2, (16 - #rows) // 2
  for y, row in ipairs(rows) do
    assert(#row == #rows[1], name .. " row " .. y .. " is " .. #row .. " wide")
    for x = 1, #row do
      local c, px, py = row:sub(x, x), left + x - 1, top + y - 1
      local color, light
      if c == "L" then color, light = LIT, hex("#D6C6FF")
      elseif c == "V" then color, light = THREAD, hex("#8A5CE0")
      elseif c == "T" then color, light = DIM, hex("#8A5CE0", 140)
      elseif c == "K" then color, light = CRACK, hex("#8A5CE0", 150)
      elseif c == "C" or c == "c" then color = CRACK
      elseif c == "b" then color = INK
      elseif c == "v" then color = STAIN
      elseif c ~= "." then
        -- Worn a shade here and there, so the bone is never flat
        local i, n = tonumber(c), hash(px, py, #name)
        if n < 0.14 and i > 1 then i = i - 1 elseif n > 0.9 and i < 6 then i = i + 1 end
        color = BONE[i]
      end
      if color then face:drawPixel(px, py, color) end
      if light then glow:drawPixel(px, py, light) end
    end
  end
  face:saveAs(out .. "/item/" .. name .. ".png")
  glow:saveAs(out .. "/entity/palatine/mask/" .. name .. "_glow.png")
end

-- A player's skin in steel: every face a plate, its top edge lit and its bottom one dark, panel lines across the longer ones and a seam of violet left in some
local STEEL = { hex("#171B1F"), hex("#1E2328"), hex("#262C32"), hex("#30383F"), hex("#3E4851"), hex("#56626C") }
local SEAM, DEEP = hex("#6A44A8"), hex("#2C223B")

local skin = Image(64, 64, ColorMode.RGB)
skin:clear(pc.rgba(0, 0, 0, 0))

local function plate(x0, y0, w, h, salt, line, seam)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local n, i = hash(x0 + x, y0 + y, salt), 3
      if n < 0.2 then i = 2 elseif n > 0.8 then i = 4 end
      if y == 0 then i = n > 0.35 and 6 or 5 elseif y == h - 1 then i = 1
      elseif x == 0 and w > 3 then i = i + 1 elseif x == w - 1 and w > 3 then i = i - 1 end
      if line and y == line then i = 1 elseif line and y == line + 1 then i = 5 end
      local color = STEEL[i]
      if seam and x == seam and y > 0 and y < h - 1 and y ~= line then color = hash(x, y0 + y, salt + 7) < 0.3 and DEEP or SEAM end
      skin:drawPixel(x0 + x, y0 + y, color)
    end
  end
end

-- A box's faces as its unwrap lays them: top and bottom over right, front, left and back
local function box(u, v, w, h, d, salt, line, front, back)
  plate(u + d, v, w, d, salt)
  plate(u + d + w, v, w, d, salt + 1)
  plate(u, v + d, d, h, salt + 2, line)
  plate(u + d, v + d, w, h, salt + 3, line, front)
  plate(u + d + w, v + d, d, h, salt + 4, line)
  plate(u + 2 * d + w, v + d, w, h, salt + 5, line, back)
end

box(0, 0, 8, 8, 8, 1, nil, nil, 4)
box(16, 16, 8, 12, 4, 11, 6, 4, 3)
box(40, 16, 4, 12, 4, 21, 5)
box(32, 48, 4, 12, 4, 31, 5)
box(0, 16, 4, 12, 4, 41, 5, 1)
box(16, 48, 4, 12, 4, 51, 5, 2)
skin:saveAs(out .. "/entity/palatine/steel_reflection.png")
