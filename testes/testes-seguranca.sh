#!/usr/bin/env bash
# Testes da etapa 2 da Gateway: JWT em cookie, permissões por perfil e CSRF.
#
# Pré-requisitos:
#   - auth-service rodando (padrão: http://localhost:8081)
#   - gateway-service rodando (padrão: http://localhost:8082)
#   - GET /api/auth/me e GET /api/auth/csrf já implementados na Gateway
#     (o /me só lê o JWT; o /csrf só devolve 204 e grava o cookie XSRF-TOKEN).
#     Sem o /csrf na Gateway, a chamada vai para o fallback do monólito e falha.
#   - a Gateway conseguindo buscar o JWKS do auth-service (pelo Eureka ou por URL fixa)
#   - a rota de fallback do monólito apontando para um endereço sem nada:
#       MONOLITO_URL=http://localhost:9
#     Assim, uma requisição que a Gateway deixa passar volta 5xx (destino fora do ar)
#     e não um 401 do monólito, que se confundiria com um 401 da própria Gateway.
#
# Uso:  ./testes-seguranca.sh
#       AUTH=http://localhost:8081 GATEWAY=http://localhost:8082 ./testes-seguranca.sh

AUTH="${AUTH:-http://localhost:8081}"
GATEWAY="${GATEWAY:-http://localhost:8080}"
COOKIE="${COOKIE:-SCMAF_TOKEN}"

ok=0
falhas=0

# ---------- utilitários ----------

emitir_token() {   # $1 = corpo JSON do TokenRequest
  curl -s -X POST "$AUTH/auth/tokens" -H "Content-Type: application/json" -d "$1" \
    | grep -o '"token":"[^"]*"' | cut -d'"' -f4
}

pegar_csrf() {     # devolve o valor do cookie XSRF-TOKEN
  curl -s -D - -o /dev/null "$GATEWAY/api/auth/csrf" \
    | grep -i '^set-cookie: XSRF-TOKEN=' | sed -E 's/^[Ss]et-[Cc]ookie: XSRF-TOKEN=([^;]*).*/\1/' | tr -d '\r' \
    | grep -v '^$' | tail -n 1      # se vierem dois Set-Cookie, vale o último (como no navegador)
}

status() {         # $1 método, $2 caminho, $3 token (ou vazio), $4 "csrf" para mandar o CSRF
  local cookies="" cabecalho_csrf=()
  [ -n "$3" ] && cookies="$COOKIE=$3"
  if [ "$4" = "csrf" ]; then
    cookies="${cookies:+$cookies; }XSRF-TOKEN=$CSRF"
    cabecalho_csrf=(-H "X-XSRF-TOKEN: $CSRF")
  fi
  curl -s -D "$CORPO.h" -o "$CORPO" -w '%{http_code}' -X "$1" "$GATEWAY$2" \
    ${cookies:+-H "Cookie: $cookies"} "${cabecalho_csrf[@]}" \
    -H "Content-Type: application/json" ${5:+-d "$5"}
}

esperar() {        # $1 descrição, $2 esperado (número ou "passa"), $3 obtido
  local resultado="FALHOU"
  if [ "$2" = "passa" ]; then
    [ "$3" != "401" ] && [ "$3" != "403" ] && resultado="OK"
  else
    [ "$3" = "$2" ] && resultado="OK"
  fi
  if [ "$resultado" = "OK" ]; then ok=$((ok+1)); else falhas=$((falhas+1)); fi
  printf '%-7s %-62s esperado=%-6s obtido=%s\n' "$resultado" "$1" "$2" "$3"
  if [ "$resultado" = "FALHOU" ]; then
    grep -i '^www-authenticate:' "$CORPO.h" 2>/dev/null | sed 's/^/          /'
    printf '          corpo: %s\n' "$(head -c 300 "$CORPO" 2>/dev/null)"
  fi
}

CORPO=$(mktemp)
trap 'rm -f "$CORPO" "$CORPO.h"' EXIT

# ---------- tokens de teste ----------

ADMIN=$(emitir_token '{"usuarioId":1,"login":"admin@teste","nome":"Admin Teste","ativo":true,"perfis":["ADMINISTRADOR"]}')
COLAB=$(emitir_token '{"usuarioId":2,"login":"fiscal@teste","nome":"Fiscal Teste","ativo":true,"perfis":["COLABORADOR"],"fiscalAtivo":true,"ucId":3}')
USUARIO=$(emitir_token '{"usuarioId":3,"login":"usuario@teste","nome":"Usuario Teste","ativo":true,"perfis":["USUARIO"]}')
ADULTERADO="${ADMIN%?????}AAAAA"   # mesma estrutura, assinatura quebrada

if [ -z "$ADMIN" ] || [ -z "$COLAB" ] || [ -z "$USUARIO" ]; then
  echo "Não consegui emitir os tokens em $AUTH/auth/tokens. O auth-service está no ar?"
  exit 1
