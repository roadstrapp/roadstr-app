package app.roadstr.core.discovery.lexicon

/**
 * The bridge between what people type for Bitcoin payments and the two OpenStreetMap tags that
 * record them: `currency:XBT` for Bitcoin and `payment:lightning` for everything that is paid
 * through a Lightning invoice, Cashu wallets and zaps included (OpenStreetMap has no tag for those).
 *
 * The names are the same in every language, so they are kept once and merged behind each vocabulary.
 */
internal object LexiconPayments {
    private const val NAMES = """
a BITCOIN: bitcoin*, btc, xbt, satoshi, satoshis, onchain, on chain, биткоин*, биткойн*, μπιτκοιν*, ビットコイン, 比特币, 比特幣
a LIGHTNING: lightning, lightning network, lightning payment, lightning payments, lightning address, bitcoin lightning, bitcoin lightning network, bitcoin over lightning, btc lightning, ln, bitcoin ln, btc ln, lnurl, lnurlp, bolt11, bolt 11, bolt12, bolt 12, bolt card, boltcard, wallet of satoshi, cashu, ecash, nutzap*, zap, zaps, zapping, лайтнинг, лайтнинг нетворк, ライトニング, ライトニングネットワーク, 闪电网络, 閃電網路, 閃電網絡
"""

    private const val SATS = "a BITCOIN: sats"

    /** SATS is a chain of gyms in these languages' countries. */
    private val satsIsAGym = setOf("sv", "da", "fi")

    /** "That accepts", "pay with": they say nothing about the place, so they must not be read as a name. */
    private val verbs: Map<String, String> = mapOf(
        "bg" to "приема, приемат, приемащи, плащане, плащам, платя",
        "cs" to "přijímá, přijímají, přijímající, platba, platby, platit, zaplatit",
        "da" to "tager imod, accepterer, betaling, betale, betal",
        "de" to "akzeptiert, akzeptieren, nimmt, bezahlen, zahlen, zahlung, bezahlung, annimmt",
        "el" to "δέχεται, δέχονται, πληρωμή, πληρωμές, πληρώσω",
        "en" to "that, which, accept, accepts, accepting, take, takes, taking, pay, paying, payment, payments, using",
        "es" to "acepta, aceptan, acepte, acepten, pagar, pagos",
        "et" to "aktsepteerib, aktsepteerivad, makse, maksmine, maksta",
        "fi" to "hyväksyy, hyväksyvät, maksu, maksaa, maksaminen",
        "fr" to "accepte, acceptent, acceptant, payer, paiement, paiements",
        "ga" to "a ghlacann le, glacann, íocaíocht, íoc",
        "hr" to "primaju, prihvaća, prihvaćaju, plaćanje, platiti",
        "hu" to "elfogad, elfogadó, elfogadnak, fizetés, fizetni",
        "it" to "accetta, accettano, accetti, accettino, prende, prendono, pagare, pagamento, pagamenti",
        "ja" to "使える, 決済, 支払い, 払える",
        "lt" to "priima, priimantis, mokėjimas, mokėti",
        "lv" to "pieņem, maksājums, maksāt",
        "mt" to "jaċċetta, jaċċettaw, ħlas, tħallas",
        "nl" to "accepteert, accepteren, betalen, betaling, betalingen",
        "pl" to "akceptuje, akceptują, akceptujące, przyjmuje, płatność, płatności, zapłacić, płacić",
        "pt" to "aceita, aceitam, aceite, aceitem, pagar, pagamento, pagamentos",
        "ro" to "acceptă, plată, plăți, plăti, plătesc",
        "ru" to "принимает, принимают, принимающие, оплата, оплатить, платить",
        "sk" to "prijíma, prijímajú, platba, platby, platiť, zaplatiť",
        "sl" to "sprejema, sprejemajo, plačilo, plačati",
        "sv" to "tar emot, accepterar, betalning, betala",
        "zh" to "接受, 支付, 付款, 可以用",
    )

    fun textFor(language: String): String = buildString {
        append(NAMES)
        if (language !in satsIsAGym) appendLine(SATS)
        verbs[language]?.let { appendLine("filler: $it") }
        if (language != "en") appendLine("filler: ${verbs.getValue("en")}")
    }
}
