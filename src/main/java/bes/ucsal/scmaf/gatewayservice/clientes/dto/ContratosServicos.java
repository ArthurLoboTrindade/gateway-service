package bes.ucsal.scmaf.gatewayservice.clientes.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ContratosServicos {

    private ContratosServicos() {
    }

    public record TokenRequest(Long usuarioId, String login, String nome, Boolean ativo,
                               Set<String> perfis, Boolean fiscalAtivo, Long ucId) {
    }

    public record TokenResponse(String token, String tipo, Instant expiraEm, UsuarioLogado usuario) {
        @Override
        public String toString() {
            return "TokenResponse[token=***, usuario=" + usuario + "]";
        }
    }

    public record UsuarioLogado(Long id, String login, String nome, Set<String> perfis) {
    }

    public record CredenciaisRequest(String login, String senha) {
        @Override
        public String toString() {
            return "CredenciaisRequest[login=" + login + ", senha=***]";
        }
    }

    public record CredencialResponse(Long id, String login, String nome, Set<String> perfis, Boolean ativo) {
    }

    public record NovoUsuarioRequest(String nome, String login, String telefone, String senhaInicial,
                                     Set<String> perfis) {
        @Override
        public String toString() {
            return "NovoUsuarioRequest[login=" + login + ", senhaInicial=***]";
        }
    }

    public record AtualizarUsuarioRequest(String nome, String telefone) {
    }

    public record UsuarioServicoResponse(Long id, String login, String nome, String telefone,
                                         Set<String> perfis, Boolean ativo) {
    }

    public record FiscalServicoRequest(Long usuarioId, String matricula, Long unidadeConservacaoId) {
    }

    public record FiscalServicoResponse(Long id, String matricula, Long usuarioId, Long unidadeConservacaoId,
                                        LocalDateTime dataCadastro, String status, Boolean ativo) {
        public boolean estaAtivo() {
            return ativo != null ? ativo : "ATIVO".equalsIgnoreCase(status);
        }

        public String statusEfetivo() {
            if (status != null) return status;
            return ativo == null ? null : (ativo ? "ATIVO" : "INATIVO");
        }
    }

    public record UnidadeConservacaoResumo(Long id, String sigla, String nome, String status) {
        public boolean ativa() {
            return "ATIVO".equalsIgnoreCase(status);
        }
    }

    public record Pagina<T>(List<T> conteudo, int pagina, int tamanho, long totalElementos, int totalPaginas) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RegistroAuditoria(String acao, String entidade, String entidadeId,
                                    Map<String, Object> valorAnterior, Map<String, Object> valorNovo,
                                    Long usuarioId, String ip) {
    }
}
