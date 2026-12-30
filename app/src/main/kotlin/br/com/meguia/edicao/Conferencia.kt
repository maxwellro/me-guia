package br.com.meguia.edicao

import kotlin.math.abs

/** Antes de apagar o video original, confere se o video pronto esta inteiro. Sem Android, para poder testar. */
object Conferencia {

    /**
     * [bytes] e [pendente] vem da galeria; [segundos] e o que o arquivo pronto tem de verdade,
     * [esperado] e o que a edicao disse que ele teria. Na duvida, a resposta e nao.
     */
    fun inteiro(bytes: Long, pendente: Boolean, segundos: Long, esperado: Long): Boolean =
        bytes > 0 && !pendente && segundos >= 0 && abs(segundos - esperado) <= 3 && segundos * 2 >= esperado

    /**
     * Quando a edicao foi so um corte no finalzinho, guardar os dois videos e gastar memoria a toa:
     * fica so o cortado, sem perguntar. Com trilha, ou com um corte grande, a pessoa decide.
     */
    fun soOFinal(cortouMs: Long, comTrilha: Boolean): Boolean = !comTrilha && cortouMs in 1..30_000

    /**
     * So apaga quando a pessoa disse nao com todas as letras. Silencio, botao de voltar
     * e resposta que nao chegou deixam o original guardado.
     */
    fun podeApagar(querGuardar: Boolean, respostaClara: Boolean, prontoInteiro: Boolean): Boolean =
        !querGuardar && respostaClara && prontoInteiro
}
