# TODO

## Astrolabe watch face

1. **(Maybe) Astrological aspects between the Sun, Moon and Ascendant**, shown when they occur: conjunction 0°,
   sextile 60°, square 90°, trine 120°, opposition 180° (within some orb). The Sun and Moon longitudes are already
   computed in the face; the Ascendant (the ecliptic point rising on the eastern horizon) needs LST, latitude and
   obliquity, all of which the face already has.
2. **Weather: DONE 2026-12-10 as the four elements** (commits 091dfae, 1af2598, 10f7430). From WFF's built-in
   `WEATHER.*` sources; no numbers or degrees anywhere.
   - The globe is quartered into the elements: Fire (hot, dry) vermilion upper left, Air (hot, wet) azure upper
     right, Water (cold, wet) verdigris lower right, Earth (cold, dry) raw umber lower left, each with its sign
     drawn as lines; the globe shows faintly (25 %) over them. Hidden, with the globe at full strength, when there
     is no weather.
   - The condition emoji is the index: across = chance of precipitation (0 % left, 100 % right), up and down =
     temperature (30 F bottom, 100 F top), squeezed onto the disc.
   - Conditions: fog and mist are fainter clouds (70 %, 50 %); rain and snow fade by intensity (100/70/50 %) under
     a solid cloud, with a dark shadow under the drops; partly cloudy at night is the Moon behind a cloud.
   - The earlier temperature meter and raindrop are commented out in the XML, not deleted.
   - Ideas if wanted later: the hourly forecast (`WEATHER.HOURS.<n>.*`, ~8 h) as emoji beside their hours on the
     civil ring; compare the element with the Planetary Hour's planet (Saturn cold/dry, Jupiter hot/moist, Mars
     and Sun hot/dry, Venus and Moon cold/moist, Mercury changeable).

   *Original design notes (2026-12-05), kept for reference:*
   - **Condition as an emoji** from `WEATHER.CONDITION` (0-15: unknown, clear, cloudy, fog, heavy rain, heavy snow,
     rain, snow, sunny, thunderstorm, sleet, light snow, light rain, mist, partly cloudy, windy; handle all 16, and
     `WEATHER.IS_DAY` for day/night variants). Chance of rain/snow (`WEATHER.CHANCE_OF_PRECIPITATION`, 0-100) shown
     without numbers too, e.g. by the emoji's opacity or a short bar.
   - **Temperature as coloured bars, wrapped as a meter around the globe** (the globe sits at the dial centre with
     its radius = the horizon's top): today's low (`WEATHER.DAY_TEMPERATURE_LOW`) to high
     (`WEATHER.DAY_TEMPERATURE_HIGH`) as an arc, with the current `WEATHER.TEMPERATURE` marked on it, coloured
     cold to hot. Mind `WEATHER.TEMPERATURE_UNIT` (1 C, 2 F) when mapping to colours and angles.
   - Guard with `WEATHER.IS_AVAILABLE`; `WEATHER.IS_ERROR` can be true alongside it (stale data).
   - Other data available if wanted: hourly forecast `WEATHER.HOURS.<n>.*` (~8 h: condition, temperature, UV),
     daily `WEATHER.DAYS.<n>.*` (~5 days: day/night conditions, low/high, precipitation chance, UV), `UV_INDEX`.
     One idea: the next hours' condition emoji beside their hours on the civil 24 h ring.
   - **Built 2026-12-05** (being watched for a few days): meter always runs day's low (8 o'clock) to high
     (4 o'clock) with absolute colours (0F slate blue .. 100F brick); condition emoji in the opening; raindrop or
     snowflake whose opacity is the current hour's chance of precipitation. To check: the zodiac ring passing the
     emoji near midnight; whether to use the day's chance of rain instead of the hour's.
   - **Follow-up: the four elements.** Show the weather as the medieval qualities Hot/Cold and Wet/Dry and their
     element: Fire (hot, dry), Air (hot, wet), Water (cold, wet), Earth (cold, dry).
     - Hot/Cold from the temperature: above the midpoint of the day's low..high (simplest), an absolute line, or
       relative to the season (most medieval, but needs a seasonal norm the face doesn't have).
     - Wet/Dry from the condition and chance of rain (WFF has no humidity): rain, snow, fog, mist, sleet or a high
       chance = Wet; clear, sunny, windy = Dry; cloudy probably Wet.
     - Show it as the element's triangle in the meter's opening beside the condition emoji, probably replacing the
       raindrop. Draw the triangles as shapes (Fire up, Water down, Air/Earth with a crossbar) in case the Wear OS
       font lacks the alchemical symbols U+1F701..1F704.
     - Maybe later: compare it with the Planetary Hour's planet (Saturn cold/dry, Jupiter hot/moist, Mars and Sun
       hot/dry, Venus and Moon cold/moist, Mercury changeable).
3. **Arrange the complications and the date: DONE** (layout round 2026-12-04; Planetary Hour dial moved out onto
   Capricorn 2026-12-05). The hands crossing the elements disc at the centre is accepted: they move, as on any
   clock face.
4. **Fixed stars** on the rete: done 2026-12-08 for the four Royal Stars and 11 of the 15 Behenian stars (group
   `fixedStars` in the zodiac ring; data in its comment). **Left off:** Algol, Capella, Alkaid and Vega. This
   face projects from the north pole, so they fall at r 274-353, beyond the screen. If wanted later: pin them
   to the rim at their true RA (right rising/culmination, wrong distance), or mark and name them at the rim.
5. **(Back burner) A font for the zodiac signs, and a general colour pass.**
6. **(Last) Southern hemisphere.** Wanted, but the lowest priority. The face projects from the north pole only;
   south of the equator the plate, rete and stars need the south-pole projection.

## Kalendar

1. **(Last) The liturgical day.** Show the day's feast or observance in the Kalendar. This means intersecting
   three cycles and deciding which one wins on a given day: the Easter (Paschal) cycle of movable feasts, Lent,
   Septuagesima, Ascension, Pentecost and Corpus Christi; the Christmas cycle of Advent, Christmas and Epiphany;
   and the fixed sanctoral cycle of saints' days. It needs a precedence order so a movable feast or Sunday can
   outrank a saint, plus the date of Easter (computus) and the Sundays after Epiphany and Pentecost.

   **Progress (2026-12-08).** The Prayer Book (1928) is in `app/src/main/resources/liturgy/prayer-book-1928.kal`:
   temporale, sanctorale, Table V precedence and the Table of Fasts. The top of the face shows the day kept
   (greater feasts in red) and a dark-grey "fast" on fast days. Still to do, one step at a time:
   - Done 2026-12-11: "fast" on the watch on a Friday (unclipped); O Sapientia and Lammas are `[notes]`, never
     the day kept (the `rubric` rank is gone); Ash Wednesday and Good Friday are not red (greater fasts).
   - Done 2026-12-11, good enough: Christmas Eve and Whitsun Eve stay fasts; Friday abstinence except Dec 24..Jan 4,
     the Epiphany, Friday in Easter week and the Friday after Ascension Day (the Eve of the Epiphany only on a Friday).
   - Loose ends: the `# check` entries in the file. Verify the Table of Fasts wording.
   - **Sarum: Fast vs Abstinence.** Done 2026-12-11 for the screen: `[discipline]` in `sarum.kal`, its own definition
     apart from `[fasts]`: `fast` (fasting with abstinence: the canonical Vigils, the Ember Days, Lent Mon-Sat, and S.
     Martin's Fast on Mon/Wed/Fri) or `abstinence` (Fridays, Rogation Days, S. Mark, Lent's Sundays, S. Martin's Fast
     daily, Nov 12..Dec 24). Source: a Gemini summary, to check against Palmer and Pearson. The face stays as it was
     (user, 2026-12-11): its "Fast." comes from `[fasts]` and the temporale, not from `[discipline]`.
   - **Sarum, after Palmer's *Diurnal*** (`liturgy/sarum.kal`; Kalendar, General Rubricks and both Tables in
     `~/Downloads/missale.pdf`, the tables transcribed in `docs/`). Done 2026-12-10: the sanctorale from Palmer's
     Kalendar (memorials, `rulers`, Vigils as `[fasts]`, notes as `[notes]`); Christmastide in the temporale.
     Next, in order:
     1. ~~Day classes~~ done 2026-12-10: `[classes]`, `octave-rulers`, `ruled-octave-day`/`octave-day`, temporale
        ranks in Palmer's words (dump: `LiturgyTest.dumpClasses`). Lesser Sundays are the Sundays a history begins
        on, `first/last unoccupied` (occupied = a double or a ruled octave day/day in a ruled octave); `[classes]` lines
        name the history begun (`history=...; book=...`). Corpus Christi's octave is kept without Rulers. All the histories
        named (Lesser Sundays (b), (c), (e) begin none). Open: Trinity's three days "within an Octave without Rulers".
     2. ~~`[occurrence]`~~ done 2026-12-11: the grid, with the footnotes (*, ‡ a/b/c, §) and the Proper of the Season
        as lines before it; Pearson's `[groups]`/`[precedence]` gone. Open: a ruled iii on the Ascension's octave day is
        omitted if the morrow is occupied (now it waits); the Sunday's memory before the Ascension's within that
        octave (Palmer's general order puts octaves first); "vacant day" read as: the translated feast would have the
        service, and nothing else on the day is put off.
     3. ~~`[concurrence]`~~ done 2026-12-11: the Table of Concurrence as a grid (headings may join classes,
        `lesser-sunday, inferior-sunday`) with the three footnotes as lines; `Liturgy.vespers()` (dump:
        `LiturgyTest.dumpVespers`). A day that is no row (feria, Vigil, day in an octave, iii lessons) gives way to a
        column; a morrow that is no column has no First Vespers; a blank cell reads as 2. † never arises 2020-2040.
     4. ~~The face~~ done 2026-12-11: Sarum shows the day kept (feast, octave, else the temporale), the fast marking
        it until Vespers, and the evening from `vespers()`. Octave weekdays too long for the arc are shortened ("Fri.
        in the 8ve of SS. Peter and Paul"); the Nativity BVM's octave is `octave=the Nativity BVM`. To check on the
        watch. Seen in the dump: the Vigil of S. Thomas marks Advent iiij (Sun Dec 20 2026) as a fast (below).
     - ~~Lesser Sundays in Trinity-tide~~ already in `[classes]`: the first unoccupied Sunday after each date
       (Jul 27, Aug 27, Sep 11, Sep 20, Sep 27, Oct 27), with its history.
     - ~~The fast of a Vigil falling on a Sunday is kept on the Saturday~~ done 2026-12-11 (Pearson): `anticipate` on
       the `[fasts]` Vigils. Vigil memories done 2026-12-11 (`memory`): on a feast, or with an Ember Day, a memory of the
       Vigil, doubles included; only the fast moves to the Saturday, the memory stays with the Vigil's own day (a Sunday
       has it); an Ember Day (unclassed) under a feast has a memory. (The Topical Guide's "ruled on Sundays" concerns
       cathedral use, not modelled.) Christmas Eve and the Vigil of the Epiphany
       take a Sunday from the Sunday (`over-sunday`), with a memory of it (Advent iiij), their fasts on the Saturday
       (`anticipate`). A Vigil doesn't follow a translated feast. User's order of sources:
       Palmer first for dates and rules, Pearson where Palmer is silent.
     - The typeset PDF's Table of Occurrence differs from the book in five cells (listed in `docs/`).
   - Later: a `:liturgy` module and a printed LaTeX kalendar.
2. **A liturgical day screen**, opened by tapping the liturgical day complication, showing more than the
   complication can: the morning's feast, its rank, all commemorations, any notes (O Sapientia, Lammas), and whether
   it is a day of fasting or abstinence; then the evening's feast, rank and commemorations (which may differ).
   A full-screen Wear Compose Material 3 activity (`LiturgicalDayActivity`), not a tile: a tile can't be opened from
   a complication, and its fixed layouts don't scroll. A summary tile could be added later from the same data.
