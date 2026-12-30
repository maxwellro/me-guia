package br.com.meguia.voz

import java.text.Normalizer

/** O que a pessoa pode pedir falando. */
enum class Comando {
    FOTO,
    GRAVAR,

    /** "Pode começar", "inicia": vale para o modo que estiver escolhido. */
    COMECAR,
    LIGAR_FLASH,
    DESLIGAR_FLASH,
    SUGESTAO,

    /** Ouvir a versao instalada e procurar atualizacao. */
    VERSAO,

    /** Abrir a tela da doacao, com a chave Pix. */
    DOACAO,

    /** Jeito de usar: celular na mao (ou no pau de selfie) ou no tripe. Tambem respondem a pergunta da abertura. */
    SELFIE,
    TRIPE,

    /** Fotografar ja escolhendo quanto da pessoa aparece. */
    FOTO_ROSTO,
    FOTO_CORPO,
    FOTO_MEIO,

    /** Respostas a uma pergunta do programa. */
    SIM,
    NAO;

    companion object {
        private const val GRAVE = "(gravar|grava|grave|filmar|filma|filme)"
        private const val INICIE = "(comeca|comecar|comece|inicia|iniciar|inicie|liga|ligar|ligue)"
        private const val TIRE = "(tira|tirar|tire|bate|bater|bata|faz|fazer|faca)"
        private const val ARTIGO = "((a|o|um|uma|meu|minha|outro|outra) )?"

        // O reconhecimento em portugues as vezes escreve flash de outro jeito.
        private const val FLASH = "(flash|flesh|fleche|flache|lanterna|luz)"

        /** Frases que valem mesmo no meio de uma conversa. */
        private val frases = listOf(
            DOACAO to Regex("""\b((quero|queria|como|posso|vou) (doar|ajudar|contribuir)|(fazer|faz) (uma )?doacao|chave pix)\b"""),
            SELFIE to Regex("""\b(modo|usar|uso) (de |do |no |na |o |a )?(selfie|mao)\b"""),
            TRIPE to Regex("""\b(modo|usar|uso) (de |do |no |o )?tripe\b"""),
            FOTO_ROSTO to Regex("""\b(foto|fotografia|selfie|enquadramento) (so )?(de|do) (meu )?rosto\b"""),
            FOTO_CORPO to Regex("""\b(foto|fotografia|enquadramento) (de|do) (meu )?corpo (inteiro|todo)\b"""),
            FOTO_MEIO to Regex("""\b(foto|fotografia|enquadramento) (de|do) (meio corpo|busto)\b"""),
            SUGESTAO to Regex("""\b(caixa|caixinha) de sugest(ao|oes)\b"""),
            VERSAO to Regex(
                """\b((procura|procurar|procure|busca|buscar|busque|verifica|verificar|verifique) (a |por )?atualizac(ao|oes)""" +
                    """|qual (e )?(a )?versao|(atualiza|atualizar|atualize) (o )?(aplicativo|programa|me guia))\b"""
            ),
            LIGAR_FLASH to Regex("""\b(liga|ligar|ligue|acende|acender|acenda) $ARTIGO$FLASH\b"""),
            DESLIGAR_FLASH to Regex("""\b(desliga|desligar|desligue|apaga|apagar|apague|tira|tirar|tire) $ARTIGO$FLASH\b"""),
            FOTO to Regex("""\b($TIRE $ARTIGO(foto|fotografia|selfie)|(pode|vamos|quero) fotografar)\b"""),
            GRAVAR to Regex(
                """\b((pode|vamos|quero|bora) $GRAVE|$GRAVE $ARTIGO(video|gravacao)""" +
                    """|$INICIE $ARTIGO(gravar|gravacao|filmar|filmagem|video))\b"""
            ),
            COMECAR to Regex("""\b(pode|vamos|bora) $INICIE\b"""),
        )

        /** Palavras soltas: so valem se a pessoa disse isso e mais nada. */
        private val soltas = listOf(
            DOACAO to Regex("doar|doacao|doacoes"),
            TRIPE to Regex("tripe"),
            SUGESTAO to Regex("sugest(ao|oes)|(dar|mandar|enviar) (uma )?sugestao"),
            VERSAO to Regex("atualizar|atualizacao|versao"),
            LIGAR_FLASH to Regex("flash"),
            FOTO to Regex("foto|fotografar|fotografa|fotografe|selfie"),
            GRAVAR to Regex("$GRAVE( agora)?|gravacao"),
            COMECAR to Regex("$INICIE( agora)?"),
        )

        private fun limpar(texto: String) = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

        private val perigosas =
            Regex("\\b(foto|fotos|fotograf\\w*|selfie|grav\\w*|film\\w*|video|videos|flash|luz|sugest\\w*|comec\\w*|inici\\w*|lig\\w*|atualiz\\w*|versao|versoes|tripe|enquadr\\w*|doar|doac\\w*|pix)\\b")

        /**
         * A frase tem uma palavra que, ouvida pela metade, viraria comando? "Foto salva"
         * cortado vira "foto". Enquanto o programa diz isso, o ouvido fica fechado.
         */
        fun podeConfundir(frase: String) = perigosas.containsMatchIn(limpar(frase))

        /**
         * O comando ouvido e so o leitor de tela dizendo o que esta na tela?
         * [lido] e o texto do ultimo item em que ele parou, ou nulo se nao se sabe.
         */
        fun eco(comando: Comando, lido: String?, passouMs: Long): Boolean = when {
            passouMs > ECO_MS -> false
            lido == null -> true
            else -> achar(lido) == comando || resposta(lido) == comando || uso(lido) == comando || (comando != SIM && comando != NAO && podeConfundir(lido))
        }

        private const val ECO_MS = 6000L

        /** Resposta a "selfie ou tripe?". Se a pessoa disse as duas coisas, nao da para saber. */
        fun uso(texto: String): Comando? {
            val limpo = limpar(texto)
            val selfie = Regex("\\b(selfie|selfi|self|mao|braco)\\b").containsMatchIn(limpo)
            val tripe = Regex("\\b(tripe|tripes|tri pe|suporte|apoiado)\\b").containsMatchIn(limpo)
            return if (selfie == tripe) null else if (selfie) SELFIE else TRIPE
        }

        /** Entende sim ou nao. "Nao quero" tem que ganhar de "quero". */
        fun resposta(texto: String): Comando? {
            val limpo = limpar(texto)
            return when {
                Regex("\\b(nao|nenhuma|sem trilha|cancela|cancelar|desliga|desligar|apaga|apagar)\\b").containsMatchIn(limpo) -> NAO
                Regex("\\b(sim|quero|claro|pode|liga|ligar|ligue|acende|acender|coloca|colocar|coloque|bota|aceito|com certeza|atualiza|atualizar|atualize|guarda|guardar|guarde|salva|salvar|salve)\\b").containsMatchIn(limpo) -> SIM
                else -> null
            }
        }

        /**
         * Procura um comando no que foi dito, sem ligar para acento nem maiuscula.
         * [terminou] e falso enquanto a pessoa ainda esta falando.
         */
        fun achar(texto: String, terminou: Boolean = true): Comando? {
            val limpo = limpar(texto)
            // "Ainda não pode gravar" nao e um pedido.
            if (Regex("\\bnao\\b").containsMatchIn(limpo)) return null
            return frases.firstOrNull { it.second.containsMatchIn(limpo) }?.first
                ?: if (terminou) soltas.firstOrNull { it.second.matches(limpo) }?.first else null
        }
    }
}
