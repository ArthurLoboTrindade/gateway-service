package bes.ucsal.scmaf.gatewayservice.core.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;


@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErroResponse(
        LocalDateTime timestamp,
        int status,
        String erro,
        String mensagem,
        String caminho,
        String codigo,
        List<CampoInvalido> campos) {

    public record CampoInvalido(String campo, String mensagem) {
    }

    public static ErroResponse de(int status, String erro, String mensagem, String caminho) {
        return new ErroResponse(LocalDateTime.now(), status, erro, mensagem, caminho, null, null);
    }

    public static ErroResponse comCodigo(int status, String erro, String mensagem,
                                         String caminho, String codigo) {
        return new ErroResponse(LocalDateTime.now(), status, erro, mensagem, caminho, codigo, null);
    }

    public static ErroResponse comCampos(int status, String erro, String mensagem,
                                         String caminho, List<CampoInvalido> campos) {
        return new ErroResponse(LocalDateTime.now(), status, erro, mensagem, caminho, null, campos);
    }
}