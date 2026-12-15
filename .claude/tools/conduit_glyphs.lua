-- Draws the glyphs carved into the Void Conduit's faces, the monolith's runes now that conduits stand as the Shatter Forge's columns.
--
--   conduit_glyphs       the carvings, laid over a conduit face as a cutout
--   conduit_glyphs_lit   the same glyphs lit, laid over an emissive face while the conduit is LIT
--
-- Each sheet is 80x80 and holds 16 glyphs of 3x3, glyph k at (13 + 16 * (k % 4), 13 + 16 * (k // 4)), nothing else within 13 pixels of it.
-- ConduitBakedModel lays a full-face quad over the conduit and maps it onto a 16x16 window of the sheet shifted so that one glyph lands
-- on the slot it picked for that face (ConduitSpriteManager.GLYPH_SLOTS), mirrored or not, so one sprite places any glyph anywhere on the face
-- while the quad shares its corners with the face beneath and can't z-fight it.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/block/conduit" --script .claude/tools/conduit_glyphs.lua

local out = app.params["out"]
local pc = app.pixelColor

local function hex(text)
  return pc.rgba(tonumber(text:sub(1, 2), 16), tonumber(text:sub(3, 4), 16), tonumber(text:sub(5, 6), 16), 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- The carving, as the monolith cuts its glyphs: deep strokes and the shallower ends of them
local DEEP = hex("1B1017")
local SHALLOW = hex("2D262F")
-- The stone the glyph is cut into, smoothed so the cut reads among the conduit's courses
local FACE = hex("3E3C45")
-- The lit glyph, in the monolith's and the channels' glow: pale core, lime and green strokes, teal and dim moss at the shallow ends
local LIT_CORE = hex("F4FFCF")
local LIT_DEEP = { hex("C1F75F"), hex("81DB5E"), hex("C1F75F"), hex("4FC86A") }
local LIT_SHALLOW = { hex("56CBA6"), hex("3B4D3E") }

-- Sixteen runes in the monolith's hand, read top to bottom: # a deep stroke, + its shallow end, . the stone left whole.
-- None is a plain cross or ring, which the conduit's own channels already draw.
local GLYPHS = {
  { "#.#", "+#+", ".+." },
  { "##.", "#..", "#+#" },
  { "#..", "##+", "..#" },
  { "###", "..#", ".#+" },
  { "#.#", "#.#", "+#." },
  { ".##", "#..", "+##" },
  { "#.+", "###", "+.#" },
  { "##.", ".##", "..+" },
  { ".#.", "#.#", "##+" },
  { "#.#", ".#.", ".+." },
  { "#..", "###", "+.." },
  { ".#+", ".#.", "##." },
  { "###", "#.+", "+.." },
  { "#..", "#.#", "+##" },
  { "..#", "+#.", "#.#" },
  { "#+#", "..#", "##." },
}

local SIZE = 80

local function newImage()
  local img = Image(SIZE, SIZE, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

local function save(img, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

local carved = newImage()
local lit = newImage()

for k, rows in ipairs(GLYPHS) do
  local i = (k - 1) % 4
  local j = (k - 1) // 4
  local gx = 13 + 16 * i
  local gy = 13 + 16 * j
  local deep, shallow = 0, 0
  for y = 0, 2 do
    for x = 0, 2 do
      local c = rows[y + 1]:sub(x + 1, x + 1)
      if c == "#" then
        carved:drawPixel(gx + x, gy + y, DEEP)
        -- The first stroke read is the pale core, as each monolith glyph has one
        if deep == 0 then
          lit:drawPixel(gx + x, gy + y, LIT_CORE)
        else
          lit:drawPixel(gx + x, gy + y, LIT_DEEP[(deep + k) % #LIT_DEEP + 1])
        end
        deep = deep + 1
      elseif c == "." then
        carved:drawPixel(gx + x, gy + y, FACE)
      elseif c == "+" then
        carved:drawPixel(gx + x, gy + y, SHALLOW)
        lit:drawPixel(gx + x, gy + y, LIT_SHALLOW[(shallow + k) % #LIT_SHALLOW + 1])
        shallow = shallow + 1
      end
    end
  end
end

save(carved, "conduit_glyphs")
save(lit, "conduit_glyphs_lit")
