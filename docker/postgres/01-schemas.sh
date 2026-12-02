#!/bin/sh
# Roda uma unica vez, na primeira subida do volume do PostgreSQL.
# Cria um usuario e um schema por servico (documento: "um schema por servico").
# A CONFIRMAR com cada dono: o nome do schema que o servico usa no application.yaml.
set -e

criar() {
  usuario="$1"; senha="$2"
  psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<SQL
CREATE USER $usuario WITH PASSWORD '$senha';
CREATE SCHEMA $usuario AUTHORIZATION $usuario;
SQL
}

criar scmaf_gateway   "$DB_PASS_GATEWAY"
criar scmaf_auditoria "$DB_PASS_AUDITORIA"
criar scmaf_usuario   "$DB_PASS_USUARIO"
criar scmaf_fiscal    "$DB_PASS_FISCAL"
criar scmaf_uc        "$DB_PASS_UC"

# Monolito: usa o schema public, como hoje
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<SQL
CREATE USER $DB_USER_MONOLITO WITH PASSWORD '$DB_PASS_MONOLITO';
GRANT ALL ON SCHEMA public TO $DB_USER_MONOLITO;
SQL
