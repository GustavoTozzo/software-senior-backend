# MedSafe Senior (nome temporário) - Backend & Database API

API RESTful desenvolvida em **Java com Spring Boot** para gerenciar as regras de negócio, persistência de dados e segurança do aplicativo *MedSafe Senior*.

## Stack Tecnológica
* **Linguagem:** Java 17+
* **Framework:** Spring Boot 4 (Spring MVC, Spring Data JPA, Spring Security como *resource server* JWT, Bean Validation)
* **Banco de Dados:** PostgreSQL, com migrations versionadas pelo Flyway
* **Build:** Maven (wrapper `./mvnw`)
* **Testes:** JUnit 5 + MockMvc (H2 em memória), Mockito para os services e PostgreSQL embarcado para validar o schema real

## Arquitetura de Camadas
O projeto está organizado nos seguintes pacotes principais:
- `controller`: controladores REST que expõem os endpoints HTTP.
- `service`: regras de negócio (estoque, agenda do dia, dono dos dados).
- `repository`: interfaces Spring Data JPA.
- `model`: entidades JPA mapeadas para o PostgreSQL.
- `dto`: objetos de entrada/saída da API (nenhuma entidade é exposta diretamente).
- `security`: configuração do Spring Security, emissão do JWT e acesso ao usuário logado.
- `exception`: exceções de negócio e tratamento global de erros (`@RestControllerAdvice`).

## Modelagem do Banco de Dados (PostgreSQL)
1. **usuarios:** nome, telefone (login, único), idade, perfil (IDOSO/CUIDADOR) e hash BCrypt da senha.
2. **medicamentos:** vinculado ao usuário; nome comercial, código de barras (único por usuário), quantidade em estoque, frequência e horários programados (`HH:mm` separados por vírgula), os dados da retirada na Farmácia Popular (`farmacia_popular`, `ultima_retirada`, `intervalo_retirada_dias`) e o dia do cadastro (`criado_em`, usado pelo calendário).
3. **historico_ingestao:** uma linha por dose programada, com status PENDENTE/TOMADO/PULADO (única por medicamento e horário).
4. **farmacias:** do usuário; telefone, link de WhatsApp para reposição de estoque e a marca de **preferida** (no máximo uma por usuário).
5. **contatos_emergencia:** familiares e cuidadores do usuário (nome, parentesco opcional e telefone).
6. **catalogo_medicamentos:** tabela de consulta, compartilhada por todos os usuários, com 657 códigos de barras da lista oficial da Farmácia Popular (Ministério da Saúde): nome, marca, apresentação, quantidade por caixa e indicação. O código é guardado como GTIN-14 (só dígitos, completado com zeros à esquerda), então o EAN-13 impresso na caixa e o GTIN-14 do mesmo produto acham a mesma linha.

As tabelas são criadas pelas migrations em `src/main/resources/db/migration`: V1 schema inicial, V2 autenticação, V3 restrições de unicidade, V4 farmácias por usuário e contatos de emergência, V5 retirada na Farmácia Popular, V6 e V7 catálogo de medicamentos com a lista oficial, V8 data de cadastro do medicamento e V9 marca e quantidade por caixa, pela lista de preços da CMED/Anvisa. O banco em si (`medsafe_db`) é criado uma única vez, manualmente (veja `database/schema.sql`).

## Autenticação (JWT)
* `POST /api/auth/register` e `POST /api/auth/login` (públicos) devolvem `{ token, expiraEmSegundos, usuario }`.
* Todos os outros endpoints exigem o header `Authorization: Bearer <token>`; sem ele a API responde `401`.
* O token é assinado com HS256; o `subject` é o id do usuário. Cada usuário só lê e altera os **próprios** dados (`403` caso contrário).
* Configuração: `JWT_SECRET` (obrigatória fora do perfil `dev`, mínimo de 32 caracteres) e `JWT_EXPIRATION` (padrão `7d`).

