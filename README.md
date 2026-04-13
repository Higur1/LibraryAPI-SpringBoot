# 📚 Library API — Spring Boot

API RESTful para gerenciamento de acervo bibliográfico, com autenticação e autorização via **OAuth2** e **Spring Security**. Desenvolvida com Java 21 e Spring Boot 3, containerizada com Docker e com ambientes de banco de dados isolados por schema (dev, test e prod).

---

## 🚀 Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3, Spring Security, Spring Data JPA |
| Autenticação | OAuth2 (Authorization Server + Client), JWT |
| Banco de Dados | PostgreSQL 16 |
| ORM | Hibernate, Spring Data JPA |
| Mapeamento | MapStruct, Lombok |
| Documentação | SpringDoc OpenAPI (Swagger UI) |
| Containerização | Docker |
| Build | Maven |
| Testes | JUnit |

---

## ✨ Destaques Técnicos

- **Servidor de Autorização OAuth2 completo** configurado com Spring Security, habilitando fluxos de acesso delegado seguro sem necessidade de gerenciamento de sessão customizado
- **Autorização por perfil** com `@PreAuthorize`, restringindo endpoints por role (`MANAGER`, `OPERATOR`)
- **Ambientes isolados por schema do PostgreSQL** — dados de teste não contaminam os ambientes de desenvolvimento e produção
- **Redução de ~40% de código repetitivo** com MapStruct e Lombok para mapeamento de objetos e geração de código
- **13 endpoints documentados** via SpringDoc OpenAPI com Swagger UI
- **Arquitetura em camadas** com separação clara entre `controller`, `service`, `repository`, `dto`, `model`, `security` e `exceptions`

---

## 📁 Estrutura do Projeto

```
src/main/java/io/github/spring/libraryapi/
├── common/
├── config/
├── controller/
├── dto/
├── exceptions/
├── mappers/
├── model/
├── repository/
├── security/
├── service/
├── specs/
├── validator/
└── Application.java
```

---

## ⚙️ Como Rodar Localmente

### Pré-requisitos

- Docker instalado
- Java 21+
- Maven

### 1. Criar a rede Docker

```bash
docker network create library-network
```

### 2. Subir os containers do PostgreSQL

**Desenvolvimento:**
```bash
docker run --name librarydb-dev \
  -e POSTGRES_USER=$DEV_DB_USER \
  -e POSTGRES_PASSWORD=$DEV_DB_PASSWORD \
  -e POSTGRES_DB=$DEV_DB_NAME \
  -p 5432:5432 -d \
  --network library-network \
  postgres:16.3
```

**Testes:**
```bash
docker run --name librarydb-test \
  -e POSTGRES_USER=$TEST_DB_USER \
  -e POSTGRES_PASSWORD=$TEST_DB_PASSWORD \
  -e POSTGRES_DB=$TEST_DB_NAME \
  -p 5431:5432 -d \
  --network library-network \
  postgres:16.3
```

**Produção:**
```bash
docker run --name librarydb-prod \
  -e POSTGRES_USER=$PROD_DB_USER \
  -e POSTGRES_PASSWORD=$PROD_DB_PASSWORD \
  -e POSTGRES_DB=$PROD_DB_NAME \
  -p 5433:5432 -d \
  --network library-network \
  postgres:16.3
```

**PGAdmin (opcional):**
```bash
docker run --name pgadmin4 -p 15432:80 \
  -e PGADMIN_DEFAULT_EMAIL=$PGADMIN_DEFAULT_EMAIL \
  -e PGADMIN_DEFAULT_PASSWORD=$PGADMIN_DEFAULT_PASSWORD \
  --network library-network \
  dpage/pgadmin4:8.3
```

### 3. Configurar variáveis de ambiente

Crie um arquivo `.env` ou configure as variáveis abaixo no seu ambiente:

```env
DEV_DB_USER=
DEV_DB_PASSWORD=
DEV_DB_NAME=

TEST_DB_USER=
TEST_DB_PASSWORD=
TEST_DB_NAME=

PROD_DB_USER=
PROD_DB_PASSWORD=
PROD_DB_NAME=

PGADMIN_DEFAULT_EMAIL=
PGADMIN_DEFAULT_PASSWORD=
```

