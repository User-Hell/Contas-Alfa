package br.com.contasalfa.mascot

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

internal enum class PhraseMode(val label: String) { FIXED("Fixa"), RANDOM("Aleatória"), SEQUENTIAL("Sequencial") }

internal data class KyuPhrases(val mode: PhraseMode = PhraseMode.FIXED, val lines: List<String> = emptyList(),
    val fixed: Int = 0) {
    fun encode(): String = JSONObject().put("mode", mode.name).put("lines", JSONArray(lines)).put("fixed", fixed).toString()

    companion object {
        fun decode(raw: String): KyuPhrases? = runCatching {
            val json = JSONObject(raw)
            val array = json.getJSONArray("lines")
            val lines = (0 until array.length()).map { array.getString(it) }
            require(lines.all { it.isNotBlank() })
            val fixed = json.getInt("fixed")
            require(fixed in 0..lines.lastIndex.coerceAtLeast(0))
            KyuPhrases(PhraseMode.valueOf(json.getString("mode")), lines, fixed)
        }.getOrNull()
    }
}

internal val MascotExpression.phraseKey get() = "kyu_phrases_" + name.lowercase()

internal class KyuPhraseSession(private val random: Random = Random.Default) {
    private val last = mutableMapOf<MascotExpression, Pair<KyuPhrases, Int>>()
    private var active: MascotExpression? = null

    fun text(presentation: MascotPresentation, config: KyuPhrases): String {
        val expression = presentation.expression
        val previous = last[expression]?.takeIf { it.first == config }?.second
        val same = active == expression
        active = expression
        if (config.lines.isEmpty()) {
            last.remove(expression)
            return presentation.message
        }
        val count = config.lines.size
        val index = when {
            same && previous != null -> previous
            config.mode == PhraseMode.FIXED -> config.fixed
            config.mode == PhraseMode.SEQUENTIAL -> ((previous ?: -1) + 1) % count
            previous == null || count == 1 -> random.nextInt(count)
            else -> (previous + 1 + random.nextInt(count - 1)) % count
        }
        last[expression] = config to index
        return config.lines[index]
    }
}

internal fun MascotExpression.defaultPhrases(): KyuPhrases {
    val (openings, responses) = when (this) {
        MascotExpression.CONFIDENT -> listOf(
            "A reserva ganhou espaço.",
            "O mês ainda tem margem.",
            "Os fixos estão mapeados.",
            "A lista está em ordem.",
            "O orçamento respirou.",
            "Hoje o caixa está de bom humor.",
        ) to listOf(
            "Água mole em pedra dura: até um aporte pequeno conta.",
            "De grão em grão, a galinha enche o papo.",
            "Confira se a próxima meta cabe no mês.",
            "A promoção pode esperar o próximo café.",
            "Compare o total do carrinho com o que você planejou.",
            "Deixe separado o dinheiro das contas que ainda vão chegar.",
            "Se bater vontade de comprar, coloque na lista e revise amanhã.",
            "O melhor atalho hoje é conferir a fatura.",
            "Guarde o troco se ele fizer sentido para sua meta.",
            "O boleto foi domado. A assinatura esquecida ainda está solta.",
        )
        MascotExpression.SIX_EYES -> listOf(
            "O saldo deixou a sala iluminada.",
            "Seis olhos no extrato.",
            "Dá para enxergar o mês inteiro.",
            "Tem espaço para planejar com calma.",
            "O caixa está jogando no modo estratégico.",
            "Hoje até o futuro entrou no orçamento.",
        ) to listOf(
            "Confira quanto da folga depende de dinheiro que ainda vai cair.",
            "Simule uma parcela antes de usar o limite.",
            "Uma meta com data dá mais contexto ao próximo aporte.",
            "Separe o que é reserva do que já tem destino.",
            "Reveja as mensalidades esquecidas antes de adicionar outra.",
            "Compare o planejado com o que aconteceu de fato.",
            "Será que a próxima compra continua interessante amanhã?",
            "Uma folga no mês não precisa virar frete grátis de última hora.",
            "O cartão pode ter poderes, mas a fatura conhece o contra-ataque.",
            "Se a meta estiver perto, confira o custo total em vez de adivinhar.",
        )
        MascotExpression.SERIOUS -> listOf(
            "Hora de olhar o mês com calma.",
            "O calendário pede atenção.",
            "Seu orçamento já tem história para contar.",
            "Mais uma rodada de conferência.",
            "Respira e abre o extrato.",
            "O importante agora é a próxima decisão.",
        ) to listOf(
            "Anote as contas certas antes de contar com entradas previstas.",
            "Confira a data de fechamento do cartão.",
            "Organize os próximos vencimentos pela data.",
            "Veja qual categoria mais explica as saídas.",
            "Compare quantidade de compras com valor para achar o padrão.",
            "Amanhã é um bom prazo para rever uma compra por impulso.",
            "Uma compra sem categoria ainda merece entrar no extrato.",
            "Olhe o saldo real e o previsto antes de decidir.",
            "Uma semana curta também pode ter uma fatura comprida.",
            "Confira se aquele gasto pequeno se repetiu mais do que parecia.",
        )
        MascotExpression.HURT -> listOf(
            "Uma categoria pediu pausa.",
            "O orçamento levou um arranhão.",
            "A margem merece cuidado.",
            "Até o Kyu erra a conta de cabeça.",
            "O carrinho pode esperar.",
            "Tem uma pendência pedindo revisão.",
        ) to listOf(
            "Veja quais lançamentos puxaram a categoria para cima.",
            "Acerte a categoria antes de aumentar o teto.",
            "Separe os fixos dos gastos que você consegue adiar.",
            "Compare o valor total com o de cada parcela.",
            "Comece pela maior despesa que você ainda pode mudar.",
            "Acompanhe a fatura aberta antes de colocar mais uma parcela.",
            "Confira se a compra aparece duas vezes no extrato.",
            "A promoção não vai pagar a diferença no fim do mês.",
            "O orçamento precisa de uma pausa, igual eu depois de três boletos.",
            "Um ajuste vale mais que apagar o lançamento.",
        )
        MascotExpression.DISAPPOINTED -> listOf(
            "O mês apertou.",
            "O saldo pede atenção agora.",
            "O extrato merece uma segunda olhada.",
            "A prioridade mudou.",
            "Bora separar o urgente.",
            "O caixa está no modo recuperação.",
        ) to listOf(
            "Liste as contas essenciais e as datas primeiro.",
            "Confira qual entrada ainda falta cair.",
            "Veja o que dá para adiar antes de assumir outra parcela.",
            "Use o cenário simulado para comparar alternativas.",
            "Identifique compromissos que já estão pagos no extrato.",
            "Revise as despesas recorrentes com vencimento próximo.",
            "Priorize uma decisão que alivie o mês atual.",
            "O frete grátis fez barulho, mas o boleto chegou a pé.",
            "Uma compra adiada já muda a previsão.",
            "Comece pelos valores confirmados e atualize a projeção depois.",
        )
    }
    val lines = openings.flatMap { opening -> responses.map { response -> "$opening $response" } }
    return KyuPhrases(PhraseMode.SEQUENTIAL, lines)
}
