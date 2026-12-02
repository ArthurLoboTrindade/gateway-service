package bes.ucsal.scmaf.gatewayservice.core.exception;

import bes.ucsal.scmaf.gatewayservice.core.web.dto.ErroResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    // ------------------------------------------------------------ 422

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<ErroResponse> tratarRegraNegocio(RegraNegocioException ex,
                                                           HttpServletRequest requisicao) {
        log.warn("Regra de negocio violada em {} {}: {}",
                requisicao.getMethod(), requisicao.getRequestURI(), ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(ErroResponse.comCodigo(
                        HttpStatus.UNPROCESSABLE_CONTENT.value(),
                        "Regra de negocio",
                        ex.getMessage(),
                        requisicao.getRequestURI(),
                        ex.getCodigo()));
    }

    // ------------------------------------------------------------ 404

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> tratarNaoEncontrado(RecursoNaoEncontradoException ex,
                                                            HttpServletRequest requisicao) {
        log.warn("Recurso nao encontrado em {} {}: {}",
                requisicao.getMethod(), requisicao.getRequestURI(), ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ErroResponse.de(
                        HttpStatus.NOT_FOUND.value(),
                        "Nao encontrado",
                        ex.getMessage(),
                        requisicao.getRequestURI()));
    }

    /**
     * Caminho que nao existe na API (ex.: /api/qualquer-coisa).
     *
     * A partir do Spring 6.1 isto lanca NoResourceFoundException. Sem este
     * handler, a excecao cairia no tratamento generico e viraria 500.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErroResponse> tratarRotaInexistente(NoResourceFoundException ex,
                                                              HttpServletRequest requisicao) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ErroResponse.de(
                        HttpStatus.NOT_FOUND.value(),
                        "Nao encontrado",
                        "O recurso solicitado nao existe.",
                        requisicao.getRequestURI()));
    }

    // ------------------------------------------------------------ 405

    /** Metodo HTTP nao aceito no caminho (ex.: DELETE onde so existe GET). */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErroResponse> tratarMetodoNaoSuportado(HttpRequestMethodNotSupportedException ex,
                                                                 HttpServletRequest requisicao) {
        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ErroResponse.de(
                        HttpStatus.METHOD_NOT_ALLOWED.value(),
                        "Metodo nao permitido",
                        "O metodo %s nao e aceito neste caminho.".formatted(ex.getMethod()),
                        requisicao.getRequestURI()));
    }

    // ------------------------------------------------------------ 400

    /** Falha de Bean Validation no corpo da requisicao (@Valid em DTO). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResponse> tratarValidacao(MethodArgumentNotValidException ex,
                                                        HttpServletRequest requisicao) {
        List<ErroResponse.CampoInvalido> campos = ex.getBindingResult().getFieldErrors().stream()
                .map(erro -> new ErroResponse.CampoInvalido(erro.getField(), erro.getDefaultMessage()))
                .toList();

        log.warn("Validacao falhou em {} {}: {} campo(s)",
                requisicao.getMethod(), requisicao.getRequestURI(), campos.size());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ErroResponse.comCampos(
                        HttpStatus.BAD_REQUEST.value(),
                        "Requisicao invalida",
                        "Um ou mais campos estao invalidos.",
                        requisicao.getRequestURI(),
                        campos));
    }

    /** Falha de Bean Validation em parametro de metodo (@Validated no servico). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErroResponse> tratarRestricao(ConstraintViolationException ex,
                                                        HttpServletRequest requisicao) {
        List<ErroResponse.CampoInvalido> campos = ex.getConstraintViolations().stream()
                .map(violacao -> new ErroResponse.CampoInvalido(
                        violacao.getPropertyPath().toString(),
                        violacao.getMessage()))
                .toList();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ErroResponse.comCampos(
                        HttpStatus.BAD_REQUEST.value(),
                        "Requisicao invalida",
                        "Um ou mais campos estao invalidos.",
                        requisicao.getRequestURI(),
                        campos));
    }

    /** JSON malformado ou tipo incompativel no corpo. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResponse> tratarCorpoIlegivel(HttpMessageNotReadableException ex,
                                                            HttpServletRequest requisicao) {
        log.warn("Corpo ilegivel em {} {}", requisicao.getMethod(), requisicao.getRequestURI());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ErroResponse.de(
                        HttpStatus.BAD_REQUEST.value(),
                        "Requisicao invalida",
                        "O corpo da requisicao esta malformado ou tem tipo incompativel.",
                        requisicao.getRequestURI()));
    }

    /** Parametro de rota ou de consulta com tipo errado (ex.: /api/oags/abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErroResponse> tratarTipoDeParametro(MethodArgumentTypeMismatchException ex,
                                                              HttpServletRequest requisicao) {
        String mensagem = "O parametro '%s' recebeu um valor de tipo invalido.".formatted(ex.getName());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ErroResponse.de(
                        HttpStatus.BAD_REQUEST.value(),
                        "Requisicao invalida",
                        mensagem,
                        requisicao.getRequestURI()));
    }

    // ------------------------------------------------------------ 401 e 403

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErroResponse> tratarNaoAutenticado(AuthenticationException ex,
                                                             HttpServletRequest requisicao) {
        log.warn("Acesso nao autenticado em {} {}",
                requisicao.getMethod(), requisicao.getRequestURI());

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ErroResponse.de(
                        HttpStatus.UNAUTHORIZED.value(),
                        "Nao autenticado",
                        "E necessario estar autenticado para acessar este recurso.",
                        requisicao.getRequestURI()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErroResponse> tratarAcessoNegado(AccessDeniedException ex,
                                                           HttpServletRequest requisicao) {
        log.warn("Acesso negado em {} {}", requisicao.getMethod(), requisicao.getRequestURI());

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ErroResponse.de(
                        HttpStatus.FORBIDDEN.value(),
                        "Acesso negado",
                        "Seu perfil nao permite esta operacao.",
                        requisicao.getRequestURI()));
    }

    @ExceptionHandler(org.springframework.security.web.csrf.CsrfException.class)
    public ResponseEntity<ErroResponse> tratarCsrf(org.springframework.security.web.csrf.CsrfException ex,
                                                   HttpServletRequest requisicao) {
        log.warn("CSRF recusado em {} {}", requisicao.getMethod(), requisicao.getRequestURI());

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ErroResponse.de(
                        HttpStatus.FORBIDDEN.value(),
                        "Acesso negado",
                        "Token de seguranca ausente ou invalido. Recarregue a pagina.",
                        requisicao.getRequestURI()));
    }

    @ExceptionHandler(CredenciaisRecusadasException.class)
    public ResponseEntity<ErroResponse> tratarCredenciaisRecusadas(Exception ex,
                                                                   HttpServletRequest requisicao) {
        log.warn("Token recusado em {} {} {}", requisicao.getMethod(), requisicao.getRequestURI(), ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ErroResponse.de(
                        HttpStatus.UNAUTHORIZED.value(),
                        "Nao autenticado",
                        "Login ou senha invalidos.",
                        requisicao.getRequestURI()));

    }

    // ------------------------------------------------------------ 409

    /**
     * Violacao de restricao do banco. Traduz o nome da constraint em uma
     * mensagem util sem expor SQL ao cliente — o detalhe tecnico vai so
     * para o log.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErroResponse> tratarIntegridade(DataIntegrityViolationException ex,
                                                          HttpServletRequest requisicao) {
        String detalhe = ex.getMostSpecificCause().getMessage();
        log.warn("Violacao de integridade em {} {}: {}",
                requisicao.getMethod(), requisicao.getRequestURI(), detalhe);

        String mensagem = traduzirViolacao(detalhe);

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ErroResponse.de(
                        HttpStatus.CONFLICT.value(),
                        "Conflito",
                        mensagem,
                        requisicao.getRequestURI()));
    }

    private String traduzirViolacao(String detalhe) {
        if (detalhe == null) {
            return "A operacao conflita com dados ja existentes.";
        }
        String texto = detalhe.toLowerCase();
        if (texto.contains("uk_") || texto.contains("unique")) {
            return "Ja existe um registro com esse valor.";
        }
        if (texto.contains("fk_") || texto.contains("foreign key")) {
            return "Existe vinculo com outro registro, por isso a operacao foi recusada.";
        }
        if (texto.contains("ck_") || texto.contains("check")) {
            return "Um dos valores informados nao e aceito para este campo.";
        }
        return "A operacao conflita com dados ja existentes.";
    }

    // ------------------------------------------------------------ 500

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<String> repassarErroDoServico(RestClientResponseException ex,
                                                        HttpServletRequest requisicao) {
        log.warn("Servico respondeu {} em {} {}", ex.getStatusCode().value(),
                requisicao.getMethod(), requisicao.getRequestURI());
        return ResponseEntity
                .status(ex.getStatusCode())
                .contentType(MediaType.APPLICATION_JSON)
                .body(ex.getResponseBodyAsString());
    }

    /** O servico esta fora do ar ou nao respondeu. */
    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<ErroResponse> tratarServicoIndisponivel(ResourceAccessException ex,
                                                                  HttpServletRequest requisicao) {
        log.error("Servico indisponivel em {} {}: {}", requisicao.getMethod(),
                requisicao.getRequestURI(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ErroResponse.de(
                        HttpStatus.SERVICE_UNAVAILABLE.value(),
                        "Servico indisponivel",
                        "Um servico necessario esta indisponivel. Tente novamente em instantes.",
                        requisicao.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResponse> tratarNaoPrevisto(Exception ex,
                                                          HttpServletRequest requisicao) {

        if (ex instanceof org.springframework.web.ErrorResponse erroSpring
                && !erroSpring.getStatusCode().is5xxServerError()) {
            int status = erroSpring.getStatusCode().value();
            log.warn("Requisicao recusada em {} {}: {} {}",
                    requisicao.getMethod(), requisicao.getRequestURI(), status, ex.getMessage());
            String erro = HttpStatus.resolve(status) != null
                    ? HttpStatus.resolve(status).getReasonPhrase()
                    : "Requisicao recusada";
            return ResponseEntity
                    .status(status)
                    .body(ErroResponse.de(
                            status,
                            erro,
                            "A requisicao nao pode ser atendida.",
                            requisicao.getRequestURI()));
        }

        log.error("Erro nao tratado em {} {}",
                requisicao.getMethod(), requisicao.getRequestURI(), ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErroResponse.de(
                        HttpStatus.INTERNAL_SERVER_ERROR.value(),
                        "Erro interno",
                        "Ocorreu um erro inesperado. Procure o administrador do sistema.",
                        requisicao.getRequestURI()));
    }
}