# TODO

## Astrolabe watch face

1. **(Maybe) Ortus / Occasus and Aurora / Crepusculum labels**, as on the Prague Orloj: ORTUS (rising) and
   OCCASUS (setting) on the horizon circle, AURORA and CREPUSCULUM in the twilight band between the horizon and
   the -18° circle. Both circles depend on latitude, so the labels have to move with them (inside the astrolabe
   slot; text positions must be whole numbers).
2. **(Maybe) Astrological aspects between the Sun, Moon and Ascendant**, shown when they occur: conjunction 0°,
   sextile 60°, square 90°, trine 120°, opposition 180° (within some orb). The Sun and Moon longitudes are already
   computed in the face; the Ascendant (the ecliptic point rising on the eastern horizon) needs LST, latitude and
   obliquity, all of which the face already has.
3. **Weather, from WFF's built-in `WEATHER.*` sources** (no complication slot; WFF v2+, location from the phone or
   network). Design (2026-12-05, not yet implemented). **No numbers or degrees anywhere in the UI.**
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
4. **Arrange the complications and the date** so they don't hide too much of the astrolabe or look busy. The
   Planetary Hour ring and the Kalendar already cover the lower plate; the Moon can sit under the centre slot
   when far south, and reaches past Cancer into the civil ring when far north.

## Kalendar

1. **(Last) The liturgical day.** Show the day's feast or observance in the Kalendar. This means intersecting
   three cycles and deciding which one wins on a given day: the Easter (Paschal) cycle of movable feasts, Lent,
   Septuagesima, Ascension, Pentecost and Corpus Christi; the Christmas cycle of Advent, Christmas and Epiphany;
   and the fixed sanctoral cycle of saints' days. It needs a precedence order so a movable feast or Sunday can
   outrank a saint, plus the date of Easter (computus) and the Sundays after Epiphany and Pentecost.
