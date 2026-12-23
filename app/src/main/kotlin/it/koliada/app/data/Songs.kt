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
            "portando l'annuncio che il Figlio di Dio è nato. Qui c'è la prima strofa.",
        noteUk = "Традиційна різдвяна колядка: її співають біля дверей господаря, сповіщаючи, " +
            "що народився Син Божий. Тут — перша строфа.",
        lines = listOf(
            line("Добрий=Dòbryj=buona вечір=vècir=sera тобі,=tobì,=a_te", "Buona sera a te,"),
            line("пане=pàne=signore господарю,=hospodàriu,=padrone_di_casa", "signor padrone di casa,"),
            line("радуйся!=ràdujsia!=rallegrati!", "rallegrati!"),
            line("Ой=Oj=oh радуйся,=ràdujsia,=rallegrati земле,=zèmle,=o_terra", "Oh, rallegrati, o terra,"),
            line("Син=Syn=Figlio Божий=Bòzhyj=di_Dio народився!=narodỳvsia!=è_nato", "il Figlio di Dio è nato!"),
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
