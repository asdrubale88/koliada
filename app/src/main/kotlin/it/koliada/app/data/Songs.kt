package it.koliada.app.data

/**
 * Pronuncia "all'italiana": ч = c (davanti a e/i) o tch, ш = sh, щ = shch, ж = zh, х = kh,
 * г = h (aspirata), и = y (suono tra i ed e), й = j, я = ia, ю = iu, є = ie, ї = ji, ь = '.
 * L'accento tonico è segnato con l'accento grave.
 * I testi e le traduzioni vanno riletti con un madrelingua prima di una versione "vera".
 */
object Songs {
    val all: List<Song> = listOf(dobryiVechir(), shchedryk())

    fun byId(id: String): Song? = all.firstOrNull { it.id == id }

    private fun dobryiVechir() = Song(
        id = "dobryj-vechir",
        title = "Добрий вечір тобі",
        titleTr = "Dòbryj vècir tobì",
        titleIt = "Buona sera a te",
        category = "Natale",
        level = 1,
        emoji = "tree",
        query = "Добрий вечір тобі пане господарю колядка",
        note = "Colyadka tradizionale di Natale: si canta alla porta del padrone di casa, " +
            "portando l'annuncio che il Figlio di Dio è nato. Ogni strofa finisce con lo stesso ritornello.",
        noteUk = "Традиційна різдвяна колядка: її співають біля дверей господаря, сповіщаючи, " +
            "що народився Син Божий. Кожна строфа закінчується тим самим приспівом.",
        lines = listOf(
            line("Добрий=Dòbryj=buona вечір=vècir=sera тобі,=tobì,=a_te", "Buona sera a te,"),
            line("пане=pàne=signore господарю,=hospodàriu,=padrone_di_casa", "signor padrone di casa,"),
            line("Радуйся!=Ràdujsia!=rallegrati!", "rallegrati!"),
            line("Ой=Oj=oh радуйся,=ràdujsia,=rallegrati земле,=zèmle,=o_terra", "Oh, rallegrati, o terra,"),
            line("Син=Syn=Figlio Божий=Bòzhyj=di_Dio народився!=narodỳvsia!=è_nato", "il Figlio di Dio è nato!"),
            line("Застеляйте=Zasteliàjte=ricoprite столи=stòly=le_tavole", "Ricoprite le tavole"),
            line("та=ta=e все=vse=tutto килимами.=kylymàmy.=di_tappeti", "di tappeti ovunque."),
            line("Та=Ta=e кладіть=kladìt'=mettete калачі=kalacì=i_kalachi", "E mettete i kalachi (i pani rituali)"),
            line("з=z=di ярої=iàroji=primaverile пшениці.=pshenỳtsi.=grano", "di grano primaverile."),
            line("Бо=Bo=perché прийдуть=prỳjdut'=verranno до=do=da тебе=tebè=te", "Perché verranno da te"),
            line("три=try=tre празники=pràznyky=feste в=v=in гості.=hòsti.=visita", "tre feste in visita."),
            line("А=A=e що=shcho=che перший=pèrshyj=primo празник=pràznyk=festa", "E la prima festa è"),
            line("Рождество=Rozhdestvò=Natale Христове.=Khrystòve.=di_Cristo", "il Natale di Cristo."),
            line("А=A=e що=shcho=che другий=drùhyj=secondo празник=pràznyk=festa", "E la seconda festa è"),
            line("Святого=Sviatòho=di_san Василя.=Vasỳlia.=Basilio", "quella di san Basilio."),
            line("А=A=e що=shcho=che третій=trètij=terzo празник=pràznyk=festa", "E la terza festa è"),
            line("Святе=Sviatè=santa Водохреща.=Vodokhrèshcha.=Epifania", "la santa Epifania."),
            line("Хай=Khaj=che святкує=sviatkùie=festeggi з=z=con нами=nàmy=noi", "Che festeggi con noi"),
            line("вся=vsia=tutta наша=nàsha=nostra родина.=rodỳna.=famiglia", "tutta la nostra famiglia."),
            line("Вся=Vsia=tutta наша=nàsha=nostra родина,=rodỳna,=famiglia", "Tutta la nostra famiglia,"),
            line("славна=slàvna=gloriosa Україна.=Ukrajìna.=Ucraina", "la gloriosa Ucraina."),
        ),
        videoId = "BaddUEqc1us",
        presetMarks = listOf(
        Mark(7057, 0),
        Mark(10466, 1),
        Mark(14266, 2),
        Mark(17240, 3),
        Mark(20410, 4),
        Mark(27313, 5),
        Mark(30791, 6),
        Mark(34541, 2),
        Mark(37426, 3),
        Mark(40616, 4),
        Mark(47592, 7),
        Mark(50979, 8),
        Mark(54711, 2),
        Mark(57588, 3),
        Mark(60794, 4),
        Mark(67853, 9),
        Mark(71193, 10),
        Mark(75020, 2),
        Mark(77945, 3),
        Mark(81089, 4),
        Mark(88133, 11),
        Mark(91420, 12),
        Mark(95130, 2),
        Mark(98161, 3),
        Mark(101346, 4),
        Mark(108286, 13),
        Mark(111687, 14),
        Mark(115427, 2),
        Mark(118409, 3),
        Mark(121580, 4),
        Mark(128579, 15),
        Mark(132001, 16),
        Mark(135809, 2),
        Mark(138708, 3),
        Mark(141834, 4),
        Mark(148800, 17),
        Mark(152207, 18),
        Mark(155924, 2),
        Mark(158920, 3),
        Mark(162092, 4),
        Mark(169025, 19),
        Mark(172486, 20),
        Mark(176207, 2),
        Mark(179166, 3),
        Mark(182324, 4)
        ),
    )

