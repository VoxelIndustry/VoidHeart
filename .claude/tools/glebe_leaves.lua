-- Draws the Glebe's leaves in their own colours, a set of sheets per feed: each feed has a green, a cut of leaf and a trim of its own. The sheets lie as
-- GlebeFoliage's sprites do, tip up, and GlebeCellModel shows a cell the ones of its feed. The plain leaves of a bed keep to the feed's greens; the
-- crown's, the few standing over the others, carry its trim, so a bed reads as one green with its trim picked out rather than as noise.
-- A copy in greys is what the models name, and what shows wherever a feed isn't known.
local pc = app.pixelColor
local out = app.params["out"]

local function hex(s)
  return pc.rgba(tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

-- d, m, l: a feed's dark, middle and light green. s: its shade, between dark and middle. t: its trim, T the trim's darker half. u: a second mark.
local PALETTES = {
  light   = { d = "3F6B2A", s = "4F8231", m = "5E9638", l = "8FBF55", t = "E8D66A", T = "BFAE4A", u = "8FBF55" },
  water   = { d = "24512F", s = "2D6139", m = "367143", l = "5A9A62", t = "8FE0E6", T = "5CB4BC", u = "5A9A62" },
  dark    = { d = "1F3F22", s = "28502A", m = "316033", l = "4C8048", t = "A884D2", T = "6A4A94", u = "4C8048" },
  ley     = { d = "2A6A28", s = "347D30", m = "3F9039", l = "6DB858", t = "7CF5DC", T = "4CC8B0", u = "6DB858" },
  void    = { d = "13231B", s = "192E23", m = "1F382B", l = "2F5040", t = "A868F6", T = "6A3EA8", u = "2F5040" },
  seep    = { d = "3A4420", s = "495528", m = "566329", l = "77863A", t = "C23A46", T = "8A2A34", u = "77863A" },
  carrion = { d = "55592F", s = "6A6D3C", m = "7C7F48", l = "A3A468", t = "E6DCC0", T = "B8AE90", u = "6A4632" },
  blood   = { d = "1B3A24", s = "234A2C", m = "2A5633", l = "40784A", t = "B0243A", T = "7A1A2C", u = "40784A" },
  grey    = { d = "626262", s = "727272", m = "808080", l = "B4B4B4", t = "A2A2A2", T = "808080", u = "626262" },
}

-- What a plain leaf shows for each mark of its cut: a shade down from a crown's, so the crown stands out over the bed, and a green in its trim's place
local PLAIN = { d = "d", s = "d", m = "s", l = "m", t = "m", T = "s", u = "d" }

local function rows(text)
  local lines = {}
  for line in text:gmatch("%S+") do lines[#lines + 1] = line end
  return lines
end

-- The one leaf each feed is known by, 11 by 14, and a young one, 5 by 7: the crown's, with all of its trim
local CROWNS = {
  light = {
    grown = rows [[ ...ttttt... ..tmmlmmt.. .tmmmlmmmt. .tmdmlmdmt. tmmmdldmmmt tmmmmlmmmmt tmdmmlmmdmt tmmdmlmdmmt tmmmdldmmmt .tmmmlmmmt. .tmmmlmmmt.
      ..tmmlmmt.. ...ttltt... .....d..... ]],
    young = rows [[ .ttt. tmlmt tmlmt mmlmm mmlmm .mlm. ..d.. ]],
  },
  water = {
    grown = rows [[ .....t..... ....tlt.... ....mlm.... ...mmlmm... ...tmlmt... ..mtmlmtm.. ..mtmlmtm.. ..mtmlmtm.. ..mtmlmtm.. ..mtmlmtm.. ..dmmlmmd..
      ...dmlmd... ...ddldd... .....d..... ]],
    young = rows [[ ..t.. .mlm. .mlm. mtltm mtltm .dld. ..d.. ]],
  },
  dark = {
    grown = rows [[ .....t..... ....mlm.... ...t.l.t... ...mmlmm... ..t..l..t.. ..mmmlmmm.. .t...l...t. .mmmmlmmmm. t....l....t mmmmmlmmmmm .t...l...t.
      ..mmmdmmm.. .....d..... .....d..... ]],
    young = rows [[ ..t.. .mlm. t.l.t mmlmm t.l.t .mdm. ..d.. ]],
  },
  ley = {
    grown = rows [[ .....m..... ....mtm.... ...mmtmm... ..mmmtmmm.. ..mtmtmtm.. .mmmtttmmm. .mmmmtmmmm. mmmmmtmmmmm mmtmmtmmtmm mmmtmtmtmmm mmmmtttmmmm
      .mmmmtmmmm. ..mm.d.mm.. .....d..... ]],
    young = rows [[ ..m.. .mtm. mmtmm mtttm mmtmm .mtm. ..d.. ]],
  },
  void = {
    grown = rows [[ t.........t tm.......mt dm..t.t..md tmm.m.m.mmt .dmmm.mmmd. .tmmm.mmmt. ..dmmdmmd.. ..tmmdmmt.. ...dmdmd... ...tmdmt... ....ddd....
      ....tdt.... .....d..... .....d..... ]],
    young = rows [[ t...t m...m mm.mm mm.mm .mdm. .mdm. ..d.. ]],
  },
  seep = {
    grown = rows [[ .....m..... ...mmtmm... ..mmmtmmm.. .mm.mtm.mm. .m..ttt..m. mmmmmtmmmmm mm.mtttm.mm mt..mtm..tm mmtttttttmm mm..mtm..mm .mm.mtm.mm.
      .mmtttttmm. ..mmmtmmm.. .....t..... ]],
    young = rows [[ .mmm. mmtmm m.t.m mtttm m.t.m .mtm. ..t.. ]],
  },
  carrion = {
    grown = rows [[ ..m.....t.. ..mm.m.mm.. .tmmmmmmmt. .mmmummmm.. mmmmmmmtmm. mutmmmmmmmt .mmmmumm... tmmmmmmmm.. .mmtmmmmumm mmmmmutmmmt .dummmmmmd.
      ..dmmmmmd.. ....dmd.... .....d..... ]],
    young = rows [[ m..t. mm.mm mmmm. .mumt tmmm. .mmd. ..d.. ]],
  },
  blood = {
    grown = rows [[ .....t..... .....t..... ....mtm.... ....mtm.... ...mmtmm... ...mtttm... ...mmtmm... ..mmmtmmm.. ..mmtttmm.. ..mmmtmmm.. ...mmtmm...
      ...dmtmd... ....dtd.... .....t..... ]],
    young = rows [[ ..t.. ..t.. .mtm. .mtm. mmtmm .dtd. ..t.. ]],
  },
}

-- The cuts of a bed's other leaves, each feed's own. BROAD is 9 by 10, WIDE 7 by 10, MEDIUM 7 by 6, SMALL 5 by 5 and SPROUT 3 by 3.
local LEAVES = {
  -- Round and full, edged all round
  light = {
    broad = rows [[ ...ttt... ..tmlmt.. .tmmlmmt. tmmmlmmmt tmdmlmdmt tmmdldmmt tmmmlmmmt .tmmlmmt. ..ttltt.. ....d.... ]],
    wide = rows [[ ..ttt.. .tmlmt. tmmlmmt tmdldmt tmmlmmt tmdldmt tmmlmmt .tmlmt. ..tlt.. ...d... ]],
    medium = rows [[ ..ttt.. .mmlmm. mmmlmmm mmdldmm .mmlmm. ...d... ]],
    small = rows [[ .mlm. mmlmm mmlmm .mlm. ..d.. ]],
  },
  -- Long, ribbed down its length
  water = {
    broad = rows [[ ....t.... ...mtm... ..mmtmm.. ..tmtmt.. .mtmtmtm. .mtmtmtm. .mtmtmtm. .dtmtmtd. ..dmtmd.. ....d.... ]],
    wide = rows [[ ...t... ..mtm.. ..mtm.. .mtmtm. .mtmtm. .mtmtm. .mtmtm. .dtmtd. ..dtd.. ...d... ]],
    medium = rows [[ ...t... ..mlm.. .mlmlm. .mlmlm. .dmlmd. ...d... ]],
    small = rows [[ ..l.. .mlm. .mlm. .mlm. ..d.. ]],
  },
  -- A fern, its leaflets tipped
  dark = {
    broad = rows [[ ....t.... ...mlm... ..t.l.t.. ..mmlmm.. .t..l..t. .mmmlmmm. t...l...t .mmmlmmm. ..t.d.t.. ....d.... ]],
    wide = rows [[ ...t... ..mlm.. .t.l.t. .mmlmm. t..l..t .mmlmm. t..l..t .mmlmm. ...d... ...d... ]],
    medium = rows [[ ...t... .m.l.m. ..mlm.. m..l..m .mmlmm. ...d... ]],
    small = rows [[ ..l.. m.l.m .mlm. m.l.m ..d.. ]],
  },
  -- Heart shaped, veined
  ley = {
    broad = rows [[ ....t.... ...mtm... ..mmtmm.. .mtmtmtm. .mmtttmm. mmmmtmmmm mtmmtmmtm .mtttttm. ..mmtmm.. ....d.... ]],
    wide = rows [[ ...t... ..mtm.. .mmtmm. .tmtmt. mmtttmm mmmtmmm tmmtmmt mtttttm .mmtmm. ...d... ]],
    medium = rows [[ ...t... ..mlm.. .mltlm. mmmlmmm .mlllm. ...d... ]],
    small = rows [[ ..l.. .mlm. mmlmm .lll. ..d.. ]],
  },
  -- Forked like a stag's horn, near black, a thin rim catching at its tips
  void = {
    broad = rows [[ t.......t tm.....mt dm.....md tmm...mmt .dmm.mmd. .tmmdmmt. ..dmdmd.. ..tmdmt.. ...ddd... ....d.... ]],
    wide = rows [[ t.....t tm...mt dm...md .tm.mt. .dmdmd. .tmdmt. ..dmd.. ..tdt.. ..ddd.. ...d... ]],
    medium = rows [[ t.....t m.....m mm...mm .mm.mm. ..mdm.. ...d... ]],
    small = rows [[ m...m mm.mm .mdm. ..d.. ..d.. ]],
  },
  -- Holed, its veins showing in the gaps
  seep = {
    broad = rows [[ ....m.... ..mmtmm.. .mm.t.mm. .mmmtmmm. mm.mtm.mm mttmtmttm mm.mtm.mm .mmtttmm. ..mmtmm.. ....t.... ]],
    wide = rows [[ ...m... .mmtmm. .m.t.m. mmmtmmm m.mtm.m mtttttm mm.t.mm .mmtmm. ..mtm.. ...t... ]],
    medium = rows [[ ..mmm.. .m.l.m. mmmtmmm m.mtm.m .mmtmm. ...t... ]],
    small = rows [[ .mlm. mmlmm m.l.m .mlm. ..d.. ]],
  },
  -- Ragged and bitten, flecked with bone
  carrion = {
    broad = rows [[ ..m...m.. ..mm.mmt. .tmmmmm.. mmmutmmm. .mmmmmumt tmutmmmm. .mmmmtmmm .dmmummd. ..dmmmd.. ....d.... ]],
    wide = rows [[ .m...t. .mm.mm. mmmumm. .tmmmmm mmmtmm. mummmmt .mmmtm. dmmumd. .dmmd.. ...d... ]],
    medium = rows [[ .m...m. .mm.mm. mmtmmm. .mmmumm ..mmmd. ...d... ]],
    small = rows [[ m..m. mmmm. .mmmm ..mm. ..d.. ]],
  },
  -- A lance, its midrib red
  blood = {
    broad = rows [[ ....t.... ....t.... ...mtm... ...mtm... ..mmtmm.. ..mtttm.. ..mmtmm.. ..dmtmd.. ...dtd... ....t.... ]],
    wide = rows [[ ...t... ...t... ..mtm.. ..mtm.. .mmtmm. .mtttm. .mmtmm. ..mtm.. ..dtd.. ...t... ]],
    medium = rows [[ ...t... ...l... ..mtm.. ..mtm.. ..dtd.. ...t... ]],
    small = rows [[ ..l.. ..l.. .mlm. .mlm. ..d.. ]],
  },
}
LEAVES.grey, CROWNS.grey = LEAVES.light, CROWNS.light
local SPROUT = rows [[ .m. mlm .d. ]]

-- Lays a cut on a sheet in a feed's colours, its middle greens flecked a shade darker so no leaf is a flat fill
local function lay(img, x0, y0, cut, feed, plain, salt)
  local palette = PALETTES[feed]
  for y, row in ipairs(cut) do
    for x = 1, #row do
      local c = row:sub(x, x)
      if c ~= "." then
        if c == "m" and hash(x, y, salt) < 0.2 then c = "s" end
        if plain and feed ~= "grey" then c = PLAIN[c] end
        img:drawPixel(x0 + x - 1, y0 + y - 1, hex(palette[c]))
      end
    end
  end
end

local function name(sheet, feed)
  return out .. "/glebe_" .. sheet .. (feed == "grey" and "" or "_" .. feed) .. ".png"
end

for feed, cuts in pairs(LEAVES) do
  local leaves = Image(16, 16, ColorMode.RGB)
  lay(leaves, 0, 0, cuts.broad, feed, true, 211)
  lay(leaves, 9, 0, cuts.wide, feed, true, 223)
  lay(leaves, 0, 10, cuts.medium, feed, true, 227)
  lay(leaves, 7, 10, cuts.small, feed, true, 229)
  lay(leaves, 12, 10, SPROUT, feed, false, 233)
  leaves:saveAs(name("leaves", feed))

  local crown = Image(16, 16, ColorMode.RGB)
  lay(crown, 0, 0, CROWNS[feed].grown, feed, false, 239)
  lay(crown, 11, 0, CROWNS[feed].young, feed, false, 241)
  crown:saveAs(name("crown", feed))
end