fi

QTD_COOKIES=$(curl -s -D - -o /dev/null "$GATEWAY/api/auth/csrf" | grep -ci '^set-cookie: XSRF-TOKEN=')
[ "$QTD_COOKIES" -gt 1 ] && echo "Aviso: /api/auth/csrf devolveu $QTD_COOKIES cabeçalhos Set-Cookie XSRF-TOKEN (o esperado é 1)."
CSRF=$(pegar_csrf)
[ -z "$CSRF" ] && echo "Aviso: a Gateway não devolveu o cookie XSRF-TOKEN em /api/auth/csrf."

echo "== Rotas públicas"
esperar "GET /actuator/health sem token"                 200 "$(status GET /actuator/health)"
esperar "GET /api/auth/csrf sem token"                   204 "$(status GET /api/auth/csrf)"

echo "== Autenticação (JWT no cookie)"
esperar "GET /api/auth/me sem token"                     401 "$(status GET /api/auth/me)"
esperar "GET /api/auth/me com token adulterado"          401 "$(status GET /api/auth/me "$ADULTERADO")"
esperar "GET /api/auth/me com token de ADMINISTRADOR"    200 "$(status GET /api/auth/me "$ADMIN")"
esperar "GET /api/auth/me com token de COLABORADOR"      200 "$(status GET /api/auth/me "$COLAB")"
esperar "GET /api/auth/me com token de USUARIO"          200 "$(status GET /api/auth/me "$USUARIO")"

echo "== Rotas de ADMINISTRADOR"
esperar "GET /api/usuarios com ADMINISTRADOR"            passa "$(status GET /api/usuarios "$ADMIN")"
esperar "GET /api/usuarios com COLABORADOR"              403 "$(status GET /api/usuarios "$COLAB")"
esperar "GET /api/usuarios com USUARIO"                  403 "$(status GET /api/usuarios "$USUARIO")"
esperar "GET /api/auditoria com COLABORADOR"             403 "$(status GET /api/auditoria "$COLAB")"
esperar "GET /api/relatorios/administrador/x com ADMIN"  passa "$(status GET /api/relatorios/administrador/x "$ADMIN")"

echo "== Pontos"
esperar "GET /api/pontos com USUARIO"                    passa "$(status GET /api/pontos "$USUARIO")"
esperar "GET /api/pontos com COLABORADOR"                passa "$(status GET /api/pontos "$COLAB")"
esperar "GET /api/pontos com ADMINISTRADOR"              403 "$(status GET /api/pontos "$ADMIN")"
esperar "POST /api/pontos com USUARIO (com CSRF)"        403 "$(status POST /api/pontos "$USUARIO" csrf '{}')"
esperar "POST /api/pontos com COLABORADOR (com CSRF)"    passa "$(status POST /api/pontos "$COLAB" csrf '{}')"

echo "== Solicitações e relatórios por perfil"
esperar "GET /api/solicitacoes-uso com USUARIO"          passa "$(status GET /api/solicitacoes-uso "$USUARIO")"
esperar "GET /api/solicitacoes-uso com ADMINISTRADOR"    403 "$(status GET /api/solicitacoes-uso "$ADMIN")"
esperar "GET /api/relatorios/colaborador/x com USUARIO"  403 "$(status GET /api/relatorios/colaborador/x "$USUARIO")"
esperar "GET /api/relatorios/usuario/x com COLABORADOR"  403 "$(status GET /api/relatorios/usuario/x "$COLAB")"

echo "== CSRF"
esperar "POST /api/pontos com COLABORADOR sem CSRF"      403 "$(status POST /api/pontos "$COLAB" "" '{}')"

echo "== Rotas internas e desconhecidas"
esperar "GET /.well-known/jwks.json sem token"           401 "$(status GET /.well-known/jwks.json)"
esperar "GET /.well-known/jwks.json com token"           403 "$(status GET /.well-known/jwks.json "$ADMIN")"
esperar "GET /api/qualquer-coisa com token"              403 "$(status GET /api/qualquer-coisa "$ADMIN")"
esperar "GET /api/fiscais/por-usuario/1 com ADMIN"        403 "$(status GET /api/fiscais/por-usuario/1 "$ADMIN")"
esperar "GET /api/fiscais/existe?ucId=1 com ADMIN"        403 "$(status GET '/api/fiscais/existe?ucId=1' "$ADMIN")"
esperar "GET /api/unidades-conservacao/existe com ADMIN"  403 "$(status GET '/api/unidades-conservacao/existe?oagId=1' "$ADMIN")"
esperar "GET /internal/usuarios com ADMIN"                403 "$(status GET /internal/usuarios "$ADMIN")"

echo
echo "Resultado: $ok OK, $falhas falha(s)."
[ "$falhas" -eq 0 ]