    private fun shchedryk() = Song(
        id = "shchedryk",
        title = "Щедрик",
        titleTr = "Shchèdryk",
        titleIt = "Canto augurale di Capodanno",
        category = "Natale",
        level = 2,
        emoji = "star",
        query = "Щедрик Щедрик щедрівочка колядка",
        note = "La щедрівка più famosa al mondo (Leontovyč, 1916), nota in inglese come «Carol of the Bells». " +
            "La rondinella annuncia al padrone di casa un anno prospero.",
        noteUk = "Найвідоміша щедрівка у світі (Леонтович, 1916), англійською — «Carol of the Bells». " +
            "Ластівка сповіщає господареві щасливий і багатий рік.",
        lines = listOf(
            line("Щедрик,=Shchèdryk,=canto_augurale щедрик,=shchèdryk,=canto_augurale щедрівочка,=shchedrìvotchka,=canzoncina", "Shchedryk, shchedryk, piccolo canto augurale,"),
            line("прилетіла=pryletìla=è_volata ластівочка=làstivotchka=rondinella", "è arrivata una rondinella"),
            line("стала=stàla=si_mise собі=sobì=tra_sé щебетати,=shchebetàty,=a_cinguettare", "e si è messa a cinguettare,"),
            line("господаря=hospodària=il_padrone викликати:=vyklykàty:=a_chiamare", "per chiamare il padrone di casa:"),
            line("«Вийди,=«Vìjdy,=esci вийди,=vìjdy,=esci господарю,=hospodàriu,=padrone", "«Esci, esci, padrone,"),
            line("подивися=podyvỳsia=guarda на=na=verso кошару,=koshàru,=l'ovile", "guarda l'ovile:"),
            line("там=tam=lì овечки=ovètchky=pecorelle покотились,=pokotỳlys',=hanno_figliato", "le pecorelle hanno figliato,"),
            line("а=a=e ягнички=iahnỳtchky=agnellini народились.=narodỳlys'.=sono_nati", "e sono nati gli agnellini."),
            line("В=V=Nel тебе=tebè=tuo товар=tovàr=bestiame весь=ves'=tutto хороший,=khoròshyj,=bello", "Il tuo bestiame è tutto bello,"),
            line("будеш=bùdesh=avrai мати=màty=avere мільйон=milijòn=un_milione грошей.=hroshèj.=di_soldi", "avrai un milione di soldi."),
            line("Хоч=Khotch=se не=ne=non гроші,=hròshi,=denaro то=to=allora полова,=polòva,=pula", "Se non denaro, almeno la pula;"),
            line("в=v=in тебе=tebè=casa_tua жінка=zhìnka=moglie чорноброва.»=tchornobròva.»=dalle_sopracciglia_nere", "tua moglie ha le sopracciglia nere!»"),
        ),
    )
}
