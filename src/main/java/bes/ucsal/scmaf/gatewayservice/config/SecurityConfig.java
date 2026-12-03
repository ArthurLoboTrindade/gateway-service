package bes.ucsal.scmaf.gatewayservice.config;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,
                                    @Value("${scmaf.cookie-token}") String cookieToken,
                                    @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver)
            throws Exception {
        http
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/api/auth/login")
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
                .oauth2ResourceServer(o -> o
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint((req, res, e) -> {
                            if (resolver.resolveException(req, res, null, e) == null) res.sendError(401);
                        }))
                .authorizeHttpRequests(auth -> auth.dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf", "/actuator/health").permitAll()
                        .requestMatchers("/internal/**",
                                "/api/fiscais/por-usuario/**", "/api/fiscais/existe",
                                "/api/unidades-conservacao/existe",
                                "/api/pontos/existe", "/api/areas-manejo/existe").denyAll()
                        .requestMatchers("/api/auth/**").authenticated()
                        .requestMatchers("/api/orgaos-gestores/**", "/api/unidades-conservacao/**",
                                "/api/areas-manejo/**", "/api/tipos-manejo/**", "/api/fiscais/**",
                                "/api/usuarios/**", "/api/auditoria/**", "/api/relatorios/administrador/**")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/api/pontos/**").hasAnyRole("COLABORADOR", "USUARIO")
                        .requestMatchers("/api/pontos/**", "/api/relatorios/colaborador/**").hasRole("COLABORADOR")
                        .requestMatchers(HttpMethod.GET, "/api/solicitacoes-uso/pendentes",
                                "/api/solicitacoes-instalacao/pendentes", "/api/solicitacoes-instalacao/aprovadas")
                        .hasRole("COLABORADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/solicitacoes-uso/*/aprovar",
                                "/api/solicitacoes-uso/*/reprovar", "/api/solicitacoes-instalacao/*/aprovar",
                                "/api/solicitacoes-instalacao/*/reprovar", "/api/solicitacoes-instalacao/*/concluir")
                        .hasRole("COLABORADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/solicitacoes-uso/*/confirmar-liberacao")
                        .hasRole("USUARIO")
                        .requestMatchers("/api/solicitacoes-instalacao", "/api/solicitacoes-instalacao/**")
                        .hasRole("USUARIO")
                        .requestMatchers("/api/solicitacoes-uso", "/api/solicitacoes-uso/**")
                        .hasAnyRole("COLABORADOR", "USUARIO")
                        .requestMatchers("/api/relatorios/usuario/**").hasRole("USUARIO")
                        .anyRequest().denyAll())
                .exceptionHandling(ex -> ex.accessDeniedHandler((req, res, e) -> {
                    if (resolver.resolveException(req, res, null, e) == null) res.sendError(403);
                }))
                .formLogin(f -> f.disable())
                .httpBasic(b -> b.disable())
                .logout(l -> l.disable());
        http.addFilterAfter(new TokenDoCookieFilter(cookieToken), CsrfFilter.class);
        http.addFilterAfter(new IdentidadeFilter(), BearerTokenAuthenticationFilter.class);
        return http.build();
    }
}
