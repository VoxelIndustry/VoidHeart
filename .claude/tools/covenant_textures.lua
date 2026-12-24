-- Draws the personal and covenant looks of the Hoard Coffer, Fold, Aspect Fold, Officiant and Stasis Field, the sigil laid on the Ravenous Storages and the
-- tag hung on a widened Trellis, from the plain textures, as ruled in the covenant hoard brief (direction A).
--
--   X                  personal, lit: as it was, the Fold's gem and the Officiant's pupil brightened
--   X_dim              personal, unlit: the teal glint and gem dimmed
--   X_covenant         covenant, unlit: two linked diamonds cut in copper where the glint was, gem dimmed
--   X_covenant_lit     covenant, lit: the sigil in the Oculus mate green, gem lit
--   X_covenant_glow    only the lit sigil, laid over X_covenant_lit at full light so it glows in the dark
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/covenant_textures.lua

local dir = app.params["dir"]
local pc = app.pixelColor

local function hex(text)
  return pc.rgba(tonumber(text:sub(1, 2), 16), tonumber(text:sub(3, 4), 16), tonumber(text:sub(5, 6), 16), 255)
end

local COPPER = hex("7A3F2A")
local MATE = hex("3FC89A")
local TEAL = hex("2A7C69")
local TEAL_DIM = hex("1D4A40")
local TEAL_BRIGHT = hex("7CE8D6")
local CLEAR = pc.rgba(0, 0, 0, 0)

-- The sigil, two hollow diamonds sharing a point, standing or lying
local STANDING = { { 1, 0 }, { 0, 1 }, { 2, 1 }, { 1, 2 }, { 0, 3 }, { 2, 3 }, { 1, 4 } }
local LYING = { { 1, 0 }, { 3, 0 }, { 0, 1 }, { 2, 1 }, { 4, 1 }, { 1, 2 }, { 3, 2 } }

local function load(name)
  local sprite = app.open(dir .. "/" .. name .. ".png")
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function paint(img, pixels, color)
  for _, p in ipairs(pixels) do
    img:drawPixel(p[1], p[2], color)
  end
end

local function sigil(shape, x, y)
  local pixels = {}
  for _, p in ipairs(shape) do
    table.insert(pixels, { x + p[1], y + p[2] })
  end
  return pixels
end

-- Writes the five looks of one face.
--   lit/dim: pixels of the glint or gem and their colours, personal lit and unlit
--   covenant: the sigil's pixels
--   cut: pixels both covenant looks set otherwise, such as a glint the sigil replaces
local function looks(name, base, lit, dim, covenant, cut)
  cut = cut or {}
  local function apply(img, set)
    for _, entry in ipairs(set) do
      img:drawPixel(entry[1], entry[2], entry[3])
    end
  end

  local personal = base:clone()
  apply(personal, lit)
  personal:saveAs(dir .. "/" .. name .. ".png")

  local unlit = base:clone()
  apply(unlit, dim)
  unlit:saveAs(dir .. "/" .. name .. "_dim.png")

  local copper = base:clone()
  apply(copper, dim)
  apply(copper, cut)
  paint(copper, covenant, COPPER)
  copper:saveAs(dir .. "/" .. name .. "_covenant.png")

  local green = base:clone()
  apply(green, lit)
  apply(green, cut)
  paint(green, covenant, MATE)
  green:saveAs(dir .. "/" .. name .. "_covenant_lit.png")

  local glow = Image(base.width, base.height, ColorMode.RGB)
  glow:clear(CLEAR)
  paint(glow, covenant, MATE)
  glow:saveAs(dir .. "/" .. name .. "_covenant_glow.png")
end

-- Coffer: its teal glint on the frame's corner, the sigil standing on the top's right edge and lying under the side's lid
looks("hoard_coffer_top", load("hoard_coffer_top"),
    { { 13, 9, TEAL } }, { { 13, 9, TEAL_DIM } }, sigil(STANDING, 11, 6))
