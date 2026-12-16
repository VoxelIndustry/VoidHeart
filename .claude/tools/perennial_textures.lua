-- Perennial creatures: the seed cut of a made creature, and the cabbage it grows into, earth and flesh, by stage.
-- Run: Aseprite.exe -b --script-param "root=src/main/resources/assets/voidheart/textures" --script .claude/tools/perennial_textures.lua
local pc = app.pixelColor
local root = app.params["root"] or "."

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end
local function put(img, x, y, c, a)
  if x < 0 or y < 0 or x >= img.width or y >= img.height then return end
  img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255))
end

local seed = 3
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end

-- The seed: a fat bulb, dark rind lit from the upper left, a red vein curling round it and a pale sprout from its top
do
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local rind = { hex("#1E1A14"), hex("#33291C"), hex("#4C3C26"), hex("#6A5634"), hex("#8C7448") }
  local outline = hex("#120E0A")
  local cx, cy, rx, ry = 7.5, 9.5, 5.2, 5.6
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = (x - cx) / rx, (y - cy) / ry
      local d = dx * dx + dy * dy
      if d <= 1 then
        local light = 0.5 - 0.35 * dx - 0.35 * dy + (rand() - 0.5) * 0.15
        local i = math.max(1, math.min(#rind, math.floor(light * #rind) + 2))
        put(img, x, y, d > 0.78 and outline or rind[i])
      end
    end
  end
  -- The vein
  local vein = { hex("#7A1E26"), hex("#B0343A") }
  local pts = { { 4, 12 }, { 5, 11 }, { 6, 11 }, { 7, 10 }, { 8, 9 }, { 9, 9 }, { 10, 8 }, { 10, 7 }, { 9, 6 } }
  for i, p in ipairs(pts) do put(img, p[1], p[2], vein[(i % 2) + 1]) end
  -- The sprout
  local green = { hex("#3E6A2E"), hex("#6E9E48"), hex("#A0CC6E") }
  put(img, 7, 4, green[1]); put(img, 7, 3, green[2]); put(img, 8, 2, green[3]); put(img, 6, 2, green[2]); put(img, 5, 1, green[3])
  img:saveAs(root .. "/item/perennial_seed.png")
end

-- The cabbage's leaves, per form: an outer leaf sheet and an inner heart, both tiling a block face
local forms = {
  -- An earth cabbage takes its creature's skin: the earth frames' brown, a little green in its leaves
  earth = { leaf = { "#231E17", "#352A20", "#41382D", "#4F4A36", "#66684A" }, vein = "#8C9466", heart = { "#2A2018", "#41382D", "#5E5240" }, glow = "#C8A860" },
  flesh = { leaf = { "#2A0E12", "#4A1820", "#6E2430", "#963444", "#BC5060" }, vein = "#E89098", heart = { "#3A0C10", "#7A1A22", "#C0343C" }, glow = "#FF6070" },
}
for name, f in pairs(forms) do
  local ramp = {}
  for i, h in ipairs(f.leaf) do ramp[i] = hex(h) end
  local vein = hex(f.vein)
  -- Leaves: overlapping arcs, each lit at its rim and dark where it tucks under the next
  local leaf = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local band = (y + math.floor(math.abs(x - 7.5) * 0.6)) % 6
      local i = math.max(1, math.min(#ramp, 5 - band + math.floor((rand() - 0.5) * 1.4)))
      put(leaf, x, y, ramp[math.max(1, i)])
    end
  end
  for y = 0, 15 do
    if y % 6 ~= 5 then put(leaf, 7 + ((y // 3) % 2), y, vein) end
  end
  for y = 0, 15 do
    local side = 3 + (y % 6) // 2
    put(leaf, 7 - side, y, vein, 255)
    put(leaf, 8 + side, y, vein, 255)
  end
  leaf:saveAs(root .. "/block/perennial_leaf_" .. name .. ".png")

  -- Heart: the tight core, darker, with a few bright flecks that pulse in flesh
  local heart = Image(16, 16, ColorMode.RGB)
  local hr = {}
  for i, h in ipairs(f.heart) do hr[i] = hex(h) end
  for y = 0, 15 do
    for x = 0, 15 do
      local r = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
      local i = r < 3 and 3 or (r < 6 and 2 or 1)
      if rand() < 0.15 then i = math.max(1, i - 1) end
      put(heart, x, y, hr[i])
    end
  end
  for _ = 1, 6 do put(heart, 5 + math.floor(rand() * 6), 5 + math.floor(rand() * 6), hex(f.glow)) end
  heart:saveAs(root .. "/block/perennial_heart_" .. name .. ".png")
end
print("wrote perennial textures under " .. root)
