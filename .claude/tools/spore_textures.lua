-- Draws the spores a calling breach's overcast rains: four small puffs, rust and ochre round a dark core, and two clumps, the dark red balls of spores
-- the rain drops to sow a nexus, a few ochre specks in them. Each sprite is 8 x 8, a texel to a block pixel for the puffs and two for the clumps, in
-- flat steps of alpha only.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/spore_textures.lua"
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/particle"
local pc = app.pixelColor

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end

local function save(name, img)
  local sprite = Sprite(8, 8, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
end

local CORE = hex("3A1A14")
local RUST = hex("8C4A2A")
local OCHRE = hex("B07A3A")
local FRINGE = hex("B07A3A", 140)
local RUST_FRINGE = hex("8C4A2A", 120)

-- The puffs: each a dark core with a ring of rust and ochre round it, frayed at one side or another
local puffs = {
  { { 3, 3, CORE }, { 4, 3, RUST }, { 2, 3, OCHRE }, { 3, 2, RUST }, { 3, 4, OCHRE }, { 4, 4, FRINGE }, { 2, 2, RUST_FRINGE } },
  { { 4, 4, CORE }, { 3, 4, RUST }, { 5, 4, RUST }, { 4, 3, OCHRE }, { 4, 5, RUST }, { 5, 5, FRINGE }, { 3, 3, FRINGE } },
  { { 3, 4, CORE }, { 4, 4, CORE }, { 2, 4, RUST }, { 5, 4, OCHRE }, { 3, 3, OCHRE }, { 4, 5, RUST }, { 5, 3, RUST_FRINGE } },
  { { 4, 3, CORE }, { 4, 2, OCHRE }, { 3, 3, RUST }, { 5, 3, RUST }, { 4, 4, RUST }, { 3, 4, FRINGE }, { 5, 2, RUST_FRINGE }, { 6, 4, RUST_FRINGE } },
}
for i, puff in ipairs(puffs) do
  local img = Image(8, 8, ColorMode.RGB)
  for _, p in ipairs(puff) do img:drawPixel(p[1], p[2], p[3]) end
  save("spore_" .. (i - 1), img)
end

-- The clumps: a ball of dark red spores, lit along its top left, a darker core, specked with ochre
local CLUMP = { hex("2A0A10"), hex("4A1420"), hex("6A2030"), hex("8A3038") }
local function clump(name, specks, seed)
  local img = Image(8, 8, ColorMode.RGB)
  for y = 0, 7 do
    for x = 0, 7 do
      local dx, dy = x - 3.5, y - 3.5
      local d = math.sqrt(dx * dx + dy * dy)
      local ragged = ((x * 7 + y * 13 + seed) % 5) * 0.12
      if d < 3.4 - ragged then
        local lit = -(dx + dy) / 5
        local shade = d < 1.4 and 1 or (lit > 0.3 and 4 or (lit > -0.2 and 3 or 2))
        img:drawPixel(x, y, CLUMP[shade])
      elseif d < 3.9 - ragged then
        img:drawPixel(x, y, hex("4A1420", 130))
      end
    end
  end
  for _, s in ipairs(specks) do img:drawPixel(s[1], s[2], OCHRE) end
  save(name, img)
end
clump("spore_clump_0", { { 2, 2 }, { 5, 3 }, { 3, 5 } }, 3)
clump("spore_clump_1", { { 4, 2 }, { 2, 4 }, { 5, 5 } }, 8)
