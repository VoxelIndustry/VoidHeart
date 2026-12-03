-- Draws a breach cocoon's two skins on the box layouts of CocoonModel and CocoonSacModel. The core, 64 x 32, is the shoggoth taking shape: black
-- protoplasm with a violet sheen, pale half-formed eyes and dark mouth slits welling up in it, opaque throughout. The sac, 64 x 64, is veined flesh
-- stretched thin: a net of opaque crimson veins with a lit upper edge over see-through pink skin, thicker and less clear toward its foot and its crown,
-- so the dark core shows through between the veins.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/cocoon_texture.lua"
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/entity"
local pc = app.pixelColor

local function hex(h, a) return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255) end
local function ramp(list, a)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h, a) end
  return colors
end

local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end

local function save(img, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(OUT .. "/" .. name .. ".png")
  sprite:close()
end

-- The faces of one box by vanilla's layout, as rectangles: top, bottom, then the four sides
local function faces(u, v, w, h, d)
  return {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "side" }, { u + d, v + d, w, h, "side" }, { u + d + w, v + d, d, h, "side" }, { u + d + w + d, v + d, w, h, "side" },
  }
end

-- The core
do
  local r = random(31)
  local img = Image(64, 32, ColorMode.RGB)
  local MASS = ramp({ "08040C", "120818", "1C0C24", "261030", "30163C", "3C1E4A" })
  local EYE = hex("C8C0A0")
  local PUPIL = hex("1A0A08")
  local MOUTH = hex("4A0C14")
  img:clear(MASS[2])
  for _, box in ipairs({ { 0, 0, 8, 9, 8 }, { 32, 0, 6, 5, 6 }, { 32, 11, 4, 3, 4 } }) do
    for _, f in ipairs(faces(box[1], box[2], box[3], box[4], box[5])) do
      local x0, y0, w, h, kind = f[1], f[2], f[3], f[4], f[5]
      local lean = kind == "top" and 0.6 or kind == "bottom" and 0.15 or 0.4
      for y = y0, y0 + h - 1 do
        for x = x0, x0 + w - 1 do
          -- A violet sheen sliding over it in bands, darker toward the bottom of each side
          local t = lean + math.sin((x + y * 0.7) * 0.9) * 0.15 + (r() - 0.5) * 0.35 - (kind == "side" and (y - y0) / h * 0.2 or 0)
          img:drawPixel(x, y, MASS[math.floor(math.max(0, math.min(0.999, t)) * #MASS) + 1])
        end
      end
      -- Eyes and mouths welling up in the sides
      if kind == "side" and w >= 4 and h >= 3 then
        for _ = 1, 1 + r(2) do
          local ex, ey = x0 + r(w - 1), y0 + r(h - 1)
          if r(3) == 0 then
            img:drawPixel(ex, ey, MOUTH); img:drawPixel(math.min(x0 + w - 1, ex + 1), ey, MOUTH)
          else
            img:drawPixel(ex, ey, EYE); img:drawPixel(math.min(x0 + w - 1, ex + 1), ey, PUPIL)
          end
        end
      end
    end
  end
  save(img, "breach_cocoon_core")
end

-- The sac
do
  local r = random(37)
  local img = Image(64, 64, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local VEIN = ramp({ "3A0A1C", "5E1028", "8A1A32", "B02A3E" })
  -- The skin between the veins: thinner and clearer in the belly, thicker at the foot and crown
  local function skin(alpha, light)
    local base = { 0x8C, 0x3A, 0x48 }
    local k = 0.8 + light * 0.4
    return pc.rgba(math.min(255, math.floor(base[1] * k)), math.min(255, math.floor(base[2] * k)), math.min(255, math.floor(base[3] * k)), alpha)
  end
  local boxes = {
    { 0, 0, 14, 9, 14, 118 },  -- belly
    { 0, 23, 12, 3, 12, 160 }, -- shoulder
    { 0, 38, 10, 3, 10, 210 }, -- foot
    { 0, 51, 7, 2, 7, 220 },   -- crown
  }
  for _, box in ipairs(boxes) do
    for _, f in ipairs(faces(box[1], box[2], box[3], box[4], box[5])) do
      local x0, y0, w, h, kind = f[1], f[2], f[3], f[4], f[5]
      local light = kind == "top" and 0.8 or kind == "bottom" and 0.1 or 0.45
      -- The skin, clouded unevenly
      for y = y0, y0 + h - 1 do
        for x = x0, x0 + w - 1 do
          local alpha = math.max(60, math.min(255, box[6] + math.floor((r() - 0.5) * 50)))
          img:drawPixel(x, y, skin(alpha, light + (r() - 0.5) * 0.2))
        end
      end
      -- A net of veins across the face, opaque, lit on their upper edge
      local body = {}
      local function mark(x, y)
        if x >= x0 and x < x0 + w and y >= y0 and y < y0 + h then body[x + y * 64] = true end
      end
      for _ = 1, math.max(1, math.floor(w * h / 18)) do
        local x, y = x0 + r(w), y0 + r(h)
        local angle = r() * math.pi * 2
        for _ = 1, 3 + r(math.max(2, math.floor((w + h) / 3))) do
          mark(math.floor(x), math.floor(y))
          angle = angle + (r() - 0.5) * 1.1
          x, y = x + math.cos(angle), y + math.sin(angle)
        end
      end
      for y = y0, y0 + h - 1 do
        for x = x0, x0 + w - 1 do
          if body[x + y * 64] then
            local color = VEIN[3]
            if not body[x + (y - 1) * 64] then color = VEIN[4] elseif not body[x + (y + 1) * 64] then color = VEIN[2] end
            img:drawPixel(x, y, color)
          end
        end
      end
      -- A wet glint or two
      for _ = 1, (w * h >= 40) and 2 or 0 do img:drawPixel(x0 + r(w), y0 + r(h), hex("E8A8B0", 230)) end
    end
  end
  save(img, "breach_cocoon")
end
