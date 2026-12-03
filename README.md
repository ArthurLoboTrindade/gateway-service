# SCMAF – gateway-service

Porta de entrada do SCMAF depois da extração do monólito. O front fala **só** com a Gateway, que:

- **autentica:** login orquestrado (usuario-service → fiscal-service → auth-service). O JWT RS256 fica no cookie httpOnly `SCMAF_TOKEN` e é validado pelo JWKS do auth-service;
- **protege:** CSRF entre o front e a Gateway, perfis por rota (os mesmos do monólito), `/internal/**` nunca exposto;
- **roteia:** cada `/api/...` vai ao serviço dono, achado pelo Eureka, com os cabeçalhos de identidade (`X-Usuario-Id`, `X-Usuario-Login`, `X-Usuario-Perfis`, `X-UC-Id`) preenchidos pelo token;
- **orquestra o que cruza serviços:** sagas (cadastro de fiscal, aprovar uso, confirmar liberação, concluir instalação), vínculos na exclusão, regras de "ativo" entre cadastros e relatórios;
- **audita:** envia ao auditoria-service as escritas feitas pelas rotas.

Não há mais monólito: caminho sem rota responde **404**.

---

## 1. Pré-requisitos

| Ferramenta | Versão | Para quê |
|---|---|---|
| Docker + Docker Compose | Compose **2.17 ou mais novo** (`docker compose version`) | Subir tudo. O 2.17 é o mínimo por causa do `dockerfile_inline` usado no orgao-gestor-service e no manejo-service |
| Java | 21 | Só para rodar a Gateway fora do Docker ou rodar os testes |
| `openssl` | qualquer | Gerar o segredo do token interno |

## 2. Pastas

O `docker-compose.yml` monta cada serviço a partir da pasta irmã. Clone os repositórios lado a lado, com estes nomes:

```
scmaf-microservices/
├── gateway-service/              <- este repositório (o compose fica aqui)
├── discovery-service/
├── auth-service/
├── usuario-service/
├── auditoria-service/
├── fiscal-service/
├── unidade-conservacao-service/
├── orgao-gestor-service/
├── manejo-service/
├── ponto-service/
└── solicitacao-service/
```

O **front** está apontado para `../../scmaf/TEDUND1BESNOTT1GR6_FRONT`. Se o seu estiver em outro lugar, ajuste o `context` do serviço `front` no compose.
Se algum repositório tiver outro nome de pasta, ajuste o `context` do serviço correspondente.

## 3. Configurar o `.env`

```bash
cp .env.example .env
```

Preencha:

1. **Senhas do banco** (`DB_ADMIN_PASS` e todas as `DB_PASS_*`).
2. **Segredo do token interno**, usado entre a Gateway, o ponto-service e o solicitacao-service:
   ```bash
   openssl rand -base64 48
   ```
   Cole a saída em `SCMAF_JWT_SECRET=` (mínimo de 32 caracteres; o mesmo valor serve aos três).
3. **Flags** (o padrão do `.env.example` já é o recomendado):

| Variável | Efeito |
|---|---|
| `ROTA_<SERVICO>=true` | Liga as rotas daquele serviço. Com `false`, os caminhos dele respondem 404 |
| `AUDITORIA_HABILITADA` | `true` envia os registros ao auditoria-service. Com `false`, a Gateway só registra no log |
| `VINCULO_PONTO`, `VINCULO_MANEJO` | Excluir UC confere se há ponto e área de manejo na UC |

O `.env` **nunca** é versionado.

## 4. Subir

```bash
docker compose up -d --build
```

O primeiro build demora, porque cada serviço baixa as próprias dependências. Para acompanhar:

```bash
docker compose ps
docker compose logs -f gateway-service
```

### Conferir que está tudo de pé

```bash
# todos os serviços registrados no Eureka
docker compose exec gateway-service wget -qO- http://discovery-service:8761/eureka/apps | grep "<name>"

# saúde da Gateway
curl -s http://localhost:8080/actuator/health
```

Devem aparecer: AUTH-SERVICE, USUARIO-SERVICE, AUDITORIA-SERVICE, FISCAL-SERVICE, UNIDADE-CONSERVACAO-SERVICE, ORGAO-GESTOR-SERVICE, MANEJO-SERVICE, PONTO-SERVICE, SOLICITACAO-SERVICE e GATEWAY-SERVICE.
O painel do Eureka também fica em <http://localhost:8761>.

| Endereço | O quê |
|---|---|
| <http://localhost> | Front (`FRONT_PORT`) |
| <http://localhost:8080> | Gateway (`GATEWAY_PORT`), a única API publicada |
| <http://localhost:8761> | Painel do Eureka |

Os demais serviços e o banco **não** ficam acessíveis de fora: estão nas redes internas `interna` e `dados`.

### Primeiro acesso

O usuario-service cria um administrador inicial: **`admin@scmaf.local` / `Scmaf@2026`**. Troque a senha depois.

