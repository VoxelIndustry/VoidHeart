-- Draws a severed sky tentacle's lump at each stage of its rot, from the rapture mass's meat (curse_rapture_mass0): stage 0 fresh, each further stage
-- browner and greyer, with mottled patches of rot spreading and its wet highlights going dull.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script ".claude/tools/severed_tissue.lua"
local DIR = "src/main/resources/assets/voidheart/textures/block/"
local pc = app.pixelColor
local ROT = { 0x4A, 0x3A, 0x2C } -- the rot's grey brown
local STAGES = 3

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h % 1000) / 1000
end

local function mix(a, b, t) return math.floor(a + (b - a) * t + 0.5) end

-- Smooth noise that wraps every 16 pixels, so a block's patches meet its neighbours'
local function noise(x, y, salt)
  local cx, cy = x / 4, y / 4
  local x0, y0 = math.floor(cx), math.floor(cy)
  local fx, fy = cx - x0, cy - y0
  fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
  local function at(i, j) return hash(i % 4, j % 4, salt) end
  local top = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * fx
  local bottom = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * fx
  return top + (bottom - top) * fy
end

local source = Image { fromFile = DIR .. "curse_rapture_mass0.png" }
-- The meat's mean brightness, so the rot keeps its folds' light and shade
local total = 0
for y = 0, 15 do for x = 0, 15 do local p = source:getPixel(x, y); total = total + (pc.rgbaR(p) + pc.rgbaG(p) + pc.rgbaB(p)) / 3 end end
local mean = total / 256
for stage = 0, STAGES do
  local img = Image(source.width, source.height, ColorMode.RGB)
  local t = stage / STAGES
  for y = 0, source.height - 1 do
    for x = 0, source.width - 1 do
      local p = source:getPixel(x, y)
      local r, g, b = pc.rgbaR(p), pc.rgbaG(p), pc.rgbaB(p)
      local bright = (r + g + b) / 3
      local shade = math.max(0.55, math.min(1.5, bright / mean))
      -- Patches of rot spread from the noise's low places as the stage grows; the rest browns more slowly
      local n = noise(x, y, 7) * 0.7 + noise(x * 2, y * 2, 13) * 0.3
      local k = t * 0.45
      if n < t * 0.9 then k = math.min(1, k + 0.45) end
      -- The wet highlights dull first
      if bright > mean * 1.25 then k = math.min(1, k + t * 0.35) end
      r = mix(r, ROT[1] * shade, k); g = mix(g, ROT[2] * shade, k); b = mix(b, ROT[3] * shade, k)
      -- Specks of black rot
      if stage > 1 and hash(x, y, 3) < 0.03 * (stage - 1) then r, g, b = mix(r, 0x1E, 0.6), mix(g, 0x16, 0.6), mix(b, 0x10, 0.6) end
      img:drawPixel(x, y, pc.rgba(math.min(255, r), math.min(255, g), math.min(255, b), 255))
    end
  end
  local sprite = Sprite(source.width, source.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(DIR .. "severed_tissue_" .. stage .. ".png")
  sprite:close()
end
