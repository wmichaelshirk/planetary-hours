package dev.shirk.planetaryhours

import dev.shirk.planetaryhours.Liturgy.Rank.BLACK_LETTER
import dev.shirk.planetaryhours.Liturgy.Rank.RED_LETTER
import java.time.MonthDay

/**
 * The fixed holy days of the English Prayer Book: the calendar of the 1928 Proposed (Deposited) Book,
 * which keeps every red-letter day of 1662 and revises its black-letter list.
 *
 * Source: the Society of Archbishop Justus transcription of the 1928 front matter, checked against
 * archive.org scans of the 1927 and 1928 printings, with the 1662 calendar for comparison. Red-letter
 * days are the 1928 Table II "Greater Feasts" (the 1662 red-letter days plus St Mary Magdalen and the
 * Transfiguration); everything else is a black-letter "Lesser Feast". Names are as printed. The fasts
 * of the vigils are left out. Christmas Eve, Christmas Day, St Stephen, St John, the Innocents, the
 * Circumcision and the Epiphany are in the shared temporale ([Liturgy]).
 */
object PrayerBookKalendar {

    private fun feast(month: Int, day: Int, name: String, short: String, rank: Liturgy.Rank) =
        MonthDay.of(month, day).let { it to Liturgy.Observance(name, short, rank, Liturgy.Kind.SANCTORAL, it) }

