package bes.ucsal.scmaf.gatewayservice.auth.service;

import bes.ucsal.scmaf.gatewayservice.auth.dto.LoginRequest;
import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.AuthClient;
import bes.ucsal.scmaf.gatewayservice.clientes.FiscalClient;
import bes.ucsal.scmaf.gatewayservice.clientes.UsuarioClient;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.CredencialResponse;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.FiscalServicoResponse;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.TokenRequest;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.TokenResponse;
import bes.ucsal.scmaf.gatewayservice.core.exception.CredenciaisRecusadasException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Optional;

/**
 * Fluxo da orquestração do Login:
 * 1. usuario-service confere login e senha;
 * 2. fiscal-service diz se e fiscal, se esta ativo e a UC;
 * 3. auth-service emite o JWT (e recusa conta inativa);
 * 4. auditoria registra LOGIN ou LOGIN_FALHA.
 * O cookie e gravado pelo controller.
 */
@Service
public class LoginService {

    private static final Logger log = LoggerFactory.getLogger(LoginService.class);

    private final UsuarioClient usuarios;
    private final FiscalClient fiscais;
    private final AuthClient auth;
    private final AuditoriaClient auditoria;

    public LoginService(UsuarioClient usuarios, FiscalClient fiscais, AuthClient auth, AuditoriaClient auditoria) {
        this.usuarios = usuarios;
        this.fiscais = fiscais;
        this.auth = auth;
        this.auditoria = auditoria;
    }

    public TokenResponse autenticar(LoginRequest dados) {
        String login = dados.login().trim();

        Optional<CredencialResponse> credencial = usuarios.verificarCredenciais(login, dados.senha());
        if (credencial.isEmpty()) {
            auditoria.registrarLogin(false, login, null);
            throw new CredenciaisRecusadasException("Login ou senha errados: " + login);
        }
        CredencialResponse usuario = credencial.get();

        Optional<FiscalServicoResponse> fiscal = fiscais.porUsuario(usuario.id());
        Boolean fiscalAtivo = fiscal.map(FiscalServicoResponse::estaAtivo).orElse(null);
        Long ucId = fiscal.map(FiscalServicoResponse::unidadeConservacaoId).orElse(null);

        try {
            TokenResponse token = auth.emitir(new TokenRequest(
                    usuario.id(), usuario.login(), usuario.nome(), usuario.ativo(),
                    usuario.perfis(), fiscalAtivo, ucId));
            auditoria.registrarLogin(true, login, usuario.id());
            log.info("Login de '{}'", login);
            return token;
        } catch (HttpClientErrorException.Unauthorized e) {
            auditoria.registrarLogin(false, login, usuario.id());
            throw new CredenciaisRecusadasException("Conta inativa: " + login);
        }
    }
}