## 5. Banco de dados

Há um Postgres só (`scmaf-db`), com **um usuário e um schema por serviço**. Eles são criados pelo `docker/postgres/01-schemas.sh`, que **só roda com o volume vazio**, ou seja, na primeira subida.

Se acrescentar um serviço num volume que já existe, crie usuário e schema à mão:

```bash
docker exec -i scmaf-db psql -U scmaf_admin -d scmaf -v ON_ERROR_STOP=1 <<'SQL'
CREATE USER scmaf_exemplo WITH PASSWORD 'senha';
CREATE SCHEMA IF NOT EXISTS scmaf_exemplo AUTHORIZATION scmaf_exemplo;
SQL
```

Para recomeçar do zero (**apaga todos os dados**): `docker compose down -v` e depois `docker compose up -d --build`.

## 6. Atualizar um serviço

```bash
cd ../<servico> && git pull && cd ../gateway-service
docker compose up -d --build <servico>
```

Depois de mudar o `.env`, use `docker compose up -d <servico>`, e não `restart`, porque o `restart` não relê o `.env`.

## 7. Rodar só a Gateway (desenvolvimento)

O perfil `dev` (o padrão) usa H2 em memória, sem Postgres:

```bash
./mvnw spring-boot:run                     # precisa do Eureka em localhost:8761
EUREKA_ENABLED=false ./mvnw spring-boot:run  # sem Eureka: sobe, mas não alcança os serviços
```

Para os fluxos de ponto e solicitação, exporte `SCMAF_JWT_SECRET` antes.

## 8. Testes

| O quê | Como |
|---|---|
| Unitários e contexto | `./mvnw test` |
| Segurança (JWT, perfis, CSRF) | `./testes/testes-seguranca.sh` (precisa do auth-service e da Gateway) |
| Login orquestrado | `LOGIN=admin@scmaf.local SENHA=Scmaf@2026 ./testes/testes-login.sh` |
| Postman: geral | `postman/SCMAF-GATEWAY-SERVICE.postman_collection.json` |
| Postman: pontos e solicitações | `postman/SCMAF-GATEWAY-PONTO-SOLICITACAO.postman_collection.json` |
| Postman: órgão, UC, manejo e relatório hierárquico | `postman/SCMAF-GATEWAY-CADASTROS.postman_collection.json` |

No Postman, rode cada collection **inteira** pelo Runner: elas criam os próprios dados.

## 9. Problemas comuns

| Sintoma | Causa provável | O que fazer |
|---|---|---|
| Front mostra "serviço indisponível" (503) | O serviço dono da rota está fora do ar ou fora do Eureka | `docker compose ps`; ver `/eureka/apps` |
| 404 numa tela | `ROTA_*` daquele serviço em `false` | Ligar no `.env` e rodar `docker compose up -d gateway-service` |
| 500 em pontos ou solicitações | `SCMAF_JWT_SECRET` não chegou à Gateway | `docker compose exec gateway-service sh -c 'echo ${#SCMAF_JWT_SECRET}'` deve mostrar 32 ou mais |
| Login "inválido" com senha certa | Log da Gateway mostra `Conta inativa` → fiscal inativo ou não encontrado no fiscal-service | `docker compose logs gateway-service \| grep "Token recusado"` |
| Serviço reinicia em loop com `permission denied for database` | O schema não existe, e o usuário do serviço não pode criá-lo | Criar o schema à mão (seção 5) |
| Serviço sobe mas não aparece no Eureka | Falta a dependência `eureka-client` no serviço, ou `spring.application.name` | Ver os logs do serviço (`DiscoveryClient`) |
| 403 em POST, PUT, PATCH ou DELETE | Falta o cabeçalho `X-XSRF-TOKEN` | Chamar `GET /api/auth/csrf` antes e enviar o cookie `XSRF-TOKEN` no cabeçalho |

## 10. Onde está cada coisa no código

```
src/main/java/bes/ucsal/scmaf/gatewayservice/
├── auth/            login, me, logout, csrf
├── config/          segurança, identidade, token interno HS256, clientes HTTP
├── rotas/           rotas repassadas (RotasConfig) e auditoria das rotas
├── clientes/        clientes de cada serviço
├── orquestracao/
│   ├── fiscal/      saga do cadastro de fiscal
│   ├── exclusao/    exclusão de UC e órgão com checagem de vínculo
│   ├── cadastro/    área de manejo só em UC ativa; UC só em órgão ativo
│   ├── ponto/       pontos (sigla da UC, RN20, RN07, QA-13)
│   ├── solicitacao/ solicitações e sagas com o ponto-service
│   └── relatorio/   relatórios RF30, RF31, RF46, RF55
└── saga/            registro das sagas (tabela saga)
```

Regra que vale para tudo isso: **rota da Gateway tem precedência sobre controller.** Um caminho orquestrado precisa estar em `RotasConfig.orquestradas`, senão a rota repassada atende antes.