    val entries: List<Pair<MonthDay, Liturgy.Observance>> = listOf(
        feast(1, 13, "Hilary, Bishop of Poitiers and Doctor, 368", "St Hilary", BLACK_LETTER),
        feast(1, 17, "Antony of Egypt, Abbot, 356", "St Antony", BLACK_LETTER),
        feast(1, 19, "Wulfstan, Bishop of Worcester, 1095", "St Wulfstan", BLACK_LETTER),
        feast(1, 20, "Fabian, Bishop of Rome and Martyr, 250", "St Fabian", BLACK_LETTER),
        feast(1, 21, "Agnes, Roman Virgin and Martyr, c. 304", "St Agnes", BLACK_LETTER),
        feast(1, 22, "Vincent, Spanish Deacon and Martyr, c. 304", "St Vincent", BLACK_LETTER),
        feast(1, 25, "Conversion of St Paul", "Conversion Paul", RED_LETTER),
        feast(1, 26, "Polycarp, Bishop of Smyrna and Martyr, c. 155", "St Polycarp", BLACK_LETTER),
        feast(1, 27, "John Chrysostom, Bishop of Constantinople and Doctor, 407", "St Chrysostom", BLACK_LETTER),
        feast(2, 2, "Purification of the Blessed Virgin Mary", "Purification BVM", RED_LETTER),
        feast(2, 3, "Anskar of Sweden, Bishop, 864", "St Anskar", BLACK_LETTER),
        feast(2, 24, "St Matthias, Apostle", "St Matthias", RED_LETTER),
        feast(3, 1, "David, Bishop of Menevia, 6th cent.", "St David", BLACK_LETTER),
        feast(3, 2, "Chad, Bishop of Lichfield, 672", "St Chad", BLACK_LETTER),
        feast(3, 7, "Perpetua and her Companions, Carthaginian Martyrs, 203", "St Perpetua", BLACK_LETTER),
        feast(3, 12, "Gregory the Great, Bishop of Rome and Doctor, 604", "St Gregory", BLACK_LETTER),
        feast(3, 17, "Patrick, of Ireland, Bishop, 461", "St Patrick", BLACK_LETTER),
        feast(3, 20, "Cuthbert, Bishop of Lindisfarne, 687", "St Cuthbert", BLACK_LETTER),
        feast(3, 21, "Benedict, Abbot of Monte Cassino, c. 540", "St Benedict", BLACK_LETTER),
        feast(3, 25, "Annunciation of our Lady", "Annunciation", RED_LETTER),
        feast(4, 3, "Richard, Bishop of Chichester, 1253", "St Richard", BLACK_LETTER),
        feast(4, 4, "Ambrose, Bishop of Milan and Doctor, 397", "St Ambrose", BLACK_LETTER),
        feast(4, 11, "Leo the Great, Bishop of Rome and Doctor, 461", "St Leo", BLACK_LETTER),
        feast(4, 19, "Alphege, Archbishop of Canterbury and Martyr, 1012", "St Alphege", BLACK_LETTER),
        feast(4, 21, "Anselm, Archbishop of Canterbury and Doctor, 1109", "St Anselm", BLACK_LETTER),
        feast(4, 23, "George, Martyr", "St George", BLACK_LETTER),
        feast(4, 25, "St Mark, Evangelist", "St Mark", RED_LETTER),
        feast(4, 30, "Catherine of Siena, Virgin, 1380", "St Cath. Siena", BLACK_LETTER),
        feast(5, 1, "St Philip and St James, Apostles", "Philip & James", RED_LETTER),
        feast(5, 2, "Athanasius, Bishop of Alexandria and Doctor, 373", "St Athanasius", BLACK_LETTER),
        feast(5, 4, "Monnica, Matron, 387", "St Monnica", BLACK_LETTER),
        feast(5, 6, "St John Evangelist, ante Portam Latinam", "St John ante PL", BLACK_LETTER),
        feast(5, 19, "Dunstan, Archbishop of Canterbury, 988", "St Dunstan", BLACK_LETTER),
        feast(5, 25, "Aldhelm, Bishop of Sherborne, 709", "St Aldhelm", BLACK_LETTER),
        feast(5, 26, "Augustine, first Archbishop of Canterbury, 605", "St Augustine", BLACK_LETTER),
        feast(5, 27, "Venerable Bede, of Jarrow, Presbyter and Doctor, 735", "Ven. Bede", BLACK_LETTER),
        feast(6, 5, "Boniface, Bishop of Mainz and Martyr, c. 755", "St Boniface", BLACK_LETTER),
        feast(6, 9, "Columba, Abbot of Iona, 597", "St Columba", BLACK_LETTER),
        feast(6, 11, "St Barnabas, Apostle", "St Barnabas", RED_LETTER),
        feast(6, 14, "Basil, Bishop of Caesarea in Cappadocia and Doctor, 379", "St Basil", BLACK_LETTER),
        feast(6, 22, "Alban, Martyr, c. 304", "St Alban", BLACK_LETTER), // check: June 17 in 1662; 1928 moved him to June 22
        feast(6, 24, "Nativity of St John Baptist", "St John Baptist", RED_LETTER),
        feast(6, 28, "Irenaeus, Bishop of Lyons and Doctor, c. 202", "St Irenaeus", BLACK_LETTER),
        feast(6, 29, "St Peter, Apostle and Martyr", "St Peter", RED_LETTER),
        feast(7, 2, "Visitation of the Blessed Virgin Mary", "Visitation BVM", BLACK_LETTER), // check: italic like the Greater Feasts on justus, but not in Table II
        feast(7, 15, "Swithun, Bishop of Winchester, c. 862; translated 971", "St Swithun", BLACK_LETTER),
        feast(7, 20, "Margaret, Virgin and Martyr at Antioch in Pisidia", "St Margaret", BLACK_LETTER),
        feast(7, 22, "St Mary Magdalen", "St Mary Magdalen", RED_LETTER),
        feast(7, 25, "St James the Great, Apostle and Martyr", "St James", RED_LETTER),
        feast(7, 26, "Anne, Mother to the Blessed Virgin Mary", "St Anne", BLACK_LETTER),
        feast(8, 1, "Lammas Day", "Lammas Day", BLACK_LETTER), // printed in brackets: a folk day, no saint
        feast(8, 5, "Oswald, King of Northumbria and Martyr, 642", "St Oswald", BLACK_LETTER),
        feast(8, 6, "Transfiguration of our Lord", "Transfiguration", RED_LETTER),
        feast(8, 7, "Name of Jesus", "Name of Jesus", BLACK_LETTER),
        feast(8, 10, "Laurence, Deacon at Rome and Martyr, 258", "St Laurence", BLACK_LETTER),
        feast(8, 20, "Bernard of Clairvaux, Abbot, 1153", "St Bernard", BLACK_LETTER),
        feast(8, 24, "St Bartholomew, Apostle", "St Bartholomew", RED_LETTER),
        feast(8, 28, "Augustine, Bishop of Hippo in Africa and Doctor, 430", "St Augustine", BLACK_LETTER),
        feast(8, 29, "Beheading of St John Baptist", "Beheading of JB", BLACK_LETTER),
        feast(8, 31, "Aidan, Bishop of Lindisfarne, 651", "St Aidan", BLACK_LETTER),
        feast(9, 1, "Giles of Provence, Abbot, c. 720", "St Giles", BLACK_LETTER),
        feast(9, 8, "Nativity of the Blessed Virgin Mary", "Nativity of BVM", BLACK_LETTER),
        feast(9, 13, "Cyprian, Bishop of Carthage and Martyr, 258", "St Cyprian", BLACK_LETTER), // check: Sept 26 in 1662; 1928 moved him to Sept 13
        feast(9, 14, "Holy Cross Day", "Holy Cross Day", BLACK_LETTER),
        feast(9, 16, "Ninian, Bishop in Galloway, c. 430", "St Ninian", BLACK_LETTER),
        feast(9, 19, "Theodore of Tarsus, Archbishop of Canterbury, 690", "St Theodore", BLACK_LETTER),
        feast(9, 21, "St Matthew, Apostle and Evangelist", "St Matthew", RED_LETTER),
        feast(9, 29, "St Michael and All Angels", "Michaelmas", RED_LETTER),
        feast(9, 30, "Jerome, Presbyter and Doctor, 420", "St Jerome", BLACK_LETTER),
        feast(10, 1, "Remigius, Bishop of Rheims, c. 530", "St Remigius", BLACK_LETTER),
        feast(10, 4, "Francis of Assisi, 1226", "St Francis", BLACK_LETTER),
        feast(10, 6, "Faith of Aquitaine, Virgin and Martyr, c. 304", "St Faith", BLACK_LETTER),
        feast(10, 9, "Denys, Bishop and Martyr", "St Denys", BLACK_LETTER),
        feast(10, 13, "Edward the King and Confessor, 1066, translated 1163", "Edward Confessor", BLACK_LETTER),
        feast(10, 17, "Etheldreda, Queen and Abbess of Ely, 679", "St Etheldreda", BLACK_LETTER),
        feast(10, 18, "St Luke, Evangelist", "St Luke", RED_LETTER),
        feast(10, 25, "Crispin and Crispinian, Martyrs", "Crispin & Crisp.", BLACK_LETTER),
        feast(10, 26, "Alfred, King of the West Saxons, 899", "King Alfred", BLACK_LETTER),
        feast(10, 28, "St Simon and St Jude, Apostles", "Simon & Jude", RED_LETTER),
        feast(11, 1, "All Saints' Day", "All Saints", RED_LETTER),
        feast(11, 2, "Commemoration of All Souls", "All Souls", BLACK_LETTER),
        feast(11, 6, "Leonard, Abbot, c. 559", "St Leonard", BLACK_LETTER),
        feast(11, 8, "Saints, Martyrs, and Doctors of the Church of England", "English Saints", BLACK_LETTER),
        feast(11, 11, "Martin, Bishop of Tours, c. 397", "Martinmas", BLACK_LETTER),
        feast(11, 16, "Hugh, Bishop of Lincoln, 1200", "St Hugh", BLACK_LETTER), // check: Nov 17 in 1662; 1928 moved him to Nov 16
        feast(11, 17, "Hilda, Abbess of Whitby, 680", "St Hilda", BLACK_LETTER),
        feast(11, 20, "Edmund, King of East Anglia and Martyr, 870", "St Edmund", BLACK_LETTER),
        feast(11, 22, "Cecilia, Virgin and Martyr at Rome, c. 230", "St Cecilia", BLACK_LETTER),
        feast(11, 23, "Clement, Bishop of Rome and Martyr, c. 100", "St Clement", BLACK_LETTER),
        feast(11, 25, "Catherine, Virgin and Martyr at Alexandria", "St Catherine", BLACK_LETTER),
        feast(11, 30, "St Andrew, Apostle", "St Andrew", RED_LETTER),
        feast(12, 4, "Clement of Alexandria, Doctor, c. 210", "St Clement Alex.", BLACK_LETTER),
        feast(12, 6, "Nicolas, Bishop of Myra in Lycia", "St Nicolas", BLACK_LETTER),
        feast(12, 8, "Conception of the Blessed Virgin Mary", "Conception BVM", BLACK_LETTER),
        feast(12, 16, "O Sapientia", "O Sapientia", BLACK_LETTER), // printed in brackets: the first of the O Antiphons
        feast(12, 17, "Ignatius, Bishop of Antioch and Martyr in Rome, c. 110", "St Ignatius", BLACK_LETTER),
        feast(12, 21, "St Thomas, Apostle", "St Thomas", RED_LETTER),
    )
}
