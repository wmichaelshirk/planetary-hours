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
3. **One more complication: weather.** Either a new complication slot or WFF's built-in `WEATHER.*` sources.
4. **Arrange the complications and the date** so they don't hide too much of the astrolabe or look busy. The
   Planetary Hour ring and the Kalendar already cover the lower plate; the Moon can sit under the centre slot
   when far south, and reaches past Cancer into the civil ring when far north.

## Kalendar

1. **(Last) The liturgical day.** Show the day's feast or observance in the Kalendar. This means intersecting
   three cycles and deciding which one wins on a given day: the Easter (Paschal) cycle of movable feasts, Lent,
   Septuagesima, Ascension, Pentecost and Corpus Christi; the Christmas cycle of Advent, Christmas and Epiphany;
   and the fixed sanctoral cycle of saints' days. It needs a precedence order so a movable feast or Sunday can
   outrank a saint, plus the date of Easter (computus) and the Sundays after Epiphany and Pentecost.
