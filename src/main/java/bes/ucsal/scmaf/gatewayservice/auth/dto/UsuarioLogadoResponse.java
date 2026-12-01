package bes.ucsal.scmaf.gatewayservice.auth.dto;

import java.util.Set;

public record UsuarioLogadoResponse(Long id, String login, String nome, Set<String> perfis) {

}