## Endpoints
| Recurso | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login` |
| Usuário | `GET /api/usuarios/me`, `GET/PUT/DELETE /api/usuarios/{id}` |
| Medicamentos | `POST/GET /api/medicamentos`, `GET/PUT/DELETE /api/medicamentos/{id}` (o `PUT` é a edição pelo app), `POST /api/medicamentos/{id}/retirada`, `GET /api/medicamentos/{id}/calendario?mes=AAAA-MM&agora=` |
| Histórico | `GET /api/historico-ingestao?de=&ate=&medicamentoId=`, `GET /api/historico-ingestao/agenda?data=`, `PATCH /api/historico-ingestao/{id}/status`, `POST/DELETE` |
| Farmácias | `POST/GET /api/farmacias`, `GET/PUT/DELETE /api/farmacias/{id}` (somente as do usuário logado) |
| Contatos de emergência | `POST/GET /api/contatos-emergencia`, `GET/PUT/DELETE /api/contatos-emergencia/{id}` |
| Catálogo | `GET /api/catalogo-medicamentos/{codigoBarras}` (nome, marca, apresentação, quantidade por caixa e indicação; `404` se o código não estiver na lista; `422` para código com menos de 8 ou mais de 14 dígitos) |

Regras principais: marcar uma dose como TOMADO dá baixa de 1 unidade no estoque (uma vez por dose); `GET .../agenda` gera as doses PENDENTES do dia a partir dos horários de cada medicamento, sem duplicar; **estoque preditivo:** `diasRestantes` = quantidade ÷ doses por dia (arredondado para baixo) e `estoqueBaixo` indica 5 dias ou menos (sem horários válidos, 5 unidades ou menos). A primeira farmácia do usuário já nasce preferida; marcar outra (`preferida: true`) tira a marca da anterior, e excluir a preferida promove a mais antiga que sobrar. Telefones de farmácias e contatos são guardados só com dígitos (com DDD). Erros seguem o formato `{ status, error, message, fieldErrors }`.

**Calendário de adesão** (`GET /api/medicamentos/{id}/calendario?mes=AAAA-MM&agora=<data e hora do aparelho>`): devolve, para os dias do mês que já têm situação, `{ data, previstas, tomadas, situacao }`, com `situacao` igual a `COMPLETO` (tomou todas as doses), `PARCIAL` ou `NAO_TOMADO`. A hora de referência (`agora`) vem do aparelho, para o fuso horário do usuário valer no lugar do relógio do servidor. A contagem vai do dia do cadastro do medicamento (`criado_em`) até hoje, e as regras são:
* Dia sem nenhum registro conta como não tomado: cada horário do medicamento era uma dose prevista e nenhuma foi registrada.
* Dose pulada ou ainda pendente conta como não tomada; dose pendente de um horário que foi removido do medicamento não conta.
* Hoje só entram as doses cujo horário já passou (ou que já foram tomadas), e o dia só ganha cor quando está completo, pois enquanto falta tomar ele ainda está em andamento. O dia do cadastro funciona do mesmo jeito, porque as doses de antes do cadastro não contam.
* Mês fora do formato `AAAA-MM` devolve `422`, e o medicamento de outro usuário devolve `403`.

**Catálogo** (`GET /api/catalogo-medicamentos/{codigoBarras}`): aceita EAN-8, UPC-A, EAN-13 ou GTIN-14, guarda só os dígitos e completa com zeros à esquerda até 14 posições antes de procurar. Os 657 códigos da migration V7 vêm da lista "Medicamentos - EAN Outubro - 2026" da Farmácia Popular (Ministério da Saúde), e a V9 completa marca, apresentação e quantidade por caixa cruzando o código com a lista de preços da CMED/Anvisa de 09/12/2026. Remédios injetáveis e sprays ficam sem quantidade de comprimidos.

**Retirada na Farmácia Popular** (`POST /api/medicamentos/{id}/retirada`): registra a data da última retirada, o que recalcula a próxima liberação (última retirada + prazo de 30, 60 ou 90 dias), e, se informadas, soma as unidades recebidas ao estoque.

## Como rodar
**Sem instalar PostgreSQL** (banco embarcado, dados somem ao encerrar):
```bash
./mvnw spring-boot:test-run -Dspring-boot.run.main-class=com.medsafe.ExecutarComPostgresEmbarcado
```
**Com um PostgreSQL local:** crie o banco `medsafe_db` e rode `./mvnw spring-boot:run` (perfil `dev`; ajuste `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` se preciso). O Flyway cria as tabelas na primeira execução.

A API sobe em `http://localhost:8080`. O emulador do Android Studio enxerga a máquina em `http://10.0.2.2:8080`.

## Testes
```bash
./mvnw test
```
São 139 testes: 79 de integração (MockMvc com H2, mais o schema e o perfil de produção em PostgreSQL embarcado) e 60 unitários de service com Mockito. Cobrem cadastro/login, isolamento entre usuários, CRUDs, estoque preditivo, farmácias preferidas, contatos, agenda do dia, filtros do histórico, calendário de adesão, catálogo de medicamentos e retirada na Farmácia Popular. Um teste sobe um PostgreSQL embarcado, aplica as migrations, deixa o Hibernate validar o schema contra as entidades (`ddl-auto=validate`) e exercita o índice único da farmácia preferida, que o H2 não cria.

## Deploy (Render)
O repositório já traz o necessário para publicar a API com PostgreSQL gerenciado: `Dockerfile`, perfil `prod` (`application-prod.properties`) e o blueprint `render.yaml`.

1. No painel do Render: **New > Blueprint**, clique em **Connect** neste repositório, confira a lista de mudanças e clique em **Deploy Blueprint**. Ele cria o serviço `medsafe-api` e o banco `medsafe-db` já ligados (a `DATABASE_URL` entra como variável) e gera o `JWT_SECRET`.
2. Aguarde o primeiro build. As migrations do Flyway criam as tabelas na primeira inicialização.
3. Use a URL pública no app: `./gradlew installDebug -PapiBaseUrl=https://<seu-servico>.onrender.com/` (HTTPS é obrigatório fora do build de debug).

Variáveis do perfil `prod`: `DATABASE_URL` (formato `postgres://usuario:senha@host:porta/banco`, com prioridade) ou `DB_URL` (ou `DB_HOST` + `DB_PORT` + `DB_NAME`) com `DB_USERNAME` e `DB_PASSWORD`; `JWT_SECRET` (mínimo de 32 caracteres) e, opcionalmente, `JWT_EXPIRATION` (padrão `7d`). A porta vem de `PORT` (no Render, 10000).

Observações do plano gratuito: o serviço (0,1 CPU e 512 MB) "dorme" após 15 minutos sem requisições (a primeira chamada depois disso leva cerca de um minuto) e o banco gratuito, de 1 GB, **expira 30 dias após a criação** (14 dias de carência antes de ser apagado); limites atuais em https://render.com/docs/free. Um teste automatizado (`PerfilProducaoTest`) sobe a aplicação com o perfil `prod` e essas variáveis contra um PostgreSQL embarcado.
