#!/bin/sh
# Roda uma unica vez, na primeira subida do volume do PostgreSQL.
# Cria um usuario e um schema por servico (documento: "um schema por servico").
#
# O nome do schema tem que ser o mesmo que o servico usa no application.yaml dele
# (spring.flyway.schemas / hibernate.default_schema). Confirmado ate agora:
#   usuario-service (Maria) -> usuario_service
# Os demais sao suposicao: troque no .env (DB_SCHEMA_*) assim que o dono confirmar.
set -e

criar() {
  usuario="$1"; senha="$2"; schema="$3"
  psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<SQL
CREATE USER "$usuario" WITH PASSWORD '$senha';
CREATE SCHEMA IF NOT EXISTS $schema AUTHORIZATION "$usuario";
SQL
}

criar "$DB_USER_GATEWAY"   "$DB_PASS_GATEWAY"   scmaf_gateway
criar "$DB_USER_AUDITORIA" "$DB_PASS_AUDITORIA" "${DB_SCHEMA_AUDITORIA:-scmaf_auditoria}"
criar "$DB_USER_USUARIO"   "$DB_PASS_USUARIO"   "${DB_SCHEMA_USUARIO:-usuario_service}"
criar "$DB_USER_FISCAL"    "$DB_PASS_FISCAL"    "${DB_SCHEMA_FISCAL:-scmaf_fiscal}"
criar "$DB_USER_UC"        "$DB_PASS_UC"        "${DB_SCHEMA_UC:-scmaf_uc}"

# Monolito: usa o schema public, como hoje
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<SQL
CREATE USER "$DB_USER_MONOLITO" WITH PASSWORD '$DB_PASS_MONOLITO';
GRANT ALL ON SCHEMA public TO "$DB_USER_MONOLITO";
SQL
