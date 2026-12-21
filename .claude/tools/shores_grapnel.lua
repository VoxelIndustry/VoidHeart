-- Draws the grapnel: its item, a four-pronged iron hook on a shank bound in pilgrim cloth with a coil of tarred line beside it, drawn corner to
-- corner as a handheld tool is, and the hook alone, as it flies and hangs on its line.
-- Params: out=<dir> (the textures/item folder)
local out = app.params["out"]
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- Iron gone dull with the coast's ash, a rust speck here and there
local IRON = { hex("#1E1E22"), hex("#34343A"), hex("#4C4C53"), hex("#66666D"), hex("#83838A"), hex("#A3A3A9") }
local RUST = hex("#5E3A28")
-- The binding is pilgrim cloth, its green rune stitch showing
local CLOTH = { hex("#5E594E"), hex("#8A8476"), hex("#A19B8C"), hex("#B4AE9E") }
local STITCH = hex("#3E9C7A")
-- Tarred line
local LINE = { hex("#1F1912"), hex("#2E261C"), hex("#463A2B"), hex("#5E4F3B") }
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Each picture is rows of characters, one per pixel: a key into the colours below, '.' for clear
local KEYS = {
  ["0"] = IRON[1], ["1"] = IRON[2], ["2"] = IRON[3], ["3"] = IRON[4], ["4"] = IRON[5], ["5"] = IRON[6], r = RUST,
  a = CLOTH[1], b = CLOTH[2], c = CLOTH[3], d = CLOTH[4], s = STITCH,
  k = LINE[1], l = LINE[2], m = LINE[3], n = LINE[4],
}

local function draw(rows)
  local img = Image(16, 16, ColorMode.RGBA)
  img:clear(CLEAR)
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local c = KEYS[row:sub(x, x)]
      if c then img:drawPixel(x - 1, y - 1, c) end
    end
  end
  return img
end

-- The item, handheld: the hook's crown at the top right, the shank running down to the left into its binding and the line coiled at the foot
local ITEM = {
  "..........1.....",
  "........1.41.01.",
  ".........1431041",
  "........0.1543..",
  "..........0453.1",
  ".......1..344310",
  "......041r43.141",
  ".......0431..1..",
  "......bdc1......",
  ".....acsb.......",
  "....mabc........",
  "..lnmlmb........",
  ".lnkknml........",
  ".mk..kml........",
  ".nmllmk.........",
  "..kmmk..........",
}

-- The hook alone: four prongs curling up from a crown, the shank's eye at the top where the line is tied
local HOOK = {
  "................",
  "......1441......",
  "......4..4......",
  "......1441......",
  ".......43.......",
  ".......43.......",
  ".......43.......",
  ".......4r.......",
  ".......43.......",
  ".1.....43.....1.",
  ".41....43....14.",
  ".24...1431...42.",
  "..341145531143..",
  "...2344334432...",
  ".....111111.....",
  "................",
}

local function save(img, path)
  local sprite = Sprite(16, 16, ColorMode.RGBA)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end

save(draw(ITEM), out .. "/grapnel.png")
save(draw(HOOK), out .. "/grapnel_hook.png")