looks("hoard_coffer_side", load("hoard_coffer_side"),
    { { 4, 13, TEAL } }, { { 4, 13, TEAL_DIM } }, sigil(LYING, 5, 9), { { 4, 13, hex("57301F") } })

-- Fold: its gem stays teal, lit or dimmed, and the sigil stands on the ring's right edge where the glint was
local foldLit = { { 8, 7, TEAL_BRIGHT }, { 7, 8, TEAL }, { 8, 8, TEAL }, { 7, 9, TEAL }, { 8, 9, TEAL }, { 13, 9, TEAL } }
local foldDim = { { 8, 7, TEAL }, { 7, 8, TEAL_DIM }, { 8, 8, TEAL_DIM }, { 7, 9, TEAL_DIM }, { 8, 9, TEAL_DIM }, { 13, 9, TEAL_DIM } }
looks("fold", load("fold"), foldLit, foldDim, sigil(STANDING, 11, 6))

-- Aspect Fold: its violet gem lit or dimmed, the sigil cut into its gold ring as on the Fold
local VIOLET_HIGH = hex("C9A8F5")
local VIOLET = hex("5B2E8F")
local VIOLET_DIM = hex("3A1F5C")
local aspectLit = { { 7, 7, VIOLET_HIGH }, { 8, 7, VIOLET }, { 7, 8, VIOLET }, { 8, 8, VIOLET } }
local aspectDim = { { 7, 7, VIOLET }, { 8, 7, VIOLET_DIM }, { 7, 8, VIOLET_DIM }, { 8, 8, VIOLET_DIM } }
looks("aspect_fold", load("aspect_fold"), aspectLit, aspectDim, sigil(STANDING, 11, 6))

-- Officiant: the engraved eye given a teal pupil, the sigil lying under it
looks("officiant_side", load("voidstone_engraved_eye"),
    { { 7, 8, TEAL }, { 8, 8, TEAL } }, { { 7, 8, TEAL_DIM }, { 8, 8, TEAL_DIM } }, sigil(LYING, 6, 12))

-- Stasis Field: its lens of stilled light, drawn dark by creation_textures.lua, lit pale or dimmed, the sigil standing in the top's corner and lying
-- under the side's glint
local STILL_HIGH = hex("CFEFF8")
local STILL = hex("3F7F98")
local STILL_DIM = hex("24404E")
local function block(x0, y0, w, h, edge, middle)
  local pixels = {}
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local inner = x > x0 and x < x0 + w - 1 and y > y0 and y < y0 + h - 1
      table.insert(pixels, { x, y, inner and middle or edge })
    end
  end
  return pixels
end
looks("stasis_field_top", load("stasis_field_top"), block(6, 6, 4, 4, STILL, STILL_HIGH), block(6, 6, 4, 4, STILL_DIM, STILL_DIM), sigil(STANDING, 12, 1))
looks("stasis_field_side", load("stasis_field_side"), block(6, 5, 4, 2, STILL, STILL), block(6, 5, 4, 2, STILL_DIM, STILL_DIM), sigil(LYING, 5, 9))

-- Ravenous Storages have no lit state: only a copper sigil, laid over the storage's base frame and the matrix core's faces
local function overlay(name, pixels)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(CLEAR)
  paint(img, pixels, COPPER)
  img:saveAs(dir .. "/" .. name .. ".png")
end
overlay("ravenous_storage_sigil", sigil(LYING, 6, 13))
overlay("ravenous_storage_matrix_sigil", sigil(LYING, 6, 7))

-- A widened Trellis: a dark wooden tag tied to its laths beside the middle, where its two crossed planes would cut it, the sigil cut in it. Copper wouldn't read on wood, so it is in the mate green
local trellis = load("trellis")
for _, p in ipairs(block(8, 5, 7, 5, hex("4A3320"), hex("2C1D10"))) do trellis:drawPixel(p[1], p[2], p[3]) end
paint(trellis, sigil(LYING, 9, 6), MATE)
trellis:saveAs(dir .. "/trellis_covenant.png")
