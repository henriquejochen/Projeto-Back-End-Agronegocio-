# Controle de Plantios

Backend para produtores e responsáveis pelo manejo cadastrarem talhões e culturas. O sistema controla a ocupação das áreas, a necessidade de irrigação e a previsão de colheita.

Projeto Final da disciplina de Backend (Engenharia de Software, SATC). **N3: API da Etapa 1 evoluída, com a carta-desafio C4 (Guardião).**

## Índice

- [Integrantes](#integrantes)
- [O problema](#o-problema)
- [Tecnologias](#tecnologias)
- [Arquitetura](#arquitetura)
- [Entidades](#entidades)
- [Rotas](#rotas)
- [Como executar](#como-executar)
- [Carta C4 — Guardião](#carta-c4--guardião-autenticação-jwt)
- [Limitações](#limitações)
- [Situação do projeto](#situação-do-projeto)
- [Documentação](#documentação)

## Integrantes

| Nome | GitHub | Responsabilidade |
|---|---|---|
| Kauã Ghizzo | [@KauaGhizzo](https://github.com/KauaGhizzo) | Preparação, Talhão e execução |
| Henrique Jochen | [@henriquejochen](https://github.com/henriquejochen) | Cultura e modelo de domínio |
| Thiago Devilla | [@thiagodevilla](https://github.com/thiagodevilla) | Plantio e regras de negócio |

Veja a [divisão detalhada](docs/divisao-da-equipe.md). As responsabilidades não comprovam autoria de commits ou integração no GitHub.

## O problema

**Tema sorteado:** Agronegócio.

O produtor rural precisa saber quanto de cada talhão está ocupado, quais culturas podem ser plantadas nele e quando a colheita é esperada. Sem esse controle, pode planejar plantios acima da área disponível ou cultivar uma cultura que exige irrigação em um talhão sem essa estrutura. A proposta registra áreas, culturas e plantios e libera a área quando a colheita é registrada. Talhão, Cultura e Plantio estão implementados, incluindo consultas, regras de cadastro e registro de colheita.

**Quem usa o sistema:**

| Quem | O que faz no sistema |
|---|---|
| Produtor ou responsável pelo manejo | Cadastra e consulta talhões, culturas e plantios; registra colheitas |

**Regras de negócio:** implementadas no PlantioService e verificadas por testes de integração com PostgreSQL. Validações de campos obrigatórios e números positivos nos DTOs não substituem essas regras.

| # | Regra | Onde está no código | Rota que usa |
|---|---|---|---|
| R1 | A soma das áreas dos plantios ativos, incluindo o novo, não pode ultrapassar a área do talhão; igualdade é permitida | PlantioService.criar | POST /plantios |
| R2 | Cultura que exige irrigação só pode ser plantada em talhão irrigado | PlantioService.criar | POST /plantios |
| R3 | A previsão de colheita é calculada pela data de plantio mais o ciclo da cultura em dias | PlantioService.criar | POST /plantios |

R1 e R2 violadas retornam 400 com a regra explicada. R3 é um cálculo automático. Plantio ativo tem data de colheita nula; registrar a colheita libera sua área. A colheita não pode anteceder o plantio, ser futura ou ser registrada duas vezes. O cadastro protege o limite de área também em requisições simultâneas.

**Fora do escopo:** frontend, estoque e meteorologia. Registrar colheita é uma operação própria, não uma edição genérica. Edição e exclusão de Talhão estão implementadas; as de Cultura e Plantio estão em desenvolvimento (veja [Limitações](#limitações)). O ciclo informado pelo produtor é uma estimativa. A autenticação JWT foi adicionada pela [carta C4](#carta-c4--guardião-autenticação-jwt).

## Tecnologias

| O quê | Qual |
|---|---|
| Linguagem | Java 25 definido no pom.xml |
| Framework | Spring Boot 3.5.16: Web, Validation, Data JPA e Security |
| Autenticação | JWT (jjwt 0.12.6) com senhas em BCrypt |
| Banco de dados | PostgreSQL 16, em Docker Compose |
| Migrations | Flyway |
| Documentação da API | springdoc-openapi 2.9.1 e Swagger UI |
| Build | Maven Wrapper |

## Arquitetura

Controller → Service → Repository → PostgreSQL. O Service usa o Mapper para converter entidades, DTOs e listas. Controllers usam somente DTOs; regras ficam exclusivamente na aplicação (DTOs e Services), mantendo no banco apenas integridade estrutural (`PRIMARY KEY`, `FOREIGN KEY` e `NOT NULL`, ajustada em `V4__remover_regras_de_negocio_do_banco.sql`); tabelas são criadas por migrations. Dependências são injetadas pelo construtor.

**Mapa da estrutura:** todas as entidades do modelo possuem suas camadas implementadas. Os cabeçalhos das classes indicam camada, responsabilidade, situação e, quando aplicável, regras e rotas.

| Entidade | Migration | Model | Repository | DTOs | Mapper | Service | Controller |
|---|---|---|---|---|---|---|---|
| Talhão | V1__criar_talhoes.sql + V4, prontas | Talhao, implementada | TalhaoRepository, implementado | TalhaoRequestDTO / TalhaoResponseDTO, implementados | TalhaoMapper, implementado | TalhaoService, implementado | TalhaoController, implementado |
| Cultura | V2__criar_culturas.sql + V4, prontas | Cultura, implementada | CulturaRepository, implementado | CulturaRequestDTO / CulturaResponseDTO, implementados | CulturaMapper, implementado | CulturaService, implementado | CulturaController, implementado |
| Plantio | V3__criar_plantios.sql + V4, prontas | Plantio, implementada | PlantioRepository, implementado | PlantioRequestDTO / PlantioResponseDTO / ColheitaRequestDTO, implementados | PlantioMapper, implementado | PlantioService, implementado | PlantioController, implementado |

Infraestrutura implementada: Application, OpenApiConfig, PaginacaoConfig (formato JSON das páginas), ApiExceptionHandler, ErroDTO, CampoErroDTO, RecursoNaoEncontradoException e RegraDeNegocioException. TalhaoNaoEncontradoException e CulturaNaoEncontradaException especializam o erro 404. PlantioNaoEncontradoException especializa o erro 404 de Plantio. As exceções ficam em service, conforme o template da disciplina.

Autenticação (carta C4): Usuario + UsuarioRepository (migration V5__criar_usuarios.sql), LoginRequestDTO / LoginResponseDTO, AuthService, AuthController e o pacote `security` (SecurityConfig, JwtService, JwtProperties, JwtAuthenticationFilter, JwtAuthenticationEntryPoint, UsuarioUserDetailsService e UsuarioInicialConfig).

## Entidades

| Entidade | O que representa | Como se relaciona |
|---|---|---|
| Talhão | Área física de cultivo em hectares, com indicação de irrigação | Recebe vários plantios |
| Cultura | Cultivo com ciclo estimado e exigência de irrigação | Aparece em vários plantios |
| Plantio | Ocupação de parte de um talhão por uma cultura | Pertence a um talhão e uma cultura |

Plantio possui dois relacionamentos @ManyToOne, com chaves estrangeiras criadas pela V3 e sem exclusão em cascata. Atributos, tipos e diagrama estão em [docs/modelo-de-dominio.md](docs/modelo-de-dominio.md).

## Rotas

### As que já funcionam

Implementadas no código; os testes manuais confirmados e os cenários pendentes estão em [validação](docs/validacao.md). Rotas marcadas com **JWT** exigem `Authorization: Bearer <token>` (sem token: 401); veja a [carta C4](#carta-c4--guardião-autenticação-jwt).

| Verbo | Caminho | O que faz | Regra | Sucesso | Erros | Autenticação |
|---|---|---|---|---|---|---|
| POST | /auth/login | Autentica e devolve token JWT | Usuário e senha obrigatórios | 200 | 400, 401 | pública |
| POST | /talhoes | Cadastra talhão | Validações do DTO | 201 | 400, 401 | **JWT** |
| GET | /talhoes | Lista talhões com paginação, ordenação e filtros (nome, irrigado, areaMinima, areaMaxima) | Nenhuma | 200 | 400 | pública |
| GET | /talhoes/{id} | Consulta talhão | Nenhuma | 200 | 400, 404 | pública |
| PUT | /talhoes/{id} | Edita talhão | Área ≥ ocupada (R1) e irrigação mantida se exigida (R2) | 200 | 400, 401, 404 | **JWT** |
| DELETE | /talhoes/{id} | Exclui talhão sem plantios | Talhão com plantios não é excluído | 204 | 400, 401, 404 | **JWT** |
| POST | /culturas | Cadastra cultura | Validações do DTO | 201 | 400, 401 | **JWT** |
| GET | /culturas | Lista culturas por ID | Nenhuma | 200 | — | pública |
| GET | /culturas/{id} | Consulta cultura | Nenhuma | 200 | 400, 404 | pública |
| POST | /plantios | Cadastra plantio | R1, R2, R3 | 201 | 400, 401, 404 | **JWT** |
| GET | /plantios | Lista plantios por ID | Nenhuma | 200 | — | pública |
| GET | /plantios/{id} | Consulta plantio | Nenhuma | 200 | 400, 404 | pública |
| PUT | /plantios/{id}/colher | Registra colheita e libera área | Colheita única e data válida | 200 | 400, 401, 404 | **JWT** |

Exemplo de requisição (com o token obtido em POST /auth/login):

```http
POST /culturas
Content-Type: application/json
Authorization: Bearer <token>

{"nome":"Milho","cicloDias":120,"exigeIrrigacao":false}
```

Resposta: 201 Created, com Location: /culturas/1. O ID é gerado pelo banco e pode variar.

```json
{"id":1,"nome":"Milho","cicloDias":120,"exigeIrrigacao":false}
```

### Erros

Campo inválido retorna 400; ID inexistente retorna 404. Exemplo de nome vazio, com horário ilustrativo:

```json
{
  "status": 400,
  "erro": "Bad Request",
  "mensagem": "Dados inválidos: confira a lista de campos",
  "caminho": "/culturas",
  "timestamp": "2026-10-14T23:30:00",
  "campos": [{"campo": "nome", "mensagem": "Nome é obrigatório"}]
}
```

JSON ilegível e ID não numérico também retornam 400. As regras de Plantio usam RegraDeNegocioException, com mensagem explicativa e campos vazio.

Rota de escrita sem token (ou com token inválido/expirado) retorna 401:

```json
{
  "status": 401,
  "erro": "Unauthorized",
  "mensagem": "Autenticação necessária: informe um token JWT válido em Authorization: Bearer",
  "caminho": "/talhoes/1",
  "timestamp": "2026-12-02T14:00:00",
  "campos": []
}
```

Excluir talhão com plantios retorna 400 com a mensagem "O talhão possui plantios registrados e não pode ser excluído". Ordenação por campo inexistente (`?sort=xyz`) retorna 400 com "Ordenação inválida".

### Paginação e filtros

As listagens paginadas devolvem `content` com os itens e `page` com `size`, `number`, `totalElements` e `totalPages`. Exemplo em Talhão:

```http
GET /talhoes?irrigado=true&nome=norte&sort=areaHectares,desc&page=0&size=10
```

```json
{
  "content": [{"id":1,"nome":"Talhão Norte","areaHectares":10.50,"irrigado":true}],
  "page": {"size":10,"number":0,"totalElements":1,"totalPages":1}
}
```

Padrão: página 0, 10 itens, ordenação por `id`. Todos os filtros são opcionais.

### As planejadas

Edição, exclusão, paginação e filtros de Cultura e Plantio estão em desenvolvimento pelos responsáveis de cada entidade.

O contrato completo, os DTOs e exemplos estão em [docs/contrato-da-api.md](docs/contrato-da-api.md).

## Como executar

Pré-requisitos: JDK 25 configurado em JAVA_HOME, Docker Desktop aberto, Git e portas 5437 e 8080 disponíveis. Não é preciso configurar variáveis: o arquivo `.env` da raiz, commitado no repositório, já traz os valores locais de desenvolvimento (banco, chave JWT e usuário inicial). Na primeira execução é necessário acesso à internet para baixar Maven, dependências e imagem do banco.

Para obter uma cópia nova:

```powershell
git clone https://github.com/henriquejochen/Projeto-Back-End-Agronegocio-.git
cd Projeto-Back-End-Agronegocio-
```

Se já baixou o ZIP, abra a pasta que contém pom.xml, docker-compose.yml e mvnw.cmd. Ela pode estar dentro de outra pasta com o mesmo nome. Não precisa clonar novamente.

```powershell
docker compose up -d --wait
.\mvnw.cmd spring-boot:run
```

No Linux/macOS, use ./mvnw spring-boot:run. Execute os comandos na pasta raiz do projeto, onde fica o `.env` (variáveis definidas no sistema operacional têm prioridade sobre o `.env`). O banco local usa nome, usuário e senha projeto. O login inicial é `admin` / `admin123` (veja a [carta C4](#carta-c4--guardião-autenticação-jwt)). Flyway aplica as migrations; Hibernate valida o schema. Não crie tabelas manualmente.

| Endereço | O que é |
|---|---|
| http://localhost:8080/swagger-ui.html | Swagger UI para testar as rotas |
| http://localhost:8080/v3/api-docs | Contrato OpenAPI para importar no Postman |

No Postman: Import → Link → endereço de /v3/api-docs.

Se a porta 8080 estiver ocupada:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
```

Nesse caso, use http://localhost:8081/swagger-ui.html e http://localhost:8081/v3/api-docs. A porta 8081 foi usada nos testes manuais de Cultura. Mantenha o terminal aberto durante os testes.

Para parar: Ctrl+C na API e docker compose stop no banco. Alterações em tabelas já criadas exigem migration nova; não altere V1–V5 já aplicadas.

### Testes automatizados

Com Docker Desktop aberto:

```powershell
.\mvnw.cmd test
```

Os testes criam um PostgreSQL temporário com Testcontainers e executam a aplicação numa porta aleatória. Não usam nem apagam o banco local projeto. Na primeira execução, Maven e Docker podem baixar dependências e imagens. A suíte exige Docker disponível, sem ignorar os testes silenciosamente.

Para compilar, testar e empacotar:

```powershell
.\mvnw.cmd verify
```

## Carta C4 — Guardião (autenticação JWT)

**Carta sorteada:** C4 — Guardião.

### O que foi implementado

- `POST /auth/login` recebe usuário e senha e devolve um token JWT (HS256).
- Spring Security stateless: **POST, PUT e DELETE exigem token**; sem token (ou com token inválido/expirado) a API retorna **401** no formato `ErroDTO`.
- Rotas **GET**, Swagger (`/swagger-ui.html`, `/v3/api-docs`) e `POST /auth/login` são **públicos**.
- Senhas guardadas apenas como hash **BCrypt** na tabela `usuarios` (migration `V5__criar_usuarios.sql`). Não há cadastro público de usuários: o usuário inicial é criado na inicialização a partir de variáveis de ambiente (somente se ainda não existir).
- Nenhuma chave ou senha fica no código: a chave JWT vem de `JWT_SECRET`.
- Swagger com botão **Authorize** (Bearer JWT).

### Variáveis de ambiente

Todas já vêm preenchidas no `.env` da raiz com valores **somente de desenvolvimento local**. O Docker Compose lê o arquivo para o banco, e a aplicação o importa por `spring.config.import` em `application.properties`. Uma variável definida no sistema tem prioridade sobre o `.env`.

| Variável | Valor no `.env` | Descrição |
|---|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | `projeto` | Banco criado pelo container |
| `POSTGRES_PORT` | `5437` | Porta do banco no computador |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `jdbc:postgresql://localhost:5437/projeto`, `projeto`, `projeto` | Conexão da API com o banco |
| `JWT_SECRET` | chave local | Chave de assinatura, mínimo de 32 caracteres. Sem ela a API não inicia |
| `JWT_EXPIRATION_SECONDS` | `3600` | Validade do token |
| `APP_ADMIN_USERNAME` | `admin` | Usuário inicial |
| `APP_ADMIN_PASSWORD` | `admin123` | Senha inicial (gravada com BCrypt na primeira execução) |

### Como executar e usar o token

```powershell
docker compose up -d --wait
.\mvnw.cmd spring-boot:run
```

1. Login:

```http
POST /auth/login
Content-Type: application/json

{"username":"admin","password":"admin123"}
```

Resposta 200: `{"token":"<jwt>","tipo":"Bearer","expiraEmSegundos":3600}`. Credenciais inválidas retornam 401; campos vazios, 400.

2. Use o token nas rotas protegidas: `Authorization: Bearer <jwt>`. No Swagger UI, clique em **Authorize** e cole apenas o token.

| Rota | Autenticação |
|---|---|
| `POST /auth/login` | pública |
| `GET /talhoes`, `/culturas`, `/plantios` (e `/{id}`), Swagger | pública |
| `POST /talhoes`, `POST /culturas`, `POST /plantios` | **JWT obrigatório** |
| `PUT /talhoes/{id}`, `PUT /plantios/{id}/colher` | **JWT obrigatório** |
| `DELETE /talhoes/{id}` | **JWT obrigatório** |
| qualquer `DELETE` | **JWT obrigatório** |

### Testar

Com Docker Desktop aberto: `.\mvnw.cmd test`. Os testes definem chave e usuário próprios (não dependem das variáveis acima). `AuthApiTest` cobre login, 401 sem/inválido token, BCrypt, rotas GET públicas e OpenAPI; `PlantioApiTest` passou a autenticar via login; `TalhaoApiTest` cobre edição e exclusão com e sem token.

## Limitações

- Edição, exclusão, paginação e filtros de Cultura e Plantio ainda estão em desenvolvimento; Talhão já tem o CRUD completo.
- Não há cadastro público de usuários nem perfis de acesso: existe um único usuário inicial, criado a partir do `.env`, e todo usuário autenticado pode escrever.
- O token JWT não pode ser revogado antes de expirar (não há logout nem refresh token).
- Os valores do `.env` são apenas de desenvolvimento local e não devem ser usados em produção.
- Os testes automatizados exigem Docker Desktop aberto (Testcontainers).
- O ciclo da cultura é uma estimativa informada pelo produtor; a previsão de colheita não considera clima.

## Situação do projeto

| Parte | Situação |
|---|---|
| Desenho | Problema, regras, modelo, diagrama e contrato documentados e alinhados às três entidades |
| Estrutura | Talhão, Cultura, Plantio e Usuário com migrations (V1–V5), entidades, DTOs e todas as camadas |
| API, regras e segurança | Cadastro e consultas das três entidades, CRUD completo com paginação e filtros em Talhão, colheita, R1–R3 e autenticação JWT (Carta C4) |

**Validação:** suíte executada com PostgreSQL via Testcontainers: **23 testes, 0 falhas, 0 erros, 0 ignorados e BUILD SUCCESS** (`PlantioApiTest` + `AuthApiTest` + `TalhaoApiTest`), incluindo verificação de que o banco mantém apenas integridade estrutural sem `CHECK` de regras de negócio, proteção JWT das rotas de escrita e edição/exclusão/paginação/filtros de talhões. Os testes manuais confirmaram cadastro/listagem de plantios, previsão, liberação de área após colheita e bloqueio de excesso pela R1. Veja as evidências e os cenários restantes em [validação](docs/validacao.md). Ainda falta conferir a entrega em clone limpo e completar os cenários manuais documentados.

## Documentação

| Documento | O que tem |
|---|---|
| [Modelo de domínio](docs/modelo-de-dominio.md) | Entidades, tipos, relacionamentos, diagrama e migrations |
| [Contrato da API](docs/contrato-da-api.md) | Rotas, DTOs, exemplos e erros |
| [Autoavaliação](docs/autoavaliacao.md) | P1–P10, marcas, evidências e estimativa provisória |
| [Validação](docs/validacao.md) | Testes confirmados e cenários pendentes |
| [Divisão da equipe](docs/divisao-da-equipe.md) | Responsabilidades e integração |