### 4. Criar as tabelas e dados iniciais

Execute os comandos SQL abaixo no banco de desenvolvimento:

```sql
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE auth_user(
    id uuid NOT NULL PRIMARY KEY,
    login VARCHAR(20) NOT NULL UNIQUE,
    password VARCHAR(300) NOT NULL,
    email VARCHAR(150) NOT NULL,
    roles VARCHAR[]
);

CREATE TABLE author(
    id uuid NOT NULL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    birth_date DATE NOT NULL,
    nationality VARCHAR(50) NOT NULL,
    register_date timestamp,
    update_date timestamp,
    user_id uuid NOT NULL REFERENCES auth_user(id)
);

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
    CONSTRAINT chk_genre CHECK(genre IN ('FICTION', 'FANTASY', 'MYSTERY', 'ROMANCE', 'BIOGRAPHY', 'SCIENCE'))
);

CREATE TABLE client(
    id uuid NOT NULL PRIMARY KEY,
    client_id VARCHAR(150) NOT NULL,
    client_secret VARCHAR(400) NOT NULL,
    redirect_uri VARCHAR(200) NOT NULL,
    scope VARCHAR(50)
);
```

**Inserir usuário e cliente OAuth2 iniciais:**

```sql
-- Usuário manager (senha: 1233)
INSERT INTO auth_user (id, login, password, email, roles)
VALUES (uuid_generate_v4(), 'manager', '$2a$12$6HSGJYlRJIuC8lrwKoFcyuBomGJxRNG.ulgrHiyBdyYJxcGVGvIb6', 'manager@email.com', '{MANAGER}');

-- Cliente OAuth2 (secret: my-secret)
INSERT INTO client (id, client_id, client_secret, redirect_uri, scope)
VALUES (uuid_generate_v4(), 'my-client', '$2a$12$8IsWHJ2A11R1hDltJweMbu1kzsoL/ttSik4DiH5ziX8oXyVc.NeRy', 'http://localhost:8080/authorized', 'MANAGER');
```

### 5. Rodar a aplicação

```bash
mvn spring-boot:run
```

### 6. Acessar a documentação

```
http://localhost:8080/swagger-ui.html
```

---

## 🔐 Autenticação

A API utiliza OAuth2 com Authorization Code Flow. Para obter um token de acesso:

1. Acesse o endpoint de autorização com as credenciais do cliente (`my-client` / `my-secret`)
2. Realize o login com o usuário cadastrado (`manager` / `1233`)
3. Utilize o token retornado no header `Authorization: Bearer <token>` nas requisições

Endpoints protegidos exigem role `MANAGER` ou `OPERATOR` conforme configurado via `@PreAuthorize`.

---

## 📖 Endpoints Principais

| Método | Endpoint | Descrição | Role |
|---|---|---|---|
| POST | `/api/books` | Cadastrar livro | MANAGER, OPERATOR |
| GET | `/api/books` | Listar livros | MANAGER, OPERATOR |
| GET | `/api/books/{id}` | Buscar livro por ID | MANAGER, OPERATOR |
| PUT | `/api/books/{id}` | Atualizar livro | MANAGER |
| DELETE | `/api/books/{id}` | Remover livro | MANAGER |
| POST | `/api/authors` | Cadastrar autor | MANAGER |
| GET | `/api/authors` | Listar autores | MANAGER, OPERATOR |

> Documentação completa disponível no Swagger UI após subir a aplicação.

---

## 🗄️ Modelo de Dados

```
auth_user
    └── author (user_id → auth_user.id)
    └── book   (user_id → auth_user.id)
                   └── author (author_id → author.id)

client (credenciais OAuth2)
```

Gêneros aceitos: `FICTION`, `FANTASY`, `MYSTERY`, `ROMANCE`, `BIOGRAPHY`, `SCIENCE`

---

## 👨‍💻 Autor

**Higor Amaral Hungria**
[LinkedIn](https://linkedin.com/in/higorhungria) • [GitHub](https://github.com/Higur1)
