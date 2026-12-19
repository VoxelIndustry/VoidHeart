-- Draws the Breaker Fuse and the Jamming Spool, in the brass and dark glass of salvaged_plating.png. Run with --script-param "out=src/main/resources/assets/voidheart/textures/item"
local pc = app.pixelColor
local out = app.params["out"]

local C = {
  o = pc.rgba(0x12, 0x0E, 0x15, 255),
  b = pc.rgba(0x5E, 0x45, 0x20, 255),
  B = pc.rgba(0x93, 0x70, 0x2F, 255),
  H = pc.rgba(0xBF, 0x94, 0x46, 255),
  g = pc.rgba(0x2A, 0x23, 0x30, 255),
  G = pc.rgba(0x36, 0x30, 0x3D, 255),
  L = pc.rgba(0x47, 0x43, 0x4F, 255),
  W = pc.rgba(0x7E, 0x7C, 0x89, 255),
  f = pc.rgba(0xE0, 0x36, 0x1F, 255),
  F = pc.rgba(0xFF, 0x92, 0x38, 255),
  -- foil
  w = pc.rgba(0xE8, 0xE6, 0xEE, 255),
  S = pc.rgba(0xC8, 0xC4, 0xD0, 255),
  s = pc.rgba(0x9C, 0x96, 0xA6, 255),
  d = pc.rgba(0x6A, 0x64, 0x74, 255),
}

local function outline(img)
  local filled = {}
  for y = 0, 15 do for x = 0, 15 do
    filled[y * 16 + x] = pc.rgbaA(img:getPixel(x, y)) > 0
  end end
  for y = 0, 15 do for x = 0, 15 do
    if not filled[y * 16 + x] then
      local near = false
      for _, o in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local nx, ny = x + o[1], y + o[2]
        if nx >= 0 and nx < 16 and ny >= 0 and ny < 16 and filled[ny * 16 + nx] then near = true end
      end
      if near then img:drawPixel(x, y, C.o) end
    end
  end end
end

-- A cartridge fuse lying from bottom left to top right: knife terminals, brass caps, a dark glass barrel with its filament glowing
local function fuse()
  local img = Image(16, 16, ColorMode.RGB)
  local r = math.sqrt(0.5)
  for y = 0, 15 do for x = 0, 15 do
    local px, py = x + 0.5 - 8, y + 0.5 - 8
    local t = (px - py) * r
    local s = (px + py) * r
    local at = math.abs(t)
    local key = nil
    if at <= 3.4 and math.abs(s) <= 2.1 then
      if math.abs(s) < 0.55 and at <= 2.8 then key = (at < 1.2) and "F" or "f"
      elseif s < -1.3 then key = "L"
      elseif s < -0.5 then key = "G"
      elseif s > 1.3 then key = "g"
      else key = "G" end
    elseif at <= 5.4 and math.abs(s) <= 2.5 then
      if math.abs(at - 3.9) < 0.5 then key = "b"
      elseif s < -1.1 then key = "H"
      elseif s > 1.2 then key = "b"
      else key = "B" end
    elseif at <= 7.2 and math.abs(s) <= 0.75 then
      key = (s < 0) and "H" or "B"
    end
    if key then img:drawPixel(x, y, C[key]) end
  end end
  -- a glint on the glass
  img:drawPixel(6, 7, C.W)
  outline(img)
  return img
end

-- A spool wound with foil between two brass flanges, a loose tail of it trailing off
local SPOOL = {
  "................",
  "................",
  "...HHHHHHHHHB...",
  "...bBBBBBBBBb...",
  "....wSSSssd.....",
  "....SSssssd.....",
  "....wSSSssd.....",
  "....SSssssdS....",
  "....wSSSssd.s...",
  "....SSssssd.S...",
  "....wSSSssd..s..",
  "...HHHHHHHHHB.S.",
  "...bBBBBBBBBb.s.",
  "...............S",
  "................",
  "................",
}

local function spool()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 1, 16 do
    local row = SPOOL[y]
    for x = 1, 16 do
      local k = row:sub(x, x)
      if k ~= "." then img:drawPixel(x - 1, y - 1, C[k]) end
    end
  end
  -- the axle's eye in the top flange
  img:drawPixel(7, 2, C.b)
  img:drawPixel(8, 2, C.b)
  outline(img)
  return img
end

fuse():saveAs(out .. "/breaker_fuse.png")
spool():saveAs(out .. "/jamming_spool.png")
