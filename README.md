# Library API — Spring Boot

[![CI](https://github.com/Higur1/LibraryAPI-SpringBoot/actions/workflows/ci.yml/badge.svg)](https://github.com/Higur1/LibraryAPI-SpringBoot/actions/workflows/ci.yml)

RESTful API para gerenciamento de acervo bibliográfico, construída com Spring Boot 3 e Java 21. O projeto implementa um servidor de autorização OAuth2 completo, autenticação via Google (OAuth2 Social Login), controle de acesso baseado em papéis (RBAC) e documentação interativa via Swagger UI.

---

## Índice

- [Visão Geral](#visão-geral)
- [Stack Tecnológica](#stack-tecnológica)
- [Arquitetura](#arquitetura)
- [Modelo de Dados](#modelo-de-dados)
- [Segurança e Autenticação](#segurança-e-autenticação)
- [Endpoints da API](#endpoints-da-api)
- [Variáveis de Ambiente](#variáveis-de-ambiente)
- [Executando o Projeto](#executando-o-projeto)
- [Testes](#testes)
- [Docker](#docker)
- [Banco de Dados](#banco-de-dados)
- [Documentação (Swagger)](#documentação-swagger)
- [Profiles de Ambiente](#profiles-de-ambiente)
- [Observabilidade](#observabilidade)
- [Autor](#autor)
---

## Visão Geral

A Library API permite o cadastro e a consulta de **autores** e **livros**, com rastreabilidade de qual usuário realizou cada operação. A autenticação é gerenciada pelo próprio sistema, que atua simultaneamente como **Authorization Server** (emitindo tokens JWT) e **Resource Server** (validando esses tokens nas requisições). O login social via Google também é suportado, com criação automática de usuário na primeira entrada.

---

## Stack Tecnológica

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3.3.4 |
| Persistência | Spring Data JPA + Hibernate |
| Banco de Dados | PostgreSQL 16 |
| Pool de Conexões | HikariCP |
| Segurança | Spring Security, Spring Authorization Server, OAuth2 Client |
| Tokens | JWT (RS256, chave RSA 2048 bits gerada em memória) |
| Mapeamento de DTOs | MapStruct 1.6.0 |
| Redução de Boilerplate | Lombok |
| Tipos PostgreSQL Avançados | Hypersistence Utils (arrays nativos) |
| Documentação | SpringDoc OpenAPI 2.6.0 (Swagger UI) |
| Template Engine | Thymeleaf (página de login customizada) |
| Build | Maven 3 (Wrapper incluído) |
| Observabilidade | Spring Boot Actuator |
| Containerização | Docker (multi-stage build com Amazon Corretto 21) |

---

## Arquitetura

O projeto segue uma arquitetura em camadas clássica do ecossistema Spring, com responsabilidades bem definidas:

```
controller/          → Recebe requisições HTTP, valida entrada, delega ao service
service/             → Regras de negócio, orquestra validator, repository e security
validator/           → Validações de domínio (duplicidade de ISBN, preço obrigatório etc.)
repository/          → Acesso ao banco via Spring Data JPA + queries JPQL customizadas
specs/               → Filtros dinâmicos com JPA Criteria API (Specification pattern)
model/               → Entidades JPA
dto/                 → Records Java usados como contratos de entrada/saída
mappers/             → Conversão entre entidades e DTOs via MapStruct
security/            → Filtros, providers e handlers de autenticação/autorização
config/              → Configurações do Authorization Server, Resource Server, OpenAPI e HikariCP
common/              → GlobalExceptionHandler centralizado
exceptions/          → Exceções de domínio tipadas
```

### Fluxo de uma requisição autenticada

```
Cliente → [Bearer JWT] → JwtCustomAuthenticationFilter
                               ↓
                    Converte JwtAuthenticationToken em CustomAuthentication
                               ↓
                    @PreAuthorize verifica o papel (MANAGER / OPERATOR)
                               ↓
                    Controller → Service → Repository → PostgreSQL
```

---

## Modelo de Dados

### Diagrama de entidades

```
auth_user
├── id          UUID (PK)
├── login       VARCHAR(20) UNIQUE
├── password    VARCHAR(300)  [BCrypt]
├── email       VARCHAR(150)
└── roles       VARCHAR[]     [ex: {MANAGER}, {OPERATOR}]

author
├── id           UUID (PK)
├── name         VARCHAR(100)
├── birth_date   DATE
├── nationality  VARCHAR(50)
├── register_date TIMESTAMP   [auditoria automática]
├── update_date   TIMESTAMP   [auditoria automática]
└── user_id      UUID (FK → auth_user)

book
├── id            UUID (PK)
├── isbn          VARCHAR(20) UNIQUE
├── title         VARCHAR(150)
├── release_date  DATE
├── genre         VARCHAR(30)  [FICTION | FANTASY | MYSTERY | ROMANCE | BIOGRAPHY | SCIENCE]
├── price         NUMERIC(18,2)
├── register_date TIMESTAMP
├── update_date   TIMESTAMP
├── user_id       UUID (FK → auth_user)
└── author_id     UUID (FK → author)

client
├── id            UUID (PK)
├── client_id     VARCHAR(150)
├── client_secret VARCHAR(400) [BCrypt]
├── redirect_uri  VARCHAR(200)
└── scope         VARCHAR(50)
```

**Regras de negócio aplicadas no domínio:**
- Livros publicados a partir de 2020 exigem preço obrigatório.
- ISBN deve ser único; a verificação considera edição (update) corretamente.
- Um autor não pode ser deletado enquanto tiver livros cadastrados.
- Autores com mesmo nome, data de nascimento e nacionalidade são considerados duplicados.

---

## Segurança e Autenticação

O sistema implementa dois papéis de acesso:

| Papel | Permissões |
|---|---|
| `MANAGER` | CRUD completo de autores, leitura e exclusão de livros, cadastro de clientes OAuth2, acesso total ao Actuator |
| `OPERATOR` | Criação, atualização e exclusão de livros, leitura de autores |

### Fluxos suportados

**1. Authorization Code (navegador / aplicações web)**
```
GET /oauth2/authorize?response_type=code&client_id=...&redirect_uri=...&scope=...
→ Redireciona para /login (formulário Thymeleaf)
→ Emite authorization code
→ POST /oauth2/token → retorna access_token (JWT) + refresh_token
```

**2. Client Credentials (integração server-to-server)**
```
POST /oauth2/token
Content-Type: application/x-www-form-urlencoded
grant_type=client_credentials&client_id=...&client_secret=...
```

**3. Google Social Login**
- Ao autenticar via Google, o sistema verifica se o e-mail já possui cadastro.
- Caso não exista, cria automaticamente um `AuthUser` com papel `OPERATOR`.
- O handler `SocialLoginSuccessHandler` troca o `OAuth2AuthenticationToken` por um `CustomAuthentication` interno, garantindo o mesmo fluxo de autorização dos demais usuários.

### Tokens JWT

- Assinados com RSA 2048 bits (chave gerada em memória a cada inicialização).
- Access token expira em **60 minutos**; refresh token em **90 minutos**.
- O token inclui claims customizados: `authorities` (lista de papéis) e `email` do usuário.
- O filtro `JwtCustomAuthenticationFilter` converte tokens validados em `CustomAuthentication`, enriquecendo o contexto de segurança com o objeto `AuthUser` completo.

### Endpoints do Authorization Server

| Endpoint | Descrição |
|---|---|
| `POST /oauth2/token` | Obter access token |
| `GET /oauth2/authorize` | Iniciar fluxo Authorization Code |
| `POST /oauth2/revoke` | Revogar token |
| `GET /oauth2/introspect` | Inspecionar token |
| `GET /oauth2/jwks` | Chaves públicas RSA |
| `GET /oauth2/userinfo` | Informações do usuário (OIDC) |
| `GET /oauth2/logout` | Encerrar sessão (OIDC) |

---

## Endpoints da API

### Autores — `/authors`

| Método | Rota | Papel | Descrição |
|---|---|---|---|
| `POST` | `/authors` | MANAGER | Cadastra novo autor |
| `GET` | `/authors/{id}` | OPERATOR, MANAGER | Busca autor por ID |
| `GET` | `/authors?name=&nationality=` | OPERATOR, MANAGER | Pesquisa por nome e/ou nacionalidade |
| `PUT` | `/authors/{id}` | MANAGER | Atualiza autor existente |
| `DELETE` | `/authors/{id}` | MANAGER | Remove autor (bloqueado se tiver livros) |

### Livros — `/books`

| Método | Rota | Papel | Descrição |
|---|---|---|---|
| `POST` | `/books` | OPERATOR, MANAGER | Cadastra novo livro |
| `GET` | `/books/{id}` | OPERATOR, MANAGER | Busca livro por ID |
| `GET` | `/books?isbn=&title=&genre=&authorName=&releaseDate=&page=&pageSize=` | OPERATOR, MANAGER | Pesquisa paginada com filtros combinados |
| `PUT` | `/books/{id}` | OPERATOR, MANAGER | Atualiza livro existente |
| `DELETE` | `/books/{id}` | OPERATOR, MANAGER | Remove livro |

Gêneros disponíveis: `FICTION`, `FANTASY`, `MYSTERY`, `ROMANCE`, `BIOGRAPHY`, `SCIENCE`

### Usuários — `/authUsers`

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
| `POST` | `/authUsers` | Pública | Cadastra novo usuário |

### Clientes OAuth2 — `/clients`

| Método | Rota | Papel | Descrição |
|---|---|---|---|
| `POST` | `/clients` | MANAGER | Registra novo client OAuth2 |

### Resposta de erro padronizada

Todos os erros retornam o seguinte formato:

```json
{
  "status": 422,
  "message": "Validation error",
  "errors": [
    { "field": "price", "message": "For books published in 2020 or later, the price is required." }
  ]
}
```

---

## Variáveis de Ambiente

### Development

| Variável | Descrição |
|---|---|
| `DB_DEVELOPMENT_URL` | JDBC URL do banco de desenvolvimento |
| `DB_DEVELOPMENT_USERNAME` | Usuário do banco |
| `DB_DEVELOPMENT_PASSWORD` | Senha do banco |
| `GOOGLE_CLIENT_ID` | Client ID do OAuth2 App no Google Cloud |
| `GOOGLE_SECRET` | Client Secret do OAuth2 App no Google Cloud |

### Production

| Variável | Descrição |
|---|---|
| `DB_PRODUCTION_URL` | JDBC URL do banco de produção |
| `DB_PRODUCTION_USERNAME` | Usuário |
| `DB_PRODUCTION_PASSWORD` | Senha |

### Test

| Variável | Descrição |
|---|---|
| `DB_TEST_URL` | JDBC URL do banco de testes |
| `DB_TEST_USERNAME` | Usuário |
| `DB_TEST_PASSWORD` | Senha |

### Social Login

| Variável | Descrição |
|---|---|
| `GOOGLE_SECRET_KEY` | Senha padrão atribuída a usuários criados via Social Login |

---

## Executando o Projeto

**Pré-requisitos:** Java 21, Maven 3, PostgreSQL 16 em execução.

```bash
# 1. Clone o repositório
git clone https://github.com/Higur1/LibraryAPI-SpringBoot.git
cd LibraryAPI-SpringBoot

# 2. Configure as variáveis de ambiente (ou exporte no shell)
export DB_DEVELOPMENT_URL=jdbc:postgresql://localhost:5432/librarydb
export DB_DEVELOPMENT_USERNAME=postgres
export DB_DEVELOPMENT_PASSWORD=sua_senha
export GOOGLE_CLIENT_ID=seu_google_client_id
export GOOGLE_SECRET=seu_google_secret
export GOOGLE_SECRET_KEY=sua_senha_padrao_social_login

# 3. Execute as migrations SQL (primeira vez)
# Veja a seção Banco de Dados abaixo

# 4. Execute a aplicação
./mvnw spring-boot:run
```

A aplicação sobe em `http://localhost:8080`.

---

## Testes

Os testes de repositório usam um PostgreSQL isolado pelo profile `test`:

```bash
export DB_TEST_URL=jdbc:postgresql://localhost:5432/library_test
export DB_TEST_USERNAME=seu_usuario
export DB_TEST_PASSWORD=sua_senha
export GOOGLE_CLIENT_ID=seu_google_client_id
export GOOGLE_SECRET=seu_google_secret
SPRING_PROFILES_ACTIVE=test ./mvnw test
```

A mesma suíte roda automaticamente no GitHub Actions a cada push e pull request para a `main`.

## Docker

### Criar a rede compartilhada

```bash
docker network create library-network
```

### Subir o banco de dados (desenvolvimento)

```bash
docker run --name librarydb-dev \
  -e POSTGRES_USER=$DEV_DB_USER \
  -e POSTGRES_PASSWORD=$DEV_DB_PASSWORD \
  -e POSTGRES_DB=$DEV_DB_NAME \
  -p 5432:5432 -d \
  --network library-network \
  postgres:16.3
```

### Subir o PGAdmin (opcional)

```bash
docker run --name pgadmin4 -p 15432:80 \
  -e PGADMIN_DEFAULT_EMAIL=$PGADMIN_DEFAULT_EMAIL \
  -e PGADMIN_DEFAULT_PASSWORD=$PGADMIN_DEFAULT_PASSWORD \
  --network library-network \
  dpage/pgadmin4:8.3
```

### Build e execução da aplicação

```bash
# Build da imagem (multi-stage: Maven + Amazon Corretto 21)
docker build -t libraryapi .

# Executar em modo produção
docker run -p 8080:8080 \
  -e DB_PRODUCTION_URL=jdbc:postgresql://librarydb-prod:5432/librarydb \
  -e DB_PRODUCTION_USERNAME=postgres \
  -e DB_PRODUCTION_PASSWORD=sua_senha \
  --network library-network \
  libraryapi
```

O `Dockerfile` usa build multi-stage: a primeira etapa compila o projeto com Maven e a segunda executa apenas o `.jar` final com Amazon Corretto 21, mantendo a imagem de produção enxuta. O timezone configurado é `America/Sao_Paulo`.

---

## Banco de Dados

Execute os comandos abaixo no banco antes de iniciar a aplicação pela primeira vez:

```sql
-- Habilitar geração de UUID
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Tabela de usuários
CREATE TABLE auth_user(
    id uuid NOT NULL PRIMARY KEY,
    login VARCHAR(20) NOT NULL UNIQUE,
    password VARCHAR(300) NOT NULL,
    email VARCHAR(150) NOT NULL,
    roles VARCHAR[]
);

-- Tabela de autores
CREATE TABLE author(
    id uuid NOT NULL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    birth_date DATE NOT NULL,
    nationality VARCHAR(50) NOT NULL,
    register_date timestamp,
    update_date timestamp,
    user_id uuid NOT NULL REFERENCES auth_user(id)
);

-- Tabela de livros
CREATE TABLE book(
    id uuid NOT NULL PRIMARY KEY,
    isbn VARCHAR(20) NOT NULL UNIQUE,
    title VARCHAR(150) NOT NULL,
    release_date DATE NOT NULL,
    genre VARCHAR(30) NOT NULL,
    price NUMERIC(18,2),
    register_date timestamp,
    update_date timestamp,
    user_id uuid NOT NULL REFERENCES auth_user(id),
    author_id uuid NOT NULL REFERENCES author(id),
    CONSTRAINT chk_genre CHECK(genre IN ('FICTION','FANTASY','MYSTERY','ROMANCE','BIOGRAPHY','SCIENCE'))
);

-- Tabela de clientes OAuth2
CREATE TABLE client(
    id uuid NOT NULL PRIMARY KEY,
    client_id VARCHAR(150) NOT NULL,
    client_secret VARCHAR(400) NOT NULL,
    redirect_uri VARCHAR(200) NOT NULL,
    scope VARCHAR(50)
);

-- Usuário inicial com papel MANAGER (senha: 1233)
INSERT INTO auth_user (id, login, password, email, roles)
VALUES (uuid_generate_v4(), 'manager', '$2a$12$6HSGJYlRJIuC8lrwKoFcyuBomGJxRNG.ulgrHiyBdyYJxcGVGvIb6', 'manager@email.com', '{MANAGER}');

-- Client OAuth2 de exemplo (secret: my-secret)
INSERT INTO client (id, client_id, client_secret, redirect_uri, scope)
VALUES (uuid_generate_v4(), 'my-client', '$2a$12$8IsWHJ2A11R1hDltJweMbu1kzsoL/ttSik4DiH5ziX8oXyVc.NeRy', 'http://localhost:8080/authorized', 'MANAGER');
```

> O DDL-auto está configurado como `update`, portanto o Hibernate criará as tabelas ausentes automaticamente — mas executar os scripts acima garante as constraints e os dados iniciais necessários.

---

## Documentação (Swagger)

Com a aplicação em execução, acesse:

```
http://localhost:8080/swagger-ui/index.html
```

Todos os endpoints estão documentados com descrições, exemplos de payload e códigos de resposta. A autenticação via Bearer JWT é suportada diretamente na interface do Swagger.

---

## Profiles de Ambiente

| Profile | Ativação | Características |
|---|---|---|
| `development` | Padrão | Pool máximo 10 conexões, logs detalhados (DEBUG), SQL formatado |
| `production` | `SPRING_PROFILES_ACTIVE=production` | Pool de 2–5 conexões, otimizado para carga |
| `test` | `SPRING_PROFILES_ACTIVE=test` | Banco isolado para testes |

---

## Observabilidade

O Spring Boot Actuator está habilitado com todos os endpoints expostos. Os endpoints `/actuator/health` e `/actuator/info` são públicos; os demais exigem papel `MANAGER`.

```
GET /actuator/health   → Status da aplicação (público)
GET /actuator/info     → Informações da aplicação (público)
GET /actuator/**       → Métricas, beans, env etc. (MANAGER)
```

---

## Autor

Desenvolvido por **Higor Amaral Hungria**  
[LinkedIn](https://www.linkedin.com/in/higorhungria/) · higor.hungria466@gmail.com
