"""Turns on Manufacturing Consent's historical forms by default, for the watch face.

Watch Face Format can't ask for OpenType features, but Android's shaper always applies 'calt'. So this adds to
'calt' the font's own 'hist' rule (round r, U+A75B, after b d h o p thorn) and a long-s rule of our own: s becomes
long s (U+017F) when another lowercase letter follows, except f, b and k (and the f ligatures). A final s, an s
before an apostrophe or a hyphen, and capital S stay as they are.

    python3 -m venv /tmp/ftenv && /tmp/ftenv/bin/pip install fonttools
    git show cf2e811:watchface/src/main/res/font/manufacturing_consent.ttf > /tmp/mc.ttf   # the original
    /tmp/ftenv/bin/python -I tools/patch_font.py /tmp/mc.ttf watchface/src/main/res/font/manufacturing_consent.ttf
"""
import sys
import unicodedata

from fontTools.ttLib import TTFont
from fontTools.ttLib.tables import otTables as ot

MARK = "historical forms on by default (Planetary Hours)"

src, dst = sys.argv[1], sys.argv[2]
font = TTFont(src)
names = font["name"]
version = names.getDebugName(5)
if MARK in version:
    sys.exit(f"{src} is already patched")

gsub = font["GSUB"].table
lookups = gsub.LookupList.Lookup
cmap = font.getBestCmap()


def coverage(glyphs):
    c = ot.Coverage()
    c.glyphs = sorted(set(glyphs), key=font.getGlyphID)
    return c


def lookup(kind, subtable):
    lk = ot.Lookup()
    lk.LookupType, lk.LookupFlag, lk.SubTable, lk.SubTableCount = kind, 0, [subtable], 1
    lookups.append(lk)
    gsub.LookupList.LookupCount = len(lookups)
    return len(lookups) - 1


# s -> long s
single = ot.SingleSubst()
single.mapping = {"s": "longs"}
to_long = lookup(1, single)

# ... where a lowercase letter follows, other than f, b, k
letters = {g for cp, g in cmap.items() if unicodedata.category(chr(cp)) == "Ll"} | {"longs"}
letters -= {"f", "b", "k", "f_f", "f_f_i", "f_f_l", "fi", "fl"}
letters &= set(font.getGlyphOrder())
chain = ot.ChainContextSubst()
chain.Format = 3
chain.BacktrackCoverage, chain.InputCoverage, chain.LookAheadCoverage = [], [coverage(["s"])], [coverage(letters)]
chain.BacktrackGlyphCount, chain.InputGlyphCount, chain.LookAheadGlyphCount = 0, 1, 1
record = ot.SubstLookupRecord()
record.SequenceIndex, record.LookupListIndex = 0, to_long
chain.SubstLookupRecord, chain.SubstCount = [record], 1
long_s = lookup(6, chain)

feature = {r.FeatureTag: r.Feature for r in gsub.FeatureList.FeatureRecord}
calt = feature["calt"]
calt.LookupListIndex = sorted(set(calt.LookupListIndex) | set(feature["hist"].LookupListIndex) | {long_s})
calt.LookupCount = len(calt.LookupListIndex)

for r in names.names:
    if r.nameID == 5:
        r.string = f"{version}; {MARK}"
font.save(dst)
print("calt lookups", calt.LookupListIndex)
