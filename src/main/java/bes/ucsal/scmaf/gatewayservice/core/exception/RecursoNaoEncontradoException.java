package bes.ucsal.scmaf.gatewayservice.core.exception;

/**
 * O recurso pedido nao existe. Vira HTTP 404.
 *
 * Lancada pelo BaseService quando buscarPorId nao acha nada, e por
 * qualquer servico que precise carregar uma entidade por identificador.
 */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }

    /**
     * Mensagem padronizada a partir do nome da entidade e do identificador.
     * Ex.: new RecursoNaoEncontradoException("Orgao ambiental gestor", 42)
     *      -> "Orgao ambiental gestor de identificador 42 nao foi encontrado."
     */
    public RecursoNaoEncontradoException(String entidade, Object identificador) {
        super("%s de identificador %s nao foi encontrado.".formatted(entidade, identificador));
    }
}