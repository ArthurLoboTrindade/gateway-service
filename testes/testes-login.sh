#!/usr/bin/env bash
# Testes da etapa 3: login orquestrado (usuario-service + fiscal-service + auth-service).
#
# Pre-requisitos: Eureka, auth-service, usuario-service e fiscal-service no ar, e a Gateway.
# Use um usuario que exista no usuario-service:
#   LOGIN=admin@scmaf.br SENHA=suaSenha ./testes-login.sh
#   (opcional) LOGIN_FISCAL=fiscal@scmaf.br SENHA_FISCAL=... para conferir o ucId no token

GATEWAY="${GATEWAY:-http://localhost:8080}"
: "${LOGIN:admin@scmaf.local}"; : "${SENHA:Scmaf@2026}"

ok=0; falhas=0
JAR=$(mktemp); trap 'rm -f "$JAR"' EXIT

esperar() {   # $1 descricao, $2 esperado, $3 obtido
  if [ "$2" = "$3" ]; then ok=$((ok+1)); r=OK; else falhas=$((falhas+1)); r=FALHOU; fi
  printf '%-7s %-55s esperado=%-4s obtido=%s\n' "$r" "$1" "$2" "$3"
}

csrf() { grep XSRF-TOKEN "$JAR" | awk '{print $7}' | tail -n 1; }

login() {    # $1 login, $2 senha -> imprime o status
  curl -s -o /tmp/login-corpo.json -w '%{http_code}' -b "$JAR" -c "$JAR" \
    -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $(csrf)" \
    -d "{\"login\":\"$1\",\"senha\":\"$2\"}" "$GATEWAY/api/auth/login"
}

curl -s -o /dev/null -c "$JAR" "$GATEWAY/api/auth/csrf"

esperar "POST /api/auth/login com senha errada"   401 "$(login "$LOGIN" "senha-errada-123")"
esperar "POST /api/auth/login sem CSRF"           403 "$(curl -s -o /dev/null -w '%{http_code}' \
        -H 'Content-Type: application/json' -d '{"login":"x","senha":"y"}' "$GATEWAY/api/auth/login")"
esperar "POST /api/auth/login com senha certa"    200 "$(login "$LOGIN" "$SENHA")"
echo "          corpo: $(head -c 200 /tmp/login-corpo.json)"
grep -q SCMAF_TOKEN "$JAR" && esperar "cookie SCMAF_TOKEN gravado" sim sim || esperar "cookie SCMAF_TOKEN gravado" sim nao
esperar "GET /api/auth/me com o cookie do login"  200 "$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" "$GATEWAY/api/auth/me")"
esperar "POST /api/auth/logout"                   204 "$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -c "$JAR" \
        -X POST -H "X-XSRF-TOKEN: $(csrf)" "$GATEWAY/api/auth/logout")"
esperar "GET /api/auth/me depois do logout"       401 "$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" "$GATEWAY/api/auth/me")"

if [ -n "$LOGIN_FISCAL" ]; then
  esperar "POST /api/auth/login de fiscal"        200 "$(login "$LOGIN_FISCAL" "$SENHA_FISCAL")"
  TOKEN=$(grep SCMAF_TOKEN "$JAR" | awk '{print $7}' | tail -n 1)
  PAYLOAD=$(echo "$TOKEN" | cut -d. -f2 | tr '_-' '/+'); while [ $(( ${#PAYLOAD} % 4 )) -ne 0 ]; do PAYLOAD="$PAYLOAD="; done
  echo "          claims do token: $(echo "$PAYLOAD" | base64 -d 2>/dev/null)"
fi

echo; echo "Resultado: $ok OK, $falhas falha(s)."
[ "$falhas" -eq 0 ]
